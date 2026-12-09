package com.arctutus.optics.imaging

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.util.Locale
import kotlin.math.roundToInt

object ExifUtils {

    /**
     * Writes pro metadata into the saved image.
     * @param zoomRatio   total zoom factor applied (e.g. 30.0)
     * @param nativeZoom  optical zoom portion
     * @param iso         manual ISO value, or null if auto
     * @param shutterNs   manual shutter in nanoseconds, or null if auto
     * @param stripGps    if true, clears GPS tags before saving
     */
    fun writeProMetadata(
        resolver: ContentResolver,
        uri: Uri,
        zoomRatio: Float,
        nativeZoom: Float,
        iso: Int?,
        shutterNs: Long?,
        stripGps: Boolean
    ) {
        resolver.openFileDescriptor(uri, "rw")?.use { fd ->
            val exif = ExifInterface(fd.fileDescriptor)

            // Digital zoom ratio
            exif.setAttribute(ExifInterface.TAG_DIGITAL_ZOOM_RATIO, String.format(Locale.US, "%.2f", zoomRatio / nativeZoom.coerceAtLeast(1f)))

            // Manual exposure, if set
            iso?.let { exif.setAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, it.toString()) }
            shutterNs?.let {
                // ExifInterface expects rational: numerator/denominator
                val seconds = it / 1_000_000_000.0
                val denom = (1.0 / seconds).roundToInt().coerceAtLeast(1)
                exif.setAttribute(ExifInterface.TAG_EXPOSURE_TIME, "1/$denom")
            }

            // Approximate 35mm equivalent focal length
            // Assumes a ~6mm physical focal length on most mobile telephoto sensors
            val physicalFocalMm = 6f
            val equiv35mm = (physicalFocalMm * zoomRatio).roundToInt()
            exif.setAttribute(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, equiv35mm.toString())

            // Software tag
            exif.setAttribute(ExifInterface.TAG_SOFTWARE, "ArcturusOptics")

            // GPS scrub
            if (stripGps) {
                exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, null)
                exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, null)
                exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, null)
                exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, null)
                exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, null)
                exif.setAttribute(ExifInterface.TAG_GPS_DATESTAMP, null)
                exif.setAttribute(ExifInterface.TAG_GPS_TIMESTAMP, null)
                exif.setAttribute(ExifInterface.TAG_GPS_PROCESSING_METHOD, null)
            }

            exif.saveAttributes()
        }
    }

    /** Rotates/flips [src] according to an EXIF orientation tag. Returns [src] itself when no transform applies. */
    fun rotateBitmapForExif(src: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { postScale(-1f, 1f); postRotate(270f) }
                ExifInterface.ORIENTATION_TRANSVERSE -> { postScale(-1f, 1f); postRotate(90f) }
                else -> return src
            }
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    /** Rotates [src] by [rotationDegrees] (normalized to 0..360). Returns [src] itself for 0 degrees. */
    fun rotateBitmap(src: Bitmap, rotationDegrees: Int): Bitmap {
        val normalized = ((rotationDegrees % 360) + 360) % 360
        if (normalized == 0) return src
        val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    /** Marks the image at [uri] as already oriented (after pixels were baked upright). */
    fun rewriteOrientationNormal(resolver: ContentResolver, uri: Uri) {
        resolver.openFileDescriptor(uri, "rw")?.use { fd ->
            ExifInterface(fd.fileDescriptor).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
                saveAttributes()
            }
        }
    }
}
