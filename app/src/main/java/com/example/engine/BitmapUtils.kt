package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    PNG("PNG", "png", "image/png"),
    JPG("JPG", "jpg", "image/jpeg"),
    WEBP("WebP", "webp", "image/webp");

    fun toCompressFormat(): Bitmap.CompressFormat = when (this) {
        PNG -> Bitmap.CompressFormat.PNG
        JPG -> Bitmap.CompressFormat.JPEG
        WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
    }

    companion object {
        fun fromName(name: String?): ExportFormat =
            entries.firstOrNull { it.name == name } ?: PNG
    }
}

data class ImageMetadataInfo(
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val mimeType: String,
    val displayName: String,
    val orientationLabel: String,
    val cameraModel: String?
) {
    val aspectRatioText: String
        get() {
            if (width <= 0 || height <= 0) return "—"
            val g = gcd(width, height)
            return "${width / g}:${height / g}"
        }

    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
}

data class SavedExportResult(
    val uri: Uri,
    val byteSize: Long,
    val width: Int,
    val height: Int,
    val fileName: String
)

data class StorageMetrics(
    val databaseBytes: Long,
    val thumbnailsBytes: Long,
    val cacheBytes: Long,
    val reportsBytes: Long,
    val availableDeviceBytes: Long,
    val totalDeviceBytes: Long
) {
    val appUsedBytes: Long get() = databaseBytes + thumbnailsBytes + cacheBytes + reportsBytes
    val deviceUsagePercent: Int
        get() = if (totalDeviceBytes > 0L) {
            (((totalDeviceBytes - availableDeviceBytes).toDouble() / totalDeviceBytes) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } else 0
}

object BitmapUtils {

    suspend fun decodeSampledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxDimension) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val orientation = readExifOrientation(context, uri)
            applyExifOrientation(raw, orientation)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun decodeDrawableBitmap(
        context: Context,
        resId: Int,
        maxDimension: Int = 1280
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxDimension) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(context.resources, resId, opts)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun inspectImageUri(context: Context, uri: Uri): ImageMetadataInfo? =
        withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }

                var displayName = "image"
                var fileSize = 0L
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                        if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                    }
                }
                if (fileSize <= 0L) {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        fileSize = afd.length.coerceAtLeast(0L)
                    }
                }

                val mime = context.contentResolver.getType(uri) ?: bounds.outMimeType ?: "image/*"
                var orientationLabel = "Normal"
                var cameraModel: String? = null
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val ori = exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                    orientationLabel = when (ori) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> "Rotated 90°"
                        ExifInterface.ORIENTATION_ROTATE_180 -> "Rotated 180°"
                        ExifInterface.ORIENTATION_ROTATE_270 -> "Rotated 270°"
                        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> "Flipped H"
                        else -> "Normal (0°)"
                    }
                    val make = exif.getAttribute(ExifInterface.TAG_MAKE)
                    val model = exif.getAttribute(ExifInterface.TAG_MODEL)
                    cameraModel = listOfNotNull(make, model).joinToString(" ").trim().takeIf { it.isNotEmpty() }
                }

                ImageMetadataInfo(
                    width = bounds.outWidth.coerceAtLeast(0),
                    height = bounds.outHeight.coerceAtLeast(0),
                    fileSizeBytes = fileSize,
                    mimeType = mime,
                    displayName = displayName,
                    orientationLabel = orientationLabel,
                    cameraModel = cameraModel
                )
            } catch (_: Exception) {
                null
            }
        }

    fun applyWatermark(
        bitmap: Bitmap,
        watermarkText: String,
        opacity: Float = 0.45f
    ) {
        val clean = watermarkText.trim()
        if (clean.isEmpty()) return
        val canvas = Canvas(bitmap)
        val alphaInt = (opacity.coerceIn(0.05f, 1f) * 255).roundToInt()
        val textSizePx = (min(bitmap.width, bitmap.height) * 0.045f).coerceIn(18f, 96f)
        val pad = textSizePx * 0.9f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            alpha = alphaInt
            textSize = textSizePx
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            setShadowLayer(4f, 0f, 2f, android.graphics.Color.argb((alphaInt * 0.7f).roundToInt(), 0, 0, 0))
        }
        canvas.drawText(clean, bitmap.width - pad, bitmap.height - pad, paint)
    }

    suspend fun estimateCompressedSize(
        bitmap: Bitmap,
        format: ExportFormat,
        quality: Int
    ): Long = withContext(Dispatchers.Default) {
        try {
            val baos = ByteArrayOutputStream()
            bitmap.compress(format.toCompressFormat(), quality.coerceIn(10, 100), baos)
            baos.size().toLong()
        } catch (_: Exception) {
            0L
        }
    }

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        baseName: String,
        format: ExportFormat,
        quality: Int = 92
    ): Result<Uri> = saveBitmapToGalleryWithInfo(context, bitmap, baseName, format, quality).map { it.uri }

    suspend fun saveBitmapToGalleryWithInfo(
        context: Context,
        bitmap: Bitmap,
        baseName: String,
        format: ExportFormat,
        quality: Int = 92
    ): Result<SavedExportResult> = withContext(Dispatchers.IO) {
        try {
            val safeName = baseName.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .ifBlank { "zchilucxs_export" }
            val fileName = "${safeName}_${System.currentTimeMillis()}.${format.extension}"

            val baos = ByteArrayOutputStream()
            val ok = bitmap.compress(format.toCompressFormat(), quality.coerceIn(10, 100), baos)
            if (!ok) return@withContext Result.failure(IllegalStateException("Bitmap compression failed"))
            val bytes = baos.toByteArray()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/zChiLucxs Studio")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to create MediaStore entry"))
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: throw IllegalStateException("Unable to open MediaStore output stream")

                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success(SavedExportResult(uri, bytes.size.toLong(), bitmap.width, bitmap.height, fileName))
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                    "zChiLucxs Studio"
                ).apply { mkdirs() }
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { out ->
                    out.write(bytes)
                }
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                Result.success(SavedExportResult(uri, bytes.size.toLong(), bitmap.width, bitmap.height, fileName))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun shareBitmap(
        context: Context,
        bitmap: Bitmap,
        baseName: String,
        format: ExportFormat,
        quality: Int = 92
    ): Result<Intent> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = baseName.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .ifBlank { "zchilucxs_share" }
            val outFile = File(exportDir, "${safeName}.${format.extension}")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(format.toCompressFormat(), quality.coerceIn(10, 100), out)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Result.success(Intent.createChooser(intent, "Share from zChiLucxs Studio"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveProjectThumbnail(
        context: Context,
        bitmap: Bitmap,
        projectId: String
    ): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "thumbnails").apply { mkdirs() }
            val maxDim = 240f
            val scale = min(maxDim / bitmap.width.coerceAtLeast(1), maxDim / bitmap.height.coerceAtLeast(1))
            val tw = (bitmap.width * scale).roundToInt().coerceIn(32, 320)
            val th = (bitmap.height * scale).roundToInt().coerceIn(32, 320)
            val thumb = Bitmap.createScaledBitmap(bitmap, tw, th, true)
            val outFile = File(dir, "${projectId}.jpg")
            FileOutputStream(outFile).use { out ->
                thumb.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            if (thumb != bitmap) thumb.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadThumbnailBitmap(path: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        try {
            val file = File(path)
            if (file.exists()) BitmapFactory.decodeFile(path) else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun calculateStorageMetrics(context: Context): StorageMetrics = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath("zchilucxs_local_projects.db")
        val dbWal = File("${dbFile.absolutePath}-wal")
        val dbShm = File("${dbFile.absolutePath}-shm")
        val dbBytes = (dbFile.takeIf { it.exists() }?.length() ?: 0L) +
            (dbWal.takeIf { it.exists() }?.length() ?: 0L) +
            (dbShm.takeIf { it.exists() }?.length() ?: 0L)

        val thumbBytes = dirSize(File(context.filesDir, "thumbnails"))
        val reportsBytes = dirSize(File(context.filesDir, "reports"))
        val cacheBytes = dirSize(context.cacheDir)

        val stat = StatFs(context.filesDir.absolutePath)
        val avail = stat.availableBytes
        val total = stat.totalBytes

        StorageMetrics(
            databaseBytes = dbBytes,
            thumbnailsBytes = thumbBytes,
            cacheBytes = cacheBytes,
            reportsBytes = reportsBytes,
            availableDeviceBytes = avail,
            totalDeviceBytes = total
        )
    }

    suspend fun clearFileCache(context: Context): Long = withContext(Dispatchers.IO) {
        val before = dirSize(context.cacheDir)
        File(context.cacheDir, "exports").deleteRecursively()
        before
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${(bytes / 1024.0 * 10).roundToInt() / 10.0} KB"
            bytes < 1024L * 1024L * 1024L -> "${(bytes / (1024.0 * 1024.0) * 100).roundToInt() / 100.0} MB"
            else -> "${(bytes / (1024.0 * 1024.0 * 1024.0) * 100).roundToInt() / 100.0} GB"
        }
    }

    private fun readExifOrientation(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return try {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated != bitmap) bitmap.recycle()
            rotated
        } catch (_: Exception) {
            bitmap
        }
    }
}
