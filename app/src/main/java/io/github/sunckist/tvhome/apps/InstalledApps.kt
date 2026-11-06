package io.github.sunckist.tvhome.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class TvApp(
    val packageName: String,
    val label: String,
    /** The app's 16:9 banner, or its square icon when it has no banner. */
    val image: ImageBitmap,
    val isBanner: Boolean,
    val launchIntent: Intent,
)

/** The apps shown on the home screen, in display order. Apps that aren't installed are skipped. */
private val SHOWN_APPS = listOf(
    "com.netflix.ninja", // Netflix
    "se.svt.android.svtplay", // SVT Play
    "com.upst.hayu", // Hayu
    "com.disney.disneyplus", // Disney+
    "com.amazon.amazonvideo.livingroom", // Prime Video
    "com.google.android.youtube.tv", // YouTube
)

/** Lists the installed apps from [SHOWN_APPS], in that order. Slow: call off the main thread. */
fun loadTvApps(context: Context): List<TvApp> {
    val pm = context.packageManager
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)

    return pm.queryLeanbackActivities(query)
        .filter { it.activityInfo.packageName in SHOWN_APPS }
        .distinctBy { it.activityInfo.packageName }
        .sortedBy { SHOWN_APPS.indexOf(it.activityInfo.packageName) }
        .map { it.toTvApp(pm) }
}

@Suppress("DEPRECATION")
private fun PackageManager.queryLeanbackActivities(intent: Intent): List<ResolveInfo> =
    queryIntentActivities(intent, 0)

private fun ResolveInfo.toTvApp(pm: PackageManager): TvApp {
    val info = activityInfo
    val banner = info.loadBanner(pm) ?: info.applicationInfo.loadBanner(pm)
    val image = banner?.toImageBitmap(BANNER_WIDTH, BANNER_HEIGHT)
        ?: info.loadIcon(pm).toImageBitmap(ICON_SIZE, ICON_SIZE)

    val launchIntent = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        .setClassName(info.packageName, info.name)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    return TvApp(
        packageName = info.packageName,
        label = loadLabel(pm).toString(),
        image = image,
        isBanner = banner != null,
        launchIntent = launchIntent,
    )
}

// Some drawables report no intrinsic size, so always render at a fixed size.
private fun Drawable.toImageBitmap(width: Int, height: Int): ImageBitmap =
    toBitmap(width, height).asImageBitmap()

private const val BANNER_WIDTH = 640
private const val BANNER_HEIGHT = 360
private const val ICON_SIZE = 192
