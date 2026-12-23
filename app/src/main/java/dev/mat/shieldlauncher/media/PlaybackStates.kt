package dev.mat.shieldlauncher.media

import android.media.session.PlaybackState

object PlaybackStates {
    /**
     * Playing, or on the way between tracks (buffering, skipping, seeking). Apps like Spotify
     * pass through these on "next", and treating them as stopped made now playing blink out.
     */
    fun isActive(state: Int?): Boolean = when (state) {
        PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING,
        PlaybackState.STATE_SKIPPING_TO_NEXT, PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
        PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM, PlaybackState.STATE_FAST_FORWARDING,
        PlaybackState.STATE_REWINDING -> true
        else -> false
    }
}
