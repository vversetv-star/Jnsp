package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BlurCircular
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.PowerType
import kotlin.math.ceil

@Composable
fun PowerPad(
    cooldowns: List<Float>,
    ready: List<Boolean>,
    onPower: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 0..3) {
                PowerButton(
                    power = PowerType.entries[i],
                    cooldown = cooldowns.getOrElse(i) { 0f },
                    isReady = ready.getOrElse(i) { false },
                    onClick = { onPower(i) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 4..7) {
                PowerButton(
                    power = PowerType.entries[i],
                    cooldown = cooldowns.getOrElse(i) { 0f },
                    isReady = ready.getOrElse(i) { false },
                    onClick = { onPower(i) }
                )
            }
        }
    }
}

@Composable
private fun PowerButton(
    power: PowerType,
    cooldown: Float,
    isReady: Boolean,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val accent = Color(0xFF000000.toInt() or power.colorHex)
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .width(54.dp)
            .height(50.dp)
            .testTag("power_btn_${power.name.lowercase()}")
            .clip(shape)
            .alpha(if (isReady) 1f else 0.45f)
            .background(Color(0xC80D1426))
            .border(
                width = if (isReady) 1.6.dp else 1.dp,
                color = if (isReady) accent else Color.White.copy(alpha = 0.25f),
                shape = shape
            )
            .clickable(enabled = isReady) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = powerIcon(power),
                contentDescription = power.label,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = if (cooldown > 0.1f) "${ceil(cooldown).toInt()}s" else power.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }
        // Subtle cooldown fill bar along bottom edge
        if (cooldown > 0f) {
            val frac = (cooldown / power.cooldownSec).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(frac)
                    .height(3.dp)
                    .background(accent.copy(alpha = 0.8f))
            )
        }
    }
}

private fun powerIcon(power: PowerType): ImageVector = when (power) {
    PowerType.ENERGY -> Icons.Rounded.ElectricBolt
    PowerType.LIGHTNING -> Icons.Rounded.Bolt
    PowerType.FIRE -> Icons.Rounded.LocalFireDepartment
    PowerType.ICE -> Icons.Rounded.AcUnit
    PowerType.GRAVITY -> Icons.Rounded.Public
    PowerType.SHADOW -> Icons.Rounded.DarkMode
    PowerType.PORTAL -> Icons.Rounded.BlurCircular
    PowerType.COSMIC -> Icons.Rounded.AutoAwesome
}
