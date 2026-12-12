package com.example.apexbudget

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.WindowCompat
import com.example.apexbudget.databinding.ActivityLoginBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var auth: FirebaseAuth
    private var isLoginMode = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("apexbudget_prefs", Context.MODE_PRIVATE)
        AppCompatDelegate.setDefaultNightMode(
            prefs.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        )

        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()

        if (auth.currentUser != null) {
            goToMain()
            return
        }

        binding.btnAction.setOnClickListener { handleAction() }
        binding.btnToggleMode.setOnClickListener { toggleMode() }
    }

    private fun toggleMode() {
        isLoginMode = !isLoginMode
        if (isLoginMode) {
            binding.tvTitle.text = "Welcome Back"
            binding.tvSubtitle.text = "Sign in to continue"
            binding.btnAction.text = "Sign In"
            binding.btnToggleMode.text = "New here? Create an account"
        } else {
            binding.tvTitle.text = "Create Account"
            binding.tvSubtitle.text = "Start managing your finances"
            binding.btnAction.text = "Register"
            binding.btnToggleMode.text = "Already have an account? Sign In"
        }
    }

    private fun handleAction() {
        val email = binding.etUsername.text.toString().trim()
        val password = binding.etPassword.text.toString()

        if (!email.contains("@") || email.length < 5) {
            binding.tilUsername.error = "Enter a valid email address"
            return
        }
        binding.tilUsername.error = null

        if (password.length < 6) {
            binding.tilPassword.error = "Password must be at least 6 characters"
            return
        }
        binding.tilPassword.error = null

        setLoading(true)

        if (isLoginMode) {
            auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener {
                    setLoading(false)
                    goToMain()
                }
                .addOnFailureListener { e ->
                    setLoading(false)
                    val msg = when (e) {
                        is FirebaseAuthInvalidUserException -> "No account found with this email"
                        is FirebaseAuthInvalidCredentialsException -> "Incorrect email or password"
                        else -> "Sign in failed. Please try again."
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                }
        } else {
            auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener {
                    setLoading(false)
                    Toast.makeText(this, "Account created! Welcome!", Toast.LENGTH_SHORT).show()
                    goToMain()
                }
                .addOnFailureListener { e ->
                    setLoading(false)
                    val msg = when (e) {
                        is FirebaseAuthUserCollisionException -> "An account already exists with this email"
                        is FirebaseAuthWeakPasswordException -> "Password is too weak (min 6 characters)"
                        else -> "Registration failed. Please try again."
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnAction.isEnabled = !loading
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private fun goToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
