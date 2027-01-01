package com.example.phsar_agri.notifications

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage


class PhsarMessagingService : FirebaseMessagingService() {

    /** Firebase gave this phone a new token. */
    override fun onNewToken(token: String) {
        Log.d(PushTokens.TAG, token)
        PushTokens.save(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: "Phsar-Agri"
        val body = message.notification?.body ?: message.data["body"] ?: return
        val screen = message.data["screen"]            // optional, e.g. "market"

        AppNotifications.createChannels(this)
        AppNotifications.showAnnouncement(this, title, body, screen)
    }
}

/** Gets the FCM token, prints it to Logcat and saves it in users/{uid}. */
object PushTokens {
    const val TAG = "FCM_TOKEN"

    fun saveCurrentToken() {
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                Log.d(TAG, token)
                save(token)
            }
            .addOnFailureListener { Log.w(TAG, "Could not get token: ${it.message}") }
    }

    fun save(token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return   // guest → nothing to save
        FirebaseFirestore.getInstance().collection("users").document(uid)
            .update("fcmToken", token)
            .addOnFailureListener { Log.w(TAG, "Could not save token: ${it.message}") }
    }
}