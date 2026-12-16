package com.niranjan.ninety.ui.designsystem

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*

@Composable
internal fun Modifier.softClick(
    level: Depth = Depth.R1, shape: Shape = CircleShape, enabled: Boolean = true,
    selectedState: Boolean? = null, feedback: Haptic? = Haptic.TapSoft,
    role: Role = Role.Button, actionLabel: String? = null, fill: Color? = null, action: () -> Unit
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val service = LocalHaptics.current
    val reduced = LocalReducedMotion.current
    val scale by animateFloatAsState(if (pressed && !reduced) Motion.pressScale else 1f,
        tween(if (pressed) Motion.instant else Motion.fast, easing = Motion.standard))
    return graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled) 1f else .5f }
        .then(if (fill != null) Modifier.background(fill, shape)
            else Modifier.neumorphic(if (enabled) level else Depth.Flat, shape, pressed))
        .then(if (focused) Modifier.border(Metrics.focusWidth, LocalPalette.current.accent, shape) else Modifier)
        .semantics { if (selectedState != null) selected = selectedState }
        .clickable(source, null, enabled, onClickLabel = actionLabel, role = role) {
            feedback?.let(service::play)
            action()
        }
}

@Composable
internal fun Segments(labels: List<String>, index: Int, modifier: Modifier = Modifier,
    icons: List<Int>? = null, tags: List<String>? = null, pagePosition: (() -> Float)? = null, onSelect: (Int) -> Unit) {
    val nav = icons != null
    val colors = if (nav) DarkPalette else LocalPalette.current
    val service = LocalHaptics.current
    val position = pagePosition ?: run {
        val animated = animateFloatAsState(index.toFloat(), tween(Motion.page, easing = Motion.standard))
        animated::value
    }
    val surface = if (nav) {
        Modifier.clip(CircleShape).background(LocalPalette.current.tile, CircleShape)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
    } else Modifier.neumorphic(Depth.I3, RoundedCornerShape(RadiusTokens.segmented))
    BoxWithConstraints(modifier.fillMaxWidth().then(surface)
        .padding(if (nav) Metrics.gap6 else Metrics.segmentPadding)) {
        val width = maxWidth / labels.size
        val height = if (nav) SizeTokens.navItem else SizeTokens.touchMin
        Box(Modifier.offset { androidx.compose.ui.unit.IntOffset((width * position()).roundToPx(), 0) }.width(width).height(height)
            .padding(horizontal = Metrics.focusOffset)
            .then(if (nav) Modifier.background(colors.shadowDark, CircleShape) else Modifier.neumorphic(Depth.R1, CircleShape)))
        Row {
            labels.forEachIndexed { i, label ->
                val active = index == i
                val tint by androidx.compose.animation.animateColorAsState(if (active) colors.accent else colors.mute,
                    tween(Motion.base))
                val source = remember { MutableInteractionSource() }
                val focused by source.collectIsFocusedAsState()
                val pressed by source.collectIsPressedAsState()
                val scale by animateFloatAsState(if (pressed && !LocalReducedMotion.current) Motion.pressScale else 1f,
                    tween(if (pressed) Motion.instant else Motion.fast))
                Box(Modifier.width(width).heightIn(min = height).graphicsLayer { scaleX = scale; scaleY = scale }
                    .then(if (focused) Modifier.border(Metrics.focusWidth, colors.accent, CircleShape) else Modifier)
                    .semantics {
                    selected = active
                    if (tags != null) testTag = tags[i]
                    if (nav) text = androidx.compose.ui.text.AnnotatedString(label)
                }.clickable(source, null, role = Role.Tab) {
                    if (!active || nav) {
                        if (!active) service.play(if (nav) Haptic.NavSelect else Haptic.Segment)
                        onSelect(i)
                    }
                }, contentAlignment = Alignment.Center) {
                    if (icons != null) Icon(androidx.compose.ui.res.painterResource(icons[i]), null, Modifier.size(Metrics.gap24), tint)
                    else Text(label, style = TypeTokens.label, color = tint)
                }
            }
        }
    }
}

@Composable
internal fun SoftSwitch(checked: Boolean, enabled: Boolean, label: String, change: (Boolean) -> Unit) {
    val offset by animateDpAsState(if (checked) SizeTokens.toggleKnob else Metrics.zero,
        tween(Motion.base, easing = Motion.spring))
    val color by androidx.compose.animation.animateColorAsState(if (checked) LocalPalette.current.accent else LocalPalette.current.mute,
        tween(Motion.base))
    Box(Modifier.size(SizeTokens.toggleW, SizeTokens.toggleH)
        .softClick(Depth.I2, enabled = enabled, role = Role.Switch,
            feedback = if (checked) Haptic.ToggleOff else Haptic.ToggleOn) { change(!checked) }
        .semantics { contentDescription = label; toggleableState = androidx.compose.ui.state.ToggleableState(checked) }.padding(Metrics.gap4)) {
        Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(offset.roundToPx(), 0) }.size(SizeTokens.toggleKnob).background(color, CircleShape))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SoftSheet(title: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = close, shape = NinetyDimensions.sheet,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LocalPalette.current.bg, scrimColor = LocalPalette.current.scrim) {
        Column(Modifier.fillMaxWidth().padding(horizontal = SpaceTokens.screenX).padding(bottom = Metrics.gap24),
            verticalArrangement = Arrangement.spacedBy(SpaceTokens.itemGap)) {
            Text(title, style = TypeTokens.rowTitle)
            content()
        }
    }
}

