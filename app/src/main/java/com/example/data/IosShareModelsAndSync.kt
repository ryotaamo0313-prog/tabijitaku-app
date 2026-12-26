package com.example.data

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File

data class TripExportSnapshot(
    val trip: Trip,
    val scheduleEvents: List<ScheduleEvent>,
    val bookings: List<BookingItem>,
    val packingItems: List<PackingItem>,
    val prepTasks: List<PrepTask>,
    val parkPlans: List<ParkPlanItem>,
    val journalEntries: List<JournalEntry> = emptyList(),
    val selectedDate: String? = null
)

enum class ShioriFormat(
    val labelJa: String,
    val shortLabelJa: String,
    val extension: String,
    val shareMimeType: String,
    val saveMimeType: String
) {
    PDF(
        labelJa = "PDFしおり（LINE推奨）",
        shortLabelJa = "PDF",
        extension = "pdf",
        shareMimeType = "application/pdf",
        saveMimeType = "application/pdf"
    ),
    HTML(
        labelJa = "HTMLしおり（ブラウザ向け）",
        shortLabelJa = "HTML",
        extension = "html",
        shareMimeType = "application/octet-stream",
        saveMimeType = "text/html"
    )
}

enum class IcsExportScope(val labelJa: String) {
    ALL("旅程＋宿泊ホテル"),
    HOTELS_ONLY("宿泊ホテルのみ"),
    SELECTED_DAY("選択中の日のみ")
}

enum class TextShareSection(val labelJa: String) {
    ALL("まるごと要約"),
    ITINERARY_HOTELS("旅程・ホテル"),
    PACKING("持ち物・準備"),
    PARKS("3パーク攻略")
}

/**
 * Writes temporary files inside private cacheDir/shared_exports and shares via FileProvider
 * using pure file-attachment Intents (no EXTRA_TEXT conflict with LINE Android).
 * Also supports zero-permission saving via Android Storage Access Framework (CreateDocument).
 */
object IosFileShareHelper {
    private const val EXPORT_DIR_NAME = "shared_exports"
    private const val MAX_CACHED_FILES = 12

    fun shareExportTextAsFile(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String,
        chooserTitle: String,
        prependUtf8Bom: Boolean = false
    ): Result<Unit> {
        val bodyBytes = content.toByteArray(Charsets.UTF_8)
        val finalBytes = if (prependUtf8Bom) {
            byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + bodyBytes
        } else {
            bodyBytes
        }
        return shareExportBytes(
            context = context,
            fileName = fileName,
            mimeType = mimeType,
            bytes = finalBytes,
            chooserTitle = chooserTitle
        )
    }

    fun shareExportBytes(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        chooserTitle: String
    ): Result<Unit> {
        return try {
            val exportDir = File(context.cacheDir, EXPORT_DIR_NAME).apply { mkdirs() }
            pruneOldExports(exportDir)

            val safeName = sanitizeAsciiFileName(fileName)
            val targetFile = File(exportDir, safeName)
            targetFile.writeBytes(bytes)

            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, targetFile)

            // Pure file-only ACTION_SEND: intentionally omit EXTRA_TEXT because LINE Android
            // drops EXTRA_STREAM or errors out when EXTRA_TEXT is present alongside a file URI.
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                clipData = ClipData.newUri(context.contentResolver, safeName, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            grantReadPermissionToTargets(context, sendIntent, contentUri)

            val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newUri(context.contentResolver, safeName, contentUri)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (_: ActivityNotFoundException) {
            Result.failure(IllegalStateException("ファイルを送信できるアプリが見つかりませんでした。"))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("共有ファイルの作成に失敗しました: ${e.localizedMessage ?: "不明なエラー"}"))
        }
    }

    fun writeBytesToUri(
        context: Context,
        destinationUri: Uri,
        bytes: ByteArray
    ): Result<Unit> {
        return try {
            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return Result.failure(IllegalStateException("保存先のファイルを開けませんでした。"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("ファイルの保存に失敗しました: ${e.localizedMessage ?: "不明なエラー"}"))
        }
    }

    fun sharePlainText(
        context: Context,
        chooserTitle: String,
        subject: String,
        body: String
    ): Result<Unit> {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
            Result.success(Unit)
        } catch (_: ActivityNotFoundException) {
            Result.failure(IllegalStateException("共有できるアプリが見つかりませんでした。"))
        }
    }

    fun buildSafeExportFileName(prefix: String, startDate: String, extension: String): String {
        val dateToken = startDate.filter { it.isDigit() || it == '-' }.ifBlank { "trip" }
        val cleanExt = extension.trimStart('.').lowercase().ifBlank { "txt" }
        return sanitizeAsciiFileName("${prefix}_${dateToken}.$cleanExt")
    }

    private fun grantReadPermissionToTargets(context: Context, intent: Intent, uri: Uri) {
        runCatching {
            val pm = context.packageManager
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolveInfos.forEach { info ->
                val pkg = info.activityInfo?.packageName
                if (!pkg.isNullOrBlank()) {
                    runCatching {
                        context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
            }
        }
    }

    private fun sanitizeAsciiFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_')
        return cleaned.ifBlank { "tabijitaku_export.bin" }.take(80)
    }

    private fun pruneOldExports(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        if (files.size > MAX_CACHED_FILES) {
            files.drop(MAX_CACHED_FILES).forEach { runCatching { it.delete() } }
        }
    }
}
