package io.github.sunckist.tvhome.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.sunckist.tvhome.R
import io.github.sunckist.tvhome.apps.TvApp
import io.github.sunckist.tvhome.apps.cachedAllTvApps
import io.github.sunckist.tvhome.apps.cachedTvApps
import io.github.sunckist.tvhome.apps.loadAllTvApps
import io.github.sunckist.tvhome.apps.loadTvApps
import io.github.sunckist.tvhome.photos.PhotoLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    refreshKey: Int,
    shownApps: List<String>,
    onShownAppsChange: (List<String>) -> Unit,
) {
    val context = LocalContext.current
    // Show the apps as last loaded right away, then check for installs and updates.
    val apps by produceState(initialValue = cachedTvApps(shownApps), refreshKey, shownApps) {
        value = cachedTvApps(shownApps) ?: value
        value = withContext(Dispatchers.IO) { loadTvApps(context, shownApps) }
    }

    // The hidden settings button below the apps starts editing. While editing, OK lifts an
    // app; left and right move a lifted app, OK puts it down and Back puts it back where it
    // was. Down selects the trash below a lifted app, where OK removes it, after asking. The
    // add card adds an app. Back, or the back button at the bottom, ends editing.
    var editing by remember { mutableStateOf(false) }
    var lifted by remember { mutableStateOf<String?>(null) }
    var trashSelected by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    // The app waiting for the user to confirm its removal.
    var removing by remember { mutableStateOf<TvApp?>(null) }
    // The apps as arranged by editing, kept until the stored choice has caught up so they
    // don't jump back for a moment.
    var editedApps by remember { mutableStateOf<List<TvApp>?>(null) }
    LaunchedEffect(apps) { if (!editing) editedApps = null }
    val shown = editedApps ?: apps
    // The order from before the lifted app was picked up, to go back to if the move is cancelled.
    var orderBeforeLift by remember { mutableStateOf<List<TvApp>?>(null) }

    // The key of the card to focus, for when cards come and go.
    var focusKey by remember { mutableStateOf<String?>(null) }
    var focusTick by remember { mutableIntStateOf(0) }
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    fun focusOn(key: String) {
        focusKey = key
        focusTick++
    }

    // The focused card or button on the home screen, which an OK press acts on.
    var focusedKey by remember { mutableStateOf<String?>(null) }
    // The settings button below the apps is reached in two steps: down from the bottom row
    // shows it, and down again moves to it. Up or Back hides it again.
    var settingsShown by remember { mutableStateOf(false) }
    // The last focused card, to go back to when the settings button hides.
    var lastCardKey by remember { mutableStateOf<String?>(null) }
    // OK presses are handled here rather than by the cards, which got out of step when some
    // presses were taken before they saw them. A press counts from when OK goes down here,
    // and acts when it's released.
    var pressing by remember { mutableStateOf(false) }

    fun save(list: List<TvApp>) {
        editedApps = list
        val names = list.map { it.packageName }
        val loaded = apps.orEmpty().mapTo(HashSet()) { it.packageName }
        // Chosen apps that aren't installed right now keep their place at the end.
        onShownAppsChange(names + shownApps.filter { it !in loaded && it !in names })
    }

    fun startEditing() {
        editedApps = shown
        editing = true
        settingsShown = false
        // The settings button goes away while editing, so the first card takes the focus.
        focusOn(shown?.firstOrNull()?.packageName ?: ADD_CARD_KEY)
    }

    fun lift(app: TvApp) {
        editedApps = shown
        orderBeforeLift = shown
        lifted = app.packageName
        trashSelected = false
    }

    fun cancelLift() {
        // The app glides back to where it came from; nothing was saved while it moved.
        editedApps = orderBeforeLift
        lifted = null
        trashSelected = false
    }

    fun putDown() {
        lifted ?: return
        lifted = null
        trashSelected = false
        editedApps?.let(::save)
    }

    fun move(step: Int) {
        val list = editedApps ?: return
        val app = list.find { it.packageName == lifted } ?: return
        editedApps = moved(list, app, step)
    }

    fun remove(app: TvApp) {
        removing = null
        lifted = null
        trashSelected = false
        // Keeps where the other apps were moved to while this one was lifted.
        val list = shown.orEmpty()
        val index = list.indexOf(app)
        val rest = list - app
        save(rest)
        // The card that slides into its place takes the focus.
        focusOn(rest.getOrNull(index)?.packageName ?: ADD_CARD_KEY)
    }

    fun add(app: TvApp) {
        save(shown.orEmpty() + app)
        picking = false
        focusOn(app.packageName)
    }

    fun endEditing() {
        putDown()
        // The back button goes away, so the first card takes the focus.
        if (editing) focusOn(shown?.firstOrNull()?.packageName ?: ADD_CARD_KEY)
        editing = false
        picking = false
        removing = null
    }

    // Back cancels moving an app, and otherwise ends editing.
    BackHandler(enabled = editing && !picking) {
        if (lifted != null) cancelLift() else endEditing()
    }

    fun hideSettings() {
        settingsShown = false
        if (focusedKey == SETTINGS_KEY) focusOn(lastCardKey ?: shown?.firstOrNull()?.packageName ?: ADD_CARD_KEY)
    }
    BackHandler(enabled = settingsShown && !editing, onBack = ::hideSettings)

    // Pressing Home or coming back to the TV leaves editing.
    LaunchedEffect(refreshKey) {
        endEditing()
        hideSettings()
    }

    val photos by PhotoLibrary.photos.collectAsState()
    LaunchedEffect(refreshKey) { PhotoLibrary.refresh(context) }

    // While there are photos to look at, the apps dock out of sight after a while without
    // key presses. The next key press only brings them back.
    var keyPresses by remember { mutableIntStateOf(0) }
    var docked by remember { mutableStateOf(false) }
    var swallowedKey by remember { mutableStateOf<Key?>(null) }
    LaunchedEffect(keyPresses, refreshKey, photos.isNotEmpty(), editing) {
        docked = false
        if (photos.isEmpty() || editing) return@LaunchedEffect
        delay(DOCK_DELAY_MS)
        docked = true
        hideSettings()
    }
    val dockProgress by animateFloatAsState(
        targetValue = if (docked) 1f else 0f,
        animationSpec = tween(DOCK_ANIMATION_MS),
        label = "dock",
    )
    // Editing and adding apps happen over a dimmed background.
    val dim by animateFloatAsState(if (editing || picking) 1f else 0f, label = "dim")
    val settingsReveal by animateFloatAsState(
        if (settingsShown && !editing) 1f else 0f,
        label = "settingsReveal",
    )

    fun onPress(key: String?) {
        val app = shown?.find { it.packageName == key }
        when {
            lifted != null && trashSelected -> removing = shown?.find { it.packageName == lifted }
            lifted != null -> putDown()
            key == SETTINGS_KEY -> startEditing()
            key == BACK_KEY -> endEditing()
            key == ADD_CARD_KEY -> picking = true
            app == null -> Unit
            editing -> lift(app)
            else -> try {
                context.startActivity(app.launchIntent)
            } catch (_: ActivityNotFoundException) {
                // The app was removed after the list was loaded; the next refresh drops it.
            }
        }
    }

    fun onKey(event: KeyEvent): Boolean {
        keyPresses++
        if (event.type == KeyEventType.KeyDown && docked) {
            docked = false
            swallowedKey = event.key
            return true
        }
        if (event.type == KeyEventType.KeyUp && event.key == swallowedKey) {
            swallowedKey = null
            return true
        }
        // The list of apps to add handles its own keys.
        if (picking) return false

        if (!editing && event.key in ArrowKeys) {
            val keys = shown.orEmpty().map { it.packageName } +
                if (shown.isNullOrEmpty()) listOf(ADD_CARD_KEY) else emptyList()
            val index = keys.indexOf(focusedKey)
            val inBottomRow = index >= 0 && index / APPS_PER_ROW == keys.lastIndex / APPS_PER_ROW
            when {
                // The first step: show the settings button, but stay on the app.
                event.key == Key.DirectionDown && inBottomRow && !settingsShown -> {
                    if (event.type == KeyEventType.KeyDown) settingsShown = true
                    return true
                }
                event.key == Key.DirectionUp && settingsShown && focusedKey != SETTINGS_KEY -> {
                    if (event.type == KeyEventType.KeyDown) settingsShown = false
                    return true
                }
                // Up from the settings button hides it again, back on the app it was reached from.
                event.key == Key.DirectionUp && focusedKey == SETTINGS_KEY -> {
                    if (event.type == KeyEventType.KeyDown) hideSettings()
                    return true
                }
            }
        }

        if (lifted != null && event.type == KeyEventType.KeyDown) {
            when (event.key) {
                // Apps only move sideways, from row to row, which frees down for the trash.
                // From the trash, any arrow but down goes back to the app.
                Key.DirectionLeft -> if (trashSelected) trashSelected = false else move(-1)
                Key.DirectionRight -> if (trashSelected) trashSelected = false else move(1)
                Key.DirectionUp -> trashSelected = false
                Key.DirectionDown -> trashSelected = true
                else -> Unit
            }
            if (event.key in ArrowKeys) return true
        }

        if (event.key !in ConfirmKeys) return false
        when (event.type) {
            KeyEventType.KeyDown -> if (event.nativeKeyEvent.repeatCount == 0) pressing = true
            KeyEventType.KeyUp -> {
                if (pressing) onPress(focusedKey)
                pressing = false
            }
        }
        return true
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(BackgroundBrush)
            .onPreviewKeyEvent(::onKey),
    ) {
        if (photos.isNotEmpty()) {
            Slideshow(photos, Modifier.fillMaxSize())
            // Soft shade behind the clock, so it stays readable on bright photos without
            // darkening the whole top edge.
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(
                            Brush.radialGradient(
                                colorStops = CornerShade,
                                center = Offset((SAFE_MARGIN + 60.dp).toPx(), 56.dp.toPx()),
                                radius = 240.dp.toPx(),
                            ),
                        )
                    },
            )
            // Darkens the bottom so the apps stay readable on any photo.
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 1f - dockProgress }
                    .background(BottomScrim),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = dim }
                .background(Color.Black.copy(alpha = 0.75f)),
        )

        if (picking) {
            AppPicker(
                excluded = shown.orEmpty().mapTo(HashSet()) { it.packageName },
                onPick = ::add,
                onCancel = {
                    picking = false
                    focusOn(ADD_CARD_KEY)
                },
            )
            return@Box
        }

        Column(Modifier.padding(vertical = 32.dp)) {
            Clock(Modifier.padding(horizontal = SAFE_MARGIN))
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.graphicsLayer {
                    // Slides below the bottom edge of the screen, past the column's padding.
                    // Until the settings button is reached, the column also sits lower by
                    // the button's height, hiding the button below the apps.
                    val settingsHidden = if (editing) 0f else (1f - settingsReveal) * SETTINGS_AREA.toPx()
                    translationY = dockProgress * (size.height + 32.dp.toPx()) + settingsHidden
                    alpha = 1f - dockProgress
                },
            ) {
                when {
                    shown == null -> StatusText(stringResource(R.string.loading))
                    editing -> Text(
                        text = stringResource(R.string.edit_title),
                        style = MaterialTheme.typography.titleLarge.copy(shadow = TextShadow),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    )
                    shown.isEmpty() -> StatusText(stringResource(R.string.no_apps))
                }
                if (shown != null) {
                    AppGrid(
                        apps = shown,
                        lifted = lifted,
                        showAddCard = editing || shown.isEmpty(),
                        trashSelected = trashSelected,
                        requesterFor = { key -> focusRequesters.getOrPut(key) { FocusRequester() } },
                        focusKey = focusKey,
                        focusTick = focusTick,
                        onFocused = {
                            focusedKey = it
                            lastCardKey = it
                        },
                        onPress = ::onPress,
                    )
                }
                // The same place holds the hidden settings button, and the back button that
                // ends editing, which always shows.
                val bottomKey = if (editing) BACK_KEY else SETTINGS_KEY
                key(bottomKey) {
                    BottomButton(
                        icon = if (editing) R.drawable.ic_back else R.drawable.ic_settings,
                        description = stringResource(if (editing) R.string.done else R.string.edit_home),
                        reveal = if (editing) 1f else settingsReveal,
                        hint = if (editing) 0f else 1f - settingsReveal,
                        onFocused = { focusedKey = bottomKey },
                        onPress = { onPress(bottomKey) },
                    )
                }
            }
        }
    }

    removing?.let { app ->
        RemoveDialog(
            app = app,
            onConfirm = { remove(app) },
            onDismiss = { removing = null },
        )
    }
}

