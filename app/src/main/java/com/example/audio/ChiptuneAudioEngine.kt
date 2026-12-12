package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class ChiptuneAudioEngine(context: Context? = null) {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var soundPool: SoundPool? = null
    @Volatile
    private var loaded = false

    @Volatile
    var enabled: Boolean = true

    private var idFlap = 0
    private var idDash = 0
    private var idDive = 0
    private var idBounce = 0
    private var idRing = 0
    private var idBiomeShift = 0
    private var idSmash = 0
    private var idCoin = 0
    private var idScore = 0
    private var idPerfect = 0
    private var idPowerUp = 0
    private var idShieldBreak = 0
    private var idFever = 0
    private var idBossWarn = 0
    private var idBossHit = 0
    private var idBossDefeat = 0
    private var idGameOver = 0

    init {
        if (context != null) {
            val appCtx = context.applicationContext
            scope.launch {
                runCatching {
                    initSoundPool(appCtx)
                }
            }
        }
    }

    private fun initSoundPool(context: Context) {
        val pool = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        soundPool = pool

        val dir = File(context.cacheDir, "sfx_v2").apply { mkdirs() }

        fun loadWav(name: String, samples: ShortArray): Int {
            val file = File(dir, "$name.wav")
            if (!file.exists() || file.length() == 0L) {
                writeWav(file, samples)
            }
            return pool.load(file.absolutePath, 1)
        }

        idFlap = loadWav("flap", sweepSquare(300f, 590f, 60, 0.24f))
        idDash = loadWav("dash", noiseBurst(75, 0.22f) + sweepSquare(650f, 230f, 95, 0.25f))
        idDive = loadWav("dive", sweepSquare(880f, 190f, 115, 0.27f) + noiseBurst(55, 0.18f))
        idBounce = loadWav(
            "bounce",
            sweepSquare(210f, 780f, 90, 0.28f) + squareTone(1046f, 75, 0.24f)
        )
        idRing = loadWav(
            "ring",
            squareTone(784f, 45, 0.20f) + squareTone(1175f, 55, 0.22f) + squareTone(1568f, 80, 0.24f)
        )
        idBiomeShift = loadWav(
            "biome_shift",
            squareTone(440f, 60, 0.20f) +
                squareTone(554f, 60, 0.22f) +
                squareTone(659f, 60, 0.24f) +
                squareTone(880f, 120, 0.25f)
        )
        idSmash = loadWav("smash", noiseBurst(125, 0.34f) + sweepSquare(340f, 85f, 90, 0.28f))
        idCoin = loadWav("coin", squareTone(988f, 45, 0.22f) + squareTone(1319f, 85, 0.24f))
        idScore = loadWav("score", squareTone(587f, 52, 0.18f))
        idPerfect = loadWav("perfect", squareTone(880f, 48, 0.20f) + squareTone(1175f, 72, 0.22f))
        idPowerUp = loadWav(
            "powerup",
            squareTone(523f, 45, 0.22f) +
                squareTone(659f, 45, 0.22f) +
                squareTone(784f, 45, 0.22f) +
                squareTone(1046f, 100, 0.24f)
        )
        idShieldBreak = loadWav("shield_break", sweepSquare(740f, 180f, 150, 0.28f))
        idFever = loadWav(
            "fever",
            squareTone(587f, 50, 0.24f) +
                squareTone(740f, 50, 0.24f) +
                squareTone(880f, 50, 0.24f) +
                squareTone(1175f, 130, 0.26f)
        )
        idBossWarn = loadWav(
            "boss_warn",
            squareTone(220f, 80, 0.26f) + silence(30) +
                squareTone(220f, 80, 0.26f) + silence(30) +
                squareTone(294f, 120, 0.28f)
        )
        idBossHit = loadWav("boss_hit", noiseBurst(75, 0.30f) + squareTone(440f, 65, 0.26f))
        idBossDefeat = loadWav(
            "boss_defeat",
            squareTone(523f, 60, 0.25f) +
                squareTone(659f, 60, 0.25f) +
                squareTone(784f, 60, 0.25f) +
                squareTone(1046f, 85, 0.27f) +
                squareTone(1319f, 160, 0.28f)
        )
        idGameOver = loadWav(
            "game_over",
            sweepSquare(440f, 260f, 130, 0.25f) + sweepSquare(260f, 130f, 200, 0.26f)
        )
        loaded = true
    }

    fun playFlap() = playId(idFlap, volume = 0.85f)
    fun playDash() = playId(idDash)
    fun playDiveSlam() = playId(idDive)
    fun playBouncePad() = playId(idBounce)
    fun playRing(combo: Int) = playId(idRing, rate = (1f + combo.coerceAtMost(8) * 0.03f))
    fun playBiomeShift() = playId(idBiomeShift, volume = 0.9f)
    fun playSmash() = playId(idSmash)
    fun playCoin() = playId(idCoin, volume = 0.85f)
    fun playScore(combo: Int) = playId(idScore, rate = (1f + combo.coerceAtMost(8) * 0.04f))
    fun playPerfect() = playId(idPerfect)
    fun playPowerUp() = playId(idPowerUp)
    fun playShieldBreak() = playId(idShieldBreak)
    fun playFeverStart() = playId(idFever)
    fun playBossWarning() = playId(idBossWarn)
    fun playBossHit() = playId(idBossHit)
    fun playBossDefeated() = playId(idBossDefeat)
    fun playGameOver() = playId(idGameOver)

    private fun playId(soundId: Int, volume: Float = 1f, rate: Float = 1f) {
        if (!enabled || !loaded || soundId == 0) return
        soundPool?.play(soundId, volume, volume, 1, 0, rate)
    }

    private fun writeWav(file: File, samples: ShortArray) {
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        val pcmBytes = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            pcmBytes.putShort(s)
        }
        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcmBytes.array())
        }
    }

    private fun squareTone(freqHz: Float, durationMs: Int, volume: Float): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = 1f - (i.toFloat() / count) * 0.45f
            val wave = if (sin(2.0 * PI * freqHz * t) >= 0.0) 1f else -1f
            out[i] = (wave * volume * env * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun sweepSquare(startHz: Float, endHz: Float, durationMs: Int, volume: Float): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val progress = i.toFloat() / count
            val freq = startHz + (endHz - startHz) * progress
            phase += 2.0 * PI * freq / sampleRate
            val env = 1f - progress * 0.6f
            val wave = if (sin(phase) >= 0.0) 1f else -1f
            out[i] = (wave * volume * env * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun noiseBurst(durationMs: Int, volume: Float): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var hold = 0f
        for (i in 0 until count) {
            if (i % 4 == 0) {
                hold = Random.nextFloat() * 2f - 1f
            }
            val env = 1f - (i.toFloat() / count)
            out[i] = (hold * volume * env * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun silence(durationMs: Int): ShortArray =
        ShortArray((sampleRate * durationMs) / 1000)

    private operator fun ShortArray.plus(other: ShortArray): ShortArray {
        val result = ShortArray(this.size + other.size)
        this.copyInto(result, 0)
        other.copyInto(result, this.size)
        return result
    }

    fun release() {
        scope.cancel()
        runCatching { soundPool?.release() }
        soundPool = null
    }
}
