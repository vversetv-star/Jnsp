package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HeroCrimson
import com.example.ui.theme.HeroCrimsonGlow
import kotlin.math.hypot

@Composable
fun VirtualJoystick(
    onMove: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 128.dp
) {
    var knobNorm by remember { mutableStateOf(Offset.Zero) }
    val cdText = stringResource(R.string.cd_joystick)

    Canvas(
        modifier = modifier
            .size(size)
            .testTag("virtual_joystick")
            .semantics { contentDescription = cdText }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val radius = (this.size.width / 2f) * 0.72f
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)

                    fun update(pos: Offset) {
                        val dx = (pos.x - center.x) / radius
                        val dy = (pos.y - center.y) / radius
                        val dist = hypot(dx, dy).coerceAtLeast(0.0001f)
                        val cl = if (dist > 1f) Offset(dx / dist, dy / dist) else Offset(dx, dy)
                        knobNorm = cl
                        onMove(cl.x, -cl.y)
                    }

                    update(down.position)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        update(change.position)
                        change.consume()
                    }
                    knobNorm = Offset.Zero
                    onMove(0f, 0f)
                }
            }
    ) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val outerR = this.size.minDimension / 2f - 4.dp.toPx()
        val isSprinting = hypot(knobNorm.x, knobNorm.y) > 0.9f

        // Base glass pad
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x550E1426), Color(0x88070A14)),
                center = center,
                radius = outerR
            ),
            radius = outerR,
            center = center
        )
        // Outer sprint indicator ring
        drawCircle(
            color = if (isSprinting) ElectricCyan.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.25f),
            radius = outerR,
            center = center,
            style = Stroke(width = if (isSprinting) 3.dp.toPx() else 1.8.dp.toPx())
        )
        // Inner ring
        drawCircle(
            color = Color.White.copy(alpha = 0.12f),
            radius = outerR * 0.52f,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )

        // Thumb knob
        val knobCenter = Offset(
            center.x + knobNorm.x * outerR * 0.62f,
            center.y + knobNorm.y * outerR * 0.62f
        )
        val knobR = outerR * 0.36f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(HeroCrimsonGlow, HeroCrimson),
                center = knobCenter - Offset(knobR * 0.2f, knobR * 0.2f),
                radius = knobR * 1.2f
            ),
            radius = knobR,
            center = knobCenter
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.6f),
            radius = knobR,
            center = knobCenter,
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}
