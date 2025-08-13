package com.gureenjr.fixerror

import android.app.Application
import android.util.Log
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.google.firebase.messaging.FirebaseMessaging

class FixErrorApp : Application() {

    override fun onCreate() {
        super.onCreate()
        initializeFCM()
        BadgeUtils.createNotificationChannel(this)
    }

    private fun initializeFCM() {
        // Enable auto-init
        FirebaseMessaging.getInstance().isAutoInitEnabled = true

        // Get and store FCM token
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                Log.w("FCM", "Fetching FCM token failed", task.exception)
                return@addOnCompleteListener
            }

            val token = task.result
            Log.d("FCM", "Device token: $token")
            saveTokenToFirestore(token)
        }

        // Handle token refresh
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            if (token != null) {
                saveTokenToFirestore(token)
            }
        }
    }

    private fun saveTokenToFirestore(token: String) {
        val userId = Firebase.auth.currentUser?.uid ?: return

        val userData = hashMapOf<String, Any>(
            "fcmToken" to token,
            "tokenUpdatedAt" to FieldValue.serverTimestamp()
        )

        Firebase.firestore.collection("users").document(userId)
            .update(userData)
            .addOnFailureListener { e ->
                Log.e("FCM", "Error updating token", e)
                // If document doesn't exist, create it
                Firebase.firestore.collection("users").document(userId)
                    .set(userData)
                    .addOnFailureListener { e2 ->
                        Log.e("FCM", "Error creating user document", e2)
                    }
            }
    }
}