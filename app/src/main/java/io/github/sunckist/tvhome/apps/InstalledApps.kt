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

data class TvApp(
    val packageName: String,
    val label: String,
    /** The app's 16:9 banner, or its square icon when it has no banner. */
    val image: ImageBitmap,
    val isBanner: Boolean,
    val launchIntent: Intent,
)

// Both loaders are slow (they render every banner): call them off the main thread.

/** The installed apps among [packageNames], in that order. */
fun loadTvApps(context: Context, packageNames: List<String>): List<TvApp> =
    queryTvApps(context)
        .filter { it.activityInfo.packageName in packageNames }
        .sortedBy { packageNames.indexOf(it.activityInfo.packageName) }
        .map { it.toTvApp(context.packageManager) }

/** Every app in the TV's own app list, sorted by name in the TV's language. */
fun loadAllTvApps(context: Context): List<TvApp> {
    val collator = Collator.getInstance()
    return queryTvApps(context)
        .map { it.toTvApp(context.packageManager) }
        .sortedWith(compareBy(collator) { it.label })
}

private fun queryTvApps(context: Context): List<ResolveInfo> {
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
    @Suppress("DEPRECATION")
    return context.packageManager.queryIntentActivities(query, 0)
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName }
}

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
