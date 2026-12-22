package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache

data class AppEntry(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean
)

/**
 * Pure Android Framework PackageManager repository with tiny capped icon LRU cache.
 */
class InstalledAppsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager
    private val selfPackage = appContext.packageName
    private val iconCache = LruCache<String, Drawable>(MAX_CACHED_ICONS)

    fun loadLaunchableApps(): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }

        val seen = HashSet<String>(resolveInfos.size)
        val result = ArrayList<AppEntry>(resolveInfos.size)

        for (info in resolveInfos) {
            val pkg = info.activityInfo.packageName
            if (pkg == selfPackage || !seen.add(pkg)) continue
            val label = info.loadLabel(packageManager).toString().ifBlank { pkg }
            val flags = info.activityInfo.applicationInfo.flags
            val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            result.add(AppEntry(packageName = pkg, label = label, isSystemApp = isSystem))
        }

        result.sortWith(compareBy<AppEntry> { it.isSystemApp }.thenBy { it.label.lowercase() })
        return result
    }

    fun getCachedIcon(packageName: String): Drawable? = iconCache.get(packageName)

    fun loadIconBlocking(packageName: String): Drawable? {
        iconCache.get(packageName)?.let { return it }
        return try {
            val raw = packageManager.getApplicationIcon(packageName)
            val scaled = scaleToDrawable(raw, ICON_SIZE_PX)
            iconCache.put(packageName, scaled)
            scaled
        } catch (_: Exception) {
            null
        }
    }

    fun getAppLabel(packageName: String): String {
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(packageName, 0)
            }
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            packageName
        }
    }

    private fun scaleToDrawable(drawable: Drawable, sizePx: Int): Drawable {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val scaled = Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
            return BitmapDrawable(appContext.resources, scaled)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return BitmapDrawable(appContext.resources, bitmap)
    }

    companion object {
        private const val MAX_CACHED_ICONS = 36
        private const val ICON_SIZE_PX = 96
    }
}
