package com.niranjan.ninety.ui.designsystem

import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.View
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val LocalHaptics = staticCompositionLocalOf<Haptics> { error("Missing NinetyTheme") }

/** Called only from committed user actions. Preference changes never generate feedback. */
internal class Haptics(
    private val scope: CoroutineScope,
    private val clock: () -> Long = SystemClock::uptimeMillis,
    private val emit: (Haptic) -> Unit,
) {
    private val last = mutableMapOf<Haptic, Long>()
    private var sequence: Job? = null
    var enabled = false
        set(value) {
            field = value
            if (!value) sequence?.cancel()
        }

    fun play(token: Haptic, count: Int = 1) {
        if (!enabled || count <= 0) return
        val now = clock()
        if (last[token]?.let { now - it < Haptic.debounceMs } == true) return
        last[token] = now
        sequence?.cancel()
        if (token != Haptic.BulkMark) {
            emit(token)
            return
        }
        sequence = scope.launch {
            repeat(count.coerceAtMost(Haptic.bulkMax)) {
                emit(Haptic.BulkMark)
                delay(Haptic.bulkIntervalMs)
            }
            emit(Haptic.Present)
        }
    }
}

@Composable
internal fun rememberHaptics(enabled: Boolean): Haptics {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val service = remember(view, scope) { Haptics(scope) { view.feedback(it) } }
    SideEffect { service.enabled = enabled }
    return service
}

@Suppress("DEPRECATION")
private fun View.feedback(token: Haptic) {
    if (!isAttachedToWindow || !isHapticFeedbackEnabled) return
    if (Build.VERSION.SDK_INT >= token.api) {
        performHapticFeedback(token.feedback)
        return
    }
    // Only direct vibration bypasses View's built-in OS preference check.
    if (Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return
    val effect = when {
        token == Haptic.Present -> VibrationEffect.createWaveform(Haptic.presentWave, -1)
        Build.VERSION.SDK_INT >= 29 && token.effect != null ->
            VibrationEffect.createPredefined(token.effect)
        else -> null
    }
    if (effect == null) performHapticFeedback(token.fallback)
    else context.getSystemService(Vibrator::class.java)?.vibrate(effect)
}
