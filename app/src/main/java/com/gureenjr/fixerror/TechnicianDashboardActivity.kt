package com.gureenjr.fixerror

import android.R.attr.name
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.tabs.TabLayout
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.gureenjr.fixerror.databinding.ActivityTechnicianDashboardBinding
import com.gureenjr.fixerror.databinding.ItemBookingBinding

class TechnicianDashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTechnicianDashboardBinding
    private val db = Firebase.firestore
    private val auth = Firebase.auth
    private lateinit var bookingAdapter: BookingAdapter
    private var currentFilter = BookingFilter.ALL

    private enum class BookingFilter {
        ALL, AWAITING_PAYMENT, CONFIRMED, COMPLETED
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTechnicianDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupViews()
        setupTabLayout()
        loadBookings()
        setupClickListeners()

    }

    private fun setupViews() {
        binding.tvWelcome.text = auth.currentUser?.displayName?.let { "Welcome, $it" } ?: "Welcome"

        bookingAdapter = BookingAdapter(
            onItemClick = { booking ->
                Log.d("BookingClick", "Tapped booking: status=${booking.status}, payment=${booking.paymentStatus}")

                when {
                    booking.status == "pending" -> {
                        Log.d("BookingClick", "Case: pending → showing accept/reject dialog")
                        showBookingDialog(booking)
                    }
                    (booking.status == "accepted" || booking.status == "confirmed") && booking.paymentStatus == "paid"
                        -> {
                        Log.d("BookingClick", "Case: accepted+paid → showing completion confirmation")
                        showCompletionConfirmationDialog(booking)
                    }
                    else -> {
                        Log.d("BookingClick", "Case: default → showing booking details")
                        showBookingDetails(booking)
                    }
                }
            },
            onCompleteClick = { booking ->
                Log.d("BookingClick", "Manual complete button clicked → showing completion dialog")
                showCompletionConfirmationDialog(booking)
            }
        )


        binding.rvBookings.apply {
            layoutManager = LinearLayoutManager(this@TechnicianDashboardActivity)
            adapter = bookingAdapter
        }
        // Setup swipe refresh
        binding.swipeRefresh.setOnRefreshListener {
            loadBookings()
        }
    }

    private fun setupTabLayout() {
        // Add tabs for status filtering
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("All"))
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("Awaiting Payment"))
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("Confirmed"))
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("Completed"))

        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                currentFilter = when (tab.position) {
                    1 -> BookingFilter.AWAITING_PAYMENT
                    2 -> BookingFilter.CONFIRMED
                    3 -> BookingFilter.COMPLETED
                    else -> BookingFilter.ALL
                }
                loadBookings()
            }

            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
    }

    private fun loadBookings() {
        binding.swipeRefresh.isRefreshing = true
        val userId = auth.currentUser?.uid ?: return

        db.collection("users").document(userId).get()
            .addOnSuccessListener { userDoc ->
                val skills = userDoc.getString("skills")
                if (skills.isNullOrEmpty()) {
                    showEmptyState("Complete your profile skills")
                    binding.swipeRefresh.isRefreshing = false
                    return@addOnSuccessListener
                }

                var query = db.collection("bookings")
                    .whereEqualTo("service", skills)

                // Apply status filter
                when (currentFilter) {
                    BookingFilter.AWAITING_PAYMENT -> {
                        query = query.whereEqualTo("status", "accepted")
                            .whereEqualTo("paymentStatus", "unpaid")
                    }
                    BookingFilter.CONFIRMED -> {
                        query = query.whereEqualTo("status", "accepted")
                            .whereEqualTo("paymentStatus", "paid")
                    }
                    BookingFilter.COMPLETED -> {
                        query = query.whereEqualTo("status", "completed")
                    }
                    else -> {
                        query = query.whereIn("status", listOf("pending", "accepted", "confirmed", "completed"))
                    }
                }

                query.addSnapshotListener { snapshots, error ->
                    binding.swipeRefresh.isRefreshing = false
                    if (error != null) {
                        showEmptyState("Error loading bookings")
                        return@addSnapshotListener
                    }

                    val bookings = snapshots?.documents?.mapNotNull { doc ->
                        val booking = doc.toObject(Booking::class.java)?.copy(id = doc.id)
                        if (booking?.status == "pending" || booking?.technicianId == userId) {
                            booking
                        } else null
                    } ?: emptyList()

                    bookingAdapter.submitList(bookings)
                    showEmptyState(if (bookings.isEmpty()) "No bookings found" else null)
                }
            }
            .addOnFailureListener {
                binding.swipeRefresh.isRefreshing = false
                showEmptyState("Failed to load profile")
            }
    }

    private fun setupClickListeners() {



    }



    private fun showBookingDialog(booking: Booking) {
        AlertDialog.Builder(this)
            .setTitle("New Booking Request")
            .setMessage("Service: ${booking.service}\nDate: ${booking.date}")
            .setPositiveButton("Accept") { _, _ ->
                updateBookingStatus(booking, "accepted")

            }
            .setNegativeButton("Reject") { _, _ ->
                updateBookingStatus(booking, "rejected")

            }
            .show()
    }

    private fun showBookingDetails(booking: Booking) {
        AlertDialog.Builder(this)
            .setTitle("Booking Details")
            .setMessage("""
            Service: ${booking.service}
            Status: ${booking.status}
            Payment: ${booking.paymentStatus}
            Date: ${booking.date}
            Address: ${booking.address}
        """.trimIndent())
            .setPositiveButton("OK", null)
            .show()
    }


    private fun showCompletionConfirmationDialog(booking: Booking) {
        AlertDialog.Builder(this)
            .setTitle("Complete Service")
            .setMessage("Mark this service as completed?")
            .setPositiveButton("Yes") { _, _ ->
                updateBookingStatus(booking, "completed")
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun updateBookingStatus(booking: Booking, status: String) {
        val updates = hashMapOf<String, Any>(
            "status" to status,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        if (status == "accepted") {
            updates["technicianId"] = auth.currentUser?.uid.toString()
            updates["technicianAssigned"] = true
        }

        db.collection("bookings").document(booking.id ?: return)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(this, "Booking $status", Toast.LENGTH_SHORT).show()

                // ✅ Check if booking.userId is valid
                val userId = booking.userId
                if (userId.isNullOrEmpty()) {
                    Log.e("UpdateBookingStatus", "Cannot send notification: userId is null or empty")
                    return@addOnSuccessListener
                }

                val notification = hashMapOf(
                    "recipientId" to userId, // ✅ Safe to use now
                    "title" to "Booking $status",
                    "body" to "Your ${booking.service} booking has been $status by the technician.",
                    "message" to "Your ${booking.service} booking has been $status by the technician.",
                    "timestamp" to FieldValue.serverTimestamp(),
                    "bookingId" to booking.id,
                    "read" to false
                )

                Firebase.firestore.collection("notification").add(notification)

                loadBookings()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to update status: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }


    private fun showEmptyState(message: String?) {
        binding.tvEmptyState.text = message ?: ""
        binding.tvEmptyState.visibility = if (message != null) View.VISIBLE else View.GONE
        binding.rvBookings.visibility = if (message == null) View.VISIBLE else View.GONE
    }

    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle("Logout Confirmation")
            .setMessage("Are you sure you want to logout?")
            .setPositiveButton("Yes") { _, _ -> logout() }
            .setNegativeButton("No", null)
            .show()
    }

    private fun logout() {
        auth.signOut()
        startActivity(Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
                finish()

    }
    override fun onBackPressed() {
        super.onBackPressed()
        // Return to welcome screen instead of MainActivity
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }


    inner class BookingAdapter(
        private val onItemClick: (Booking) -> Unit,
        private val onCompleteClick: (Booking) -> Unit
    ) : ListAdapter<Booking, BookingAdapter.ViewHolder>(BookingDiffCallback()) {

        inner class ViewHolder(private val binding: ItemBookingBinding) :
            RecyclerView.ViewHolder(binding.root) {

            fun bind(booking: Booking) {
                binding.tvService.text = booking.service
                binding.tvStatus.text = booking.status.capitalize()
                binding.tvDateTime.text = "${booking.date} at ${booking.time}"

                binding.btnComplete.visibility = if (booking.status == "confirmed") {
                    View.VISIBLE
                } else {
                    View.GONE
                }

                binding.btnComplete.setOnClickListener {
                    onCompleteClick(booking)
                }

                binding.root.setOnClickListener {
                    onItemClick(booking)
                }
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val binding = ItemBookingBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return ViewHolder(binding)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(getItem(position))
        }


        inner class BookingDiffCallback : DiffUtil.ItemCallback<Booking>() {
            override fun areItemsTheSame(oldItem: Booking, newItem: Booking) =
                oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: Booking, newItem: Booking) =
                oldItem == newItem
        }

    }

}