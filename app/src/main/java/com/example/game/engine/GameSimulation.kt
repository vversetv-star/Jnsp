package com.example.game.engine

import com.example.game.model.ActiveMission
import com.example.game.model.GameCatalog
import com.example.game.model.MissionType
import com.example.game.model.PlayerSave
import com.example.game.model.PowerType
import com.example.game.model.RadarDot
import com.example.game.model.WorldId
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class SolidBox(
    val x: Float,
    val z: Float,
    val halfWidth: Float,
    val height: Float,
    val colorHex: Int,
    val windowHex: Int
)

class PropMesh(
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float,
    val height: Float,
    val colorHex: Int,
    val isCrystal: Boolean = false
)

class PortalRing(
    val worldIndex: Int,
    val x: Float,
    val z: Float,
    val colorHex: Int,
    val label: String
)

class CharacterState(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var yaw: Float = 0f,
    var pitchTilt: Float = 0f,
    var rollTilt: Float = 0f,
    var armL: Float = 0f,
    var armR: Float = 0f,
    var legL: Float = 0f,
    var legR: Float = 0f,
    var kneeArmL: Float = -0.35f,
    var kneeArmR: Float = -0.35f,
    var kneeLegL: Float = 0.05f,
    var kneeLegR: Float = 0.05f,
    var alpha: Float = 1f,
    val bodyHex: Int,
    val trimHex: Int,
    val eyeHex: Int,
    val chestHex: Int,
    val scale: Float = 1f
)

class FoeEntity(
    val state: CharacterState,
    var hp: Float,
    val maxHp: Float,
    val isBoss: Boolean,
    var cooldown: Float = 1f,
    var stun: Float = 0f,
    var lifted: Boolean = false,
    var hitFlash: Float = 0f
)

class CollectibleEntity(
    val worldIndex: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    val isCitizen: Boolean
)

class ProjectileEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    val dx: Float,
    val dy: Float,
    val dz: Float,
    val dmg: Float,
    val radius: Float,
    val colorHex: Int,
    var life: Float = 1.5f
)

class ParticleFx(
    var x: Float,
    var y: Float,
    var z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val colorHex: Int,
    var size: Float,
    var life: Float,
    val maxLife: Float
)

class WaveFx(
    val x: Float,
    val y: Float,
    val z: Float,
    val colorHex: Int,
    var scale: Float,
    val growRate: Float,
    var life: Float,
    val maxLife: Float
)

class ZapSegmentFx(
    val x1: Float,
    val y1: Float,
    val z1: Float,
    val x2: Float,
    val y2: Float,
    val z2: Float,
    val colorHex: Int,
    var life: Float
)

interface SimEventListener {
    fun onJump()
    fun onFlyToggle()
    fun onFootstep()
    fun onAttack(heavy: Boolean)
    fun onDodge()
    fun onHit()
    fun onPlayerHurt()
    fun onPickup()
    fun onTravel()
    fun onPower(index: Int)
    fun onMissionComplete()
    fun onMenuRequested(message: String)
    fun onSaveRequested(save: PlayerSave)
    fun onBanner(message: String)
}

class GameSimulation(private val listener: SimEventListener) {

    // Deterministic worlds so layout is consistent across reloads
    val buildings: Array<MutableList<SolidBox>> = Array(3) { mutableListOf() }
    val props: Array<MutableList<PropMesh>> = Array(3) { mutableListOf() }

    val sourceRing = PortalRing(0, 0f, -60f, 0x22AAFF, "Source")
    val portalRing = PortalRing(0, 60f, 0f, 0xAA22FF, "Portal")
    val backDarkRing = PortalRing(1, 0f, 20f, 0x22AAFF, "Return")
    val backIslandRing = PortalRing(2, 0f, 20f, 0x22AAFF, "Return")

    val hero = CharacterState(
        bodyHex = 0x12131A,
        trimHex = 0x9B1124,
        eyeHex = 0xFF1A2E,
        chestHex = 0x22BBFF,
        scale = 1f
    )

    val foes = mutableListOf<FoeEntity>()
    val items = mutableListOf<CollectibleEntity>()
    val shots = mutableListOf<ProjectileEntity>()
    val particles = mutableListOf<ParticleFx>()
    val waves = mutableListOf<WaveFx>()
    val zapSegments = mutableListOf<ZapSegmentFx>()

    var save: PlayerSave = PlayerSave()
    var activeMission: ActiveMission? = null

    var isRunning = false
    var hasStarted = false
    var time = 0f
    var camYaw = 0f
    var camPitch = 0.36f
    var screenShake = 0f
    var damageFlash = 0f

