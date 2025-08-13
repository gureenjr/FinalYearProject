package com.gureenjr.fixerror

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.google.firebase.messaging.ktx.messaging
import com.gureenjr.fixerror.services.NotificationListActivity

class MainActivity : AppCompatActivity() {
    private val TAG = "MainActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val auth = Firebase.auth
        val db = Firebase.firestore

        val tvWelcome = findViewById<TextView>(R.id.tvWelcome)
        val tvUserType = findViewById<TextView>(R.id.tvUserType)
        val ivNotifications = findViewById<ImageView>(R.id.ivNotifications)
        val tvNotificationCount = findViewById<TextView>(R.id.tvNotificationCount)

        ivNotifications.setOnClickListener {
            startActivity(Intent(this, NotificationListActivity::class.java))
        }

        // TEMP: Show a dummy count for testing
        updateNotificationCount(3)

        // Initialize FCM token
        initializeFcmTopics()

        // Load user data
        auth.currentUser?.uid?.let { userId ->
            db.collection("users").document(userId).get()
                .addOnSuccessListener { doc ->
                    val userType = doc.getString("userType") ?: run {
                        Toast.makeText(this, "User type not found", Toast.LENGTH_SHORT).show()
                        return@addOnSuccessListener
                    }
                    val name = doc.getString("name") ?: "User"
                    val skills = doc.getString("skills")
                    val profileImageUrl = doc.getString("profileImageUrl")

                    // 👤 Load profile image
                    val imgUserProfile = findViewById<ImageView>(R.id.imgUserProfile)
                    if (!profileImageUrl.isNullOrEmpty()) {
                        Glide.with(this)
                            .load(profileImageUrl)
                            .placeholder(R.drawable.ic_profile_placeholder)
                            .error(R.drawable.ic_profile_placeholder)
                            .into(imgUserProfile)
                    }

                    // Update welcome message
                    tvWelcome.text = "Welcome, $name!"
                    tvUserType.text = "You are logged in as $userType 😊"

                    MyFirebaseMessagingService.subscribeToTopics(userType, skills)

                    if (doc.getBoolean("profileComplete") != true) {
                        redirectToProfileSetup(userType)
                    } else {
                        handleUserType(userType)
                    }
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Error loading user data", e)
                    Toast.makeText(this, "Failed to load profile", Toast.LENGTH_SHORT).show()
                }
        }
    }

    fun onBrowseServicesClicked(view: View) {
        startActivity(Intent(this, ServiceListActivity::class.java))
    }

    fun onViewBookingsClicked(view: View) {
        Firebase.auth.currentUser?.uid?.let { uid ->
            Firebase.firestore.collection("users").document(uid).get()
                .addOnSuccessListener { doc ->
                    when (doc.getString("userType")) {
                        "homeowner" -> startActivity(Intent(this, HomeownerBookingsActivity::class.java))
                        "technician" -> startActivity(Intent(this, TechnicianDashboardActivity::class.java))
                    }
                }
        }
    }

    fun onEditProfileClicked(view: View) {
        val uid = Firebase.auth.currentUser?.uid ?: return
        Firebase.firestore.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val userType = doc.getString("userType") ?: "homeowner"
                startActivity(Intent(this, ProfileSetupActivity::class.java).apply {
                    putExtra("userType", userType)
                    putExtra("isEditing", true)
                })
            }
    }

    fun onLogoutClicked(view: View) {
        Firebase.messaging.unsubscribeFromTopic("technicians_all")
        Firebase.messaging.unsubscribeFromTopic("homeowners")
        Firebase.auth.signOut()
        startActivity(Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK
        })
        finish()
    }

    private fun handleUserType(userType: String) {
        val browseServicesLayout = findViewById<LinearLayout>(R.id.browseServicesLayout)
        val tvBrowseLabel = findViewById<TextView>(R.id.tvBookingsLabel)
        val tvMyBookingsLabel = findViewById<TextView>(R.id.tvMyBookingsLabel)

        when (userType) {
            "technician" -> {
                browseServicesLayout.visibility = View.GONE
                tvMyBookingsLabel.text = "My Bookings"
            }
            "homeowner" -> {
                browseServicesLayout.visibility = View.VISIBLE
                tvBrowseLabel.text = "Browse Services"
                tvMyBookingsLabel.text = "My Bookings"
            }
        }
    }

    private fun redirectToProfileSetup(userType: String) {
        startActivity(Intent(this, ProfileSetupActivity::class.java).apply {
            putExtra("userType", userType)
        })
        finish()
    }

    private fun initializeFcmTopics() {
        Firebase.messaging.token.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                Log.d(TAG, "Current FCM token: ${task.result}")
            }
        }
    }

    private fun updateNotificationCount(count: Int) {
        val tvNotificationCount = findViewById<TextView>(R.id.tvNotificationCount)
        tvNotificationCount.visibility = if (count > 0) View.VISIBLE else View.GONE
        tvNotificationCount.text = count.toString()
    }

    override fun onResume() {
        super.onResume()
        intent.extras?.let { extras ->
            if (extras.containsKey("notification_booking_id")) {
                val bookingId = extras.getString("notification_booking_id")
                val serviceType = extras.getString("notification_service_type")
                startActivity(Intent(this, TechnicianDashboardActivity::class.java).apply {
                    putExtra("bookingId", bookingId)
                    putExtra("serviceType", serviceType)
                })
            }
        }
    }
}
