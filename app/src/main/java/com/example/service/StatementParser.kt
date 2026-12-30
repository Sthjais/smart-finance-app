package com.example.service

import com.example.domain.Money
import com.example.domain.TxRecord
import com.example.domain.TxType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

data class ParsedImportRow(
    val id: String = UUID.randomUUID().toString(),
    val date: String,
    val type: String, // income | expense | saving | debt_payment
    val amountPaise: Long,
    val category: String,
    val description: String,
    val paymentMethod: String,
    val isDuplicate: Boolean = false,
    val selected: Boolean = true,
) {
    fun toTxRecord(memberId: String): TxRecord = TxRecord(
        id = id,
        date = date,
        type = type,
        amountPaise = amountPaise,
        category = category,
        description = description,
        memberId = memberId,
        paymentMethod = paymentMethod,
    )
}

/**
 * 100% offline Indian Bank CSV & UPI / Card / Bank SMS Alert parser.
 * Zero READ_SMS permission required — works strictly on pasted text or SAF-picked CSV.
 */
object StatementParser {
    private val amountRegex = Regex("""(?i)(?:rs\.?|inr|₹)\s*([0-9,]+(?:\.[0-9]{1,2})?)""")
    private val dateIsoRegex = Regex("""(\d{4}-\d{2}-\d{2})""")
    private val dateDmyRegex = Regex("""(\d{2})[/-](\d{2})[/-](\d{2,4})""")
    private val merchantRegex = Regex("""(?i)(?:to|at|towards|from|info[:\s-]+)\s+([A-Za-z0-9 &._'-]{2,36})""")

    fun parseSmsBlock(rawText: String, existing: List<TxRecord>): List<ParsedImportRow> {
        val existingFps = existing.map { "${it.date}|${it.type}|${it.amountPaise}" }.toSet()
        val blocks = rawText.split(Regex("""\n{2,}|\r\n\r\n"""))
            .flatMap { if (it.length > 260) it.split('\n') else listOf(it) }
            .map { it.trim() }
            .filter { it.length > 8 }

        val rows = mutableListOf<ParsedImportRow>()
        for (line in blocks) {
            val amtMatch = amountRegex.find(line) ?: continue
            val amountPaise = Money.parseRupeesToPaise(amtMatch.groupValues[1])
            if (amountPaise <= 0L) continue

            val lower = line.lowercase()
            val isCredit = lower.contains("credited") || lower.contains("received") || lower.contains("deposited") || lower.contains("refund")
            val isEmi = lower.contains("emi") || lower.contains("loan")
            val isSip = lower.contains("sip") || lower.contains("mutual fund") || lower.contains("ppf") || lower.contains("nps")
            val type = when {
                isCredit -> TxType.INCOME.key
                isEmi -> TxType.DEBT_PAYMENT.key
                isSip -> TxType.SAVING.key
                else -> TxType.EXPENSE.key
            }

            val date = extractDate(line)
            val merchant = extractMerchant(line)
            val paymentMethod = guessPaymentMethod(lower)
            val category = guessCategory(lower, merchant, type)
            val fp = "$date|$type|$amountPaise"

            rows.add(
                ParsedImportRow(
                    date = date,
                    type = type,
                    amountPaise = amountPaise,
                    category = category,
                    description = merchant,
                    paymentMethod = paymentMethod,
                    isDuplicate = existingFps.contains(fp),
                    selected = !existingFps.contains(fp),
                )
            )
        }
        return rows
    }

