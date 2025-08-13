package com.gureenjr.fixerror

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import com.google.firebase.Timestamp

import java.util.*

class BookingAdapter(
    private val onClick: (Booking) -> Unit
) : ListAdapter<Booking, BookingAdapter.BookingViewHolder>(BookingDiffCallback()) {

    class BookingViewHolder(itemView: View, private val onClick: (Booking) -> Unit) :
        RecyclerView.ViewHolder(itemView) {
        private val tvService: TextView = itemView.findViewById(R.id.tvService)
        private val tvDateTime: TextView = itemView.findViewById(R.id.tvDateTime)
        private val tvStatus: TextView = itemView.findViewById(R.id.tvStatus)
        private val btnDetails: Button = itemView.findViewById(R.id.btnDetails)
        private var currentBooking: Booking? = null

        init {
            btnDetails.setOnClickListener {
                currentBooking?.let { booking ->
                    onClick(booking)
                }
            }

            // Optional: Keep itemView click listener if needed
            itemView.setOnClickListener {
                currentBooking?.let { booking ->
                    onClick(booking)
                }
            }
        }

        fun bind(booking: Booking) {
            currentBooking = booking
            tvService.text = booking.service

            val dateTime = booking.createdAt?.let { createdDate ->
                SimpleDateFormat("MMM dd, yyyy 'at' hh:mm a", Locale.getDefault()).format(createdDate)
            } ?: "${booking.date} at ${booking.time}"


            tvDateTime.text = dateTime

            val statusText = when (booking.status) {
                "pending" -> "Pending Technician"
                "accepted" -> if (booking.paymentStatus == "paid") "Paid - Ready for Service" else "Awaiting Payment"
                "completed" -> "Service Completed"
                else -> booking.status
            }
            tvStatus.text = statusText
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BookingViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_booking, parent, false)
        return BookingViewHolder(view, onClick)
    }

    override fun onBindViewHolder(holder: BookingViewHolder, position: Int) {
        holder.bind(getItem(position))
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