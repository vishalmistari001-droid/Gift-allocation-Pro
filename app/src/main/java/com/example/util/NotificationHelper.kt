package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.RestockAlertEntity

object NotificationHelper {
    private const val CHANNEL_ID = "restock_alerts_channel"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Restock Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Automated low-stock alerts for Gift Allocation Pro distributors"
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun postRestockAlert(context: Context, alert: RestockAlertEntity, isHindi: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannel(context)
        val title = if (isHindi) "रीस्टॉक अलर्ट: ${alert.giftNameHi}" else "Restock Alert: ${alert.giftNameEn}"
        val body = if (isHindi) {
            "${alert.distributorName} में केवल ${alert.currentStock} यूनिट शेष हैं (सीमा: ${alert.threshold})।"
        } else {
            "${alert.distributorName} has only ${alert.currentStock} units left (threshold: ${alert.threshold})."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context)
            .notify((alert.giftId + alert.distributorId).hashCode(), notification)
    }
}
