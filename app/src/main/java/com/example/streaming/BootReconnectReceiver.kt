package com.example.streaming

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

/**
 * Restores an active auto-reconnect CCTV camera link automatically when the phone powers
 * back on (BOOT_COMPLETED / QUICKBOOT_POWERON / MY_PACKAGE_REPLACED).
 *
 * On Android 7–13 (and devices permitting background camera FGS), starts CameraStreamService
 * immediately so it reconnects the instant internet becomes available.
 * On Android 14+ where OS security restricts starting camera FGS directly from boot,
 * posts a clean one-tap resume prompt and LensLink auto-reconnects immediately on open.
 */
class BootReconnectReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }

        val saved = BroadcastSessionStore.get(context) ?: return
        if (!saved.autoReconnect) return

        val hasCamera = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCamera) return

        val signedIn = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
        if (!signedIn) return

        val started = CameraStreamService.start(
            context = context,
            sessionId = saved.sessionId,
            deviceName = saved.deviceName,
        )

        if (!started) {
            Log.i(TAG, "OS blocked boot FGS camera start; posting tap-to-resume prompt.")
            postResumeNotification(context, saved.sessionId)
        }
    }

    private fun postResumeNotification(context: Context, sessionId: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            manager.getNotificationChannel(RESUME_CHANNEL_ID) == null
        ) {
            val channel = NotificationChannel(
                RESUME_CHANNEL_ID,
                "CCTV Reconnect",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Tap to resume your CCTV camera link after phone restart"
            }
            manager.createNotificationChannel(channel)
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(CameraStreamService.EXTRA_AUTO_RESUME_SESSION_ID, sessionId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            4106,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, RESUME_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("Tap to reconnect CCTV link $sessionId")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching { manager.notify(RESUME_NOTIFICATION_ID, notification) }
    }

    companion object {
        private const val TAG = "BootReconnectReceiver"
        private const val RESUME_CHANNEL_ID = "lenslink_boot_resume"
        private const val RESUME_NOTIFICATION_ID = 4106
    }
}
