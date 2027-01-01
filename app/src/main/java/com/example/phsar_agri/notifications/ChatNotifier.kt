package com.example.phsar_agri.notifications

import android.content.Context
import com.example.phsar_agri.data.repository.ChatRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Watches my chats in real time. When someone sends me a new message,
 * it shows a notification (unless I'm already reading that chat).
 * ChatListenService keeps the app awake, so this also works in the background.
 */
object ChatNotifier {

    /** The chat I'm reading right now (set by ChatRepository.observeMessages). */
    @Volatile var openChatId: String? = null

    /** true while MainActivity is on screen. */
    @Volatile var appVisible: Boolean = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var started = false

    /** Call once from MainActivity (or the service). Calling it again does nothing. */
    fun start(context: Context) {
        if (started) return
        started = true

        val appContext = context.applicationContext
        AppNotifications.createChannels(appContext)
        PushTokens.saveCurrentToken()                // print the FCM token to Logcat

        // Restart watching every time someone logs in or out
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            job?.cancel()
            val me = auth.currentUser?.uid
            if (me == null) {
                AppNotifications.cancelAll(appContext)
                ChatListenService.stop(appContext)          // logged out → stop the background service
                return@addAuthStateListener
            }
            PushTokens.saveCurrentToken()
            ChatListenService.start(appContext)             // logged in → keep the app awake
            job = scope.launch { watchChats(appContext, me) }
        }
    }

    private suspend fun watchChats(context: Context, me: String) {
        val lastUnread = mutableMapOf<String, Int>()   // chatId -> unread number last time
        var firstLoad = true

        ChatRepository().observeMyChats()
            .catch { /* not verified / no permission → just don't notify */ }
            .collect { chats ->
                for (chat in chats) {
                    val unread = chat.myUnread(me)
                    val before = lastUnread[chat.chatId] ?: 0
                    lastUnread[chat.chatId] = unread

                    // First load = old messages → no notification for those
                    if (firstLoad) continue

                    val newMessage = unread > before && chat.lastSenderId != me
                    val readingIt = appVisible && openChatId == chat.chatId

                    if (newMessage && !readingIt) {
                        AppNotifications.showChatMessage(
                            context = context,
                            chatId = chat.chatId,
                            senderId = chat.otherUserId(me),
                            senderName = chat.otherName(me),
                            senderPhotoUrl = chat.otherPhoto(me),
                            text = chat.lastMessage
                        )
                    }
                    if (unread == 0) AppNotifications.cancelChat(context, chat.chatId)
                }
                firstLoad = false
            }
    }
}