package com.ims.mobile

import com.ims.mobile.util.GstValidationUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GstValidationUtilsTest {

    @Test
    fun `validate JP Tools GSTIN and extraction`() {
        val jptGstin = "09CGNPK6044B1ZE"
        assertTrue(GstValidationUtils.isValidGstin(jptGstin))
        assertEquals("09", GstValidationUtils.extractStateCode(jptGstin))
        assertEquals("CGNPK6044B", GstValidationUtils.extractPan(jptGstin))

        val state = GstValidationUtils.getStateByCode("09")
        assertNotNull(state)
        assertEquals("Uttar Pradesh", state?.name)

        assertTrue(GstValidationUtils.isStateMatchingGstin(jptGstin, "09"))
        assertFalse(GstValidationUtils.isStateMatchingGstin(jptGstin, "07"))
    }

    @Test
    fun `validate PAN format`() {
        assertTrue(GstValidationUtils.isValidPan("CGNPK6044B"))
        assertTrue(GstValidationUtils.isValidPan("ABCDE1234F"))
        assertFalse(GstValidationUtils.isValidPan("CGNPK6044")) // 9 chars
        assertFalse(GstValidationUtils.isValidPan("CGNPK604412")) // 11 chars
        assertFalse(GstValidationUtils.isValidPan("12345ABCDE")) // Invalid sequence
        assertFalse(GstValidationUtils.isValidPan(""))
        assertFalse(GstValidationUtils.isValidPan(null))
    }

    @Test
    fun `reject malformed GSTINs`() {
        assertFalse(GstValidationUtils.isValidGstin("09CGNPK6044B1Z")) // 14 chars
        assertFalse(GstValidationUtils.isValidGstin("09CGNPK6044B1ZEA")) // 16 chars
        assertFalse(GstValidationUtils.isValidGstin("09CGNPK604B1ZE")) // Only 3 digits in PAN
        assertFalse(GstValidationUtils.isValidGstin("09CGNPK6044B1AE")) // 14th char not Z
        assertFalse(GstValidationUtils.isValidGstin("ABC123"))
        assertFalse(GstValidationUtils.isValidGstin(""))
        assertFalse(GstValidationUtils.isValidGstin(null))
    }

    @Test
    fun `state lookup by code and name`() {
        assertEquals("Delhi", GstValidationUtils.getStateByCode("07")?.name)
        assertEquals("Maharashtra", GstValidationUtils.getStateByCode("27")?.name)
        assertEquals("Gujarat", GstValidationUtils.getStateByCode("24")?.name)

        assertEquals("09", GstValidationUtils.getStateByName("Uttar Pradesh")?.code)
        assertEquals("07", GstValidationUtils.getStateByName("delhi")?.code)
        assertNull(GstValidationUtils.getStateByName("Nonexistent State"))
    }
}
