package com.niranjan.ninety.ui.day

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niranjan.ninety.data.NinetyRepository
import com.niranjan.ninety.data.CourseEntity
import com.niranjan.ninety.data.CopyResult
import com.niranjan.ninety.data.DayView
import com.niranjan.ninety.domain.AttendanceOutcome
import com.niranjan.ninety.ui.guard
import com.niranjan.ninety.ui.userMessage
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class DayViewModel(private val repository: NinetyRepository, private val semesterId: UUID, initialDate: LocalDate) : ViewModel() {

    private val date = MutableStateFlow(initialDate)
    val day: StateFlow<DayView?> = date.flatMapLatest {
        runCatching { repository.ensureDay(semesterId, it) }
        repository.observeDay(semesterId, it)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun observeEarlierIncomplete(today: LocalDate) = repository.observeIncompleteDates(semesterId, today)

    val courses: StateFlow<List<CourseEntity>> = repository.observeCourses(semesterId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val messages = MutableStateFlow<String?>(null)
    val busy = MutableStateFlow(false)

    fun setDate(value: LocalDate) { date.value = value }

    // A quick mark should never toggle the enabled state of every card. Guard
    // overlapping taps on the same periods while allowing other cards to respond.
    private val pendingMarks = mutableSetOf<UUID>()

    private fun mark(ids: Collection<UUID>, write: suspend () -> Unit) {
        viewModelScope.launch {
            if (busy.value || ids.any { it in pendingMarks }) return@launch
            pendingMarks.addAll(ids)
            try {
                messages.guard(write)
            } finally {
                pendingMarks.removeAll(ids.toSet())
            }
        }
    }

    fun record(sessionId: UUID, outcome: AttendanceOutcome?) = mark(listOf(sessionId)) {
        repository.recordPeriod(sessionId, outcome)
    }

    fun recordUnrecorded(sessionIds: List<UUID>, outcome: AttendanceOutcome) = mark(sessionIds) {
        repository.recordUnrecorded(sessionIds, outcome)
    }

    fun markAllPresent() = act {
        val marked = repository.markAllPresent(semesterId, date.value)
        if (marked == 0) messages.value = "Nothing left to mark."
    }

    fun setHoliday(holiday: Boolean) = act { repository.setHoliday(semesterId, date.value, holiday) }

    fun setCancelled(sessionId: UUID, cancelled: Boolean) = act {
        repository.setCancelled(sessionId, cancelled)
    }

    fun substitute(sessionId: UUID, courseId: UUID) = act {
        repository.substituteCourse(sessionId, courseId)
    }

    fun addExtra(courseId: UUID, startMinute: Int, endMinute: Int, counting: Boolean) = act {
        repository.addExtra(semesterId, date.value, courseId, startMinute, endMinute, counting)
    }

    fun setExtraCounting(sessionId: UUID, counting: Boolean) = act {
        repository.setExtraCounting(sessionId, counting)
    }

    fun removeExtra(sessionId: UUID) = act { repository.deleteExtra(sessionId) }

    fun copyDay(source: DayOfWeek, onResult: (CopyResult) -> Unit) {
        viewModelScope.launch {
            busy.value = true
            runCatching { repository.copyWeekday(semesterId, date.value, source) }
                .onSuccess(onResult)
                .onFailure { messages.value = it.userMessage() }
            busy.value = false
        }
    }

    fun markDutyLeave(sessionIds: List<UUID>, replace: Boolean = false,
        onConflict: (List<UUID>) -> Unit = {}) {
        viewModelScope.launch {
            busy.value = true
            runCatching { repository.markDutyLeave(semesterId, sessionIds, replace) }
                .onSuccess { conflicts -> if (conflicts.isNotEmpty()) onConflict(conflicts) }
                .onFailure { messages.value = it.userMessage() }
            busy.value = false
        }
    }

    private fun act(block: suspend () -> Unit) {
        viewModelScope.launch {
            busy.value = true
            messages.guard(block)
            busy.value = false
        }
    }


    fun dismissMessage() { messages.value = null }
}
