package org.remgodcatcher.cosplaydownloader.data.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.remgodcatcher.cosplaydownloader.data.model.DownloadStatus

class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var collector: Job? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (collector?.isActive != true) {
            try {
                val notification = buildNotification(0, 0, 0)
                startForeground(NOTIFICATION_ID, notification)
            } catch (_: Exception) {
                stopSelf()
                return START_NOT_STICKY
            }

            collector = scope.launch {
                DownloadManager.downloads.collectLatest { downloads ->
                    val active = downloads.values.filter {
                        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
                    }
                    val total = active.sumOf { it.total }
                    val completed = active.sumOf { it.completed }
                    val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                    manager.notify(NOTIFICATION_ID, buildNotification(active.size, completed, total))

                    if (active.isEmpty()) {
                        delay(2000L)
                        if (downloads.values.none {
                                it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
                            }) {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        }
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Download progress notifications"
                setShowBadge(false)
            }
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(activeCount: Int, completed: Int, total: Int): Notification {
        val content = when {
            activeCount == 0 -> "All downloads finished"
            activeCount == 1 -> "Downloading 1 gallery"
            else -> "Downloading $activeCount galleries"
        }
        val progress = if (total > 0) completed * 100 / total else 0

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Cosplay Downloader")
            .setContentText(content)
            .setProgress(100, progress, activeCount == 0)
            .setOngoing(activeCount > 0)
            .build()
    }

    private companion object {
        const val CHANNEL_ID = "downloads"
        const val NOTIFICATION_ID = 1
    }
}
