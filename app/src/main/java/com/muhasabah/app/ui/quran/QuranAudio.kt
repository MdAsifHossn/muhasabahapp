package com.muhasabah.app.ui.quran

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.muhasabah.app.data.Ayah
import com.muhasabah.app.data.quran.QuranAudioCache

/**
 * Recitation player: one media item per ayah (each ayah keeps its own audio URL, like the
 * website), plays on through the surah/juz, repeats each ayah [repeat] times, and follows the
 * chosen speed.
 */
class AyahPlayer internal constructor(private val exo: ExoPlayer) {
    /** Index of the ayah being recited, or -1. */
    var playingIndex by mutableIntStateOf(-1)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var buffering by mutableStateOf(false)
        private set

    internal var onError: () -> Unit = {}

    private var urls: List<String> = emptyList()
    private var repeat = 1
    private var repeatCount = 0

    init {
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED) {
                    playingIndex = -1
                    isPlaying = false
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                when (reason) {
                    Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED -> Unit
                    Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT -> {
                        repeatCount++
                        if (repeatCount + 1 >= repeat) exo.repeatMode = Player.REPEAT_MODE_OFF
                    }
                    else -> {
                        repeatCount = 0
                        applyRepeatMode()
                        playingIndex = exo.currentMediaItemIndex
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isPlaying = false
                buffering = false
                onError()
            }
        })
    }

    private fun applyRepeatMode() {
        exo.repeatMode = if (repeatCount + 1 < repeat) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    fun setAyahs(ayahs: List<Ayah>) {
        val next = ayahs.map { it.audio }
        if (next == urls) return
        urls = next
        exo.stop()
        exo.setMediaItems(next.map { MediaItem.fromUri(it) })
        playingIndex = -1
    }

    fun setSpeed(speed: Float) = exo.setPlaybackSpeed(speed.coerceIn(0.5f, 2f))

    fun setRepeat(times: Int) {
        repeat = times.coerceAtLeast(1)
        if (playingIndex >= 0) applyRepeatMode()
    }

    fun playAt(index: Int) {
        if (index !in urls.indices) return
        repeatCount = 0
        applyRepeatMode()
        if (exo.playbackState == Player.STATE_IDLE || exo.playbackState == Player.STATE_ENDED) exo.prepare()
        exo.seekTo(index, 0)
        playingIndex = index
        exo.play()
    }

    /** Ayah button: pause if this ayah is playing, else play from it. */
    fun toggle(index: Int) {
        if (playingIndex == index) {
            if (exo.isPlaying) exo.pause() else resume()
        } else {
            playAt(index)
        }
    }

    fun resume() {
        if (playingIndex < 0) return
        if (exo.playbackState == Player.STATE_IDLE) exo.prepare()
        exo.play()
    }

    fun pause() = exo.pause()

    fun next() { if (playingIndex >= 0 && playingIndex + 1 < urls.size) playAt(playingIndex + 1) }
    fun previous() { if (playingIndex > 0) playAt(playingIndex - 1) }

    fun stop() {
        exo.stop()
        playingIndex = -1
        isPlaying = false
    }

    internal fun release() = exo.release()
}

/** Audio is read through [QuranAudioCache]: downloaded / once-played ayahs play without internet. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun rememberAyahPlayer(): AyahPlayer {
    val context = LocalContext.current
    val player = remember {
        val exo = ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(QuranAudioCache.dataSourceFactory(context)))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        AyahPlayer(exo)
    }
    val view = LocalView.current
    // Keep the screen on while reciting.
    DisposableEffect(player.isPlaying) {
        view.keepScreenOn = player.isPlaying
        onDispose { view.keepScreenOn = false }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    return player
}
