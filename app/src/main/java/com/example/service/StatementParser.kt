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
        val preview = inspectCsv(csvText) ?: return emptyList()
        return parseCsvWithMapping(csvText, preview.suggestedMapping, existing)
    }

    enum class CsvDateFormat(val label: String) {
        AUTO("Auto"),
        DMY("DD/MM/YYYY"),
        MDY("MM/DD/YYYY"),
        YMD("YYYY-MM-DD"),
    }

    data class CsvColumnMapping(
        val headerRowIndex: Int = 0,
        val dateCol: Int = 0,
        val descCol: Int = 1,
        val useSingleAmountColumn: Boolean = false,
        val debitCol: Int = 2,
        val creditCol: Int = 3,
        val amountCol: Int = 2,
        val drCrCol: Int = -1,
        val dateFormat: CsvDateFormat = CsvDateFormat.AUTO,
    )

    data class CsvPreviewData(
        val headers: List<String>,
        val sampleRows: List<List<String>>,
        val headerRowIndex: Int,
        val totalDataRows: Int,
        val suggestedMapping: CsvColumnMapping,
    )

    /**
     * Scans the first ~15 lines of an Indian bank statement CSV to skip preamble/account metadata
     * rows and auto-detect column headers for Date, Description, Debit, Credit, or single Amount + Dr/Cr.
     */
    fun inspectCsv(csvText: String): CsvPreviewData? {
        val rawLines = csvText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (rawLines.size < 2) return null

        val headerKeywords = listOf(
            "date", "txn", "narration", "description", "particular", "remarks",
            "debit", "withdrawal", "credit", "deposit", "amount", "dr/cr", "type", "balance",
        )
        var bestIdx = 0
        var bestScore = -1
        val scanLimit = minOf(15, rawLines.size - 1)
        for (i in 0 until scanLimit) {
            val cols = splitCsvLine(rawLines[i])
            if (cols.size < 3) continue
            val score = cols.sumOf { cell ->
                val l = cell.lowercase()
                if (headerKeywords.any { l.contains(it) }) 2 else 0
            } + if (cols.size >= 4) 1 else 0
            if (score > bestScore) {
                bestScore = score
                bestIdx = i
            }
        }

        val parsedHeaderCols = splitCsvLine(rawLines[bestIdx]).mapIndexed { idx, c ->
            c.trim().ifBlank { "Column ${idx + 1}" }
        }
        val dataLines = rawLines.drop(bestIdx + 1)
            .map { splitCsvLine(it) }
            .filter { it.size >= 2 && it.any { cell -> cell.isNotBlank() } }
        if (dataLines.isEmpty()) return null

        val headersLower = parsedHeaderCols.map { it.lowercase() }
        val dateCol = headersLower.indexOfFirst { it.contains("value date") || it.contains("txn date") || it.contains("transaction date") || it.contains("date") }
            .takeIf { it >= 0 } ?: 0
        val descCol = headersLower.indexOfFirst {
            it.contains("narration") || it.contains("description") || it.contains("particular") || it.contains("remark") || it.contains("detail")
        }.takeIf { it >= 0 } ?: (if (dateCol == 0) 1 else 0).coerceAtMost(parsedHeaderCols.lastIndex)

        val debitCol = headersLower.indexOfFirst {
            it.contains("debit") || it.contains("withdrawal") || it.contains("withdraw") || it == "dr"
        }
        val creditCol = headersLower.indexOfFirst {
            it.contains("credit") || it.contains("deposit") || it == "cr"
        }
        val amountCol = headersLower.indexOfFirst {
            it.contains("amount") || it.contains("txn amt") || it == "amt"
        }
        val drCrCol = headersLower.indexOfFirst {
            it.contains("dr/cr") || it.contains("cr/dr") || it == "type" || it.contains("d/c") || it.contains("debit/credit")
        }

        val useSingleAmount = debitCol < 0 && creditCol < 0 && amountCol >= 0
        val mapping = CsvColumnMapping(
            headerRowIndex = bestIdx,
            dateCol = dateCol.coerceIn(0, parsedHeaderCols.lastIndex),
            descCol = descCol.coerceIn(0, parsedHeaderCols.lastIndex),
            useSingleAmountColumn = useSingleAmount,
            debitCol = (if (debitCol >= 0) debitCol else 2).coerceIn(0, parsedHeaderCols.lastIndex),
            creditCol = (if (creditCol >= 0) creditCol else 3).coerceIn(0, parsedHeaderCols.lastIndex),
            amountCol = (if (amountCol >= 0) amountCol else 2).coerceIn(0, parsedHeaderCols.lastIndex),
            drCrCol = if (drCrCol >= 0) drCrCol.coerceIn(0, parsedHeaderCols.lastIndex) else -1,
            dateFormat = CsvDateFormat.AUTO,
        )

        return CsvPreviewData(
            headers = parsedHeaderCols,
            sampleRows = dataLines.take(4),
            headerRowIndex = bestIdx,
            totalDataRows = dataLines.size,
            suggestedMapping = mapping,
        )
    }

    fun parseCsvWithMapping(
        csvText: String,
        mapping: CsvColumnMapping,
        existing: List<TxRecord>,
    ): List<ParsedImportRow> {
        val existingFps = existing.map { "${it.date}|${it.type}|${it.amountPaise}" }.toSet()
        val rawLines = csvText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (mapping.headerRowIndex + 1 >= rawLines.size) return emptyList()

        val rows = mutableListOf<ParsedImportRow>()
        for (i in (mapping.headerRowIndex + 1) until rawLines.size) {
            val cols = splitCsvLine(rawLines[i])
            if (cols.size < 2) continue

            val rawDate = cols.getOrNull(mapping.dateCol)?.trim().orEmpty()
            val desc = cols.getOrNull(mapping.descCol)?.trim().orEmpty().ifBlank { "Bank Entry" }
            if (rawDate.isBlank()) continue
            val lowerDesc = desc.lowercase()
            if (lowerDesc.contains("opening balance") || lowerDesc.contains("closing balance") || lowerDesc.contains("brought forward")) {
                continue
            }

            val date = extractDateWithFormat(rawDate, mapping.dateFormat) ?: continue

            val (type, amountPaise) = if (mapping.useSingleAmountColumn) {
                val rawAmt = cols.getOrNull(mapping.amountCol)?.trim().orEmpty()
                if (rawAmt.isBlank()) continue
                val cleanAmt = rawAmt.replace(Regex("(?i)\\b(cr|dr)\\b"), "").replace("₹", "").trim()
                val isNegative = cleanAmt.startsWith("-") || cleanAmt.startsWith("(")
                val absPaise = Money.parseRupeesToPaise(cleanAmt.trim('-', '(', ')', ' '))
                if (absPaise <= 0L) continue
                val rawTypeCell = if (mapping.drCrCol >= 0) cols.getOrNull(mapping.drCrCol)?.trim().orEmpty().lowercase() else ""
                val isCredit = rawTypeCell.contains("cr") || rawTypeCell.contains("credit") || rawTypeCell.contains("deposit") ||
                    (rawTypeCell.isBlank() && rawAmt.lowercase().endsWith("cr")) ||
                    (rawTypeCell.isBlank() && !isNegative && (lowerDesc.contains("salary") || lowerDesc.contains("refund") || lowerDesc.contains("interest") || lowerDesc.contains("dividend")))
                val t = when {
                    isCredit -> TxType.INCOME.key
                    lowerDesc.contains("emi") -> TxType.DEBT_PAYMENT.key
                    lowerDesc.contains("sip") || lowerDesc.contains("ppf") -> TxType.SAVING.key
                    else -> TxType.EXPENSE.key
                }
                t to absPaise
            } else {
                val rawDebit = cols.getOrNull(mapping.debitCol)?.trim().orEmpty()
                val rawCredit = cols.getOrNull(mapping.creditCol)?.trim().orEmpty()
                val debitPaise = Money.parseRupeesToPaise(rawDebit.replace("₹", "").replace(Regex("(?i)\\bdr\\b"), "").trim())
                val creditPaise = Money.parseRupeesToPaise(rawCredit.replace("₹", "").replace(Regex("(?i)\\bcr\\b"), "").trim())
                when {
                    debitPaise > 0L && creditPaise == 0L -> {
                        val t = if (lowerDesc.contains("emi")) TxType.DEBT_PAYMENT.key
                        else if (lowerDesc.contains("sip") || lowerDesc.contains("ppf")) TxType.SAVING.key
                        else TxType.EXPENSE.key
                        t to debitPaise
                    }
                    creditPaise > 0L -> TxType.INCOME.key to creditPaise
                    debitPaise > 0L -> TxType.EXPENSE.key to debitPaise
                    else -> continue
                }
            }

            val payment = guessPaymentMethod(lowerDesc)
            val category = guessCategory(lowerDesc, desc, type)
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

    private fun extractDateWithFormat(text: String, format: CsvDateFormat): String? {
        val trimmed = text.trim()
        dateIsoRegex.find(trimmed)?.let { return it.groupValues[1] }

        // Support "12 Dec 2026" or "12-Dec-26"
        val monthNameMatch = Regex("""(?i)\b(\d{1,2})[\s/-]+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*[\s/-]+(\d{2,4})\b""").find(trimmed)
        if (monthNameMatch != null) {
            val dd = monthNameMatch.groupValues[1].toIntOrNull() ?: 1
            val monMap = mapOf(
                "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
                "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
            )
            val mm = monMap[monthNameMatch.groupValues[2].lowercase().take(3)] ?: 1
            val yyRaw = monthNameMatch.groupValues[3]
            val yyyy = if (yyRaw.length == 2) 2000 + (yyRaw.toIntOrNull() ?: 26) else (yyRaw.toIntOrNull() ?: 2026)
            return runCatching { LocalDate.of(yyyy, mm, dd).format(DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        }

        val slashMatch = Regex("""\b(\d{1,2})[/-](\d{1,2})[/-](\d{2,4})\b""").find(trimmed)
        if (slashMatch != null) {
            val p1 = slashMatch.groupValues[1].toIntOrNull() ?: return null
            val p2 = slashMatch.groupValues[2].toIntOrNull() ?: return null
            val yyRaw = slashMatch.groupValues[3]
            val yyyy = if (yyRaw.length == 2) 2000 + (yyRaw.toIntOrNull() ?: 26) else (yyRaw.toIntOrNull() ?: 2026)
            val (dd, mm) = when (format) {
                CsvDateFormat.MDY -> p2 to p1
                CsvDateFormat.DMY -> p1 to p2
                CsvDateFormat.YMD -> p2 to p1
                CsvDateFormat.AUTO -> if (p1 <= 12 && p2 > 12) p2 to p1 else p1 to p2
            }
            return runCatching { LocalDate.of(yyyy, mm, dd).format(DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        }
        return null
    }

    private fun extractDate(text: String): String =
        extractDateWithFormat(text, CsvDateFormat.AUTO) ?: LocalDate.now().toString()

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
