package com.ims.mobile

import com.ims.mobile.data.local.db.model.InvoiceSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class InvoiceSequenceTest {

    private fun computeFinancialYearCode(year: Int, month0Based: Int): String {
        val startYear = if (month0Based >= Calendar.APRIL) year else year - 1
        val endYear = startYear + 1
        val startStr = (startYear % 100).toString().padStart(2, '0')
        val endStr = (endYear % 100).toString().padStart(2, '0')
        return "$startStr-$endStr"
    }

    @Test
    fun `compute Indian Financial Year code correctly across boundary months`() {
        // November 2026 -> 26-27
        assertEquals("26-27", computeFinancialYearCode(2026, Calendar.NOVEMBER))
        // April 2026 -> 26-27 (FY Start)
        assertEquals("26-27", computeFinancialYearCode(2026, Calendar.APRIL))
        // March 2027 -> 26-27 (FY End)
        assertEquals("26-27", computeFinancialYearCode(2027, Calendar.MARCH))
        // January 2027 -> 26-27
        assertEquals("26-27", computeFinancialYearCode(2027, Calendar.JANUARY))
        // April 2027 -> 27-28
        assertEquals("27-28", computeFinancialYearCode(2027, Calendar.APRIL))
    }

    @Test
    fun `format invoice number pattern with prefix and sequence`() {
        val prefix = "JPT/26-27"
        val sequence1 = 1L
        val formatted1 = String.format("%s/%04d", prefix, sequence1)
        assertEquals("JPT/26-27/0001", formatted1)

        val sequence99 = 99L
        val formatted99 = String.format("%s/%04d", prefix, sequence99)
        assertEquals("JPT/26-27/0099", formatted99)

        val sequence1234 = 1234L
        val formatted1234 = String.format("%s/%04d", prefix, sequence1234)
        assertEquals("JPT/26-27/1234", formatted1234)
    }

    @Test
    fun `invoice settings default values`() {
        val settings = InvoiceSettings()
        assertEquals("JPT", settings.invoicePrefix)
        assertEquals(true, settings.useFinancialYear)
        assertEquals(1L, settings.startingNumber)
        assertEquals(3, settings.statutoryCopyDesignations.size)
        assertEquals("Original for Recipient", settings.statutoryCopyDesignations[0])
        assertEquals("Duplicate for Transporter", settings.statutoryCopyDesignations[1])
        assertEquals("Triplicate for Supplier", settings.statutoryCopyDesignations[2])
    }
}
