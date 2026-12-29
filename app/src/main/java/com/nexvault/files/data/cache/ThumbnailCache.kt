package com.nexvault.files.data.cache

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.nexvault.files.domain.model.FileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Memory-bounded LRU thumbnail cache supporting Images, Videos, APKs, and PDF page 0.
 */
class ThumbnailCache(private val context: Context) {

    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
    private val cacheSizeKb = (maxMemoryKb / 8).coerceIn(8 * 1024, 48 * 1024)

    private val memoryCache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int {
            return (bitmap.byteCount / 1024).coerceAtLeast(1)
        }
    }

    fun getCached(path: String, sizePx: Int): Bitmap? {
        return memoryCache.get(cacheKey(path, sizePx))
    }

    suspend fun loadThumbnail(path: String, category: FileCategory, sizePx: Int = 192): Bitmap? {
        val key = cacheKey(path, sizePx)
        memoryCache.get(key)?.let { return it }

        val bitmap = withContext(Dispatchers.IO) {
            val file = File(path)
            if (!file.exists() || !file.canRead()) return@withContext null
            try {
                when (category) {
                    FileCategory.IMAGE -> decodeImageThumbnail(file, sizePx)
                    FileCategory.VIDEO -> decodeVideoThumbnail(file, sizePx)
                    FileCategory.APK -> decodeApkIcon(file, sizePx)
                    FileCategory.PDF -> decodePdfThumbnail(file, sizePx)
                    else -> null
                }
            } catch (_: Throwable) {
                null
            }
        }

        if (bitmap != null) {
            memoryCache.put(key, bitmap)
        }
        return bitmap
    }

    fun evictAll() {
        memoryCache.evictAll()
    }

    private fun cacheKey(path: String, sizePx: Int): String = "$path@$sizePx"

    private fun decodeImageThumbnail(file: File, targetSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > targetSize * 2 &&
            bounds.outHeight / sampleSize > targetSize * 2
        ) {
            sampleSize *= 2
        }

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val scale = targetSize.toFloat() / maxOf(raw.width, raw.height).coerceAtLeast(1)
        return if (scale < 1f) {
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).toInt().coerceAtLeast(1),
                (raw.height * scale).toInt().coerceAtLeast(1),
                true
            ).also { if (it !== raw) raw.recycle() }
        } else {
            raw
        }
    }

    private fun decodeVideoThumbnail(file: File, targetSize: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    1_000_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    targetSize,
                    targetSize
                )
            } else {
                retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
            frame
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun decodeApkIcon(file: File, targetSize: Int): Bitmap? {
        val pm = context.packageManager
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(file.absolutePath, 0)
        } ?: return null

        val appInfo = pkgInfo.applicationInfo ?: return null
        appInfo.sourceDir = file.absolutePath
        appInfo.publicSourceDir = file.absolutePath
        val drawable = pm.getApplicationIcon(appInfo)
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val bitmap = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun decodePdfThumbnail(file: File, targetSize: Int): Bitmap? {
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (renderer.pageCount <= 0) return null
                renderer.openPage(0).use { page ->
                    val ratio = page.width.toFloat() / page.height.coerceAtLeast(1)
                    val width = if (ratio >= 1f) targetSize else (targetSize * ratio).toInt().coerceAtLeast(1)
                    val height = if (ratio >= 1f) (targetSize / ratio).toInt().coerceAtLeast(1) else targetSize
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return bitmap
                }
            }
        }
    }
}
