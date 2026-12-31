package com.example.domain

import java.time.LocalDate
import java.util.UUID

/**
 * Deterministic offline parser for English, Hinglish (Romanized Hindi), and Devanagari Hindi commands.
 * Examples:
 * - "Spent 450 on groceries at DMart via UPI"
 * - "Chai 20 rupey UPI"
 * - "Doodh saath rupaye cash"
 * - "Sabzi 180" / "सब्जी 180"
 * - "चाय 20 रुपये UPI"
 * - "Bijli bill 1400"
 * - "Tankha 80000" / "वेतन 80000"
 * - "Bachat 10000 SIP"
 * - "Ghar ka EMI 25000"
 */
object VoiceCommandParser {

    private val amountRegex = Regex(
        """(?:₹|rs\.?|inr|rupees?|rupey|rupaye|rupaya|रुपये|रुपए|रुपया)?\s*(\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)\s*(?:rs\.?|rupees?|rupey|rupaye|rupaya|रुपये|रुपए|रुपया|inr|/-|k\b)?""",
        RegexOption.IGNORE_CASE,
    )

    private val wordNumbers = listOf(
        // Multi-word phrases first so they match before single words
        "dedh hazaar" to 1500.0, "dedh hajar" to 1500.0,
        "dhai hazaar" to 2500.0, "dhai hajar" to 2500.0,
        "dedh sau" to 150.0, "dhai sau" to 250.0,
        "paanch sau" to 500.0, "panch sau" to 500.0,
        "do sau" to 200.0, "teen sau" to 300.0, "char sau" to 400.0,
        "chhah sau" to 600.0, "saat sau" to 700.0, "aath sau" to 800.0, "nau sau" to 900.0,
        "ek hazaar" to 1000.0, "ek hajar" to 1000.0,
        "do hazaar" to 2000.0, "do hajar" to 2000.0,
        "paanch hazaar" to 5000.0, "panch hajar" to 5000.0,
        "das hazaar" to 10000.0, "das hajar" to 10000.0,
        // Single-word Hindi/Hinglish/English numbers
        "ek lakh" to 100000.0, "lakh" to 100000.0,
        "hazaar" to 1000.0, "hajar" to 1000.0, "thousand" to 1000.0,
        "sau" to 100.0, "hundred" to 100.0,
        "pachpan" to 55.0, "pachaas" to 50.0, "pachas" to 50.0, "fifty" to 50.0,
        "saath" to 60.0, "sath" to 60.0, "sattar" to 70.0,
        "assi" to 80.0, "nabbe" to 90.0,
        "chalis" to 40.0, "chaalis" to 40.0, "tees" to 30.0,
        "pachis" to 25.0, "pachees" to 25.0,
        "bees" to 20.0, "bis" to 20.0, "twenty" to 20.0,
        "pandrah" to 15.0, "das" to 10.0, "ten" to 10.0,
    )

