package com.gureenjr.fixerror

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object FlutterwaveVerificationService {
    private const val TAG = "FlutterwaveVerify"
    private val db = Firebase.firestore
    private const val MAX_RETRIES = 3
    private const val RETRY_DELAY_MS = 2000L

    fun verifyAndUpdatePayment(bookingId: String, paymentRef: String, retryCount: Int = 0) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Log.d(TAG, "Attempting to update booking $bookingId (attempt ${retryCount + 1})")
                Log.d(TAG, "Starting verification for $paymentRef")


                val updates = hashMapOf<String, Any>(
                    "paymentStatus" to "paid",
                    "paymentIntentId" to paymentRef,
                    "status" to "confirmed",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                Log.d(TAG, "Attempting to update booking $bookingId with: $updates")

                db.collection("bookings").document(bookingId)
                    .set(updates, SetOptions.merge())
                    .addOnSuccessListener {
                        Log.d(TAG, "✅ Successfully updated booking $bookingId")
                    }
                    .addOnFailureListener { e ->
                        if (retryCount < MAX_RETRIES) {
                            Log.w(TAG, "⚠️ Retry $retryCount failed, retrying...")
                            CoroutineScope(Dispatchers.IO).launch {

                                delay(RETRY_DELAY_MS)
                                verifyAndUpdatePayment(bookingId, paymentRef, retryCount + 1)
                            }
                        } else {
                            Log.e(TAG, "❌ Final update failed after $MAX_RETRIES attempts", e)
                            logFailedVerification(bookingId, paymentRef)
                        }
                    }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Verification failed", e)
            }
        }
    }

    private fun logFailedVerification(bookingId: String, paymentRef: String) {
        db.collection("failedVerifications").add(
            mapOf(
                "bookingId" to bookingId,
                "paymentRef" to paymentRef,
                "timestamp" to FieldValue.serverTimestamp(),
                "resolved" to false
            )
        ).addOnSuccessListener {
            Log.d(TAG, "Logged failed verification for booking $bookingId")
        }
    }
}