package com.gureenjr.fixerror

import android.app.ProgressDialog
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.*
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase

class RegisterActivity : AppCompatActivity() {

    private val TAG = "RegisterActivity"
    private val auth = Firebase.auth
    private val db = Firebase.firestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        val etRegEmail = findViewById<EditText>(R.id.etRegEmail)
        val etRegPassword = findViewById<EditText>(R.id.etRegPassword)
        val etConfirmPassword = findViewById<EditText>(R.id.etConfirmPassword)
        val etName = findViewById<EditText>(R.id.etName) // Add this line
        val radioGroup = findViewById<RadioGroup>(R.id.radioUserType)
        val btnRegister = findViewById<Button>(R.id.btnRegister)

        btnRegister.setOnClickListener {
            val email = etRegEmail.text.toString().trim()
            val password = etRegPassword.text.toString().trim()
            val confirmPassword = etConfirmPassword.text.toString().trim()
            val name = etName.text.toString().trim() // Add this line
            val userType = when (radioGroup.checkedRadioButtonId) {
                R.id.radioHomeowner -> "homeowner"
                R.id.radioTechnician -> "technician"
                else -> ""
            }
            val userData = hashMapOf(
                "email" to email,
                "userType" to userType,
                "name" to name, // Make sure this is included
                "createdAt" to FieldValue.serverTimestamp(),
                "status" to "active"
            )

            if (validateInputs(etRegEmail, etRegPassword, etConfirmPassword, userType, etName)) { // Updated
                val progressDialog = ProgressDialog(this).apply {
                    setMessage("Creating account...")
                    setCancelable(false)
                    show()
                }

                auth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener { authTask ->
                        if (authTask.isSuccessful) {
                            val userId = auth.currentUser?.uid ?: run {
                                progressDialog.dismiss()
                                showToast("Authentication error: No user ID")
                                return@addOnCompleteListener
                            }

                            val userData = hashMapOf(
                                "email" to email,
                                "userType" to userType,
                                "name" to name, // Add this line
                                "createdAt" to FieldValue.serverTimestamp(),
                                "status" to "active"
                            )

                            db.collection("users").document(userId)
                                .set(userData)
                                .addOnCompleteListener { firestoreTask ->
                                    progressDialog.dismiss()
                                    if (firestoreTask.isSuccessful) {
                                        showToast("Registration successful!")
                                        startActivity(Intent(this, LoginActivity::class.java))
                                        finish()
                                    } else {
                                        showToast("Profile setup failed")
                                        Log.e(TAG, "Firestore error", firestoreTask.exception)
                                    }
                                }
                        } else {
                            progressDialog.dismiss()
                            showToast("Registration failed: ${authTask.exception?.message}")
                            Log.e(TAG, "Auth error", authTask.exception)
                        }
                    }
            }
        }
    }

    private fun showToast(message: String) {
        runOnUiThread {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun validateInputs(
        emailField: EditText,
        passwordField: EditText,
        confirmPasswordField: EditText,
        userType: String,
        nameField: EditText // Add this parameter
    ): Boolean {
        val email = emailField.text.toString().trim()
        val password = passwordField.text.toString().trim()
        val confirmPassword = confirmPasswordField.text.toString().trim()
        val name = nameField.text.toString().trim() // Add this line
        if (name.isEmpty()) {
            nameField.error = "Full name is required"
            return false
        }

        return when {
            name.isEmpty() -> { nameField.error = "Name required"; false }
            email.isEmpty() -> { emailField.error = "Email required"; false }
            !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> { emailField.error = "Invalid email"; false }
            password.isEmpty() -> { passwordField.error = "Password required"; false }
            password.length < 6 -> { passwordField.error = "Min 6 characters"; false }
            confirmPassword.isEmpty() -> { confirmPasswordField.error = "Confirm password"; false }
            password != confirmPassword -> { confirmPasswordField.error = "Passwords mismatch"; false }
            userType.isEmpty() -> { showToast("Select user type"); false }
            else -> true
        }
    }
}