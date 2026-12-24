package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.GameEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural PCM synthesizer producing punchy arcade sound effects
 * with zero bundled audio files or external dependencies.
 */
class SoundEngine(initialEnabled: Boolean = true) {
    @Volatile
    var enabled: Boolean = initialEnabled

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050
    private val rng = Random(42)

    private val clips: Map<GameEvent, ShortArray> by lazy {
        mapOf(
            GameEvent.SHOT_PISTOL to synthShot(freqStart = 520f, freqEnd = 140f, duration = 0.085f, noise = 0.45f, gain = 0.52f),
            GameEvent.SHOT_SMG to synthShot(freqStart = 640f, freqEnd = 220f, duration = 0.055f, noise = 0.52f, gain = 0.36f),
            GameEvent.SHOT_SHOTGUN to synthShot(freqStart = 240f, freqEnd = 52f, duration = 0.21f, noise = 0.85f, gain = 0.72f),
            GameEvent.SHOT_RAILGUN to synthSweep(freqStart = 1480f, freqEnd = 190f, duration = 0.26f, noise = 0.28f, gain = 0.65f),
            GameEvent.JUMP to synthSweep(freqStart = 230f, freqEnd = 520f, duration = 0.11f, noise = 0.05f, gain = 0.32f),
            GameEvent.DASH to synthShot(freqStart = 420f, freqEnd = 110f, duration = 0.14f, noise = 0.78f, gain = 0.38f),
            GameEvent.HEADSHOT to synthChime(notes = floatArrayOf(1046f, 1568f), noteDuration = 0.055f, gain = 0.42f),
            GameEvent.HIT to synthShot(freqStart = 320f, freqEnd = 180f, duration = 0.045f, noise = 0.35f, gain = 0.24f),
            GameEvent.ENEMY_DEFEAT to synthShot(freqStart = 360f, freqEnd = 85f, duration = 0.14f, noise = 0.6f, gain = 0.45f),
            GameEvent.BOSS_DEFEAT to synthChime(notes = floatArrayOf(262f, 330f, 392f, 523f, 659f), noteDuration = 0.09f, gain = 0.6f),
            GameEvent.PLAYER_HURT to synthShot(freqStart = 180f, freqEnd = 65f, duration = 0.18f, noise = 0.55f, gain = 0.58f),
            GameEvent.CRATE_PICKUP to synthChime(notes = floatArrayOf(587f, 880f, 1174f), noteDuration = 0.06f, gain = 0.4f),
            GameEvent.WAVE_CLEAR to synthChime(notes = floatArrayOf(440f, 554f, 659f, 880f), noteDuration = 0.085f, gain = 0.44f),
            GameEvent.BOSS_SPAWN to synthSweep(freqStart = 160f, freqEnd = 72f, duration = 0.52f, noise = 0.25f, gain = 0.62f),
            GameEvent.GAME_OVER to synthChime(notes = floatArrayOf(392f, 330f, 262f, 196f), noteDuration = 0.12f, gain = 0.5f),
        )
    }

    fun play(event: GameEvent) {
        if (!enabled) return
        val pcm = clips[event] ?: return
        scope.launch {
            playPcm(pcm)
        }
    }

    fun playClick() {
        if (!enabled) return
        val pcm = clickClip
        scope.launch {
            playPcm(pcm)
        }
    }

    private val clickClip: ShortArray by lazy {
        synthSweep(freqStart = 760f, freqEnd = 520f, duration = 0.032f, noise = 0f, gain = 0.22f)
    }

    private fun playPcm(pcm: ShortArray) {
        try {
            val track = AudioTrack.Builder()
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
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            val ms = ((pcm.size.toFloat() / sampleRate) * 1000f).toLong() + 45L
            Thread.sleep(ms)
            track.stop()
            track.release()
        } catch (_: Exception) {
            // AudioTrack may fail quietly on restricted/headless test environments
        }
    }

    private fun synthShot(
        freqStart: Float,
        freqEnd: Float,
        duration: Float,
        noise: Float,
        gain: Float,
    ): ShortArray {
        val count = (sampleRate * duration).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val env = exp(-t * 6.0f)
            val freq = freqStart + (freqEnd - freqStart) * t
            phase += 2.0 * PI * freq / sampleRate
            val tone = sin(phase).toFloat()
            val n = rng.nextFloat() * 2f - 1f
            val sample = ((tone * (1f - noise) + n * noise) * env * gain).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthSweep(
        freqStart: Float,
        freqEnd: Float,
        duration: Float,
        noise: Float,
        gain: Float,
    ): ShortArray {
        val count = (sampleRate * duration).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val env = (1f - t) * exp(-t * 2.2f)
            val freq = freqStart + (freqEnd - freqStart) * t
            phase += 2.0 * PI * freq / sampleRate
            val tone = (sin(phase) + 0.35 * sin(phase * 2.0)).toFloat() * 0.75f
            val n = rng.nextFloat() * 2f - 1f
            val sample = ((tone * (1f - noise) + n * noise) * env * gain).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthChime(
        notes: FloatArray,
        noteDuration: Float,
        gain: Float,
    ): ShortArray {
        val perNote = (sampleRate * noteDuration).toInt().coerceAtLeast(1)
        val out = ShortArray(perNote * notes.size)
        for (nIdx in notes.indices) {
            val freq = notes[nIdx]
            var phase = 0.0
            for (i in 0 until perNote) {
                val t = i.toFloat() / perNote
                val env = exp(-t * 4.5f) * (1f - exp(-t * 45f))
                phase += 2.0 * PI * freq / sampleRate
                val sample = (sin(phase).toFloat() * env * gain).coerceIn(-1f, 1f)
                out[nIdx * perNote + i] = (sample * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return out
    }

    fun release() {
        scope.cancel()
    }
}
