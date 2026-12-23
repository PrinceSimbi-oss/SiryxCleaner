package com.simbi.siryxcleaner.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.simbi.siryxcleaner.MainActivity
import com.simbi.siryxcleaner.R

/** Notifie seulement si l'activité n'est plus visible; le texte de la réponse reste privé. */
object AgentReplyNotifier {
    private const val CHANNEL_ID = "siryxcleaner_agent_reply"

    fun notifyIfBackground(context: Context, reply: String) {
        if (MainActivity.isInForeground) return
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return

        val systemManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            systemManager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Réponses de l'agent", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val openApp = PendingIntent.getActivity(
            context,
            3701,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clean)
            .setContentTitle("L'agent SiryxCleaner a répondu")
            .setContentText("Ouvre SiryxCleaner pour lire sa réponse.")
            .setSubText(if (reply.isBlank()) "Tâche terminée" else "Réponse prête")
            .setStyle(NotificationCompat.BigTextStyle().bigText("L'agent a terminé sa tâche. Appuie pour lire sa réponse dans l'application."))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        try {
            manager.notify((System.currentTimeMillis() and 0x7fffffff).toInt(), notification)
        } catch (_: SecurityException) {
            // Permission notifications retirée depuis le dernier contrôle.
        }
    }
}
