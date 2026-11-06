package io.github.sunckist.tvhome

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import io.github.sunckist.tvhome.ui.HomeScreen
import io.github.sunckist.tvhome.ui.TvHomeTheme

class MainActivity : ComponentActivity() {

    // Bumped on every resume so the app list picks up installs and uninstalls.
    private var resumeCount by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // This is the home screen, so Back has nowhere to go.
        onBackPressedDispatcher.addCallback(this) {}
        setContent {
            TvHomeTheme {
                HomeScreen(refreshKey = resumeCount)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeCount++
    }
}
