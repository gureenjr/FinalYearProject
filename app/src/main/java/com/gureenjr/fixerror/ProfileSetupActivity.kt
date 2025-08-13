package com.gureenjr.fixerror

import android.app.ProgressDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.gureenjr.fixerror.databinding.ActivityProfileSetupBinding
import java.util.Locale

class ProfileSetupActivity : AppCompatActivity() {

    private val TAG = "ProfileSetupActivity"
    private val db = Firebase.firestore
    private val auth = Firebase.auth
    private lateinit var binding: ActivityProfileSetupBinding
    private val currentServices = mutableListOf<ServiceOffering>()
    private var selectedProfileImageUri: Uri? = null
    private val portfolioImageUris = mutableListOf<Uri>()
    private var minPrice: Double = 0.0
    private var maxPrice: Double = 0.0

    companion object {
        private const val MAX_PROFILE_IMAGE_SIZE_KB = 200
        private const val MAX_PORTFOLIO_IMAGES = 5
    }

    // Activity result launchers
    private val profileImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.data?.let { uri ->
                selectedProfileImageUri = uri
                Glide.with(this)
                    .load(uri)
                    .into(binding.ivProfilePreview)
            }
        }
    }

    private val portfolioImagesLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.let { data ->
                if (data.clipData != null) {
                    val count = data.clipData!!.itemCount
                    for (i in 0 until count) {
                        data.clipData!!.getItemAt(i).uri?.let { uri ->
                            portfolioImageUris.add(uri)
                        }
                    }
                } else {
                    data.data?.let { uri ->
                        portfolioImageUris.add(uri)
                    }
                }
                updatePortfolioPreview()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val userType = intent.getStringExtra("userType") ?: run {
            showErrorAndFinish("Invalid user type")
            return
        }

        val isEditing = intent.getBooleanExtra("isEditing", false)

        setupUI(userType, isEditing)

        // ADD SAVE BUTTON LISTENER
        binding.btnSaveProfile.setOnClickListener {
            when (userType.lowercase(Locale.getDefault())) {
                "technician" -> saveTechnicianProfile(isEditing)
                "homeowner" -> saveHomeownerProfile(isEditing)
                else -> showToast("Invalid user type")
            }
        }
        val adapter = ArrayAdapter.createFromResource(
            this,
            R.array.skills_array,
            android.R.layout.simple_spinner_item
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            binding.spinnerSkills.adapter = this
        }

        // LOAD EXISTING PROFILE IF EDITING
        if (isEditing) {
            val adapter = ArrayAdapter.createFromResource(
                this,
                R.array.skills_array,
                android.R.layout.simple_spinner_item
            ).also {
                it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                binding.spinnerSkills.adapter = it
            }
            loadExistingProfile(userType, adapter)
        }
    }

    private fun setupUI(userType: String, isEditing: Boolean) {
        binding.btnSaveProfile.text = if (isEditing) "Update Profile" else "Save Profile"

        // FIX USER TYPE COMPARISON
        when (userType.lowercase(Locale.getDefault())) {
            "technician" -> showTechnicianFields()
            "homeowner" -> showHomeownerFields()
            else -> showErrorAndFinish("Invalid user type")
        }

        // Show phone number for both user types
        binding.tvPhoneLabel.visibility = View.VISIBLE
        binding.etPhone.visibility = View.VISIBLE
    }

    private fun setupImageSelection() {
        binding.btnSelectProfileImage.setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            profileImageLauncher.launch(intent)
        }

        binding.btnAddPortfolioImage.setOnClickListener {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            portfolioImagesLauncher.launch(intent)
        }
    }

    private fun updatePortfolioPreview() {
        binding.containerPortfolioPreview.removeAllViews()
        portfolioImageUris.forEachIndexed { index, uri ->
            val imageView = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(120, 120).apply {
                    marginEnd = 8
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
                setOnClickListener {
                    // Confirm deletion
                    showDeleteConfirmationDialog(index)
                }
            }
            Glide.with(this)
                .load(uri)
                .into(imageView)
            binding.containerPortfolioPreview.addView(imageView)
        }
    }

    private fun showDeleteConfirmationDialog(index: Int) {
        val builder = androidx.appcompat.app.AlertDialog.Builder(this)
        builder.setTitle("Remove Image")
            .setMessage("Do you want to remove this image from your portfolio?")
            .setPositiveButton("Yes") { _, _ ->
                portfolioImageUris.removeAt(index)
                updatePortfolioPreview()
            }
            .setNegativeButton("No", null)
            .show()
    }



    private fun saveHomeownerProfile(isEditing: Boolean) {
        val address = binding.etAddress.text.toString().trim().takeIf { it.isNotEmpty() } ?: run {
            showToast("Address is required")
            return
        }

        val phone = binding.etPhone.text.toString().trim().takeIf { it.isNotEmpty() } ?: run {
            showToast("Phone number is required")
            return
        }

        val name = binding.etName.text.toString().trim().takeIf { it.isNotEmpty() } ?: run {
            showToast("Full name is required")
            return
        }

        val email = binding.etEmail.text.toString().trim().takeIf { it.isNotEmpty() } ?: run {
            showToast("Email is required")
            return
        }

        val profileData = hashMapOf(
            "userType" to "homeowner",
            "name" to name,
            "email" to email,
            "address" to address,
            "phone" to phone,
            "profileComplete" to true
        )

        saveProfileToFirestore(profileData, isEditing)
    }


    private fun saveTechnicianProfile(isEditing: Boolean) {
        val experience = binding.etExperience.text.toString().trim().takeIf { it.isNotEmpty() } ?: run {
            showToast("Experience is required")
            return
        }

        val location = binding.etLocation.text.toString().trim().takeIf { it.isNotEmpty() } ?: run {
            showToast("Location is required")
            return
        }

        val about = binding.etAbout.text.toString().trim()

        val selectedSkill = binding.spinnerSkills.selectedItem?.toString() ?: run {
            showToast("Please select a skill")
            return
        }

        val minPrice = binding.etMinPrice.text.toString().toDoubleOrNull() ?: run {
            showToast("Enter minimum price")
            return
        }
        val maxPrice = binding.etMaxPrice.text.toString().toDoubleOrNull() ?: run {
            showToast("Enter maximum price")
            return
        }

        if (selectedSkill == getString(R.string.select_skill_default)) {
            showToast("Please select a valid skill")
            return
        }

        val phone = binding.etPhone.text.toString().trim().takeIf { it.isNotEmpty() } ?: run {
            showToast("Phone number is required")
            return
        }

        // Show progress dialog
        showProgressDialog("Saving profile...")

        Thread {
            try {
                // Convert profile image to Base64
                val profileImageBase64 = selectedProfileImageUri?.let { uri ->
                    try {
                        contentResolver.openInputStream(uri)?.use { inputStream ->
                            val bitmap = BitmapFactory.decodeStream(inputStream)
                            ImageUtils.bitmapToBase64(bitmap, maxSizeKB = MAX_PROFILE_IMAGE_SIZE_KB)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error converting profile image", e)
                        null
                    }
                }

                // FIX PORTFOLIO IMAGE CONVERSION
                val portfolioImagesBase64 = mutableListOf<String>()
                portfolioImageUris.forEach { uri ->
                    try {
                        contentResolver.openInputStream(uri)?.use { inputStream ->
                            val bitmap = BitmapFactory.decodeStream(inputStream)
                            val base64 = ImageUtils.bitmapToBase64(bitmap, maxSizeKB = MAX_PROFILE_IMAGE_SIZE_KB)
                            portfolioImagesBase64.add(base64)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error converting portfolio image", e)
                    }
                }

                // Prepare profile data
                val profileData = hashMapOf<String, Any>(
                    "userType" to "technician",
                    "skills" to selectedSkill,
                    "experience" to experience,
                    "location" to location,
                    "phone" to phone,
                    "about" to about,
                    "portfolioImages" to portfolioImagesBase64.take(MAX_PORTFOLIO_IMAGES),
                    "profileComplete" to true,
                    "priceRange" to "$minPrice - $maxPrice"
                )

                // Add profile image if available
                profileImageBase64?.let {
                    profileData["profileImageBase64"] = it
                }

                // Save to Firestore
                runOnUiThread {
                    saveProfileToFirestore(profileData, isEditing) {
                        MyFirebaseMessagingService.subscribeToTopics("technician", selectedSkill)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error saving technician profile", e)
                runOnUiThread {
                    dismissProgressDialog()
                    showToast("Error saving profile: ${e.message}")
                }
            }
        }.start()
    }

    private fun saveProfileToFirestore(
        data: Map<String, Any>,
        isEditing: Boolean,
        onSuccess: (() -> Unit)? = null
    ) {
        val userId = auth.currentUser?.uid ?: run {
            showToast("Authentication error")
            dismissProgressDialog()
            return
        }

        db.collection("users").document(userId)
            .set(data, SetOptions.merge())
            .addOnSuccessListener {
                dismissProgressDialog()
                showToast(if (isEditing) "Profile updated!" else "Profile saved!")
                onSuccess?.invoke()
                navigateToMainActivity()
            }
            .addOnFailureListener { e ->
                dismissProgressDialog()
                Log.e(TAG, "Firestore error", e)
                showToast("Failed to save: ${e.message}")
            }
    }

    private fun navigateToMainActivity() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun loadExistingProfile(userType: String, adapter: ArrayAdapter<CharSequence>) {
        // ADD NULL SAFETY CHECK
        if (userType.isBlank()) {
            showToast("User type not available")
            return
        }

        auth.currentUser?.uid?.let { userId ->
            showProgressDialog("Loading profile...")
            db.collection("users").document(userId).get()
                .addOnSuccessListener { doc ->
                    // Load phone number
                    val phone = doc.getString("phone") ?: ""
                    binding.etPhone.setText(phone)

                    if (userType.lowercase(Locale.getDefault()) == "technician") {
                        // Load existing technician data
                        doc.getString("skills")?.let { skill ->
                            val position = adapter.getPosition(skill)
                            if (position >= 0) binding.spinnerSkills.setSelection(position)
                        }
                        doc.getString("priceRange")?.split(" - ")?.let { parts ->
                            if (parts.size == 2) {
                                binding.etMinPrice.setText(parts[0])
                                binding.etMaxPrice.setText(parts[1])
                            }
                        }
                        binding.etExperience.setText(doc.getString("experience") ?: "")
                        binding.etLocation.setText(doc.getString("location") ?: "")
                        binding.etAbout.setText(doc.getString("about") ?: "")

                        // Load profile image from Base64
                        val profileImageBase64 = doc.getString("profileImageBase64")
                        profileImageBase64?.takeIf { it.isNotEmpty() }?.let { base64 ->
                            try {
                                val bitmap = ImageUtils.base64ToBitmap(base64)
                                Glide.with(this)
                                    .load(bitmap)
                                    .into(binding.ivProfilePreview)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error loading profile image", e)
                            }
                        }

                        // Load portfolio images
                        val portfolioImages = doc.get("portfolioImages") as? List<String> ?: emptyList()
                        portfolioImages.forEach { base64 ->
                            try {
                                val bitmap = ImageUtils.base64ToBitmap(base64)
                                val uri = Uri.parse(MediaStore.Images.Media.insertImage(contentResolver, bitmap, "Portfolio", null))
                                portfolioImageUris.add(uri)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error loading portfolio image", e)
                            }
                        }
                        updatePortfolioPreview()
                    } else {
                        // Homeowner data
                        binding.etAddress.setText(doc.getString("address") ?: "")
                        binding.etName.setText(doc.getString("name") ?: "")
                        binding.etEmail.setText(doc.getString("email") ?: "")

                    }
                    dismissProgressDialog()
                }
                .addOnFailureListener { e ->
                    dismissProgressDialog()
                    Log.e(TAG, "Error loading profile", e)
                    showToast("Failed to load profile data")
                }
        }
    }

    private fun showTechnicianFields() {
        binding.tvSkillsLabel.visibility = View.VISIBLE
        binding.spinnerSkills.visibility = View.VISIBLE
        binding.tvExperienceLabel.visibility = View.VISIBLE
        binding.etExperience.visibility = View.VISIBLE
        binding.tvLocationLabel.visibility = View.VISIBLE
        binding.etLocation.visibility = View.VISIBLE
        binding.tvAboutLabel.visibility = View.VISIBLE
        binding.etAbout.visibility = View.VISIBLE
        binding.tvProfilePhotoLabel.visibility = View.VISIBLE
        binding.ivProfilePreview.visibility = View.VISIBLE
        binding.btnSelectProfileImage.visibility = View.VISIBLE
        binding.tvPortfolioLabel.visibility = View.VISIBLE
        binding.btnAddPortfolioImage.visibility = View.VISIBLE
        binding.horizontalScrollViewPortfolio.visibility = View.VISIBLE
        binding.tvPriceRangeLabel.visibility = View.VISIBLE
        binding.layoutPriceRange.visibility = View.VISIBLE
        binding.etMinPrice.visibility = View.VISIBLE
        binding.etMaxPrice.visibility = View.VISIBLE

        // Initialize image selection
        setupImageSelection()
    }

    private fun showHomeownerFields() {
        binding.tvAddressLabel.visibility = View.VISIBLE
        binding.etAddress.visibility = View.VISIBLE
    }

    private var progressDialog: ProgressDialog? = null

    private fun showProgressDialog(message: String) {
        progressDialog?.dismiss()
        progressDialog = ProgressDialog(this).apply {
            setMessage(message)
            setCancelable(false)
            show()
        }
    }

    private fun dismissProgressDialog() {
        progressDialog?.dismiss()
        progressDialog = null
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun showErrorAndFinish(message: String) {
        showToast(message)
        finish()
    }

    // Data class for service offerings
    data class ServiceOffering(
        val serviceType: String,
        val minPrice: Double,
        val maxPrice: Double
    )
}