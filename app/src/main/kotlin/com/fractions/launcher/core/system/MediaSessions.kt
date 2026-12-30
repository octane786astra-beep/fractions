package com.fractions.launcher.core.system

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.fractions.launcher.core.data.apps.AppCatalog
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** What one media app is playing. Times are milliseconds. */
@Immutable
data class MediaPlayer(
    val id: String,
    val packageName: String,
    val title: String,
    val artist: String,
    val album: String,
    val artwork: ImageBitmap?,
    val playing: Boolean,
    /** 0 when the app does not tell, for example for live radio. */
    val duration: Long,
    /** Position at [positionTime], a value of SystemClock.elapsedRealtime. */
    val position: Long,
    val positionTime: Long,
    val speed: Float,
    val canSeek: Boolean,
) {
    fun positionAt(elapsedRealtime: Long): Long {
        val now = if (playing) position + ((elapsedRealtime - positionTime) * speed).toLong() else position
        return if (duration > 0) now.coerceIn(0, duration) else now.coerceAtLeast(0)
    }
}

/** The media apps that are active now. Android only tells apps that have notification access. */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class MediaSessions @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val catalog: AppCatalog,
    permissions: Permissions,
) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val listener = ComponentName(context, FractionsNotificationListener::class.java)
    private val controllers = ConcurrentHashMap<String, MediaController>()

    /** The app that played last stays first while everything is paused, so that Play resumes it. */
    @Volatile private var lastPlaying: String? = null

    /** Null while notification access is missing. The app that plays comes first. */
    val players: Flow<List<MediaPlayer>?> = permissions.granted
        .map { AppPermission.NOTIFICATION_ACCESS in it }
        .distinctUntilChanged()
        .flatMapLatest { granted -> if (granted) sessions() else flowOf(null) }

    private fun sessions(): Flow<List<MediaPlayer>?> = callbackFlow<List<MediaPlayer>?> {
        // Covers arrive as large bitmaps, so all of this stays off the main thread.
        val thread = HandlerThread("media-sessions").apply { start() }
        val handler = Handler(thread.looper)
        // Keeps Android's order, in which the most relevant session comes first.
        val callbacks = LinkedHashMap<MediaController, Session>()

        fun publish() {
            val players = callbacks.values.mapNotNull(::read)
            players.firstOrNull { it.playing }?.let { lastPlaying = it.id }
            trySend(players.sortedWith(compareByDescending<MediaPlayer> { it.playing }.thenByDescending { it.id == lastPlaying }))
        }

        fun replace(active: List<MediaController>) {
            callbacks.forEach { (controller, session) -> controller.unregisterCallback(session) }
            callbacks.clear()
            controllers.clear()
            active.forEach { controller ->
                val callback = object : Session(controller) {
                    override fun onMetadataChanged(metadata: MediaMetadata?) {
                        take(metadata)
                        publish()
                    }
                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        this.state = state
                        publish()
                    }
                    override fun onSessionDestroyed() {
                        controller.unregisterCallback(this)
                        callbacks -= controller
                        controllers -= idOf(controller)
                        publish()
                    }
                }
                callbacks[controller] = callback
                controllers[idOf(controller)] = controller
                // First listen, then read, so that no change in between is lost.
                controller.registerCallback(callback, handler)
                callback.state = controller.playbackState
                callback.take(controller.metadata)
            }
            publish()
        }

        val onChange = MediaSessionManager.OnActiveSessionsChangedListener { replace(it.orEmpty()) }
        handler.post {
            try {
                manager.addOnActiveSessionsChangedListener(onChange, listener, handler)
                replace(manager.getActiveSessions(listener))
            } catch (e: SecurityException) {
                // Access was taken away a moment ago.
                trySend(null)
            }
        }
        awaitClose {
            handler.post {
                manager.removeOnActiveSessionsChangedListener(onChange)
                callbacks.forEach { (controller, session) -> controller.unregisterCallback(session) }
                thread.quitSafely()
            }
        }
    }.conflate()

    private fun idOf(controller: MediaController) = "${controller.packageName}:${controller.sessionToken.hashCode()}"

    /** What one app last told. Some report their state every second, and reading the cover each time would be a waste. */
    private abstract inner class Session(val controller: MediaController) : MediaController.Callback() {
        var state: PlaybackState? = null
        var metadata: MediaMetadata? = null
            private set
        var cover: ImageBitmap? = null
            private set

        fun take(new: MediaMetadata?) {
            metadata = new
            cover = COVER_KEYS.firstNotNullOfOrNull { new?.getBitmap(it) }?.fitted()?.asImageBitmap()
        }
    }

    /** Null for sessions without any content, which apps often keep open in the background. */
    private fun read(session: Session): MediaPlayer? {
        val controller = session.controller
        val metadata = session.metadata ?: return null
        val state = session.state
        val title = metadata.text(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: metadata.text(MediaMetadata.METADATA_KEY_TITLE) ?: return null
        val actions = state?.actions ?: 0L
        return MediaPlayer(
            id = idOf(controller),
            packageName = controller.packageName,
            title = title,
            artist = (metadata.text(MediaMetadata.METADATA_KEY_ARTIST) ?: metadata.text(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: metadata.text(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)).orEmpty(),
            album = metadata.text(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
            artwork = session.cover,
            playing = state?.state == PlaybackState.STATE_PLAYING || state?.state == PlaybackState.STATE_BUFFERING,
            duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0),
            position = (state?.position ?: 0L).coerceAtLeast(0L),
            positionTime = state?.lastPositionUpdateTime?.takeIf { it > 0 } ?: SystemClock.elapsedRealtime(),
            speed = state?.playbackSpeed ?: 1f,
            canSeek = actions and PlaybackState.ACTION_SEEK_TO != 0L,
        )
    }

    private fun MediaMetadata.text(key: String): String? = getText(key)?.toString()?.trim()?.ifEmpty { null }

    private fun Bitmap.fitted(): Bitmap =
        if (width <= COVER_PX && height <= COVER_PX) this
        else Bitmap.createScaledBitmap(this, COVER_PX, (COVER_PX * height / width).coerceAtLeast(1), true)

    fun playPause(player: MediaPlayer) = control(player) { if (player.playing) pause() else play() }
    fun next(player: MediaPlayer) = control(player) { skipToNext() }
    fun previous(player: MediaPlayer) = control(player) { skipToPrevious() }
    fun seekTo(player: MediaPlayer, position: Long) = control(player) { seekTo(position) }

    private fun control(player: MediaPlayer, action: MediaController.TransportControls.() -> Unit) {
        controllers[player.id]?.transportControls?.action()
    }

    /** Opens the app at what it is playing, or at its start when it offers no such link. */
    fun open(player: MediaPlayer) {
        val link = controllers[player.id]?.sessionActivity
        if (link != null && send(link)) return
        catalog.apps.value?.firstOrNull { it.packageName == player.packageName }?.let { catalog.launch(it.key) }
    }

    private fun send(link: PendingIntent): Boolean = try {
        // From Android 14 on, the sender must say that its own visible window may open the activity.
        val options = if (Build.VERSION.SDK_INT >= 34) {
            @Suppress("DEPRECATION")
            ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle()
        } else {
            null
        }
        link.send(context, 0, null, null, null, null, options)
        true
    } catch (e: PendingIntent.CanceledException) {
        false
    }

    private companion object {
        const val COVER_PX = 512
        val COVER_KEYS = listOf(MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON)
    }
}
