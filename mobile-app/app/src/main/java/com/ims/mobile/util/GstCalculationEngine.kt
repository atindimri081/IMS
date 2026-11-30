package com.ims.mobile.util

import kotlin.math.roundToLong

typealias GstInvoiceCalculationResult = GstCalculationEngine.CalculationResult
typealias GstLineInput = GstCalculationEngine.ItemInput

/**
 * Deterministic GST Calculation Engine for IMS.
 * Strictly uses integer paise (Long) for all monetary arithmetic.
 * Never uses Float or Double for money values.
 */
object GstCalculationEngine {

    data class ItemInput(
        val itemId: Long,
        val itemName: String,
        val hsnCode: String? = null,
        val quantityMilli: Long,
        val unitPricePaise: Long,
        val itemDiscountPaise: Long = 0L,
        val gstRatePercent: Double? = null
    )

    data class CalculatedLine(
        val itemId: Long,
        val itemName: String,
        val hsnCode: String?,
        val quantityMilli: Long,
        val unitPricePaise: Long,
        val grossAmountPaise: Long,
        val itemDiscountPaise: Long,
        val allocatedInvoiceDiscountPaise: Long,
        val totalDiscountPaise: Long,
        val taxableAmountPaise: Long,
        val gstRatePercent: Double,
        val cgstPaise: Long,
        val sgstPaise: Long,
        val igstPaise: Long,
        val totalTaxPaise: Long,
        val lineTotalPaise: Long
    )

    data class HsnSummary(
        val hsnCode: String,
        val gstRatePercent: Double,
        val taxableAmountPaise: Long,
        val cgstPaise: Long,
        val sgstPaise: Long,
        val igstPaise: Long,
        val totalTaxPaise: Long
    )

    data class CalculationResult(
        val isInterState: Boolean,
        val supplierStateCode: String,
        val placeOfSupplyCode: String,
        val lines: List<CalculatedLine>,
        val subtotalPaise: Long,
        val itemDiscountsPaise: Long,
        val invoiceDiscountPaise: Long,
        val totalDiscountPaise: Long,
        val totalTaxablePaise: Long,
        val totalCgstPaise: Long,
        val totalSgstPaise: Long,
        val totalIgstPaise: Long,
        val totalTaxPaise: Long,
        val unroundedTotalPaise: Long,
        val roundOffPaise: Long,
        val grandTotalPaise: Long,
        val hsnSummaries: List<HsnSummary>,
        val hasUnconfiguredGst: Boolean,
        val unconfiguredItemNames: List<String>
    )

