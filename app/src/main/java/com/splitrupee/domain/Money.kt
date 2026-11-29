package com.splitrupee.domain

import java.math.BigDecimal
import java.math.RoundingMode

object Money {

    /** "1,234.5" -> 123450 paise. Returns null for empty or invalid input. */
    fun parse(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("₹", "")
        if (cleaned.isEmpty()) return null
        return try {
            val value = BigDecimal(cleaned)
            if (value.signum() < 0) null
            else value.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
        } catch (e: NumberFormatException) {
            null
        } catch (e: ArithmeticException) {
            null
        }
    }

    /** 12345678 paise -> "₹1,23,456.78" (Indian digit grouping). Whole rupees drop the ".00". */
    fun format(paise: Long): String {
        val negative = paise < 0
        val abs = kotlin.math.abs(paise)
        val rupees = (abs / 100).toString()
        val p = abs % 100
        val grouped = if (rupees.length <= 3) rupees else {
            val last3 = rupees.takeLast(3)
            val rest = rupees.dropLast(3)
            rest.reversed().chunked(2).joinToString(",").reversed() + "," + last3
        }
        val body = if (p == 0L) grouped else grouped + "." + p.toString().padStart(2, '0')
        return (if (negative) "-₹" else "₹") + body
    }

    /** Plain editable form, e.g. 12345 -> "123.45", 10000 -> "100". */
    fun toInput(paise: Long): String =
        BigDecimal.valueOf(paise, 2).stripTrailingZeros().toPlainString()
}
