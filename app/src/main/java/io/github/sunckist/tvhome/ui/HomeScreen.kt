package io.github.sunckist.tvhome.ui

import android.content.ActivityNotFoundException
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.sunckist.tvhome.R
import io.github.sunckist.tvhome.apps.TvApp
import io.github.sunckist.tvhome.apps.loadTvApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val backgroundBrush = Brush.verticalGradient(
    listOf(Color(0xFF13233A), Color(0xFF070B12)),
)

@Composable
fun HomeScreen(refreshKey: Int) {
    val context = LocalContext.current
    val apps by produceState<List<TvApp>?>(initialValue = null, refreshKey) {
        value = withContext(Dispatchers.IO) { loadTvApps(context) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(backgroundBrush),
    ) {
        Column(Modifier.padding(vertical = 32.dp)) {
            Clock(Modifier.padding(horizontal = SAFE_MARGIN))
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.apps_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = SAFE_MARGIN),
            )
            Spacer(Modifier.height(12.dp))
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
            .height(CARD_HEIGHT_WITH_LABEL),
    )
}

@Composable
private fun AppRow(apps: List<TvApp>) {
    val context = LocalContext.current
    val firstCard = remember { FocusRequester() }

    // The row spans the full screen width so a focused, enlarged card is never clipped;
    // the safe margin is applied inside the row instead.
    LazyRow(
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = SAFE_MARGIN),
        horizontalArrangement = Arrangement.spacedBy(CARD_SPACING),
    ) {
        itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
            val modifier = if (index == 0) Modifier.focusRequester(firstCard) else Modifier
            AppCard(app, modifier) {
                try {
                    context.startActivity(app.launchIntent)
                } catch (_: ActivityNotFoundException) {
                    // The app was removed after the list was loaded; the next refresh drops it.
                }
            }
            if (index == 0) {
                LaunchedEffect(Unit) { firstCard.requestFocus() }
            }
        }
    }
}

@Composable
private fun AppCard(app: TvApp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(Modifier.width(CARD_WIDTH)) {
        Card(
            onClick = onClick,
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            scale = CardDefaults.scale(focusedScale = 1.1f),
            border = CardDefaults.border(
                focusedBorder = Border(BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface)),
            ),
        ) {
            if (app.isBanner) {
                Image(
                    bitmap = app.image,
                    contentDescription = app.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = app.image,
                        contentDescription = app.label,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// TVs may crop the screen edges (overscan), so keep content this far in from the sides.
private val SAFE_MARGIN = 48.dp
// Sized so six cards fit across a 1080p TV screen (960 dp wide) inside the safe margins.
private val CARD_WIDTH = 128.dp
private val CARD_SPACING = 18.dp
private val CARD_HEIGHT_WITH_LABEL = 110.dp
