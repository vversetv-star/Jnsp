package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.RadarDot
import com.example.ui.theme.ElectricCyan
import kotlin.math.min

@Composable
fun RadarMinimap(
    dots: List<RadarDot>,
    playerYawRad: Float,
    modifier: Modifier = Modifier,
    size: Dp = 92.dp
) {
    val cdText = stringResource(R.string.cd_minimap)
    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xB8070A14))
            .border(1.5.dp, ElectricCyan.copy(alpha = 0.85f), CircleShape)
            .testTag("radar_minimap")
            .semantics { contentDescription = cdText }
    ) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = this.size.minDimension / 2f
        val scale = radius / 100f

        // Subtle radar grid rings & crosshairs
        drawCircle(ElectricCyan.copy(alpha = 0.16f), radius * 0.35f, center, style = Stroke(1.dp.toPx()))
        drawCircle(ElectricCyan.copy(alpha = 0.16f), radius * 0.7f, center, style = Stroke(1.dp.toPx()))
        drawLine(ElectricCyan.copy(alpha = 0.12f), Offset(0f, center.y), Offset(this.size.width, center.y))
        drawLine(ElectricCyan.copy(alpha = 0.12f), Offset(center.x, 0f), Offset(center.x, this.size.height))

        // Entity dots
        for (dot in dots) {
            val ox = dot.dx * 0.48f * scale * 2f
            val oy = dot.dz * 0.48f * scale * 2f
            val distSq = ox * ox + oy * oy
            val maxR = radius - 5.dp.toPx()
            val clampedX: Float
            val clampedY: Float
            if (distSq > maxR * maxR) {
                val factor = maxR / kotlin.math.sqrt(distSq)
                clampedX = center.x + ox * factor
                clampedY = center.y + oy * factor
            } else {
                clampedX = center.x + ox
                clampedY = center.y + oy
            }
            drawCircle(
                color = Color(dot.colorArgb),
                radius = min(dot.sizeDp * 0.55f, 5.5f).dp.toPx(),
                center = Offset(clampedX, clampedY)
            )
        }

        // Player directional chevron
        val yawDeg = -Math.toDegrees(playerYawRad.toDouble()).toFloat() + 180f
        rotate(degrees = yawDeg, pivot = center) {
            val p = Path().apply {
                moveTo(center.x, center.y - 6.dp.toPx())
                lineTo(center.x + 4.5.dp.toPx(), center.y + 4.dp.toPx())
                lineTo(center.x, center.y + 1.5.dp.toPx())
                lineTo(center.x - 4.5.dp.toPx(), center.y + 4.dp.toPx())
                close()
            }
            drawPath(p, Color.White)
        }
    }
}
