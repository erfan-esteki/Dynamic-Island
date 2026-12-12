package ir.dynamicisland.persian.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

object AppIconCache {
    private const val MAX_CACHE_ENTRIES = 64
    private const val ICON_SIZE_PX = 96

    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_ENTRIES) {}

    fun get(key: String?): ImageBitmap? {
        if (key.isNullOrBlank()) return null
        return synchronized(cache) { cache.get(key) }
    }

    fun putBitmap(key: String, bitmap: Bitmap): ImageBitmap {
        val scaled = if (bitmap.width > ICON_SIZE_PX * 2 || bitmap.height > ICON_SIZE_PX * 2) {
            Bitmap.createScaledBitmap(bitmap, ICON_SIZE_PX, ICON_SIZE_PX, true)
        } else {
            bitmap
        }
        val image = scaled.asImageBitmap()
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
    ): ImageBitmap? {
        if (icon == null) return null
        val drawable = runCatching { icon.loadDrawable(context) }.getOrNull() ?: return null
        return putDrawable(key, drawable)
    }

    fun getOrLoadAppIcon(context: Context, packageName: String?): ImageBitmap? {
        if (packageName.isNullOrBlank()) return null
        val key = appKey(packageName)
        get(key)?.let { return it }
        val drawable = runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null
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

    private fun drawableToBitmap(drawable: Drawable, targetSizePx: Int): Bitmap? {
        return runCatching {
            if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
                val bmp = drawable.bitmap
                if (bmp.width <= targetSizePx * 2 && bmp.height <= targetSizePx * 2) {
                    return bmp
                }
                return Bitmap.createScaledBitmap(bmp, targetSizePx, targetSizePx, true)
            }
            val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(targetSizePx)
                ?: targetSizePx
            val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(targetSizePx)
                ?: targetSizePx
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()
    }
}