/**
 * The button below the apps. Outside editing it opens editing, and sits hidden until the
 * arrows reach it, pushing the apps up. While editing it ends editing.
 */
@Composable
private fun BottomButton(
    @DrawableRes icon: Int,
    description: String,
    reveal: Float,
    hint: Float,
    onFocused: () -> Unit,
    onPress: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxWidth()
            .height(SETTINGS_AREA)
            // Clear of the trash below a lifted app in the last row.
            .padding(top = SETTINGS_GAP),
    ) {
        // While the button is hidden, only the top of this area shows below the apps: a small
        // arrow there hints that there's more below.
        Icon(
            painter = painterResource(R.drawable.ic_chevron),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.5f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = -SETTINGS_GAP)
                .size(16.dp)
                .rotate(270f)
                .graphicsLayer { alpha = hint }
                .dropShadow(CircleShape, Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.4f))),
        )
        // Glows when focused, like the app cards.
        val interactionSource = remember { MutableInteractionSource() }
        val isFocused by interactionSource.collectIsFocusedAsState()
        val glow by animateColorAsState(
            if (isFocused) Color.White.copy(alpha = 0.4f) else Color.Transparent,
            label = "buttonGlow",
        )
        IconButton(
            // OK is handled by the home screen, like for the cards.
            onClick = onPress,
            interactionSource = interactionSource,
            modifier = Modifier
                .size(36.dp)
                .graphicsLayer { alpha = reveal }
                .dropShadow(CircleShape, Shadow(radius = 14.dp, color = glow))
                .onFocusChanged { if (it.isFocused) onFocused() },
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = description,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Asks before removing [app] from the home screen. Cancel has the focus, to be safe. */
@Composable
private fun RemoveDialog(app: TvApp, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        // The dialog opens while OK is still held from the press that asked for it. Ignore
        // that press until OK is pressed anew, so it can't click a button by itself.
        var ready by remember { mutableStateOf(false) }
        val cancelButton = remember { FocusRequester() }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .onPreviewKeyEvent { event ->
                    when {
                        ready || event.key !in ConfirmKeys -> false
                        event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0 -> {
                            ready = true
                            false
                        }
                        else -> true
                    }
                }
                .width(300.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                .padding(20.dp),
        ) {
            AppImage(
                app,
                Modifier
                    .width(80.dp)
                    .aspectRatio(16f / 9f)
                    .clip(CardShape),
            )
            Text(
                text = stringResource(R.string.remove_question, app.label),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 14.dp, bottom = 16.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogButton(
                    text = stringResource(R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(cancelButton),
                )
                DialogButton(text = stringResource(R.string.remove), onClick = onConfirm)
            }
        }
        LaunchedEffect(Unit) { cancelButton.requestFocus() }
    }
}

@Composable
private fun DialogButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

/** [list] with [item] moved [step] places, if there's room. */
private fun <T> moved(list: List<T>, item: T, step: Int): List<T> {
    val from = list.indexOf(item)
    val to = from + step
    if (from < 0 || to !in list.indices) return list
    return list.toMutableList().apply {
        removeAt(from)
        add(to, item)
    }
}

@Composable
private fun StatusText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(shadow = TextShadow),
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SAFE_MARGIN),
    )
}

