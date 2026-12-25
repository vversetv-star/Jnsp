package com.example.game

import android.content.Context
import com.example.game.audio.GameAudioEngine
import com.example.game.engine.GameRenderer
import com.example.game.engine.GameSimulation
import com.example.game.engine.SimEventListener
import com.example.game.model.HudSnapshot
import com.example.game.model.MenuPage
import com.example.game.model.PlayerSave
import com.example.game.model.PowerType
import com.example.game.model.WorldId
import com.example.game.storage.GameSaveStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class GameController(context: Context) {

    private val saveStore = GameSaveStore(context.applicationContext)
    val audio = GameAudioEngine(initiallyMuted = saveStore.isMuted)

    private val simListener = object : SimEventListener {
        override fun onJump() = audio.playJump()
        override fun onFlyToggle() = audio.playFlyToggle()
        override fun onFootstep() = audio.playFootstep()
        override fun onAttack(heavy: Boolean) = audio.playAttack(heavy)
        override fun onDodge() = audio.playDodge()
        override fun onHit() = audio.playHit()
        override fun onPlayerHurt() = audio.playPlayerHurt()
        override fun onPickup() = audio.playPickup()
        override fun onTravel() = audio.playTravel()
        override fun onPower(index: Int) = audio.playPower(index)
        override fun onMissionComplete() = audio.playMissionComplete()
        override fun onMenuRequested(message: String) = openMenu(message)
        override fun onSaveRequested(save: PlayerSave) = saveStore.persistSave(save)
        override fun onBanner(message: String) {
            toastBanner = message
            toastClearAtMs = System.currentTimeMillis() + 2600L
        }
    }

    val sim = GameSimulation(simListener)
    val renderer = GameRenderer(sim) { publishSnapshot() }.apply {
        graphicsQuality = saveStore.graphicsQuality
    }

    private var menuPage = MenuPage.MAIN
    private var menuMessage = "Masked Hero, the portals are opening."
    private var toastBanner: String? = null
    private var toastClearAtMs = 0L
    private var lastAutoSaveMs = 0L

    private val _hud = MutableStateFlow(
        HudSnapshot(
            hasSavedGame = saveStore.hasSave(),
            muted = saveStore.isMuted,
            graphicsQuality = saveStore.graphicsQuality,
            cameraSpeed = saveStore.cameraSpeed
        )
    )
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    fun onStart() {
        audio.start()
    }

    fun onStop() {
        if (sim.hasStarted) saveStore.persistSave(sim.currentSaveSnapshot())
        audio.stop()
    }

    fun continueGame() {
        val loaded = saveStore.loadSave() ?: PlayerSave()
        synchronized(sim) { sim.startNewOrLoaded(loaded) }
        menuPage = MenuPage.MAIN
        audio.isPlaying = true
        audio.playMenuChime()
        publishSnapshot()
    }

    fun startNewGame() {
        val snapshot = synchronized(sim) {
            sim.startNewOrLoaded(PlayerSave())
            sim.currentSaveSnapshot()
        }
        saveStore.persistSave(snapshot)
        menuPage = MenuPage.MAIN
        audio.isPlaying = true
        audio.playMenuChime()
        publishSnapshot()
    }

    fun resumeGame() {
        synchronized(sim) { sim.isRunning = true }
        menuPage = MenuPage.MAIN
        audio.isPlaying = true
        publishSnapshot()
    }

    fun openMenu(message: String = "Paused. Progress saved.") {
        val snap = synchronized(sim) {
            val s = if (sim.hasStarted) sim.currentSaveSnapshot() else null
            sim.isRunning = false
            sim.moveX = 0f
            sim.moveY = 0f
            sim.heldUp = false
            sim.heldDown = false
            s
        }
        if (snap != null) saveStore.persistSave(snap)
        menuMessage = message
        menuPage = MenuPage.MAIN
        audio.isPlaying = false
        publishSnapshot()
    }

    fun setMenuPage(page: MenuPage) {
        menuPage = page
        publishSnapshot()
    }

    fun selectMission(index: Int) {
        synchronized(sim) {
            sim.startMission(index)
            sim.isRunning = true
        }
        menuPage = MenuPage.MAIN
        audio.isPlaying = true
        publishSnapshot()
    }

    fun selectWorld(worldIndex: Int) {
        synchronized(sim) {
            sim.travel(worldIndex)
            sim.isRunning = true
        }
        menuPage = MenuPage.MAIN
        audio.isPlaying = true
        publishSnapshot()
    }

    fun upgradeStat(index: Int) {
        synchronized(sim) { sim.upgradeStat(index) }
        audio.playMenuChime()
        publishSnapshot()
    }

    fun toggleMute() {
        val next = !saveStore.isMuted
        saveStore.isMuted = next
        audio.muted = next
        if (!next) audio.playMenuChime()
        publishSnapshot()
    }

    fun cycleGraphicsQuality(): Int {
        val next = (saveStore.graphicsQuality + 1) % 3
        saveStore.graphicsQuality = next
        renderer.graphicsQuality = next
        publishSnapshot()
        return next
    }

    fun cycleCameraSpeed() {
        val next = saveStore.cameraSpeed % 3 + 1
        saveStore.cameraSpeed = next
        publishSnapshot()
    }

    fun setJoystick(x: Float, y: Float) {
        synchronized(sim) {
            sim.moveX = x
            sim.moveY = y
        }
    }

    fun dragCamera(dx: Float, dy: Float) {
        val sens = saveStore.cameraSpeed
        synchronized(sim) {
            sim.camYaw -= dx * 0.0032f * sens
            sim.camPitch = (sim.camPitch + dy * 0.0022f * sens).coerceIn(-0.08f, 1.18f)
        }
    }

    fun onJumpDown() = synchronized(sim) { sim.triggerJump() }
    fun onJumpUp() = synchronized(sim) { sim.releaseJump() }
    fun onDownHeld(held: Boolean) = synchronized(sim) { sim.heldDown = held }
    fun onFlyToggle() = synchronized(sim) { sim.toggleFly() }
    fun onDodge() = synchronized(sim) { sim.triggerDodge() }
    fun onAttack(heavy: Boolean) = synchronized(sim) { sim.triggerAttack(heavy) }
    fun onPower(index: Int) = synchronized(sim) { sim.triggerPower(index) }

    private fun publishSnapshot() {
        val now = System.currentTimeMillis()
        if (toastBanner != null && now > toastClearAtMs) {
            toastBanner = null
        }

        val snapData = synchronized(sim) {
            if (sim.isRunning && sim.hasStarted && now - lastAutoSaveMs > 10_000L) {
                lastAutoSaveMs = now
                saveStore.persistSave(sim.currentSaveSnapshot())
            }
            audio.isPlaying = sim.isRunning
            audio.isFlying = sim.isFlying
            audio.inCombat = sim.hasNearbyCombat()

            val boss = sim.foes.firstOrNull { it.isBoss }
            val cdList = List(8) { sim.powerCooldowns[it] }
            val readyList = List(8) {
                sim.powerCooldowns[it] <= 0f && sim.save.en >= PowerType.entries[it].energyCost
            }
            HudSnapshot(
                isPlaying = sim.isRunning,
                hasStartedSession = sim.hasStarted,
                hasSavedGame = saveStore.hasSave(),
                menuMessage = menuMessage,
                menuPage = menuPage,
                muted = saveStore.isMuted,
                graphicsQuality = saveStore.graphicsQuality,
                cameraSpeed = saveStore.cameraSpeed,
                level = sim.save.lv,
                xp = sim.save.xp,
                xpGoal = sim.save.xpGoal,
                world = WorldId.fromIndex(sim.save.worldIndex),
                hp = sim.save.hp,
                maxHp = sim.save.maxHp,
                en = sim.save.en,
                maxEn = sim.save.maxEn,
                upgradeHealth = sim.save.upgradeHealth,
                upgradeEnergy = sim.save.upgradeEnergy,
                upgradeDamage = sim.save.upgradeDamage,
                upgradePoints = sim.save.upgradePoints,
                isFlying = sim.isFlying,
                isStealthed = sim.hero.alpha < 0.9f,
                taskText = sim.currentTaskText(),
                bossVisible = boss != null,
                bossHp = boss?.hp ?: 0f,
                bossMaxHp = boss?.maxHp ?: 700f,
                bossRage = boss != null && boss.hp < boss.maxHp * 0.5f,
                powerCooldowns = cdList,
                powerReady = readyList,
                radarDots = sim.buildRadarDots(),
                playerYawRad = sim.hero.yaw,
                comboCount = sim.displayCombo,
                damageFlash = sim.damageFlash,
                toastBanner = toastBanner
            )
        }
        _hud.value = snapData
    }

}
