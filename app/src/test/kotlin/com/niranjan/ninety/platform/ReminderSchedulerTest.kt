package com.niranjan.ninety.platform

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderSchedulerTest {
    private val india = ZoneId.of("Asia/Kolkata")

    @Test fun doesNotRoundToWholeMinutes() {
        val now = Instant.parse("2026-12-16T13:29:59.750Z")
        assertEquals(Instant.parse("2026-12-16T13:30:00Z"), nextReminder(now, india, 19 * 60))
    }

    @Test fun afterFiringUsesTomorrowAndChangingTimeCanMoveItBackToToday() {
        val now = Instant.parse("2026-12-16T13:30:00Z")
        assertEquals(Instant.parse("2026-12-17T13:30:00Z"), nextReminder(now, india, 19 * 60))
        assertEquals(Instant.parse("2026-12-16T13:35:00Z"), nextReminder(now, india, 19 * 60 + 5))
        assertEquals(Instant.parse("2026-12-16T18:30:00Z"), nextReminder(now, india, 0))
    }

    @Test fun usesLocalTimeAcrossDaylightSavingChanges() {
        val now = Instant.parse("2026-03-08T00:30:00Z")
        assertEquals(Instant.parse("2026-03-08T23:00:00Z"),
            nextReminder(now, ZoneId.of("America/New_York"), 19 * 60))
    }
}
