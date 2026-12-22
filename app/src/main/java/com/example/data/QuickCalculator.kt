package com.example.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/**
 * Pure-Kotlin safe arithmetic expression parser for quick rough-and-tough calculations.
 * Supports +, -, *, /, ×, ÷, %, parentheses, unary +/-, and decimals without any dynamic eval.
 */
object QuickCalculator {

    data class CalcHistoryItem(
        val expression: String,
        val result: String,
    )

    fun evaluate(rawExpression: String): Double? {
        val cleaned = rawExpression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(",", "")
            .trim()
        if (cleaned.isEmpty()) return null
        // Trim trailing binary operators while user is still typing
        val trimmed = cleaned.trimEnd { it in "+-*/(" }
        if (trimmed.isEmpty()) return null

        return try {
            val parser = Parser(trimmed)
            val value = parser.parseExpression()
            parser.skipWhitespace()
            if (parser.pos != parser.input.length) return null
            if (!value.isFinite()) return null
            value
        } catch (_: Exception) {
            null
        }
    }

    fun formatResult(value: Double): String {
        val normalized = if (abs(value) < 1e-10) 0.0 else value
        val symbols = DecimalFormatSymbols(Locale.US)
        val df = DecimalFormat("#,##0.######", symbols)
        return df.format(normalized)
    }

    /**
     * Checks if the last line in a rough note looks like a math expression (e.g. "120+80*2")
     * and returns " = 280" ready to append, or null if not calculable.
     */
    fun calculateLastLine(noteBody: String): Pair<String, String>? {
        val lastLine = noteBody.lines().lastOrNull { it.isNotBlank() }?.trim() ?: return null
        val exprPart = lastLine.substringBefore("=").trim()
        if (exprPart.isEmpty()) return null
        // Must contain at least one digit and one operator to feel intentional
        val hasDigit = exprPart.any { it.isDigit() }
        val hasOp = exprPart.any { it in "+-*/×÷%" }
        if (!hasDigit || !hasOp) return null
        val value = evaluate(exprPart) ?: return null
        return exprPart to formatResult(value)
    }

    private class Parser(val input: String) {
        var pos: Int = 0

        fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? = if (pos < input.length) input[pos] else null

        private fun eat(expected: Char): Boolean {
            skipWhitespace()
            if (peek() == expected) {
                pos++
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            var left = parseTerm()
            while (true) {
                skipWhitespace()
                when {
                    eat('+') -> {
                        val right = parseTermWithPercentBase(left)
                        left += right
                    }
                    eat('-') -> {
                        val right = parseTermWithPercentBase(left)
                        left -= right
                    }
                    else -> return left
                }
            }
        }

        private fun parseTermWithPercentBase(base: Double): Double {
            val startPos = pos
            val term = parseTerm()
            skipWhitespace()
            if (peek() == '%') {
                pos++
                // e.g. 500 + 10% => 500 + 50; 500 - 10% => 500 - 50
                return if (input.substring(startPos, pos - 1).trim().none { it in "*/" }) {
                    base * (term / 100.0)
                } else {
                    term / 100.0
                }
            }
            return term
        }

        private fun parseTerm(): Double {
            var left = parseFactor()
            while (true) {
                skipWhitespace()
                when {
                    eat('*') -> left *= parseFactor()
                    eat('/') -> {
                        val right = parseFactor()
                        if (abs(right) < 1e-12) throw ArithmeticException("Divide by zero")
                        left /= right
                    }
                    else -> return left
                }
            }
        }

        private fun parseFactor(): Double {
            skipWhitespace()
            if (eat('+')) return parseFactor()
            if (eat('-')) return -parseFactor()

            var value: Double
            if (eat('(')) {
                value = parseExpression()
                eat(')') // lenient if user omitted closing ')'
            } else {
                val start = pos
                while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
                    pos++
                }
                if (pos == start) throw IllegalArgumentException("Unexpected char")
                value = input.substring(start, pos).toDouble()
            }

            skipWhitespace()
            while (peek() == '%') {
                pos++
                value /= 100.0
                skipWhitespace()
            }
            return value
        }
    }
}
