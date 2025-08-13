package com.gureenjr.fixerror

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.flutterwave.raveandroid.BuildConfig
import com.flutterwave.raveandroid.RavePayActivity
import com.flutterwave.raveandroid.RaveUiManager
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.gureenjr.fixerror.databinding.ActivityPaymentBinding
import java.text.SimpleDateFormat
import java.util.*

class PaymentActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPaymentBinding
    private val db = Firebase.firestore
    private lateinit var booking: Booking
    private var bookingListener: ListenerRegistration? = null



    private val paymentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        when (result.resultCode) {
            RavePayActivity.RESULT_SUCCESS -> {
                val paymentRef = result.data?.getStringExtra("tx_ref") ?: run {
                    showRetryDialog("Payment verification failed: no reference")
                    return@registerForActivityResult
                }

                Log.d("PAYMENT_FLOW", """
                    Payment Success!
                    TX_REF: $paymentRef
                    Booking: ${booking.id}
                """.trimIndent())

                // Immediate UI feedback
                binding.btnPay.apply {
                    text = "Verifying Payment..."
                    isEnabled = false
                    setBackgroundColor(ContextCompat.getColor(this@PaymentActivity, R.color.gray))
                }

                // Single verification call
                FlutterwaveVerificationService.verifyAndUpdatePayment(
                    booking.id ?: return@registerForActivityResult,
                    paymentRef
                )

                // Activate real-time listener
                setupPaymentStatusListener()
            }

            RavePayActivity.RESULT_ERROR -> {
                val error = result.data?.getStringExtra("error") ?: "Payment failed"
                Log.e("PAYMENT_FLOW", error)
                showRetryDialog(error)
            }

            RavePayActivity.RESULT_CANCELLED -> {
                Toast.makeText(this, "Payment cancelled", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPaymentBinding.inflate(layoutInflater)
        setContentView(binding.root)



        booking = intent.getParcelableExtra("BOOKING_EXTRA") ?: run {
            Toast.makeText(this, "Invalid booking", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupUI()
        val isManual = intent.getBooleanExtra("MANUAL_PAYMENT", false)
        if (isManual) {
            manualPaymentUpdate()
        }
    }

    override fun onStart() {
        super.onStart()
        setupBookingListener()
    }

    override fun onStop() {
        super.onStop()
        bookingListener?.remove()
    }

    private fun manualPaymentUpdate() {
        val bookingId = booking.id ?: return

        binding.btnManualPaid.apply {
            text = "Processing..."
            isEnabled = false
        }

        val updates = hashMapOf<String, Any>(
            "paymentStatus" to "paid",
            "paymentIntentId" to "manual_${System.currentTimeMillis()}",
            "status" to "confirmed",
            "updatedAt" to FieldValue.serverTimestamp()
        )

        db.collection("bookings").document(bookingId)
            .set(updates, SetOptions.merge())
            .addOnSuccessListener {
                Toast.makeText(this, "Marked as paid!", Toast.LENGTH_SHORT).show()
                // Add notification for technician that payment was made
                val notification = hashMapOf(
                    "recipientId" to booking.technicianId,
                    "type" to "payment_made",
                    "title" to "Payment Received",
                    "body" to "You’ve received payment for a ${booking.service} booking.",
                    "message" to "Homeowner has completed payment for a ${booking.service} job.",
                    "timestamp" to FieldValue.serverTimestamp(),
                    "bookingId" to booking.id,
                    "serviceType" to booking.service,
                    "read" to false
                )
                Log.d("NOTIFY_MANUAL", """
Creating technician notification:
recipientId: ${booking.technicianId}
type: payment_made
title: Payment Received
body: You’ve received payment for a ${booking.service} booking.
message: Homeowner has completed payment for a ${booking.service} job.
bookingId: ${booking.id}
serviceType: ${booking.service}
""".trimIndent())

                Firebase.firestore.collection("notification").add(notification)
                    .addOnSuccessListener { Log.d("PAYMENT_FLOW", "Technician notified of payment")

                            Log.d("NOTIFY_MANUAL", "✅ Notification document added for technician")
                        }



                showReceiptDialog()
                finish()

            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_SHORT).show()
                binding.btnManualPaid.apply {
                    text = "Retry Manual Payment"
                    isEnabled = true
                }
                Log.e("NOTIFY_MANUAL", "❌ Failed to add technician notification", e)
            }
    }

    private fun setupUI() {
// In setupUI(), add this to hide the button in release builds
       // binding.btnManualPaid.visibility = if (BuildConfig.DEBUG) View.VISIBLE else View.GONE
        // Add this to your setupUI() function
        binding.btnManualPaid.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Confirm Manual Payment")
                .setMessage("This is a temporary bypass for testing. Are you sure?")
                .setPositiveButton("Mark Paid") { _, _ ->
                    manualPaymentUpdate()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        // Add this new function

        binding.apply {
            tvServiceName.text = "Service: ${booking.service}"
            tvAmount.text = "Amount: NGN ${booking.amount}"
            tvTechnicianName.text = "Technician: ${booking.technicianName ?: "Not assigned"}"
            tvBookingDate.text = "Date: ${booking.date} at ${booking.time}"

            btnPay.setOnClickListener {
                if (validateBookingBeforePayment()) {
                    startPayment()
                }
            }
        }
        updateUI()
    }

    private fun setupBookingListener() {
        bookingListener?.remove()

        booking.id?.let { bookingId ->
            bookingListener = db.collection("bookings").document(bookingId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e("PAYMENT_FLOW", "Listener error", error)
                        return@addSnapshotListener
                    }

                    snapshot?.let { doc ->
                        val updatedBooking = doc.toObject(Booking::class.java)
                        updatedBooking?.let {
                            booking = it.copy(id = doc.id)
                            runOnUiThread {
                                updateUI()
                                if (it.paymentStatus == "paid") {
                                    showReceiptDialog()
                                }
                            }
                        }
                    }
                }
        }
    }

    private fun setupPaymentStatusListener() {
        bookingListener?.remove()

        booking.id?.let { bookingId ->
            bookingListener = db.collection("bookings").document(bookingId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e("PAYMENT_FLOW", "Payment status listener error", error)
                        return@addSnapshotListener
                    }

                    snapshot?.let { doc ->
                        Log.d("PAYMENT_FLOW", "Payment status update: ${doc.data}")
                        if (doc.getString("paymentStatus") == "paid") {
                            val technicianId = doc.getString("technicianId")
                            val service = doc.getString("service") ?: "a service"

                            if (!technicianId.isNullOrEmpty()) {
                                val notification = hashMapOf(
                                    "recipientId" to technicianId,
                                    "type" to "payment_made",
                                    "message" to "Homeowner has completed payment for a $service job.",
                                    "title" to "Payment Received",
                                    "body" to "You’ve received payment for a $service booking.",
                                    "timestamp" to FieldValue.serverTimestamp(),
                                    "bookingId" to doc.id,
                                    "serviceType" to service,
                                    "read" to false
                                )

                                Firebase.firestore.collection("notification").add(notification)
                                    .addOnSuccessListener { Log.d("PAYMENT_FLOW", "Technician notified of payment") }
                                    .addOnFailureListener { e -> Log.e("PAYMENT_FLOW", "Failed to notify technician", e) }
                            } else {
                                Log.w("PAYMENT_FLOW", "Technician ID missing; can't notify")
                            }

                            runOnUiThread {
                                showReceiptDialog()
                                finish()
                            }
                        }

                    }
                }
        }
    }


    private fun validateBookingBeforePayment(): Boolean {
        if (booking.status != "accepted" && booking.status != "confirmed") {
            Toast.makeText(this, "Technician hasn't accepted this booking yet", Toast.LENGTH_LONG).show()
            return false
        }

        if (!booking.technicianAssigned || booking.technicianId.isNullOrEmpty()) {
            Toast.makeText(this, "No technician assigned to this booking", Toast.LENGTH_LONG).show()
            return false
        }

        if (booking.paymentStatus == "paid") {
            Toast.makeText(this, "Payment already completed", Toast.LENGTH_LONG).show()
            return false
        }

        return true
    }

    private fun updateUI() {
        binding.apply {
            val isPaid = booking.paymentStatus == "paid"
            btnPay.isEnabled = !isPaid
            btnPay.text = if (isPaid) "PAID" else "PAY NOW (NGN ${booking.amount})"
            btnPay.setBackgroundColor(
                ContextCompat.getColor(
                    this@PaymentActivity,
                    if (isPaid) R.color.green else R.color.purple_500
                )
            )
        }
    }

    private fun startPayment() {
        try {
            binding.btnPay.apply {
                isEnabled = false
                text = "Initializing..."
            }

            RaveUiManager(this).apply {
                setAmount(booking.amount)
                setCountry("NG")
                setCurrency("NGN")
                setEmail(booking.userEmail ?: "user@fixerror.com")
                setfName(booking.userName ?: "FixError User")
                setPublicKey("FLWPUBK_TEST-d5de6358584b40fdb0b2aef23686d417-X")
                setEncryptionKey("FLWSECK_TEST1ad6b53a1a43")
                setTxRef("fixerror_${System.currentTimeMillis()}_${booking.id ?: ""}")
                acceptCardPayments(true)
                shouldDisplayFee(true)
                onStagingEnv(true)
                initialize()
            }.also {
                paymentLauncher.launch(Intent(this, RavePayActivity::class.java))
            }
        } catch (e: Exception) {
            binding.btnPay.isEnabled = true
            updateUI()
            showRetryDialog("Payment initialization failed: ${e.message ?: "Unknown error"}")
            Log.e("PaymentActivity", "Payment error", e)
        }
    }

    private fun showRetryDialog(error: String) {
        AlertDialog.Builder(this)
            .setTitle("Payment Failed")
            .setMessage(error)
            .setPositiveButton("Retry") { _, _ -> startPayment() }
            .setNegativeButton("Cancel") { _, _ -> finish() }
            .show()
    }

    private fun showReceiptDialog() {
        val receipt = """
            FixError Receipt
            --------------------------
            Service: ${booking.service}
            Amount: NGN ${booking.amount}
            Technician: ${booking.technicianName ?: "N/A"}
            Date: ${SimpleDateFormat("dd MMM yyyy, hh:mm a").format(Date())}
            Status: PAID
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("Payment Successful")
            .setMessage(receipt)
            .setPositiveButton("Done") { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }

    companion object {
        const val PAYMENT_REQUEST_CODE = 173
    }
}