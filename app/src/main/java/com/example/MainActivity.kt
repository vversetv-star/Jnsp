package com.example

import android.annotation.SuppressLint
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GameController
import com.example.game.model.MenuPage
import com.example.ui.screens.GameHudOverlay
import com.example.ui.screens.GameMenuOverlay
import com.example.ui.theme.JnspTheme
import com.example.ui.theme.VoidNavy

class MainActivity : ComponentActivity() {

    private lateinit var controller: GameController
    private var glView: GLSurfaceView? = null
    private val heldKeys = mutableSetOf<Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        controller = GameController(applicationContext)

        setContent {
            JnspTheme {
                JnspGameScreen(
                    controller = controller,
                    onGlViewReady = { glView = it }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        controller.onStart()
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
        hideSystemBars()
    }

    override fun onPause() {
        glView?.onPause()
        super.onPause()
    }

    override fun onStop() {
        controller.onStop()
        super.onStop()
    }

    private fun hideSystemBars() {
        val insets = WindowCompat.getInsetsController(window, window.decorView)
        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets.hide(WindowInsetsCompat.Type.systemBars())
    }

    // Hardware keyboard support (useful for Chromebooks / desktop testing)
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event?.repeatCount == 0 && controller.sim.isRunning) {
            when (keyCode) {
                KeyEvent.KEYCODE_SPACE -> { controller.onJumpDown(); return true }
                KeyEvent.KEYCODE_F -> { controller.onFlyToggle(); return true }
                KeyEvent.KEYCODE_C -> { controller.onDownHeld(true); return true }
                KeyEvent.KEYCODE_J -> { controller.onAttack(false); return true }
                KeyEvent.KEYCODE_K -> { controller.onAttack(true); return true }
                KeyEvent.KEYCODE_L -> { controller.onDodge(); return true }
                KeyEvent.KEYCODE_1 -> { controller.onPower(0); return true }
                KeyEvent.KEYCODE_2 -> { controller.onPower(1); return true }
                KeyEvent.KEYCODE_3 -> { controller.onPower(2); return true }
                KeyEvent.KEYCODE_4 -> { controller.onPower(3); return true }
                KeyEvent.KEYCODE_5 -> { controller.onPower(4); return true }
                KeyEvent.KEYCODE_6 -> { controller.onPower(5); return true }
                KeyEvent.KEYCODE_7 -> { controller.onPower(6); return true }
                KeyEvent.KEYCODE_8 -> { controller.onPower(7); return true }
            }
        }
        heldKeys.add(keyCode)
        updateKeyboardMove()
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_SPACE -> controller.onJumpUp()
            KeyEvent.KEYCODE_C -> controller.onDownHeld(false)
        }
        heldKeys.remove(keyCode)
        updateKeyboardMove()
        return super.onKeyUp(keyCode, event)
    }

    private fun updateKeyboardMove() {
        var x = 0f
        var y = 0f
        if (KeyEvent.KEYCODE_D in heldKeys) x += 1f
        if (KeyEvent.KEYCODE_A in heldKeys) x -= 1f
        if (KeyEvent.KEYCODE_W in heldKeys) y += 1f
        if (KeyEvent.KEYCODE_S in heldKeys) y -= 1f
        if (x != 0f || y != 0f || !controller.sim.isRunning) {
            controller.setJoystick(x, y)
        } else {
            controller.setJoystick(0f, 0f)
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun JnspGameScreen(
    controller: GameController,
    onGlViewReady: (GLSurfaceView) -> Unit
) {
    val hud by controller.hud.collectAsStateWithLifecycle()

    BackHandler(enabled = hud.isPlaying || hud.menuPage != MenuPage.MAIN) {
        if (hud.menuPage != MenuPage.MAIN) {
            controller.setMenuPage(MenuPage.MAIN)
        } else if (hud.isPlaying) {
            controller.openMenu()
        }
    }

    // Touch camera drag state for the full-screen 3D viewport
    val dragState = remember {
        object {
            var activeId = -1
            var lastX = 0f
            var lastY = 0f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidNavy)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    setRenderer(controller.renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    setOnTouchListener { _, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                                val idx = event.actionIndex
                                if (dragState.activeId == -1) {
                                    dragState.activeId = event.getPointerId(idx)
                                    dragState.lastX = event.getX(idx)
                                    dragState.lastY = event.getY(idx)
                                }
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val idx = event.findPointerIndex(dragState.activeId)
                                if (idx >= 0) {
                                    val nx = event.getX(idx)
                                    val ny = event.getY(idx)
                                    controller.dragCamera(nx - dragState.lastX, ny - dragState.lastY)
                                    dragState.lastX = nx
                                    dragState.lastY = ny
                                }
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                dragState.activeId = -1
                            }
                            MotionEvent.ACTION_POINTER_UP -> {
                                val idx = event.actionIndex
                                if (event.getPointerId(idx) == dragState.activeId) {
                                    dragState.activeId = -1
                                }
                            }
                        }
                        true
                    }
                    onGlViewReady(this)
                }
            }
        )

        AnimatedVisibility(
            visible = hud.isPlaying,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            GameHudOverlay(
                hud = hud,
                onMenuClick = { controller.openMenu() },
                onJoystickMove = controller::setJoystick,
                onPower = controller::onPower,
                onFlyToggle = controller::onFlyToggle,
                onDownHeld = controller::onDownHeld,
                onJumpDown = controller::onJumpDown,
                onJumpUp = controller::onJumpUp,
                onDodge = controller::onDodge,
                onHeavy = { controller.onAttack(heavy = true) },
                onAttack = { controller.onAttack(heavy = false) }
            )
        }

        AnimatedVisibility(
            visible = !hud.isPlaying,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            GameMenuOverlay(
                hud = hud,
                onContinue = controller::continueGame,
                onNewGame = controller::startNewGame,
                onResume = controller::resumeGame,
                onNavigatePage = controller::setMenuPage,
                onSelectMission = controller::selectMission,
                onSelectWorld = controller::selectWorld,
                onUpgradeStat = controller::upgradeStat,
                onToggleMute = controller::toggleMute,
                onCycleGraphics = { controller.cycleGraphicsQuality() },
                onCycleCameraSpeed = controller::cycleCameraSpeed
            )
        }
    }
}
