package io.github.sunckist.tvhome

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.github.sunckist.tvhome.settings.AppSettings
import io.github.sunckist.tvhome.ui.HomeScreen
import io.github.sunckist.tvhome.ui.SettingsScreen
import io.github.sunckist.tvhome.ui.TvHomeTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    // Bumped on every resume so the app list picks up installs and uninstalls.
    private var resumeCount by mutableIntStateOf(0)
    private var showSettings by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // This is the home screen, so Back has nowhere to go.
        onBackPressedDispatcher.addCallback(this) {}

        val settings = AppSettings(applicationContext)
        setContent {
            TvHomeTheme {
                val scope = rememberCoroutineScope()
                // Null until the stored choice has been read; render nothing for that instant.
                val shownApps = settings.shownApps.collectAsState(initial = null).value
                    ?: return@TvHomeTheme

                if (showSettings) {
                    SettingsScreen(
                        shownApps = shownApps,
                        onShownAppsChange = { scope.launch { settings.setShownApps(it) } },
                        onDone = { showSettings = false },
                    )
                } else {
                    HomeScreen(
                        refreshKey = resumeCount,
                        shownApps = shownApps,
                        onOpenSettings = { showSettings = true },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeCount++
    }

    // The Home button always lands on the home screen, even from settings.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        showSettings = false
    }
}
