package com.ims.mobile

import com.ims.mobile.data.local.db.converter.Converters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal

class ConvertersTest {

    private lateinit var converters: Converters

    @Before
    fun setUp() {
        converters = Converters()
    }

    @Test
    fun `paiseToBigDecimal converts 10050 paise to 100 point 50`() {
        val result = converters.paiseToBigDecimal(10050L)
        assertEquals(BigDecimal("100.50"), result)
    }

    @Test
    fun `paiseToBigDecimal converts 0 paise to 0 point 00`() {
        val result = converters.paiseToBigDecimal(0L)
        assertEquals(BigDecimal("0.00"), result)
    }

    @Test
    fun `paiseToBigDecimal returns null for null input`() {
        assertNull(converters.paiseToBigDecimal(null))
    }

    @Test
    fun `bigDecimalToPaise converts 100 point 50 to 10050 paise`() {
        val result = converters.bigDecimalToPaise(BigDecimal("100.50"))
        assertEquals(10050L, result)
    }

    @Test
    fun `bigDecimalToPaise converts 0 to 0 paise`() {
        val result = converters.bigDecimalToPaise(BigDecimal("0.00"))
        assertEquals(0L, result)
    }

    @Test
    fun `bigDecimalToPaise returns null for null input`() {
        assertNull(converters.bigDecimalToPaise(null))
    }
}
