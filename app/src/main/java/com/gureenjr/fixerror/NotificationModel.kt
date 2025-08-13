package com.gureenjr.fixerror.models

import com.google.firebase.Timestamp



data class NotificationModel(
    val id: String = "",
    val recipientId: String = "",
    val title: String? = null,
    val body: String? = null,
    val message: String = "",
    val timestamp: Timestamp? = null,
    val type: String = ""
)
