package com.example.phsar_agri

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.phsar_agri.navigation.AppNavHost
import com.example.phsar_agri.notifications.ChatNotifier
import com.example.phsar_agri.ui.theme.PhsarAgriTheme

class MainActivity : AppCompatActivity() {

    // Asks "Allow Phsar-Agri to send notifications?" (Android 13+).
    // If the user says no, the app still works — we just don't show notifications.
    private val askNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind the status bar, with DARK icons (our background is light).
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        // Start watching chats for new messages (only starts once)
        ChatNotifier.start(this)

        // Ask only on a fresh start, not when the screen is recreated (e.g. language change)
        if (savedInstanceState == null) askForNotificationsIfNeeded()

        setContent {
            PhsarAgriTheme {
                AppNavHost()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ChatNotifier.appVisible = true
    }

    override fun onPause() {
        ChatNotifier.appVisible = false
        super.onPause()
    }

    private fun askForNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            askNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}