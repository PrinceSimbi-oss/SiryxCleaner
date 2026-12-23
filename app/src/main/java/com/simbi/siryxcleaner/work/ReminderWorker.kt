package com.simbi.siryxcleaner.work

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.simbi.siryxcleaner.MainActivity
import com.simbi.siryxcleaner.R
import com.simbi.siryxcleaner.data.PhoneScanner
import kotlin.math.roundToInt

class ReminderWorker(private val ctx: Context, params: WorkerParameters) :
    CoroutineWorker(ctx, params) {

    @SuppressLint("MissingPermission")
    override suspend fun doWork(): Result {
        if (!ctx.getSharedPreferences("siryxcleaner", Context.MODE_PRIVATE).getBoolean("reminder", false)) {
            return Result.success()
        }
        // Rappels récurrents aux jours/heures choisis; WorkManager peut différer l'heure
        // exacte lorsque Android applique ses restrictions de batterie.
        ReminderScheduler.enqueueNext(ctx)
        val st = PhoneScanner.storage(ctx)
        if (st.total <= 0L || st.usedFraction < 0.80f) return Result.success()

        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return Result.success()

        val channelId = "siryxcleaner_reminder"
        val sys = ctx.getSystemService(NotificationManager::class.java)
        sys.createNotificationChannel(
            NotificationChannel(channelId, "Rappels de nettoyage", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pct = (st.usedFraction * 100).roundToInt()
        val n = NotificationCompat.Builder(ctx, channelId)
            .setSmallIcon(R.drawable.ic_stat_clean)
            .setContentTitle("Ton téléphone est plein à $pct %")
            .setContentText("Ouvre SiryxCleaner pour libérer de la place.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(1001, n)
        return Result.success()
    }
}
