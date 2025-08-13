package com.gureenjr.fixerror

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.messaging.ktx.messaging
import com.gureenjr.fixerror.databinding.ActivityBookingBinding
import java.util.*
import android.app.Activity
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts


data class Technician(val id: String, val name: String) {
    override fun toString(): String = name
}

class BookingActivity : AppCompatActivity() {
    private val TAG = "BookingActivity"
    private val bookingTimeout = Handler(Looper.getMainLooper())
    private lateinit var connectivityManager: ConnectivityManager
    private lateinit var binding: ActivityBookingBinding

    private lateinit var spinnerTechnicians: Spinner
    private lateinit var btnSelectDateTime: Button
    private lateinit var etAddress: EditText
    private lateinit var etProblemDescription: EditText
    private lateinit var btnSubmit: Button
    private lateinit var progressDialog: AlertDialog

    private lateinit var btnUploadPhoto: Button
    private lateinit var imgProblemPreview: ImageView
    private var selectedImageUri: Uri? = null


    private var selectedDate = ""
    private var selectedTime = ""
    private val db = Firebase.firestore
    private var preselectedService: String? = null

    // Service pricing map
    private val servicePrices = mapOf(
        "Plumbing" to 5000.0,
        "Electrical" to 7000.0,
        "Carpentry" to 6000.0,
        "Painting" to 4500.0
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBookingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager

        spinnerTechnicians = binding.spinnerTechnicians
        btnSelectDateTime = binding.btnSelectDateTime
        etAddress = binding.etAddress
        etProblemDescription = binding.etProblemDescription
        btnSubmit = binding.btnSubmitBooking
        btnUploadPhoto = binding.btnUploadPhoto
        imgProblemPreview = binding.imgProblemPreview

        // Image picker setup
        val imagePickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            uri?.let {
                selectedImageUri = it
                imgProblemPreview.visibility = View.VISIBLE
                imgProblemPreview.setImageURI(it)
            }
        }

        btnUploadPhoto.setOnClickListener {
            imagePickerLauncher.launch("image/*")
        }


        binding.btnViewTechnicianProfile.setOnClickListener {
            val selectedTechnician = spinnerTechnicians.selectedItem as? Technician
            selectedTechnician?.let { tech ->
                val intent = Intent(this, TechnicianProfileActivity::class.java).apply {
                    putExtra("TECHNICIAN_ID", tech.id)
                }
                startActivity(intent)
            } ?: run {
                Toast.makeText(this, "Select a technician first", Toast.LENGTH_SHORT).show()
            }
        }

        // Setup progress dialog
        progressDialog = AlertDialog.Builder(this).apply {
            setMessage("Processing booking...")
            setView(ProgressBar(this@BookingActivity).apply {
                setPadding(64, 64, 64, 64)
            })
            setCancelable(false)
        }.create()

        preselectedService = intent.getStringExtra("SELECTED_SERVICE")
        if (preselectedService != null) {
            // Show selected service
            binding.cardServiceInfo.visibility = View.VISIBLE
            binding.tvSelectedServiceName.text = preselectedService
            binding.spinnerServices.visibility = View.GONE

            // Load technicians for preselected service
            loadTechnicians(preselectedService!!)

        } else {
            // No preselected service — show spinner, hide card
            binding.cardServiceInfo.visibility = View.GONE
            binding.spinnerServices.visibility = View.VISIBLE

            // Load services into spinner
            loadServices()

            // Service spinner selection listener
            binding.spinnerServices.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    val service = parent?.getItemAtPosition(position).toString()
                    if (service != "Select a service") {
                        loadTechnicians(service)
                    }
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }


        // Load services again in case spinner is shown
        loadServices()

        binding.spinnerServices.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val service = parent?.getItemAtPosition(position).toString()
                if (service != "Select a service") {
                    loadTechnicians(service)
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        btnSelectDateTime.setOnClickListener { showDateTimePicker() }
        btnSubmit.setOnClickListener { submitBooking() }
    }

