package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.calls.CallNotificationAction
import com.example.calls.CallNotificationActionReceiver
import com.example.calls.CallNotificationBus
import com.example.data.supabase.AuthDeepLinkBus
import com.example.media.ChatNotificationBus
import com.example.media.ChatNotificationHelper
import com.example.ui.AMStudioApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        handleCallNotificationIntent(intent)
        handleChatNotificationIntent(intent)
        handleAuthDeepLinkIntent(intent)
        setContent {
            AMStudioApp()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCallNotificationIntent(intent)
        handleChatNotificationIntent(intent)
        handleAuthDeepLinkIntent(intent)
    }

    private fun handleAuthDeepLinkIntent(intent: Intent?) {
        val dataString = intent?.dataString ?: return
        if (dataString.startsWith("amstudio://auth-callback", ignoreCase = true)) {
            AuthDeepLinkBus.emit(dataString)
        }
    }

    private fun handleChatNotificationIntent(intent: Intent?) {
        val convId = intent?.getStringExtra(ChatNotificationHelper.EXTRA_CHAT_CONVERSATION_ID) ?: return
        ChatNotificationBus.emitOpenConversation(convId)
    }

    private fun handleCallNotificationIntent(intent: Intent?) {
        val callId = intent?.getStringExtra(CallNotificationActionReceiver.EXTRA_CALL_ID) ?: return
        when (intent.getStringExtra(CallNotificationActionReceiver.EXTRA_ACTION_TYPE)) {
            CallNotificationActionReceiver.ACTION_ACCEPT -> {
                CallNotificationBus.emit(CallNotificationAction.AcceptCall(callId))
            }
            CallNotificationActionReceiver.ACTION_REJECT -> {
                CallNotificationBus.emit(CallNotificationAction.RejectCall(callId))
            }
            CallNotificationActionReceiver.ACTION_END -> {
                CallNotificationBus.emit(CallNotificationAction.EndCall(callId))
            }
            else -> {
                CallNotificationBus.emit(CallNotificationAction.OpenCall(callId))
            }
        }
    }
}
