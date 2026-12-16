package com.niranjan.ninety.ui.day

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.niranjan.ninety.data.NinetyDatabase
import com.niranjan.ninety.data.NinetyRepository
import com.niranjan.ninety.data.RoomNinetyRepository
import com.niranjan.ninety.domain.AttendanceOutcome
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DayViewModelTest {
    @Test fun quickMarksOnlyBlockOverlappingPeriods() = runTest {
        val database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), NinetyDatabase::class.java).build()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val release = CompletableDeferred<Unit>()
            val writes = mutableListOf<UUID>()
            val repository = object : NinetyRepository by RoomNinetyRepository(database) {
                override suspend fun recordPeriod(sessionId: UUID, outcome: AttendanceOutcome?) {
                    writes.add(sessionId)
                    release.await()
                }

                override suspend fun recordUnrecorded(sessionIds: List<UUID>, outcome: AttendanceOutcome) {
                    writes.addAll(sessionIds)
                    release.await()
                }
            }
            val model = DayViewModel(repository, UUID.randomUUID(), LocalDate.now())
            val first = UUID.randomUUID()
            val lab = List(2) { UUID.randomUUID() }
            model.record(first, AttendanceOutcome.ABSENT)
            model.recordUnrecorded(lab, AttendanceOutcome.PRESENT)
            model.record(lab.first(), AttendanceOutcome.ABSENT)
            runCurrent()
            assertFalse(model.busy.value)
            assertEquals(listOf(first) + lab, writes)
            release.complete(Unit)
            runCurrent()
            model.record(first, null)
            runCurrent()
            assertEquals(listOf(first) + lab + first, writes)
        } finally {
            Dispatchers.resetMain()
            database.close()
        }
    }
}
