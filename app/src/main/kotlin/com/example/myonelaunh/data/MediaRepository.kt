package com.example.myonelaunh.data

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import com.example.myonelaunh.service.LauncherNotificationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaState(
    val hasSession: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false
)

class MediaRepository(private val context: Context) {

    private val _state = MutableStateFlow(MediaState())
    val state: StateFlow<MediaState> = _state.asStateFlow()

    private var controller: MediaController? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        attach(controllers)
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publish()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publish()
        }

        override fun onSessionDestroyed() {
            controller = null
            _state.value = MediaState()
        }
    }

    private fun manager(): MediaSessionManager? =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

    fun start() {
        runCatching {
            val m = manager() ?: return
            val cn = ComponentName(context, LauncherNotificationListener::class.java)
            m.addOnActiveSessionsChangedListener(sessionsListener, cn)
            attach(m.getActiveSessions(cn))
        }
    }

    fun stop() {
        runCatching {
            val m = manager()
            val cn = ComponentName(context, LauncherNotificationListener::class.java)
            m?.removeOnActiveSessionsChangedListener(sessionsListener)
        }
        controller?.unregisterCallback(controllerCallback)
        controller = null
    }

    private fun attach(controllers: List<MediaController>?) {
        controller?.unregisterCallback(controllerCallback)
        controller = controllers?.firstOrNull { c ->
            val st = c.playbackState?.state
            st == PlaybackState.STATE_PLAYING ||
                st == PlaybackState.STATE_PAUSED ||
                st == PlaybackState.STATE_BUFFERING
        } ?: controllers?.firstOrNull()
        controller?.registerCallback(controllerCallback)
        publish()
    }

    private fun publish() {
        val c = controller
        if (c == null) {
            _state.value = MediaState()
            return
        }
        val md = c.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        _state.value = MediaState(
            hasSession = true,
            title = title.ifBlank { "Медиа" },
            artist = artist,
            isPlaying = playing
        )
    }

    fun togglePlayPause() {
        runCatching {
            val c = controller ?: return
            if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
                c.transportControls.pause()
            } else {
                c.transportControls.play()
            }
        }
    }

    fun next() {
        runCatching { controller?.transportControls?.skipToNext() }
    }
}