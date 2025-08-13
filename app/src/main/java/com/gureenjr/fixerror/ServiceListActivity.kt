package com.gureenjr.fixerror

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase

class ServiceListActivity : AppCompatActivity() {

    private val db = Firebase.firestore
    private lateinit var recyclerView: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_service_list)

        recyclerView = findViewById(R.id.rvServices)
        recyclerView.layoutManager = LinearLayoutManager(this)

        fetchServices()
    }

    private fun fetchServices() {
        db.collection("services").get()
            .addOnSuccessListener { documents ->
                val services = documents.map { doc ->
                    val name = doc.getString("name") ?: "Unnamed Service"
                    val description = doc.getString("description") ?: "No description available"
                    android.util.Log.d("ServiceFetch", "Fetched service: $name, desc: $description")
                    HomeService(doc.id, name, description)
                }
                setupAdapter(services)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error loading services: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }


    private fun setupAdapter(services: List<HomeService>) {
        val adapter = ServiceAdapter(services) { selectedService ->
            // Launch BookingActivity with selected service
            Intent(this, BookingActivity::class.java).apply {
                putExtra("SELECTED_SERVICE", selectedService.name)
            }.also { startActivity(it) }
        }
        recyclerView.adapter = adapter
    }
}