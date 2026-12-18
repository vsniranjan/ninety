package com.niranjan.ninety.ui.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.*
import com.niranjan.ninety.ui.designsystem.*
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import com.niranjan.ninety.R

@Composable
internal fun LabelText(
    label: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
) {
    Text(label, modifier, style = style, color = color, textAlign = textAlign)
}

@Composable
internal fun GhostButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    feedback: Haptic? = Haptic.TapSoft,
    loading: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    Row(modifier.heightIn(min = SizeTokens.pillButton)
        .then(if (loading) Modifier.neumorphic(Depth.R2, CircleShape).semantics {
            disabled()
            stateDescription = "Loading"
        } else Modifier.softClick(Depth.R2, enabled = enabled, feedback = feedback, action = onClick))
        .padding(horizontal = Metrics.gap16, vertical = Metrics.gap8), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center) {
        if (loading) LoadingDots() else ProvideTextStyle(ActionTypography) { content() }
    }
}

@Composable
internal fun BackToTodayButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    GhostButton(onClick, modifier, enabled) {
        Icon(painterResource(R.drawable.ic_today), contentDescription = null, modifier = Modifier.size(Metrics.gap18))
        Spacer(Modifier.width(NinetyDimensions.small))
        Text(stringResource(R.string.back_to_today))
    }
}

@Composable
internal fun NinetyChoiceChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.heightIn(min = SizeTokens.touchMin).softClick(if (selected) Depth.I2 else Depth.R1,
        selectedState = selected, feedback = Haptic.Segment, action = onClick).padding(horizontal = Metrics.gap12),
        contentAlignment = Alignment.Center) {
        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides
            if (selected) LocalPalette.current.accent else LocalPalette.current.ink) {
            ProvideTextStyle(TypeTokens.label, label)
        }
    }
}

@Composable
internal fun NinetyTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: @Composable (() -> Unit)? = null,
    singleLine: Boolean = false,
    isError: Boolean = false,
    supportingText: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val colors = LocalPalette.current
    val haptic = LocalHaptics.current
    val shake = remember { androidx.compose.animation.core.Animatable(0f) }
    val reduced = LocalReducedMotion.current
    var previousError by remember { mutableStateOf(isError) }
    LaunchedEffect(isError) {
        if (isError && !previousError && focused) {
            haptic.play(Haptic.Error)
            if (!reduced) for (step in listOf(1f, -1f, 1f, -1f, 0f))
                shake.animateTo(step, androidx.compose.animation.core.tween(Motion.shake / 5))
        }
        previousError = isError
    }
    Column(Modifier.offset { androidx.compose.ui.unit.IntOffset((SizeTokens.marker * shake.value).roundToPx(), 0) }) {
        if (label != null) ProvideTextStyle(TypeTokens.caption.copy(color = colors.mute), label)
        androidx.compose.foundation.text.BasicTextField(value, onValueChange,
            modifier.heightIn(min = SizeTokens.field).neumorphic(if (focused) Depth.I3 else Depth.I2, NinetyDimensions.field)
                .then(if (focused || isError) Modifier.border(Metrics.focusWidth, if (isError) colors.danger else colors.accent,
                    NinetyDimensions.field) else Modifier).padding(horizontal = Metrics.gap18),
            enabled = enabled, textStyle = TypeTokens.body.copy(color = colors.ink), interactionSource = source,
            singleLine = singleLine, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
            cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
            decorationBox = { inner -> Box(contentAlignment = Alignment.CenterStart) { inner() } })
        if (supportingText != null) ProvideTextStyle(TypeTokens.caption.copy(color = if (isError) colors.danger else colors.mute), supportingText)
    }
}

@Composable
internal fun NinetyAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    val motion = androidx.compose.runtime.remember { BackMotion() }
    AlertDialog(
        modifier = Modifier.backLayer(motion).neumorphic(Depth.R3, MaterialTheme.shapes.extraLarge),
        onDismissRequest = onDismissRequest,
        confirmButton = {
            // Register inside the dialog window, where Android dispatches its Back events.
            motion.Handle(onBack = onDismissRequest)
            confirmButton()
        },
        dismissButton = dismissButton,
        title = title,
        text = text,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = Metrics.zero,
    )
}

@Composable
internal fun NinetyMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = NinetyDimensions.panel,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = Metrics.zero,
        shadowElevation = Metrics.zero,
        modifier = Modifier.neumorphic(Depth.R3, NinetyDimensions.panel),
        content = content,
    )
}

@Composable
internal fun NinetySnackbarHost(state: SnackbarHostState) {
    SnackbarHost(state) { data ->
        Snackbar(modifier = Modifier.padding(Metrics.gap12).neumorphic(Depth.R3, NinetyDimensions.pill),
            shape = NinetyDimensions.pill, containerColor = LocalPalette.current.bg, contentColor = LocalPalette.current.ink,
            action = {
                data.visuals.actionLabel?.let { label ->
                    GhostButton(data::performAction, modifier = Modifier.padding(vertical = Metrics.gap8)) {
                        Text(label, color = LocalPalette.current.accent)
                    }
                }
            }) {
            Text(data.visuals.message)
        }
    }
}
