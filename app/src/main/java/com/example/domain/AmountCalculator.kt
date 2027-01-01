package com.example.domain

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Pure, safe arithmetic evaluator for the Amount input field.
 * Supports +, -, *, ×, /, ÷, decimals, leading negative, and standard operator precedence.
 * Trailing incomplete operators are ignored cleanly so live preview never flickers with errors.
 */
object AmountCalculator {

    private val operatorChars = setOf('+', '-', '*', '/', '×', '÷')

    fun normalize(raw: String): String {
        return raw
            .replace("₹", "")
            .replace(",", "")
            .replace(" ", "")
            .replace('×', '*')
            .replace('÷', '/')
    }

    fun isExpression(raw: String): Boolean {
        val norm = normalize(raw)
        if (norm.isEmpty()) return false
        // Skip leading minus when checking for binary operator
        val body = if (norm.startsWith("-")) norm.substring(1) else norm
        return body.any { it == '+' || it == '-' || it == '*' || it == '/' }
    }

    /**
     * Evaluates an arithmetic expression string to a rounded rupee amount (Double),
     * or returns null if invalid, empty, negative, or divides by zero.
     */
    fun evaluateRupees(raw: String): Double? {
        var expr = normalize(raw)
        if (expr.isEmpty()) return null

        // Strip trailing incomplete operators or decimal dots for live preview
        while (expr.isNotEmpty() && (expr.last() in operatorChars || expr.last() == '.')) {
            expr = expr.dropLast(1)
        }
        if (expr.isEmpty() || expr == "-") return null

        return try {
            val parser = ExpressionParser(expr)
            val value = parser.parseExpression()
            if (!parser.isAtEnd() || value.isNaN() || value.isInfinite()) {
                null
            } else {
                value
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Evaluates the expression to positive integer paise (Long), or null if invalid / <= 0.
     */
    fun evaluateToPaise(raw: String): Long? {
        val rupees = evaluateRupees(raw) ?: return null
        val paise = (rupees * 100.0).roundToLong()
        return if (paise > 0L) paise else null
    }

    /**
     * Formats a live preview string (e.g., "= ₹205" or "= ₹205.50") only when the input
     * contains an arithmetic expression. Returns null for plain numbers or invalid input.
     */
    fun formatPreview(raw: String): String? {
        if (!isExpression(raw)) return null
        val paise = evaluateToPaise(raw) ?: return null
        val whole = paise / 100L
        val frac = abs(paise % 100L)
        return if (frac == 0L) {
            "= ₹$whole"
        } else {
            "= ₹$whole.${frac.toString().padStart(2, '0')}"
        }
    }

    /**
     * Formats a Double value cleanly for placing back into the Amount text field on "=".
     */
    fun formatEditableRupees(paise: Long): String {
        val whole = paise / 100L
        val frac = abs(paise % 100L)
        return if (frac == 0L) {
            whole.toString()
        } else {
            val dec = frac.toString().padStart(2, '0').trimEnd('0')
            "$whole.$dec"
        }
    }

    private class ExpressionParser(private val input: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= input.length

        private fun peek(): Char = if (pos < input.length) input[pos] else '\u0000'

        private fun consume(): Char = input[pos++]

        fun parseExpression(): Double {
            var left = parseTerm()
            while (pos < input.length) {
                when (peek()) {
                    '+' -> {
                        consume()
                        left += parseTerm()
                    }
                    '-' -> {
                        consume()
                        left -= parseTerm()
                    }
                    else -> return left
                }
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parseFactor()
            while (pos < input.length) {
                when (peek()) {
                    '*' -> {
                        consume()
                        left *= parseFactor()
                    }
                    '/' -> {
                        consume()
                        val right = parseFactor()
                        if (abs(right) < 1e-12) throw ArithmeticException("Divide by zero")
                        left /= right
                    }
                    else -> return left
                }
            }
            return left
        }

        private fun parseFactor(): Double {
            if (isAtEnd()) throw IllegalArgumentException("Unexpected end")
            return when (peek()) {
                '+' -> {
                    consume()
                    parseFactor()
                }
                '-' -> {
                    consume()
                    -parseFactor()
                }
                '(' -> {
                    consume()
                    val value = parseExpression()
                    if (peek() == ')') consume()
                    value
                }
                else -> parseNumber()
            }
        }

        private fun parseNumber(): Double {
            val start = pos
            var hasDot = false
            while (pos < input.length) {
                val c = input[pos]
                if (c in '0'..'9') {
                    pos++
                } else if (c == '.' && !hasDot) {
                    hasDot = true
                    pos++
                } else {
                    break
                }
            }
            if (start == pos) throw IllegalArgumentException("Expected number at $pos")
            return input.substring(start, pos).toDouble()
        }
    }
}
