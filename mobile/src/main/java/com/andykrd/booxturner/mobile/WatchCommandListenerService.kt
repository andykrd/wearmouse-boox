package com.andykrd.booxturner.mobile

import android.util.Log
import com.andykrd.booxturner.shared.MediaProtocol
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

/**
 * Receives Wear OS Data Layer commands from Galaxy Watch 7 and executes them
 * against the phone's active MediaSession / AudioManager.
 */
class WatchCommandListenerService : WearableListenerService() {

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != MediaProtocol.PATH_MEDIA_COMMAND) {
            super.onMessageReceived(messageEvent)
            return
        }

        val command = MediaProtocol.decodeCommand(messageEvent.data)
        if (command == null) {
            Log.w(TAG, "Ignoring unrecognized command payload on ${messageEvent.path}")
            return
        }

        Log.d(TAG, "Received watch command=$command from node=${messageEvent.sourceNodeId}")
        MediaBridgeRepository.executeCommand(applicationContext, command)
    }

    companion object {
        private const val TAG = "WatchCmdListener"
    }
}
