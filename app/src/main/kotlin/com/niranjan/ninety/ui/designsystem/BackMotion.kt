package com.niranjan.ninety.ui.designsystem

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal fun Modifier.backLayer(motion: BackMotion, travel: Float = .2f) = graphicsLayer {
    translationX = size.width * travel * motion.offset
}

/** Local editors share the NavHost's edge direction. Only move the active layer. */
internal class BackMotion {
    var offset by mutableFloatStateOf(0f)
        private set
    private var settling: Job? = null

    @Composable
    fun Handle(enabled: Boolean = true, finishSlide: Boolean = false, onBack: () -> Unit) {
        val reduced = LocalReducedMotion.current
        val scope = rememberCoroutineScope()
        val commit by rememberUpdatedState(onBack)
        DisposableEffect(this) {
            onDispose {
                settling?.cancel()
                offset = 0f
            }
        }
        PredictiveBackHandler(enabled = enabled) { events ->
            settling?.cancel()
            try {
                events.collect { event ->
                    if (!reduced) {
                        offset = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -event.progress else event.progress
                    }
                }
                if (finishSlide && offset != 0f) {
                    val end = if (offset < 0f) -1f else 1f
                    animate(offset, end, animationSpec = tween(Motion.fast, easing = Motion.decelerate)) {
                        value, _ -> offset = value
                    }
                }
                commit()
                offset = 0f
            } catch (cancelled: CancellationException) {
                settling = scope.launch {
                    animate(offset, 0f, animationSpec = tween(Motion.fast, easing = Motion.decelerate)) {
                        value, _ -> offset = value
                    }
                }
                throw cancelled
            }
        }
    }
}

@Composable
internal fun BackPageDialog(onDismissRequest: () -> Unit, properties: DialogProperties,
    content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        val motion = remember { BackMotion() }
        Box(Modifier.backLayer(motion, travel = 1f)) { content() }
        motion.Handle(finishSlide = true, onBack = onDismissRequest)
    }
}
