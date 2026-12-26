package com.example.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID

/**
 * Copies user-selected images from the zero-permission Android Photo Picker into
 * private app-internal storage so booking ticket screenshots persist reliably across restarts.
 */
object BookingImageStore {
    private const val DIR_NAME = "booking_images"

    fun copyFromPickerUri(context: Context, uri: Uri): String? {
        return try {
            val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
            val fileName = "bk_${UUID.randomUUID().toString().take(12)}.jpg"
            val destFile = File(dir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            fileName
        } catch (_: Exception) {
            null
        }
    }

    fun resolveFile(context: Context, localImagePath: String): File? {
        if (localImagePath.isBlank()) return null
        val sanitized = File(localImagePath).name
        val file = File(File(context.filesDir, DIR_NAME), sanitized)
        return file.takeIf { it.exists() }
    }

    fun deleteFile(context: Context, localImagePath: String) {
        resolveFile(context, localImagePath)?.delete()
    }
}