    // Player movement & combat timers
    var moveX = 0f
    var moveY = 0f
    var heldUp = false
    var heldDown = false
    var isFlying = false
    private var verticalVel = 0f
    private var jumps = 0
    private var attackTimer = 0f
    private var castTimer = 0f
    private var dodgeTimer = 0f
    private var invulnTimer = 0f
    private var stealthTimer = 0f
    private var comboStep = 0
    var displayCombo = 0
    private var comboResetTimer = 0f
    private var respawnTimer = 0f
    private var footstepAccum = 0f

    val powerCooldowns = FloatArray(8)

    private val rng = Random(4219)

    init {
        buildWorlds()
    }

    private fun buildWorlds() {
        val cityColors = intArrayOf(0x44546E, 0x5B6478, 0x364A5C)
        for (w in 0..2) {
            var x = -120
            while (x <= 120) {
                var z = -120
                while (z <= 120) {
                    val skip = w == 2 ||
                        (abs(x) < 31 && abs(z) < 31) ||
                        rng.nextFloat() < 0.16f ||
                        (x == 0 && z == -60) ||
                        (x == 60 && z == 0)
                    if (!skip) {
                        val bw = 14f + rng.nextFloat() * 6f
                        val bh = if (w == 0) 22f + rng.nextFloat() * 44f else 6f + rng.nextFloat() * 22f
                        val col = if (w == 0) cityColors[rng.nextInt(cityColors.size)] else 0x2A1C38
                        val win = if (w == 0) 0xB89F55 else 0x8A28CC
                        buildings[w].add(SolidBox(x.toFloat(), z.toFloat(), bw * 0.5f, bh, col, win))
                    }
                    z += 30
                }
                x += 30
            }
        }
        // Power Island trees, mountain peaks, and glowing cyan crystals
        for (i in 0 until 105) {
            val px = rng.nextFloat() * 270f - 135f
            val pz = rng.nextFloat() * 270f - 135f
            if (hypot(px, pz) < 28f) continue
            val isMountain = i < 14
            val radius = if (isMountain) 16f else 2.8f
            val height = if (isMountain) 38f else 5f + rng.nextFloat() * 4.5f
            val col = if (isMountain) 0x55606A else 0x1F8A4C
            props[2].add(PropMesh(px, height * 0.5f, pz, radius, height, col, isCrystal = false))
            if (i % 5 == 0) {
                props[2].add(PropMesh(px + 4.2f, 2f, pz, 0.9f, 4f, 0x22FFEE, isCrystal = true))
            }
        }
    }

    fun startNewOrLoaded(loaded: PlayerSave) {
        save = loaded.copy(
            hp = loaded.hp.coerceIn(1f, loaded.maxHp),
            en = loaded.en.coerceIn(0f, loaded.maxEn)
        )
        hasStarted = true
        activeMission = null
        items.clear()
        travel(save.worldIndex, playSound = false)
        hero.x = save.x
        hero.z = save.z
        hero.y = if (isBlocked(hero.x, 0f, hero.z)) groundHeight(hero.x, 200f, hero.z) else 0f
        isRunning = true
        respawnFoes()
    }

    fun travel(worldIndex: Int, playSound: Boolean = true) {
        val w = worldIndex.coerceIn(0, 2)
        save = save.copy(worldIndex = w)
        hero.x = 0f
        hero.y = 0f
        hero.z = 0f
        isFlying = false
        verticalVel = 0f
        jumps = 0
        respawnFoes()
        if (playSound) listener.onTravel()
    }

    fun startMission(index: Int) {
        val def = GameCatalog.missions.getOrNull(index) ?: return
        items.clear()
        activeMission = ActiveMission(def, 0)
        travel(def.worldIndex)
        if (def.type == MissionType.SAVE || def.type == MissionType.GEM) {
            val xs = floatArrayOf(-45f, -15f, 15f, 45f)
            for (k in 0 until def.goal) {
                val ix = xs[k % 4]
                val iz = if (k < 4) 25f + k * 8f else -30f - k * 4f
                items.add(
                    CollectibleEntity(
                        worldIndex = def.worldIndex,
                        x = ix,
                        y = if (def.type == MissionType.GEM) 1.5f else 0f,
                        z = iz,
                        isCitizen = def.type == MissionType.SAVE
                    )
                )
            }
        }
        if (def.type == MissionType.BOSS && foes.none { it.isBoss }) {
            addFoe(isBoss = true)
        }
        listener.onBanner("Started: ${def.name}")
    }

    fun upgradeStat(statIndex: Int) {
        if (save.upgradePoints <= 0) return
        save = when (statIndex) {
            0 -> save.copy(upgradePoints = save.upgradePoints - 1, upgradeHealth = save.upgradeHealth + 1).let {
                it.copy(hp = (it.hp + 30f).coerceAtMost(it.maxHp))
            }
            1 -> save.copy(upgradePoints = save.upgradePoints - 1, upgradeEnergy = save.upgradeEnergy + 1).let {
                it.copy(en = (it.en + 25f).coerceAtMost(it.maxEn))
            }
            else -> save.copy(upgradePoints = save.upgradePoints - 1, upgradeDamage = save.upgradeDamage + 1)
        }
        listener.onSaveRequested(currentSaveSnapshot())
    }

