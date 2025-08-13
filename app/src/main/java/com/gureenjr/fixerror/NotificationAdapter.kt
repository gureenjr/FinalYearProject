package com.gureenjr.fixerror.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.gureenjr.fixerror.R
import com.gureenjr.fixerror.models.NotificationModel
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.*

class NotificationAdapter(

    private var notifications: MutableList<NotificationModel>
) : RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder>() {

    fun setNotifications(newList: List<NotificationModel>) {
        notifications = newList.toMutableList()
        notifyDataSetChanged()
    }

    fun removeAt(position: Int): NotificationModel {
        val removed = notifications.removeAt(position)
        notifyItemRemoved(position)
        return removed
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NotificationViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notification, parent, false)
        return NotificationViewHolder(view)
    }

    override fun getItemCount(): Int = notifications.size

    override fun onBindViewHolder(holder: NotificationViewHolder, position: Int) {
        holder.bind(notifications[position])
    }

    inner class NotificationViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val title = itemView.findViewById<TextView>(R.id.notificationTitle)
        private val body = itemView.findViewById<TextView>(R.id.notificationBody)
        private val time = itemView.findViewById<TextView>(R.id.notificationTime)

        fun bind(notification: NotificationModel) {
            title.text = notification.title ?: when (notification.type) {
                "booking_request" -> "New Booking Request"
                "payment_made" -> "Payment Received"
                "job_completed" -> "Job Completed"
                else -> "FixError Notification"
            }
            body.text = notification.body ?: notification.message
            time.text = notification.timestamp?.let {
                val date = (notification.timestamp as? Timestamp)?.toDate()
                date?.let { formatFriendlyTime(it) } ?: ""
            } ?: ""
        }


    }
    fun updateList(newList: List<NotificationModel>) {
        notifications.clear()
        notifications.addAll(newList)
        notifyDataSetChanged()
    }
    fun restoreAt(position: Int, item: NotificationModel) {
        notifications.add(position, item)
        notifyItemInserted(position)
    }
    private fun formatFriendlyTime(date: Date): String {
        val now = Date()
        val diff = now.time - date.time
        val minutes = diff / (60 * 1000)
        val hours = diff / (60 * 60 * 1000)

        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "$minutes min${if (minutes > 1) "s" else ""} ago"
            android.text.format.DateUtils.isToday(date.time) ->
                "Today at ${SimpleDateFormat("hh:mm a", Locale.getDefault()).format(date)}"
            else -> SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(date)
        }
    }



}
