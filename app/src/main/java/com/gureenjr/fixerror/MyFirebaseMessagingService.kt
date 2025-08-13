package com.gureenjr.fixerror

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.Firebase
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.messaging.messaging

class MyFirebaseMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        message.data.let { data ->
            sendNotification(
                title = data["title"] ?: "New Booking",
                body = data["body"] ?: "You have a new service request",
                bookingId = data["bookingId"]
            )
        }
    }

    private fun sendNotification(title: String, body: String, bookingId: String?) {
        val channelId = "bookings_channel"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Create channel (required for Android O+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel(
                channelId,
                "Bookings",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Booking notifications"
                enableLights(true)
                lightColor = Color.BLUE
                notificationManager.createNotificationChannel(this)
            }
        }

        // Create intent
        val intent = Intent(this, TechnicianDashboardActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            bookingId?.let { putExtra("bookingId", it) }
        }

        // Build notification
        NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_tools)
            .setColor(ContextCompat.getColor(this, R.color.colorPrimary))
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()
            .let { notification ->
                notificationManager.notify(
                    bookingId?.hashCode() ?: System.currentTimeMillis().toInt(),
                    notification
                )
            }
    }

    companion object {
        fun subscribeToTopics(userType: String, skills: String? = null) {
            val messaging = Firebase.messaging

            when (userType) {
                "technician" -> {
                    messaging.subscribeToTopic("technicians_all")
                    skills?.let {
                        messaging.subscribeToTopic("technicians_${it.lowercase()}")
                    }
                }
                "homeowner" -> {
                    messaging.subscribeToTopic("homeowners")
                }
            }
        }
    }
}