    fun currentSaveSnapshot(): PlayerSave = save.copy(x = hero.x, z = hero.z)

    private fun respawnFoes() {
        foes.clear()
        shots.clear()
        val isBossWave = save.storyStep == 4 && save.worldIndex == 1
        val count = if (isBossWave) 1 else 6
        for (i in 0 until count) {
            addFoe(isBoss = isBossWave)
        }
    }

    private fun addFoe(isBoss: Boolean) {
        val w = save.worldIndex
        val state = when {
            isBoss -> CharacterState(bodyHex = 0x09070F, trimHex = 0x3D1260, eyeHex = 0xFF2211, chestHex = 0xBB22FF, scale = 2.5f)
            w == 2 -> CharacterState(bodyHex = 0x1D5C46, trimHex = 0xC9A227, eyeHex = 0x66FFAA, chestHex = 0x22FFEE, scale = 1f)
            w == 1 -> CharacterState(bodyHex = 0x2B1540, trimHex = 0x16121C, eyeHex = 0xCC55FF, chestHex = 0x8822CC, scale = 1f)
            else -> CharacterState(bodyHex = 0x6B5A45, trimHex = 0x2B2F38, eyeHex = 0xFFCC00, chestHex = 0x000000, scale = 1f)
        }
        val a = Random.nextFloat() * 6.283f
        val d = 16f + Random.nextFloat() * 14f
        state.x = (hero.x + cos(a) * d).coerceIn(-135f, 135f)
        state.z = (hero.z + sin(a) * d).coerceIn(-135f, 135f)
        if (isBlocked(state.x, 0f, state.z)) {
            state.x = (hero.x + 14f).coerceIn(-130f, 130f)
            state.z = (hero.z + 14f).coerceIn(-130f, 130f)
        }
        val maxHp = if (isBoss) 700f else if (w > 0) 75f else 40f
        foes.add(FoeEntity(state, maxHp, maxHp, isBoss, cooldown = 1f))
    }

    fun triggerJump() {
        if (!isRunning) return
        heldUp = true
        if (!isFlying && jumps < 2) {
            jumps++
            verticalVel = 13.5f
            listener.onJump()
            burst(hero.x, hero.y, hero.z, if (jumps == 2) 0x22CCFF else 0xFFFFFF, 8, 5f)
        }
    }

    fun releaseJump() {
        heldUp = false
    }

    fun toggleFly() {
        if (!isRunning) return
        isFlying = !isFlying
        if (isFlying) {
            hero.y += 2.8f
            verticalVel = 0f
            wave(hero.x, hero.y, hero.z, 0x22CCFF, 4f)
        }
        listener.onFlyToggle()
    }

    fun triggerDodge() {
        if (!isRunning || dodgeTimer > -0.45f) return
        dodgeTimer = 0.22f
        invulnTimer = 0.65f
        listener.onDodge()
        burst(hero.x, hero.y + 1.2f, hero.z, 0x22CCFF, 12, 9f)
    }

    fun triggerAttack(heavy: Boolean) {
        if (!isRunning || attackTimer > 0f) return
        comboStep = (comboStep + 1) % 3
        attackTimer = if (heavy) 0.52f else 0.22f
        nearestFoe(10f)
        listener.onAttack(heavy)
        val range = if (heavy) 6.5f else 4.5f
        val baseDmg = if (heavy) 34f else if (comboStep == 0) 24f else 14f
        var hitAny = false
        for (f in foes.toList()) {
            val d = dist(hero.x, hero.y, hero.z, f.state.x, f.state.y, f.state.z)
            if (d < range + if (f.isBoss) 2.2f else 0f) {
                hitFoe(f, baseDmg)
                hitAny = true
            }
        }
        if (heavy) {
            wave(hero.x, hero.y + 0.5f, hero.z, 0xFF4658, 6.5f)
            screenShake = max(screenShake, 0.25f)
        } else if (hitAny) {
            screenShake = max(screenShake, 0.1f)
        }
    }