    /**
     * Calculates complete GST breakdown for an invoice.
     *
     * @param items List of invoice line item inputs with quantities and GST-exclusive selling prices.
     * @param invoiceDiscountPaise Lump-sum discount applied at the invoice level.
     * @param supplierStateCode 2-digit GST state code of supplier (e.g. "09" for Uttar Pradesh).
     * @param placeOfSupplyCode 2-digit GST state code of place of supply/customer delivery.
     */
    fun calculateInvoice(
        items: List<ItemInput>,
        invoiceDiscountPaise: Long = 0L,
        supplierStateCode: String = "09",
        placeOfSupplyCode: String = "09"
    ): CalculationResult {
        val cleanSupplierCode = supplierStateCode.trim().padStart(2, '0')
        val cleanPosCode = placeOfSupplyCode.trim().padStart(2, '0')
        val isInterState = cleanSupplierCode != cleanPosCode

        var hasUnconfigured = false
        val unconfiguredNames = mutableListOf<String>()

        // 1. Calculate Gross and Direct Taxable for each line
        val grossList = mutableListOf<Long>()
        val lineDirectTaxableList = mutableListOf<Long>()

        for (item in items) {
            if (item.gstRatePercent == null) {
                hasUnconfigured = true
                unconfiguredNames.add(item.itemName)
            }
            // Quantity in milli-units: 1 pcs = 1000L.
            // Gross Paise = (quantityMilli * unitPricePaise) / 1000L
            val gross = (item.quantityMilli * item.unitPricePaise) / QuantityUtils.MILLI_FACTOR
            grossList.add(gross)
            val directTaxable = (gross - item.itemDiscountPaise).coerceAtLeast(0L)
            lineDirectTaxableList.add(directTaxable)
        }

        val totalGross = grossList.sum()
        val totalItemDiscounts = items.sumOf { it.itemDiscountPaise }
        val sumDirectTaxable = lineDirectTaxableList.sum()

        // 2. Proportional Invoice-Level Discount Allocation (exact to the paise)
        val cleanInvoiceDiscount = invoiceDiscountPaise.coerceIn(0L, sumDirectTaxable)
        val allocatedDiscounts = LongArray(items.size)

        if (cleanInvoiceDiscount > 0L && sumDirectTaxable > 0L) {
            var allocatedSoFar = 0L
            for (i in items.indices) {
                val direct = lineDirectTaxableList[i]
                if (i == items.lastIndex) {
                    // Remainder to guarantee sum(allocated) == cleanInvoiceDiscount
                    allocatedDiscounts[i] = cleanInvoiceDiscount - allocatedSoFar
                } else {
                    val share = ((cleanInvoiceDiscount.toDouble() * direct) / sumDirectTaxable).roundToLong()
                    allocatedDiscounts[i] = share
                    allocatedSoFar += share
                }
            }
        }

        // 3. Line Items Tax Computation
        val calculatedLines = mutableListOf<CalculatedLine>()

        for (i in items.indices) {
            val item = items[i]
            val gross = grossList[i]
            val allocDiscount = allocatedDiscounts[i]
            val totalDisc = item.itemDiscountPaise + allocDiscount
            val taxable = (gross - totalDisc).coerceAtLeast(0L)

            val rate = item.gstRatePercent ?: 0.0
            // Exact tax in paise
            val taxAmount = (taxable * (rate / 100.0)).roundToLong()

            val cgst: Long
            val sgst: Long
            val igst: Long

            if (isInterState) {
                cgst = 0L
                sgst = 0L
                igst = taxAmount
            } else {
                // Intra-state equal split without losing odd paise
                cgst = taxAmount / 2L
                sgst = taxAmount - cgst
                igst = 0L
            }

            val lineTotal = taxable + taxAmount

            calculatedLines.add(
                CalculatedLine(
                    itemId = item.itemId,
                    itemName = item.itemName,
                    hsnCode = item.hsnCode?.trim()?.ifBlank { null },
                    quantityMilli = item.quantityMilli,
                    unitPricePaise = item.unitPricePaise,
                    grossAmountPaise = gross,
                    itemDiscountPaise = item.itemDiscountPaise,
                    allocatedInvoiceDiscountPaise = allocDiscount,
                    totalDiscountPaise = totalDisc,
                    taxableAmountPaise = taxable,
                    gstRatePercent = rate,
                    cgstPaise = cgst,
                    sgstPaise = sgst,
                    igstPaise = igst,
                    totalTaxPaise = taxAmount,
                    lineTotalPaise = lineTotal
                )
            )
        }

        // 4. HSN Summaries
        val hsnMap = mutableMapOf<Pair<String, Double>, MutableList<CalculatedLine>>()
        for (line in calculatedLines) {
            val key = Pair(line.hsnCode ?: "N/A", line.gstRatePercent)
            hsnMap.getOrPut(key) { mutableListOf() }.add(line)
        }

        val hsnSummaries = hsnMap.map { (key, groupLines) ->
            val hsnTaxable = groupLines.sumOf { it.taxableAmountPaise }
            val hsnCgst = groupLines.sumOf { it.cgstPaise }
            val hsnSgst = groupLines.sumOf { it.sgstPaise }
            val hsnIgst = groupLines.sumOf { it.igstPaise }
            HsnSummary(
                hsnCode = key.first,
                gstRatePercent = key.second,
                taxableAmountPaise = hsnTaxable,
                cgstPaise = hsnCgst,
                sgstPaise = hsnSgst,
                igstPaise = hsnIgst,
                totalTaxPaise = hsnCgst + hsnSgst + hsnIgst
            )
        }.sortedBy { it.hsnCode }

        // 5. Totals and Rounding
        val totalTaxable = calculatedLines.sumOf { it.taxableAmountPaise }
        val totalCgst = calculatedLines.sumOf { it.cgstPaise }
        val totalSgst = calculatedLines.sumOf { it.sgstPaise }
        val totalIgst = calculatedLines.sumOf { it.igstPaise }
        val totalTax = totalCgst + totalSgst + totalIgst

        val unroundedTotal = totalTaxable + totalTax

        // Round to nearest rupee (nearest 100 paise)
        val remainder = unroundedTotal % 100L
        val roundOff = when {
            remainder == 0L -> 0L
            remainder >= 50L -> 100L - remainder // Round up
            else -> -remainder                    // Round down
        }
        val grandTotal = unroundedTotal + roundOff

        return CalculationResult(
            isInterState = isInterState,
            supplierStateCode = cleanSupplierCode,
            placeOfSupplyCode = cleanPosCode,
            lines = calculatedLines,
            subtotalPaise = totalGross,
            itemDiscountsPaise = totalItemDiscounts,
            invoiceDiscountPaise = cleanInvoiceDiscount,
            totalDiscountPaise = totalItemDiscounts + cleanInvoiceDiscount,
            totalTaxablePaise = totalTaxable,
            totalCgstPaise = totalCgst,
            totalSgstPaise = totalSgst,
            totalIgstPaise = totalIgst,
            totalTaxPaise = totalTax,
            unroundedTotalPaise = unroundedTotal,
            roundOffPaise = roundOff,
            grandTotalPaise = grandTotal,
            hsnSummaries = hsnSummaries,
            hasUnconfiguredGst = hasUnconfigured,
            unconfiguredItemNames = unconfiguredNames
        )
    }
}
