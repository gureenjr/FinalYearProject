package com.gureenjr.fixerror
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.gureenjr.fixerror.LoginActivity
import com.gureenjr.fixerror.MainActivity
import com.gureenjr.fixerror.R

class SplashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        Handler(Looper.getMainLooper()).postDelayed({
            val user = FirebaseAuth.getInstance().currentUser
            if (user != null) {
                // User is logged in
                startActivity(Intent(this, MainActivity::class.java))
            } else {
                // User is not logged in
                startActivity(Intent(this, LoginActivity::class.java))
            }
            finish()
        }, 4000)
    }
}
