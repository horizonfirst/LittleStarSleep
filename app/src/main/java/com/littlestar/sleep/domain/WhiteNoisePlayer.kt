package com.littlestar.sleep.domain

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class WhiteNoiseType(val label: String, val desc: String) {
    PINK("柔和粉红噪音", "如妈妈子宫与轻风般柔和，最适合安抚入睡"),
    RAIN("窗外细雨声", "绵密均匀雨滴白噪，掩蔽室内外突发杂音"),
    OCEAN("轻柔海浪声", "缓慢潮汐起伏节奏，帮助宝宝放松呼吸")
}

/**
 * [G] 纯离线实时合成白噪音播放器（零音频文件体积，支持 15/30/45 分钟定时自动渐弱停止）
 */
class WhiteNoisePlayer {

    @Volatile
    private var playing = false
    private var workerThread: Thread? = null

    fun isPlaying(): Boolean = playing

    fun start(
        type: WhiteNoiseType,
        durationMinutes: Int,
        onTickRemainingSeconds: (Int) -> Unit,
        onFinished: () -> Unit
    ) {
        stop()
        playing = true
        val sampleRate = 22050
        val totalSeconds = durationMinutes * 60

        workerThread = Thread {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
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
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            try {
                track.play()
                val chunkSamples = sampleRate / 4 // 0.25s per chunk
                val buffer = ShortArray(chunkSamples)
                val rng = Random(System.currentTimeMillis())

                // Paul Kellet pink noise filter states
                var b0 = 0.0
                var b1 = 0.0
                var b2 = 0.0
                var lp = 0.0
                var sampleIndex = 0L
                val totalSamples = totalSeconds.toLong() * sampleRate
                var lastReportedSec = -1

                while (playing && sampleIndex < totalSamples) {
                    val remainingSec = ((totalSamples - sampleIndex) / sampleRate).toInt().coerceAtLeast(0)
                    if (remainingSec != lastReportedSec) {
                        lastReportedSec = remainingSec
                        onTickRemainingSeconds(remainingSec)
                    }

                    // 最后 15 秒平滑渐弱
                    val fadeSamples = 15L * sampleRate
                    val remainingSamples = (totalSamples - sampleIndex).coerceAtLeast(0L)
                    val fadeGain = if (remainingSamples < fadeSamples) {
                        (remainingSamples.toDouble() / fadeSamples.toDouble()).coerceIn(0.0, 1.0)
                    } else {
                        1.0
                    }

                    for (i in 0 until chunkSamples) {
                        val white = rng.nextDouble() * 2.0 - 1.0
                        b0 = 0.99765 * b0 + white * 0.0990460
                        b1 = 0.96300 * b1 + white * 0.2965164
                        b2 = 0.57000 * b2 + white * 1.0526913
                        val pink = (b0 + b1 + b2 + white * 0.1848) * 0.11

                        val sampleVal = when (type) {
                            WhiteNoiseType.PINK -> pink
                            WhiteNoiseType.RAIN -> {
                                lp = lp * 0.72 + white * 0.28
                                (pink * 0.65 + lp * 0.35) * 0.9
                            }
                            WhiteNoiseType.OCEAN -> {
                                val tSec = (sampleIndex + i).toDouble() / sampleRate
                                val waveEnv = 0.45 + 0.55 * (0.5 + 0.5 * sin(2.0 * PI * tSec / 9.0))
                                lp = lp * 0.85 + pink * 0.15
                                lp * waveEnv * 1.4
                            }
                        }

                        val scaled = (sampleVal * fadeGain * 12000.0).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        buffer[i] = scaled.toShort()
                    }
                    sampleIndex += chunkSamples
                    track.write(buffer, 0, chunkSamples)
                }
            } catch (_: Exception) {
                // ignore stop interruptions
            } finally {
                playing = false
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
                onFinished()
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        playing = false
        workerThread = null
    }
}
