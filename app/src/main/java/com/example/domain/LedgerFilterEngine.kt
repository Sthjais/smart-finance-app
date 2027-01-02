package com.example.domain

import java.time.LocalDate
import java.time.YearMonth

enum class LedgerSortOrder(val key: String) {
    NEWEST_FIRST("newest"),
    OLDEST_FIRST("oldest"),
    AMOUNT_HIGH_LOW("amount_desc"),
    AMOUNT_LOW_HIGH("amount_asc"),
    TITLE_AZ("title_asc"),
}

data class LedgerFilterQuery(
    val search: String = "",
    val period: String = "month", // day | week | month | last_month | year | all | custom
    val customFromIso: String = "",
    val customToIso: String = "",
    val typeFilter: String = "all",
    val categoryFilter: String? = null,
    val tagFilter: String? = null,
    val paymentMethodFilter: String? = null,
    val minAmountPaise: Long? = null,
    val maxAmountPaise: Long? = null,
    val quickNlFilter: String? = null, // over1k | cash | upi | no_receipt | untagged | dupes
    val sortOrder: LedgerSortOrder = LedgerSortOrder.NEWEST_FIRST,
) {
    val activeExtraFilterCount: Int
        get() {
            var count = 0
            if (period != "month") count++
            if (typeFilter != "all") count++
            if (categoryFilter != null) count++
            if (tagFilter != null) count++
            if (quickNlFilter != null) count++
            if (paymentMethodFilter != null) count++
            if (minAmountPaise != null || maxAmountPaise != null) count++
            if (sortOrder != LedgerSortOrder.NEWEST_FIRST) count++
            return count
        }

    val hasAnyActiveFilter: Boolean
        get() = search.isNotBlank() || activeExtraFilterCount > 0
}

data class LedgerDateSection(
    val isoDate: String,
    val label: String,
    val entries: List<TxRecord>,
    val netPaise: Long,
)

