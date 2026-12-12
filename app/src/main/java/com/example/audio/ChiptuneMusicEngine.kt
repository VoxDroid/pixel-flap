package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.pow

enum class MusicMood {
    TITLE,
    FLIGHT,
    FEVER,
    BOSS
}

/**
 * Lightweight 3-voice 16-bit chiptune music synthesizer:
 *  - Voice 1: 25% duty-cycle pulse lead
 *  - Voice 2: Triangle bassline
 *  - Voice 3: LFSR retro percussion (kick / snare / hi-hat)
 * Zero per-buffer heap allocations; safe in both device and headless JVM test environments.
 */
class ChiptuneMusicEngine(private val autoStart: Boolean = true) {
    private val sampleRate = 22050
    private val running = AtomicBoolean(false)

    @Volatile
    private var enabled: Boolean = true

    @Volatile
    private var paused: Boolean = false

    @Volatile
    private var mood: MusicMood = MusicMood.TITLE

    private var workerThread: Thread? = null

    fun setEnabled(isEnabled: Boolean) {
        enabled = isEnabled
        if (isEnabled && !paused && autoStart) {
            ensureRunning()
        }
    }

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
        if (!isPaused && enabled && autoStart) {
            ensureRunning()
        }
    }

    fun setMood(newMood: MusicMood) {
        mood = newMood
    }

    fun startIfReady() {
        if (autoStart && enabled && !paused) {
            ensureRunning()
        }
    }

    private fun ensureRunning() {
        if (!running.compareAndSet(false, true)) return
        val thread = Thread({ synthesizeLoop() }, "PixelFlap-ChiptuneBGM").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
        workerThread = thread
        thread.start()
    }

    private fun synthesizeLoop() {
        val minBufBytes = runCatching {
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
        }.getOrDefault(0)

        if (minBufBytes <= 0) {
            running.set(false)
            return
        }

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBufBytes * 2, 4096))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull()

        if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track?.release() }
            running.set(false)
            return
        }

        val buffer = ShortArray(1024)
        var leadPhase = 0.0
        var bassPhase = 0.0
        var stepSampleCounter = 0
        var stepIndex = 0
        var lfsr = 0xACE1
        var isPlaying = false

        try {
            while (running.get()) {
                if (!enabled || paused) {
                    if (isPlaying) {
                        runCatching { track.pause(); track.flush() }
                        isPlaying = false
                    }
                    Thread.sleep(60)
                    continue
                }

                if (!isPlaying) {
                    runCatching { track.play() }
                    isPlaying = true
                }

                val currentMood = mood
                val pattern = patternFor(currentMood)
                val samplesPerStep = (sampleRate * 60.0 / (pattern.bpm * 4.0)).toInt().coerceAtLeast(600)

                for (i in buffer.indices) {
                    if (stepSampleCounter >= samplesPerStep) {
                        stepSampleCounter = 0
                        stepIndex = (stepIndex + 1) % pattern.lead.size
                    }
                    val stepProgress = stepSampleCounter.toFloat() / samplesPerStep.toFloat()

                    // Voice 1: Duty-cycle pulse lead
                    val leadMidi = pattern.lead[stepIndex]
                    var leadSample = 0f
                    if (leadMidi > 0) {
                        val freq = midiToHz(leadMidi)
                        leadPhase += freq / sampleRate
                        if (leadPhase >= 1.0) leadPhase -= 1.0
                        val env = (1f - stepProgress * 0.55f).coerceIn(0f, 1f)
                        val wave = if (leadPhase < pattern.dutyCycle) 1f else -1f
                        leadSample = wave * env * 0.14f
                    }

                    // Voice 2: Triangle bass
                    val bassMidi = pattern.bass[stepIndex % pattern.bass.size]
                    var bassSample = 0f
                    if (bassMidi > 0) {
                        val freq = midiToHz(bassMidi)
                        bassPhase += freq / sampleRate
                        if (bassPhase >= 1.0) bassPhase -= 1.0
                        val tri = (4f * abs(bassPhase.toFloat() - 0.5f) - 1f)
                        val env = (1f - stepProgress * 0.35f).coerceIn(0f, 1f)
                        bassSample = tri * env * 0.17f
                    }

                    // Voice 3: LFSR percussion
                    val drumType = pattern.drums[stepIndex % pattern.drums.size]
                    var drumSample = 0f
                    if (drumType != 0) {
                        val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
                        lfsr = (lfsr shr 1) or (bit shl 15)
                        val noise = if ((lfsr and 1) == 1) 1f else -1f
                        drumSample = when (drumType) {
                            1 -> { // Kick pulse
                                val decay = (1f - stepProgress * 3.8f).coerceIn(0f, 1f)
                                val thump = if (stepProgress < 0.18f) 1f else -1f
                                (thump * 0.6f + noise * 0.4f) * decay * 0.16f
                            }
                            2 -> { // Crisp snare
                                val decay = (1f - stepProgress * 2.8f).coerceIn(0f, 1f)
                                noise * decay * 0.12f
                            }
                            else -> { // Hi-hat tick
                                val decay = (1f - stepProgress * 6.0f).coerceIn(0f, 1f)
                                noise * decay * 0.06f
                            }
                        }
                    }

                    val mixed = (leadSample + bassSample + drumSample).coerceIn(-0.92f, 0.92f)
                    buffer[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
                    stepSampleCounter++
                }

                val written = runCatching { track.write(buffer, 0, buffer.size) }.getOrDefault(-1)
                if (written < 0) break
            }
        } catch (_: InterruptedException) {
            // Shutdown cleanly
        } finally {
            runCatching {
                track.pause()
                track.flush()
                track.release()
            }
            running.set(false)
        }
    }

    fun release() {
        running.set(false)
        workerThread?.interrupt()
        workerThread = null
    }

    private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private data class MusicPattern(
        val bpm: Double,
        val dutyCycle: Double,
        val lead: IntArray,
        val bass: IntArray,
        val drums: IntArray
    )

    private fun patternFor(mood: MusicMood): MusicPattern = when (mood) {
        MusicMood.TITLE -> TITLE_PATTERN
        MusicMood.FLIGHT -> FLIGHT_PATTERN
        MusicMood.FEVER -> FEVER_PATTERN
        MusicMood.BOSS -> BOSS_PATTERN
    }

    companion object {
        // Uplifting sunlit 16-bit sky theme (C major / A minor)
        private val TITLE_PATTERN = MusicPattern(
            bpm = 114.0,
            dutyCycle = 0.25,
            lead = intArrayOf(
                72, 0, 76, 0, 79, 0, 76, 79, 84, 0, 79, 0, 76, 0, 74, 0,
                72, 0, 74, 0, 76, 0, 72, 0, 69, 0, 72, 76, 74, 0, 0, 0
            ),
            bass = intArrayOf(
                48, 0, 48, 55, 52, 0, 52, 55, 53, 0, 53, 57, 55, 0, 55, 50,
                45, 0, 45, 52, 48, 0, 48, 52, 41, 0, 45, 0, 43, 0, 47, 50
            ),
            drums = intArrayOf(
                1, 0, 3, 0, 2, 0, 3, 0, 1, 0, 3, 0, 2, 0, 3, 3
            )
        )

        // Heroic airborne flight theme (D major / B minor adventure)
        private val FLIGHT_PATTERN = MusicPattern(
            bpm = 136.0,
            dutyCycle = 0.25,
            lead = intArrayOf(
                74, 0, 78, 81, 86, 0, 81, 78, 83, 0, 81, 78, 76, 0, 74, 0,
                71, 0, 74, 78, 81, 0, 78, 74, 76, 78, 81, 0, 78, 0, 0, 0
            ),
            bass = intArrayOf(
                50, 50, 57, 50, 54, 54, 57, 54, 47, 47, 54, 47, 52, 52, 55, 52,
                47, 47, 50, 54, 45, 45, 52, 45, 43, 47, 50, 55, 45, 45, 52, 57
            ),
            drums = intArrayOf(
                1, 3, 3, 1, 2, 3, 1, 3, 1, 3, 2, 0, 2, 3, 1, 2
            )
        )

        // High-energy Fever Overdrive arpeggio rush
        private val FEVER_PATTERN = MusicPattern(
            bpm = 158.0,
            dutyCycle = 0.35,
            lead = intArrayOf(
                76, 80, 83, 88, 83, 80, 88, 92, 85, 81, 85, 88, 83, 79, 83, 86,
                76, 80, 83, 88, 92, 88, 85, 83, 81, 83, 85, 88, 92, 0, 88, 0
            ),
            bass = intArrayOf(
                52, 64, 52, 64, 56, 68, 56, 68, 57, 69, 57, 69, 55, 67, 55, 67
            ),
            drums = intArrayOf(
                1, 3, 1, 3, 2, 3, 1, 3, 1, 1, 2, 3, 2, 2, 1, 2
            )
        )

        // Urgent minor-key Boss battle theme
        private val BOSS_PATTERN = MusicPattern(
            bpm = 152.0,
            dutyCycle = 0.18,
            lead = intArrayOf(
                69, 0, 72, 76, 75, 0, 72, 69, 68, 0, 71, 76, 74, 0, 71, 69,
                76, 77, 76, 72, 74, 0, 72, 71, 69, 68, 69, 71, 72, 76, 81, 0
            ),
            bass = intArrayOf(
                45, 45, 57, 45, 48, 48, 57, 48, 44, 44, 56, 44, 47, 47, 52, 47
            ),
            drums = intArrayOf(
                1, 1, 2, 3, 1, 3, 2, 1, 1, 2, 1, 3, 2, 2, 1, 2
            )
        )
    }
}
