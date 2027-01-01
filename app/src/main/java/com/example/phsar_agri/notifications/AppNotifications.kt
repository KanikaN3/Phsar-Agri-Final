package com.example.phsar_agri.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Typeface
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.example.phsar_agri.MainActivity
import com.example.phsar_agri.R
import com.example.phsar_agri.data.repository.ChatRepository
import kotlinx.coroutines.withTimeoutOrNull

/** Builds and shows all notifications of the app. */
object AppNotifications {

    const val CHANNEL_CHAT = "chat_messages"
    const val CHANNEL_NEWS = "announcements"

    const val EXTRA_CHAT_ID = "open_chat_id"
    const val EXTRA_SCREEN = "screen"

    private const val GREEN = 0xFF1F5C3A.toInt()
    private const val LIGHT_GREEN = 0xFFE2EFDD.toInt()

    /** Channels must exist before we show anything (Android 8+). Safe to call many times. */
    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)

        val chat = NotificationChannel(
            CHANNEL_CHAT,
            "Chat messages",
            NotificationManager.IMPORTANCE_HIGH          // HIGH = pops up at the top of the screen
        ).apply { description = "New messages from farmers and buyers" }

        val news = NotificationChannel(
            CHANNEL_NEWS,
            "News from Phsar-Agri",
            NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "Market price updates and announcements" }

        manager.createNotificationChannel(chat)
        manager.createNotificationChannel(news)
    }

    /**
     * Messenger-style chat notification:
     * the sender's photo + name, with a small Phsar-Agri badge.
     */
    suspend fun showChatMessage(
        context: Context,
        chatId: String,
        senderId: String,
        senderName: String,
        senderPhotoUrl: String,
        text: String
    ) {
        val name = senderName.ifBlank { "Phsar-Agri" }
        val body = if (text == ChatRepository.PHOTO_MARKER) "📷 Photo" else text

        // 1) The sender's face: their Cloudinary photo, or the first letter of their name
        val photo = loadPhoto(context, senderPhotoUrl) ?: letterAvatar(name)
        val icon = IconCompat.createWithBitmap(circle(photo))

        // 2) The sender as a "Person" (this is what Messenger/Telegram use)
        val sender = Person.Builder()
            .setName(name)
            .setIcon(icon)
            .setKey(senderId.ifBlank { chatId })
            .build()
        val me = Person.Builder().setName("You").build()

        // 3) A conversation shortcut → Android shows it in the "Conversations" section
        val openChat = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(EXTRA_CHAT_ID, chatId)
        }
        val shortcut = ShortcutInfoCompat.Builder(context, chatId)
            .setShortLabel(name)
            .setIcon(icon)
            .setPerson(sender)
            .setLongLived(true)
            .setIntent(openChat)
            .build()
        ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)

        // 4) The message itself
        val style = NotificationCompat.MessagingStyle(me)
            .addMessage(body, System.currentTimeMillis(), sender)

        val notification = NotificationCompat.Builder(context, CHANNEL_CHAT)
            .setSmallIcon(R.drawable.ic_notification)    // small badge
            .setColor(GREEN)
            .setStyle(style)
            .setShortcutId(chatId)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)                          // disappears after tap
            .setContentIntent(openApp(context, chatId.hashCode()) { putExtra(EXTRA_CHAT_ID, chatId) })
            .build()

        // One notification per chat: a new message replaces the old one
        show(context, chatId.hashCode(), notification)
    }

    /** Push from Firebase console while the app is open, e.g. "Market prices updated!" */
    fun showAnnouncement(context: Context, title: String, body: String, screen: String?) {
        val id = System.currentTimeMillis().toInt()

        val notification = NotificationCompat.Builder(context, CHANNEL_NEWS)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(GREEN)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, id) { if (screen != null) putExtra(EXTRA_SCREEN, screen) })
            .build()

        show(context, id, notification)
    }

    /** I opened the chat → remove its notification. */
    fun cancelChat(context: Context, chatId: String) {
        NotificationManagerCompat.from(context).cancel(chatId.hashCode())
    }

    /** Logged out → remove all notifications and chat shortcuts. */
    fun cancelAll(context: Context) {
        NotificationManagerCompat.from(context).cancelAll()
        ShortcutManagerCompat.removeAllDynamicShortcuts(context)
    }

    /** Downloads the sender's photo (max 4 seconds). null = no photo or no internet. */
    private suspend fun loadPhoto(context: Context, url: String): Bitmap? {
        if (url.isBlank()) return null
        return try {
            withTimeoutOrNull(4000) {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(256)
                    .allowHardware(false)                 // notifications need a normal bitmap
                    .build()
                val result = context.imageLoader.execute(request)
                (result as? SuccessResult)?.image?.toBitmap()
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Green circle with the first letter of the name (same idea as UserAvatar in the app). */
    private fun letterAvatar(name: String): Bitmap {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LIGHT_GREEN }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, background)

        val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GREEN
            textSize = size * 0.45f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        val letter = name.trim().take(1).uppercase().ifBlank { "?" }
        val y = size / 2f - (letterPaint.descent() + letterPaint.ascent()) / 2f
        canvas.drawText(letter, size / 2f, y, letterPaint)
        return bitmap
    }

    /** Cuts a photo into a circle. */
    private fun circle(source: Bitmap): Bitmap {
        val size = minOf(source.width, source.height)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(
            source,
            (size - source.width) / 2f,
            (size - source.height) / 2f,
            paint
        )
        return output
    }

    /** Only show if the user allowed notifications. If they said no, do nothing (no crash). */
    private fun show(context: Context, id: Int, notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Permission was removed in Settings — just skip
        }
    }

    /** What happens on tap: open MainActivity (with some extra info). */
    private fun openApp(context: Context, requestCode: Int, extras: Intent.() -> Unit): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            extras()
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}