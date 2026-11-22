package com.hintreader.app.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** How long the reader keeps the screen on after the last touch (M2 T16, B-21). */
val ReaderIdleLimit: Duration = 10.minutes

/**
 * Keeps the screen on while composed, until [idleLimit] passes without a touch reported by
 * [touches]; then the system screen timeout applies again until the next touch.
 */
@Composable
fun KeepScreenOn(touches: Int, idleLimit: Duration = ReaderIdleLimit) {
    val view = LocalView.current
    LaunchedEffect(view, touches) {
        view.keepScreenOn = true
        delay(idleLimit)
        view.keepScreenOn = false
    }
    DisposableEffect(view) { onDispose { view.keepScreenOn = false } }
}

/** Calls [onTouch] for every touch-down inside this element, without consuming anything. */
fun Modifier.onAnyTouch(onTouch: () -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.any { it.pressed && !it.previousPressed }) onTouch()
        }
    }
}