    private fun loadServices() {
        val services = listOf("Plumbing", "Electrical", "Carpentry", "Painting")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, services)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerServices.adapter = adapter
    }

    private fun showDateTimePicker() {
        val calendar = Calendar.getInstance()
        DatePickerDialog(this, { _, year, month, day ->
            selectedDate = "$day/${month + 1}/$year"
            TimePickerDialog(this, { _, hour, minute ->
                selectedTime = String.format("%02d:%02d", hour, minute)
                btnSelectDateTime.text = "$selectedDate at $selectedTime"
            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun isOnline(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            val network = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } else {
            @Suppress("DEPRECATION")
            connectivityManager.activeNetworkInfo?.isConnectedOrConnecting == true
        }
    }

    private fun submitBooking() {
        Log.d(TAG, "Starting booking submission")

        val selectedService = preselectedService ?: binding.spinnerServices.selectedItem.toString()

        val user = Firebase.auth.currentUser
        if (user == null) {
            Toast.makeText(this, "Please login first", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        if (!isOnline()) {
            Toast.makeText(this, "No internet connection", Toast.LENGTH_SHORT).show()
            return
        }

        val address = etAddress.text.toString().trim()
        val problemDescription = etProblemDescription.text.toString().trim()

        if (selectedDate.isEmpty() || address.isEmpty() || problemDescription.isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
            return
        }

        if (spinnerTechnicians.selectedItem == null) {
            Toast.makeText(this, "Please select a technician", Toast.LENGTH_SHORT).show()
            return
        }

        progressDialog.show()

        val amount = servicePrices[selectedService] ?: 4000.0
        val selectedTechnician = spinnerTechnicians.selectedItem as Technician
        val selectedTechnicianId = selectedTechnician.id

        val booking = hashMapOf(
            "service" to selectedService,
            "date" to selectedDate,
            "time" to selectedTime,
            "address" to address,
            "problemDescription" to problemDescription,
            "status" to "pending",
            "userId" to user.uid,
            "userEmail" to user.email,
            "createdAt" to FieldValue.serverTimestamp(),
            "technicianAssigned" to true,
            "technicianId" to selectedTechnicianId,
            "paymentStatus" to "unpaid",
            "amount" to amount,
            "paymentIntentId" to null,
            "problemPhotoUri" to selectedImageUri?.toString()
        )

        bookingTimeout.postDelayed({
            if (progressDialog.isShowing) {
                progressDialog.dismiss()
                Toast.makeText(this, "Request timed out", Toast.LENGTH_SHORT).show()
            }
        }, 10000)

        db.collection("bookings").add(booking)
            .addOnSuccessListener { documentReference ->
                Log.d(TAG, "Booking saved with ID: ${documentReference.id}")

                sendTechnicianNotification(
                    bookingId = documentReference.id,
                    serviceType = selectedService,
                    address = address,
                    problemDescription = problemDescription
                )
                // Save notification for technician in Firestore
                val notification = hashMapOf(
                    "recipientId" to selectedTechnicianId,
                    "type" to "booking_request",
                    "message" to "You have a new $selectedService request from a homeowner.",
                    "timestamp" to FieldValue.serverTimestamp(),
                    "bookingId" to documentReference.id,
                    "serviceType" to selectedService,
                    "read" to false
                )

                db.collection("notification").add(notification)
                    .addOnSuccessListener { Log.d(TAG, "Notification saved for technician") }
                    .addOnFailureListener { e -> Log.e(TAG, "Failed to save technician notification", e) }


                progressDialog.dismiss()
                Toast.makeText(this, "Booking confirmed!", Toast.LENGTH_SHORT).show()
                setResult(RESULT_OK)
                finish()
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error saving booking", e)
                progressDialog.dismiss()
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun loadTechnicians(serviceType: String) {
        db.collection("users")
            .whereEqualTo("userType", "technician")
            .whereEqualTo("skills", serviceType)
            .get()
            .addOnSuccessListener { result ->
                val technicians = result.documents.map { doc ->
                    Technician(
                        id = doc.id,
                        name = doc.getString("name") ?: "Technician ${doc.id.take(4)}"
                    )
                }

                if (technicians.isEmpty()) {
                    Toast.makeText(this, "No technicians available for $serviceType", Toast.LENGTH_SHORT).show()
                }

                setupTechnicianSpinner(technicians)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error loading technicians", e)
                Toast.makeText(this, "Failed to load technicians", Toast.LENGTH_SHORT).show()
            }
    }

    private fun setupTechnicianSpinner(technicians: List<Technician>) {
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, technicians)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerTechnicians.adapter = adapter
    }

    private fun sendTechnicianNotification(
        bookingId: String,
        serviceType: String,
        address: String,
        problemDescription: String
    ) {
        val message = mapOf(
            "title" to "New $serviceType Request",
            "body" to "$address\n$problemDescription",
            "bookingId" to bookingId,
            "serviceType" to serviceType,
            "amount" to (servicePrices[serviceType] ?: 4000.0).toString()
        )

        Firebase.messaging.send(RemoteMessage.Builder("$packageName@fcm.googleapis.com")
            .setMessageId(bookingId)
            .setData(message)
            .build())

        Log.d(TAG, "Notification sent for booking $bookingId")
    }
}
