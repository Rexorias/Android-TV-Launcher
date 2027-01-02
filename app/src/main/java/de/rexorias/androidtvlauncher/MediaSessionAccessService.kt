package de.rexorias.androidtvlauncher

import android.service.notification.NotificationListenerService

/**
 * Marker component for Android's user-approved notification-listener access.
 * The launcher uses this component only as the authorization token for
 * MediaSessionManager.getActiveSessions(); notification contents are not read.
 */
class MediaSessionAccessService : NotificationListenerService()
