package com.niranjan.ninety.ui.designsystem

import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.res.stringResource
import com.niranjan.ninety.R
import java.time.LocalDate
import java.time.YearMonth

@Composable
private fun RowScope.Wheel(label: String, range: IntRange, value: Int, change: (Int) -> Unit) {
    val state = rememberLazyListState(value - range.first)
    val haptics = LocalHaptics.current
    val height = SizeTokens.compactRow
    val pixels = with(androidx.compose.ui.platform.LocalDensity.current) { height.toPx() }
    val latest by rememberUpdatedState(change)
    LaunchedEffect(state, range, pixels) {
        snapshotFlow {
            (range.first + state.firstVisibleItemIndex +
                if (state.firstVisibleItemScrollOffset >= pixels / 2) 1 else 0).coerceIn(range)
        }.collect {
            if (state.isScrollInProgress) haptics.play(Haptic.WheelTick)
            latest(it)
        }
    }
    LazyColumn(Modifier.weight(1f).height(Metrics.wheel).semantics {
        contentDescription = label
        stateDescription = value.toString()
    }, state = state, flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(vertical = (Metrics.wheel - height) / 2)) {
        items(range.count()) { index ->
            val number = range.first + index
            Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
                Text(number.toString().padStart(2, '0'), style = if (value == number) TypeTokens.rowTitle else TypeTokens.body,
                    color = if (value == number) LocalPalette.current.ink else LocalPalette.current.mute)
            }
        }
    }
}

@Composable
private fun Wheels(content: @Composable RowScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().neumorphic(Depth.I2), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(SizeTokens.compactRow).neumorphic(Depth.R1))
        Row(content = content)
    }
}

@Composable
internal fun TimeWheel(title: String, initial: Int, dismiss: () -> Unit, tag: String = "save_time", save: (Int) -> Unit) {
    var hour by rememberSaveable { mutableIntStateOf(initial / 60 % 24) }
    var minute by rememberSaveable { mutableIntStateOf(initial % 60) }
    SoftSheet(title, dismiss) {
        Wheels {
            Wheel("Hour", 0..23, hour) { hour = it }
            Wheel("Minute", 0..59, minute) { minute = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(SpaceTokens.itemGap)) {
            GhostButton(dismiss, Modifier.weight(1f)) { Text("Cancel") }
            PrimaryAction(stringResource(R.string.extra_class_set_time), { save(hour * 60 + minute) }, Modifier.weight(1f).testTag(tag))
        }
    }
}

@Composable
internal fun DateWheel(initial: LocalDate, min: LocalDate?, max: LocalDate?, dismiss: () -> Unit, save: (LocalDate) -> Unit) {
    var year by rememberSaveable { mutableIntStateOf(initial.year) }
    var month by rememberSaveable { mutableIntStateOf(initial.monthValue) }
    var day by rememberSaveable { mutableIntStateOf(initial.dayOfMonth) }
    val length = YearMonth.of(year, month).lengthOfMonth()
    val date = LocalDate.of(year, month, day.coerceAtMost(length))
    SoftSheet("Choose a date", dismiss) {
        Wheels {
            key(length) { Wheel("Day", 1..length, date.dayOfMonth) { day = it } }
            Wheel("Month", 1..12, month) { month = it }
            Wheel("Year", (min?.year ?: minOf(1900, initial.year))..(max?.year ?: maxOf(2100, initial.year)), year) { year = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(SpaceTokens.itemGap)) {
            GhostButton(dismiss, Modifier.weight(1f)) { Text("Cancel") }
            PrimaryAction(stringResource(R.string.ok), { save(date) }, Modifier.weight(1f),
                enabled = (min == null || date >= min) && (max == null || date <= max))
        }
    }
}
