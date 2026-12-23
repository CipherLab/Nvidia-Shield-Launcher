package dev.mat.shieldlauncher.media

import android.media.session.PlaybackState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackStatesTest {
    @Test fun changingTracksStillCountsAsPlaying() {
        listOf(
            PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING,
            PlaybackState.STATE_SKIPPING_TO_NEXT, PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
            PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM, PlaybackState.STATE_FAST_FORWARDING, PlaybackState.STATE_REWINDING,
        ).forEach { assertTrue("state $it", PlaybackStates.isActive(it)) }
    }

    @Test fun pausedStoppedAndNoneAreNot() {
        listOf(PlaybackState.STATE_PAUSED, PlaybackState.STATE_STOPPED, PlaybackState.STATE_NONE, PlaybackState.STATE_ERROR, null)
            .forEach { assertFalse("state $it", PlaybackStates.isActive(it)) }
    }
}
