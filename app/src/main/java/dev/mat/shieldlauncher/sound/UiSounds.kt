package dev.mat.shieldlauncher.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import java.io.File

/**
 * Deck-style UI sounds: a soft tick when the cursor moves, a two-note chime on select.
 * Synthesised once into the cache folder and played through a SoundPool for low latency.
 */
object UiSounds {
    private var pool: SoundPool? = null
    private var move = 0
    private var select = 0
    private const val VOLUME = 0.35f

    /** When the remote's last key went down; focus changes count as moves only right after one. */
    @Volatile var lastKeyAt = 0L

    fun keyPressed() { lastKeyAt = SystemClock.uptimeMillis() }

    fun init(context: Context) {
        if (pool != null) return
        val p = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        ).build()
        fun load(name: String, notes: List<Tone.Note>, level: Double): Int {
            val f = File(context.cacheDir, "$name.wav")
            f.writeBytes(Tone.wav(Tone.synth(notes, level = level)))
            return p.load(f.path, 1)
        }
        move = load("move", listOf(Tone.Note(2100.0, 22)), 0.3)
        select = load("select", listOf(Tone.Note(880.0, 45), Tone.Note(1320.0, 90)), 0.4)
        pool = p
    }

    /** A tick, if the focus change came from the remote (not from home putting the cursor back). */
    fun moved() {
        if (SystemClock.uptimeMillis() - lastKeyAt < 400) pool?.play(move, VOLUME, VOLUME, 0, 0, 1f)
    }

    fun selected() { pool?.play(select, VOLUME, VOLUME, 1, 0, 1f) }
}
