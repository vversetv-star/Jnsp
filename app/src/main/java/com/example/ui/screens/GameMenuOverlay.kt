package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.GameCatalog
import com.example.game.model.HudSnapshot
import com.example.game.model.MenuPage
import com.example.game.model.WorldId
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HeroCrimson
import com.example.ui.theme.HeroCrimsonDark
import com.example.ui.theme.PlasmaViolet
import com.example.ui.theme.SolarGold
import com.example.ui.theme.TextMuted

@Composable
fun GameMenuOverlay(
    hud: HudSnapshot,
    onContinue: () -> Unit,
    onNewGame: () -> Unit,
    onResume: () -> Unit,
    onNavigatePage: (MenuPage) -> Unit,
    onSelectMission: (Int) -> Unit,
    onSelectWorld: (Int) -> Unit,
    onUpgradeStat: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onCycleGraphics: () -> Unit,
    onCycleCameraSpeed: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xA6070A14),
                        Color(0xD8070A14),
                        Color(0xEE070A14)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Hero Logo Title
            Text(
                text = stringResource(R.string.game_title),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 54.sp,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 4.sp,
                    shadow = Shadow(color = HeroCrimsonDark, blurRadius = 10f)
                ),
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.game_subtitle),
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 3.sp),
                color = ElectricCyan,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(2.dp))

            when (hud.menuPage) {
                MenuPage.MAIN -> {
                    Text(
                        text = hud.menuMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    if (hud.hasStartedSession) {
                        MenuActionButton(
                            label = stringResource(R.string.btn_resume),
                            icon = Icons.Rounded.PlayArrow,
                            accent = HeroCrimson,
                            filled = true,
                            testTag = "menu_resume_button",
                            onClick = onResume
                        )
                        MenuActionButton(
                            label = stringResource(R.string.btn_missions),
                            icon = Icons.Rounded.Flag,
                            accent = ElectricCyan,
                            testTag = "menu_missions_button",
                            onClick = { onNavigatePage(MenuPage.MISSIONS) }
                        )
                        MenuActionButton(
                            label = stringResource(R.string.btn_locations),
                            icon = Icons.Rounded.Public,
                            accent = PlasmaViolet,
                            testTag = "menu_locations_button",
                            onClick = { onNavigatePage(MenuPage.LOCATIONS) }
                        )
                        val ptSuffix = if (hud.upgradePoints > 0) " (${hud.upgradePoints})" else ""
                        MenuActionButton(
                            label = "${stringResource(R.string.btn_upgrades)}$ptSuffix",
                            icon = Icons.Rounded.AutoAwesome,
                            accent = if (hud.upgradePoints > 0) SolarGold else ElectricCyan,
                            testTag = "menu_upgrades_button",
                            onClick = { onNavigatePage(MenuPage.UPGRADES) }
                        )
                    } else {
                        MenuActionButton(
                            label = stringResource(R.string.btn_continue),
                            icon = Icons.Rounded.PlayArrow,
                            accent = ElectricCyan,
                            enabled = hud.hasSavedGame,
                            testTag = "menu_continue_button",
                            onClick = onContinue
                        )
                        MenuActionButton(
                            label = stringResource(R.string.btn_new_game),
                            icon = Icons.Rounded.Bolt,
                            accent = HeroCrimson,
                            filled = true,
                            testTag = "menu_new_game_button",
                            onClick = onNewGame
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    // Compact Settings Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val graphicsText = when (hud.graphicsQuality) {
                            0 -> stringResource(R.string.btn_graphics_low)
                            2 -> stringResource(R.string.btn_graphics_high)
                            else -> stringResource(R.string.btn_graphics_med)
                        }
                        SettingChipButton(
                            label = if (hud.muted) stringResource(R.string.btn_sound_off) else stringResource(R.string.btn_sound_on),
                            icon = if (hud.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            testTag = "menu_sound_toggle",
                            modifier = Modifier.weight(1f),
                            onClick = onToggleMute
                        )
                        SettingChipButton(
                            label = graphicsText,
                            icon = Icons.Rounded.Tune,
                            testTag = "menu_graphics_toggle",
                            modifier = Modifier.weight(1f),
                            onClick = onCycleGraphics
                        )
                    }
                    SettingChipButton(
                        label = stringResource(R.string.btn_camera_speed, hud.cameraSpeed),
                        icon = Icons.Rounded.Videocam,
                        testTag = "menu_camera_speed_toggle",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onCycleCameraSpeed
                    )

                    Text(
                        text = stringResource(R.string.controls_hint),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                MenuPage.MISSIONS -> {
                    Text(
                        text = stringResource(R.string.btn_missions).uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = SolarGold
                    )
                    GameCatalog.missions.forEach { m ->
                        val worldName = WorldId.fromIndex(m.worldIndex).displayName
                        MenuActionButton(
                            label = m.name,
                            subtitle = worldName,
                            icon = Icons.Rounded.Flag,
                            accent = if (m.worldIndex == 1) PlasmaViolet else if (m.worldIndex == 2) Color(0xFF22D37A) else ElectricCyan,
                            testTag = "mission_item_${m.index}",
                            onClick = { onSelectMission(m.index) }
                        )
                    }
                    MenuActionButton(
                        label = stringResource(R.string.btn_back),
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        accent = Color.White,
                        testTag = "menu_back_button",
                        onClick = { onNavigatePage(MenuPage.MAIN) }
                    )
                }

                MenuPage.LOCATIONS -> {
                    Text(
                        text = stringResource(R.string.btn_locations).uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = PlasmaViolet
                    )
                    WorldId.entries.forEach { w ->
                        val isHere = hud.world == w
                        MenuActionButton(
                            label = w.displayName,
                            subtitle = if (isHere) "Current Realm" else "Teleport Now",
                            icon = Icons.Rounded.Explore,
                            accent = if (w == WorldId.DARK_WORLD) PlasmaViolet else if (w == WorldId.POWER_ISLAND) Color(0xFF22FFEE) else ElectricCyan,
                            filled = isHere,
                            testTag = "location_item_${w.index}",
                            onClick = { onSelectWorld(w.index) }
                        )
                    }
                    MenuActionButton(
                        label = stringResource(R.string.btn_back),
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        accent = Color.White,
                        testTag = "menu_back_button",
                        onClick = { onNavigatePage(MenuPage.MAIN) }
                    )
                }

                MenuPage.UPGRADES -> {
                    Text(
                        text = stringResource(R.string.btn_upgrades).uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = SolarGold
                    )
                    Text(
                        text = stringResource(R.string.upgrade_points_label, hud.upgradePoints),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (hud.upgradePoints > 0) SolarGold else TextMuted
                    )
                    MenuActionButton(
                        label = stringResource(R.string.upgrade_item_label, stringResource(R.string.upgrade_health), hud.upgradeHealth),
                        subtitle = "+30 Max HP",
                        icon = Icons.Rounded.Favorite,
                        accent = HeroCrimson,
                        enabled = hud.upgradePoints > 0,
                        testTag = "upgrade_health_button",
                        onClick = { onUpgradeStat(0) }
                    )
                    MenuActionButton(
                        label = stringResource(R.string.upgrade_item_label, stringResource(R.string.upgrade_energy), hud.upgradeEnergy),
                        subtitle = "+25 Max Energy",
                        icon = Icons.Rounded.Bolt,
                        accent = ElectricCyan,
                        enabled = hud.upgradePoints > 0,
                        testTag = "upgrade_energy_button",
                        onClick = { onUpgradeStat(1) }
                    )
                    MenuActionButton(
                        label = stringResource(R.string.upgrade_item_label, stringResource(R.string.upgrade_damage), hud.upgradeDamage),
                        subtitle = "+25% Attack & Power Damage",
                        icon = Icons.Rounded.AutoAwesome,
                        accent = SolarGold,
                        enabled = hud.upgradePoints > 0,
                        testTag = "upgrade_damage_button",
                        onClick = { onUpgradeStat(2) }
                    )
                    MenuActionButton(
                        label = stringResource(R.string.btn_back),
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        accent = Color.White,
                        testTag = "menu_back_button",
                        onClick = { onNavigatePage(MenuPage.MAIN) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    subtitle: String? = null,
    filled: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag(testTag)
            .alpha(if (enabled) 1f else 0.42f)
            .clip(shape)
            .background(
                if (filled) Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.72f)))
                else Brush.horizontalGradient(listOf(Color(0xD9121A30), Color(0xD90E1426)))
            )
            .border(1.8.dp, accent, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (filled) Color.White else accent,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.75f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SettingChipButton(
    label: String,
    icon: ImageVector,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
            .clip(shape)
            .background(Color(0xC0121A30))
            .border(1.2.dp, ElectricCyan.copy(alpha = 0.6f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ElectricCyan,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
            color = Color.White,
            maxLines = 1
        )
    }
}
