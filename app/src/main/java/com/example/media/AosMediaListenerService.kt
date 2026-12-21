package com.example.media

import android.service.notification.NotificationListenerService

/**
 * Intentionally empty. Android only lets an app read other apps' media sessions
 * (title / artist / transport controls) if it holds "Notification access", which is granted
 * to a [NotificationListenerService]. [MediaMonitor] uses this component as its credential.
 */
class AosMediaListenerService : NotificationListenerService()
