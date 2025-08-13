package com.gureenjr.fixerror

import java.util.Date

data class Review(
    val userId: String,
    val technicianId: String,  // Added
    val bookingId: String,     // Added
    val rating: Double,
    val text: String,
    val timestamp: Date? = Date()
)