package io.github.sunckist.tvhome.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.sunckist.tvhome.photos.PhotoLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/** Shows [photos] one at a time, fading to the next every little while. */
@Composable
fun Slideshow(photos: List<File>, modifier: Modifier = Modifier) {
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(PHOTO_DURATION_MS)
            // Waits for the next frame, so the slideshow pauses while the screen isn't showing.
            withFrameNanos {}
            index++
        }
    }

    val photo = photos.getOrNull(index % photos.size.coerceAtLeast(1))
    val bitmap by produceState<ImageBitmap?>(initialValue = null, photo) {
        if (photo != null) {
            value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(photo.path)?.asImageBitmap() }
        }
    }

    Crossfade(targetState = bitmap, animationSpec = tween(FADE_MS), modifier = modifier, label = "slideshow") {
        if (it != null) Photo(it, Modifier.fillMaxSize())
    }
}

@Composable
private fun Photo(bitmap: ImageBitmap, modifier: Modifier) {
    if (bitmap.width >= bitmap.height * PhotoLibrary.PORTRAIT_RATIO) {
        Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    } else {
        // A portrait photo would lose most of itself if cropped to fill the screen. Show all
        // of it, over a blurred, darkened copy that fills the sides.
        Box(modifier) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(48.dp),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f)),
            )
            Image(bitmap, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
    }
}

private const val PHOTO_DURATION_MS = 20_000L
private const val FADE_MS = 1_500
