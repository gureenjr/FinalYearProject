package com.gureenjr.fixerror

import android.app.ProgressDialog
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.ktx.auth
import com.google.firebase.ktx.Firebase

class LoginActivity : AppCompatActivity() {

    private val TAG = "LoginActivity"
    private val auth = Firebase.auth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        // If user is already logged in, redirect to MainActivity
        if (auth.currentUser != null) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val btnRegister = findViewById<Button>(R.id.btnRegister)

        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (validateInputs(etEmail, etPassword)) {
                val progressDialog = ProgressDialog(this).apply {
                    setMessage("Logging in...")
                    setCancelable(false)
                    show()
                }

                auth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener { task ->
                        progressDialog.dismiss()
                        when {
                            task.isSuccessful -> {
                                Toast.makeText(this, "Login successful!", Toast.LENGTH_SHORT).show()
                                startActivity(Intent(this, MainActivity::class.java))
                                finish()
                            }
                            task.exception is FirebaseAuthInvalidUserException -> {
                                Toast.makeText(this, "Account not found", Toast.LENGTH_SHORT).show()
                            }
                            task.exception is FirebaseAuthInvalidCredentialsException -> {
                                Toast.makeText(this, "Invalid email/password", Toast.LENGTH_SHORT).show()
                            }
                            else -> {
                                Toast.makeText(this, "Login failed: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                                Log.e(TAG, "Login error", task.exception)
                            }
                        }
                    }
            }
        }

        btnRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun validateInputs(emailField: EditText, passwordField: EditText): Boolean {
        val email = emailField.text.toString().trim()
        val password = passwordField.text.toString().trim()

        return when {
            email.isEmpty() -> {
                emailField.error = "Email is required"
                false
            }
            !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                emailField.error = "Enter valid email"
                false
            }
            password.isEmpty() -> {
                passwordField.error = "Password is required"
                false
            }
            password.length < 6 -> {
                passwordField.error = "Password too short (min 6 chars)"
                false
            }
            else -> true
        }
    }
    override fun onDestroy() {
        super.onDestroy()
        // Prevents memory leaks from Firebase listeners
        Firebase.auth.removeAuthStateListener { /*...*/ }
    }
}