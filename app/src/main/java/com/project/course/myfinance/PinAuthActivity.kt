package com.project.course.myfinance

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import android.animation.ObjectAnimator
import android.view.HapticFeedbackConstants
import android.widget.LinearLayout

class PinAuthActivity : AppCompatActivity() {
    private var attempts = 0
    private var timer: CountDownTimer? = null
    private var currentPin = ""
    private var isLocked = false
    private var isPinError = false
    private lateinit var llPinCircles: LinearLayout
    private lateinit var pinCircles: List<View>
    private lateinit var savedPin: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pin_auth)

        llPinCircles = findViewById(R.id.llPinCircles)
        pinCircles = listOf(
            findViewById(R.id.pinCircle1),
            findViewById(R.id.pinCircle2),
            findViewById(R.id.pinCircle3),
            findViewById(R.id.pinCircle4)
        )

        val tvError = findViewById<TextView>(R.id.tvError)

        val prefs = getSharedPreferences("pin_prefs", Context.MODE_PRIVATE)
        val pin = prefs.getString("app_pin", null)

        if (pin == null) {
            proceed()
            return
        }
        savedPin = pin

        checkLockoutState(tvError)
        setupKeypad(tvError, prefs)
        if (!isLocked) {
            setupBiometricAuth()
        }
    }

    private fun setupKeypad(tvError: TextView, prefs: android.content.SharedPreferences) {
        val numberButtons = listOf(
            R.id.btn0, R.id.btn1, R.id.btn2, R.id.btn3, R.id.btn4,
            R.id.btn5, R.id.btn6, R.id.btn7, R.id.btn8, R.id.btn9
        )

        numberButtons.forEach { id ->
            findViewById<View>(id).setOnClickListener { view ->
                if (!isLocked && currentPin.length < savedPin.length) {
                    val digit = (view as Button).text.toString()
                    isPinError = false
                    currentPin += digit
                    updatePinDisplay()
                    tvError.visibility = View.INVISIBLE

                    if (currentPin.length == savedPin.length) {
                        verifyPin(tvError, prefs)
                    }
                }
            }
        }

        findViewById<View>(R.id.btnBackspace).setOnClickListener {
            if (!isLocked && currentPin.isNotEmpty()) {
                currentPin = currentPin.dropLast(1)
                updatePinDisplay()
            }
        }

        findViewById<View>(R.id.btnBiometric).setOnClickListener {
            if (!isLocked) setupBiometricAuth()
        }
    }

    private fun updatePinDisplay() {
        pinCircles.forEachIndexed { index, circle ->
            val drawableRes = when {
                isPinError -> R.drawable.bg_pin_circle_error
                index < currentPin.length -> R.drawable.bg_pin_circle_filled
                else -> R.drawable.bg_pin_circle_empty
            }
            circle.setBackgroundResource(drawableRes)
        }
    }

    private fun shakePinCircles() {
        llPinCircles.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        ObjectAnimator.ofFloat(
            llPinCircles,
            "translationX",
            0f, -18f, 18f, -14f, 14f, -8f, 8f, 0f
        ).apply {
            duration = 400L
            start()
        }
    }

    private fun verifyPin(tvError: TextView, prefs: android.content.SharedPreferences) {
        if (currentPin == savedPin) {
            prefs.edit().putInt("pin_attempts", 0)
                .putLong("last_active_time", System.currentTimeMillis()).apply()
            proceed()
        } else {
            currentPin = ""
            isPinError = true
            updatePinDisplay()
            shakePinCircles()
            attempts = prefs.getInt("pin_attempts", 0) + 1
            prefs.edit().putInt("pin_attempts", attempts).apply()

            if (attempts >= 3) {
                val lockTime = System.currentTimeMillis() + 60_000
                prefs.edit().putLong("pin_lock_time", lockTime).apply()
                checkLockoutState(tvError)
            } else {
                tvError.text = "Невірний PIN-код. Залишилось спроб: ${3 - attempts}"
                tvError.visibility = View.VISIBLE
            }
        }
    }

    private fun checkLockoutState(tvError: TextView) {
        val prefs = getSharedPreferences("pin_prefs", Context.MODE_PRIVATE)
        val lockTime = prefs.getLong("pin_lock_time", 0L)
        val currentTime = System.currentTimeMillis()

        if (currentTime < lockTime) {
            isLocked = true
            tvError.visibility = View.VISIBLE

            timer = object : CountDownTimer(lockTime - currentTime, 1000) {
                override fun onTick(millisUntilFinished: Long) {
                    tvError.text =
                        "Додаток заблоковано. Спробуйте ще раз через ${millisUntilFinished / 1000} с."
                }

                override fun onFinish() {
                    isLocked = false
                    isPinError = false
                    updatePinDisplay()
                    tvError.visibility = View.INVISIBLE
                    prefs.edit().putInt("pin_attempts", 0).apply()
                    attempts = 0
                }
            }.start()
        } else {
            isLocked = false
            isPinError = false
            updatePinDisplay()
            tvError.visibility = View.INVISIBLE
            prefs.edit().putInt("pin_attempts", 0).apply()
            attempts = 0
        }
    }

    private fun setupBiometricAuth() {
        val prefs = getSharedPreferences("pin_prefs", Context.MODE_PRIVATE)
        if (isLocked || System.currentTimeMillis() < prefs.getLong("pin_lock_time", 0L)) {
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val biometricPrompt = BiometricPrompt(
            this, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    if (isLocked || System.currentTimeMillis() < prefs.getLong("pin_lock_time", 0L)) {
                        return
                    }
                    prefs.edit().putInt("pin_attempts", 0)
                        .putLong("last_active_time", System.currentTimeMillis()).apply()
                    proceed()
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    Toast.makeText(
                        this@PinAuthActivity,
                        "Відбиток пальця не розпізнано",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            })

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Розблокування MyFinances")
            .setSubtitle("Увійдіть за допомогою відбитка пальця")
            .setNegativeButtonText("Використати PIN-код")
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    private fun proceed() {
        if (intent.getBooleanExtra("EXTRA_FROM_BACKGROUND", false)) {
            finish()
        } else {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }

    override fun onBackPressed() {
        moveTaskToBack(true)
    }

    override fun onDestroy() {
        super.onDestroy()
        timer?.cancel()
    }
}