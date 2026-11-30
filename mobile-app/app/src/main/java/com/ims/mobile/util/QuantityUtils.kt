package com.ims.mobile.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Utility for exact, non-floating-point stock quantity calculations and formatting.
 * All quantities in the database are stored as signed 64-bit Long milli-units (factor 1,000, 3 decimal places).
 * 1.000 unit = 1000L milli-units.
 * 0.250 kg = 250L milli-units.
 * Float and Double are strictly forbidden to prevent floating-point rounding errors.
 */
object QuantityUtils {

    const val MILLI_FACTOR = 1000L
    private val BD_FACTOR = BigDecimal(MILLI_FACTOR)

    /**
     * Parses a user-input string into milli-units.
     * Returns null if the string is empty or invalid.
     * Supports formats like "5", "1.5", "0.25", "10.125".
     * Truncates or rounds to 3 decimal places.
     */
    fun parseToMilliUnits(input: String): Long? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val bd = BigDecimal(trimmed)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(BD_FACTOR).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Converts a Long milli-units count into a BigDecimal with scale 3.
     */
    fun toBigDecimal(milliUnits: Long): BigDecimal {
        return BigDecimal(milliUnits).divide(BD_FACTOR, 3, RoundingMode.HALF_UP)
    }

    /**
     * Formats milli-units for display, stripping trailing zeros after the decimal point.
     * e.g., 5000L -> "5", 1500L -> "1.5", 1250L -> "1.25", 1125L -> "1.125".
     */
    fun formatQuantity(milliUnits: Long, unit: String? = null): String {
        val bd = toBigDecimal(milliUnits).stripTrailingZeros()
        val plain = bd.toPlainString()
        return if (unit.isNullOrBlank()) plain else "$plain $unit"
    }

    /**
     * Converts whole units count into milli-units.
     * e.g., 5 whole units -> 5000L milli-units.
     */
    fun wholeUnitsToMilli(units: Long): Long {
        return units * MILLI_FACTOR
    }
}