    fun triggerPower(index: Int) {
        if (!isRunning || index !in 0..7) return
        val p = PowerType.entries[index]
        if (powerCooldowns[index] > 0f || save.en < p.energyCost) return
        save = save.copy(en = save.en - p.energyCost)
        powerCooldowns[index] = p.cooldownSec
        castTimer = 0.45f
        listener.onPower(index)

        val col = p.colorHex
        burst(hero.x, hero.y + 1.5f, hero.z, col, 22, 9f)
        val target = nearestFoe(48f)
        val dirX: Float
        val dirY: Float
        val dirZ: Float
        if (target != null) {
            val dx = target.state.x - hero.x
            val dy = (target.state.y + 1.6f) - (hero.y + 1.6f)
            val dz = target.state.z - hero.z
            val d = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
            dirX = dx / d; dirY = dy / d; dirZ = dz / d
        } else {
            dirX = sin(hero.yaw); dirY = 0f; dirZ = cos(hero.yaw)
        }

        when (index) {
            0 -> spawnBolt(hero.x, hero.y + 1.8f, hero.z, dirX, dirY, dirZ, col, 32f, 2.8f) // Energy
            1 -> { // Lightning
                for (f in nearFoes(22f)) {
                    spawnZap(f.state.x, f.state.y, f.state.z, col)
                    hitFoe(f, 48f)
                }
                spawnZap(hero.x + dirX * 7f, hero.y, hero.z + dirZ * 7f, col)
                screenShake = max(screenShake, 0.35f)
            }
            2 -> { // Fireball
                spawnBolt(hero.x, hero.y + 1.8f, hero.z, dirX, dirY, dirZ, col, 78f, 8.5f)
                screenShake = max(screenShake, 0.25f)
            }
            3 -> { // Ice Nova
                wave(hero.x, hero.y + 0.5f, hero.z, col, 15f)
                for (f in nearFoes(16.5f)) {
                    f.stun = if (f.isBoss) 1.5f else 4f
                    f.lifted = false
                    burst(f.state.x, f.state.y + 1.5f, f.state.z, col, 12, 4f)
                    hitFoe(f, 18f)
                }
            }
            4 -> { // Gravity Lift
                wave(hero.x, hero.y + 0.5f, hero.z, col, 17f)
                for (f in nearFoes(19f)) {
                    f.stun = if (f.isBoss) 1.1f else 2.2f
                    f.lifted = true
                }
            }
            5 -> { // Shadow Cloak
                stealthTimer = 6f
                listener.onBanner("Shadow Cloak active")
            }
            6 -> { // Portal Shift
                val nextW = (save.worldIndex + 1) % 3
                travel(nextW)
                wave(hero.x, hero.y + 0.8f, hero.z, col, 11f)
                if (save.storyStep == 2 && nextW > 0) advanceStory()
            }
            7 -> { // Cosmic Nova
                wave(hero.x, hero.y + 0.4f, hero.z, col, 12f)
                wave(hero.x, hero.y + 0.8f, hero.z, col, 22f)
                wave(hero.x, hero.y + 1.2f, hero.z, col, 32f)
                burst(hero.x, hero.y + 2f, hero.z, col, 48, 30f)
                for (f in nearFoes(34f)) {
                    hitFoe(f, 165f)
                }
                screenShake = max(screenShake, 0.7f)
            }
        }
    }

    private fun spawnBolt(
        x: Float, y: Float, z: Float,
        dx: Float, dy: Float, dz: Float,
        col: Int, dmg: Float, radius: Float
    ) {
        shots.add(ProjectileEntity(x, y, z, dx, dy, dz, dmg, radius, col, life = 1.6f))
    }

    private fun spawnZap(tx: Float, ty: Float, tz: Float, col: Int) {
        var ax = tx; var ay = ty + 28f; var az = tz
        for (i in 1..8) {
            val bx = tx + if (i < 8) (Random.nextFloat() * 4f - 2f) else 0f
            val by = ty + 28f - i * 3.5f
            val bz = tz + if (i < 8) (Random.nextFloat() * 4f - 2f) else 0f
            zapSegments.add(ZapSegmentFx(ax, ay, az, bx, by, bz, col, 0.28f))
            ax = bx; ay = by; az = bz
        }
    }

    private fun burst(x: Float, y: Float, z: Float, colorHex: Int, count: Int, speed: Float) {
        if (particles.size > 180) return
        val actual = min(count, 180 - particles.size)
        for (i in 0 until actual) {
            val life = 0.35f + Random.nextFloat() * 0.45f
            particles.add(
                ParticleFx(
                    x = x,
                    y = y + 0.5f,
                    z = z,
                    vx = (Random.nextFloat() - 0.5f) * speed,
                    vy = (Random.nextFloat() - 0.25f) * speed,
                    vz = (Random.nextFloat() - 0.5f) * speed,
                    colorHex = colorHex,
                    size = 0.16f + Random.nextFloat() * 0.28f,
                    life = life,
                    maxLife = life
                )
            )
        }
    }

    private fun wave(x: Float, y: Float, z: Float, colorHex: Int, radius: Float) {
        if (waves.size > 18) return
        waves.add(WaveFx(x, y, z, colorHex, 0.8f, radius * 2.1f, 0.5f, 0.5f))
    }

