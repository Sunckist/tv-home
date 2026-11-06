package io.github.sunckist.tvhome.ui

import android.content.ActivityNotFoundException
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.sunckist.tvhome.R
import io.github.sunckist.tvhome.apps.TvApp
import io.github.sunckist.tvhome.apps.cachedTvApps
import io.github.sunckist.tvhome.apps.loadTvApps
import io.github.sunckist.tvhome.photos.PhotoLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(refreshKey: Int, shownApps: List<String>, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    // Show the apps as last loaded right away, then check for installs and updates.
    val apps by produceState(initialValue = cachedTvApps(shownApps), refreshKey, shownApps) {
        value = cachedTvApps(shownApps) ?: value
        value = withContext(Dispatchers.IO) { loadTvApps(context, shownApps) }
    }

    val photos by PhotoLibrary.photos.collectAsState()
    LaunchedEffect(refreshKey) { PhotoLibrary.refresh(context) }

    Box(
        Modifier
            .fillMaxSize()
            .background(BackgroundBrush),
    ) {
        if (photos.isNotEmpty()) {
            Slideshow(photos, Modifier.fillMaxSize())
            // Darkens the top and bottom so the clock and apps stay readable on any photo.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(PhotoScrim),
            )
        }
        Column(Modifier.padding(vertical = 32.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SAFE_MARGIN),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Clock()
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = stringResource(R.string.settings_title),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            when (val list = apps) {
                null -> StatusText(stringResource(R.string.loading))
                emptyList<TvApp>() -> StatusText(stringResource(R.string.no_apps))
                else -> AppRow(list)
            }
        }
    }
}

@Composable
private fun StatusText(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(horizontal = SAFE_MARGIN)
            .height(CARD_HEIGHT),
    )
}

@Composable
private fun AppRow(apps: List<TvApp>) {
    val context = LocalContext.current
    val firstCard = remember { FocusRequester() }

    // The row spans the full screen width so a focused, enlarged card is never clipped;
    // the safe margin is applied inside the row instead. The cards are centred while they fit.
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 16.dp, horizontal = SAFE_MARGIN),
        horizontalArrangement = Arrangement.spacedBy(CARD_SPACING, Alignment.CenterHorizontally),
    ) {
        itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
            val modifier = if (index == 0) Modifier.focusRequester(firstCard) else Modifier
            AppCard(
                app = app,
                modifier = modifier,
                onClick = {
                    try {
                        context.startActivity(app.launchIntent)
                    } catch (_: ActivityNotFoundException) {
                        // The app was removed after the list was loaded; the next refresh drops it.
                    }
                },
            )
            if (index == 0) {
                LaunchedEffect(Unit) { firstCard.requestFocus() }
            }
        }
    }
}

@Composable
private fun AppCard(
    app: TvApp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // The focused card stands out by size rather than a border, which would disappear
    // against white banners such as Netflix's. The card is scaled here instead of by Card
    // itself, so its shadow grows along with it.
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) FOCUSED_SCALE else 1f, label = "cardScale")

    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .width(CARD_WIDTH)
            .aspectRatio(16f / 9f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            // Sets the cards apart from bright slideshow photos.
            .dropShadow(CardShape, Shadow(radius = 16.dp, color = Color.Black.copy(alpha = 0.6f))),
        shape = CardDefaults.shape(CardShape),
        scale = CardDefaults.scale(focusedScale = 1f),
        border = CardDefaults.border(focusedBorder = Border.None),
    ) {
        AppImage(app, Modifier.fillMaxSize())
    }
}

/** The app's banner, or its icon centred on a plain background when it has no banner. */
@Composable
internal fun AppImage(app: TvApp, modifier: Modifier = Modifier) {
    if (app.isBanner) {
        Image(
            bitmap = app.image,
            contentDescription = app.label,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            modifier.background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = app.image,
                contentDescription = app.label,
                modifier = Modifier
                    .fillMaxSize(0.6f)
                    .aspectRatio(1f),
            )
        }
    }
}

private val PhotoScrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.65f),
    0.2f to Color.Black.copy(alpha = 0.4f),
    0.4f to Color.Transparent,
    0.55f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.8f),
)

// Spaced so a focused card doesn't overlap its neighbours.
private val CARD_WIDTH = 104.dp
private val CARD_SPACING = 16.dp
private val CARD_HEIGHT = CARD_WIDTH * 9 / 16
private const val FOCUSED_SCALE = 1.2f
private val CardShape = RoundedCornerShape(8.dp)
