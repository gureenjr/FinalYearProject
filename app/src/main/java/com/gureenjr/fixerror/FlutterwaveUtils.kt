package com.gureenjr.fixerror

import android.app.Activity
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import com.flutterwave.raveandroid.RavePayActivity
import com.flutterwave.raveandroid.RaveUiManager

object FlutterwaveUtils {
    const val PAYMENT_REQUEST_CODE = 173
    fun initiatePayment(
        activity: AppCompatActivity,
        email: String,
        amount: Double,
        bookingId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            RaveUiManager(activity).apply {
                setAmount(amount)
                setCountry("NG")
                setCurrency("NGN")
                setEmail(email)
                setfName("FixError Customer")
                setPublicKey("FLWPUBK_TEST-d5de6358584b40fdb0b2aef23686d417-X")
                setEncryptionKey("FLWSECK_TEST1ad6b53a1a43")
                setTxRef("fixerror_${System.currentTimeMillis()}_${bookingId ?: ""}")
                acceptCardPayments(true)
                onStagingEnv(true)
                initialize()
            }.also {
                activity.startActivityForResult(
                    Intent(activity, RavePayActivity::class.java),
                    PaymentActivity.PAYMENT_REQUEST_CODE
                )
            }
        } catch (e: Exception) {
            onError("Payment failed to start: ${e.message}")
        }
    }
}