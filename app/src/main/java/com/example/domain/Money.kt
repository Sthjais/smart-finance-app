package com.example.domain

import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Exact integer-paise monetary arithmetic (1 INR = 100 paise).
 * Never store floating-point rupees inside FinanceState or Room.
 */
object Money {
    const val MASKED = "₹••••••"

    fun toPaise(rupees: Double): Long = (rupees * 100.0).roundToLong()

    fun parseRupeesToPaise(input: String): Long {
        val cleaned = input.replace(",", "").replace("₹", "").trim()
        val parsed = cleaned.toDoubleOrNull() ?: return 0L
        return toPaise(parsed)
    }

    fun fromPaise(paise: Long): Double = paise / 100.0

    fun pctOfPaise(paise: Long, pct: Double): Long = (paise * (pct / 100.0)).roundToLong()

    fun addPaise(vararg values: Long): Long = values.sum()

    fun formatINR(paise: Long, hideAmounts: Boolean = false, showPaise: Boolean = false): String {
        if (hideAmounts) return MASKED
        val negative = paise < 0
        val absPaise = abs(paise)
        val rupees = absPaise / 100L
        val remPaise = absPaise % 100L
        val formattedRupees = formatIndianGrouping(rupees)
        val sign = if (negative) "−" else ""
        return if (showPaise && remPaise > 0L) {
            "$sign₹$formattedRupees.${remPaise.toString().padStart(2, '0')}"
        } else {
            "$sign₹$formattedRupees"
        }
    }

    fun formatINRCompact(paise: Long, hideAmounts: Boolean = false): String {
        if (hideAmounts) return MASKED
        val negative = paise < 0
        val absRupees = abs(paise) / 100.0
        val sign = if (negative) "−" else ""
        return when {
            absRupees >= 1_00_00_000.0 -> "$sign₹${"%.2f".format(absRupees / 1_00_00_000.0)}Cr"
            absRupees >= 1_00_000.0 -> "$sign₹${"%.2f".format(absRupees / 1_00_000.0)}L"
            absRupees >= 1_000.0 -> "$sign₹${"%.1f".format(absRupees / 1_000.0)}K"
            else -> formatINR(paise, hideAmounts = false)
        }
    }

    fun formatIndianGrouping(number: Long): String {
        val s = number.toString()
        if (s.length <= 3) return s
        val lastThree = s.takeLast(3)
        val rest = s.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            sb.append(rest[i])
            count++
            if (count == 2 && i != 0) {
                sb.append(',')
                count = 0
            }
        }
        return "${sb.reverse()},$lastThree"
    }

    fun hashPin(pin: String, salt: String = "sff_local_v1"): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, expectedHash: String): Boolean {
        if (expectedHash.isBlank()) return true
        return hashPin(pin) == expectedHash
    }
}
