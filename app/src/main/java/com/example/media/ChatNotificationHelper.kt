package com.example.media

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object ChatNotificationBus {
    private val _openConversationIds = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val openConversationIds: SharedFlow<String> = _openConversationIds.asSharedFlow()

    fun emitOpenConversation(conversationId: String) {
        if (conversationId.isNotBlank()) {
            _openConversationIds.tryEmit(conversationId)
        }
    }
}

class ChatNotificationHelper(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        ensureChannel()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_CHAT_MESSAGES,
                "Direct & Group Messages",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Real-time notifications for unread AM Studio messages"
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showUnreadMessageNotification(
        conversationId: String,
        senderName: String,
        messagePreview: String,
        unreadCount: Int,
    ) {
        if (!hasNotificationPermission()) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_CHAT_CONVERSATION_ID, conversationId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            ("chat_$conversationId").hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val contentTitle = if (unreadCount > 1) {
            "$senderName ($unreadCount unread)"
        } else {
            senderName
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_CHAT_MESSAGES)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(contentTitle)
            .setContentText(messagePreview)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationIdFor(conversationId), notification)
        }
    }

    fun dismissConversationNotification(conversationId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationIdFor(conversationId))
        }
    }

    private fun notificationIdFor(conversationId: String): Int =
        12000 + (conversationId.hashCode() and 0x0FFF)

    companion object {
        const val CHANNEL_CHAT_MESSAGES = "am_studio_chat_messages"
        const val EXTRA_CHAT_CONVERSATION_ID = "am_chat_conversation_id"
    }
}
