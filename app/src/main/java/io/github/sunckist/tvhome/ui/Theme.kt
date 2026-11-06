package io.github.sunckist.tvhome.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

private val colors = darkColorScheme(
    primary = Color(0xFFF2B84B),
    background = Color(0xFF070B12),
    surface = Color(0xFF13233A),
    onSurface = Color(0xFFF1F4F8),
    onSurfaceVariant = Color(0xFFA9B4C4),
)

@Composable
fun TvHomeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalContentColor provides colors.onSurface, content = content)
    }
}
