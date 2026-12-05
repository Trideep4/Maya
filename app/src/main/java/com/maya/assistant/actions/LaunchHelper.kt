package com.maya.assistant.actions

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat

/** Tracks whether MAYA's own screen is visible (Android only lets a visible app start other apps freely). */
object AppState {
    @Volatile var foreground = false
}

object LaunchHelper {
    private const val CHANNEL = "maya_actions"
    private var nextId = 100

    /**
     * Starts the activity directly when allowed (MAYA on screen, or "display over other apps" granted).
     * Otherwise Android would silently block it, so a tap-to-open notification is posted instead.
     * Returns true if started directly, false if a notification was posted.
     */
    fun launch(context: Context, intent: Intent, label: String): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val direct = AppState.foreground || Settings.canDrawOverlays(context)
        if (direct) {
            try {
                context.startActivity(intent)
                return true
            } catch (e: Exception) { /* fall through to the notification */ }
        }
        postNotification(context, intent, label)
        return false
    }

    private fun postNotification(context: Context, intent: Intent, label: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "MAYA actions", NotificationManager.IMPORTANCE_HIGH))
        }
        val id = nextId++
        val pi = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_send)
            .setContentTitle("MAYA")
            .setContentText("$label kholne ke liye tap karein")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        nm.notify(id, n)
    }
}
