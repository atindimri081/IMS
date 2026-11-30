package com.ims.mobile

import com.ims.mobile.util.QuantityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuantityUtilsTest {

    @Test
    fun `parse whole unit strings to milli units`() {
        assertEquals(5000L, QuantityUtils.parseToMilliUnits("5"))
        assertEquals(1000L, QuantityUtils.parseToMilliUnits("1"))
        assertEquals(0L, QuantityUtils.parseToMilliUnits("0"))
        assertEquals(100000L, QuantityUtils.parseToMilliUnits("100"))
    }

    @Test
    fun `parse fractional unit strings accurately without float distortion`() {
        assertEquals(1500L, QuantityUtils.parseToMilliUnits("1.5"))
        assertEquals(250L, QuantityUtils.parseToMilliUnits("0.25"))
        assertEquals(1250L, QuantityUtils.parseToMilliUnits("1.250"))
        assertEquals(3333L, QuantityUtils.parseToMilliUnits("3.333"))
    }

    @Test
    fun `parse rejects negative or invalid inputs`() {
        assertNull(QuantityUtils.parseToMilliUnits("-5"))
        assertNull(QuantityUtils.parseToMilliUnits("-0.5"))
        assertNull(QuantityUtils.parseToMilliUnits("abc"))
        assertNull(QuantityUtils.parseToMilliUnits(""))
        assertNull(QuantityUtils.parseToMilliUnits("   "))
    }

    @Test
    fun `format quantity removes trailing zeros cleanly`() {
        assertEquals("5", QuantityUtils.formatQuantity(5000L))
        assertEquals("1.5", QuantityUtils.formatQuantity(1500L))
        assertEquals("0.25", QuantityUtils.formatQuantity(250L))
        assertEquals("0", QuantityUtils.formatQuantity(0L))
        assertEquals("2.5 kg", QuantityUtils.formatQuantity(2500L, "kg"))
        assertEquals("10 pcs", QuantityUtils.formatQuantity(10000L, "pcs"))
    }

    @Test
    fun `wholeUnitsToMilli converts correctly`() {
        assertEquals(5000L, QuantityUtils.wholeUnitsToMilli(5L))
        assertEquals(0L, QuantityUtils.wholeUnitsToMilli(0L))
    }
}
