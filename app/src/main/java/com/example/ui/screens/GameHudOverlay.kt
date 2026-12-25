package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.HudSnapshot
import com.example.ui.components.ActionPad
import com.example.ui.components.PowerPad
import com.example.ui.components.RadarMinimap
import com.example.ui.components.VirtualJoystick
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HeroCrimson
import com.example.ui.theme.HeroCrimsonGlow
import com.example.ui.theme.PlasmaViolet
import com.example.ui.theme.SolarGold

@Composable
fun GameHudOverlay(
    hud: HudSnapshot,
    onMenuClick: () -> Unit,
    onJoystickMove: (Float, Float) -> Unit,
    onPower: (Int) -> Unit,
    onFlyToggle: () -> Unit,
    onDownHeld: (Boolean) -> Unit,
    onJumpDown: () -> Unit,
    onJumpUp: () -> Unit,
    onDodge: () -> Unit,
    onHeavy: () -> Unit,
    onAttack: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight

        // Screen edge crimson flash when damaged
        if (hud.damageFlash > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                HeroCrimson.copy(alpha = (hud.damageFlash * 0.55f).coerceIn(0f, 0.55f))
                            )
                        )
                    )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // TOP LEFT: Hero stats, HP/EN bars, Mission objective, Combo
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .widthIn(max = if (isLandscape) 290.dp else 235.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(
                        R.string.stat_label,
                        hud.level,
                        hud.xp,
                        hud.xpGoal,
                        hud.world.displayName
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                HudProgressBar(
                    fraction = (hud.hp / hud.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f),
                    fillColor = HeroCrimson,
                    glowColor = HeroCrimsonGlow,
                    heightDp = 10
                )
                HudProgressBar(
                    fraction = (hud.en / hud.maxEn.coerceAtLeast(1f)).coerceIn(0f, 1f),
                    fillColor = ElectricCyan,
                    glowColor = Color(0xFF77DDFF),
                    heightDp = 8
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x99070A14))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = hud.taskText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                AnimatedVisibility(visible = hud.comboCount > 1, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        text = "${hud.comboCount}x COMBO",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 20.sp,
                            fontStyle = FontStyle.Italic
                        ),
                        color = SolarGold
                    )
                }
                if (hud.isStealthed) {
                    Text(
                        text = "SHADOW CLOAK ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = PlasmaViolet
                    )
                }
            }

            // TOP RIGHT: Menu button + Tactical Radar Minimap
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hud_menu_button")
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xCC121A30))
                        .border(1.6.dp, ElectricCyan, RoundedCornerShape(24.dp))
                        .clickable(onClick = onMenuClick)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = stringResource(R.string.cd_menu_button),
                        tint = Color.White
                    )
                    Text(
                        text = stringResource(R.string.btn_menu).uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = Color.White
                    )
                }

                RadarMinimap(
                    dots = hud.radarDots,
                    playerYawRad = hud.playerYawRad,
                    size = if (isLandscape) 82.dp else 94.dp
                )
            }

            // TOP CENTER: Boss Health Bar & Toast Banner
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isLandscape) 4.dp else 94.dp)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(0.68f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(visible = hud.bossVisible, enter = fadeIn(), exit = fadeOut()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (hud.bossRage) "${stringResource(R.string.boss_label)} • RAGE" else stringResource(R.string.boss_label),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = if (hud.bossRage) Color(0xFFFF3377) else PlasmaViolet
                        )
                        Spacer(Modifier.height(2.dp))
                        HudProgressBar(
                            fraction = (hud.bossHp / hud.bossMaxHp.coerceAtLeast(1f)).coerceIn(0f, 1f),
                            fillColor = if (hud.bossRage) Color(0xFFFF1A66) else PlasmaViolet,
                            glowColor = HeroCrimsonGlow,
                            heightDp = 12
                        )
                    }
                }

                AnimatedVisibility(
                    visible = hud.toastBanner != null,
                    enter = fadeIn() + slideInVertically { -it / 2 },
                    exit = fadeOut() + slideOutVertically { -it / 2 }
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xDC0E1426))
                            .border(1.2.dp, SolarGold.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = hud.toastBanner.orEmpty(),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = SolarGold
                        )
                    }
                }
            }

            // BOTTOM LEFT: Analog Joystick
            VirtualJoystick(
                onMove = onJoystickMove,
                size = if (isLandscape) 124.dp else 132.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 8.dp)
            )

            // BOTTOM RIGHT: Powers + Action Buttons (adaptive Portrait vs Landscape)
            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PowerPad(
                        cooldowns = hud.powerCooldowns,
                        ready = hud.powerReady,
                        onPower = onPower
                    )
                    ActionPad(
                        isFlying = hud.isFlying,
                        onFlyToggle = onFlyToggle,
                        onDownHeld = onDownHeld,
                        onJumpDown = onJumpDown,
                        onJumpUp = onJumpUp,
                        onDodge = onDodge,
                        onHeavy = onHeavy,
                        onAttack = onAttack
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 4.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PowerPad(
                        cooldowns = hud.powerCooldowns,
                        ready = hud.powerReady,
                        onPower = onPower
                    )
                    ActionPad(
                        isFlying = hud.isFlying,
                        onFlyToggle = onFlyToggle,
                        onDownHeld = onDownHeld,
                        onJumpDown = onJumpDown,
                        onJumpUp = onJumpUp,
                        onDodge = onDodge,
                        onHeavy = onHeavy,
                        onAttack = onAttack
                    )
                }
            }
        }
    }
}

@Composable
private fun HudProgressBar(
    fraction: Float,
    fillColor: Color,
    glowColor: Color,
    heightDp: Int
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(shape)
            .background(Color(0xA6000000))
            .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .background(Brush.horizontalGradient(listOf(fillColor, glowColor)))
        )
    }
}
