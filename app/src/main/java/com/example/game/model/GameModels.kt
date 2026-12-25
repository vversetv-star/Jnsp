package com.example.game.model

enum class WorldId(
    val index: Int,
    val displayName: String,
    val skyColorHex: Int,
    val groundColorHex: Int,
    val windowGlowHex: Int
) {
    MEGA_CITY(0, "Mega City", 0x6D8FC0, 0x26303A, 0x8A7A40),
    DARK_WORLD(1, "Dark World", 0x1A0826, 0x1B1224, 0x5A1280),
    POWER_ISLAND(2, "Power Island", 0x7FD4C8, 0x2F6B3A, 0x1188AA);

    companion object {
        fun fromIndex(i: Int): WorldId = entries.getOrElse(i) { MEGA_CITY }
    }
}

enum class PowerType(
    val index: Int,
    val label: String,
    val energyCost: Float,
    val cooldownSec: Float,
    val colorHex: Int
) {
    ENERGY(0, "Energy", 12f, 0.5f, 0x22CCFF),
    LIGHTNING(1, "Lightning", 30f, 4f, 0xFFEE55),
    FIRE(2, "Fire", 35f, 6f, 0xFF5511),
    ICE(3, "Ice", 30f, 8f, 0x99EEFF),
    GRAVITY(4, "Gravity", 30f, 8f, 0xAA66FF),
    SHADOW(5, "Shadow", 25f, 12f, 0x8855DD),
    PORTAL(6, "Portal", 40f, 10f, 0xAA22FF),
    COSMIC(7, "Cosmic", 70f, 20f, 0xFF66EE)
}

enum class MissionType { KILL, SAVE, GEM, BOSS }

data class MissionDef(
    val index: Int,
    val name: String,
    val worldIndex: Int,
    val type: MissionType,
    val goal: Int
)

object GameCatalog {
    val storyTasks = listOf(
        "Chapter 1: Reach the blue energy source",
        "Chapter 1: Defeat 5 city criminals",
        "Chapter 2: Enter the purple portal",
        "Chapter 2: Defeat 6 Dark Warriors",
        "Boss: Defeat the Shadow Warrior",
        "Stage 1 complete. Explore and keep training"
    )

    val missions = listOf(
        MissionDef(0, "City clean-up: defeat 8 enemies", 0, MissionType.KILL, 8),
        MissionDef(1, "Rescue 4 citizens", 0, MissionType.SAVE, 4),
        MissionDef(2, "Collect 6 power crystals", 2, MissionType.GEM, 6),
        MissionDef(3, "Island guardians: defeat 10", 2, MissionType.KILL, 10),
        MissionDef(4, "Dark hunt: defeat 12", 1, MissionType.KILL, 12),
        MissionDef(5, "Boss fight: Shadow Warrior", 1, MissionType.BOSS, 1)
    )
}

data class ActiveMission(
    val def: MissionDef,
    val progress: Int = 0
)

data class PlayerSave(
    val lv: Int = 1,
    val xp: Int = 0,
    val storyStep: Int = 0,
    val killCount: Int = 0,
    val worldIndex: Int = 0,
    val hp: Float = 100f,
    val en: Float = 100f,
    val upgradeHealth: Int = 0,
    val upgradeEnergy: Int = 0,
    val upgradeDamage: Int = 0,
    val upgradePoints: Int = 0,
    val x: Float = 0f,
    val z: Float = 0f
) {
    val maxHp: Float get() = 80f + lv * 20f + upgradeHealth * 30f
    val maxEn: Float get() = 90f + lv * 10f + upgradeEnergy * 25f
    val xpGoal: Int get() = lv * 100
    val damageMultiplier: Float get() = 1f + upgradeDamage * 0.25f
}

enum class MenuPage {
    MAIN, MISSIONS, LOCATIONS, UPGRADES
}

data class RadarDot(
    val dx: Float,
    val dz: Float,
    val colorArgb: Int,
    val sizeDp: Float
)

data class HudSnapshot(
    val isPlaying: Boolean = false,
    val hasStartedSession: Boolean = false,
    val hasSavedGame: Boolean = false,
    val menuMessage: String = "Masked Hero, the portals are opening.",
    val menuPage: MenuPage = MenuPage.MAIN,
    val muted: Boolean = false,
    val graphicsQuality: Int = 1,
    val cameraSpeed: Int = 1,
    val level: Int = 1,
    val xp: Int = 0,
    val xpGoal: Int = 100,
    val world: WorldId = WorldId.MEGA_CITY,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val en: Float = 100f,
    val maxEn: Float = 100f,
    val upgradeHealth: Int = 0,
    val upgradeEnergy: Int = 0,
    val upgradeDamage: Int = 0,
    val upgradePoints: Int = 0,
    val isFlying: Boolean = false,
    val isStealthed: Boolean = false,
    val stealthRatio: Float = 0f,
    val taskText: String = GameCatalog.storyTasks[0],
    val bossVisible: Boolean = false,
    val bossHp: Float = 0f,
    val bossMaxHp: Float = 700f,
    val bossRage: Boolean = false,
    val powerCooldowns: List<Float> = List(8) { 0f },
    val powerReady: List<Boolean> = List(8) { true },
    val radarDots: List<RadarDot> = emptyList(),
    val playerYawRad: Float = 0f,
    val comboCount: Int = 0,
    val damageFlash: Float = 0f,
    val toastBanner: String? = null
)
