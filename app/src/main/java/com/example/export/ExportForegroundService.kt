package com.example.export

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.viewmodel.ExportUiState
import kotlin.math.roundToInt

/**
 * Foreground service keeping Zuvio Cut video/audio exports running reliably
 * in the background when the user switches to another app or locks the screen.
 */
class ExportForegroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var notificationManager: NotificationManager? = null
    private var lastNotifTimeMs: Long = 0L
    private var lastNotifPercent: Int = -1
    private var lastNotifTitle: String = ""

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_EXPORT -> {
                ExportRepository.cancelExport(applicationContext)
                releaseWakeLock()
                stopForegroundSafely(removeNotification = true)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_EXPORT -> {
                val spec = ExportRepository.consumePendingSpec()
                if (spec == null) {
                    if (!ExportRepository.isExporting) {
                        stopForegroundSafely(removeNotification = true)
                        stopSelf()
                    }
                    return START_NOT_STICKY
                }

                lastNotifTimeMs = 0L
                lastNotifPercent = -1
                lastNotifTitle = ""

                val initialNotification = buildProgressNotification(
                    title = "Zuvio Cut Export",
                    message = "Starting ${spec.config.summarySubtitle}...",
                    progressPercent = 1
                )
                startForegroundWithType(initialNotification)
                acquireWakeLock()

                ExportRepository.launchExportExecution(
                    appContext = applicationContext,
                    spec = spec,
                    onProgressUpdate = { progress, title, message ->
                        val pct = (progress * 100f).roundToInt().coerceIn(0, 100)
                        val now = SystemClock.elapsedRealtime()
                        if (pct != lastNotifPercent || title != lastNotifTitle || (now - lastNotifTimeMs) >= NOTIF_MIN_INTERVAL_MS) {
                            lastNotifTimeMs = now
                            lastNotifPercent = pct
                            lastNotifTitle = title
                            notifySafely(
                                PROGRESS_NOTIFICATION_ID,
                                buildProgressNotification(title, message, pct)
                            )
                        }
                    },
                    onFinished = { finalState, title, message ->
                        releaseWakeLock()
                        when (finalState) {
                            is ExportUiState.Completed -> {
                                stopForegroundSafely(removeNotification = true)
                                notifySafely(
                                    RESULT_NOTIFICATION_ID,
                                    buildResultNotification(title, message, isError = false)
                                )
                            }

                            is ExportUiState.Error -> {
                                stopForegroundSafely(removeNotification = true)
                                notifySafely(
                                    RESULT_NOTIFICATION_ID,
                                    buildResultNotification(title, message, isError = true)
                                )
                            }

                            else -> {
                                stopForegroundSafely(removeNotification = true)
                            }
                        }
                        stopSelf()
                    }
                )
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        releaseWakeLock()
        stopForegroundSafely(removeNotification = true)
        stopSelf(startId)
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundWithType(notification: Notification) {
        val fgType = if (Build.VERSION.SDK_INT >= 35) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, PROGRESS_NOTIFICATION_ID, notification, fgType)
        }
    }

    private fun stopForegroundSafely(removeNotification: Boolean) {
        runCatching {
            ServiceCompat.stopForeground(
                this,
                if (removeNotification) ServiceCompat.STOP_FOREGROUND_REMOVE else ServiceCompat.STOP_FOREGROUND_DETACH
            )
        }
    }

    private fun acquireWakeLock() {
        releaseWakeLock()
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ZuvioCut::ExportWakeLock").apply {
                setReferenceCounted(false)
                acquire(MAX_WAKELOCK_MS)
            }
            wakeLock = wl
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
        wakeLock = null
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Video Export Progress",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live progress while Zuvio Cut exports media in the background"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun buildProgressNotification(
        title: String,
        message: String,
        progressPercent: Int
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, ExportForegroundService::class.java).apply {
            action = ACTION_CANCEL_EXPORT
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setProgress(100, progressPercent.coerceIn(0, 100), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Cancel",
                cancelPendingIntent
            )
            .build()
    }

    private fun buildResultNotification(
        title: String,
        message: String,
        isError: Boolean
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            2,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(
                if (isError) android.R.drawable.stat_notify_error else android.R.drawable.stat_sys_upload_done
            )
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPendingIntent)
            .build()
    }

    private fun notifySafely(id: Int, notification: Notification) {
        runCatching { notificationManager?.notify(id, notification) }
    }

    companion object {
        const val CHANNEL_ID = "zuvio_cut_export_channel"
        const val ACTION_START_EXPORT = "com.example.export.ACTION_START_EXPORT"
        const val ACTION_CANCEL_EXPORT = "com.example.export.ACTION_CANCEL_EXPORT"
        private const val PROGRESS_NOTIFICATION_ID = 4101
        private const val RESULT_NOTIFICATION_ID = 4102
        private const val NOTIF_MIN_INTERVAL_MS = 220L
        private const val MAX_WAKELOCK_MS = 30L * 60L * 1000L
    }
}
