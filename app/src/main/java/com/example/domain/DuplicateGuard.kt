package com.example.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Checks whether a candidate transaction (e.g. from shared UPI text, receipt OCR, or manual entry)
 * likely duplicates an existing ledger record.
 * Matches exact amount + same date, OR exact amount within ±1 day with overlapping merchant words.
 */
object DuplicateGuard {

    private val stopWords = setOf(
        "upi", "paid", "sent", "to", "from", "debited", "credited", "rs", "inr", "the", "and", "for",
        "on", "at", "via", "bank", "ref", "utr", "pay", "payment", "receipt", "scanned", "other",
        "txn", "transaction", "account", "card", "cash"
    )

    fun findPotentialDuplicates(
        transactions: List<TxRecord>,
        amountPaise: Long,
        dateIso: String,
        type: String,
        description: String,
        excludeId: String? = null,
    ): List<TxRecord> {
        if (amountPaise <= 0L || transactions.isEmpty()) return emptyList()
        val candidateDate = runCatching { LocalDate.parse(dateIso.trim()) }.getOrNull()
        val candidateTokens = significantTokens(description)

        return transactions.filter { tx ->
            if (excludeId != null && tx.id == excludeId) return@filter false
            if (tx.type != type) return@filter false
            if (tx.amountPaise != amountPaise) return@filter false

            val txDate = runCatching { LocalDate.parse(tx.date.trim()) }.getOrNull()
            if (candidateDate != null && txDate != null) {
                val dayDiff = abs(ChronoUnit.DAYS.between(candidateDate, txDate))
                if (dayDiff == 0L) {
                    true
                } else if (dayDiff <= 1L) {
                    val txTokens = significantTokens(tx.description)
                    if (candidateTokens.isEmpty() || txTokens.isEmpty()) {
                        true
                    } else {
                        candidateTokens.any { it in txTokens }
                    }
                } else {
                    false
                }
            } else {
                tx.date.trim() == dateIso.trim()
            }
        }
    }

    private fun significantTokens(text: String): Set<String> {
        return text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in stopWords }
            .toSet()
    }
}
