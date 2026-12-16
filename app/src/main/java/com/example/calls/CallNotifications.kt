package com.example.calls

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface CallNotificationAction {
    data class AcceptCall(val callId: String) : CallNotificationAction
    data class RejectCall(val callId: String) : CallNotificationAction
    data class EndCall(val callId: String) : CallNotificationAction
    data class OpenCall(val callId: String) : CallNotificationAction
}

object CallNotificationBus {
    private val _actions = MutableSharedFlow<CallNotificationAction>(extraBufferCapacity = 8)
    val actions: SharedFlow<CallNotificationAction> = _actions.asSharedFlow()

    fun emit(action: CallNotificationAction) {
        _actions.tryEmit(action)
    }
}

class CallNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val actionType = intent.getStringExtra(EXTRA_ACTION_TYPE) ?: return
        val callId = intent.getStringExtra(EXTRA_CALL_ID) ?: return
        val helper = CallNotificationHelper(context.applicationContext)

        when (actionType) {
            ACTION_ACCEPT -> {
                helper.dismissCallNotification(callId)
                CallNotificationBus.emit(CallNotificationAction.AcceptCall(callId))
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_CALL_ID, callId)
                    putExtra(EXTRA_ACTION_TYPE, ACTION_ACCEPT)
                }
                context.startActivity(openIntent)
            }
            ACTION_REJECT -> {
                helper.dismissCallNotification(callId)
                CallNotificationBus.emit(CallNotificationAction.RejectCall(callId))
            }
            ACTION_END -> {
                helper.dismissCallNotification(callId)
                CallNotificationBus.emit(CallNotificationAction.EndCall(callId))
            }
        }
    }

    companion object {
        const val EXTRA_ACTION_TYPE = "am_call_action"
        const val EXTRA_CALL_ID = "am_call_id"
        const val ACTION_ACCEPT = "ACCEPT"
        const val ACTION_REJECT = "REJECT"
        const val ACTION_END = "END"
    }
}

class CallNotificationHelper(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        ensureChannels()
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val incomingChannel = NotificationChannel(
                CHANNEL_INCOMING_CALLS,
                "Incoming Voice & Video Calls",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts for incoming 1-to-1 encrypted calls in AM Studio"
                enableVibration(true)
                setSound(
                    ringtoneUri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            val ongoingChannel = NotificationChannel(
                CHANNEL_ONGOING_CALLS,
                "Ongoing Calls",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Persistent controls during active AM Studio calls"
                setSound(null, null)
            }

            notificationManager.createNotificationChannel(incomingChannel)
            notificationManager.createNotificationChannel(ongoingChannel)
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

    fun showIncomingCallNotification(
        callId: String,
        callerName: String,
        callerHandle: String,
        isVideo: Boolean,
    ) {
        if (!hasNotificationPermission()) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(CallNotificationActionReceiver.EXTRA_CALL_ID, callId)
        }
        val openPending = PendingIntent.getActivity(
            context,
            callId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val acceptPending = PendingIntent.getBroadcast(
            context,
            (callId + "_accept").hashCode(),
            Intent(context, CallNotificationActionReceiver::class.java).apply {
                putExtra(CallNotificationActionReceiver.EXTRA_ACTION_TYPE, CallNotificationActionReceiver.ACTION_ACCEPT)
                putExtra(CallNotificationActionReceiver.EXTRA_CALL_ID, callId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val rejectPending = PendingIntent.getBroadcast(
            context,
            (callId + "_reject").hashCode(),
            Intent(context, CallNotificationActionReceiver::class.java).apply {
                putExtra(CallNotificationActionReceiver.EXTRA_ACTION_TYPE, CallNotificationActionReceiver.ACTION_REJECT)
                putExtra(CallNotificationActionReceiver.EXTRA_CALL_ID, callId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val callTypeLabel = if (isVideo) "Incoming encrypted video call" else "Incoming encrypted voice call"
        val notification = NotificationCompat.Builder(context, CHANNEL_INCOMING_CALLS)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(callerName)
            .setContentText("$callTypeLabel • $callerHandle")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openPending)
            .addAction(0, "Reject", rejectPending)
            .addAction(0, "Accept", acceptPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationIdFor(callId), notification)
        }
    }

    fun showOngoingCallNotification(
        callId: String,
        peerName: String,
        isVideo: Boolean,
    ) {
        if (!hasNotificationPermission()) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(CallNotificationActionReceiver.EXTRA_CALL_ID, callId)
        }
        val openPending = PendingIntent.getActivity(
            context,
            callId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val endPending = PendingIntent.getBroadcast(
            context,
            (callId + "_end").hashCode(),
            Intent(context, CallNotificationActionReceiver::class.java).apply {
                putExtra(CallNotificationActionReceiver.EXTRA_ACTION_TYPE, CallNotificationActionReceiver.ACTION_END)
                putExtra(CallNotificationActionReceiver.EXTRA_CALL_ID, callId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val label = if (isVideo) "AM Studio Video Call" else "AM Studio Voice Call"
        val notification = NotificationCompat.Builder(context, CHANNEL_ONGOING_CALLS)
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentTitle(peerName)
            .setContentText("$label • WebRTC DTLS-SRTP")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openPending)
            .addAction(0, "End Call", endPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationIdFor(callId), notification)
        }
    }

    fun dismissCallNotification(callId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationIdFor(callId))
        }
    }

    private fun notificationIdFor(callId: String): Int = 9000 + (callId.hashCode() and 0x0FFF)

    companion object {
        const val CHANNEL_INCOMING_CALLS = "am_studio_incoming_calls"
        const val CHANNEL_ONGOING_CALLS = "am_studio_active_calls"
    }
}
