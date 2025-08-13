package com.gureenjr.fixerror

import ReviewsAdapter
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.DocumentSnapshot
import com.gureenjr.fixerror.databinding.ActivityTechnicianProfileBinding
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import androidx.recyclerview.widget.LinearLayoutManager

class TechnicianProfileActivity : AppCompatActivity() {
    private lateinit var binding: ActivityTechnicianProfileBinding
    private val db = Firebase.firestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTechnicianProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val technicianId = intent.getStringExtra("TECHNICIAN_ID") ?: run {
            Toast.makeText(this, "Technician ID missing", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadTechnicianProfile(technicianId)
    }

    private fun loadTechnicianProfile(technicianId: String) {
        binding.progressBar.visibility = View.VISIBLE

        db.collection("users").document(technicianId).get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    bindProfileData(document)
                } else {
                    Toast.makeText(this, "Profile not found", Toast.LENGTH_SHORT).show()
                    finish()
                }
                binding.progressBar.visibility = View.GONE
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile", Toast.LENGTH_SHORT).show()
                Log.e("ProfileActivity", "Error loading profile", e)
                finish()
            }
    }

    private fun bindProfileData(document: DocumentSnapshot) {
        binding.tvName.text = document.getString("name") ?: "No name"
        binding.tvExperience.text = "Experience: ${document.getString("experience") ?: "0"} years"
        binding.tvLocation.text = document.getString("location") ?: "Location not specified"
        binding.tvAbout.text = document.getString("about") ?: "No description provided"

        // Load services
        val service = document.getString("skills") ?: "No services"
        val servicesList = listOf(service)
        val servicesAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, servicesList)
        binding.listServices.adapter = servicesAdapter

        // Load profile image
        document.getString("profileImageBase64")?.takeIf { it.isNotEmpty() }?.let { base64 ->
            try {
                val bitmap = ImageUtils.base64ToBitmap(base64)
                binding.ivProfile.setImageBitmap(bitmap)
            } catch (e: Exception) {
                Log.e("ProfileActivity", "Error loading profile image", e)
                // Use your existing ic_image_placeholder for missing profile images
                binding.ivProfile.setImageResource(R.drawable.ic_image_placeholder)
            }
        } ?: run {
            // Show placeholder if no image exists
            binding.ivProfile.setImageResource(R.drawable.ic_image_placeholder)
        }

        // Load portfolio images
        val portfolioImages = document.get("portfolioImages") as? List<String> ?: emptyList()
        val portfolioAdapter = PortfolioAdapter(portfolioImages)
        binding.recyclerPortfolio.layoutManager = LinearLayoutManager(
            this, LinearLayoutManager.HORIZONTAL, false
        )
        binding.recyclerPortfolio.adapter = portfolioAdapter
        loadReviews(document.id)

    }
    private fun loadReviews(technicianId: String) {
        db.collection("reviews")
            .whereEqualTo("technicianId", technicianId)
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { result ->
                val reviews = result.documents.mapNotNull { doc ->
                    try {
                        Review(
                            userId = doc.getString("userId") ?: "",
                            technicianId = doc.getString("technicianId") ?: "",
                            bookingId = doc.getString("bookingId") ?: "",
                            rating = doc.getDouble("rating") ?: 0.0,
                            text = doc.getString("text") ?: "",
                            timestamp = doc.getDate("timestamp")
                        )
                    } catch (e: Exception) {
                        null
                    }
                }

                val adapter = ReviewsAdapter(reviews)
                binding.recyclerReviews.layoutManager = LinearLayoutManager(this)
                binding.recyclerReviews.adapter = adapter

                if (reviews.isEmpty()) {
                    binding.tvReviewsTitle.text = "No reviews yet"
                }
            }
            .addOnFailureListener { e ->
                Log.e("TechnicianProfile", "Failed to load reviews", e)
                Toast.makeText(this, "Could not load reviews", Toast.LENGTH_SHORT).show()
            }
    }

}