// Create new file BadgeUtils.kt
package com.gureenjr.fixerror

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object BadgeUtils {
    private const val CHANNEL_ID = "bookings_channel"
    private const val NOTIFICATION_ID = 1001

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Bookings Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Shows notifications about your bookings"
            }

            val notificationManager = context.getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun updateBadge(context: Context, count: Int) {
        if (count > 0) {
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.baseline_notifications_24)
                .setLargeIcon(BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher))
                .setContentTitle("Pending Bookings")
                .setContentText("You have $count pending booking(s)")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setNumber(count)
                .setAutoCancel(true)

            with(NotificationManagerCompat.from(context)) {
                notify(NOTIFICATION_ID, builder.build())
            }
        } else {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }
    }
}