package com.dnex.manager.data.media

import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import com.dnex.manager.data.local.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ImageMetadata(
    val fileName: String,
    val filePath: String,
    val sizeText: String,
    val modifiedText: String,
    val resolutionText: String,
    val mimeType: String,
    val exifItems: List<Pair<String, String>>
)

object MediaExifHelper {

    suspend fun extractImageMetadata(filePath: String): ImageMetadata = withContext(Dispatchers.IO) {
        val file = File(filePath)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(file.absolutePath, bounds) }

        val resolution = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            "${bounds.outWidth} × ${bounds.outHeight} px"
        } else {
            "Unknown"
        }

        val exifPairs = mutableListOf<Pair<String, String>>()
        runCatching {
            val exif = ExifInterface(file.absolutePath)
            val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()
            val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()
            if (!make.isNullOrBlank() || !model.isNullOrBlank()) {
                val camera = listOfNotNull(make, model).distinct().joinToString(" ")
                exifPairs.add("Camera" to camera)
            }
            exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)?.takeIf { it.isNotBlank() }?.let {
                exifPairs.add("Taken" to it)
            }
            exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.takeIf { it.isNotBlank() }?.let {
                exifPairs.add("Aperture" to "f/$it")
            }
            exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.takeIf { it.isNotBlank() }?.let { raw ->
                val secs = raw.toDoubleOrNull()
                val formatted = if (secs != null && secs > 0 && secs < 1.0) {
                    "1/${(1.0 / secs).toInt()}s"
                } else "${raw}s"
                exifPairs.add("Shutter" to formatted)
            }
            exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.takeIf { it.isNotBlank() }?.let {
                exifPairs.add("ISO" to it)
            }
            exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.takeIf { it.isNotBlank() }?.let {
                exifPairs.add("Focal Length" to "${it} mm")
            }
            val latLong = exif.latLong
            if (latLong != null) {
                exifPairs.add("GPS" to String.format("%.5f, %.5f", latLong[0], latLong[1]))
            }
            val orient = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)
            if (orient != ExifInterface.ORIENTATION_UNDEFINED && orient != ExifInterface.ORIENTATION_NORMAL) {
                exifPairs.add("Orientation" to "$orient")
            }
        }

        ImageMetadata(
            fileName = file.name,
            filePath = file.absolutePath,
            sizeText = "${FileUtils.formatBytes(file.length())} (${file.length()} bytes)",
            modifiedText = FileUtils.formatDateTime(file.lastModified()),
            resolutionText = resolution,
            mimeType = FileUtils.getMimeType(file.name, false),
            exifItems = exifPairs
        )
    }

    fun formatDuration(millis: Long): String {
        val totalSec = (millis.coerceAtLeast(0L) / 1000L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format("%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format("%02d:%02d", mins, secs)
        }
    }
}
