package com.example.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.example.domain.AlertSchedulePrefs
import com.example.domain.AppSettings
import com.example.domain.AutoTagRulePrefs
import com.example.domain.BudgetRolloverPrefs
import com.example.domain.HouseholdState
import com.example.domain.SmartDefaultsPrefs
import com.example.domain.SplitUpiPrefs
import com.example.domain.SyncEngine
import com.example.domain.TxRecord
import java.time.YearMonth

data class BackupAgeInfo(
    val label: String,
    val tier: String, // "fresh" | "warn" | "overdue" | "never"
    val daysAgo: Long,
)

/**
 * Zero-dependency Android Storage Access Framework (SAF) auto-backup helper.
 * Saves rolling full v3 JSON backups (all 15 tables + AppSettings, NO receipts)
 * plus a yearly Indian Financial Year archive into any user-picked folder
 * (e.g. Documents/SmartFamilyFinance or a Google Drive-synced folder).
 */
object SafAutoBackup {

    private const val LATEST_FILE = "SFF_AutoBackup_Latest.json"
    private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

    fun persistFolderPermission(context: Context, treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
    }

    fun shouldRunWeeklyBackup(settings: AppSettings, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!settings.autoBackupEnabled || settings.backupFolderUri.isBlank()) return false
        return (nowMillis - settings.lastBackupAtMillis) >= SEVEN_DAYS_MS
    }

    fun formatBackupAge(lastBackupAtMillis: Long, nowMillis: Long = System.currentTimeMillis(), lang: String = "en"): BackupAgeInfo {
        if (lastBackupAtMillis <= 0L) {
            return BackupAgeInfo(
                label = if (lang == "hi") "अभी तक कोई बैकअप नहीं" else "Never backed up",
                tier = "never",
                daysAgo = -1L,
            )
        }
        val diffMs = (nowMillis - lastBackupAtMillis).coerceAtLeast(0L)
        val days = diffMs / (24L * 60L * 60L * 1000L)
        val label = when {
            days == 0L -> if (lang == "hi") "आज बैकअप लिया गया" else "Backed up today"
            days == 1L -> if (lang == "hi") "1 दिन पहले बैकअप" else "Last backup: 1 day ago"
            else -> if (lang == "hi") "$days दिन पहले बैकअप" else "Last backup: $days days ago"
        }
        val tier = when {
            days <= 7L -> "fresh"
            days <= 14L -> "warn"
            else -> "overdue"
        }
        return BackupAgeInfo(label = label, tier = tier, daysAgo = days)
    }

    fun currentFyStartYear(ym: YearMonth = YearMonth.now()): Int =
        if (ym.monthValue >= 4) ym.year else ym.year - 1

    fun fyFileName(startYear: Int): String {
        val shortEnd = ((startYear + 1) % 100).toString().padStart(2, '0')
        return "SFF_Archive_FY_${startYear}-${shortEnd}.json"
    }

    fun filterForFinancialYear(transactions: List<TxRecord>, startYear: Int): List<TxRecord> {
        val start = "$startYear-04-01"
        val end = "${startYear + 1}-03-31"
        return transactions.filter { it.date >= start && it.date <= end }
    }

    fun writeBackupToFolder(context: Context, treeUriStr: String, state: HouseholdState): Result<String> {
        return runCatching {
            val treeUri = Uri.parse(treeUriStr)
            val rules = AutoTagRulePrefs.loadRules(context)
            val smartDefaults = SmartDefaultsPrefs.exportToJson(context)
            val rollovers = BudgetRolloverPrefs.exportToJson(context)
            val splitUpis = SplitUpiPrefs.exportToJson(context)
            val alertCfg = AlertSchedulePrefs.exportToJson(context)
            val fullJson = SyncEngine.exportStateToJson(state, rules, smartDefaults, rollovers, splitUpis, alertCfg)
            writeTextFileInTree(context, treeUri, LATEST_FILE, "application/json", fullJson)

            // Also write a rolling Indian Financial Year archive file for multi-year retention
            val fyStart = currentFyStartYear()
            val fyState = state.copy(transactions = filterForFinancialYear(state.transactions, fyStart))
            val fyName = fyFileName(fyStart)
            writeTextFileInTree(
                context,
                treeUri,
                fyName,
                "application/json",
                SyncEngine.exportStateToJson(fyState, rules, smartDefaults, rollovers, splitUpis, alertCfg),
            )

            "$LATEST_FILE + $fyName"
        }
    }

    private fun writeTextFileInTree(
        context: Context,
        treeUri: Uri,
        displayName: String,
        mimeType: String,
        content: String,
    ): Uri {
        val resolver = context.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)

        var existingUri: Uri? = null
        resolver.query(
            childrenUri,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val name = cursor.getString(1)
                if (name == displayName) {
                    existingUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                    break
                }
            }
        }

        val targetUri = existingUri ?: run {
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            DocumentsContract.createDocument(resolver, parentUri, mimeType, displayName)
                ?: error("Could not create $displayName in chosen folder")
        }

        val out = resolver.openOutputStream(targetUri, "wt")
            ?: resolver.openOutputStream(targetUri, "w")
            ?: error("Could not open $displayName for writing")
        out.use { it.write(content.toByteArray(Charsets.UTF_8)) }
        return targetUri
    }
}
