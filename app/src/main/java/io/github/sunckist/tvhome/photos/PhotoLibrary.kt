package io.github.sunckist.tvhome.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import org.json.JSONException
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The slideshow photos, kept on the TV as copies of the photos in the shared Drive folders.
 *
 * Photos are scaled down to screen size when they're downloaded, so the slideshow works
 * offline and shows each one without decoding a full camera image.
 */
object PhotoLibrary {

    private val _photos = MutableStateFlow<List<File>>(emptyList())

    /** The downloaded photos, in a stable order. */
    val photos: StateFlow<List<File>> = _photos.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncing = Mutex()
    private var lastSync = 0L
    private val undecodable = mutableSetOf<String>()

    /** Shows the photos already on the TV, then fetches changes from Drive if it's been a while. */
    fun refresh(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            if (!syncing.tryLock()) return@launch
            try {
                sync(appContext)
            } finally {
                syncing.unlock()
            }
        }
    }

    private fun sync(context: Context) {
        val dir = File(context.filesDir, "photos").apply { mkdirs() }
        publish(dir)

        val now = SystemClock.elapsedRealtime()
        if (lastSync != 0L && now - lastSync < SYNC_INTERVAL_MS) return

        try {
            val client = DriveClient.fromAssets(context) ?: return
            val wanted = client.listPhotos().associateBy { "${it.id}_${it.version.filter(Char::isLetterOrDigit)}.jpg" }
            lastSync = now

            // Removes photos taken out of the folders, old versions and unfinished downloads.
            dir.listFiles()?.filter { it.name !in wanted }?.forEach { it.delete() }
            publish(dir)

            for ((name, photo) in wanted) {
                if (name in undecodable || File(dir, name).exists()) continue
                download(client, photo, File(dir, name))
                publish(dir)
            }
        } catch (e: IOException) {
            // Often the network isn't up yet right after the TV wakes: try again next time.
            lastSync = 0L
            Log.w(TAG, "Couldn't sync photos from Drive", e)
        } catch (e: JSONException) {
            Log.w(TAG, "Unexpected response from Google", e)
        } catch (e: GeneralSecurityException) {
            Log.w(TAG, "Invalid service account key", e)
        }
    }

    private fun download(client: DriveClient, photo: DrivePhoto, dest: File) {
        val original = File(dest.path + ".part")
        val scaled = File(dest.path + ".tmp")
        try {
            client.download(photo.id, original)
            try {
                saveScaled(original, scaled)
            } catch (e: IOException) {
                // Not an image Android can read, such as some RAW formats: skip it from now on.
                Log.w(TAG, "Couldn't decode ${photo.id}", e)
                undecodable += dest.name
                return
            }
            scaled.renameTo(dest)
        } finally {
            original.delete()
            scaled.delete()
        }
    }

    /** Saves [source] as a JPEG just big enough for the screen, turned the right way up. */
    private fun saveScaled(source: File, dest: File) {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _ ->
            val (width, height) = info.size.width to info.size.height
            // Landscape photos fill the screen; portrait ones are shown at full height.
            val scale = if (width >= height * PORTRAIT_RATIO) {
                max(SCREEN_WIDTH.toFloat() / width, SCREEN_HEIGHT.toFloat() / height)
            } else {
                SCREEN_HEIGHT.toFloat() / height
            }.let { min(it, 1f) }
            decoder.setTargetSize((width * scale).roundToInt(), (height * scale).roundToInt())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        dest.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
    }

    private fun publish(dir: File) {
        _photos.value = dir.listFiles { file -> file.name.endsWith(".jpg") }
            .orEmpty()
            .sortedBy { it.name }
    }

    /** Photos narrower than this (width / height) are treated as portrait. */
    internal const val PORTRAIT_RATIO = 1.2f

    private const val TAG = "PhotoLibrary"
    private const val SYNC_INTERVAL_MS = 15 * 60 * 1000L
    private const val SCREEN_WIDTH = 1920
    private const val SCREEN_HEIGHT = 1080
}
