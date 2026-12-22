package com.example.data

/**
 * Ultra-lightweight in-memory tracker for currently unlocked app sessions.
 * Apps automatically re-lock immediately when leaving them or turning off the screen.
 */
object LockStateHolder {
    @Volatile
    private var unlockedPackage: String? = null

    @Volatile
    private var cachedLockedPackages: Set<String> = emptySet()

    fun updateLockedPackages(packages: Set<String>) {
        cachedLockedPackages = packages
    }

    fun isPackageLocked(packageName: String, prefs: LockPreferences): Boolean {
        val current = cachedLockedPackages.ifEmpty {
            prefs.getLockedPackages().also { cachedLockedPackages = it }
        }
        return current.contains(packageName)
    }

    fun markUnlocked(packageName: String) {
        unlockedPackage = packageName
    }

    fun clearAllUnlocked() {
        unlockedPackage = null
    }

    fun onForegroundPackageChanged(packageName: String) {
        val previous = unlockedPackage
        if (previous != null && previous != packageName) {
            unlockedPackage = null
        }
    }

    fun needsLock(packageName: String): Boolean = unlockedPackage != packageName
}
