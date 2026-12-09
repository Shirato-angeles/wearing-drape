package com.wearingdrape.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * Fotos en almacenamiento interno (spec 001 research Decision 2).
 *
 * Copia a `filesDir/closet/` como `garment_<timestamp>_<random>.<ext>`.
 * Valida JPEG/PNG/WebP y ≤ 5 MB (FR-007/FR-008).
 * Si el insert posterior falla, el repositorio borra el fichero copiado
 * (guardado atómico, FR-012).
 *
 * También provee URIs seguras vía [FileProvider] para captura directa con cámara
 * y compresión automática para fotos capturadas en cámara que excedan 4.5 MB.
 */
class FilePhotoDataSource(private val context: Context) {

    companion object {
        const val DIR = "closet"
        const val OUTFIT_QUICK_DIR = "outfit_quick"
        const val CAMERA_CACHE_DIR = "camera_captures"
        const val MAX_BYTES = 5L * 1024 * 1024
        private const val CAMERA_TARGET_MAX_BYTES = 4_200_000L
        private const val CAMERA_MAX_DIMENSION = 1800
        private val EXT_BY_MIME = mapOf(
            "image/jpeg" to "jpg",
            "image/jpg" to "jpg",
            "image/png" to "png",
            "image/webp" to "webp",
        )
    }

    /** Resultado de validación: extensión válida o error descriptivo. */
    sealed interface Validation {
        data class Ok(val ext: String) : Validation
        data class Rejected(val message: String) : Validation
    }

    /** Crea un Uri temporal en caché para lanzar la cámara con `TakePicture`. */
    fun createCameraCaptureUri(): Uri {
        val dir = File(context.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }

    /**
     * Si la foto fue tomada desde nuestra FileProvider de cámara y supera 4.2 MB,
     * la reduce suavemente a máx 1800 px para que el usuario nunca pierda una foto
     * recién tomada por resolución alta de cámara moderna.
     */
    fun normalizeCameraCaptureIfNeeded(uri: Uri) {
        if (uri.authority != "${context.packageName}.fileprovider") return
        val size = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
        }.getOrNull() ?: -1L
        if (size in 0..CAMERA_TARGET_MAX_BYTES) return

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxSide <= 0) return

        var sample = 1
        while (maxSide / sample > CAMERA_MAX_DIMENSION) sample *= 2

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return

        try {
            val fileName = uri.lastPathSegment ?: return
            val target = File(File(context.cacheDir, CAMERA_CACHE_DIR), fileName)
            if (target.exists()) {
                FileOutputStream(target).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun validate(uri: Uri): Validation {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)
        val ext = EXT_BY_MIME[mime] ?: inferExtFromUri(uri)
            ?: return Validation.Rejected("Solo se aceptan imágenes JPEG, PNG o WebP.")
        val size = runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
        }.getOrNull() ?: -1
        if (size in 0..MAX_BYTES) return Validation.Ok(ext)
        if (size > MAX_BYTES) {
            return Validation.Rejected("La foto supera el máximo de 5 MB.")
        }
        // Tamaño desconocido (-1): se valida durante la copia por bytes escritos.
        return Validation.Ok(ext)
    }

    private fun inferExtFromUri(uri: Uri): String? {
        val path = uri.lastPathSegment?.lowercase() ?: return null
        return when {
            path.endsWith(".jpg") || path.endsWith(".jpeg") -> "jpg"
            path.endsWith(".png") -> "png"
            path.endsWith(".webp") -> "webp"
            else -> null
        }
    }

    /** Copia el contenido de [uri] al directorio interno. Devuelve ruta relativa. */
    fun copy(uri: Uri, ext: String, targetDir: String = DIR): String {
        val dir = File(context.filesDir, targetDir).apply { mkdirs() }
        val name = "garment_${System.currentTimeMillis()}_${(0..9999).random()}.$ext"
        val dest = File(dir, name)
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output ->
                val copied = input.copyTo(output)
                if (copied > MAX_BYTES) {
                    dest.delete()
                    throw IllegalArgumentException("La foto supera el máximo de 5 MB.")
                }
            }
        } ?: throw IllegalArgumentException("No se pudo leer la imagen seleccionada.")
        return "$targetDir/$name"
    }

    /** Borra un fichero copiado previamente (ruta relativa). */
    fun delete(relativePath: String) {
        runCatching { File(context.filesDir, relativePath).delete() }
    }

    /** Resuelve una ruta relativa a [File] absoluto (null si no existe). */
    fun resolve(relativePath: String?): File? {
        if (relativePath.isNullOrBlank()) return null
        return File(context.filesDir, relativePath).takeIf { it.exists() }
    }
}
