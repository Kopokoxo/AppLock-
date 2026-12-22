package com.example.ui

import android.animation.ObjectAnimator
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import com.example.R
import com.example.data.LockPreferences

/**
 * Lightweight native View controller binding layout_pin.xml for both PIN setup and unlock.
 */
class PinViewController(
    private val root: View,
    private val isSetupMode: Boolean,
    private val titleText: String,
    private val subtitleText: String,
    private val showBiometric: Boolean,
    private val onBiometricClick: () -> Unit = {},
    private val onVerifyPin: (String) -> Boolean = { false },
    private val onPinComplete: (String) -> Unit
) {
    private val titleView: TextView = root.findViewById(R.id.pin_title)
    private val subtitleView: TextView = root.findViewById(R.id.pin_subtitle)
    private val errorView: TextView = root.findViewById(R.id.pin_error)
    private val dotsContainer: View = root.findViewById(R.id.pin_dots_container)
    private val dots: List<View> = listOf(
        root.findViewById(R.id.pin_dot_0),
        root.findViewById(R.id.pin_dot_1),
        root.findViewById(R.id.pin_dot_2),
        root.findViewById(R.id.pin_dot_3)
    )
    private val biometricBtn: ImageButton = root.findViewById(R.id.key_biometric)
    private val backspaceBtn: ImageButton = root.findViewById(R.id.key_backspace)
    private val handler = Handler(Looper.getMainLooper())

    private var currentInput = StringBuilder()
    private var firstSetupPin: String? = null
    private var isErrorState = false

    init {
        titleView.text = titleText
        if (subtitleText.isBlank()) {
            subtitleView.visibility = View.GONE
        } else {
            subtitleView.text = subtitleText
            subtitleView.visibility = View.VISIBLE
        }

        biometricBtn.visibility = if (showBiometric && !isSetupMode) View.VISIBLE else View.INVISIBLE
        biometricBtn.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onBiometricClick()
        }

        backspaceBtn.setOnClickListener {
            if (!isErrorState && currentInput.isNotEmpty()) {
                it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                currentInput.deleteCharAt(currentInput.length - 1)
                errorView.text = ""
                updateDots(false)
            }
        }

        val keyIds = listOf(
            R.id.key_0 to "0",
            R.id.key_1 to "1",
            R.id.key_2 to "2",
            R.id.key_3 to "3",
            R.id.key_4 to "4",
            R.id.key_5 to "5",
            R.id.key_6 to "6",
            R.id.key_7 to "7",
            R.id.key_8 to "8",
            R.id.key_9 to "9"
        )

        for ((id, digit) in keyIds) {
            root.findViewById<View>(id).setOnClickListener { view ->
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onDigitPressed(digit)
            }
        }

        updateDots(false)
    }

    fun updateTitle(newTitle: String) {
        titleView.text = newTitle
    }

    private fun onDigitPressed(digit: String) {
        if (isErrorState || currentInput.length >= LockPreferences.PIN_LENGTH) return
        errorView.text = ""
        currentInput.append(digit)
        updateDots(false)

        if (currentInput.length == LockPreferences.PIN_LENGTH) {
            val entered = currentInput.toString()
            if (isSetupMode) {
                handleSetupEntry(entered)
            } else {
                handleUnlockEntry(entered)
            }
        }
    }

    private fun handleSetupEntry(entered: String) {
        val first = firstSetupPin
        if (first == null) {
            firstSetupPin = entered
            currentInput.clear()
            titleView.text = root.context.getString(R.string.pin_confirm_title)
            updateDots(false)
        } else if (entered == first) {
            onPinComplete(entered)
        } else {
            firstSetupPin = null
            titleView.text = root.context.getString(R.string.pin_setup_title)
            showError(root.context.getString(R.string.pin_mismatch_error))
        }
    }

    private fun handleUnlockEntry(entered: String) {
        if (onVerifyPin(entered)) {
            onPinComplete(entered)
        } else {
            showError(root.context.getString(R.string.pin_wrong_error))
        }
    }

    private fun showError(message: String) {
        isErrorState = true
        errorView.text = message
        updateDots(true)
        ObjectAnimator.ofFloat(dotsContainer, View.TRANSLATION_X, 0f, -20f, 20f, -14f, 14f, -6f, 6f, 0f)
            .setDuration(280L)
            .start()
        handler.postDelayed({
            currentInput.clear()
            isErrorState = false
            updateDots(false)
        }, 380L)
    }

    private fun updateDots(isError: Boolean) {
        val filled = currentInput.length
        for (i in dots.indices) {
            val res = when {
                isError -> R.drawable.bg_pin_dot_error
                i < filled -> R.drawable.bg_pin_dot_filled
                else -> R.drawable.bg_pin_dot_empty
            }
            dots[i].setBackgroundResource(res)
        }
    }
}
