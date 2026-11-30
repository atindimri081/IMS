package com.ims.mobile

import com.ims.mobile.util.CurrencyUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CurrencyUtilsTest {

    @Test
    fun `parse whole and decimal rupee strings to paise Long`() {
        assertEquals(15000L, CurrencyUtils.parseRupeesToPaise("150"))
        assertEquals(15050L, CurrencyUtils.parseRupeesToPaise("150.50"))
        assertEquals(15050L, CurrencyUtils.parseRupeesToPaise("150.5"))
        assertEquals(75L, CurrencyUtils.parseRupeesToPaise("0.75"))
        assertEquals(2999L, CurrencyUtils.parseRupeesToPaise("29.99"))
        assertEquals(1999L, CurrencyUtils.parseRupeesToPaise("19.99"))
        assertEquals(0L, CurrencyUtils.parseRupeesToPaise("0"))
        assertEquals(2500000L, CurrencyUtils.parseRupeesToPaise("₹25,000"))
    }

    @Test
    fun `parse rejects negative or invalid currency strings`() {
        assertNull(CurrencyUtils.parseRupeesToPaise("-100"))
        assertNull(CurrencyUtils.parseRupeesToPaise("-0.50"))
        assertNull(CurrencyUtils.parseRupeesToPaise("abc"))
        assertNull(CurrencyUtils.parseRupeesToPaise(""))
    }

    @Test
    fun `format paise for input and display`() {
        assertEquals("150", CurrencyUtils.formatForInput(15000L))
        assertEquals("150.5", CurrencyUtils.formatForInput(15050L))
        val formatted = CurrencyUtils.formatPaise(15050L)
        assertTrue(formatted.contains("150.50"))
    }

    @Test
    fun `calculate profit margin percent correctly`() {
        // Cost 8000 paise (₹80), Sell 10000 paise (₹100) -> 20.0%
        val margin = CurrencyUtils.calculateMarginPercent(8000L, 10000L)
        assertEquals(BigDecimal("20.0"), margin)

        // Sell price 0 -> null
        assertNull(CurrencyUtils.calculateMarginPercent(5000L, 0L))
    }
}
