package com.sparklog.app.reminder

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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sparklog.app.MainActivity
import com.sparklog.app.R
import com.sparklog.app.data.local.SettingsStore
import com.sparklog.app.data.local.SparkDatabase
import com.sparklog.app.data.model.ExplorationStatus
import com.sparklog.app.domain.AnalyticsEngine
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val WORK_NAME = "sparklog_gentle_reminder"

    fun sync(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(12, TimeUnit.HOURS)
            .build()
        wm.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsStore(applicationContext).getSettings()
        if (!settings.reminderEnabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val details = SparkDatabase.getInstance(applicationContext).sparkDao().getAllWithDetails()
        if (details.isEmpty()) return Result.success()

        val snapshot = AnalyticsEngine.compute(
            details = details,
            staleDaysThreshold = settings.staleDaysThreshold
        )
        val staleActive = snapshot.staleAlerts.filter { it.status == ExplorationStatus.ACTIVE }
        val isSunday = LocalDate.now().dayOfWeek == DayOfWeek.SUNDAY

        val (title, body) = when {
            staleActive.isNotEmpty() -> {
                val top = staleActive.first()
                "拾趣 · 轻提醒" to "「${top.title}」已静置 ${top.idleDays} 天，今天花 10 分钟迈出一小步，或决定体面沉淀它？"
            }
            settings.weeklyReviewReminder && isSunday -> {
                "拾趣 · 周末探索回顾" to "目前有 ${snapshot.funnel.activeCount} 项行动中、${snapshot.funnel.sparkCount} 条灵感等待点亮，适合做一次轻松复盘。"
            }
            else -> return Result.success()
        }

        postNotification(title, body)
        return Result.success()
    }

    private fun postNotification(title: String, body: String) {
        val channelId = "sparklog_gentle_reminders"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            channelId,
            "温和探索提醒",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "纯本地定期提醒：积灰行动项轻提醒与周末灵感回顾"
        }
        manager.createNotificationChannel(channel)

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(2026, notification)
        }
    }
}
