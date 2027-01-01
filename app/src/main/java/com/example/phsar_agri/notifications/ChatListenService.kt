package com.example.phsar_agri.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.phsar_agri.R

/**
 * Keeps the app awake in the background so ChatNotifier can still hear new messages.
 * Android freezes normal background apps after a few seconds, but not an app with a foreground service.
 * It shows one small, silent notification: "Waiting for new messages".
 */
class ChatListenService : Service() {

    override fun onCreate() {
        super.onCreate()
        ChatNotifier.start(this)   // in case Android restarted the app only for this service
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel(this)

        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Phsar-Agri")
            .setContentText("Waiting for new messages")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .build()

        val type = if (Build.VERSION.SDK_INT >= 34) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)

        return START_STICKY   // if Android stops it, start it again
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "chat_listener"
        private const val NOTIFICATION_ID = 7

        private fun createChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL,
                "Background chat check",
                NotificationManager.IMPORTANCE_MIN          // quiet: no sound, no pop-up
            ).apply { description = "Keeps chat notifications working in the background" }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        /** Start it (only works while the app is on screen). */
        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, ChatListenService::class.java)
                )
            } catch (e: Exception) {
                // Not allowed right now: chat notifications still work while the app is open
            }
        }

        /** Stop it (when the user logs out). */
        fun stop(context: Context) {
            context.stopService(Intent(context, ChatListenService::class.java))
        }
    }
}