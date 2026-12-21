package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.example.MainActivity
import com.example.R

/**
 * Foreground overlay service that captures top-edge downward swipes anywhere on the device
 * (when Overlay permission is granted) and screen-wake events to show aOS Control Center
 * or Lock Cover.
 */
class GlobalEdgeOverlayService : Service() {

  private var windowManager: WindowManager? = null
  private var leftEdgeView: View? = null
  private var rightEdgeView: View? = null

  private val screenWakeReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == Intent.ACTION_SCREEN_ON) {
          openAosOverlay(OVERLAY_LOCK)
        }
      }
    }

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
    startForeground(NOTIF_ID, buildNotification())
    attachEdgeStrips()
    runCatching {
      registerReceiver(screenWakeReceiver, IntentFilter(Intent.ACTION_SCREEN_ON))
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (!Settings.canDrawOverlays(this)) {
      stopSelf()
      return START_NOT_STICKY
    }
    if (leftEdgeView == null || rightEdgeView == null) {
      attachEdgeStrips()
    }
    return START_STICKY
  }

  override fun onDestroy() {
    super.onDestroy()
    runCatching { unregisterReceiver(screenWakeReceiver) }
    detachEdgeStrips()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun attachEdgeStrips() {
    if (!Settings.canDrawOverlays(this)) return
    val wm = getSystemService(WINDOW_SERVICE) as? WindowManager ?: return
    windowManager = wm
    detachEdgeStrips()

    val screenW = resources.displayMetrics.widthPixels
    val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
    val statusBarPx = if (resId > 0) resources.getDimensionPixelSize(resId) else 0
    val stripHeight =
      maxOf(
        statusBarPx + (6 * resources.displayMetrics.density).toInt(),
        (36 * resources.displayMetrics.density).toInt(),
      )
    val leftW = (screenW * 0.55f).toInt()
    val rightW = screenW - leftW

    leftEdgeView = createEdgeStripView(OVERLAY_LOCK)
    rightEdgeView = createEdgeStripView(OVERLAY_CONTROL)

    val overlayType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
      }

    val flags =
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

    val leftParams =
      WindowManager.LayoutParams(leftW, stripHeight, overlayType, flags, PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP or Gravity.START
        x = 0
        y = 0
      }

    val rightParams =
      WindowManager.LayoutParams(rightW, stripHeight, overlayType, flags, PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP or Gravity.END
        x = 0
        y = 0
      }

    runCatching { wm.addView(leftEdgeView, leftParams) }
    runCatching { wm.addView(rightEdgeView, rightParams) }
  }

  private fun detachEdgeStrips() {
    val wm = windowManager ?: return
    leftEdgeView?.let { runCatching { wm.removeViewImmediate(it) } }
    rightEdgeView?.let { runCatching { wm.removeViewImmediate(it) } }
    leftEdgeView = null
    rightEdgeView = null
  }

  private fun createEdgeStripView(targetOverlay: String): View {
    return View(this).apply {
      var startY = 0f
      var triggered = false
      setOnTouchListener { _, event ->
        when (event.actionMasked) {
          MotionEvent.ACTION_DOWN -> {
            startY = event.rawY
            triggered = false
            true
          }
          MotionEvent.ACTION_MOVE -> {
            if (!triggered && (event.rawY - startY) > 22f) {
              triggered = true
              dismissSystemShadeLegacy()
              openAosOverlay(targetOverlay)
            }
            true
          }
          MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> true
          else -> false
        }
      }
    }
  }

  private fun dismissSystemShadeLegacy() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
      @Suppress("DEPRECATION")
      runCatching { sendBroadcast(Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)) }
    }
  }

  private fun openAosOverlay(mode: String) {
    val launch =
      Intent(this, MainActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
        )
        putExtra(EXTRA_OPEN_OVERLAY, mode)
      }
    runCatching { startActivity(launch) }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nm = getSystemService(NotificationManager::class.java) ?: return
      val ch =
        NotificationChannel(
          CHANNEL_ID,
          "aOS Edge Gesture Overlay",
          NotificationManager.IMPORTANCE_MIN,
        ).apply {
          setShowBadge(false)
        }
      nm.createNotificationChannel(ch)
    }
  }

  private fun buildNotification(): Notification {
    val tapIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val builder =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Notification.Builder(this, CHANNEL_ID)
      } else {
        @Suppress("DEPRECATION")
        Notification.Builder(this)
      }
    return builder
      .setContentTitle(getString(R.string.app_name))
      .setContentText("Top-edge Control Center and Lock Cover active")
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentIntent(tapIntent)
      .setOngoing(true)
      .build()
  }

  companion object {
    const val CHANNEL_ID = "aos_edge_overlay"
    const val NOTIF_ID = 7701
    const val EXTRA_OPEN_OVERLAY = "aos_extra_open_overlay"
    const val OVERLAY_CONTROL = "control"
    const val OVERLAY_LOCK = "lock"

    fun startIfPermitted(context: Context) {
      if (!Settings.canDrawOverlays(context)) return
      val intent = Intent(context, GlobalEdgeOverlayService::class.java)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching { context.startForegroundService(intent) }
      } else {
        runCatching { context.startService(intent) }
      }
    }

    fun stop(context: Context) {
      runCatching { context.stopService(Intent(context, GlobalEdgeOverlayService::class.java)) }
    }
  }
}
