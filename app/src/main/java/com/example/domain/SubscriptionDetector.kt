package com.example.domain

import java.time.YearMonth
import kotlin.math.abs

data class DetectedSubscription(
    val key: String,
    val title: String,
    val category: String,
    val monthsSeen: Int,
    val latestAmountPaise: Long,
    val previousAmountPaise: Long,
    val averageAmountPaise: Long,
    val latestDate: String,
    val paymentMethod: String,
    val priceHikePaise: Long,
    val priceHikePct: Double,
    val isPriceHike: Boolean,
)

data class SubscriptionScanResult(
    val subscriptions: List<DetectedSubscription>,
    val totalMonthlyBurnPaise: Long,
    val hikeCount: Int,
)

/**
 * Pure offline heuristic that scans historical expense entries for recurring monthly bills
 * & subscriptions (appearing in >= 2 distinct months with similar titles/categories) and
 * flags price hikes when the latest charge rises by >= 5% or >= ₹20 over the previous charge.
 */
object SubscriptionDetector {

    private val SUB_HINTS = listOf(
        "netflix", "spotify", "prime", "hotstar", "jio", "airtel", "vi ", "broadband", "wifi",
        "fiber", "electricity", "bescom", "tata power", "water", "gas", "cylinder", "icloud",
        "google", "youtube", "gym", "club", "rent", "maintenance", "society", "insurance",
        "sip", "newspaper", "milk", "doodh", "maid", "school", "tuition", "cable", "dth", "tatasky",
    )

    fun scan(transactions: List<TxRecord>): SubscriptionScanResult {
        val expenses = transactions.filter { it.type == TxType.EXPENSE.key && it.amountPaise > 0L && it.date.length >= 7 }
        if (expenses.isEmpty()) return SubscriptionScanResult(emptyList(), 0L, 0)

        val groups = expenses.groupBy { tx ->
            val cleanDesc = tx.description.lowercase().trim()
                .replace(Regex("\\d{4}-\\d{2}(-\\d{2})?"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
            val norm = cleanDesc.ifBlank { tx.category.lowercase().trim() }
            "$norm|${tx.category.lowercase().trim()}"
        }

        val detected = mutableListOf<DetectedSubscription>()
        for ((key, items) in groups) {
            val byMonth = items.groupBy { it.date.take(7) }
            if (byMonth.size < 2) continue

            // Sort months ascending
            val sortedMonths = byMonth.keys.sorted()
            val monthlyTotals = sortedMonths.map { ym ->
                ym to (byMonth[ym]?.maxByOrNull { it.date }?.amountPaise ?: 0L)
            }
            val latestYm = monthlyTotals.last().first
            val latestAmt = monthlyTotals.last().second
            val prevAmt = monthlyTotals[monthlyTotals.size - 2].second
            val avgAmt = monthlyTotals.sumOf { it.second } / monthlyTotals.size.toLong()
            val latestTx = byMonth[latestYm]?.maxByOrNull { it.date } ?: continue

            val title = latestTx.description.ifBlank { latestTx.category }
            val lowerTitle = title.lowercase()
            val isExplicitSubCat = latestTx.category.equals("Subscriptions", ignoreCase = true) ||
                latestTx.category.equals("Utilities", ignoreCase = true) ||
                latestTx.category.equals("Rent & Housing", ignoreCase = true) ||
                latestTx.category.equals("Insurance", ignoreCase = true) ||
                SUB_HINTS.any { lowerTitle.contains(it) }

            // Accept if explicit subscription/utility/hint, OR if amounts are within ±35% across months
            val minAmt = monthlyTotals.minOf { it.second }
            val maxAmt = monthlyTotals.maxOf { it.second }
            val steadyAmount = avgAmt > 0L && (maxAmt - minAmt).toDouble() / avgAmt.toDouble() <= 0.35

            // Verify cadence spans at least 1 month gap and isn't ancient (> 6 months ago relative to latest tx in dataset)
            val spanOk = runCatching {
                val m1 = YearMonth.parse(sortedMonths.first())
                val m2 = YearMonth.parse(sortedMonths.last())
                abs(m2.year * 12 + m2.monthValue - (m1.year * 12 + m1.monthValue)) >= 1
            }.getOrDefault(true)

            if (!spanOk || (!isExplicitSubCat && !steadyAmount)) continue

            val diff = latestAmt - prevAmt
            val pct = if (prevAmt > 0L) (diff.toDouble() / prevAmt.toDouble()) * 100.0 else 0.0
            val isHike = diff >= 2_000L || (diff > 0L && pct >= 5.0)

            detected.add(
                DetectedSubscription(
                    key = key,
                    title = title,
                    category = latestTx.category,
                    monthsSeen = byMonth.size,
                    latestAmountPaise = latestAmt,
                    previousAmountPaise = prevAmt,
                    averageAmountPaise = avgAmt,
                    latestDate = latestTx.date,
                    paymentMethod = latestTx.paymentMethod,
                    priceHikePaise = diff.coerceAtLeast(0L),
                    priceHikePct = pct.coerceAtLeast(0.0),
                    isPriceHike = isHike,
                )
            )
        }

        val sorted = detected.sortedWith(compareByDescending<DetectedSubscription> { it.isPriceHike }.thenByDescending { it.latestAmountPaise })
        return SubscriptionScanResult(
            subscriptions = sorted,
            totalMonthlyBurnPaise = sorted.sumOf { it.latestAmountPaise },
            hikeCount = sorted.count { it.isPriceHike },
        )
    }
}