    private fun nearestFoe(range: Float): FoeEntity? {
        var best: FoeEntity? = null
        var bestDist = range
        for (f in foes) {
            val d = dist(hero.x, hero.y, hero.z, f.state.x, f.state.y, f.state.z)
            if (d < bestDist) {
                bestDist = d
                best = f
            }
        }
        if (best != null) {
            hero.yaw = atan2(best.state.x - hero.x, best.state.z - hero.z)
        }
        return best
    }

    private fun nearFoes(range: Float): List<FoeEntity> =
        foes.filter { dist(hero.x, hero.y, hero.z, it.state.x, it.state.y, it.state.z) < range }

    private fun hitFoe(f: FoeEntity, rawDmg: Float) {
        if (!foes.contains(f)) return
        val dmg = rawDmg * save.damageMultiplier
        f.hp -= dmg
        f.hitFlash = 0.16f
        displayCombo++
        comboResetTimer = 2.4f
        burst(f.state.x, f.state.y + 1.8f, f.state.z, if (save.worldIndex > 0) 0xAA44FF else 0xFFAA33, 8, 9f)
        listener.onHit()

        val dx = f.state.x - hero.x
        val dz = f.state.z - hero.z
        val d = hypot(dx, dz).coerceAtLeast(0.01f)
        val push = if (f.isBoss) 0.35f else 1.5f
        val nx = (f.state.x + dx / d * push).coerceIn(-140f, 140f)
        val nz = (f.state.z + dz / d * push).coerceIn(-140f, 140f)
        if (!isBlocked(nx, f.state.y, nz)) {
            f.state.x = nx; f.state.z = nz
        }

        if (f.hp <= 0f) {
            foes.remove(f)
            burst(f.state.x, f.state.y + 1.8f, f.state.z, if (f.isBoss) 0xFF4658 else 0xFFEE55, if (f.isBoss) 38 else 16, 15f)
            gainXp(if (f.isBoss) 300 else 25)
            val m = activeMission
            if (m != null && m.def.worldIndex == save.worldIndex &&
                (m.def.type == MissionType.KILL || (m.def.type == MissionType.BOSS && f.isBoss))
            ) {
                incrementMission()
            }
            if ((save.storyStep == 1 && save.worldIndex == 0) || (save.storyStep == 3 && save.worldIndex == 1)) {
                val nextK = save.killCount + 1
                save = save.copy(killCount = nextK)
                val targetKills = if (save.worldIndex == 0) 5 else 6
                if (nextK >= targetKills) {
                    advanceStory()
                    return
                }
            }
            if (f.isBoss && save.storyStep == 4) {
                advanceStory()
                return
            }
        }
    }

    private fun incrementMission() {
        val m = activeMission ?: return
        val next = m.progress + 1
        if (next < m.def.goal) {
            activeMission = m.copy(progress = next)
            return
        }
        val finishedName = m.def.name
        activeMission = null
        gainXp(150)
        listener.onMissionComplete()
        listener.onSaveRequested(currentSaveSnapshot())
        isRunning = false
        listener.onMenuRequested("Mission complete: $finishedName. +150 XP!")
    }

    private fun advanceStory() {
        val nextStep = (save.storyStep + 1).coerceAtMost(5)
        save = save.copy(storyStep = nextStep, killCount = 0)
        gainXp(60)
        listener.onMissionComplete()
        if (nextStep == 4) respawnFoes()
        listener.onSaveRequested(currentSaveSnapshot())
        when (nextStep) {
            2 -> {
                isRunning = false
                listener.onMenuRequested("Chapter 1 cleared! Find the purple portal to Dark World.")
            }
            4 -> {
                isRunning = false
                listener.onMenuRequested("The Shadow Warrior has arrived! Prepare for the boss battle.")
            }
            5 -> {
                isRunning = false
                listener.onMenuRequested("Victory! The Shadow Warrior has fallen.")
            }
        }
    }

    private fun gainXp(amount: Int) {
        var lv = save.lv
        var xp = save.xp + amount
        var pt = save.upgradePoints
        var leveled = false
        while (xp >= lv * 100) {
            xp -= lv * 100
            lv++
            pt++
            leveled = true
        }
        save = save.copy(lv = lv, xp = xp, upgradePoints = pt)
        if (leveled) {
            save = save.copy(hp = save.maxHp, en = save.maxEn)
            listener.onBanner("LEVEL UP! Rank $lv (+1 Upgrade Point)")
            wave(hero.x, hero.y + 1f, hero.z, 0xFFEE55, 8f)
        }
    }

