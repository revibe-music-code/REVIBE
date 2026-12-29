/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.control

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** FCM's only job here is to carry the message ReVibe Control already published. */
@AndroidEntryPoint
class RevibeMessagingService : FirebaseMessagingService() {
    @Inject lateinit var repository: ControlRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (!repository.enabledNow()) {
            Log.i(TAG, "FCM token issued while ReVibe Control is off; not registering it")
            return
        }
        Log.i(TAG, "FCM token issued")
        scope.launch {
            runCatching { repository.registerDevice(token) }
                .onFailure { Log.w(TAG, "Could not register the FCM token", it) }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        // A display-only payload is accepted too; data keys still win over its title and body.
        val data = ControlModels.fcmData(message.data, message.notification?.title, message.notification?.body)
        val item = ControlModels.parsePush(data) ?: run {
            Log.w(TAG, "Ignoring an FCM message without a valid title")
            return
        }
        // The inbox is independent of the notification switch: a person who opted out can still read
        // what arrived. A storage failure must not take the messaging service down.
        val stored = runCatching { repository.receivedPush(item) }
        if (stored.isFailure) {
            Log.w(TAG, "Could not store the message", stored.exceptionOrNull())
            return
        }
        scope.launch {
            if (!repository.enabled.first()) return@launch
            runCatching { ControlNotifier.show(applicationContext, item) }
                .onFailure { Log.w(TAG, "Could not post the message", it) }
        }
    }

    private companion object {
        const val TAG = "RevibeMessagingService"
    }
}