    private fun normalizeDevanagariDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                in '०'..'९' -> sb.append(('0'.code + (ch.code - '०'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parse(spokenText: String, defaultMemberId: String, today: LocalDate = LocalDate.now()): TxRecord? {
        val raw = normalizeDevanagariDigits(spokenText.trim())
        if (raw.isBlank()) return null
        val lower = raw.lowercase()

        var rupees: Double? = amountRegex.findAll(raw)
            .mapNotNull { m ->
                val cleaned = m.groupValues[1].replace(",", "")
                val v = cleaned.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@mapNotNull null
                if (m.value.trim().endsWith("k", ignoreCase = true) && v < 1000.0) v * 1000.0 else v
            }
            .firstOrNull()

        if (rupees == null) {
            rupees = wordNumbers.firstOrNull { (phrase, _) ->
                Regex("""\b${Regex.escape(phrase)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(lower)
            }?.second
        }

        val amountRupees = rupees ?: return null
        val paise = Money.toPaise(amountRupees)
        if (paise <= 0L) return null

        fun hasAnyWord(vararg words: String): Boolean =
            words.any { w ->
                // Devanagari tokens may fail Java ASCII \b word boundaries; use contains for non-ASCII.
                if (w.any { it.code > 127 }) lower.contains(w)
                else Regex("""\b${Regex.escape(w)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(lower)
            }

        val type = when {
            hasAnyWord(
                "salary", "received", "earned", "income", "bonus", "refund", "freelance", "dividend",
                "mila", "mile", "aaya", "aayi", "tankha", "tankhwah", "vetan", "kamai",
                "वेतन", "तनख्वाह", "मिला", "मिली", "आया", "आई", "आय", "बोनस", "कमाई", "रिफंड",
            ) -> TxType.INCOME.key

            hasAnyWord(
                "emi", "loan", "debt", "kist", "kisht", "karz", "udhaar",
                "लोन", "ईएमआई", "किस्त", "कर्ज", "कर्ज़",
            ) || lower.contains("credit card bill") -> TxType.DEBT_PAYMENT.key

            hasAnyWord(
                "saved", "saving", "savings", "invest", "invested", "sip", "ppf", "nps", "fd", "rd", "gold",
                "bachat", "nivesh", "sona", "बचत", "निवेश", "सोना", "एसआईपी",
            ) || lower.contains("mutual fund") -> TxType.SAVING.key

            hasAnyWord("transfer", "ट्रांसफर") || lower.contains("sent to") -> TxType.TRANSFER.key
            else -> TxType.EXPENSE.key
        }

        val category = when (type) {
            TxType.INCOME.key -> when {
                hasAnyWord("freelance", "फ्रीलांस") -> "Freelance"
                hasAnyWord("bonus", "बोनस") -> "Bonus"
                hasAnyWord("rent", "kiraya", "किराया") -> "Rental Income"
                hasAnyWord("refund", "रिफंड") -> "Refund"
                hasAnyWord("interest", "byaj", "ब्याज") -> "Interest"
                hasAnyWord("dividend", "डिविडेंड") -> "Dividends"
                else -> "Salary"
            }
            TxType.DEBT_PAYMENT.key -> when {
                hasAnyWord("home", "ghar", "makan", "घर", "होम") -> "Home Loan EMI"
                hasAnyWord("car", "gaadi", "gadi", "कार", "गाड़ी") -> "Car Loan EMI"
                lower.contains("credit card") || lower.contains("क्रेडिट कार्ड") -> "Credit Card Bill"
                else -> "Personal Loan EMI"
            }
            TxType.SAVING.key -> when {
                hasAnyWord("sip", "एसआईपी") || lower.contains("mutual fund") -> "Mutual Fund SIP"
                hasAnyWord("ppf") -> "PPF"
                hasAnyWord("nps") -> "NPS"
                hasAnyWord("fd", "rd") -> "FD / RD"
                hasAnyWord("gold", "sona", "सोना") -> "Gold"
                lower.contains("emergency") -> "Emergency Fund"
                else -> "Goal Savings"
            }
            TxType.TRANSFER.key -> "Internal Transfer"
            else -> when {
                hasAnyWord(
                    "grocery", "groceries", "dmart", "bigbasket", "blinkit", "zepto", "sabzi", "sabji",
                    "milk", "doodh", "dudh", "vegetable", "vegetables", "ration", "kirana", "atta", "dal", "chawal", "fal", "fruit", "fruits",
                    "सब्जी", "दूध", "किराना", "राशन", "फल", "दाल", "आटा", "चावल", "ग्रोसरी",
                ) -> "Groceries"

                hasAnyWord(
                    "food", "dinner", "lunch", "breakfast", "coffee", "tea", "chai", "chay", "nashta", "nasta",
                    "khana", "roti", "paneer", "swiggy", "zomato", "restaurant", "cafe", "dining", "pizza", "burger", "snack", "snacks", "samosa", "mithai",
                    "चाय", "खाना", "नाश्ता", "कॉफी", "कॉफ़ी", "पिज़्ज़ा", "समोसा", "मिठाई", "रेस्टोरेंट", "भोजन",
                ) -> "Dining & Food"

                hasAnyWord(
                    "fuel", "petrol", "diesel", "uber", "ola", "rapido", "auto", "riksha", "rickshaw", "cab", "metro",
                    "train", "bus", "transport", "safar", "bhada", "kiraya auto",
                    "पेट्रोल", "डीजल", "ऑटो", "रिक्शा", "टैक्सी", "कैब", "मेट्रो", "बस", "ट्रेन", "यात्रा",
                ) -> "Transport & Fuel"

                hasAnyWord(
                    "electric", "electricity", "bijli", "wifi", "broadband", "internet", "water", "paani", "pani",
                    "gas", "cylinder", "bill", "recharge", "mobile", "utility", "utilities",
                    "बिजली", "बिल", "पानी", "गैस", "सिलेंडर", "रिचार्ज", "मोबाइल", "इंटरनेट",
                ) -> "Utilities"

                hasAnyWord("rent", "house", "maintenance", "kiraya", "makan", "किराया", "मकान", "रूम") -> "Rent & Housing"

                hasAnyWord(
                    "medicine", "medicines", "medical", "doctor", "pharmacy", "hospital", "health", "dawai", "dava", "davai", "checkup", "test",
                    "दवाई", "दवा", "डॉक्टर", "अस्पताल", "मेडिकल", "जांच",
                ) -> "Medical & Health"

                hasAnyWord("school", "fee", "fees", "tuition", "book", "books", "course", "education", "kitab", "स्कूल", "फीस", "किताब", "पढ़ाई") -> "Education"

                hasAnyWord("netflix", "spotify", "prime", "youtube", "hotstar", "subscription", "सब्सक्रिप्शन") -> "Subscriptions"

                hasAnyWord("movie", "cinema", "film", "game", "entertainment", "मूवी", "सिनेमा", "फिल्म") -> "Entertainment"

                hasAnyWord("shirt", "shoe", "shoes", "clothes", "kapde", "kapda", "amazon", "flipkart", "myntra", "shopping", "mall", "कपड़े", "जूते", "शॉपिंग") -> "Shopping"

                hasAnyWord("flight", "hotel", "trip", "travel", "ticket", "ghoomne", "होटल", "टिकट", "फ्लाइट") -> "Travel"

                hasAnyWord("insurance", "lic", "policy", "bima", "बीमा", "पॉलिसी") -> "Insurance"

                hasAnyWord("gift", "charity", "donation", "daan", "tohfa", "उपहार", "दान", "गिफ्ट") -> "Gifts & Charity"
                else -> "Other"
            }
        }

        val paymentMethod = when {
            hasAnyWord("cash", "nagad", "nakad", "कैश", "नकद") -> "Cash"
            hasAnyWord("card", "credit", "debit", "कार्ड", "क्रेडिट", "डेबिट") -> "Card"
            hasAnyWord("netbanking", "neft", "imps", "नेटबैंकिंग") || lower.contains("net banking") -> "NetBanking"
            hasAnyWord("autopay", "ऑटोपे") || lower.contains("auto-debit") || lower.contains("auto debit") || lower.contains("ऑटो डेबिट") -> "Auto-Debit"
            hasAnyWord("upi", "gpay", "phonepe", "paytm", "bhim", "यूपीआई", "गूगल पे", "फोनपे", "पेटीएम") -> "UPI"
            else -> "UPI"
        }

        val cleanDesc = raw
            .replace(Regex("^(?:i\\s+)?(?:spent|paid|bought|added|received|earned|got|saved|maine|mene|मैंने)\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            .ifBlank { category }

        return TxRecord(
            id = UUID.randomUUID().toString(),
            date = today.toString(),
            type = type,
            amountPaise = paise,
            category = category,
            description = cleanDesc,
            memberId = defaultMemberId,
            paymentMethod = paymentMethod,
            updatedAt = System.currentTimeMillis(),
        )
    }
}
