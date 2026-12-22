package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.util.PinHasher

/**
 * Minimal SharedPreferences store — holds only PIN hash and locked package names.
 */
class LockPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val hasPin: Boolean
        get() = !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()

    fun savePin(pin: String) {
        prefs.edit()
            .putString(KEY_PIN_HASH, PinHasher.hashPin(pin))
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        return PinHasher.verifyPin(pin, prefs.getString(KEY_PIN_HASH, null))
    }

    fun resetAll() {
        prefs.edit()
            .remove(KEY_PIN_HASH)
            .remove(KEY_LOCKED_PACKAGES)
            .apply()
        LockStateHolder.updateLockedPackages(emptySet())
        LockStateHolder.clearAllUnlocked()
    }

    fun getLockedPackages(): Set<String> {
        return prefs.getStringSet(KEY_LOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()
    }

    fun setPackageLocked(packageName: String, locked: Boolean): Set<String> {
        val updated = getLockedPackages().toMutableSet()
        if (locked) updated.add(packageName) else updated.remove(packageName)
        prefs.edit().putStringSet(KEY_LOCKED_PACKAGES, updated).apply()
        LockStateHolder.updateLockedPackages(updated)
        return updated
    }

    companion object {
        const val PIN_LENGTH = 4
        private const val PREFS_NAME = "kunciapp_prefs"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_LOCKED_PACKAGES = "locked_packages"
    }
}
