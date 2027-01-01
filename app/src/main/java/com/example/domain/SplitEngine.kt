package com.example.domain

import kotlin.math.abs
import kotlin.math.roundToLong

data class SplitSettlement(
    val from: String,
    val to: String,
    val amountPaise: Long,
)

data class SplitGroupSummary(
    val totalSpendPaise: Long,
    val perPersonAvgPaise: Long,
    val paidByPerson: Map<String, Long>,
    val shareByPerson: Map<String, Long>,
    val netBalanceByPerson: Map<String, Long>, // + = gets back, - = owes
    val settlements: List<SplitSettlement>,
)

/**
 * Pure integer-paise split-bill & group tour settlement engine.
 * Guarantees sum(shares) == expense.amountPaise (remainder paise assigned to first participants)
 * and greedily simplifies debts into minimal transfers.
 */
object SplitEngine {

    fun parseSplitsSpec(spec: String): Map<String, Double> {
        if (spec.isBlank()) return emptyMap()
        return spec.split(",")
            .mapNotNull { part ->
                val idx = part.lastIndexOf(':')
                if (idx <= 0) return@mapNotNull null
                val name = part.substring(0, idx).trim()
                val num = part.substring(idx + 1).trim().toDoubleOrNull() ?: return@mapNotNull null
                if (name.isBlank()) null else name to num
            }
            .toMap()
    }

    fun formatSplitsSpec(map: Map<String, Double>): String =
        map.entries.joinToString(",") { "${it.key}:${it.value}" }