    fun parseCsv(csvText: String, existing: List<TxRecord>): List<ParsedImportRow> {
        val existingFps = existing.map { "${it.date}|${it.type}|${it.amountPaise}" }.toSet()
        val lines = csvText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 2) return emptyList()
        val rows = mutableListOf<ParsedImportRow>()
        for (i in 1 until lines.size) {
            val cols = splitCsvLine(lines[i])
            if (cols.size < 3) continue
            val date = extractDate(cols[0])
            val desc = cols.getOrNull(1)?.trim().orEmpty().ifBlank { "Bank Entry" }
            val col2 = cols.getOrNull(2).orEmpty()
            val col3 = cols.getOrNull(3).orEmpty()
            val col4 = cols.getOrNull(4).orEmpty()

            val debitPaise = Money.parseRupeesToPaise(col2)
            val creditPaise = Money.parseRupeesToPaise(col3)
            val (type, amountPaise) = when {
                col2.isNotBlank() && debitPaise > 0L && (col3.isBlank() || creditPaise == 0L) -> {
                    val lower = desc.lowercase()
                    val t = if (lower.contains("emi")) TxType.DEBT_PAYMENT.key else if (lower.contains("sip") || lower.contains("ppf")) TxType.SAVING.key else TxType.EXPENSE.key
                    t to debitPaise
                }
                creditPaise > 0L -> TxType.INCOME.key to creditPaise
                col4.isNotBlank() && debitPaise > 0L -> TxType.EXPENSE.key to debitPaise
                else -> continue
            }
            val lower = desc.lowercase()
            val payment = guessPaymentMethod(lower)
            val category = guessCategory(lower, desc, type)
            val fp = "$date|$type|$amountPaise"
            rows.add(
                ParsedImportRow(
                    date = date,
                    type = type,
                    amountPaise = amountPaise,
                    category = category,
                    description = desc.take(48),
                    paymentMethod = payment,
                    isDuplicate = existingFps.contains(fp),
                    selected = !existingFps.contains(fp),
                )
            )
        }
        return rows
    }

    private fun extractDate(text: String): String {
        dateIsoRegex.find(text)?.let { return it.groupValues[1] }
        dateDmyRegex.find(text)?.let { m ->
            val dd = m.groupValues[1].toIntOrNull() ?: 1
            val mm = m.groupValues[2].toIntOrNull() ?: 1
            val yyRaw = m.groupValues[3]
            val yyyy = if (yyRaw.length == 2) 2000 + (yyRaw.toIntOrNull() ?: 26) else (yyRaw.toIntOrNull() ?: 2026)
            return runCatching { LocalDate.of(yyyy, mm.coerceIn(1, 12), dd.coerceIn(1, 28)).format(DateTimeFormatter.ISO_LOCAL_DATE) }
                .getOrDefault(LocalDate.now().toString())
        }
        return LocalDate.now().toString()
    }

    private fun extractMerchant(line: String): String {
        val m = merchantRegex.find(line)
        if (m != null) {
            val cleaned = m.groupValues[1]
                .replace(Regex("""(?i)\b(on|ref|upi|via|avl|bal|not|you|card|a/c)\b.*"""), "")
                .trim(' ', '.', '-', ',', ':')
            if (cleaned.length >= 2) return cleaned.take(40)
        }
        return line.take(36)
    }

    private fun guessPaymentMethod(lower: String): String = when {
        lower.contains("upi") || lower.contains("gpay") || lower.contains("phonepe") || lower.contains("paytm") -> "UPI"
        lower.contains("card") || lower.contains("pos") -> "Card"
        lower.contains("neft") || lower.contains("imps") || lower.contains("rtgs") -> "NetBanking"
        lower.contains("ach") || lower.contains("ecs") || lower.contains("auto") || lower.contains("emi") -> "Auto-Debit"
        lower.contains("atm") || lower.contains("cash") -> "Cash"
        else -> "UPI"
    }

    private fun guessCategory(lower: String, merchant: String, type: String): String {
        if (type == TxType.INCOME.key) {
            return when {
                lower.contains("salary") -> "Salary"
                lower.contains("dividend") -> "Dividends"
                lower.contains("interest") -> "Interest"
                lower.contains("refund") -> "Refund"
                else -> "Other Income"
            }
        }
        if (type == TxType.DEBT_PAYMENT.key) return if (lower.contains("card")) "Credit Card Bill" else "Home Loan EMI"
        if (type == TxType.SAVING.key) return if (lower.contains("ppf")) "PPF" else "Mutual Fund SIP"
        val combined = "$lower ${merchant.lowercase()}"
        return when {
            listOf("dmart", "bigbasket", "blinkit", "zepto", "grocery", "supermarket", "kirana", "reliance smart").any { combined.contains(it) } -> "Groceries"
            listOf("swiggy", "zomato", "restaurant", "cafe", "dining", "food", "pizza", "domino").any { combined.contains(it) } -> "Dining & Food"
            listOf("uber", "ola", "petrol", "fuel", "hpcl", "bpcl", "ioc", "metro", "fastag").any { combined.contains(it) } -> "Transport & Fuel"
            listOf("apollo", "pharmacy", "hospital", "clinic", "med", "1mg", "health").any { combined.contains(it) } -> "Medical & Health"
            listOf("bescom", "electricity", "jio", "airtel", "water", "gas", "bill", "broadband").any { combined.contains(it) } -> "Utilities"
            listOf("amazon", "flipkart", "myntra", "ajio", "shopping", "mall").any { combined.contains(it) } -> "Shopping"
            listOf("school", "tuition", "college", "fees", "book").any { combined.contains(it) } -> "Education"
            listOf("lic", "insurance", "policy", "star health").any { combined.contains(it) } -> "Insurance"
            listOf("netflix", "hotstar", "spotify", "prime", "subscription").any { combined.contains(it) } -> "Subscriptions"
            listOf("rent", "landlord", "society").any { combined.contains(it) } -> "Rent & Housing"
            else -> "Other"
        }
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (c in line) {
            when {
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> { result.add(sb.toString()); sb.clear() }
                else -> sb.append(c)
            }
        }
        result.add(sb.toString())
        return result
    }
}
