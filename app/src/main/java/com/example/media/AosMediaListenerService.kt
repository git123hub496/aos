package com.example.media

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Feeds both [MediaMonitor] (active media sessions) and [NotificationMonitor] (live notifications,
 * call controls, and heads-up banners) using Android's Notification Access grant.
 */
class AosMediaListenerService : NotificationListenerService() {

  override fun onListenerConnected() {
    super.onListenerConnected()
    NotificationMonitor.onServiceConnected(this)
    MediaMonitor.start(applicationContext)
  }

  override fun onListenerDisconnected() {
    NotificationMonitor.onServiceDisconnected(this)
    super.onListenerDisconnected()
  }

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    NotificationMonitor.onNotificationPosted(this, sbn)
  }

  override fun onNotificationRemoved(sbn: StatusBarNotification?) {
    NotificationMonitor.onNotificationRemoved(this, sbn)
  }
}
