package com.example

import android.app.Activity
import android.app.AlertDialog
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import com.example.data.AppEntry
import com.example.data.InstalledAppsRepository
import com.example.data.LockPreferences
import com.example.data.LockStateHolder
import com.example.ui.AppListAdapter
import com.example.ui.PinViewController
import com.example.util.BiometricHelper
import com.example.util.SystemMetrics
import java.util.concurrent.Executors

/**
 * Pure native Android Activity (< 1 MB APK, minimal RAM).
 * Automatically follows system Light/Dark & Android 14 Material You colors,
 * locks immediately on exit, and uses native BiometricPrompt.
 */
class MainActivity : Activity() {

    private lateinit var preferences: LockPreferences
    private lateinit var repository: InstalledAppsRepository
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var isUnlocked = false
    private var isShowingBiometric = false
    private var biometricPromptedForSession = false
    private var cancellationSignal: CancellationSignal? = null

    private var allApps: List<AppEntry> = emptyList()
    private var lockedPackages: Set<String> = emptySet()
    private var searchQuery: String = ""
    private var adapter: AppListAdapter? = null

    private var currentScreen: Screen = Screen.NONE

    private enum class Screen {
        NONE, SETUP, UNLOCK, APPS
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdgeCompat()

        preferences = LockPreferences(this)
        repository = InstalledAppsRepository(this)
        lockedPackages = preferences.getLockedPackages()
        LockStateHolder.updateLockedPackages(lockedPackages)

        renderAppropriateScreen()
    }

    override fun onResume() {
        super.onResume()
        if (currentScreen == Screen.APPS) {
            updateActivationBanner()
        } else if (currentScreen == Screen.UNLOCK &&
            !biometricPromptedForSession &&
            BiometricHelper.isAvailable(this)
        ) {
            biometricPromptedForSession = true
            promptSelfBiometric()
        }
    }

