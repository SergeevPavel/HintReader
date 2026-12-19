package com.hintreader.app.ui.reader

import android.app.Activity
import android.content.Context
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hintreader.app.R
import com.hintreader.app.ui.settings.SettingLabel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Never quite 0: some devices switch the backlight off there. */
private const val DARKEST = 0.01f
/** The drag works on this part of the page's width, from the left. */
private const val DRAG_ZONE = 0.25f
/** Not from the very top: a swipe down from there brings the system bars. */
private val DragZoneTop = 48.dp
/** A movement counts as vertical when it is this many times longer than it is wide. */
private const val VERTICAL = 2f
internal const val BRIGHTNESS_INDICATOR_TAG = "brightness-indicator"

/**
 * Window brightness for a [level] (0..1, what the reader sets). The eye tells dark shades apart
 * much better than bright ones, so the level is squared: half the way looks about half as bright.
 */
internal fun windowBrightness(level: Float): Float = DARKEST + (1 - DARKEST) * level.coerceIn(0f, 1f).let { it * it }

/** The level that gives [brightness]; the inverse of [windowBrightness]. */
internal fun brightnessLevel(brightness: Float): Float = sqrt(((brightness - DARKEST) / (1 - DARKEST)).coerceIn(0f, 1f))

/** The level matching the device's own brightness (approximate while it is adjusted automatically). */
internal fun deviceBrightnessLevel(context: Context): Float {
    val setting = android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS, 128)
    return brightnessLevel(setting / 255f)
}

/**
 * Shows this window at [level] while composed (B-33); null: the device's brightness. The device's
 * setting is not touched.
 */
@Composable
internal fun WindowBrightness(level: Float?) {
    val window = (LocalView.current.context as? Activity)?.window ?: return
    fun set(brightness: Float) {
        window.attributes = window.attributes.apply { screenBrightness = brightness }
    }
    LaunchedEffect(window, level) {
        set(if (level == null) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else windowBrightness(level))
    }
    DisposableEffect(window) { onDispose { set(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) } }
}

/**
 * Brightness by dragging up or down along the left side of the page: the page's height is the
 * whole range, starting from [startLevel]. Takes over only after a clearly vertical movement, so
 * swipes, taps and presses on words work there as elsewhere. Put it before (outside) the other
 * gestures of the page: it gives way to whatever they have consumed.
 */
internal fun Modifier.brightnessDrag(startLevel: () -> Float, onLevel: (Float) -> Unit, onEnd: () -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.position.x > size.width * DRAG_ZONE || down.position.y < DragZoneTop.toPx()) return@awaitEachGesture
            val slop = viewConfiguration.touchSlop
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (change.isConsumed || !change.pressed) return@awaitEachGesture
                val moved = change.position - down.position
                if (abs(moved.x) > slop) return@awaitEachGesture
                if (abs(moved.y) > slop && abs(moved.y) > VERTICAL * abs(moved.x)) {
                    change.consume()
                    break
                }
            }
            var level = startLevel()
            var y = currentEvent.changes.first { it.id == down.id }.position.y
            try {
                onLevel(level)
                drag(down.id) {
                    it.consume()
                    level = (level + (y - it.position.y) / size.height).coerceIn(0f, 1f)
                    y = it.position.y
                    onLevel(level)
                }
            } finally {
                onEnd()
            }
        }
    }

/** Shows the level while it is dragged, in the colours of the reader's bars. */
@Composable
internal fun BrightnessIndicator(level: Float, modifier: Modifier = Modifier) {
    val colors = readerColors()
    Surface(
        color = colors.background,
        contentColor = colors.text,
        shape = CircleShape,
        border = BorderStroke(1.dp, colors.hairline),
        modifier = modifier.testTag(BRIGHTNESS_INDICATOR_TAG),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Sun(size = 20.dp)
            Canvas(Modifier.width(140.dp).padding(vertical = 8.dp)) {
                val stroke = 3.dp.toPx()
                val end = size.width - stroke / 2
                drawLine(colors.track, Offset(stroke / 2, center.y), Offset(end, center.y), stroke, StrokeCap.Round)
                if (level > 0f) drawLine(colors.accent, Offset(stroke / 2, center.y), Offset(stroke / 2 + (end - stroke / 2) * level, center.y), stroke, StrokeCap.Round)
            }
        }
    }
}

/** A standard slider, and the way back to the device's brightness; for the reading settings sheet. */
@Composable
internal fun BrightnessControl(level: Float?, onLevel: (Float?) -> Unit, onEnd: () -> Unit) {
    val context = LocalView.current.context
    val label = stringResource(R.string.settings_brightness)
    SettingLabel(label)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Sun(size = 16.dp)
        Slider(
            value = level ?: deviceBrightnessLevel(context),
            onValueChange = onLevel,
            onValueChangeFinished = onEnd,
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
        )
        Sun(size = 24.dp)
        FilterChip(
            selected = level == null,
            onClick = {
                onLevel(null)
                onEnd()
            },
            label = { Text(stringResource(R.string.brightness_device)) },
        )
    }
}

@Composable
private fun Sun(size: Dp) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2
        drawCircle(color, radius = r * 0.45f)
        for (i in 0 until 8) {
            val angle = i * PI / 4
            val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            drawLine(color, center + direction * (r * 0.7f), center + direction * (r * 0.95f), strokeWidth = r * 0.16f, cap = StrokeCap.Round)
        }
    }
}
