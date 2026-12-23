package it.polimi.webeep.feature.fileviewer.presentation.components

import android.app.Application
import android.media.AudioManager
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import java.io.File
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class MediaPlayerTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val audioManager = shadowOf(context.getSystemService(AudioManager::class.java))
    private val player: ExoPlayer = buildMediaPlayer(context, OkHttpClient()).apply {
        setMediaItem(MediaItem.fromUri(Uri.fromFile(File(context.cacheDir, "lesson.mp4"))))
    }

    @After
    fun tearDown() = player.release()

    @Test
    fun `a playing file takes the audio focus`() {
        player.playWhenReady = true
        player.prepare()

        assertNotNull(waitForFocusRequest())
        assertEquals(C.USAGE_MEDIA, player.audioAttributes.usage)
    }

    @Test
    fun `a file that does not play leaves the audio to others`() {
        player.playWhenReady = false
        player.prepare()
        repeat(POLLS / 10) { settle() }

        assertNull(audioManager.lastAudioFocusRequest)
    }

    @Test
    fun `another app that starts playing stops the file for good`() {
        player.playWhenReady = true
        player.prepare()
        val request = checkNotNull(waitForFocusRequest())

        request.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
        repeat(POLLS) { if (player.playWhenReady) settle() }

        assertFalse(player.playWhenReady)
    }

    @Test
    fun `a call interrupts the file but leaves it meant to play`() {
        player.playWhenReady = true
        player.prepare()
        val request = checkNotNull(waitForFocusRequest())

        request.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        repeat(POLLS) { if (player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE) settle() }

        assertEquals(Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS, player.playbackSuppressionReason)
        assertTrue(player.playWhenReady)
        assertFalse(player.wasPaused())
    }

    private fun waitForFocusRequest() = generateSequence(0) { it + 1 }.take(POLLS).firstNotNullOfOrNull {
        settle()
        audioManager.lastAudioFocusRequest
    }

    // The player works on a thread of its own.
    private fun settle() {
        ShadowLooper.idleMainLooper()
        Thread.sleep(POLL_MILLIS)
    }

    private companion object {
        const val POLLS = 200
        const val POLL_MILLIS = 10L
    }
}
