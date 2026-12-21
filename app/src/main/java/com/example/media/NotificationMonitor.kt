package com.example.media

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.AosNotification
import com.example.model.AosNotificationAction
import com.example.model.CallActionRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Process-wide live notification store fed by [AosMediaListenerService].
 *
 * Exposes active notifications, dedicated call controls (Answer / Hang up), and the active
 * floating heads-up banner state to both [com.example.MainActivity] and
 * [com.example.service.AosShadeService].
 */
object NotificationMonitor {

  private const val HEADS_UP_TIMEOUT_MS = 5000L

  private val main = Handler(Looper.getMainLooper())

  private val _notifications = MutableStateFlow<List<AosNotification>>(emptyList())
  val notifications: StateFlow<List<AosNotification>> = _notifications.asStateFlow()

  private val _activeHeadsUp = MutableStateFlow<AosNotification?>(null)
  val activeHeadsUp: StateFlow<AosNotification?> = _activeHeadsUp.asStateFlow()

  private val _isConnected = MutableStateFlow(false)
  val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

  private var serviceRef: NotificationListenerService? = null
  private var appContext: Context? = null
  private val iconCache = ConcurrentHashMap<String, ImageBitmap>()
  private val labelCache = ConcurrentHashMap<String, String>()
  private val dismissedCallKeys = mutableSetOf<String>()
  private val suppressedKeys = mutableSetOf<String>()
  private var headsUpDismissRunnable: Runnable? = null

  fun onServiceConnected(service: NotificationListenerService) {
    serviceRef = service
    appContext = service.applicationContext
    _isConnected.value = true
    syncAllFromService()
  }

  fun onServiceDisconnected(service: NotificationListenerService) {
    if (serviceRef === service) {
      serviceRef = null
      _isConnected.value = false
      clearHeadsUpTimer()
      _activeHeadsUp.value = null
      _notifications.value = emptyList()
      dismissedCallKeys.clear()
      suppressedKeys.clear()
    }
  }

  fun refreshFromServiceIfConnected() {
    if (serviceRef != null) {
      syncAllFromService()
    }
  }

  fun onNotificationPosted(
    service: NotificationListenerService,
    sbn: StatusBarNotification?,
  ) {
    if (sbn == null) return
    serviceRef = service
    val ctx = service.applicationContext.also { appContext = it }
    if (sbn.packageName == ctx.packageName) return
    if (isGroupSummary(sbn.notification)) return

    val alreadyKnown = _notifications.value.any { it.key == sbn.key }
    val item = extractFromNotification(
      context = ctx,
      packageName = sbn.packageName,
      key = sbn.key,
      postTimeMillis = sbn.postTime,
      isOngoing = sbn.isOngoing,
      isClearable = sbn.isClearable,
      notification = sbn.notification,
    ) ?: return

    val previous = _notifications.value.firstOrNull { it.key == item.key }
    if (suppressedKeys.contains(item.key)) {
      val contentChanged = previous == null || previous.title != item.title || previous.text != item.text
      if (!contentChanged) return
      suppressedKeys.remove(item.key)
    }

    val updated = (_notifications.value.filterNot { it.key == item.key } + item)
      .sortedWith(compareByDescending<AosNotification> { it.isCall }.thenByDescending { it.postTimeMillis })
    _notifications.value = updated

    val onlyAlertOnce = (sbn.notification.flags and Notification.FLAG_ONLY_ALERT_ONCE) != 0
    val shouldSuppressUpdate = alreadyKnown && onlyAlertOnce

    if (item.isCall) {
      if (_activeHeadsUp.value?.key == item.key) {
        clearHeadsUpTimer()
        _activeHeadsUp.value = item
      } else if (!dismissedCallKeys.contains(item.key)) {
        clearHeadsUpTimer()
        _activeHeadsUp.value = item
      }
    } else if (!shouldSuppressUpdate && !item.isOngoing && shouldShowHeadsUp(service, sbn)) {
      showTimedHeadsUp(item)
    }
  }

  fun onNotificationRemoved(
    service: NotificationListenerService,
    sbn: StatusBarNotification?,
  ) {
    if (sbn == null) return
    serviceRef = service
    val key = sbn.key
    dismissedCallKeys.remove(key)
    suppressedKeys.remove(key)
    _notifications.value = _notifications.value.filterNot { it.key == key }
    if (_activeHeadsUp.value?.key == key) {
      clearHeadsUpTimer()
      _activeHeadsUp.value = null
    }
  }

  fun dismissNotification(key: String) {
    val item = _notifications.value.firstOrNull { it.key == key }
    if (item != null && item.isCall) {
      dismissedCallKeys.add(key)
    }
    if (_activeHeadsUp.value?.key == key) {
      clearHeadsUpTimer()
      _activeHeadsUp.value = null
    }
    if (item == null || !item.isCall) {
      _notifications.value = _notifications.value.filterNot { it.key == key }
      if (item == null || item.isClearable) {
        runCatching { serviceRef?.cancelNotification(key) }
      } else {
        suppressedKeys.add(key)
      }
    }
  }