/**
 * The apps in centred rows of at most [APPS_PER_ROW], filled from the top, followed by a
 * card for adding apps when [showAddCard] is set. The lifted app has arrows beside it
 * towards where it can move, and a trash below it. The cards glide to their new places
 * when the order changes, so a moved app is easy to follow.
 */
@Composable
private fun AppGrid(
    apps: List<TvApp>,
    lifted: String?,
    showAddCard: Boolean,
    trashSelected: Boolean,
    requesterFor: (String) -> FocusRequester,
    focusKey: String?,
    focusTick: Int,
    onFocused: (String) -> Unit,
    onPress: (String) -> Unit,
) {
    // The places in the grid, in order.
    val slots = apps.map { it.packageName } + if (showAddCard) listOf(ADD_CARD_KEY) else emptyList()
    val rows = (slots.size + APPS_PER_ROW - 1) / APPS_PER_ROW
    val density = LocalDensity.current

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp, horizontal = SAFE_MARGIN)
            .height(CARD_HEIGHT * rows + CARD_SPACING * (rows - 1).coerceAtLeast(0)),
    ) {
        /** Where the card in [slot] goes, gliding there when it changes. */
        @Composable
        fun placeOf(slot: Int): IntOffset {
            val row = slot / APPS_PER_ROW
            val column = slot % APPS_PER_ROW
            val inRow = minOf(APPS_PER_ROW, slots.size - row * APPS_PER_ROW)
            val rowWidth = CARD_WIDTH * inRow + CARD_SPACING * (inRow - 1)
            val target = with(density) {
                IntOffset(
                    x = ((maxWidth - rowWidth) / 2 + (CARD_WIDTH + CARD_SPACING) * column).roundToPx(),
                    y = ((CARD_HEIGHT + CARD_SPACING) * row).roundToPx(),
                )
            }
            val position by animateIntOffsetAsState(
                targetValue = target,
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntOffset.VisibilityThreshold,
                ),
                label = "cardPosition",
            )
            return position
        }

        // Every card stays the same node wherever it moves, so it can glide there and keep
        // its focus.
        apps.forEach { app ->
            key(app.packageName) {
                val isLifted = app.packageName == lifted
                val slot = slots.indexOf(app.packageName)
                val position = placeOf(slot)
                GridCard(
                    onClick = { onPress(app.packageName) },
                    modifier = Modifier
                        .offset { position }
                        .focusRequester(requesterFor(app.packageName))
                        .onFocusChanged { if (it.isFocused) onFocused(app.packageName) }
                        // The lifted card passes over the others.
                        .zIndex(if (isLifted) 1f else 0f),
                    isLifted = isLifted && !trashSelected,
                    // The trash below it glows instead.
                    glows = !(isLifted && trashSelected),
                    isDimmed = lifted != null && !isLifted,
                ) {
                    AppImage(app, Modifier.fillMaxSize())
                }
                if (isLifted) {
                    LiftedControls(
                        canMoveLeft = slot > 0,
                        canMoveRight = slot < apps.lastIndex,
                        trashSelected = trashSelected,
                        trashDescription = stringResource(R.string.remove_app, app.label),
                        modifier = Modifier
                            .offset { position }
                            .zIndex(2f),
                    )
                }
            }
        }
        if (showAddCard) {
            key(ADD_CARD_KEY) {
                val position = placeOf(slots.indexOf(ADD_CARD_KEY))
                GridCard(
                    onClick = { onPress(ADD_CARD_KEY) },
                    modifier = Modifier
                        .offset { position }
                        .focusRequester(requesterFor(ADD_CARD_KEY))
                        .onFocusChanged { if (it.isFocused) onFocused(ADD_CARD_KEY) },
                ) {
                    AddCardContent()
                }
            }
        }
    }

    LaunchedEffect(focusTick) {
        val focusable = apps.map { it.packageName } + if (showAddCard) listOf(ADD_CARD_KEY) else emptyList()
        val key = focusKey?.takeIf { it in focusable } ?: focusable.firstOrNull() ?: return@LaunchedEffect
        try {
            requesterFor(key).requestFocus()
        } catch (_: IllegalStateException) {
            // The card isn't laid out yet; focus stays where it was.
        }
    }
}

