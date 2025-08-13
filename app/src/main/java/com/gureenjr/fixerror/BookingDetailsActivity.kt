package com.gureenjr.fixerror

import ReviewsAdapter
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.databinding.DataBindingUtil
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.gureenjr.fixerror.databinding.ActivityBookingDetailsBinding
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.Locale



class BookingDetailsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityBookingDetailsBinding
    private lateinit var booking: Booking
    private val db = Firebase.firestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = DataBindingUtil.setContentView(this, R.layout.activity_booking_details)
        binding.lifecycleOwner = this

        // Initialize RecyclerView
        binding.recyclerViewReviews.layoutManager = LinearLayoutManager(this)

        // Get booking from intent
        booking = intent.getParcelableExtra("BOOKING_DETAILS") ?: run {
            Toast.makeText(this, "Invalid booking data", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val bookingId = booking.id
        if (bookingId == null) {
            Toast.makeText(this, "Booking ID missing", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Load booking details
        loadBookingDetails(bookingId)
        setupClickListeners()
    }

    private fun loadBookingDetails(bookingId: String) {
        db.collection("bookings").document(bookingId).get()
            .addOnSuccessListener { doc ->
                val updatedBooking = doc.toObject(Booking::class.java)?.copy(id = doc.id)
                if (updatedBooking != null) {
                    this.booking = updatedBooking
                    binding.booking = updatedBooking
                    setupUI()
                    updateButtonVisibility()
                    loadReviews()
                } else {
                    Toast.makeText(this, "Booking not found", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to load booking", Toast.LENGTH_SHORT).show()
                finish()
            }
    }


    private fun setupUI() {
        binding.toolbar.title = "Booking Details"

        // Format booking date/time
        val formattedDateTime = try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val date = parser.parse(booking.date ?: "")
            val formatter = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault())
            val time = booking.time ?: ""
            "${formatter.format(date!!)} at $time"
        } catch (e: Exception) {
            "${booking.date} at ${booking.time}"
        }

        binding.tvDateTime.text = formattedDateTime

        // Review Section visibility
        binding.reviewLayout.visibility = View.GONE
        binding.reviewsSection.visibility = View.GONE
        binding.tvNoReviews.visibility = View.GONE

        binding.btnShowReview.visibility = if (shouldShowReviewButton()) View.VISIBLE else View.GONE
        binding.reviewLayout.visibility = View.VISIBLE
        binding.btnShowReview.visibility = View.GONE

        // Technician-specific logic
        if (Firebase.auth.currentUser?.uid == booking.technicianId && booking.status == "confirmed") {
            binding.btnComplete.visibility = View.VISIBLE
            binding.btnComplete.text = "Mark as Completed"
        } else {
            binding.btnComplete.visibility = View.GONE
        }
    }


    private fun showCompletionConfirmationDialog() {
        AlertDialog.Builder(this)
            .setTitle("Complete Service")
            .setMessage("Are you sure you want to mark this service as completed?")
            .setPositiveButton("Yes") { _, _ -> markAsCompleted() }
            .setNegativeButton("No", null)
            .show()
    }

    private fun markAsCompleted() {
        val bookingId = booking.id ?: return

        binding.btnComplete.isEnabled = false
        binding.btnComplete.text = "Completing..."

        db.collection("bookings").document(bookingId)
            .update("status", "completed")
            .addOnSuccessListener {
                Toast.makeText(this, "Service marked as completed!", Toast.LENGTH_SHORT).show()
                loadBookingDetails(bookingId) // Refresh the booking details
            }
            .addOnFailureListener { e ->
                binding.btnComplete.isEnabled = true
                binding.btnComplete.text = "Mark as Completed"
                Toast.makeText(this, "Failed to update status", Toast.LENGTH_SHORT).show()
                Log.e("BookingDetails", "Error completing service", e)
            }
    }


    private fun shouldShowReviewButton(): Boolean {
        return booking.status == "completed" &&
                Firebase.auth.currentUser?.uid == booking.userId &&
                !booking.reviewed
    }

    private fun updateButtonVisibility() {
        val currentUserId = Firebase.auth.currentUser?.uid

        binding.btnComplete.visibility = if (currentUserId == booking.technicianId && booking.status == "confirmed") {
            View.VISIBLE
        } else {
            View.GONE
        }

        binding.btnPay.visibility = if (currentUserId == booking.userId && booking.paymentStatus != "paid") {
            View.VISIBLE
        } else {
            View.GONE
        }

        binding.btnCancel.visibility = if (booking.status == "pending" || booking.status == "confirmed") {
            View.VISIBLE
        } else {
            View.GONE
        }
    }

    private fun setupClickListeners() {
        binding.btnComplete.setOnClickListener {
            showCompletionConfirmationDialog()
        }
        binding.btnPay.setOnClickListener {
            if (binding.booking?.paymentStatus != "paid") {
                startActivity(Intent(this, PaymentActivity::class.java).apply {
                    putExtra("BOOKING_EXTRA", booking)
                })
            } else {
                Toast.makeText(this, "Payment already completed", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnComplete.setOnClickListener {
            booking.id?.let { bookingId ->
                db.collection("bookings").document(bookingId)
                    .update("status", "completed")
                    .addOnSuccessListener {
                        Toast.makeText(this, "Service completed", Toast.LENGTH_SHORT).show()
                        loadBookingDetails(bookingId) // Refresh booking details
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed to complete service", Toast.LENGTH_SHORT).show()
                        Log.e("BookingDetails", "Error completing service", e)
                    }
            }
        }

        binding.btnCancel.setOnClickListener {
            booking.id?.let { bookingId ->
                db.collection("bookings").document(bookingId)
                    .update("status", "cancelled")
                    .addOnSuccessListener {
                        Toast.makeText(this, "Booking cancelled", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed to cancel booking", Toast.LENGTH_SHORT).show()
                        Log.e("BookingDetails", "Error cancelling booking", e)
                    }
            }
        }

        binding.toolbar.setNavigationOnClickListener {
            onBackPressed()
        }

        binding.btnShowReview.setOnClickListener {
            binding.reviewLayout.visibility = View.VISIBLE
            binding.btnShowReview.visibility = View.GONE
        }

        binding.btnSubmitReview.setOnClickListener {
            submitReview()
        }
    }

    private fun submitReview() {
        val rating = binding.ratingBar.rating.toDouble()
        val reviewText = binding.etReview.text.toString().trim()

        if (reviewText.isEmpty()) {
            Toast.makeText(this, "Please write a review", Toast.LENGTH_SHORT).show()
            return
        }

        val userId = Firebase.auth.currentUser?.uid ?: run {
            Toast.makeText(this, "Not authenticated", Toast.LENGTH_SHORT).show()
            return
        }

        val technicianId = booking.technicianId ?: run {
            Toast.makeText(this, "No technician assigned", Toast.LENGTH_SHORT).show()
            return
        }

        val bookingId = booking.id ?: run {
            Toast.makeText(this, "Invalid booking", Toast.LENGTH_SHORT).show()
            return
        }

        binding.btnSubmitReview.isEnabled = false
        binding.btnSubmitReview.text = "Submitting..."

        val review = hashMapOf(
            "userId" to userId,
            "technicianId" to technicianId,
            "bookingId" to bookingId,
            "rating" to rating,
            "text" to reviewText,
            "timestamp" to FieldValue.serverTimestamp()
        )

        db.collection("reviews").add(review)
            .addOnSuccessListener { documentReference ->
                // Update booking to mark as reviewed
                db.collection("bookings").document(bookingId)
                    .update(mapOf(
                        "reviewed" to true,
                        "reviewId" to documentReference.id
                    ))
                    .addOnSuccessListener {
                        Toast.makeText(this, "Review submitted!", Toast.LENGTH_SHORT).show()
                        binding.reviewLayout.visibility = View.GONE
                        loadBookingDetails(bookingId) // Refresh all data
                    }
                    .addOnFailureListener { e ->
                        binding.btnSubmitReview.isEnabled = true
                        binding.btnSubmitReview.text = "Submit Review"
                        Toast.makeText(this, "Failed to update booking status", Toast.LENGTH_SHORT).show()
                        Log.e("BookingDetails", "Error updating booking", e)
                    }
            }
            .addOnFailureListener { e ->
                binding.btnSubmitReview.isEnabled = true
                binding.btnSubmitReview.text = "Submit Review"
                Toast.makeText(this, "Failed to submit review: ${e.message}", Toast.LENGTH_SHORT).show()
                Log.e("BookingDetails", "Error submitting review", e)
            }
    }

    private fun loadReviews() {
        booking.technicianId?.let { technicianId ->
            db.collection("reviews")
                .whereEqualTo("technicianId", technicianId)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener { docs ->
                    val reviews = docs.map { doc ->
                        Review(
                            userId = doc.getString("userId") ?: "",
                            technicianId = doc.getString("technicianId") ?: "",
                            bookingId = doc.getString("bookingId") ?: "",
                            rating = doc.getDouble("rating") ?: 0.0,
                            text = doc.getString("text") ?: "",
                            timestamp = doc.getTimestamp("timestamp")?.toDate()
                        )
                    }

                    binding.recyclerViewReviews.adapter = ReviewsAdapter(reviews)

                    if (reviews.isNotEmpty()) {
                        binding.reviewsSection.visibility = View.VISIBLE
                        binding.tvNoReviews.visibility = View.GONE
                    } else {
                        binding.reviewsSection.visibility = View.GONE
                        binding.tvNoReviews.visibility = View.VISIBLE
                    }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Failed to load reviews", Toast.LENGTH_SHORT).show()
                    Log.e("BookingDetails", "Error loading reviews", e)
                    binding.reviewsSection.visibility = View.GONE
                    binding.tvNoReviews.visibility = View.VISIBLE
                }
        } ?: run {
            binding.reviewsSection.visibility = View.GONE
            binding.tvNoReviews.visibility = View.VISIBLE
        }
    }
}