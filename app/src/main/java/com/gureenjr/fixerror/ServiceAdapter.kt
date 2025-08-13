package com.gureenjr.fixerror

import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView

class ServiceAdapter(
    private val homeServices: List<HomeService>,
    private val onItemClick: (HomeService) -> Unit
) : RecyclerView.Adapter<ServiceAdapter.ServiceViewHolder>() {

    inner class ServiceViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvName: TextView = itemView.findViewById(R.id.tvServiceName)
        val tvDesc: TextView = itemView.findViewById(R.id.tvServiceDesc)

        init {
            itemView.setOnClickListener {
                onItemClick(homeServices[adapterPosition])
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ServiceViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_service, parent, false)
        return ServiceViewHolder(view)
    }

    override fun onBindViewHolder(holder: ServiceViewHolder, position: Int) {


        val service = homeServices[position]
        holder.tvName.text = service.name
        holder.tvDesc.text = service.description ?: "No description available"

        Log.d("ServiceAdapter", "Service: ${service.name}, Desc: ${service.description}")





        // Dynamically set icon based on name
        val iconRes = when (service.name.lowercase()) {
            "plumbing" -> R.drawable.ic_plumbing
            "electrical" -> R.drawable.ic_electrical
            "carpentry" -> R.drawable.ic_carpentry
            "painting" -> R.drawable.ic_painting
            else -> R.drawable.ic_service_placeholder
        }

        holder.itemView.findViewById<ImageView>(R.id.ivServiceIcon).setImageResource(iconRes)


    }


    override fun getItemCount() = homeServices.size
}