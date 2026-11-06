package io.github.sunckist.tvhome.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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

internal val BackgroundBrush = Brush.verticalGradient(
    listOf(Color(0xFF13233A), Color(0xFF070B12)),
)

// TVs may crop the screen edges (overscan), so keep content this far in from the sides.
internal val SAFE_MARGIN = 48.dp

@Composable
fun TvHomeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalContentColor provides colors.onSurface, content = content)
    }
}