    fun computeSharesForExpense(groupParticipants: List<String>, expense: SplitExpense): Map<String, Long> {
        val involved = expense.participantsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { groupParticipants }
            .distinct()
        if (involved.isEmpty() || expense.amountPaise <= 0L) return emptyMap()

        return when (expense.splitMode) {
            "custom" -> {
                val raw = parseSplitsSpec(expense.splitsSpec)
                val out = mutableMapOf<String, Long>()
                involved.forEach { p ->
                    out[p] = ((raw[p] ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
                }
                val sum = out.values.sum()
                if (sum == 0L) equalShares(involved, expense.amountPaise) else out
            }
            "percent" -> {
                val raw = parseSplitsSpec(expense.splitsSpec)
                val totalPct = involved.sumOf { (raw[it] ?: 0.0).coerceAtLeast(0.0) }
                if (totalPct <= 0.0) return equalShares(involved, expense.amountPaise)
                val out = mutableMapOf<String, Long>()
                var assigned = 0L
                involved.forEachIndexed { idx, p ->
                    val share = if (idx == involved.lastIndex) {
                        (expense.amountPaise - assigned).coerceAtLeast(0L)
                    } else {
                        val pct = (raw[p] ?: 0.0).coerceAtLeast(0.0) / totalPct
                        (expense.amountPaise * pct).roundToLong()
                    }
                    out[p] = share
                    assigned += share
                }
                out
            }
            else -> equalShares(involved, expense.amountPaise)
        }
    }

    private fun equalShares(participants: List<String>, amountPaise: Long): Map<String, Long> {
        val n = participants.size.toLong()
        val base = amountPaise / n
        val rem = (amountPaise % n).toInt()
        return participants.mapIndexed { idx, name ->
            name to (base + if (idx < rem) 1L else 0L)
        }.toMap()
    }

    fun summarizeGroup(group: SplitGroup, expenses: List<SplitExpense>): SplitGroupSummary {
        val allNames = (group.participants + expenses.flatMap { e ->
            val extra = e.participantsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            listOf(e.paidBy) + extra
        }).map { it.trim() }.filter { it.isNotBlank() }.distinct()

        val paid = allNames.associateWith { 0L }.toMutableMap()
        val share = allNames.associateWith { 0L }.toMutableMap()
        val net = allNames.associateWith { 0L }.toMutableMap()
        var totalSpend = 0L

        for (exp in expenses) {
            if (exp.amountPaise <= 0L) continue
            if (exp.isSettlement) {
                val receiver = exp.participantsCsv.split(",").firstOrNull()?.trim().orEmpty()
                if (receiver.isNotBlank() && receiver != exp.paidBy) {
                    net[exp.paidBy] = (net[exp.paidBy] ?: 0L) + exp.amountPaise
                    net[receiver] = (net[receiver] ?: 0L) - exp.amountPaise
                }
                continue
            }
            totalSpend += exp.amountPaise
            paid[exp.paidBy] = (paid[exp.paidBy] ?: 0L) + exp.amountPaise
            val expShares = computeSharesForExpense(group.participants, exp)
            expShares.forEach { (person, amt) ->
                share[person] = (share[person] ?: 0L) + amt
            }
        }

        // Net balance = paid - share + settlements
        allNames.forEach { p ->
            net[p] = (net[p] ?: 0L) + (paid[p] ?: 0L) - (share[p] ?: 0L)
        }

        val settlements = computeSettlements(net)
        val avg = if (allNames.isNotEmpty()) totalSpend / allNames.size.toLong() else 0L
        return SplitGroupSummary(
            totalSpendPaise = totalSpend,
            perPersonAvgPaise = avg,
            paidByPerson = paid,
            shareByPerson = share,
            netBalanceByPerson = net,
            settlements = settlements,
        )
    }

    fun computeSettlements(netBalances: Map<String, Long>): List<SplitSettlement> {
        val debtors = netBalances.filter { it.value < -1L }.map { it.key to -it.value }.sortedByDescending { it.second }.toMutableList()
        val creditors = netBalances.filter { it.value > 1L }.map { it.key to it.value }.sortedByDescending { it.second }.toMutableList()
        val result = mutableListOf<SplitSettlement>()
        var i = 0
        var j = 0
        while (i < debtors.size && j < creditors.size) {
            val (dName, dAmt) = debtors[i]
            val (cName, cAmt) = creditors[j]
            val transfer = minOf(dAmt, cAmt)
            if (transfer > 0L) {
                result.add(SplitSettlement(from = dName, to = cName, amountPaise = transfer))
            }
            val remD = dAmt - transfer
            val remC = cAmt - transfer
            if (remD <= 1L) i++ else debtors[i] = dName to remD
            if (remC <= 1L) j++ else creditors[j] = cName to remC
        }
        return result
    }

    fun buildShareSummaryText(
        group: SplitGroup,
        summary: SplitGroupSummary,
        hideAmounts: Boolean,
        language: String = "en",
        upiByPerson: Map<String, String> = emptyMap(),
    ): String {
        val sb = StringBuilder()
        val isHi = language == "hi"
        if (isHi) {
            sb.appendLine("${group.name} — बिल स्प्लिट सारांश")
            sb.appendLine("कुल खर्च: ${Money.formatINR(summary.totalSpendPaise, hideAmounts)}")
            sb.appendLine("प्रति व्यक्ति औसत: ${Money.formatINR(summary.perPersonAvgPaise, hideAmounts)}")
            sb.appendLine()
            sb.appendLine("सदस्य वार बैलेंस:")
            summary.netBalanceByPerson.forEach { (name, bal) ->
                val tag = when {
                    bal > 1L -> "${Money.formatINR(bal, hideAmounts)} वापस मिलेंगे"
                    bal < -1L -> "${Money.formatINR(abs(bal), hideAmounts)} देने हैं"
                    else -> "हिसाब बराबर"
                }
                sb.appendLine("• $name: $tag")
            }
            if (summary.settlements.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("सबसे आसान हिसाब चुकौती:")
                summary.settlements.forEach { s ->
                    sb.appendLine("→ ${s.from} → ${s.to} को ${Money.formatINR(s.amountPaise, hideAmounts)} देंगे")
                    val upi = upiByPerson[s.to]?.trim().orEmpty()
                    if (SplitUpiPrefs.isValidUpiId(upi) && !hideAmounts) {
                        val link = SplitUpiPrefs.buildUpiPayUri(upi, s.to, s.amountPaise, "${group.name} split")
                        if (link.isNotEmpty()) sb.appendLine("  UPI: $upi\n  $link")
                    }
                }
            }
            sb.appendLine()
            sb.append("Super Finance द्वारा तैयार")
        } else {
            sb.appendLine("${group.name} — Bill Split Summary")
            sb.appendLine("Total Spend: ${Money.formatINR(summary.totalSpendPaise, hideAmounts)}")
            sb.appendLine("Avg / Person: ${Money.formatINR(summary.perPersonAvgPaise, hideAmounts)}")
            sb.appendLine()
            sb.appendLine("Balances:")
            summary.netBalanceByPerson.forEach { (name, bal) ->
                val tag = when {
                    bal > 1L -> "gets back ${Money.formatINR(bal, hideAmounts)}"
                    bal < -1L -> "owes ${Money.formatINR(abs(bal), hideAmounts)}"
                    else -> "settled"
                }
                sb.appendLine("• $name: $tag")
            }
            if (summary.settlements.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("Minimal Settlements:")
                summary.settlements.forEach { s ->
                    sb.appendLine("→ ${s.from} pays ${s.to} ${Money.formatINR(s.amountPaise, hideAmounts)}")
                    val upi = upiByPerson[s.to]?.trim().orEmpty()
                    if (SplitUpiPrefs.isValidUpiId(upi) && !hideAmounts) {
                        val link = SplitUpiPrefs.buildUpiPayUri(upi, s.to, s.amountPaise, "${group.name} split")
                        if (link.isNotEmpty()) sb.appendLine("  UPI: $upi\n  $link")
                    }
                }
            }
            sb.appendLine()
            sb.append("Generated with Super Finance")
        }
        return sb.toString().trim()
    }
}
