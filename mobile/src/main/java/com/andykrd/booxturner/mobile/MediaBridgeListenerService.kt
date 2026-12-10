package com.andykrd.booxturner.mobile

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/**
 * NotificationListenerService that observes active phone MediaSessions and mirrors
 * live metadata, playback state, and volume to [MediaBridgeRepository] and Watch 7.
 */
class MediaBridgeListenerService : NotificationListenerService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaSessionManager: MediaSessionManager? = null
    private var listenerComponent: ComponentName? = null
    private var observedController: MediaController? = null
    private var sessionsRegistered: Boolean = false

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            attachBestController(controllers.orEmpty())
        }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            MediaBridgeRepository.updateFromController(applicationContext, observedController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            MediaBridgeRepository.updateFromController(applicationContext, observedController)
        }

        override fun onAudioInfoChanged(info: MediaController.PlaybackInfo) {
            MediaBridgeRepository.updateFromController(applicationContext, observedController)
        }

        override fun onSessionDestroyed() {
            detachObservedController()
            queryAndAttachActiveSessions()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "MediaBridgeListenerService connected")
        instance = this
        listenerComponent = ComponentName(this, MediaBridgeListenerService::class.java)
        mediaSessionManager = getSystemService(MediaSessionManager::class.java)

        MediaBridgeRepository.setServiceConnected(true, applicationContext)

        registerSessionsListener()
        queryAndAttachActiveSessions()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        val controller = observedController ?: return
        if (pkg == controller.packageName && MediaBridgeRepository.needsAlbumArt()) {
            MediaBridgeRepository.updateFromController(applicationContext, controller)
        }
    }

    override fun onListenerDisconnected() {
        Log.d(TAG, "MediaBridgeListenerService disconnected")
        cleanupSessions()
        if (instance === this) {
            instance = null
        }
        MediaBridgeRepository.setServiceConnected(false, applicationContext)
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        cleanupSessions()
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    private fun registerSessionsListener() {
        val manager = mediaSessionManager ?: return
        val component = listenerComponent ?: return
        if (sessionsRegistered) return

        runCatching {
            manager.addOnActiveSessionsChangedListener(
                sessionsChangedListener,
                component,
                mainHandler
            )
            sessionsRegistered = true
        }.onFailure { err ->
            Log.w(TAG, "Unable to register OnActiveSessionsChangedListener", err)
        }
    }

    private fun queryAndAttachActiveSessions(): MediaController? {
        val manager = mediaSessionManager ?: return null
        val component = listenerComponent ?: return null

        val controllers = runCatching {
            manager.getActiveSessions(component)
        }.onFailure { err ->
            Log.w(TAG, "Unable to query active media sessions", err)
        }.getOrDefault(emptyList())

        return attachBestController(controllers)
    }

    @Synchronized
    private fun attachBestController(controllers: List<MediaController>): MediaController? {
        val preferred = MediaBridgeRepository.selectPreferredController(controllers)
        if (preferred?.sessionToken != observedController?.sessionToken) {
            detachObservedController()
            observedController = preferred
            preferred?.let { controller ->
                runCatching {
                    controller.registerCallback(controllerCallback, mainHandler)
                }.onFailure { err ->
                    Log.w(TAG, "Failed to register MediaController callback", err)
                }
            }
        }
        MediaBridgeRepository.updateFromController(applicationContext, preferred)
        return preferred
    }

    private fun detachObservedController() {
        observedController?.let { controller ->
            runCatching {
                controller.unregisterCallback(controllerCallback)
            }
        }
        observedController = null
    }

    private fun cleanupSessions() {
        if (sessionsRegistered) {
            runCatching {
                mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
            }
            sessionsRegistered = false
        }
        detachObservedController()
    }

    companion object {
        private const val TAG = "MediaBridgeListener"

        @Volatile
        private var instance: MediaBridgeListenerService? = null

        fun refreshActiveSessionNow() {
            val service = instance ?: return
            if (Looper.myLooper() == Looper.getMainLooper()) {
                service.queryAndAttachActiveSessions()
            } else {
                service.mainHandler.post { service.queryAndAttachActiveSessions() }
            }
        }

        /**
         * Synchronously refreshes active MediaSessions from any thread (e.g. WearableListenerService
         * Binder thread) so incoming watch media commands never race against an async mainHandler post.
         */
        fun refreshActiveSessionSync(): MediaController? {
            val service = instance ?: return null
            return service.queryAndAttachActiveSessions()
        }

        /**
         * Reads the crisp media notification LargeIcon (album cover) directly from active
         * notifications when a player like Spotify omits inline MediaMetadata bitmaps.
         */
        fun extractNotificationLargeIcon(context: Context, packageName: String): Bitmap? {
            val service = instance ?: return null
            return runCatching {
                val active = service.activeNotifications ?: return null
                for (sbn in active) {
                    if (sbn.packageName != packageName) continue
                    val icon = sbn.notification?.getLargeIcon() ?: continue
                    val drawable = icon.loadDrawable(context) ?: continue
                    val bmp = MediaBridgeRepository.drawableToBitmap(drawable)
                    if (bmp != null && bmp.width >= 64 && bmp.height >= 64) {
                        return bmp
                    }
                }
                null
            }.getOrNull()
        }

        fun isNotificationAccessEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = ComponentName(context, MediaBridgeListenerService::class.java)
            return enabled.split(':').any { entry ->
                val cn = ComponentName.unflattenFromString(entry)
                cn != null &&
                    cn.packageName == target.packageName &&
                    cn.className == target.className
            }
        }
    }
}
