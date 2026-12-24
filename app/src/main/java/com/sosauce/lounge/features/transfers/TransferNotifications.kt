package com.sosauce.lounge.features.transfers

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import com.sosauce.lounge.R
import com.sosauce.lounge.app.MainActivity
import java.util.UUID

private const val CHANNEL_ID = "transfers"

class TransferNotifications(private val context: Context) {

    fun foregroundInfo(workId: UUID, transfer: Transfer, transferredBytes: Long): ForegroundInfo {
        createChannel()
        val isUpload = transfer.task is TransferTask.Upload
        val percent = if (transfer.size == 0L) 0 else (transferredBytes * 100 / transfer.size).toInt()
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(if (isUpload) R.drawable.upload else R.drawable.download)
            .setContentTitle(transfer.name)
            .setProgress(100, percent, transferredBytes == 0L)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openApp)
            .addAction(
                R.drawable.close,
                context.getString(R.string.cancel),
                WorkManager.getInstance(context).createCancelPendingIntent(workId)
            )
            .build()
        val notificationId = transfer.id.hashCode()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun createChannel() {
        val channel = NotificationChannelCompat
            .Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
            .setName(context.getString(R.string.transfers))
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }
}
