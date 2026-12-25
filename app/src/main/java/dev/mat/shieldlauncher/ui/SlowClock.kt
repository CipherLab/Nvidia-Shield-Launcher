package dev.mat.shieldlauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos

/**
 * One clock for home's endless slow movement (background drift, outline pulse). It ticks on every
 * second frame: Compose's own infinite animations redraw the whole screen 60 times a second, twice
 * the work for steps too small to see. Read it while drawing, not composing.
 */
object SlowClock {
    private var ms by mutableLongStateOf(0L)

    /** Eases 0 to 1 and back, over [periodMs] there and the same again back. */
    fun wave(periodMs: Int): Float = wave(ms, periodMs)

    /** Milliseconds, for anything else that moves. */
    fun now(): Long = ms

    internal fun wave(at: Long, periodMs: Int): Float =
        (0.5 - 0.5 * cos(PI * (at % (2L * periodMs)) / periodMs)).toFloat()

    /** Keeps the clock going while home is on screen. */
    @Composable
    fun Run() {
        val owner = LocalLifecycleOwner.current
        LaunchedEffect(owner) {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    withFrameMillis { ms = it }
                    delay(20) // past the next frame, in time for the one after
                }
            }
        }
    }
}
