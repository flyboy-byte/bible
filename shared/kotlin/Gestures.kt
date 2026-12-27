package com.flyboybyte.bible

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** A sideways swipe, like turning a page: +1 is forward (finger moves left), -1 is back. */
@Composable
fun Modifier.swipePages(turn: (Int) -> Unit): Modifier {
    val latest by rememberUpdatedState(turn)
    return pointerInput(Unit) {
        var moved = 0f
        detectHorizontalDragGestures(
            onDragStart = { moved = 0f },
            onDragEnd = { if (moved < -64.dp.toPx()) latest(1) else if (moved > 64.dp.toPx()) latest(-1) },
        ) { _, x -> moved += x }
    }
}

/** Two fingers apart or together. Reports one step at a time, and keeps the list from scrolling meanwhile. */
@Composable
fun Modifier.pinchSteps(step: (Int) -> Unit): Modifier {
    val latest by rememberUpdatedState(step)
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var zoom = 1f
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    zoom *= event.calculateZoom()
                    if (zoom > 1.25f || zoom < 0.8f) {
                        latest(if (zoom > 1f) 1 else -1)
                        zoom = 1f
                    }
                    event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }
}
