package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Lightweight real-time PCM procedural synthesizer for dynamic superhero soundtrack
 * and crisp sci-fi/combat sound effects with zero external audio asset dependencies.
 */
class GameAudioEngine(initiallyMuted: Boolean = false) {

    @Volatile var muted: Boolean = initiallyMuted
    @Volatile var inCombat: Boolean = false
    @Volatile var isPlaying: Boolean = false
    @Volatile var isFlying: Boolean = false

    private enum class Wave { SINE, SQUARE, TRIANGLE, SAW, NOISE }

    private class Voice(
        val wave: Wave,
        val freqStart: Float,
        val freqEnd: Float,
        val durationSec: Float,
        val volume: Float,
        val filterHz: Float = 4000f
    ) {
        var ageSec: Float = 0f
        var phase: Double = 0.0
        var lpState: Float = 0f
    }

    private val voices = CopyOnWriteArrayList<Voice>()
    private var thread: Thread? = null
    @Volatile private var running = false

    private var stepAccum = 0f
    private var stepIndex = 0
    private val chordRoots = floatArrayOf(110f, 110f, 87.3f, 98f)
    private val arpMults = floatArrayOf(1f, 1.2f, 1.5f, 2f, 1.5f, 1.2f, 1.8f, 1.5f)

    fun start() {
        if (running) return
        running = true
        thread = Thread({
            val sampleRate = SAMPLE_RATE
            val chunkSize = 512
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSize * 4)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                running = false
                return@Thread
            }

            try {
                track.play()
                val pcm = ShortArray(chunkSize)
                val dt = 1f / sampleRate
                while (running) {
                    if (!muted) {
                        stepAccum += chunkSize * dt
                        if (stepAccum >= 0.22f) {
                            stepAccum -= 0.22f
                            scheduleMusicStep()
                        }
                    }

                    var i = 0
                    while (i < chunkSize) {
                        var sample = 0f
                        if (!muted) {
                            val it = voices.iterator()
                            while (it.hasNext()) {
                                val v = it.next()
                                val t = v.ageSec / v.durationSec
                                if (t >= 1f) {
                                    voices.remove(v)
                                    continue
                                }
                                val freq = v.freqStart * (v.freqEnd / v.freqStart).pow(t)
                                v.phase += freq * dt
                                val p = v.phase - v.phase.toLong()
                                val raw = when (v.wave) {
                                    Wave.SINE -> sin(p * TWO_PI).toFloat()
                                    Wave.SQUARE -> if (p < 0.5) 0.7f else -0.7f
                                    Wave.TRIANGLE -> (1f - 4f * abs((p - 0.5).toFloat()))
                                    Wave.SAW -> (2.0 * p - 1.0).toFloat()
                                    Wave.NOISE -> {
                                        val n = Random.nextFloat() * 2f - 1f
                                        val alpha = (v.filterHz * dt * 6.28f).coerceIn(0.02f, 0.95f)
                                        v.lpState += alpha * (n - v.lpState)
                                        v.lpState
                                    }
                                }
                                val env = exp(-t * 4.2f)
                                sample += raw * v.volume * env
                                v.ageSec += dt
                            }
                        } else if (voices.isNotEmpty()) {
                            voices.clear()
                        }
                        val shaped = tanh((sample * 1.15f).toDouble()).toFloat()
                        pcm[i] = (shaped * 26000f).toInt().coerceIn(-32767, 32767).toShort()
                        i++
                    }
                    track.write(pcm, 0, chunkSize)
                }
            } catch (_: Throwable) {
                // Ignore AudioTrack interruptions during teardown
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
        }, "JNSP-AudioThread").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY
            start()
        }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
        voices.clear()
    }

    private fun scheduleMusicStep() {
        stepIndex++
        val root = chordRoots[(stepIndex shr 4) and 3]
        if (stepIndex % 16 == 1) {
            emit(Wave.TRIANGLE, root, root, 2.8f, 0.045f)
            emit(Wave.TRIANGLE, root * 1.5f, root * 1.5f, 2.8f, 0.032f)
            emit(Wave.TRIANGLE, root * 2.4f, root * 2.4f, 2.4f, 0.022f)
        }
        if (isPlaying && stepIndex % 4 == 0) {
            emit(Wave.SINE, 148f, 45f, 0.22f, 0.16f)
        }
        if (isPlaying && stepIndex % 4 == 2) {
            emit(Wave.NOISE, 1000f, 1000f, 0.06f, 0.05f, 5500f)
        }
        val war = isPlaying && inCombat
        if (isPlaying && (stepIndex % 2 == 0 || war)) {
            val n = root * 4f * arpMults[stepIndex % 8]
            emit(Wave.SQUARE, n, n, 0.24f, if (war) 0.026f else 0.016f)
        }
        if (war && stepIndex % 2 == 1) {
            emit(Wave.NOISE, 1000f, 1000f, 0.09f, 0.08f, 2600f)
        }
        if (isPlaying && isFlying) {
            emit(Wave.NOISE, 600f, 600f, 0.25f, 0.045f, 700f)
        }
    }

    private fun emit(
        wave: Wave,
        fStart: Float,
        fEnd: Float,
        dur: Float,
        vol: Float,
        filterHz: Float = 4000f
    ) {
        if (muted || voices.size > 28) return
        voices.add(Voice(wave, fStart.coerceAtLeast(25f), fEnd.coerceAtLeast(25f), dur, vol, filterHz))
    }

    fun playJump() = emit(Wave.SINE, 260f, 520f, 0.16f, 0.16f)
    fun playFlyToggle() = emit(Wave.SINE, 340f, 680f, 0.35f, 0.16f)
    fun playFootstep() = emit(Wave.NOISE, 400f, 400f, 0.07f, 0.08f, 300f)
    fun playAttack(heavy: Boolean) {
        if (heavy) {
            emit(Wave.SQUARE, 110f, 42f, 0.18f, 0.18f)
            emit(Wave.NOISE, 600f, 600f, 0.14f, 0.12f, 900f)
        } else {
            emit(Wave.SQUARE, 210f, 75f, 0.11f, 0.13f)
        }
    }

    fun playDodge() = emit(Wave.NOISE, 800f, 800f, 0.18f, 0.14f, 1600f)
    fun playHit() {
        emit(Wave.NOISE, 900f, 900f, 0.1f, 0.18f, 1000f)
        emit(Wave.SQUARE, 130f, 55f, 0.12f, 0.14f)
    }

    fun playPlayerHurt() = emit(Wave.SQUARE, 82f, 38f, 0.2f, 0.18f)
    fun playPickup() = emit(Wave.SINE, 880f, 1500f, 0.32f, 0.2f)
    fun playTravel() = emit(Wave.SINE, 220f, 620f, 0.65f, 0.18f)
    fun playMissionComplete() {
        emit(Wave.TRIANGLE, 660f, 990f, 0.4f, 0.22f)
        emit(Wave.TRIANGLE, 880f, 1320f, 0.65f, 0.22f)
    }

    fun playMenuChime() = emit(Wave.TRIANGLE, 660f, 990f, 0.28f, 0.16f)

    fun playPower(index: Int) {
        when (index) {
            0 -> emit(Wave.SAW, 900f, 150f, 0.32f, 0.14f) // Energy
            1 -> { // Lightning
                emit(Wave.NOISE, 4000f, 4000f, 0.48f, 0.25f, 4800f)
                emit(Wave.SQUARE, 90f, 35f, 0.45f, 0.18f)
            }
            2 -> emit(Wave.NOISE, 700f, 700f, 0.7f, 0.28f, 800f) // Fire
            3 -> emit(Wave.SINE, 1800f, 600f, 0.65f, 0.16f) // Ice
            4 -> emit(Wave.SINE, 60f, 310f, 1.1f, 0.25f) // Gravity
            5 -> emit(Wave.SINE, 300f, 60f, 0.75f, 0.15f) // Shadow
            6 -> emit(Wave.TRIANGLE, 200f, 920f, 0.8f, 0.2f) // Portal
            7 -> { // Cosmic
                emit(Wave.NOISE, 500f, 500f, 1.1f, 0.3f, 600f)
                emit(Wave.SAW, 55f, 520f, 1.2f, 0.22f)
            }
        }
    }

    private companion object {
        const val SAMPLE_RATE = 22050
        const val TWO_PI = PI * 2.0
    }
}
