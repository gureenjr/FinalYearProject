package com.gureenjr.fixerror

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase

class BookingActionReceiver : BroadcastReceiver() {
    private val TAG = "BookingActionReceiver"
    private val db = Firebase.firestore

    override fun onReceive(context: Context, intent: Intent) {
        val bookingId = intent.getStringExtra("bookingId") ?: return
        val action = intent.getStringExtra("action") ?: return

        Log.d(TAG, "Received action $action for booking $bookingId")

        when (action) {
            "accepted" -> updateBookingStatus(bookingId, "accepted")
            "rejected" -> updateBookingStatus(bookingId, "rejected")
        }
    }

    private fun updateBookingStatus(bookingId: String, status: String) {
        db.collection("bookings").document(bookingId)
            .update("status", status)
            .addOnSuccessListener {
                Log.d(TAG, "Booking $bookingId status updated to $status")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error updating booking status", e)
            }
    }
}