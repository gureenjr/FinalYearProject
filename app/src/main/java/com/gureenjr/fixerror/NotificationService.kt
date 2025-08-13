package com.gureenjr.fixerror.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.gureenjr.fixerror.R

class NotificationService : FirebaseMessagingService() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "payment_channel",
                "Payment Notifications",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Payment reminders and booking updates"
            }

            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: "FixError Update"
        val body = message.notification?.body ?: "You have a new notification"

        // Save to Firestore
        val db = Firebase.firestore
        val userId = Firebase.auth.currentUser?.uid ?: return
        val data = hashMapOf(
            "title" to title,
            "body" to body,
            "timestamp" to com.google.firebase.Timestamp.now()
        )

        db.collection("users")
            .document(userId)
            .collection("notifications")
            .add(data)
            .addOnSuccessListener {
                Log.d("NotificationService", "Notification saved to Firestore")
            }
            .addOnFailureListener { e ->
                Log.e("NotificationService", "Failed to save notification", e)
            }

        // Also show system notification
        showNotification(title, body)
    }


    private fun saveNotificationToFirestore(title: String, body: String) {
        val userId = Firebase.auth.currentUser?.uid ?: return
        val db = Firebase.firestore
        val userType = "" // You can fetch and store userType if needed

        val data = hashMapOf(
            "userId" to userId,
            "title" to title,
            "body" to body,
            "timestamp" to com.google.firebase.Timestamp.now(),
            "userType" to userType
        )

        db.collection("notification").add(data)
    }

    private fun showNotification(title: String, body: String) {
        val notification = NotificationCompat.Builder(this, "payment_channel")
            .setSmallIcon(R.drawable.ic_launcher_foreground) // Changed to existing icon
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(System.currentTimeMillis().toInt(), notification)
    }

    companion object {
        fun sendPaymentReminder(context: Context, userId: String, bookingId: String) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val notification = NotificationCompat.Builder(context, "payment_channel")
                .setSmallIcon(R.drawable.ic_launcher_foreground) // Changed to existing icon
                .setContentTitle("Payment Reminder")
                .setContentText("Please complete payment for your booking")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()

            notificationManager.notify(bookingId.hashCode(), notification)
        }
    }
}