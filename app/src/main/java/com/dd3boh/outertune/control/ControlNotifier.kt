/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.control

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.dd3boh.outertune.MainActivity
import com.dd3boh.outertune.R
import com.dd3boh.outertune.control.ControlModels.Notification

/** Posts ReVibe Control messages on their own channel, with their own id. */
object ControlNotifier {
    const val EXTRA_OPEN_CONTROL = "com.dd3boh.outertune.OPEN_CONTROL"
    private const val CHANNEL_ID = "revibe_control"
    private const val NOTIFICATION_TAG = "revibe_control"
    private const val TAG = "ControlNotifier"

    fun show(context: Context, item: Notification): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Log.i(TAG, "No notification permission, message kept in the inbox only")
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.revibe_control_channel),
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ),
                )
            }
        }
        val open = android.app.PendingIntent.getActivity(
            context,
            ControlPolicy.notificationId(item.localKey),
            Intent(context, MainActivity::class.java).apply { putExtra(EXTRA_OPEN_CONTROL, true) },
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // Each message owns its id and tag. A second announcement never replaces the first one,
        // and a duplicate is already removed from the inbox before it gets here.
        NotificationManagerCompat.from(context).notify(
            NOTIFICATION_TAG,
            ControlPolicy.notificationId(item.localKey),
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.small_icon)
                .setContentTitle(item.title)
                .setContentText(item.message)
                .setStyle(item.message?.let { NotificationCompat.BigTextStyle().bigText(it) })
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
        return true
    }
}
