package com.niranjan.ninety.platform

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.niranjan.ninety.data.NinetyRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal fun nextReminder(now: Instant, zone: ZoneId, minute: Int): Instant {
    val today = now.atZone(zone).toLocalDate()
    val target = today.atTime(minute / 60, minute % 60)
    val first = target.atZone(zone).toInstant()
    return if (first > now) first else target.plusDays(1).atZone(zone).toInstant()
}

internal fun Context.canScheduleRemindersExactly() =
    Build.VERSION.SDK_INT < 31 || getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

class ReminderScheduler(
    private val context: Context,
    private val repository: NinetyRepository,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val lock = Mutex()
    internal val restoreCount = MutableStateFlow(0)

    suspend fun reconcile() = lock.withLock {
        val state = repository.observeAppState().first()
        val manager = context.getSystemService(AlarmManager::class.java)
        val alarm = PendingIntent.getBroadcast(context, 0,
            Intent(context, ReminderAlarmReceiver::class.java).setAction(REMIND),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (!state.settings.reminderEnabled) {
            manager.cancel(alarm)
            return@withLock
        }
        val zone = state.activeSemester?.entity?.collegeZone?.let(ZoneId::of) ?: ZoneId.systemDefault()
        val time = nextReminder(clock.instant(), zone, state.settings.reminderMinute).toEpochMilli()
        if (context.canScheduleRemindersExactly()) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, alarm)
                return@withLock
            } catch (_: SecurityException) {
                // Special access may have been revoked between the check and the call.
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, alarm)
    }

    internal companion object {
        const val REMIND = "com.niranjan.ninety.REMIND"
    }
}