    override fun onStop() {
        super.onStop()
        cancellationSignal?.cancel()
        cancellationSignal = null
        // Auto-lock immediately when exiting KunciApp
        if (!isChangingConfigurations && !isShowingBiometric && preferences.hasPin) {
            isUnlocked = false
            biometricPromptedForSession = false
            renderAppropriateScreen()
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun renderAppropriateScreen() {
        when {
            !preferences.hasPin -> {
                if (currentScreen != Screen.SETUP) showSetupScreen()
            }
            !isUnlocked -> {
                if (currentScreen != Screen.UNLOCK) showUnlockScreen()
            }
            else -> {
                if (currentScreen != Screen.APPS) showAppsScreen()
            }
        }
    }

    private fun showSetupScreen() {
        currentScreen = Screen.SETUP
        setContentView(R.layout.layout_pin)
        val root: View = findViewById(R.id.pin_root)
        applySystemInsets(root)

        PinViewController(
            root = root,
            isSetupMode = true,
            titleText = getString(R.string.pin_setup_title),
            subtitleText = "",
            showBiometric = false,
            onPinComplete = { newPin ->
                preferences.savePin(newPin)
                isUnlocked = true
                showAppsScreen()
            }
        )
    }

    private fun showUnlockScreen() {
        currentScreen = Screen.UNLOCK
        setContentView(R.layout.layout_pin)
        val root: View = findViewById(R.id.pin_root)
        applySystemInsets(root)

        val canUseBiometric = BiometricHelper.isAvailable(this)
        PinViewController(
            root = root,
            isSetupMode = false,
            titleText = getString(R.string.app_name),
            subtitleText = getString(R.string.pin_enter_prompt),
            showBiometric = canUseBiometric,
            onBiometricClick = { promptSelfBiometric() },
            onVerifyPin = { pin -> preferences.verifyPin(pin) },
            onPinComplete = {
                biometricPromptedForSession = false
                isUnlocked = true
                showAppsScreen()
            }
        )

        if (canUseBiometric && !biometricPromptedForSession) {
            biometricPromptedForSession = true
            promptSelfBiometric()
        }
    }

    private fun showAppsScreen() {
        currentScreen = Screen.APPS
        setContentView(R.layout.layout_apps)
        val root: View = findViewById(R.id.apps_root)
        applySystemInsets(root)

        val resetBtn: Button = findViewById(R.id.reset_pin_btn)
        val activateBtn: Button = findViewById(R.id.activate_service_btn)
        val searchInput: EditText = findViewById(R.id.search_input)
        val clearBtn: ImageButton = findViewById(R.id.clear_search_btn)
        val listView: ListView = findViewById(R.id.apps_list)
        val loadingSpinner: ProgressBar = findViewById(R.id.loading_spinner)

        resetBtn.setOnClickListener { showResetPinDialog() }
        activateBtn.setOnClickListener { showDisclosureDialog() }

        val listAdapter = AppListAdapter(this, repository, executor)
        adapter = listAdapter
        listView.adapter = listAdapter

        listView.setOnItemClickListener { _, _, position, _ ->
            val entry = listAdapter.getItem(position)
            val newLocked = !lockedPackages.contains(entry.packageName)
            lockedPackages = preferences.setPackageLocked(entry.packageName, newLocked)
            updateLockedCountText()
            applyFilter()
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString().orEmpty()
                clearBtn.visibility = if (searchQuery.isNotEmpty()) View.VISIBLE else View.GONE
                applyFilter()
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        clearBtn.setOnClickListener {
            searchInput.setText("")
        }

        updateActivationBanner()
        updateLockedCountText()

        if (allApps.isNotEmpty()) {
            loadingSpinner.visibility = View.GONE
            applyFilter()
        } else {
            loadingSpinner.visibility = View.VISIBLE
            executor.execute {
                val loaded = repository.loadLaunchableApps()
                mainHandler.post {
                    allApps = loaded
                    lockedPackages = preferences.getLockedPackages()
                    if (currentScreen == Screen.APPS) {
                        findViewById<ProgressBar?>(R.id.loading_spinner)?.visibility = View.GONE
                        updateLockedCountText()
                        applyFilter()
                    }
                }
            }
        }
    }

    private fun applyFilter() {
        val currentAdapter = adapter ?: return
        val q = searchQuery.trim().lowercase()
        val filtered = allApps
            .filter { q.isEmpty() || it.label.lowercase().contains(q) }
            .sortedWith(
                compareByDescending<AppEntry> { lockedPackages.contains(it.packageName) }
                    .thenBy { it.label.lowercase() }
            )
        currentAdapter.submit(filtered, lockedPackages)
        findViewById<TextView?>(R.id.empty_text)?.visibility =
            if (filtered.isEmpty() && allApps.isNotEmpty()) View.VISIBLE else View.GONE
    }

    private fun updateLockedCountText() {
        val view = findViewById<TextView?>(R.id.locked_count_text) ?: return
        if (lockedPackages.isEmpty()) {
            view.visibility = View.GONE
        } else {
            view.visibility = View.VISIBLE
            view.text = "${lockedPackages.size} aplikasi dikunci"
        }
    }

    private fun updateActivationBanner() {
        val banner = findViewById<View?>(R.id.activate_banner) ?: return
        banner.visibility = if (SystemMetrics.isAccessibilityServiceEnabled(this)) {
            View.GONE
        } else {
            View.VISIBLE
        }
    }

    private fun showResetPinDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.reset_pin_title)
            .setMessage(R.string.reset_pin_message)
            .setNegativeButton(R.string.disclosure_cancel, null)
            .setPositiveButton(R.string.reset_pin_confirm) { _, _ ->
                preferences.resetAll()
                lockedPackages = emptySet()
                isUnlocked = true
                biometricPromptedForSession = false
                showSetupScreen()
            }
            .show()
    }

    private fun showDisclosureDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.disclosure_title)
            .setMessage(R.string.disclosure_body)
            .setNegativeButton(R.string.disclosure_cancel, null)
            .setNeutralButton(R.string.disclosure_app_info) { _, _ ->
                SystemMetrics.openAppInfoSettings(this)
            }
            .setPositiveButton(R.string.disclosure_open_settings) { _, _ ->
                SystemMetrics.openAccessibilitySettings(this)
            }
            .show()
    }

    private fun promptSelfBiometric() {
        isShowingBiometric = true
        cancellationSignal?.cancel()
        cancellationSignal = BiometricHelper.showPrompt(
            activity = this,
            targetAppName = getString(R.string.app_name),
            onSuccess = {
                isShowingBiometric = false
                biometricPromptedForSession = false
                isUnlocked = true
                showAppsScreen()
            },
            onDismiss = {
                isShowingBiometric = false
            }
        )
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
}
