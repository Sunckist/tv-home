package io.github.sunckist.tvhome.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.sunckist.tvhome.R
import io.github.sunckist.tvhome.apps.TvApp
import io.github.sunckist.tvhome.apps.cachedAllTvApps
import io.github.sunckist.tvhome.apps.loadAllTvApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Lets the user pick which apps the home screen shows, and in what order. */
@Composable
fun SettingsScreen(
    shownApps: List<String>,
    onShownAppsChange: (List<String>) -> Unit,
    onDone: () -> Unit,
) {
    BackHandler(onBack = onDone)

    val context = LocalContext.current
    val allApps by produceState(initialValue = cachedAllTvApps()) {
        value = withContext(Dispatchers.IO) { loadAllTvApps(context) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(BackgroundBrush),
    ) {
        Row(Modifier.padding(horizontal = SAFE_MARGIN, vertical = 32.dp)) {
            Column(Modifier.width(280.dp)) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.settings_help),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(48.dp))
            when (val apps = allApps) {
                null -> Text(
                    text = stringResource(R.string.loading),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> AppChoiceList(apps, shownApps, onShownAppsChange)
            }
        }
    }
}

@Composable
private fun AppChoiceList(
    apps: List<TvApp>,
    shownApps: List<String>,
    onShownAppsChange: (List<String>) -> Unit,
) {
    val installed = apps.associateBy { it.packageName }
    val shown = shownApps.mapNotNull { installed[it] }
    val hidden = apps.filter { it.packageName !in shownApps }

    // Apps that are chosen but not installed right now keep their place at the end,
    // so they come back if they're reinstalled.
    val notInstalled = shownApps.filter { it !in installed }
    fun update(visibleShown: List<TvApp>) =
        onShownAppsChange(visibleShown.map { it.packageName } + notInstalled)

    // The row that should get focus next: the first app when the screen opens, and an app
    // that was just shown or hidden, so focus follows it to its new section.
    var focusTarget by remember {
        mutableStateOf((shown + hidden).firstOrNull()?.let { FocusTarget(it.packageName, it in shown) })
    }
    fun toggle(app: TvApp, isShown: Boolean, newShown: List<TvApp>) {
        focusTarget = FocusTarget(app.packageName, !isShown)
        update(newShown)
    }

    // A moved row keeps focus on its arrow button but the list doesn't follow it by itself.
    var movedApp by remember { mutableStateOf<String?>(null) }
    fun move(app: TvApp, from: Int, to: Int) {
        movedApp = app.packageName
        update(shown.swap(from, to))
    }

    // Item positions: section title, shown apps (or an "empty" note), section title, hidden apps.
    val firstShownIndex = 1
    val firstHiddenIndex = firstShownIndex + shown.size.coerceAtLeast(1) + 1
    val listState = rememberLazyListState()
    LaunchedEffect(focusTarget, shown, hidden) {
        val target = focusTarget ?: return@LaunchedEffect
        val index = if (target.isShown) {
            shown.indexOfFirst { it.packageName == target.packageName }
                .takeIf { it >= 0 }?.plus(firstShownIndex)
        } else {
            hidden.indexOfFirst { it.packageName == target.packageName }
                .takeIf { it >= 0 }?.plus(firstHiddenIndex)
        } ?: return@LaunchedEffect
        // Lazy rows only exist on screen, so bring the row into view before it can take focus.
        listState.bringIntoView(index)
    }
    LaunchedEffect(shown, movedApp) {
        val index = shown.indexOfFirst { it.packageName == movedApp }
        if (index >= 0) listState.bringIntoView(index + firstShownIndex)
    }

    @Composable
    fun takesFocus(app: TvApp, isShown: Boolean) = focusTarget == FocusTarget(app.packageName, isShown)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "shown-title") {
            SectionTitle(stringResource(R.string.settings_section_shown))
        }
        if (shown.isEmpty()) {
            item(key = "shown-empty") {
                Text(
                    text = stringResource(R.string.settings_none_shown),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        itemsIndexed(shown, key = { _, app -> app.packageName }) { index, app ->
            AppChoiceRow(
                app = app,
                isShown = true,
                takeFocus = takesFocus(app, isShown = true),
                onFocusTaken = { focusTarget = null },
                onToggle = { toggle(app, isShown = true, shown - app) },
                onMoveUp = if (index > 0) {
                    { move(app, index, index - 1) }
                } else null,
                onMoveDown = if (index < shown.lastIndex) {
                    { move(app, index, index + 1) }
                } else null,
            )
        }
        item(key = "hidden-title") {
            SectionTitle(stringResource(R.string.settings_section_hidden))
        }
        items(hidden, key = { it.packageName }) { app ->
            AppChoiceRow(
                app = app,
                isShown = false,
                takeFocus = takesFocus(app, isShown = false),
                onFocusTaken = { focusTarget = null },
                onToggle = { toggle(app, isShown = false, shown + app) },
            )
        }
    }
}

/** A row to focus. [isShown] tells which section it must be in, since the list updates a moment after a toggle. */
private data class FocusTarget(val packageName: String, val isShown: Boolean)

/** Scrolls just enough to show the item at [index] in full. */
private suspend fun LazyListState.bringIntoView(index: Int) {
    withFrameNanos {} // Let the list lay out its latest contents first.
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index }
    when {
        item == null -> scrollToItem(index)
        item.offset < info.viewportStartOffset ->
            animateScrollBy((item.offset - info.viewportStartOffset).toFloat())
        item.offset + item.size > info.viewportEndOffset ->
            animateScrollBy((item.offset + item.size - info.viewportEndOffset).toFloat())
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun AppChoiceRow(
    app: TvApp,
    isShown: Boolean,
    takeFocus: Boolean,
    onFocusTaken: () -> Unit,
    onToggle: () -> Unit,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(takeFocus) {
        if (takeFocus) {
            focusRequester.requestFocus()
            onFocusTaken()
        }
    }

    Row(
        modifier = Modifier.width(ROW_WIDTH),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ListItem(
            selected = false,
            onClick = onToggle,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            // Growing on focus would make the row overlap its move buttons.
            scale = ListItemDefaults.scale(focusedScale = 1f),
            leadingContent = {
                AppImage(
                    app = app,
                    modifier = Modifier
                        .size(width = 64.dp, height = 36.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            },
            headlineContent = {
                Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            trailingContent = {
                // Follows the row's content colour, which turns dark when the row is focused.
                val color = LocalContentColor.current
                Text(
                    text = stringResource(if (isShown) R.string.app_shown else R.string.app_hidden),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isShown) FontWeight.Bold else FontWeight.Normal,
                    color = if (isShown) color else color.copy(alpha = 0.6f),
                )
            },
        )
        if (isShown) {
            MoveButton(R.drawable.ic_arrow_up, R.string.move_up, onMoveUp)
            MoveButton(R.drawable.ic_arrow_down, R.string.move_down, onMoveDown)
        } else {
            // Keep hidden rows as wide as shown ones.
            Spacer(Modifier.width(MOVE_BUTTON_SIZE * 2 + 8.dp))
        }
    }
}

@Composable
private fun MoveButton(icon: Int, label: Int, onClick: (() -> Unit)?) {
    IconButton(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = Modifier.size(MOVE_BUTTON_SIZE),
    ) {
        Icon(painter = painterResource(icon), contentDescription = stringResource(label))
    }
}

private fun <T> List<T>.swap(i: Int, j: Int): List<T> =
    toMutableList().also { it[i] = this[j]; it[j] = this[i] }

private val ROW_WIDTH = 560.dp
private val MOVE_BUTTON_SIZE = 40.dp
