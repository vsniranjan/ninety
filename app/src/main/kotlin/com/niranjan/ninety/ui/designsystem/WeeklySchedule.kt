package com.niranjan.ninety.ui.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.niranjan.ninety.R
import com.niranjan.ninety.domain.PeriodTimes
import com.niranjan.ninety.domain.WeekTemplate
import com.niranjan.ninety.ui.collegeWeekdays
import com.niranjan.ninety.ui.fullName
import com.niranjan.ninety.ui.shortName
import java.time.DayOfWeek
import java.util.UUID

/** Six periods for the selected weekday, with room for full course names. */
@Composable
fun WeeklySchedule(template: WeekTemplate, names: Map<UUID, String>, editable: Boolean = true,
    slotTag: String = "slot_cell", initialWeekday: DayOfWeek = DayOfWeek.MONDAY,
    onAssign: (DayOfWeek, Int, UUID?) -> Unit) {
    val service = LocalHaptics.current
    var selectedDay by rememberSaveable { mutableIntStateOf(initialWeekday.value) }
    val day = DayOfWeek.of(selectedDay)
    val railWidth = Metrics.smallTarget * LocalDensity.current.fontScale.coerceIn(1f, 1.75f)
    Column(verticalArrangement = Arrangement.spacedBy(NinetyDimensions.medium)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth / 5 < Metrics.target * LocalDensity.current.fontScale
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Metrics.gap4)) {
                collegeWeekdays().forEach { weekday ->
                    val selected = weekday == day
                    Box(Modifier.weight(1f).heightIn(min = Metrics.target).testTag("weekday_${weekday.value}")
                        .semantics { contentDescription = weekday.fullName() }
                        .softClick(if (selected) Depth.I2 else Depth.R1, selectedState = selected,
                            feedback = Haptic.Segment, action = { selectedDay = weekday.value }),
                        contentAlignment = Alignment.Center) {
                        Text(weekday.shortName().let { if (compact) it.take(2) else it },
                            style = TypeTokens.label, color = if (selected) LocalPalette.current.accent else LocalPalette.current.ink)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Metrics.gap10)) {
                (1..PeriodTimes.SLOT_COUNT).forEach { slot ->
                    val assignedCourse = template.courseAt(day, slot)
                    val name = assignedCourse?.let(names::get)
                    val free = stringResource(R.string.free_period)
                    val description = stringResource(R.string.period_description, day.fullName(), slot, name ?: free)
                    val chooseCourse = stringResource(R.string.choose_course_for_period, slot)
                    var menu by remember(day) { mutableStateOf(false) }
                    Box {
                        Row(Modifier.fillMaxWidth().heightIn(min = Metrics.row)
                            .clip(NinetyDimensions.panel).background(LocalPalette.current.cardSurface)
                            .then(if (editable) Modifier.clickable(role = Role.Button, onClickLabel = chooseCourse) {
                                service.play(Haptic.SheetOpen)
                                menu = true
                            } else Modifier)
                            .testTag(slotTag).semantics {
                                contentDescription = description
                            }.padding(horizontal = Metrics.gap16, vertical = Metrics.gap10),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
                            Column(Modifier.width(railWidth), verticalArrangement = Arrangement.spacedBy(Metrics.focusOffset)) {
                                Text("P$slot", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(PeriodTimes.label(PeriodTimes.slotTimes(day)[slot - 1].first),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(name ?: free, modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (name == null) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface)
                            if (editable) Icon(painterResource(R.drawable.ic_forward), contentDescription = null,
                                modifier = Modifier.size(Metrics.gap20).rotate(90f), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (menu) {
                            PeriodCoursePicker(day, slot, names, assignedCourse, onDismiss = { menu = false }) {
                                menu = false
                                service.play(Haptic.TapSoft)
                                onAssign(day, slot, it)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodCoursePicker(day: DayOfWeek, slot: Int, names: Map<UUID, String>,
    assigned: UUID?, onDismiss: () -> Unit, onChoose: (UUID?) -> Unit) {
    val colors = LocalPalette.current
    val time = PeriodTimes.label(PeriodTimes.slotTimes(day)[slot - 1].first)
    val options = linkedMapOf<UUID?, String>(null to stringResource(R.string.free_period))
    options.putAll(names)
    NinetyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${day.fullName()} · P$slot · $time", style = TypeTokens.itemTitle) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).selectableGroup()) {
                options.forEach { (id, label) ->
                    val selected = id == assigned
                    Row(Modifier.fillMaxWidth().heightIn(min = Metrics.target)
                        .clip(NinetyDimensions.panel)
                        .then(if (selected) Modifier.background(colors.accent.copy(alpha = 0.14f)) else Modifier)
                        .selectable(selected, role = Role.RadioButton) { onChoose(id) }
                        .padding(horizontal = Metrics.gap12, vertical = Metrics.gap8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Metrics.gap8)) {
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                            color = if (selected) colors.accent else colors.ink)
                        if (selected) Icon(painterResource(R.drawable.ic_check), null,
                            Modifier.size(Metrics.gap20), tint = colors.accent)
                    }
                }
            }
        },
        confirmButton = { GhostButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
