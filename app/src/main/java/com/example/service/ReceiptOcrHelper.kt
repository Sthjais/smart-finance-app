package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.domain.Money
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import kotlin.coroutines.resume

data class CompressedReceipt(
    val savedFilePath: String,
    val originalBytes: Long,
    val compressedBytes: Long,
    val savingsPct: Int,
    val bitmap: Bitmap,
)

data class ParsedReceipt(
    val merchant: String,
    val date: String,
    val totalPaise: Long,
    val gstPaise: Long,
    val category: String,
    val rawText: String,
)

/**
 * On-device JPEG receipt compressor (maxWidth=1024, quality=68) + ML Kit offline OCR parser.
 */
object ReceiptOcrHelper {

    suspend fun compressAndSave(context: Context, uri: Uri): CompressedReceipt? = withContext(Dispatchers.IO) {
        runCatching {
            val origBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            val rawBitmap = BitmapFactory.decodeByteArray(origBytes, 0, origBytes.size) ?: return@withContext null
            val maxWidth = 1024
            val scaled = if (rawBitmap.width > maxWidth) {
                val ratio = maxWidth.toFloat() / rawBitmap.width.toFloat()
                Bitmap.createScaledBitmap(rawBitmap, maxWidth, (rawBitmap.height * ratio).toInt().coerceAtLeast(1), true)
            } else rawBitmap

            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 68, baos)
            val compBytes = baos.toByteArray()

            val dir = File(context.filesDir, "receipts").apply { mkdirs() }
            val outFile = File(dir, "rcpt_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { it.write(compBytes) }

            val pct = if (origBytes.isNotEmpty()) {
                (((origBytes.size - compBytes.size).coerceAtLeast(0)) * 100L / origBytes.size).toInt()
            } else 0

            CompressedReceipt(
                savedFilePath = outFile.absolutePath,
                originalBytes = origBytes.size.toLong(),
                compressedBytes = compBytes.size.toLong(),
                savingsPct = pct,
                bitmap = scaled,
            )
        }.getOrNull()
    }

    suspend fun recognizeText(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result.text ?: "")
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume("")
            }
    }

    fun parseReceiptText(rawText: String): ParsedReceipt {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val merchant = lines.firstOrNull { l -> l.length in 3..42 && l.any { it.isLetter() } } ?: "Scanned Receipt"

        val totalRegex = Regex("""(?i)(?:grand\s*total|net\s*amount|total\s*payable|total|amount\s*paid)[:\s₹rs.]*([0-9,]+(?:\.[0-9]{1,2})?)""")
        val gstRegex = Regex("""(?i)(?:gst|cgst|sgst|tax)[:\s₹rs.]*([0-9,]+(?:\.[0-9]{1,2})?)""")
        val anyAmt = Regex("""([0-9]{1,6}(?:,[0-9]{2,3})*\.[0-9]{2})""")
        val dateIso = Regex("""(\d{4}-\d{2}-\d{2})""")
        val dateDmy = Regex("""(\d{2})[/-](\d{2})[/-](\d{2,4})""")

        var totalPaise = 0L
        for (l in lines.asReversed()) {
            val m = totalRegex.find(l)
            if (m != null) {
                totalPaise = Money.parseRupeesToPaise(m.groupValues[1])
                if (totalPaise > 0L) break
            }
        }
        if (totalPaise == 0L) {
            totalPaise = lines.mapNotNull { anyAmt.find(it)?.groupValues?.get(1) }
                .map { Money.parseRupeesToPaise(it) }
                .maxOrNull() ?: 0L
        }

        val gstPaise = lines.mapNotNull { gstRegex.find(it)?.groupValues?.get(1) }
            .map { Money.parseRupeesToPaise(it) }
            .maxOrNull() ?: 0L

        val date = dateIso.find(rawText)?.groupValues?.get(1) ?: run {
            val m = dateDmy.find(rawText)
            if (m != null) {
                val dd = m.groupValues[1].toIntOrNull() ?: 1
                val mm = m.groupValues[2].toIntOrNull() ?: 1
                val yy = m.groupValues[3]
                val yyyy = if (yy.length == 2) 2000 + (yy.toIntOrNull() ?: 26) else (yy.toIntOrNull() ?: 2026)
                runCatching { LocalDate.of(yyyy, mm.coerceIn(1, 12), dd.coerceIn(1, 28)).toString() }
                    .getOrDefault(LocalDate.now().toString())
            } else LocalDate.now().toString()
        }

        val lower = "$merchant $rawText".lowercase()
        val category = when {
            listOf("dmart", "mart", "super", "grocery", "kirana", "veg").any { lower.contains(it) } -> "Groceries"
            listOf("pharmacy", "apollo", "med", "hospital", "clinic").any { lower.contains(it) } -> "Medical & Health"
            listOf("restaurant", "hotel", "cafe", "dining", "pizza", "food").any { lower.contains(it) } -> "Dining & Food"
            listOf("petrol", "fuel", "hpcl", "bpcl", "indian oil").any { lower.contains(it) } -> "Transport & Fuel"
            listOf("school", "tuition", "book").any { lower.contains(it) } -> "Education"
            else -> "Shopping"
        }

        return ParsedReceipt(merchant, date, totalPaise, gstPaise, category, rawText)
    }

    data class ReceiptStorageStats(
        val count: Int,
        val totalBytes: Long,
    )

    private fun receiptDirs(context: Context): List<File> = listOf(
        File(context.filesDir, "receipts"),
        File(context.cacheDir, "receipts"),
    )

    fun getStorageStats(context: Context): ReceiptStorageStats {
        var count = 0
        var bytes = 0L
        receiptDirs(context).forEach { dir ->
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles()?.forEach { file ->
                    if (file.isFile) {
                        count++
                        bytes += file.length()
                    }
                }
            }
        }
        return ReceiptStorageStats(count = count, totalBytes = bytes)
    }

    /**
     * Deletes cached/compressed receipt photos without removing any ledger entries.
     * When [olderThanDays] is null, deletes all receipt photos; otherwise only files
     * older than the cutoff timestamp.
     * Returns Pair(deletedCount, freedBytes).
     */
    fun cleanupReceipts(
        context: Context,
        olderThanDays: Int? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): Pair<Int, Long> {
        val cutoff = olderThanDays?.let { nowMillis - it.toLong() * 24L * 60L * 60L * 1000L }
        var deletedCount = 0
        var freedBytes = 0L
        receiptDirs(context).forEach { dir ->
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles()?.forEach { file ->
                    if (file.isFile) {
                        val shouldDelete = cutoff == null || file.lastModified() < cutoff
                        if (shouldDelete) {
                            val size = file.length()
                            if (file.delete()) {
                                deletedCount++
                                freedBytes += size
                            }
                        }
                    }
                }
            }
        }
        return deletedCount to freedBytes
    }
}