  fun clearAll() {
    val remaining = _notifications.value.filter { !it.isClearable || it.isCall }
    val toCancel = _notifications.value.filter { it.isClearable && !it.isCall }
    _notifications.value = remaining
    if (_activeHeadsUp.value?.let { it.isClearable && !it.isCall } == true) {
      clearHeadsUpTimer()
      _activeHeadsUp.value = null
    }
    val srv = serviceRef ?: return
    toCancel.forEach { item ->
      runCatching { srv.cancelNotification(item.key) }
    }
  }

  fun dismissHeadsUp() {
    val current = _activeHeadsUp.value
    if (current?.isCall == true) {
      dismissedCallKeys.add(current.key)
    }
    clearHeadsUpTimer()
    _activeHeadsUp.value = null
  }

  fun openNotification(context: Context, item: AosNotification): Boolean {
    val sent = sendPendingIntent(context, item.contentIntent)
    if (!sent) {
      // Fall back to launching the source app if there is no content intent.
      val launch = context.packageManager.getLaunchIntentForPackage(item.packageName)
      if (launch != null) {
        launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(launch) }
      }
    }
    if (_activeHeadsUp.value?.key == item.key) {
      clearHeadsUpTimer()
      _activeHeadsUp.value = null
    }
    if (item.isClearable && !item.isCall) {
      dismissNotification(item.key)
    }
    return sent
  }

  fun triggerAction(
    context: Context,
    item: AosNotification,
    action: AosNotificationAction,
  ): Boolean {
    val sent = sendPendingIntent(context, action.actionIntent)
    if (_activeHeadsUp.value?.key == item.key) {
      clearHeadsUpTimer()
      _activeHeadsUp.value = null
    }
    if (action.role == CallActionRole.HANG_UP) {
      dismissedCallKeys.add(item.key)
    } else if (item.isClearable && !item.isCall) {
      dismissNotification(item.key)
    }
    return sent
  }

  private fun syncAllFromService() {
    val srv = serviceRef ?: return
    val ctx = appContext ?: srv.applicationContext
    val raw = runCatching { srv.activeNotifications }.getOrNull() ?: return
    val items =
      raw
        .asSequence()
        .filter { it.packageName != ctx.packageName }
        .filter { !suppressedKeys.contains(it.key) }
        .filterNot { isGroupSummary(it.notification) }
        .mapNotNull { sbn ->
          extractFromNotification(
            context = ctx,
            packageName = sbn.packageName,
            key = sbn.key,
            postTimeMillis = sbn.postTime,
            isOngoing = sbn.isOngoing,
            isClearable = sbn.isClearable,
            notification = sbn.notification,
          )
        }
        .sortedWith(compareByDescending<AosNotification> { it.isCall }.thenByDescending { it.postTimeMillis })
        .toList()
    _notifications.value = items
  }

  private fun showTimedHeadsUp(item: AosNotification) {
    clearHeadsUpTimer()
    _activeHeadsUp.value = item
    val r = Runnable {
      if (_activeHeadsUp.value?.key == item.key) {
        _activeHeadsUp.value = null
      }
    }
    headsUpDismissRunnable = r
    main.postDelayed(r, HEADS_UP_TIMEOUT_MS)
  }

  private fun clearHeadsUpTimer() {
    headsUpDismissRunnable?.let { main.removeCallbacks(it) }
    headsUpDismissRunnable = null
  }

  private fun shouldShowHeadsUp(
    service: NotificationListenerService,
    sbn: StatusBarNotification,
  ): Boolean {
    val ranking = NotificationListenerService.Ranking()
    val hasRanking = runCatching {
      service.currentRanking?.getRanking(sbn.key, ranking) == true
    }.getOrDefault(false)
    if (hasRanking) {
      if (ranking.importance < NotificationManager.IMPORTANCE_DEFAULT) return false
    } else if (sbn.notification.priority < Notification.PRIORITY_DEFAULT) {
      return false
    }
    return true
  }

  private fun isGroupSummary(notification: Notification): Boolean =
    (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0

  internal fun extractFromNotification(
    context: Context,
    packageName: String,
    key: String,
    postTimeMillis: Long,
    isOngoing: Boolean,
    isClearable: Boolean,
    notification: Notification,
  ): AosNotification? {
    val appName = resolveAppName(context, packageName)
    val extras = notification.extras

    val rawTitle =
      extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        ?: extras?.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    val rawText =
      extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        ?: extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        ?: extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        ?: ""

    val callStyleClass =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Notification.CallStyle::class.java.name else ""
    val hasCallExtras =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && extras != null) {
        extras.getString(Notification.EXTRA_TEMPLATE) == callStyleClass ||
          extras.containsKey(Notification.EXTRA_ANSWER_INTENT) ||
          extras.containsKey(Notification.EXTRA_DECLINE_INTENT) ||
          extras.containsKey(Notification.EXTRA_HANG_UP_INTENT) ||
          extras.containsKey(Notification.EXTRA_CALL_PERSON)
      } else {
        false
      }
    val isCall = notification.category == Notification.CATEGORY_CALL || hasCallExtras

    if (rawTitle == null && rawText.isEmpty() && !isCall) return null

    val actions = extractActions(notification, extras, isCall)
    return AosNotification(
      key = key,
      packageName = packageName,
      appName = appName,
      appIcon = resolveAppIcon(context, packageName),
      title = rawTitle ?: appName,
      text = rawText,
      postTimeMillis = postTimeMillis,
      isOngoing = isOngoing,
      isClearable = isClearable,
      isCall = isCall,
      contentIntent = notification.contentIntent,
      actions = actions,
    )
  }

  private fun extractActions(
    notification: Notification,
    extras: Bundle?,
    isCall: Boolean,
  ): List<AosNotificationAction> {
    val result = mutableListOf<AosNotificationAction>()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && extras != null) {
      val answerIntent = getPendingIntentExtra(extras, Notification.EXTRA_ANSWER_INTENT)
      val declineIntent = getPendingIntentExtra(extras, Notification.EXTRA_DECLINE_INTENT)
      val hangUpIntent = getPendingIntentExtra(extras, Notification.EXTRA_HANG_UP_INTENT)
      if (answerIntent != null) {
        result += AosNotificationAction(
          title = "Answer",
          actionIntent = answerIntent,
          role = CallActionRole.ANSWER,
        )
      }
      val endIntent = declineIntent ?: hangUpIntent
      if (endIntent != null) {
        result += AosNotificationAction(
          title = "Hang up",
          actionIntent = endIntent,
          role = CallActionRole.HANG_UP,
        )
      }
    }

    notification.actions.orEmpty().forEach { act ->
      val title = act.title?.toString()?.trim().orEmpty()
      if (title.isEmpty() || act.actionIntent == null) return@forEach
      val role = classifyActionRole(title, isCall)
      if (role == CallActionRole.ANSWER && result.any { it.role == CallActionRole.ANSWER }) {
        return@forEach
      }
      if (role == CallActionRole.HANG_UP && result.any { it.role == CallActionRole.HANG_UP }) {
        return@forEach
      }
      val label =
        when (role) {
          CallActionRole.ANSWER -> "Answer"
          CallActionRole.HANG_UP -> "Hang up"
          CallActionRole.OTHER -> title
        }
      result += AosNotificationAction(
        title = label,
        actionIntent = act.actionIntent,
        role = role,
      )
    }

    return result
      .sortedBy {
        when (it.role) {
          CallActionRole.ANSWER -> 0
          CallActionRole.HANG_UP -> 1
          CallActionRole.OTHER -> 2
        }
      }
      .take(3)
  }

  private fun classifyActionRole(title: String, isCall: Boolean): CallActionRole {
    val lower = title.lowercase()
    if (lower.contains("answer") || lower.contains("accept") || lower.contains("pick up")) {
      return CallActionRole.ANSWER
    }
    if (
      lower.contains("hang up") ||
        lower.contains("hangup") ||
        lower.contains("decline") ||
        lower.contains("reject") ||
        lower.contains("end call") ||
        lower.contains("disconnect") ||
        (isCall && (lower == "end" || lower == "dismiss"))
    ) {
      return CallActionRole.HANG_UP
    }
    return CallActionRole.OTHER
  }

  @Suppress("DEPRECATION")
  private fun getPendingIntentExtra(extras: Bundle, key: String): PendingIntent? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      extras.getParcelable(key, PendingIntent::class.java)
    } else {
      extras.getParcelable(key)
    }

  private fun sendPendingIntent(context: Context, pi: PendingIntent?): Boolean {
    if (pi == null) return false
    return runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val opts = ActivityOptions.makeBasic()
          .setPendingIntentBackgroundActivityStartMode(
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
          )
        pi.send(context, 0, null, null, null, null, opts.toBundle())
      } else {
        pi.send()
      }
    }.isSuccess
  }

  private fun resolveAppName(context: Context, pkg: String): String {
    labelCache[pkg]?.let { return it }
    val label =
      runCatching {
        val pm = context.packageManager
        val info = pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
        pm.getApplicationLabel(info).toString()
      }.recoverCatching {
        @Suppress("DEPRECATION")
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
      }.getOrDefault(pkg)
    labelCache[pkg] = label
    return label
  }

  private fun resolveAppIcon(context: Context, pkg: String): ImageBitmap? {
    iconCache[pkg]?.let { return it }
    val bmp =
      runCatching {
        val drawable = context.packageManager.getApplicationIcon(pkg)
        drawableToBitmap(drawable)?.asImageBitmap()
      }.getOrNull()
    if (bmp != null) {
      iconCache[pkg] = bmp
    }
    return bmp
  }

  private fun drawableToBitmap(drawable: Drawable): Bitmap? {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
      return drawable.bitmap
    }
    val width = drawable.intrinsicWidth.coerceAtLeast(1).coerceAtMost(128)
    val height = drawable.intrinsicHeight.coerceAtLeast(1).coerceAtMost(128)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, width, height)
    drawable.draw(canvas)
    return bitmap
  }
}
