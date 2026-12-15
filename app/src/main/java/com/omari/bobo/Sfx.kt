package com.omari.bobo

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

enum class Sound { BOING, GIGGLE, SQUEAK, THUD, WHEE, PURR, YAWN }

/** أصوات مولّدة برمجياً (لا حاجة لملفات صوت). */
object Sfx {
    private const val SR = 22050
    private var last = 0L

    private class Seg(
        val f0: Float,
        val f1: Float,
        val ms: Int,
        val vib: Float = 0f,
        val rate: Float = 8f,
        val vol: Float = 0.5f
    )

    fun play(s: Sound) {
        val now = System.currentTimeMillis()
        if (now - last < 90) return
        last = now
        val segs = when (s) {
            Sound.BOING -> listOf(Seg(200f, 620f, 280, 0.6f))
            Sound.GIGGLE -> listOf(
                Seg(520f, 760f, 90), Seg(0f, 0f, 40),
                Seg(560f, 800f, 90), Seg(0f, 0f, 40),
                Seg(600f, 860f, 110)
            )
            Sound.SQUEAK -> listOf(Seg(900f, 1400f, 110), Seg(1400f, 1000f, 90))
            Sound.THUD -> listOf(Seg(150f, 55f, 150, vol = 0.8f))
            Sound.WHEE -> listOf(Seg(400f, 1200f, 380, 0.3f))
            Sound.PURR -> listOf(Seg(120f, 105f, 650, 3f, 25f, 0.55f))
            Sound.YAWN -> listOf(Seg(500f, 250f, 600, 0.3f))
        }
        Thread {
            try {
                val total = segs.sumOf { it.ms * SR / 1000 }
                val data = ShortArray(total)
                var idx = 0
                for (g in segs) {
                    val n = g.ms * SR / 1000
                    var phase = 0.0
                    for (i in 0 until n) {
                        val t = i.toDouble() / n
                        var v = 0.0
                        if (g.f0 > 0f) {
                            val f = g.f0 + (g.f1 - g.f0) * t
                            phase += 2.0 * PI * f / SR
                            val mod = g.vib * sin(2.0 * PI * g.rate * i / SR)
                            val env = minOf(1.0, t * 20.0) * minOf(1.0, (1.0 - t) * 4.0)
                            v = sin(phase + mod) * env * g.vol
                        }
                        data[idx++] = (v * Short.MAX_VALUE).toInt().toShort()
                    }
                }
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
                            .setSampleRate(SR)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(data.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(data, 0, data.size)
                track.play()
                Thread.sleep(segs.sumOf { it.ms }.toLong() + 120)
                track.release()
            } catch (_: Throwable) {
            }
        }.start()
    }
}