    fun step(dt: Float) {
        time += dt
        if (!isRunning) {
            // Showcase hero smoothly on menu screen
            hero.yaw = 0.35f + sin(time * 0.4f) * 0.25f
            hero.pitchTilt = 0f
            hero.armL = sin(time * 1.4f) * 0.08f
            hero.armR = -hero.armL
            hero.legL = 0f
            hero.legR = 0f
            hero.kneeArmL = -0.35f
            hero.kneeArmR = -0.35f
            hero.kneeLegL = 0.06f
            hero.kneeLegR = 0.06f
            return
        }

        screenShake = max(0f, screenShake - dt * 1.8f)
        damageFlash = max(0f, damageFlash - dt * 2.4f)
        attackTimer -= dt
        castTimer -= dt
        dodgeTimer -= dt
        invulnTimer -= dt
        stealthTimer = max(0f, stealthTimer - dt)
        hero.alpha = if (stealthTimer > 0f) 0.3f else 1f
        if (comboResetTimer > 0f) {
            comboResetTimer -= dt
            if (comboResetTimer <= 0f) displayCombo = 0
        }

        for (i in 0..7) {
            if (powerCooldowns[i] > 0f) powerCooldowns[i] = max(0f, powerCooldowns[i] - dt)
        }

        // Update particles, waves, lightning
        val pIt = particles.iterator()
        while (pIt.hasNext()) {
            val pt = pIt.next()
            pt.life -= dt
            if (pt.life <= 0f) pIt.remove()
            else {
                pt.x += pt.vx * dt
                pt.y += pt.vy * dt
                pt.z += pt.vz * dt
            }
        }
        val wIt = waves.iterator()
        while (wIt.hasNext()) {
            val wv = wIt.next()
            wv.life -= dt
            if (wv.life <= 0f) wIt.remove()
            else wv.scale += wv.growRate * dt
        }
        val zIt = zapSegments.iterator()
        while (zIt.hasNext()) {
            val zp = zIt.next()
            zp.life -= dt
            if (zp.life <= 0f) zIt.remove()
        }

        // Player movement
        var ix = moveX
        var iy = moveY
        var len = hypot(ix, iy)
        if (len > 1f) {
            ix /= len; iy /= len; len = 1f
        }
        val speed = when {
            dodgeTimer > 0f -> 38f
            isFlying -> 25f
            len > 0.92f -> 14.5f
            else -> 8.5f
        }
        val fx = sin(camYaw)
        val fz = cos(camYaw)
        var vx = fx * iy - fz * ix
        var vz = fz * iy + fx * ix
        if (dodgeTimer > 0f && len < 0.1f) {
            vx = -sin(hero.yaw)
            vz = -cos(hero.yaw)
        }
        val nx = (hero.x + vx * speed * dt).coerceIn(-145f, 145f)
        if (!isBlocked(nx, hero.y, hero.z)) hero.x = nx
        val nz = (hero.z + vz * speed * dt).coerceIn(-145f, 145f)
        if (!isBlocked(hero.x, hero.y, nz)) hero.z = nz

        if (len > 0.12f) {
            hero.yaw = atan2(vx, vz)
            if (!isFlying) {
                footstepAccum += dt * (if (speed > 12f) 1.5f else 1f)
                if (footstepAccum > 0.35f) {
                    footstepAccum = 0f
                    listener.onFootstep()
                }
            }
        }

        val ground = groundHeight(hero.x, hero.y, hero.z)
        if (isFlying) {
            val vert = (if (heldUp) 1f else 0f) - (if (heldDown) 1f else 0f)
            hero.y = (hero.y + vert * 14f * dt).coerceIn(ground, 98f)
            verticalVel = 0f
        } else {
            verticalVel -= 30f * dt
            hero.y += verticalVel * dt
            if (hero.y <= ground) {
                hero.y = ground
                verticalVel = 0f
                jumps = 0
            }
        }

        // Articulated hero pose
        hero.pitchTilt = if (isFlying && len > 0.25f) 1.05f else 0f
        val swing = sin(time * (if (speed > 11f) 15f else 10f)) * (if (len > 0.1f && !isFlying) 0.8f else 0.04f)
        hero.armL = if (isFlying && len > 0.25f) -2.9f else if (castTimer > 0f) -1.55f else swing
        hero.armR = if (isFlying && len > 0.25f) -2.9f else if (castTimer > 0f) -1.55f else if (attackTimer > 0f) -1.7f else -swing
        hero.legL = -swing
        hero.legR = if (attackTimer > 0.26f) -1.35f else swing
        hero.kneeArmL = if (attackTimer > 0f || castTimer > 0f) -0.15f else -0.35f
        hero.kneeArmR = if (attackTimer > 0f || castTimer > 0f) -0.15f else -0.35f
        hero.kneeLegL = max(0f, hero.legL) * 1.2f + 0.06f
        hero.kneeLegR = max(0f, hero.legR) * 1.2f + 0.06f

        // Enemy AI
        for (f in foes.toList()) {
            f.hitFlash = max(0f, f.hitFlash - dt)
            f.cooldown -= dt
            val dx = hero.x - f.state.x
            val dz = hero.z - f.state.z
            val d = hypot(dx, dz).coerceAtLeast(0.01f)
            val rage = f.isBoss && f.hp < f.maxHp * 0.5f
            val reach = if (f.isBoss) 5.2f else 2.2f

            if (f.stun > 0f) {
                f.stun -= dt
                if (f.lifted) {
                    f.state.y = min(7.2f, f.state.y + 9f * dt)
                    f.state.rollTilt += dt * 3.2f
                    if (Random.nextFloat() < 0.25f) burst(f.state.x, f.state.y + 1f, f.state.z, 0xAA66FF, 1, 2.5f)
                }
                if (f.stun <= 0f) {
                    f.state.y = 0f
                    f.state.rollTilt = 0f
                    if (f.lifted) {
                        wave(f.state.x, 0.5f, f.state.z, 0xAA66FF, 5.5f)
                        hitFoe(f, 55f)
                    }
                    f.lifted = false
                }
                continue
            }

            if (stealthTimer > 0f) continue

            if (d < 36f || f.hp < f.maxHp) {
                f.state.yaw = atan2(dx, dz)
                if (d > reach) {
                    val spd = when {
                        f.isBoss && rage -> 9.2f
                        f.isBoss -> 6.2f
                        save.worldIndex > 0 -> 6f
                        else -> 4.6f
                    }
                    val fnx = f.state.x + (dx / d) * spd * dt
                    val fnz = f.state.z + (dz / d) * spd * dt
                    if (!isBlocked(fnx, f.state.y, fnz)) {
                        f.state.x = fnx
                        f.state.z = fnz
                    }
                }
            }
            val s = if (d > reach && d < 36f) sin(time * 9f) * 0.72f else 0f
            f.state.legL = s
            f.state.legR = -s
            f.state.kneeLegL = 0.1f + abs(s) * 0.6f
            f.state.kneeLegR = 0.1f + abs(s) * 0.6f
            f.state.armL = 0f
            f.state.armR = if (f.cooldown < 0.35f && d < reach + 1.2f) -1.8f else 0f
            f.state.kneeArmL = -0.35f
            f.state.kneeArmR = -0.35f

            if (f.cooldown <= 0f && d < reach + 0.6f && abs(hero.y - f.state.y) < if (f.isBoss) 6f else 2.6f) {
                f.cooldown = if (rage) 0.85f else 1.5f
                if (invulnTimer <= 0f) {
                    val hurt = if (f.isBoss) (if (rage) 28f else 20f) else if (save.worldIndex > 0) 11f else 6f
                    damagePlayer(hurt)
                }
            } else if (rage && f.cooldown <= 0f && d < 30f) {
                f.cooldown = 1.65f
                val dy = (hero.y + 1.6f) - (f.state.y + 2.2f)
                val dl = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
                spawnBolt(f.state.x, f.state.y + 2.2f, f.state.z, dx / dl, dy / dl, dz / dl, 0xFF2266, -18f, 2.4f)
            }
        }

        // Maintain enemy population
        if (foes.size < 6 && !(save.storyStep == 4 && save.worldIndex == 1)) {
            respawnTimer += dt
            if (respawnTimer > 4f) {
                respawnTimer = 0f
                addFoe(isBoss = false)
            }
        }

        // Projectiles
        val sIt = shots.iterator()
        while (sIt.hasNext()) {
            val s = sIt.next()
            s.life -= dt
            s.x += s.dx * 44f * dt
            s.y += s.dy * 44f * dt
            s.z += s.dz * 44f * dt
            if (Random.nextFloat() < 0.5f) {
                burst(s.x, s.y - 0.3f, s.z, s.colorHex, 1, 2.5f)
            }
            if (s.dmg < 0f) {
                if (dist(s.x, s.y, s.z, hero.x, hero.y + 1.6f, hero.z) < s.radius) {
                    if (invulnTimer <= 0f) damagePlayer(-s.dmg)
                    s.life = 0f
                }
            } else {
                val direct = foes.firstOrNull {
                    hypot(it.state.x - s.x, it.state.z - s.z) < s.radius && abs(it.state.y + 2f - s.y) < 5.5f
                }
                if (direct != null) {
                    s.life = 0f
                    burst(direct.state.x, direct.state.y + 1.6f, direct.state.z, s.colorHex, 24, 16f)
                    wave(direct.state.x, direct.state.y + 0.5f, direct.state.z, s.colorHex, s.radius)
                    screenShake = max(screenShake, 0.25f)
                    for (other in foes.toList()) {
                        if (dist(other.state.x, other.state.y, other.state.z, direct.state.x, direct.state.y, direct.state.z) <= s.radius) {
                            hitFoe(other, s.dmg)
                        }
                    }
                }
            }
            if (s.life <= 0f) sIt.remove()
        }

        // Portal & Source triggers
        if (save.worldIndex == 0 && save.storyStep == 0 && nearRing(sourceRing)) {
            advanceStory()
        }
        if (save.worldIndex == 0 && save.storyStep >= 2 && nearRing(portalRing)) {
            travel(1)
            if (save.storyStep == 2) advanceStory()
        } else if ((save.worldIndex == 1 && nearRing(backDarkRing)) || (save.worldIndex == 2 && nearRing(backIslandRing))) {
            travel(0)
        }

        // Collectible mission items (citizens / crystals)
        val m = activeMission
        if (m != null) {
            val it = items.iterator()
            while (it.hasNext()) {
                val obj = it.next()
                if (obj.worldIndex == save.worldIndex && hypot(hero.x - obj.x, hero.z - obj.z) < 3.4f && hero.y < 5.5f) {
                    it.remove()
                    listener.onPickup()
                    burst(obj.x, obj.y + 1.2f, obj.z, if (obj.isCitizen) 0x22CCFF else 0x22FFEE, 16, 8f)
                    incrementMission()
                    break
                }
            }
        }

        // Regenerate energy
        save = save.copy(en = min(save.maxEn, save.en + 9.5f * dt))
    }

