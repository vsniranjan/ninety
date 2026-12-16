package com.niranjan.ninety.ui.day

import com.niranjan.ninety.data.SessionView
import com.niranjan.ninety.domain.AttendanceOutcome
import com.niranjan.ninety.domain.CourseType
import com.niranjan.ninety.domain.SessionOrigin
import java.time.LocalDate
import java.util.UUID
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OngoingPeriodTest {
    private val lastPeriod = SessionView(
        id = UUID.randomUUID(), date = LocalDate.of(2026, 12, 16),
        courseId = UUID.randomUUID(), courseName = "Math", courseType = CourseType.THEORY,
        colorArgb = null, slot = 6, origin = SessionOrigin.TEMPLATE, counting = true,
        startMinute = 15 * 60, endMinute = 16 * 60,
        cancelled = false, pinned = false, suppressed = false,
        outcome = AttendanceOutcome.UNRECORDED, revision = 0,
    )

    @Test fun highlightsOnlyWhileThePeriodIsInProgress() {
        assertFalse(lastPeriod.isOngoingAt(14 * 60 + 59))
        assertTrue(lastPeriod.isOngoingAt(15 * 60))
        assertTrue(lastPeriod.isOngoingAt(15 * 60 + 59))
        assertFalse(lastPeriod.isOngoingAt(16 * 60))
        assertFalse(lastPeriod.isOngoingAt(21 * 60))
    }

    @Test fun ignoresInactiveSessionsAndOtherDates() {
        assertFalse(lastPeriod.copy(cancelled = true).isOngoingAt(15 * 60))
        assertFalse(lastPeriod.copy(suppressed = true).isOngoingAt(15 * 60))
        assertFalse(lastPeriod.isOngoingAt(null))
    }
}
