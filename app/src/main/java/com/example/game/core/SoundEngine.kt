package com.example.game.core

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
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
    var bgmVolume: Float
    var sfxVolume: Float
    var battleSfxActive: Boolean
    val currentBgmMode: BgmMode

    fun play(effect: SoundEffect)
    fun setBgmMode(mode: BgmMode)
    fun stopAllBattleSfx()
    fun setAppInForeground(foreground: Boolean)
    fun release()
}

/**
 * Royalty-free procedural audio engine with:
 * - Distinct Menu BGM (calm Xianxia pentatonic guqin/flute) vs Battle BGM (energetic war-drum combat theme)
 * - Independent BGM volume & Weapon/Combat SFX volume sliders + Master Mute toggle
 * - Strict battle SFX cutoff when exiting a match back to menu (no stray combat sounds in lobby!)
 */
class ProceduralSoundEngine(
    initialEnabled: Boolean = true,
    initialBgmVolume: Float = 0.65f,
    initialSfxVolume: Float = 0.85f
) : SoundPlayer {

    companion object {
        private const val SAMPLE_RATE = 22050
    }

    @Volatile
    override var enabled: Boolean = initialEnabled
        set(value) {
            field = value
            refreshBgmState()
        }

    @Volatile
    override var bgmVolume: Float = initialBgmVolume.coerceIn(0f, 1f)
        set(value) {
            field = value.coerceIn(0f, 1f)
            refreshBgmState()
        }

    @Volatile
    override var sfxVolume: Float = initialSfxVolume.coerceIn(0f, 1f)

    @Volatile
    override var battleSfxActive: Boolean = false

    @Volatile
    private var _currentBgmMode: BgmMode = BgmMode.NONE
    override val currentBgmMode: BgmMode get() = _currentBgmMode

    @Volatile
    private var appInForeground: Boolean = true

    @Volatile
    private var released: Boolean = false

    private val sfxGeneration = AtomicInteger(0)
    private val sfxExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val bgmLock = Any()
    private var bgmThread: Thread? = null

    @Volatile
    private var activeBgmTrack: AudioTrack? = null

    private val sfxBuffers: Map<SoundEffect, ShortArray> by lazy {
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

    // Two clearly distinct Xianxia BGM loops:
    // 1) MENU: Slow serene guqin/bamboo-flute pentatonic progression (D major pentatonic, 8s loop)
    // 2) BATTLE: Fast heroic martial drums + sharp erhu/pipa battle rhythm (A minor pentatonic, 6.4s loop)
    private val menuBgmLoop: ShortArray by lazy { synthMenuXianxiaBgm() }
    private val battleBgmLoop: ShortArray by lazy { synthBattleCombatBgm() }

    private var lastPlayTimestamps = LongArray(SoundEffect.entries.size)

    override fun play(effect: SoundEffect) {
        if (released || !enabled || !battleSfxActive || sfxVolume <= 0.01f) return
        val now = System.currentTimeMillis()
        val minGapMs = when (effect) {
            SoundEffect.EXP_PICKUP, SoundEffect.CLASH_SPARK, SoundEffect.CRIT_HIT, SoundEffect.KILL_BOT -> 55L
            else -> 30L
        }
        if (now - lastPlayTimestamps[effect.ordinal] < minGapMs) return
        lastPlayTimestamps[effect.ordinal] = now

        val pcm = sfxBuffers[effect] ?: return
        val gen = sfxGeneration.get()
        val vol = sfxVolume
        sfxExecutor.execute {
            if (released || !enabled || !battleSfxActive || sfxGeneration.get() != gen) return@execute
            playPcmSfx(pcm, vol)
        }
    }

    override fun setBgmMode(mode: BgmMode) {
        synchronized(bgmLock) {
            if (_currentBgmMode == mode && bgmThread?.isAlive == true) {
                refreshBgmVolumeOnly()
                return
            }
            _currentBgmMode = mode
            stopBgmThreadLocked()
            if (!released && mode != BgmMode.NONE && enabled && bgmVolume > 0.01f && appInForeground) {
                startBgmThreadLocked(mode)
            }
        }
    }

    override fun stopAllBattleSfx() {
        battleSfxActive = false
        sfxGeneration.incrementAndGet()
    }

    override fun setAppInForeground(foreground: Boolean) {
        appInForeground = foreground
        refreshBgmState()
    }

    private fun refreshBgmState() {
        synchronized(bgmLock) {
            val shouldPlay = !released && enabled && bgmVolume > 0.01f && appInForeground && _currentBgmMode != BgmMode.NONE
            if (!shouldPlay) {
                stopBgmThreadLocked()
            } else if (bgmThread?.isAlive == true) {
                refreshBgmVolumeOnly()
            } else {
                startBgmThreadLocked(_currentBgmMode)
            }
        }
    }

    private fun refreshBgmVolumeOnly() {
        try {
            val vol = if (enabled && appInForeground) bgmVolume else 0f
            activeBgmTrack?.setVolume(vol)
        } catch (_: Throwable) {
        }
    }

    private fun startBgmThreadLocked(mode: BgmMode) {
        val targetMode = mode
        val thread = Thread({
            val loopPcm = when (targetMode) {
                BgmMode.MENU -> menuBgmLoop
                BgmMode.BATTLE -> battleBgmLoop
                BgmMode.NONE -> return@Thread
            }
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                activeBgmTrack = track
                track.setVolume(bgmVolume)
                track.play()

                val chunkSize = 2048
                var offset = 0
                while (!Thread.currentThread().isInterrupted &&
                    !released &&
                    enabled &&
                    appInForeground &&
                    bgmVolume > 0.01f &&
                    _currentBgmMode == targetMode
                ) {
                    val remaining = loopPcm.size - offset
                    val toWrite = minOf(chunkSize, remaining)
                    val written = track.write(loopPcm, offset, toWrite)
                    if (written <= 0) break
                    offset += written
                    if (offset >= loopPcm.size) offset = 0
                }
            } catch (_: Throwable) {
                // Gracefully ignore in headless / test environments without Android audio hardware
            } finally {
                if (activeBgmTrack === track) activeBgmTrack = null
                try {
                    track?.pause()
                    track?.flush()
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }, "SpinEvo-BGM-$targetMode").apply {
            isDaemon = true
            start()
        }
        bgmThread = thread
    }

    private fun stopBgmThreadLocked() {
        val t = bgmThread
        bgmThread = null
        t?.interrupt()
        try {
            activeBgmTrack?.pause()
            activeBgmTrack?.flush()
            activeBgmTrack?.stop()
        } catch (_: Throwable) {
        }
    }

    private fun playPcmSfx(pcm: ShortArray, volume: Float) {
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
            track.setVolume(volume.coerceIn(0f, 1f))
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

    /**
     * Serene Xianxia Menu BGM (8.0s seamless loop): gentle pentatonic guqin plucking + warm drone pad.
     */
    private fun synthMenuXianxiaBgm(): ShortArray {
        val durationSec = 8.0
        val count = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(count)
        // D Major Pentatonic peaceful motif (D4, E4, F#4, A4, B4, D5)
        val melody = doubleArrayOf(
            293.66, 369.99, 440.00, 587.33,
            493.88, 440.00, 369.99, 329.63,
            293.66, 329.63, 440.00, 493.88,
            440.00, 369.99, 329.63, 293.66
        )
        val noteDur = durationSec / melody.size
        val bassNotes = doubleArrayOf(146.83, 110.00, 123.47, 146.83)
        val bassDur = durationSec / bassNotes.size

        for (i in 0 until count) {
            val sec = i.toDouble() / SAMPLE_RATE
            val nIdx = ((sec / noteDur).toInt()).coerceIn(0, melody.lastIndex)
            val localT = (sec - nIdx * noteDur) / noteDur
            val f = melody[nIdx]
            // Plucked guqin envelope + airy flute overtone
            val pluckEnv = exp(-localT * 4.2) * (1.0 - exp(-localT * 60.0))
            val guqin = (sin(2.0 * PI * f * sec) * 0.65 +
                sin(4.0 * PI * f * sec) * 0.25 +
                sin(6.0 * PI * f * sec) * 0.10) * pluckEnv

            val bIdx = ((sec / bassDur).toInt()).coerceIn(0, bassNotes.lastIndex)
            val bf = bassNotes[bIdx]
            val pad = (sin(2.0 * PI * bf * sec) * 0.55 + sin(2.0 * PI * bf * 1.5 * sec) * 0.25) * 0.40

            val sample = (guqin * 0.22 + pad * 0.14)
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    /**
     * Heroic Battle BGM (6.4s seamless loop): driving martial war-drums + fast A-minor pentatonic pipa riff.
     */
    private fun synthBattleCombatBgm(): ShortArray {
        val durationSec = 6.4
        val count = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(count)
        // Energetic A minor pentatonic battle riff (A4, C5, D5, E5, G5, A5)
        val riff = doubleArrayOf(
            440.00, 523.25, 587.33, 659.25, 587.33, 523.25, 440.00, 392.00,
            440.00, 659.25, 783.99, 659.25, 587.33, 523.25, 440.00, 440.00,
            523.25, 587.33, 659.25, 783.99, 880.00, 783.99, 659.25, 587.33,
            659.25, 587.33, 523.25, 440.00, 392.00, 440.00, 523.25, 440.00
        )
        val noteDur = durationSec / riff.size // 0.2s crisp sixteenth-style beat
        val drumStep = 0.40 // 150 BPM martial drum pulse

        for (i in 0 until count) {
            val sec = i.toDouble() / SAMPLE_RATE
            val nIdx = ((sec / noteDur).toInt()).coerceIn(0, riff.lastIndex)
            val localT = (sec - nIdx * noteDur) / noteDur
            val f = riff[nIdx]
            val env = exp(-localT * 5.2) * (1.0 - exp(-localT * 80.0))
            // Sharp pipa/sword-wind lead
            val lead = (sin(2.0 * PI * f * sec) * 0.58 +
                sin(4.0 * PI * f * sec) * 0.28 +
                sin(6.0 * PI * f * sec) * 0.14) * env

            // Driving martial bass pulse
            val bassF = if ((nIdx / 8) % 2 == 0) 110.0 else 130.81
            val bass = sin(2.0 * PI * bassF * sec) * (0.65 + 0.35 * sin(2.0 * PI * (sec / drumStep)))

            // Taiko / war-drum hit every 0.4s
            val drumLocal = (sec % drumStep) / drumStep
            val drumFreq = 115.0 * exp(-drumLocal * 11.0) + 46.0
            val drumEnv = exp(-drumLocal * 13.0)
            val drum = sin(2.0 * PI * drumFreq * (sec % drumStep)) * drumEnv

            val sample = lead * 0.20 + bass * 0.13 + drum * 0.22
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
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
        released = true
        stopAllBattleSfx()
        synchronized(bgmLock) {
            stopBgmThreadLocked()
        }
        sfxExecutor.shutdownNow()
    }
}

class SilentSoundPlayer : SoundPlayer {
    override var enabled: Boolean = false
    override var bgmVolume: Float = 0f
    override var sfxVolume: Float = 0f
    override var battleSfxActive: Boolean = false
    override var currentBgmMode: BgmMode = BgmMode.NONE
        private set

    override fun play(effect: SoundEffect) = Unit
    override fun setBgmMode(mode: BgmMode) {
        currentBgmMode = mode
    }
    override fun stopAllBattleSfx() {
        battleSfxActive = false
    }
    override fun setAppInForeground(foreground: Boolean) = Unit
    override fun release() = Unit
}
