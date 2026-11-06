package io.github.sunckist.tvhome.photos

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec

/** A photo in Drive. [version] changes when the file's content changes. */
internal data class DrivePhoto(val id: String, val version: String)

/**
 * Reads photos from the Drive folders that are shared with a Google Cloud service account.
 *
 * The service account's key is bundled with the app, so the TV never has to sign in, and
 * it only sees what the user has shared with the account's email address.
 */
internal class DriveClient private constructor(
    private val email: String,
    private val key: PrivateKey,
) {
    private var token: String? = null
    private var tokenExpiry = 0L

    /** Every image directly inside a folder shared with the service account. */
    fun listPhotos(): List<DrivePhoto> {
        val folders = list(
            query = "mimeType = 'application/vnd.google-apps.folder' and sharedWithMe and trashed = false",
            fields = "id",
        ).map { it.getString("id") }
        if (folders.isEmpty()) return emptyList()

        val inFolders = folders.joinToString(" or ") { "'$it' in parents" }
        return list(
            query = "($inFolders) and mimeType contains 'image/' and trashed = false",
            fields = "id,md5Checksum,modifiedTime",
        ).map { file ->
            DrivePhoto(
                id = file.getString("id"),
                version = file.optString("md5Checksum").ifEmpty { file.getString("modifiedTime") },
            )
        }
    }

    fun download(id: String, dest: File) {
        get("$FILES_URL/$id?alt=media").inputStream.use { input ->
            dest.outputStream().use { input.copyTo(it) }
        }
    }

    private fun list(query: String, fields: String): List<JSONObject> {
        val files = mutableListOf<JSONObject>()
        var pageToken: String? = null
        do {
            val url = buildString {
                append("$FILES_URL?pageSize=1000")
                append("&q=").append(encode(query))
                append("&fields=").append(encode("nextPageToken,files($fields)"))
                pageToken?.let { append("&pageToken=").append(encode(it)) }
            }
            val page = JSONObject(get(url).readText())
            val items = page.getJSONArray("files")
            for (i in 0 until items.length()) files += items.getJSONObject(i)
            pageToken = page.optString("nextPageToken").ifEmpty { null }
        } while (pageToken != null)
        return files
    }

    private fun get(url: String): HttpURLConnection =
        connect(url).apply {
            setRequestProperty("Authorization", "Bearer ${accessToken()}")
            checkOk()
        }

    /** Trades a signed request (a JWT) for an access token, as service accounts do. */
    @Synchronized
    private fun accessToken(): String {
        val now = System.currentTimeMillis() / 1000
        token?.takeIf { now < tokenExpiry - 60 }?.let { return it }

        val header = base64Url("""{"alg":"RS256","typ":"JWT"}""".toByteArray())
        val claims = JSONObject()
            .put("iss", email)
            .put("scope", SCOPE)
            .put("aud", TOKEN_URL)
            .put("iat", now)
            .put("exp", now + 3600)
        val unsigned = "$header.${base64Url(claims.toString().toByteArray())}"
        val signature = Signature.getInstance("SHA256withRSA").run {
            initSign(key)
            update(unsigned.toByteArray())
            sign()
        }

        val connection = connect(TOKEN_URL).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        }
        val body = "grant_type=${encode(JWT_GRANT)}&assertion=$unsigned.${base64Url(signature)}"
        connection.outputStream.use { it.write(body.toByteArray()) }
        connection.checkOk()

        val response = JSONObject(connection.readText())
        tokenExpiry = now + response.getLong("expires_in")
        return response.getString("access_token").also { token = it }
    }

    companion object {
        /** The service account key, if one has been added to the app's assets. */
        fun fromAssets(context: Context): DriveClient? {
            val json = try {
                context.assets.open(KEY_FILE).bufferedReader().use { it.readText() }
            } catch (_: FileNotFoundException) {
                return null
            }
            val account = JSONObject(json)
            val pem = account.getString("private_key")
                .replace(Regex("-----[A-Z ]+-----"), "")
                .replace(Regex("\\s"), "")
            val key = KeyFactory.getInstance("RSA")
                .generatePrivate(PKCS8EncodedKeySpec(Base64.decode(pem, Base64.DEFAULT)))
            return DriveClient(account.getString("client_email"), key)
        }

        private const val KEY_FILE = "drive-service-account.json"
        private const val SCOPE = "https://www.googleapis.com/auth/drive.readonly"
        private const val TOKEN_URL = "https://oauth2.googleapis.com/token"
        private const val FILES_URL = "https://www.googleapis.com/drive/v3/files"
        private const val JWT_GRANT = "urn:ietf:params:oauth:grant-type:jwt-bearer"
    }
}

private fun connect(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = 15_000
    readTimeout = 30_000
}

private fun HttpURLConnection.checkOk() {
    if (responseCode !in 200..299) {
        val error = errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
        throw IOException("HTTP $responseCode from ${url.host}: ${error.take(300)}")
    }
}

private fun HttpURLConnection.readText() = inputStream.bufferedReader().use { it.readText() }

private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")

private fun base64Url(bytes: ByteArray) =
    Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