    private fun damagePlayer(amount: Float) {
        val nextHp = save.hp - amount
        damageFlash = 0.7f
        screenShake = max(screenShake, 0.3f)
        listener.onPlayerHurt()
        if (nextHp <= 0f) {
            save = save.copy(hp = save.maxHp)
            travel(save.worldIndex, playSound = false)
            isRunning = false
            listener.onMenuRequested("Masked Hero fell. You are back at the checkpoint.")
        } else {
            save = save.copy(hp = nextHp)
        }
    }

    private fun nearRing(r: PortalRing): Boolean =
        hypot(hero.x - r.x, hero.z - r.z) < 4.2f && hero.y < 7f

    fun hasNearbyCombat(): Boolean =
        foes.any { hypot(it.state.x - hero.x, it.state.z - hero.z) < 19f }

    fun groundHeight(x: Float, y: Float, z: Float): Float {
        var g = 0f
        for (b in buildings[save.worldIndex]) {
            if (abs(x - b.x) < b.halfWidth + 0.45f && abs(z - b.z) < b.halfWidth + 0.45f && y >= b.height - 0.85f) {
                g = max(g, b.height)
            }
        }
        return g
    }

    fun isBlocked(x: Float, y: Float, z: Float): Boolean {
        for (b in buildings[save.worldIndex]) {
            if (abs(x - b.x) < b.halfWidth + 0.45f && abs(z - b.z) < b.halfWidth + 0.45f && y < b.height - 0.85f) {
                return true
            }
        }
        return false
    }

