package com.example.game.core

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEffect {
    EXP_PICKUP,
    WEAPON_PICKUP,
    WEAPON_EVOLVE,
    CLASH_SPARK,
    KILL_BOT,
    LEVEL_UP,
    SHIELD_BREAK,
    POWERUP_PICKUP,
    CHEST_OPEN,
    BOSS_SPAWN,
    PLAYER_HIT,
    CRIT_HIT,
    GAME_OVER
}

interface SoundPlayer {
    var enabled: Boolean
    fun play(effect: SoundEffect)
    fun release()
}

/**
 * Royalty-free procedural synthesizer using Android AudioTrack.
 * Pre-generates short PCM buffers so playback is snappy, offline, and lightweight.
 */
class ProceduralSoundEngine(initialEnabled: Boolean = true) : SoundPlayer {

    companion object {
        private const val SAMPLE_RATE = 22050
    }

    @Volatile
    override var enabled: Boolean = initialEnabled

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val buffers: Map<SoundEffect, ShortArray> by lazy {
        mapOf(
            SoundEffect.EXP_PICKUP to synthSweep(560.0, 920.0, 0.06f, 0.22f),
            SoundEffect.WEAPON_PICKUP to synthChord(doubleArrayOf(440.0, 660.0), 0.12f, 0.28f),
            SoundEffect.WEAPON_EVOLVE to synthArpeggio(doubleArrayOf(523.25, 659.25, 783.99, 1046.5, 1318.5), 0.42f, 0.42f),
            SoundEffect.CLASH_SPARK to synthMetallicClash(0.075f, 0.22f),
            SoundEffect.KILL_BOT to synthKillImpact(0.14f, 0.34f),
            SoundEffect.LEVEL_UP to synthArpeggio(doubleArrayOf(440.0, 554.37, 659.25, 880.0), 0.34f, 0.40f),
            SoundEffect.SHIELD_BREAK to synthSweep(1100.0, 220.0, 0.22f, 0.36f, noiseMix = 0.30f),
            SoundEffect.POWERUP_PICKUP to synthArpeggio(doubleArrayOf(392.0, 587.33, 783.99), 0.20f, 0.34f),
            SoundEffect.CHEST_OPEN to synthArpeggio(doubleArrayOf(587.33, 739.99, 880.0, 1174.66), 0.38f, 0.42f),
            SoundEffect.BOSS_SPAWN to synthSweep(220.0, 82.0, 0.55f, 0.45f, noiseMix = 0.22f),
            SoundEffect.PLAYER_HIT to synthSweep(300.0, 110.0, 0.14f, 0.36f, noiseMix = 0.28f),
            SoundEffect.CRIT_HIT to synthChord(doubleArrayOf(880.0, 1320.0), 0.09f, 0.30f),
            SoundEffect.GAME_OVER to synthArpeggio(doubleArrayOf(440.0, 349.23, 293.66, 196.0), 0.48f, 0.40f)
        )
    }

    private var lastPlayTimestamps = LongArray(SoundEffect.entries.size)

    override fun play(effect: SoundEffect) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        val minGapMs = when (effect) {
            SoundEffect.EXP_PICKUP, SoundEffect.CLASH_SPARK, SoundEffect.CRIT_HIT, SoundEffect.KILL_BOT -> 55L
            else -> 30L
        }
        if (now - lastPlayTimestamps[effect.ordinal] < minGapMs) return
        lastPlayTimestamps[effect.ordinal] = now

        val pcm = buffers[effect] ?: return
        executor.execute {
            playPcm(pcm)
        }
    }

    private fun playPcm(pcm: ShortArray) {
        var track: AudioTrack? = null
        try {
            val byteSize = pcm.size * 2
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            val durationMs = ((pcm.size * 1000L) / SAMPLE_RATE) + 25L
            Thread.sleep(durationMs)
        } catch (_: Throwable) {
            // Safely ignore on devices or test runners without audio output
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun synthSweep(
        startHz: Double,
        endHz: Double,
        durationSec: Float,
        volume: Float,
        noiseMix: Float = 0f
    ): ShortArray {
        val count = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = (1.0 - t) * (1.0 - exp(-t * 35.0))
            val wave = sin(phase) * (1.0 - noiseMix) + (Random.nextDouble() * 2.0 - 1.0) * noiseMix
            out[i] = (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthChord(freqs: DoubleArray, durationSec: Float, volume: Float): ShortArray {
        val count = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val env = exp(-t * 5.0) * (1.0 - exp(-t * 40.0))
            var sum = 0.0
            for (f in freqs) {
                sum += sin(2.0 * PI * f * i / SAMPLE_RATE)
            }
            val normalized = sum / freqs.size
            out[i] = (normalized * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthArpeggio(notes: DoubleArray, durationSec: Float, volume: Float): ShortArray {
        val count = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        val step = (count / notes.size).coerceAtLeast(1)
        for (i in 0 until count) {
            val noteIdx = (i / step).coerceIn(0, notes.lastIndex)
            val localT = (i % step).toDouble() / step
            val env = (1.0 - localT * 0.75) * (1.0 - exp(-localT * 30.0))
            val freq = notes[noteIdx]
            val wave = sin(2.0 * PI * freq * i / SAMPLE_RATE) * 0.7 +
                sin(4.0 * PI * freq * i / SAMPLE_RATE) * 0.3
            out[i] = (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthMetallicClash(durationSec: Float, volume: Float): ShortArray {
        val count = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val env = exp(-t * 14.0)
            val ring = sin(2.0 * PI * 1420.0 * i / SAMPLE_RATE) * 0.45 +
                sin(2.0 * PI * 2130.0 * i / SAMPLE_RATE) * 0.35 +
                (Random.nextDouble() * 2.0 - 1.0) * 0.25
            out[i] = (ring * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthKillImpact(durationSec: Float, volume: Float): ShortArray {
        val count = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = 240.0 * exp(-t * 3.8) + 60.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-t * 6.5)
            val pop = sin(phase) * 0.75 + sin(2.0 * PI * 680.0 * i / SAMPLE_RATE) * exp(-t * 15.0) * 0.25
            out[i] = (pop * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    override fun release() {
        executor.shutdownNow()
    }
}

class SilentSoundPlayer : SoundPlayer {
    override var enabled: Boolean = false
    override fun play(effect: SoundEffect) = Unit
    override fun release() = Unit
}
