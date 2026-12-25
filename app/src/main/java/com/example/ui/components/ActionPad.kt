package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HeroCrimson
import com.example.ui.theme.PlasmaViolet

@Composable
fun ActionPad(
    isFlying: Boolean,
    onFlyToggle: () -> Unit,
    onDownHeld: (Boolean) -> Unit,
    onJumpDown: () -> Unit,
    onJumpUp: () -> Unit,
    onDodge: () -> Unit,
    onHeavy: () -> Unit,
    onAttack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HoldActionButton(
                label = stringResource(if (isFlying) R.string.action_land else R.string.action_fly),
                accent = if (isFlying) PlasmaViolet else ElectricCyan,
                tag = "action_fly",
                onDown = onFlyToggle
            )
            HoldActionButton(
                label = stringResource(R.string.action_down),
                accent = ElectricCyan,
                tag = "action_down",
                onDown = { onDownHeld(true) },
                onUp = { onDownHeld(false) }
            )
            HoldActionButton(
                label = stringResource(R.string.action_jump),
                accent = ElectricCyan,
                tag = "action_jump",
                onDown = onJumpDown,
                onUp = onJumpUp
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HoldActionButton(
                label = stringResource(R.string.action_dodge),
                accent = PlasmaViolet,
                tag = "action_dodge",
                onDown = onDodge
            )
            HoldActionButton(
                label = stringResource(R.string.action_heavy),
                accent = HeroCrimson,
                tag = "action_heavy",
                onDown = onHeavy
            )
            HoldActionButton(
                label = stringResource(R.string.action_attack),
                accent = HeroCrimson,
                filled = true,
                tag = "action_attack",
                onDown = onAttack
            )
        }
    }
}

@Composable
private fun HoldActionButton(
    label: String,
    accent: Color,
    tag: String,
    filled: Boolean = false,
    onDown: () -> Unit,
    onUp: () -> Unit = {}
) {
    val haptics = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .width(64.dp)
            .height(52.dp)
            .scale(if (pressed) 0.92f else 1f)
            .testTag(tag)
            .semantics { contentDescription = label }
            .clip(shape)
            .background(
                when {
                    filled && pressed -> accent
                    filled -> accent.copy(alpha = 0.85f)
                    pressed -> accent.copy(alpha = 0.35f)
                    else -> Color(0xCC0F1629)
                }
            )
            .border(1.8.dp, accent, shape)
            .pointerInput(onDown, onUp) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDown()
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                    }
                    pressed = false
                    onUp()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
            color = Color.White,
            maxLines = 1
        )
    }
}
