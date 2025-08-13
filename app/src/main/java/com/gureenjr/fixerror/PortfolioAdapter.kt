package com.gureenjr.fixerror

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.gureenjr.fixerror.R
import android.util.Log

class PortfolioAdapter(private val images: List<String>) :
    RecyclerView.Adapter<PortfolioAdapter.ViewHolder>() {

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val imageView: ImageView = itemView.findViewById(R.id.imageView)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_portfolio_image, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val base64 = images[position]
        try {
            val bitmap = ImageUtils.base64ToBitmap(base64)
            holder.imageView.setImageBitmap(bitmap)
        } catch (e: Exception) {
            Log.e("PortfolioAdapter", "Error loading image", e)
            holder.imageView.setImageResource(R.drawable.ic_broken_image)
        }
    }

    override fun getItemCount() = images.size
}