    fun currentRings(): List<PortalRing> = when (save.worldIndex) {
        0 -> listOf(sourceRing, portalRing)
        1 -> listOf(backDarkRing)
        else -> listOf(backIslandRing)
    }

    fun buildRadarDots(): List<RadarDot> {
        val list = ArrayList<RadarDot>(foes.size + items.size + 4)
        for (f in foes) {
            list.add(
                RadarDot(
                    dx = f.state.x - hero.x,
                    dz = f.state.z - hero.z,
                    colorArgb = if (f.isBoss) 0xFFFF2244.toInt() else 0xFFFF5555.toInt(),
                    sizeDp = if (f.isBoss) 8f else 4.5f
                )
            )
        }
        val m = activeMission
        if (m != null) {
            for (obj in items) {
                if (obj.worldIndex == save.worldIndex) {
                    list.add(
                        RadarDot(
                            dx = obj.x - hero.x,
                            dz = obj.z - hero.z,
                            colorArgb = 0xFFFFEE33.toInt(),
                            sizeDp = 5.5f
                        )
                    )
                }
            }
        }
        for (r in currentRings()) {
            list.add(
                RadarDot(
                    dx = r.x - hero.x,
                    dz = r.z - hero.z,
                    colorArgb = (0xFF000000.toInt() or r.colorHex),
                    sizeDp = 7.5f
                )
            )
        }
        return list
    }

    fun currentTaskText(): String {
        val m = activeMission
        if (m != null) {
            return "Mission: ${m.def.name} (${m.progress}/${m.def.goal}) • ${WorldId.fromIndex(m.def.worldIndex).displayName}"
        }
        val base = GameCatalog.storyTasks.getOrElse(save.storyStep) { GameCatalog.storyTasks.last() }
        return when (save.storyStep) {
            1 -> "$base (${save.killCount}/5)"
            3 -> "$base (${save.killCount}/6)"
            else -> base
        }
    }

    private fun dist(x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float): Float {
        val dx = x1 - x2; val dy = y1 - y2; val dz = z1 - z2
        return sqrt(dx * dx + dy * dy + dz * dz)
    }
}