/**
 * Around a lifted card: arrows beside it towards each side it can move to, and the trash
 * below it, which down selects. The focus stays on the card; the trash only looks selected.
 */
@Composable
private fun LiftedControls(
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    trashSelected: Boolean,
    trashDescription: String,
    modifier: Modifier = Modifier,
) {
    val trashScale by animateFloatAsState(if (trashSelected) 1.25f else 1f, label = "trashScale")
    // Grey like the back button below the apps, until selected. The colours switch at once:
    // fading both the background and the icon passes through a muddy in-between.
    val trashColor = if (trashSelected) Color.White else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
    val trashTint = if (trashSelected) Color.Black else Color.White
    val trashGlow by animateColorAsState(
        if (trashSelected) Color.White.copy(alpha = 0.5f) else Color.Black.copy(alpha = 0.5f),
        label = "trashGlow",
    )
    val trashGlowRadius by animateDpAsState(if (trashSelected) 12.dp else 6.dp, label = "trashGlowRadius")

    Box(
        modifier
            .width(CARD_WIDTH)
            .height(CARD_HEIGHT),
    ) {
        // Just outside the lifted card, which is scaled up from this size.
        val sideGap = CARD_WIDTH * (LIFTED_SCALE - 1) / 2 + ARROW_SIZE / 2 + 8.dp
        if (canMoveLeft) Arrow(0f, Modifier.align(Alignment.CenterStart).offset(x = -sideGap))
        if (canMoveRight) Arrow(180f, Modifier.align(Alignment.CenterEnd).offset(x = sideGap))

        val belowCard = CARD_HEIGHT * (LIFTED_SCALE - 1) / 2 + TRASH_GAP + TRASH_SIZE / 2
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = belowCard)
                .size(TRASH_SIZE)
                .graphicsLayer {
                    scaleX = trashScale
                    scaleY = trashScale
                }
                // Takes over the glow from the app while selected.
                .dropShadow(CircleShape, Shadow(radius = trashGlowRadius, color = trashGlow))
                // A tight dark edge keeps the white trash apart from white banners like Netflix's.
                .dropShadow(CircleShape, Shadow(radius = 3.dp, color = Color.Black.copy(alpha = 0.6f)))
                .background(trashColor, CircleShape),
        ) {
            Icon(
                // The lid opens when the trash is selected.
                painter = painterResource(if (trashSelected) R.drawable.ic_delete_open else R.drawable.ic_delete),
                contentDescription = trashDescription,
                tint = trashTint,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

/** A chevron pointing left, turned by [degrees]. */
@Composable
private fun Arrow(degrees: Float, modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(R.drawable.ic_chevron),
        contentDescription = null,
        tint = Color.White,
        modifier = modifier
            .size(ARROW_SIZE)
            .rotate(degrees)
            .dropShadow(CircleShape, Shadow(radius = 6.dp, color = Color.Black.copy(alpha = 0.5f))),
    )
}

/** The installed apps that aren't on the home screen yet, to pick one to add. */
@Composable
private fun AppPicker(excluded: Set<String>, onPick: (TvApp) -> Unit, onCancel: () -> Unit) {
    BackHandler(onBack = onCancel)

    val context = LocalContext.current
    val allApps by produceState(initialValue = cachedAllTvApps()) {
        value = withContext(Dispatchers.IO) { loadAllTvApps(context) }
    }
    val choices = allApps?.filter { it.packageName !in excluded }
    val firstChoice = remember { FocusRequester() }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = SAFE_MARGIN, vertical = 32.dp),
    ) {
        Text(
            text = stringResource(R.string.picker_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        when {
            choices == null -> Text(stringResource(R.string.loading))
            choices.isEmpty() -> Text(stringResource(R.string.picker_empty))
            // Not a lazy grid: its cards would appear a moment after the first one is asked
            // to take the focus, which then lands on a random card instead.
            else -> Column(
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp),
            ) {
                choices.chunked(APPS_PER_ROW).forEachIndexed { rowIndex, row ->
                    Row {
                        row.forEachIndexed { index, app ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f),
                            ) {
                                GridCard(
                                    onClick = { onPick(app) },
                                    modifier = if (rowIndex == 0 && index == 0) {
                                        Modifier.focusRequester(firstChoice)
                                    } else {
                                        Modifier
                                    },
                                ) {
                                    AppImage(app, Modifier.fillMaxSize())
                                }
                                // Not every app's picture shows its name.
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .width(CARD_WIDTH)
                                        .padding(top = 10.dp),
                                )
                            }
                        }
                        // Keeps the cards of a short last row in their columns.
                        repeat(APPS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    val hasChoices = !choices.isNullOrEmpty()
    LaunchedEffect(hasChoices) { if (hasChoices) firstChoice.requestFocus() }
}

@Composable
private fun GridCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLifted: Boolean = false,
    isDimmed: Boolean = false,
    glows: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    // The focused card stands out by size rather than a border, which would disappear
    // against white banners such as Netflix's. The card is scaled here instead of by Card
    // itself, so its shadow grows along with it.
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        when {
            isLifted -> LIFTED_SCALE
            isFocused -> FOCUSED_SCALE
            else -> 1f
        },
        label = "cardScale",
    )
    // A light glow marks the focused card; the others get a dark shadow.
    val shadowColor by animateColorAsState(
        when {
            !glows -> Color.Black.copy(alpha = 0.6f)
            isLifted -> Color.White.copy(alpha = 0.6f)
            isFocused -> Color.White.copy(alpha = 0.4f)
            else -> Color.Black.copy(alpha = 0.6f)
        },
        label = "cardShadow",
    )
    // The glow is kept tight so it stays in the gap and doesn't spill onto the neighbours.
    val shadowRadius by animateDpAsState(if (isFocused) 14.dp else 16.dp, label = "cardShadowRadius")
    // While an app is being moved, the others fade back.
    val opacity by animateFloatAsState(if (isDimmed) 0.5f else 1f, label = "cardOpacity")

    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .width(CARD_WIDTH)
            .aspectRatio(16f / 9f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = opacity
            }
            // Sets the cards apart from bright slideshow photos.
            .dropShadow(CardShape, Shadow(radius = shadowRadius, color = shadowColor)),
        shape = CardDefaults.shape(CardShape),
        scale = CardDefaults.scale(focusedScale = 1f),
        border = CardDefaults.border(focusedBorder = Border.None),
        colors = CardDefaults.colors(
            containerColor = Color.Black.copy(alpha = 0.4f),
            focusedContainerColor = Color.Black.copy(alpha = 0.6f),
        ),
        content = { Box(Modifier.fillMaxSize(), content = content) },
    )
}

