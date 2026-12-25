package com.example.game.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import com.example.game.model.WorldId
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class GameRenderer(
    private val sim: GameSimulation,
    private val onFrameTick: () -> Unit
) : GLSurfaceView.Renderer {

    private var program = 0
    private var uMvp = -1
    private var uModel = -1
    private var uColor = -1
    private var uEmissive = -1
    private var uFogColor = -1
    private var uCamPos = -1
    private var uUnlit = -1
    private var aPos = -1
    private var aNorm = -1

    private lateinit var boxMesh: GlMesh
    private lateinit var sphereMesh: GlMesh
    private lateinit var cylMesh: GlMesh
    private lateinit var coneMesh: GlMesh
    private lateinit var octaMesh: GlMesh
    private lateinit var torusMesh: GlMesh
    private lateinit var shadowDiscMesh: GlMesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val parentMatrix = FloatArray(16)
    private val limbMatrix = FloatArray(16)
    private val kneeMatrix = FloatArray(16)
    private val tmpMatrix = FloatArray(16)

    private var lastFrameNanos = 0L
    private var hudAccumSec = 0f
    private var boundMesh: GlMesh? = null
    @Volatile var graphicsQuality: Int = 1

    private val citizenScratch = CharacterState(
        bodyHex = 0x2266DD,
        trimHex = 0xEEEEEE,
        eyeHex = 0x222222,
        chestHex = 0x22CCFF,
        scale = 0.92f
    )

    private var camX = 0f
    private var camY = 4f
    private var camZ = 8f
    private var fogR = 0.42f
    private var fogG = 0.56f
    private var fogB = 0.75f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs)
            GLES20.glAttachShader(it, fs)
            GLES20.glLinkProgram(it)
            val linkStatus = IntArray(1)
            GLES20.glGetProgramiv(it, GLES20.GL_LINK_STATUS, linkStatus, 0)
            if (linkStatus[0] == 0) {
                Log.e("GameRenderer", "Program link failed: ${GLES20.glGetProgramInfoLog(it)}")
            }
        }
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uColor = GLES20.glGetUniformLocation(program, "uColor")
        uEmissive = GLES20.glGetUniformLocation(program, "uEmissive")
        uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
        uCamPos = GLES20.glGetUniformLocation(program, "uCamPos")
        uUnlit = GLES20.glGetUniformLocation(program, "uUnlit")
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNorm = GLES20.glGetAttribLocation(program, "aNorm")

        boxMesh = MeshFactory.unitBox().also { it.resetGpuHandle(); it.ensureUploaded() }
        sphereMesh = MeshFactory.unitSphere(6, 9).also { it.resetGpuHandle(); it.ensureUploaded() }
        cylMesh = MeshFactory.unitCylinder(8).also { it.resetGpuHandle(); it.ensureUploaded() }
        coneMesh = MeshFactory.unitCone(7).also { it.resetGpuHandle(); it.ensureUploaded() }
        octaMesh = MeshFactory.unitOctahedron().also { it.resetGpuHandle(); it.ensureUploaded() }
        torusMesh = MeshFactory.unitTorus(1f, 0.13f, 18, 6).also { it.resetGpuHandle(); it.ensureUploaded() }
        shadowDiscMesh = MeshFactory.unitCylinder(10).also { it.resetGpuHandle(); it.ensureUploaded() }
        boundMesh = null

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 62f, aspect, 0.5f, 420f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        var shouldTickHud = false
        synchronized(sim) {
            sim.step(dt)
            hudAccumSec += dt
            if (hudAccumSec >= 0.05f) {
                hudAccumSec = 0f
                shouldTickHud = true
            }
            renderSceneLocked()
        }
        if (shouldTickHud) {
            onFrameTick()
        }
    }

    private fun renderSceneLocked() {
        boundMesh = null
        val world = WorldId.fromIndex(sim.save.worldIndex)
        fogR = ((world.skyColorHex shr 16) and 0xFF) / 255f
        fogG = ((world.skyColorHex shr 8) and 0xFF) / 255f
        fogB = (world.skyColorHex and 0xFF) / 255f

        GLES20.glClearColor(fogR, fogG, fogB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val h = sim.hero
        val shakeX = if (sim.screenShake > 0f) (Random.nextFloat() - 0.5f) * sim.screenShake * 0.8f else 0f
        val shakeY = if (sim.screenShake > 0f) (Random.nextFloat() - 0.5f) * sim.screenShake * 0.6f else 0f

        if (sim.isRunning) {
            val d = if (sim.isFlying) 13.5f else 10.2f
            camX = h.x - sin(sim.camYaw) * d * cos(sim.camPitch) + shakeX
            camY = (h.y + 2.3f + d * sin(sim.camPitch) + shakeY).coerceAtLeast(1.2f)
            camZ = h.z - cos(sim.camYaw) * d * cos(sim.camPitch)
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, h.x, h.y + 2f, h.z, 0f, 1f, 0f)
        } else {
            val angle = sim.time * 0.35f
            camX = h.x + sin(angle) * 6.8f
            camY = h.y + 3.4f
            camZ = h.z + cos(angle) * 6.8f
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, h.x, h.y + 1.8f, h.z, 0f, 1f, 0f)
        }

        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniform3f(uFogColor, fogR, fogG, fogB)
        GLES20.glUniform3f(uCamPos, camX, camY, camZ)

        // 1. Ground plane
        drawBox(0f, -0.5f, 0f, 300f, 1f, 300f, world.groundColorHex, 0, 1f)

        // 2. Mega City roads
        if (world == WorldId.MEGA_CITY) {
            var i = -105f
            while (i <= 105f) {
                drawBox(i, 0.03f, 0f, 6f, 0.06f, 300f, 0x111418, 0, 1f)
                drawBox(0f, 0.04f, i, 300f, 0.06f, 6f, 0x111418, 0, 1f)
                i += 30f
            }
        }

        // 3. Buildings & window neon bands (scaled by graphicsQuality to stay fast without SurfaceView resize)
        val wIdx = sim.save.worldIndex
        val q = graphicsQuality
        val maxDist = when (q) {
            0 -> 130f
            2 -> 205f
            else -> 165f
        }
        val windowStep = when (q) {
            0 -> 18f
            2 -> 9f
            else -> 13f
        }
        for (b in sim.buildings[wIdx]) {
            val d = hypot(b.x - h.x, b.z - h.z)
            if (d > maxDist) continue
            val bw = b.halfWidth * 2f
            drawBox(b.x, b.height * 0.5f, b.z, bw, b.height, bw, b.colorHex, 0, 1f)
            if (d < maxDist * 0.72f) {
                var y = 4f
                while (y < b.height - 1.5f) {
                    drawBox(b.x, y, b.z, bw + 0.14f, 0.55f, bw + 0.14f, b.windowHex, b.windowHex, 1f, unlit = true)
                    y += windowStep
                }
            }
        }

        // 4. World Props (Power Island pines, mountains, crystals)
        for (p in sim.props[wIdx]) {
            if (hypot(p.x - h.x, p.z - h.z) > maxDist + 10f) continue
            if (p.isCrystal) {
                drawBox(p.x, p.y, p.z, 1.0f, p.height, 1.0f, p.colorHex, p.colorHex, 1f, unlit = true)
            } else {
                drawCone(p.x, p.y, p.z, p.radius, p.height, p.radius, p.colorHex)
            }
        }

        // 5. Portal / Source rings
        for (r in sim.currentRings()) {
            drawPortalRing(r.x, 3.4f, r.z, r.colorHex, sim.time)
        }

        // 6. Collectible items (Citizens or Power Crystals)
        for (obj in sim.items) {
            if (obj.worldIndex != wIdx) continue
            if (obj.isCitizen) {
                citizenScratch.x = obj.x
                citizenScratch.y = 0f
                citizenScratch.z = obj.z
                citizenScratch.yaw = sim.time
                drawShadow(obj.x, obj.z, 0.95f)
                drawHumanoid(citizenScratch)
            } else {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, obj.x, obj.y + sin(sim.time * 3f) * 0.35f, obj.z)
                Matrix.rotateM(modelMatrix, 0, sim.time * 90f, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, 1.1f, 1.5f, 1.1f)
                drawMesh(octaMesh, modelMatrix, 0x22FFEE, 0x22FFEE, 1f, unlit = true)
            }
        }

        // 7. Ground Shadows & Characters
        drawShadow(h.x, h.z, if (sim.isFlying) 0.65f else 1.05f)
        drawHumanoid(h)

        for (f in sim.foes) {
            drawShadow(f.state.x, f.state.z, if (f.isBoss) 2.5f else 1.0f)
            drawHumanoid(f.state, flashWhite = f.hitFlash > 0f)
        }

        // 8. Additive FX pass (Projectiles, Shockwaves, Lightning, Particles)
        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

        for (s in sim.shots) {
            val big = abs(s.dmg) > 40f
            val r = if (big) 1.35f else 0.58f
            drawSphere(s.x, s.y, s.z, r, r, r, s.colorHex, 0.95f, unlit = true)
            drawSphere(s.x, s.y, s.z, r * 1.75f, r * 1.75f, r * 1.75f, s.colorHex, 0.38f, unlit = true)
        }

        for (w in sim.waves) {
            val alpha = (w.life / w.maxLife).coerceIn(0f, 1f) * 0.85f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, w.x, w.y, w.z)
            Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, w.scale, w.scale, w.scale * 0.65f)
            drawMesh(torusMesh, modelMatrix, w.colorHex, w.colorHex, alpha, unlit = true)
        }

        for (z in sim.zapSegments) {
            val dx = z.x2 - z.x1
            val dy = z.y2 - z.y1
            val dz = z.z2 - z.z1
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f)
            val mx = (z.x1 + z.x2) * 0.5f
            val my = (z.y1 + z.y2) * 0.5f
            val mz = (z.z1 + z.z2) * 0.5f
            val yawDeg = Math.toDegrees(atan2(dx, dz).toDouble()).toFloat()
            val horiz = hypot(dx, dz)
            val pitchDeg = -Math.toDegrees(atan2(dy, horiz).toDouble()).toFloat()
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, mx, my, mz)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.28f, 0.28f, len)
            drawMesh(boxMesh, modelMatrix, z.colorHex, z.colorHex, 0.95f, unlit = true)
        }

        for (pt in sim.particles) {
            val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f) * 0.9f
            drawSphere(pt.x, pt.y, pt.z, pt.size, pt.size, pt.size, pt.colorHex, alpha, unlit = true)
        }

        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
    }

    private fun drawPortalRing(x: Float, y: Float, z: Float, colorHex: Int, t: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, t * 55f, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, 3.1f, 3.1f, 3.1f)
        drawMesh(torusMesh, modelMatrix, colorHex, colorHex, 0.95f, unlit = true)
        Matrix.scaleM(modelMatrix, 0, 0.72f, 0.72f, 0.1f)
        drawMesh(sphereMesh, modelMatrix, colorHex, colorHex, 0.26f, unlit = true)
    }

    private fun drawShadow(x: Float, z: Float, radius: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, 0.055f, z)
        Matrix.scaleM(modelMatrix, 0, radius, 0.04f, radius)
        drawMesh(shadowDiscMesh, modelMatrix, 0x05070D, 0, 0.36f, unlit = true)
    }

    private fun drawHumanoid(c: CharacterState, flashWhite: Boolean = false) {
        val bodyCol = if (flashWhite) 0xFFFFFF else c.bodyHex
        val trimCol = if (flashWhite) 0xFFEEAA else c.trimHex
        val a = c.alpha

        Matrix.setIdentityM(parentMatrix, 0)
        Matrix.translateM(parentMatrix, 0, c.x, c.y, c.z)
        Matrix.rotateM(parentMatrix, 0, Math.toDegrees(c.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
        Matrix.rotateM(parentMatrix, 0, Math.toDegrees(c.pitchTilt.toDouble()).toFloat(), 1f, 0f, 0f)
        Matrix.rotateM(parentMatrix, 0, Math.toDegrees(c.rollTilt.toDouble()).toFloat(), 0f, 0f, 1f)
        Matrix.scaleM(parentMatrix, 0, c.scale, c.scale, c.scale)

        // Torso
        drawPart(parentMatrix, cylMesh, 0f, 1.85f, 0f, 0.44f, 0.96f, 0.29f, bodyCol, 0, a)
        // Chest armor pecs
        drawPart(parentMatrix, sphereMesh, -0.2f, 2.08f, 0.1f, 0.27f, 0.2f, 0.2f, bodyCol, 0, a)
        drawPart(parentMatrix, sphereMesh, 0.2f, 2.08f, 0.1f, 0.27f, 0.2f, 0.2f, bodyCol, 0, a)
        // Abs trim plates
        for (i in 0..2) {
            drawPart(parentMatrix, sphereMesh, -0.1f, 1.75f - i * 0.17f, 0.19f, 0.1f, 0.07f, 0.07f, trimCol, 0, a)
            drawPart(parentMatrix, sphereMesh, 0.1f, 1.75f - i * 0.17f, 0.19f, 0.1f, 0.07f, 0.07f, trimCol, 0, a)
        }
        // Pelvis & Belt
        drawPart(parentMatrix, sphereMesh, 0f, 1.3f, 0f, 0.34f, 0.24f, 0.24f, trimCol, 0, a)
        drawPart(parentMatrix, cylMesh, 0f, 1.42f, 0f, 0.33f, 0.1f, 0.22f, trimCol, 0, a)
        // Neck & Head
        drawPart(parentMatrix, cylMesh, 0f, 2.42f, 0f, 0.14f, 0.26f, 0.14f, bodyCol, 0, a)
        drawPart(parentMatrix, sphereMesh, 0f, 2.75f, 0f, 0.27f, 0.33f, 0.29f, bodyCol, 0, a)
        // Chin guard / mask trim
        drawPart(parentMatrix, sphereMesh, 0f, 2.62f, 0.08f, 0.2f, 0.14f, 0.22f, trimCol, 0, a)
        // Sharp glowing visor eyes
        drawPart(parentMatrix, sphereMesh, -0.11f, 2.79f, 0.265f, 0.08f, 0.032f, 0.03f, c.eyeHex, c.eyeHex, a, unlit = true)
        drawPart(parentMatrix, sphereMesh, 0.11f, 2.79f, 0.265f, 0.08f, 0.032f, 0.03f, c.eyeHex, c.eyeHex, a, unlit = true)
        // Chest core reactor
        if (c.chestHex != 0) {
            drawPart(parentMatrix, octaMesh, 0f, 2.02f, 0.31f, 0.16f, 0.19f, 0.08f, c.chestHex, c.chestHex, a, unlit = true)
            drawPart(parentMatrix, torusMesh, 0f, 2.02f, 0.3f, 0.21f, 0.21f, 0.18f, c.chestHex, c.chestHex, a, unlit = true)
        }

        // Articulated Limbs (Arm L, Arm R, Leg L, Leg R)
        drawLimb(-0.6f, 2.18f, 0.16f, 1.15f, c.armL, c.kneeArmL, isLeg = false, bodyCol, trimCol, a)
        drawLimb(0.6f, 2.18f, 0.16f, 1.15f, c.armR, c.kneeArmR, isLeg = false, bodyCol, trimCol, a)
        drawLimb(-0.21f, 1.25f, 0.19f, 1.25f, c.legL, c.kneeLegL, isLeg = true, bodyCol, trimCol, a)
        drawLimb(0.21f, 1.25f, 0.19f, 1.25f, c.legR, c.kneeLegR, isLeg = true, bodyCol, trimCol, a)
    }

    private fun drawLimb(
        px: Float, py: Float, r: Float, totalLen: Float,
        hipRotRad: Float, kneeRotRad: Float, isLeg: Boolean,
        bodyCol: Int, trimCol: Int, alpha: Float
    ) {
        val h = totalLen * 0.5f
        Matrix.setIdentityM(tmpMatrix, 0)
        Matrix.translateM(tmpMatrix, 0, px, py, 0f)
        Matrix.rotateM(tmpMatrix, 0, Math.toDegrees(hipRotRad.toDouble()).toFloat(), 1f, 0f, 0f)
        Matrix.multiplyMM(limbMatrix, 0, parentMatrix, 0, tmpMatrix, 0)

        drawPart(limbMatrix, sphereMesh, 0f, 0f, 0f, r * 1.25f, r * 1.15f, r * 1.25f, if (isLeg) bodyCol else trimCol, 0, alpha)
        drawPart(limbMatrix, cylMesh, 0f, -h * 0.5f, 0f, r * 0.9f, h, r * 0.9f, bodyCol, 0, alpha)

        Matrix.setIdentityM(tmpMatrix, 0)
        Matrix.translateM(tmpMatrix, 0, 0f, -h, 0f)
        Matrix.rotateM(tmpMatrix, 0, Math.toDegrees(kneeRotRad.toDouble()).toFloat(), 1f, 0f, 0f)
        Matrix.multiplyMM(kneeMatrix, 0, limbMatrix, 0, tmpMatrix, 0)

        drawPart(kneeMatrix, sphereMesh, 0f, 0f, 0f, r * 0.74f, r * 0.74f, r * 0.74f, bodyCol, 0, alpha)
        drawPart(kneeMatrix, cylMesh, 0f, -h * 0.5f, 0f, r * 0.72f, h, r * 0.72f, if (isLeg) trimCol else bodyCol, 0, alpha)
        if (isLeg) {
            drawPart(kneeMatrix, sphereMesh, 0f, -h, 0.1f, 0.17f, 0.12f, 0.3f, trimCol, 0, alpha)
        } else {
            drawPart(kneeMatrix, cylMesh, 0f, -h * 0.7f, 0f, r * 0.78f, 0.25f, r * 0.78f, trimCol, 0, alpha)
            drawPart(kneeMatrix, sphereMesh, 0f, -h - 0.05f, 0f, 0.13f, 0.15f, 0.13f, trimCol, 0, alpha)
        }
    }

    private fun drawPart(
        base: FloatArray, mesh: GlMesh,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        colorHex: Int, emissiveHex: Int, alpha: Float,
        unlit: Boolean = false
    ) {
        Matrix.setIdentityM(tmpMatrix, 0)
        Matrix.translateM(tmpMatrix, 0, x, y, z)
        Matrix.scaleM(tmpMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(modelMatrix, 0, base, 0, tmpMatrix, 0)
        drawMesh(mesh, modelMatrix, colorHex, emissiveHex, alpha, unlit)
    }

    private fun drawBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        colorHex: Int, emissiveHex: Int, alpha: Float,
        unlit: Boolean = false
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMesh(boxMesh, modelMatrix, colorHex, emissiveHex, alpha, unlit)
    }

    private fun drawCone(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, colorHex: Int) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMesh(coneMesh, modelMatrix, colorHex, 0, 1f)
    }

    private fun drawSphere(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        colorHex: Int, alpha: Float, unlit: Boolean = false
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMesh(sphereMesh, modelMatrix, colorHex, if (unlit) colorHex else 0, alpha, unlit)
    }

    private fun drawMesh(
        mesh: GlMesh, model: FloatArray,
        colorHex: Int, emissiveHex: Int, alpha: Float,
        unlit: Boolean = false
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)
        GLES20.glUniform4f(
            uColor,
            ((colorHex shr 16) and 0xFF) / 255f,
            ((colorHex shr 8) and 0xFF) / 255f,
            (colorHex and 0xFF) / 255f,
            alpha
        )
        GLES20.glUniform3f(
            uEmissive,
            ((emissiveHex shr 16) and 0xFF) / 255f,
            ((emissiveHex shr 8) and 0xFF) / 255f,
            (emissiveHex and 0xFF) / 255f
        )
        GLES20.glUniform1f(uUnlit, if (unlit) 1f else 0f)
        if (boundMesh !== mesh) {
            mesh.bind(aPos, aNorm)
            boundMesh = mesh
        }
        mesh.drawBound()
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("GameRenderer", "Shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    private companion object {
        const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNorm;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize((uModel * vec4(aNorm, 0.0)).xyz);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uColor;
            uniform vec3 uEmissive;
            uniform vec3 uFogColor;
            uniform vec3 uCamPos;
            uniform float uUnlit;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            void main() {
                vec3 lit;
                if (uUnlit > 0.5) {
                    lit = uColor.rgb + uEmissive * 0.2;
                } else {
                    vec3 n = normalize(vNormal);
                    vec3 sunDir = normalize(vec3(0.42, 0.84, 0.34));
                    float diff = max(dot(n, sunDir), 0.0);
                    vec3 hemi = mix(vec3(0.22, 0.24, 0.32), vec3(0.75, 0.82, 0.96), n.y * 0.5 + 0.5);
                    vec3 viewDir = normalize(uCamPos - vWorldPos);
                    vec3 halfVec = normalize(sunDir + viewDir);
                    float spec = pow(max(dot(n, halfVec), 0.0001), 20.0) * 0.22;
                    lit = uColor.rgb * (hemi * 0.72 + diff * 0.65) + vec3(spec) + uEmissive;
                }
                float dist = length(vWorldPos - uCamPos);
                float fog = clamp((dist - 58.0) / 185.0, 0.0, 1.0);
                vec3 finalCol = mix(lit, uFogColor, fog);
                gl_FragColor = vec4(finalCol, uColor.a);
            }
        """
    }
}
