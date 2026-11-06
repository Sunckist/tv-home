package io.github.sunckist.tvhome.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

private val SHOWN_APPS_KEY = stringPreferencesKey("shown_apps")

/** Shown until the user picks their own apps. */
private val DEFAULT_SHOWN_APPS = listOf(
    "com.netflix.ninja", // Netflix
    "se.svt.android.svtplay", // SVT Play
    "com.upst.hayu", // Hayu
    "com.disney.disneyplus", // Disney+
    "com.amazon.amazonvideo.livingroom", // Prime Video
    "com.google.android.youtube.tv", // YouTube
)

/** The user's choices, stored on the TV. */
class AppSettings(private val context: Context) {

    /** Package names of the apps on the home screen, in display order. */
    val shownApps: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val stored = prefs[SHOWN_APPS_KEY] ?: return@map DEFAULT_SHOWN_APPS
        if (stored.isEmpty()) emptyList() else stored.split(SEPARATOR)
    }

    suspend fun setShownApps(packageNames: List<String>) {
        context.dataStore.edit { it[SHOWN_APPS_KEY] = packageNames.joinToString(SEPARATOR) }
    }

    private companion object {
        // Package names can't contain commas.
        const val SEPARATOR = ","
    }
}
