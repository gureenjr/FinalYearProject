package com.gureenjr.fixerror

import android.os.Parcelable
import kotlinx.android.parcel.Parcelize
import java.util.Date

@Parcelize
data class Booking(
    val id: String? = null,
    val address: String = "",
    val amount: Double = 0.0,
    val createdAt: Date? = null,  // Added this field
    val date: String = "",
    val paymentStatus: String = "unpaid",
    val problemDescription: String = "",
    val service: String = "",
    val status: String = "pending",
    val technicianAssigned: Boolean = false,
    val technicianId: String? = null,
    val technicianName: String? = null,
    val time: String = "",
    val userEmail: String = "",
    val userId: String = "",
    val updatedAt: Date? = null,
    val paymentIntentId: String? = null,
    val userName: String = "",
    val reviewed: Boolean = false,
    val reviewId: String? = null


) : Parcelable