package ir.dynamicisland.persian.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

object AppIconCache {
    private const val MAX_CACHE_ENTRIES = 96
    private const val ICON_SIZE_PX = 96

    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_ENTRIES) {}

    fun get(key: String?): ImageBitmap? {
        if (key.isNullOrBlank()) return null
        return synchronized(cache) { cache.get(key) }
    }

    fun putBitmap(key: String, bitmap: Bitmap): ImageBitmap? {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
        val safeCopy = toSafeSoftwareBitmap(bitmap, ICON_SIZE_PX) ?: return null
        val image = safeCopy.asImageBitmap()
        synchronized(cache) { cache.put(key, image) }
        return image
    }

    fun putDrawable(key: String, drawable: Drawable): ImageBitmap? {
        val bitmap = drawableToBitmap(drawable, ICON_SIZE_PX) ?: return null
        val image = bitmap.asImageBitmap()
        synchronized(cache) { cache.put(key, image) }
        return image
    }

    fun putNotificationIcon(
        context: Context,
        key: String,
        icon: Icon?,
        sourcePackageName: String? = null,
    ): ImageBitmap? {
        if (icon == null) return null
        val drawable = runCatching { icon.loadDrawable(context) }.getOrNull()
            ?: sourcePackageName?.let { pkg ->
                runCatching {
                    val pkgContext = context.createPackageContext(pkg, 0)
                    icon.loadDrawable(pkgContext)
                }.getOrNull()
            }
            ?: return null
        return putDrawable(key, drawable)
    }

    fun getOrLoadAppIcon(context: Context, packageName: String?): ImageBitmap? {
        if (packageName.isNullOrBlank()) return null
        val key = appKey(packageName)
        get(key)?.let { return it }
        val pm = context.packageManager
        val drawable = runCatching { pm.getApplicationIcon(packageName) }.getOrNull()
            ?: runCatching { pm.getApplicationInfo(packageName, 0).loadIcon(pm) }.getOrNull()
            ?: return null
        return putDrawable(key, drawable)
    }

    fun resolveIcon(
        context: Context,
        iconKey: String?,
        packageName: String?,
    ): ImageBitmap? {
        get(iconKey)?.let { return it }
        return getOrLoadAppIcon(context, packageName)
    }

    fun appKey(packageName: String): String = "pkg:$packageName"

    fun remove(key: String?) {
        if (key.isNullOrBlank()) return
        synchronized(cache) { cache.remove(key) }
    }

    private fun toSafeSoftwareBitmap(source: Bitmap, targetSizePx: Int): Bitmap? {
        return runCatching {
            val software = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                source.config == Bitmap.Config.HARDWARE
            ) {
                source.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                source.copy(Bitmap.Config.ARGB_8888, false)
            } ?: return null

            if (software.width > targetSizePx * 2 || software.height > targetSizePx * 2) {
                val scaled = Bitmap.createScaledBitmap(software, targetSizePx, targetSizePx, true)
                if (scaled !== software) software.recycle()
                scaled
            } else {
                software
            }
        }.getOrNull()
    }

    private fun drawableToBitmap(drawable: Drawable, targetSizePx: Int): Bitmap? {
        return runCatching {
            if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
                val safe = toSafeSoftwareBitmap(drawable.bitmap, targetSizePx)
                if (safe != null) return safe
            }
            val bitmap = Bitmap.createBitmap(targetSizePx, targetSizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val mutated = drawable.constantState?.newDrawable()?.mutate() ?: drawable
            mutated.setBounds(0, 0, canvas.width, canvas.height)
            mutated.draw(canvas)
            bitmap
        }.getOrNull()
    }
}
