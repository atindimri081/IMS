package com.ims.mobile.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Utility for monetary calculations and Indian Rupee (INR, ₹) formatting.
 * All monetary amounts in the database are stored strictly as 64-bit Long paise (1 INR = 100 paise).
 * Floating-point types (Float, Double) are strictly forbidden.
 */
object CurrencyUtils {

    const val PAISE_FACTOR = 100L
    private val BD_PAISE_FACTOR = BigDecimal(PAISE_FACTOR)

    /**
     * Parses a user-input rupee string into paise Long.
     * Supports formats like "150", "150.50", "150.5", "0.75".
     * Returns null if input is empty or invalid.
     * Rejects negative values.
     */
    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim().removePrefix("₹").replace(",", "").trim()
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(BD_PAISE_FACTOR).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Converts paise Long into a BigDecimal with scale 2.
     */
    fun paiseToBigDecimal(paise: Long): BigDecimal {
        return BigDecimal(paise).divide(BD_PAISE_FACTOR, 2, RoundingMode.HALF_UP)
    }

    /**
     * Formats paise Long into standard Indian Rupee string, e.g. "₹150.00" or "₹1,250.50".
     */
    fun formatPaise(paise: Long, includeSymbol: Boolean = true): String {
        val bd = paiseToBigDecimal(paise)
        val symbols = DecimalFormatSymbols(Locale("en", "IN")).apply {
            currencySymbol = "₹"
        }
        val pattern = if (includeSymbol) "₹#,##,##0.00" else "#,##,##0.00"
        val df = DecimalFormat(pattern, symbols)
        return df.format(bd)
    }

    /**
     * Formats paise Long into clean input string without currency symbol, e.g. "150.00" or "150".
     */
    fun formatForInput(paise: Long): String {
        val bd = paiseToBigDecimal(paise).stripTrailingZeros()
        return if (bd.scale() <= 0) {
            bd.setScale(0).toPlainString()
        } else {
            bd.toPlainString()
        }
    }

    /**
     * Calculates profit margin percentage between cost price and selling price.
     * Margin % = ((Selling - Cost) / Selling) * 100.
     * Returns null if selling price is 0.
     */
    fun calculateMarginPercent(costPaise: Long, sellingPaise: Long): BigDecimal? {
        if (sellingPaise <= 0L) return null
        val profit = BigDecimal(sellingPaise - costPaise)
        return profit.multiply(BigDecimal(100))
            .divide(BigDecimal(sellingPaise), 1, RoundingMode.HALF_UP)
    }
}
