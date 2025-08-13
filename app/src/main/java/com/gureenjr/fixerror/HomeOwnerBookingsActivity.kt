package com.gureenjr.fixerror

import android.app.ProgressDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.gureenjr.fixerror.databinding.ActivityHomeownerBookingsBinding

class HomeownerBookingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityHomeownerBookingsBinding
    private val db = Firebase.firestore
    private lateinit var adapter: HomeownerBookingAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeownerBookingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupSwipeRefresh()
        loadBookings()
    }

    private fun setupRecyclerView() {
        adapter = HomeownerBookingAdapter(
            onPayClick = { booking ->
                startActivity(Intent(this, PaymentActivity::class.java).apply {
                    putExtra("BOOKING_EXTRA", booking)
                })
            },
            onCancelClick = { bookingId ->
                showCancelDialog(bookingId)
            },
            onDetailsClick = { booking ->  // Add this new handler
                startActivity(Intent(this, BookingDetailsActivity::class.java).apply {
                    putExtra("BOOKING_DETAILS", booking)
                    })
            }
        )

        binding.bookingsRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@HomeownerBookingsActivity)
            adapter = this@HomeownerBookingsActivity.adapter
        }
    }
    private fun showCancelDialog(bookingId: String) {
        AlertDialog.Builder(this)
            .setTitle("Cancel Booking?")
            .setPositiveButton("Yes") { _, _ ->
                val progressDialog = ProgressDialog(this).apply {
                    setMessage("Cancelling booking...")
                    setCancelable(false)
                    show()
                }

                db.collection("bookings").document(bookingId)
                    .update("status", "cancelled")
                    .addOnCompleteListener {
                        progressDialog.dismiss()
                        // Force refresh by clearing and reloading

                        val updatedList = adapter.currentList.filter { it.id != bookingId }
                        adapter.submitList(updatedList)

                        Toast.makeText(this, "Booking cancelled", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { e ->
                        progressDialog.dismiss()
                        Toast.makeText(this, "Failed to cancel booking: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("No", null)
            .show()
    }


    private fun setupSwipeRefresh() {
        binding.swipeRefreshLayout.setOnRefreshListener {
            loadBookings()
        }
    }

    private fun loadBookings() {
        val userId = Firebase.auth.currentUser?.uid ?: return
        binding.swipeRefreshLayout.isRefreshing = true

        db.collection("bookings")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshots, error ->
                binding.swipeRefreshLayout.isRefreshing = false
                if (error != null) return@addSnapshotListener

                val bookings = snapshots?.documents?.mapNotNull { doc ->
                    doc.toObject(Booking::class.java)?.copy(id = doc.id)
                } ?: emptyList()


                adapter.submitList(bookings)

                bookings.forEach { booking ->
                    db.collection("bookings").document(booking.id ?: return@forEach)
                        .get()
                        .addOnSuccessListener { freshDoc ->
                            val freshBooking = freshDoc.toObject(Booking::class.java)
                            freshBooking?.let { adapter.updateBooking(it) }
                        }


                }
                binding.tvEmptyState.visibility = if (bookings.isEmpty()) View.VISIBLE else View.GONE
            }
    }
}