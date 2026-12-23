package dev.mat.shieldlauncher.sound

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Tiny synthesised UI sounds, so the app ships no audio files. */
object Tone {
    data class Note(val hz: Double, val ms: Int)

    /** 16-bit mono samples: each note a sine with a quick attack and an exponential fade. */
    fun synth(notes: List<Note>, rate: Int = 44_100, level: Double = 0.5): ShortArray {
        val out = ArrayList<Short>()
        for (n in notes) {
            val count = rate * n.ms / 1000
            val attack = (rate * 0.002).toInt().coerceAtLeast(1)
            for (i in 0 until count) {
                val env = minOf(1.0, i / attack.toDouble()) * exp(-5.0 * i / count)
                out += (sin(2 * PI * n.hz * i / rate) * env * level * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return out.toShortArray()
    }

    /** A plain PCM .wav file. */
    fun wav(samples: ShortArray, rate: Int = 44_100): ByteArray {
        val data = samples.size * 2
        return ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + data); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(1)
            putInt(rate); putInt(rate * 2); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(data)
            samples.forEach { putShort(it) }
        }.array()
    }
}
