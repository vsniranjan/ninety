package com.niranjan.ninety.ui.designsystem

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HapticsTest {
    @Test fun debounceIsPerTokenAndAllowsFirstTapAtBoot() = runTest {
        val events = mutableListOf<Haptic>()
        val service = Haptics(this, { currentTime }) { events.add(it) }
        service.enabled = true
        service.play(Haptic.Present)
        advanceTimeBy(Haptic.debounceMs - 1)
        service.play(Haptic.Present)
        service.play(Haptic.Absent)
        advanceTimeBy(1)
        service.play(Haptic.Present)
        assertEquals(listOf(Haptic.Present, Haptic.Absent, Haptic.Present), events)
    }

    @Test fun preferenceUpdatesAreSilentAndDisableCancelsPendingPulses() = runTest {
        val events = mutableListOf<Haptic>()
        val service = Haptics(this, { currentTime }) { events.add(it) }
        service.enabled = true
        service.enabled = false
        Haptic.entries.forEach { service.play(it) }
        service.enabled = true
        assertTrue(events.isEmpty())
        service.play(Haptic.BulkMark, Haptic.bulkMax)
        runCurrent()
        service.enabled = false
        advanceUntilIdle()
        assertEquals(listOf(Haptic.BulkMark), events)
    }

    @Test fun bulkIsBoundedAndEndsInOneConfirmation() = runTest {
        val events = mutableListOf<Pair<Long, Haptic>>()
        val service = Haptics(this, { currentTime }) { events.add(currentTime to it) }
        service.enabled = true
        service.play(Haptic.BulkMark, 0)
        service.play(Haptic.BulkMark, Haptic.bulkMax + 1)
        advanceUntilIdle()
        assertEquals(List(Haptic.bulkMax) { it * Haptic.bulkIntervalMs to Haptic.BulkMark } +
            (Haptic.bulkMax * Haptic.bulkIntervalMs to Haptic.Present), events)
    }
}
