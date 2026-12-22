package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.accessibility.AccessibilityEvent
import com.example.LockScreenActivity
import com.example.data.LockPreferences
import com.example.data.LockStateHolder

/**
 * Minimal event-driven AccessibilityService. Sleeps idle until a window changes.
 */
class AppLockAccessibilityService : AccessibilityService() {

    private lateinit var preferences: LockPreferences

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                LockStateHolder.clearAllUnlocked()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        preferences = LockPreferences(this)
        LockStateHolder.updateLockedPackages(preferences.getLockedPackages())
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        if (pkg == packageName || pkg == SYSTEM_UI_PACKAGE) return
        if (!preferences.hasPin) return

        LockStateHolder.onForegroundPackageChanged(pkg)
        if (!LockStateHolder.isPackageLocked(pkg, preferences)) return
        if (!LockStateHolder.needsLock(pkg)) return

        val lockIntent = Intent(this, LockScreenActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(LockScreenActivity.EXTRA_TARGET_PACKAGE, pkg)
        }
        startActivity(lockIntent)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        }
        super.onDestroy()
    }

    companion object {
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
    }
}
