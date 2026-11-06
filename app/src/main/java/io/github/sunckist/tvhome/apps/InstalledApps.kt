package io.github.sunckist.tvhome.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.text.Collator
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class TvApp(
    val packageName: String,
    val label: String,
    /** The app's 16:9 banner, or its square icon when it has no banner. */
    val image: ImageBitmap,
    val isBanner: Boolean,
    val launchIntent: Intent,
)

// Rendering banners is the slow part of loading apps, so each app is kept in memory once
// rendered. The process stays alive with the Home button service, so this lasts between visits.
private val cache = ConcurrentHashMap<String, CachedApp>()

/** [version] changes when the app is updated or the TV's language changes. */
private data class CachedApp(val version: String, val app: TvApp)

// Both loaders may render banners: call them off the main thread.

/** The installed apps among [packageNames], in that order. */
fun loadTvApps(context: Context, packageNames: List<String>): List<TvApp> =
    queryTvApps(context)
        .filter { it.activityInfo.packageName in packageNames }
        .sortedBy { packageNames.indexOf(it.activityInfo.packageName) }
        .map { it.toTvApp(context.packageManager) }

/** Every app in the TV's own app list, sorted by name in the TV's language. */
fun loadAllTvApps(context: Context): List<TvApp> {
    val resolved = queryTvApps(context)
    // Forget apps that have been uninstalled.
    cache.keys.retainAll(resolved.map { it.activityInfo.packageName }.toSet())

    return resolved
        .map { it.toTvApp(context.packageManager) }
        .sortedByLabel()
}

/**
 * The apps among [packageNames] as last loaded, for showing something right away while
 * [loadTvApps] checks for changes. Null when none of them has been loaded yet.
 */
fun cachedTvApps(packageNames: List<String>): List<TvApp>? =
    packageNames.mapNotNull { cache[it]?.app }
        .takeIf { it.isNotEmpty() || packageNames.isEmpty() }

/** Every app as last loaded, or null before the first load. */
fun cachedAllTvApps(): List<TvApp>? =
    cache.values.map { it.app }.ifEmpty { null }?.sortedByLabel()

private fun List<TvApp>.sortedByLabel(): List<TvApp> =
    sortedWith(compareBy(Collator.getInstance()) { it.label })

private fun queryTvApps(context: Context): List<ResolveInfo> {
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
    @Suppress("DEPRECATION")
    return context.packageManager.queryIntentActivities(query, 0)
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName }
}

private fun ResolveInfo.toTvApp(pm: PackageManager): TvApp {
    val info = activityInfo
    // An update installs the app at a new path.
    val version = "${info.name} ${info.applicationInfo.sourceDir} ${Locale.getDefault()}"
    cache[info.packageName]?.takeIf { it.version == version }?.let { return it.app }

    val banner = info.loadBanner(pm) ?: info.applicationInfo.loadBanner(pm)
    val image = banner?.toImageBitmap(BANNER_WIDTH, BANNER_HEIGHT)
        ?: info.loadIcon(pm).toImageBitmap(ICON_SIZE, ICON_SIZE)

    val launchIntent = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        .setClassName(info.packageName, info.name)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    val app = TvApp(
        packageName = info.packageName,
        label = loadLabel(pm).toString(),
        image = image,
        isBanner = banner != null,
        launchIntent = launchIntent,
    )
    cache[info.packageName] = CachedApp(version, app)
    return app
}

// Some drawables report no intrinsic size, so always render at a fixed size.
private fun Drawable.toImageBitmap(width: Int, height: Int): ImageBitmap =
    toBitmap(width, height).asImageBitmap()

// Large enough for a focused home screen card (128 dp × 1.1 at 2 px per dp).
private const val BANNER_WIDTH = 320
private const val BANNER_HEIGHT = 180
private const val ICON_SIZE = 192