@Composable
internal fun SoftMenuItem(text: @Composable () -> Unit, onClick: () -> Unit, enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null) {
    val service = LocalHaptics.current
    DropdownMenuItem(text = text, leadingIcon = leadingIcon, enabled = enabled, onClick = {
        service.play(Haptic.TapSoft)
        onClick()
    })
}

@Composable
internal fun SoftBadge(checked: Boolean, absent: Boolean = false, label: String? = null) {
    val colors = LocalPalette.current
    Box(Modifier.size(SizeTokens.checkBadge).neumorphic(Depth.I2, CircleShape).semantics {
        if (label != null) contentDescription = label
    }, contentAlignment = Alignment.Center) {
        if (checked || absent) Icon(androidx.compose.ui.res.painterResource(if (absent)
            com.niranjan.ninety.R.drawable.ic_close else com.niranjan.ninety.R.drawable.ic_check),
            null, Modifier.size(Metrics.gap18), if (absent) colors.warn else colors.accent)
    }
}

@Composable
internal fun Modifier.enterItem(index: Int): Modifier {
    if (LocalReducedMotion.current) return this
    var shown by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!shown) {
            shown = true
            progress.animateTo(1f, tween(Motion.page, delayMillis = index.coerceAtMost(Motion.staggerMax - 1) * Motion.staggerStep,
                easing = Motion.decelerate))
        }
    }
    return graphicsLayer { alpha = progress.value; translationY = SpaceTokens.itemGap.toPx() * (1 - progress.value) }
}

@Composable
internal fun toggleFeedback(action: (Boolean) -> Unit): (Boolean) -> Unit {
    val service = LocalHaptics.current
    return {
        service.play(if (it) Haptic.ToggleOn else Haptic.ToggleOff)
        action(it)
    }
}

@Composable
internal fun feedbackAction(token: Haptic, action: () -> Unit): () -> Unit {
    val service = LocalHaptics.current
    return { service.play(token); action() }
}

@Composable
internal fun LoadingDots() {
    val reduced = LocalReducedMotion.current
    Row(horizontalArrangement = Arrangement.spacedBy(Metrics.gap6), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val opacity = if (reduced) null else rememberInfiniteTransition().animateFloat(
                .35f, 1f, infiniteRepeatable(tween(Motion.loading / 2, easing = Motion.standard),
                    RepeatMode.Reverse, StartOffset(i * Motion.loadingStep)))
            Box(Modifier.size(SizeTokens.marker).graphicsLayer { alpha = opacity?.value ?: 1f }.background(LocalPalette.current.accent, CircleShape))
        }
    }
}

@Composable
internal fun Modifier.pageEntry(key: Any, direction: Int): Modifier {
    val reduced = LocalReducedMotion.current
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        if (reduced) kotlinx.coroutines.withContext(ColorFadeScale) {
            progress.animateTo(1f, tween(Motion.reducedFade))
        } else progress.animateTo(1f, tween(Motion.page, easing = Motion.decelerate))
    }
    return graphicsLayer {
        alpha = progress.value
        if (!reduced) translationX = direction * Metrics.gap24.toPx() * (1 - progress.value)
    }
}

// A transient event avoids resetting the saved position when switching between tabs.
internal val LocalTabReselect = staticCompositionLocalOf<kotlinx.coroutines.flow.Flow<Unit>> {
    kotlinx.coroutines.flow.emptyFlow()
}

@Composable
internal fun tabScrollState(): ScrollState {
    val scroll = rememberScrollState()
    val events = LocalTabReselect.current
    val reduced = LocalReducedMotion.current
    LaunchedEffect(scroll, events, reduced) {
        events.collect {
            if (reduced) scroll.scrollTo(0)
            else scroll.animateScrollTo(0, tween(Motion.page, easing = Motion.standard))
        }
    }
    return scroll
}

@Composable
internal fun tabListState(): androidx.compose.foundation.lazy.LazyListState {
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val events = LocalTabReselect.current
    val reduced = LocalReducedMotion.current
    LaunchedEffect(list, events, reduced) {
        events.collect {
            if (reduced) list.scrollToItem(0) else list.animateScrollToItem(0)
        }
    }
    return list
}

@Composable
internal fun Modifier.fadingScroll(state: ScrollState): Modifier =
    topFade { state.value }.verticalScroll(state)

@Composable
internal fun Modifier.topFade(state: androidx.compose.foundation.lazy.LazyListState): Modifier =
    topFade { if (state.firstVisibleItemIndex == 0) state.firstVisibleItemScrollOffset else Int.MAX_VALUE }

@Composable
private fun Modifier.topFade(offset: () -> Int): Modifier {
    val bg = LocalPalette.current.bg
    return drawWithCache {
        val height = Metrics.travel.toPx().coerceAtMost(size.height)
        val brush = Brush.verticalGradient(
            0f to bg, .35f to bg.copy(alpha = .55f), 1f to bg.copy(alpha = 0f),
            endY = height,
        )
        onDrawWithContent {
            drawContent()
            val distance = offset()
            if (distance > 0 && height > 0f) {
                drawRect(brush, size = size.copy(height = height),
                    alpha = (distance / Metrics.gap12.toPx()).coerceAtMost(1f))
            }
        }
    }
}
