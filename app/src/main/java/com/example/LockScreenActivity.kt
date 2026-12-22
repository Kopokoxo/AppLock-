package com.example

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.view.View
import android.view.WindowInsets
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.example.data.InstalledAppsRepository
import com.example.data.LockPreferences
import com.example.data.LockStateHolder
import com.example.ui.PinViewController
import com.example.util.BiometricHelper

/**
 * Ultra-lightweight native lock overlay Activity — no app icon, follows system theme & biometrics,
 * zero Reset PIN button, and sends Back safely to Home.
 */
class LockScreenActivity : Activity() {

    private lateinit var preferences: LockPreferences
    private var pinController: PinViewController? = null
    private var targetPackage: String = ""
    private var targetAppName: String = ""
    private var biometricShownForTarget: Boolean = false
    private var cancellationSignal: CancellationSignal? = null
    private var backCallback: OnBackInvokedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdgeCompat()
        setContentView(R.layout.layout_pin)

        preferences = LockPreferences(this)
        updateTargetFromIntent(intent)

        applySystemInsets(findViewById(R.id.pin_root))
        registerBackHandler()

        pinController = PinViewController(
            root = findViewById(R.id.pin_root),
            isSetupMode = false,
            titleText = targetAppName,
            subtitleText = getString(R.string.pin_enter_prompt),
            showBiometric = BiometricHelper.isAvailable(this),
            onBiometricClick = { promptBiometric() },
            onVerifyPin = { pin -> preferences.verifyPin(pin) },
            onPinComplete = { handleUnlocked() }
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        updateTargetFromIntent(intent)
        pinController?.updateTitle(targetAppName)
        biometricShownForTarget = false
    }

    override fun onResume() {
        super.onResume()
        if (!biometricShownForTarget && BiometricHelper.isAvailable(this)) {
            biometricShownForTarget = true
            promptBiometric()
        }
    }

    override fun onPause() {
        cancellationSignal?.cancel()
        cancellationSignal = null
        super.onPause()
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            backCallback?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
        }
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    @Deprecated("Fallback for API < 33")
    override fun onBackPressed() {
        navigateToHome()
    }

    private fun registerBackHandler() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = OnBackInvokedCallback { navigateToHome() }
            backCallback = callback
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback
            )
        }
    }

    private fun updateTargetFromIntent(intent: Intent?) {
        targetPackage = intent?.getStringExtra(EXTRA_TARGET_PACKAGE).orEmpty()
        targetAppName = if (targetPackage.isNotBlank()) {
            InstalledAppsRepository(this).getAppLabel(targetPackage)
        } else {
            getString(R.string.app_name)
        }
    }

    private fun promptBiometric() {
        cancellationSignal?.cancel()
        cancellationSignal = BiometricHelper.showPrompt(
            activity = this,
            targetAppName = targetAppName,
            onSuccess = { handleUnlocked() }
        )
    }

    private fun handleUnlocked() {
        if (targetPackage.isNotBlank()) {
            LockStateHolder.markUnlocked(targetPackage)
        }
        finish()
    }

    private fun navigateToHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }

    private fun enableEdgeToEdgeCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
        }
    }

    private fun applySystemInsets(view: View) {
        val baseLeft = view.paddingLeft
        val baseTop = view.paddingTop
        val baseRight = view.paddingRight
        val baseBottom = view.paddingBottom
        view.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(
                    baseLeft + bars.left,
                    baseTop + bars.top,
                    baseRight + bars.right,
                    baseBottom + bars.bottom
                )
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(
                    baseLeft + insets.systemWindowInsetLeft,
                    baseTop + insets.systemWindowInsetTop,
                    baseRight + insets.systemWindowInsetRight,
                    baseBottom + insets.systemWindowInsetBottom
                )
            }
            insets
        }
    }

    companion object {
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
    }
}
