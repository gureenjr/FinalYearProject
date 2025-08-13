package com.gureenjr.fixerror

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.gureenjr.fixerror.databinding.ItemBookingBinding

class HomeownerBookingAdapter(
    private val onPayClick: (Booking) -> Unit,
    private val onCancelClick: (String) -> Unit,
    private val onDetailsClick: (Booking) -> Unit
) : ListAdapter<Booking, HomeownerBookingAdapter.BookingViewHolder>(BookingDiffCallback()) {
    private val expandedItems = mutableSetOf<String>()
    inner class BookingViewHolder(private val binding: ItemBookingBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(booking: Booking) {
            binding.apply {
                btnComplete.visibility = View.GONE

                // Basic booking info
                tvService.text = booking.service
                val iconResId = when (booking.service.lowercase()) {
                    "plumbing" -> R.drawable.ic_plumbing
                    "electrical" -> R.drawable.ic_electrical
                    "carpentry" -> R.drawable.ic_carpentry
                    "painting" -> R.drawable.ic_painting
                    else -> R.drawable.ic_settings
                }
                binding.imgServiceIcon.setImageResource(iconResId)

                tvDateTime.text = "${booking.date} at ${booking.time}"
                tvStatus.text = when (booking.status) {
                    "pending" -> "Pending Approval"
                    "accepted" -> "Awaiting Payment"
                    "paid" -> "Paid - Ready for Service"
                    "confirmed" -> "Ready for Service"
                    else -> booking.status
                }
                // Set click listener for the entire card
                root.setOnClickListener {
                    toggleButtonsVisibility(booking.id ?: "")
                }
                // Determine if this item should be expanded
                val isExpanded = expandedItems.contains(booking.id)
                actionButtonsContainer.visibility = if (isExpanded) View.VISIBLE else View.GONE

                //  button visibility logic
                btnPay.visibility = if (booking.status == "accepted" || booking.status == "confirmed") View.VISIBLE else View.GONE
                btnPay.isEnabled = booking.technicianAssigned && !booking.technicianId.isNullOrEmpty()
                btnPay.text = when {
                    !booking.technicianAssigned -> "Awaiting Technician"
                    booking.paymentStatus == "paid" -> "Payment Completed"
                    else -> "PAY NOW (NGN ${booking.amount})"
                }

                // Original cancel button
                btnCancel.visibility = if (booking.status == "pending" || booking.status == "accepted") View.VISIBLE else View.GONE

                // Original details button
                btnDetails.visibility = View.VISIBLE

                // Inside bind() function - AFTER btnDetails initialization
                binding.btnViewTechnician.visibility = if (!booking.technicianId.isNullOrEmpty()) View.VISIBLE else View.GONE
                binding.btnViewTechnician.setOnClickListener {
                    val intent = Intent(binding.root.context, TechnicianProfileActivity::class.java).apply {
                        putExtra("TECHNICIAN_ID", booking.technicianId)
                    }
                    binding.root.context.startActivity(intent)
                }



                // TEMPORARY: Manual payment button
                btnMarkPaid.visibility = if (booking.paymentStatus != "paid") View.VISIBLE else View.GONE

                // Click listeners
                btnPay.setOnClickListener {
                    if (booking.technicianAssigned && !booking.technicianId.isNullOrEmpty()) {
                        onPayClick(booking)
                    } else {
                        Toast.makeText(
                            binding.root.context,
                            "No technician assigned yet",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                btnCancel.setOnClickListener { onCancelClick(booking.id ?: "") }
                btnDetails.setOnClickListener { onDetailsClick(booking) }
                btnMarkPaid.setOnClickListener {
                    val context = binding.root.context
                    val intent = Intent(context, PaymentActivity::class.java).apply {
                        putExtra("BOOKING_EXTRA", booking)
                        putExtra("MANUAL_PAYMENT", true)
                    }
                    context.startActivity(intent)
                }

            }
        }

        private fun toggleButtonsVisibility(bookingId: String) {
            if (expandedItems.contains(bookingId)) {
                expandedItems.remove(bookingId)
            } else {
                expandedItems.add(bookingId)
            }
            notifyItemChanged(adapterPosition)
        }

        private fun showManualPaymentDialog(booking: Booking) {
            AlertDialog.Builder(binding.root.context)
                .setTitle("Developer Override")
                .setMessage("Mark this booking as paid for demonstration purposes?")
                .setPositiveButton("Mark Paid") { _, _ ->
                    manualPaymentUpdate(booking)
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        private fun manualPaymentUpdate(booking: Booking) {
            binding.btnMarkPaid.apply {
                text = "Processing..."
                isEnabled = false
            }

            val updates = mapOf<String, Any>(
                "paymentStatus" to "paid",
                "status" to "confirmed",
                "updatedAt" to FieldValue.serverTimestamp()
            )



            Firebase.firestore.collection("bookings").document(booking.id ?: return)
                .update(updates)
                .addOnSuccessListener {
                    binding.btnMarkPaid.visibility = View.GONE
                    Toast.makeText(
                        binding.root.context,
                        "Status updated to Paid",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                .addOnFailureListener { e ->
                    binding.btnMarkPaid.apply {
                        text = "Mark as Paid"
                        isEnabled = true
                    }
                    Toast.makeText(
                        binding.root.context,
                        "Update failed: ${e.localizedMessage}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
        }


    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BookingViewHolder {
        val binding = ItemBookingBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return BookingViewHolder(binding)
    }

    override fun onBindViewHolder(holder: BookingViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    fun updateBooking(updatedBooking: Booking) {
        val currentList = currentList.toMutableList()
        val index = currentList.indexOfFirst { it.id == updatedBooking.id }
        if (index != -1) {
            currentList[index] = updatedBooking
            submitList(currentList)
        }
    }

    class BookingDiffCallback : DiffUtil.ItemCallback<Booking>() {
        override fun areItemsTheSame(oldItem: Booking, newItem: Booking): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Booking, newItem: Booking): Boolean {
            return oldItem == newItem
        }
    }
}