object LedgerFilterEngine {
    fun filterAndSort(
        transactions: List<TxRecord>,
        selectedMemberId: String?,
        activeMonth: String,
        dupeIds: Set<String>,
        query: LedgerFilterQuery,
        today: LocalDate = LocalDate.now(),
    ): List<TxRecord> {
        val yearPrefix = activeMonth.take(4)
        val lastMonthPrefix = runCatching {
            YearMonth.parse(activeMonth).minusMonths(1).toString()
        }.getOrElse { today.minusMonths(1).toString().take(7) }

        val customFrom = query.customFromIso.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val customTo = query.customToIso.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val normalizedRange = when {
            customFrom != null && customTo != null && customFrom.isAfter(customTo) -> customTo to customFrom
            else -> customFrom to customTo
        }
        val q = query.search.trim()
        val qDigitsOnly = q.replace(",", "").replace("₹", "").trim()

        val filtered = AccountingEngine.filterByMember(transactions, selectedMemberId)
            .filter { tx ->
                val txDate = runCatching { LocalDate.parse(tx.date) }.getOrNull()
                val periodOk = when (query.period) {
                    "day" -> tx.date == today.toString()
                    "week" -> txDate != null && !txDate.isBefore(today.minusDays(7)) && !txDate.isAfter(today.plusDays(1))
                    "month" -> tx.date.startsWith(activeMonth)
                    "last_month" -> tx.date.startsWith(lastMonthPrefix)
                    "year" -> tx.date.startsWith(yearPrefix)
                    "custom" -> {
                        if (txDate == null) false
                        else {
                            val fromOk = normalizedRange.first?.let { !txDate.isBefore(it) } ?: true
                            val toOk = normalizedRange.second?.let { !txDate.isAfter(it) } ?: true
                            fromOk && toOk
                        }
                    }
                    else -> true
                }
                val typeOk = query.typeFilter == "all" || tx.type == query.typeFilter
                val catOk = query.categoryFilter == null || tx.category.equals(query.categoryFilter, ignoreCase = true)
                val tagOk = query.tagFilter == null || tx.tags.split(",").any {
                    it.trim().removePrefix("#").equals(query.tagFilter, ignoreCase = true)
                }
                val paymentOk = query.paymentMethodFilter == null ||
                    tx.paymentMethod.equals(query.paymentMethodFilter, ignoreCase = true)
                val minOk = query.minAmountPaise?.let { tx.amountPaise >= it } ?: true
                val maxOk = query.maxAmountPaise?.let { tx.amountPaise <= it } ?: true
                val nlOk = when (query.quickNlFilter) {
                    "over1k" -> tx.amountPaise >= 100_000L
                    "cash" -> tx.paymentMethod.equals("Cash", ignoreCase = true)
                    "upi" -> tx.paymentMethod.equals("UPI", ignoreCase = true)
                    "no_receipt" -> tx.receiptPath.isNullOrBlank()
                    "untagged" -> tx.tags.isBlank()
                    "dupes" -> tx.id in dupeIds
                    else -> true
                }
                val displayDate = DateDisplayFormat.toDisplay(tx.date)
                val rupeesWhole = (tx.amountPaise / 100L).toString()
                val rupeesExact = String.format(java.util.Locale.US, "%.2f", tx.amountPaise / 100.0)
                val searchOk = q.isEmpty() ||
                    tx.description.contains(q, true) ||
                    tx.category.contains(q, true) ||
                    tx.paymentMethod.contains(q, true) ||
                    tx.tags.contains(q, true) ||
                    tx.date.contains(q, true) ||
                    displayDate.contains(q, true) ||
                    displayDate.replace("-", "/").contains(q, true) ||
                    (qDigitsOnly.isNotEmpty() && qDigitsOnly.all { it.isDigit() || it == '.' } &&
                        (rupeesWhole.contains(qDigitsOnly) || rupeesExact.contains(qDigitsOnly)))

                periodOk && typeOk && catOk && tagOk && paymentOk && minOk && maxOk && nlOk && searchOk
            }

        return when (query.sortOrder) {
            LedgerSortOrder.NEWEST_FIRST -> filtered.sortedWith(
                compareByDescending<TxRecord> { it.date }.thenByDescending { it.updatedAt }
            )
            LedgerSortOrder.OLDEST_FIRST -> filtered.sortedWith(
                compareBy<TxRecord> { it.date }.thenBy { it.updatedAt }
            )
            LedgerSortOrder.AMOUNT_HIGH_LOW -> filtered.sortedWith(
                compareByDescending<TxRecord> { it.amountPaise }.thenByDescending { it.date }
            )
            LedgerSortOrder.AMOUNT_LOW_HIGH -> filtered.sortedWith(
                compareBy<TxRecord> { it.amountPaise }.thenByDescending { it.date }
            )
            LedgerSortOrder.TITLE_AZ -> filtered.sortedWith(
                compareBy<TxRecord> { it.description.ifBlank { it.category }.lowercase() }.thenByDescending { it.date }
            )
        }
    }

    fun computeNetPaise(rows: List<TxRecord>): Long = rows.sumOf { tx ->
        when (tx.type) {
            TxType.INCOME.key -> tx.amountPaise
            TxType.TRANSFER.key -> 0L
            else -> -tx.amountPaise
        }
    }

    fun groupByDate(
        rows: List<TxRecord>,
        language: String = "en",
        today: LocalDate = LocalDate.now(),
    ): List<LedgerDateSection> {
        val isHi = language == "hi"
        val yesterday = today.minusDays(1)
        val grouped = LinkedHashMap<String, MutableList<TxRecord>>()
        for (tx in rows) {
            grouped.getOrPut(tx.date) { mutableListOf() }.add(tx)
        }
        return grouped.entries.map { (iso, entries) ->
            val display = DateDisplayFormat.toDisplay(iso)
            val label = when (iso) {
                today.toString() -> if (isHi) "आज • $display" else "Today • $display"
                yesterday.toString() -> if (isHi) "कल • $display" else "Yesterday • $display"
                else -> display
            }
            LedgerDateSection(
                isoDate = iso,
                label = label,
                entries = entries,
                netPaise = computeNetPaise(entries),
            )
        }
    }
}