@Composable
private fun BoxScope.AddCardContent() {
    Icon(
        painter = painterResource(R.drawable.ic_add),
        contentDescription = stringResource(R.string.picker_title),
        tint = Color.White,
        modifier = Modifier
            .size(28.dp)
            .align(Alignment.Center),
    )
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

private const val ADD_CARD_KEY = "+"
private const val SETTINGS_KEY = "settings"
private const val BACK_KEY = "back"
private val ConfirmKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)
private val ArrowKeys = setOf(Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown)

private val CornerShade = arrayOf(
    0f to Color.Black.copy(alpha = 0.5f),
    0.5f to Color.Black.copy(alpha = 0.25f),
    1f to Color.Transparent,
)
private val BottomScrim = Brush.verticalGradient(
    0.55f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.8f),
)

private const val DOCK_DELAY_MS = 10_000L
private const val DOCK_ANIMATION_MS = 500


// Room for the settings button below the apps, revealed by moving down to it.
private val SETTINGS_GAP = 22.dp
private val SETTINGS_AREA = SETTINGS_GAP + 52.dp

// Spaced so a focused card doesn't overlap its neighbours.
private val CARD_WIDTH = 104.dp
private val CARD_HEIGHT = CARD_WIDTH * 9 / 16
private val CARD_SPACING = 28.dp
private const val APPS_PER_ROW = 6
private const val FOCUSED_SCALE = 1.2f
private const val LIFTED_SCALE = 1.2f
private val CardShape = RoundedCornerShape(8.dp)

// The trash below a lifted app.
private val TRASH_SIZE = 22.dp
private val TRASH_GAP = 4.dp
private val ARROW_SIZE = 18.dp
