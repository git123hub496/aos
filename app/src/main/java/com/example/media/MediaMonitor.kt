package com.example.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class NowPlaying(
  val title: String,
  val artist: String,
  val appPackage: String,
  val isPlaying: Boolean,
)

/**
 * Process-wide view of "what is playing right now".
 *
 * Needs Notification access for [AosMediaListenerService]. Without it [nowPlaying] stays null and
 * [hasAccess] is false, so the UI can say "Nothing is playing right now" and offer to enable it.
 */
object MediaMonitor {

  private val main = Handler(Looper.getMainLooper())
  private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
  val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying.asStateFlow()

  private val _hasAccess = MutableStateFlow(false)
  val hasAccess: StateFlow<Boolean> = _hasAccess.asStateFlow()

  private var appContext: Context? = null
  private var manager: MediaSessionManager? = null
  private var listenerComponent: ComponentName? = null
  private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
  private var activeController: MediaController? = null
  private var controllerCallback: MediaController.Callback? = null

  fun isAccessGranted(context: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

  fun buildAccessSettingsIntent(): Intent =
    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  /** Safe to call repeatedly (e.g. on every resume): it re-checks access and re-binds. */
  fun start(context: Context) {
    val ctx = context.applicationContext
    appContext = ctx
    val granted = isAccessGranted(ctx)
    _hasAccess.value = granted
    if (!granted) {
      detach()
      _nowPlaying.value = null
      return
    }
    if (sessionsListener != null) {
      refresh()
      return
    }
    val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
    val component = ComponentName(ctx, AosMediaListenerService::class.java)
    manager = msm
    listenerComponent = component
    val listener =
      MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        onSessions(controllers.orEmpty())
      }
    sessionsListener = listener
    try {
      msm.addOnActiveSessionsChangedListener(listener, component, main)
      onSessions(msm.getActiveSessions(component))
    } catch (_: SecurityException) {
      sessionsListener = null
      _hasAccess.value = false
      _nowPlaying.value = null
    }
  }

  private fun refresh() {
    val msm = manager ?: return
    val component = listenerComponent ?: return
    try {
      onSessions(msm.getActiveSessions(component))
    } catch (_: SecurityException) {
      detach()
      _hasAccess.value = false
      _nowPlaying.value = null
    }
  }

  private fun detach() {
    val msm = manager
    val l = sessionsListener
    if (msm != null && l != null) runCatching { msm.removeOnActiveSessionsChangedListener(l) }
    sessionsListener = null
    unbindController()
  }

  private fun unbindController() {
    val cb = controllerCallback
    if (cb != null) runCatching { activeController?.unregisterCallback(cb) }
    controllerCallback = null
    activeController = null
  }

  private fun onSessions(controllers: List<MediaController>) {
    // Prefer something that is actually playing, otherwise the most recent session.
    val best =
      controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        ?: controllers.firstOrNull { it.metadata != null }
        ?: controllers.firstOrNull()

    if (best?.sessionToken != activeController?.sessionToken) {
      unbindController()
      if (best != null) {
        val cb =
          object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) = publish(best)
            override fun onPlaybackStateChanged(state: PlaybackState?) = publish(best)
            override fun onSessionDestroyed() = refresh()
          }
        controllerCallback = cb
        activeController = best
        runCatching { best.registerCallback(cb, main) }
      }
    }
    publish(best)
  }

  private fun publish(controller: MediaController?) {
    if (controller == null) {
      _nowPlaying.value = null
      return
    }
    val md = controller.metadata
    val title =
      md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?.takeIf { it.isNotBlank() }
        ?: md?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
    val artist =
      md?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
        ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.takeIf { it.isNotBlank() }
        ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?.takeIf { it.isNotBlank() }
        ?: ""
    val state = controller.playbackState?.state
    val playing =
      state == PlaybackState.STATE_PLAYING ||
        state == PlaybackState.STATE_BUFFERING ||
        state == PlaybackState.STATE_CONNECTING

    // A paused session with no metadata is not "something playing"; treat it as nothing.
    if (title == null && !playing) {
      _nowPlaying.value = null
      return
    }
    _nowPlaying.value =
      NowPlaying(
        title = title ?: appLabel(controller.packageName),
        artist = artist.ifBlank { if (title != null) appLabel(controller.packageName) else "" },
        appPackage = controller.packageName,
        isPlaying = playing,
      )
  }

  private fun appLabel(pkg: String): String {
    val ctx = appContext ?: return pkg
    return runCatching {
      val pm = ctx.packageManager
      pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)
  }

  // ---- Transport ----

  fun playPause(fallback: () -> Unit) {
    val c = activeController
    val tc = c?.transportControls
    if (c == null || tc == null) return fallback()
    if (c.playbackState?.state == PlaybackState.STATE_PLAYING) tc.pause() else tc.play()
  }

  fun next(fallback: () -> Unit) {
    activeController?.transportControls?.skipToNext() ?: fallback()
  }

  fun previous(fallback: () -> Unit) {
    activeController?.transportControls?.skipToPrevious() ?: fallback()
  }
}
