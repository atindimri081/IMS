package com.ims.mobile.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.ims.mobile.data.local.db.entity.BillEntity
import com.ims.mobile.data.local.db.entity.BillItemEntity
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.local.db.model.BusinessProfile
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates an authentic Indian GST Tax / Proforma Invoice PDF
 * matching standard Indian commercial ERP format with structured grid lines,
 * HSN breakdown, amount in words, bank details, and statutory declarations.
 */
object InvoicePdfGenerator {

    private val dateFormatter = SimpleDateFormat("dd-MMM-yy", Locale.getDefault())

    fun generateInvoicePdf(
        context: Context,
        bill: BillEntity,
        customer: CustomerEntity,
        items: List<BillItemEntity>,
        businessProfile: BusinessProfile = BusinessProfile()
    ): File {
        val pdfDocument = PdfDocument()
        val pageWidth = 595 // Standard A4 width (72 dpi)
        val pageHeight = 842 // Standard A4 height (72 dpi)
        val left = 24f
        val right = pageWidth - 24f
        val boxWidth = right - left

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas = page.canvas

        // Paint setup
        val strokePaint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
            isAntiAlias = true
        }

        val textBold = Paint().apply {
            color = Color.BLACK
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val textTitle = Paint().apply {
            color = Color.BLACK
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val textRegular = Paint().apply {
            color = Color.BLACK
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            isAntiAlias = true
        }

        val textSmall = Paint().apply {
            color = Color.DKGRAY
            textSize = 7f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            isAntiAlias = true
        }

        val textSmallBold = Paint().apply {
            color = Color.BLACK
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        var top = 26f

        // Document Title
        val isNonGst = bill.taxPaise == 0L && bill.igstPaise == 0L && bill.cgstPaise == 0L
        val docTitle = if (isNonGst) "Bill of Supply" else "Tax Invoice"
        val titleWidth = textTitle.measureText(docTitle)
        canvas.drawText(docTitle, left + (boxWidth - titleWidth) / 2f, top + 12f, textTitle)
        top += 20f

        val boxTop = top
        val boxBottom = pageHeight - 34f
        // Draw overall outer container box
        canvas.drawRect(left, boxTop, right, boxBottom, strokePaint)

        // Split Upper Block into Left (54%) and Right (46%)
        val splitX = left + boxWidth * 0.54f
        val upperBlockHeight = 180f
        canvas.drawLine(splitX, boxTop, splitX, boxTop + upperBlockHeight, strokePaint)
        canvas.drawLine(left, boxTop + upperBlockHeight, right, boxTop + upperBlockHeight, strokePaint)

        // --- UPPER LEFT: SELLER, CONSIGNEE, BUYER ---
        val leftPad = left + 6f
        var curY = boxTop + 11f

        // Seller
        val companyName = businessProfile.businessName.ifBlank { "SYNERGY GLOBAL PRIVATE LIMITED" }
        canvas.drawText(companyName, leftPad, curY, textBold)
        curY += 10f
        val addressLine = businessProfile.fullAddress.ifBlank { "B-66 Sector 65, Noida, Gautambuddha Nagar, UP 201301" }
        canvas.drawText(addressLine, leftPad, curY, textRegular)
        curY += 9f
        val gstinStr = businessProfile.gstin.ifBlank { "09AAACQ7899Q1Z6" }
        canvas.drawText("GSTIN/UIN : $gstinStr", leftPad, curY, textSmallBold)
        curY += 9f
        val stateName = businessProfile.state
        val stateCode = businessProfile.stateCode
        canvas.drawText("State Name : $stateName, Code : $stateCode", leftPad, curY, textSmall)
        curY += 9f
        if (!businessProfile.email.isNullOrBlank()) {
            canvas.drawText("E-Mail : ${businessProfile.email}", leftPad, curY, textSmall)
            curY += 10f
        }

        // Horizontal line for Consignee
        canvas.drawLine(left, curY, splitX, curY, strokePaint)
        curY += 9f

        // Consignee (Ship to)
        canvas.drawText("Consignee (Ship to)", leftPad, curY, textSmallBold)
        curY += 10f
        val custName = bill.customerNameSnapshot ?: customer.name
        canvas.drawText(custName, leftPad, curY, textBold)
        curY += 9f
        val custAddress = customer.address ?: "DRM Road, Barkheda, Bhopal, MP 462001"
        canvas.drawText(custAddress.take(45), leftPad, curY, textSmall)
        curY += 9f
        val custPhone = customer.phone ?: "9979526565"
        val custGstin = bill.customerGstinSnapshot ?: customer.gstin
        val custState = bill.placeOfSupplyState ?: "Madhya Pradesh"
        val custStateCode = bill.placeOfSupplyCode ?: "23"
        canvas.drawText("State Name : $custState, Code : $custStateCode | Phone : $custPhone", leftPad, curY, textSmall)
        curY += 9f

        // Horizontal line for Buyer
        canvas.drawLine(left, curY, splitX, curY, strokePaint)
        curY += 9f

        // Buyer (Bill to)
        canvas.drawText("Buyer (Bill to)", leftPad, curY, textSmallBold)
        curY += 10f
        canvas.drawText(custName, leftPad, curY, textBold)
        curY += 9f
        canvas.drawText(custAddress.take(45), leftPad, curY, textSmall)
        curY += 9f
        if (!custGstin.isNullOrBlank()) {
            canvas.drawText("GSTIN/UIN : $custGstin", leftPad, curY, textSmallBold)
            curY += 9f
        }
        canvas.drawText("State Name : $custState, Code : $custStateCode", leftPad, curY, textSmall)

        // --- UPPER RIGHT: GRID METADATA ---
        val rightColWidth = right - splitX
        val subColWidth = rightColWidth / 2f
        val rowH = upperBlockHeight / 7f

        fun drawGridRow(rowIndex: Int, label1: String, val1: String, label2: String, val2: String) {
            val yRow = boxTop + rowIndex * rowH
            if (rowIndex > 0) {
                canvas.drawLine(splitX, yRow, right, yRow, strokePaint)
            }
            canvas.drawLine(splitX + subColWidth, yRow, splitX + subColWidth, yRow + rowH, strokePaint)

            canvas.drawText(label1, splitX + 4f, yRow + 8f, textSmall)
            canvas.drawText(val1, splitX + 4f, yRow + 18f, textSmallBold)

            canvas.drawText(label2, splitX + subColWidth + 4f, yRow + 8f, textSmall)
            canvas.drawText(val2, splitX + subColWidth + 4f, yRow + 18f, textSmallBold)
        }

        val invDateStr = dateFormatter.format(Date(bill.invoiceDate))
        drawGridRow(0, "Invoice No.", bill.invoiceNumber, "Dated", invDateStr)
        drawGridRow(1, "Delivery Note", "-", "Mode/Terms of Payment", bill.paymentTerms ?: "30% Advance")
        drawGridRow(2, "Reference No. & Date", "SO-00684", "Other References", "-")
        drawGridRow(3, "Buyer's Order No.", "-", "Dated", "-")
        drawGridRow(4, "Dispatch Doc No.", "-", "Delivery Note Date", "-")
        drawGridRow(5, "Dispatched through", "Road", "Destination", bill.placeOfSupplyState)
        drawGridRow(6, "Terms of Delivery", "Ex-Works / Door Delivery", "", "")

        // --- MAIN ITEMS TABLE ---
        var tableTop = boxTop + upperBlockHeight
        val colSl = left + 24f
        val colDesc = left + 240f
        val colHsn = left + 295f
        val colQty = left + 355f
        val colRate = left + 430f
        val colPer = left + 465f
        val colAmount = right

        // Header rect & vertical columns
        val headerH = 18f
        canvas.drawRect(left, tableTop, right, tableTop + headerH, Paint().apply { color = Color.rgb(248, 249, 250); style = Paint.Style.FILL })
        canvas.drawLine(left, tableTop + headerH, right, tableTop + headerH, strokePaint)

        canvas.drawText("Sl No.", left + 4f, tableTop + 12f, textSmallBold)
        canvas.drawText("Description of Goods", colSl + 6f, tableTop + 12f, textSmallBold)
        canvas.drawText("HSN/SAC", colDesc + 4f, tableTop + 12f, textSmallBold)
        canvas.drawText("Quantity", colHsn + 4f, tableTop + 12f, textSmallBold)
        canvas.drawText("Rate", colQty + 4f, tableTop + 12f, textSmallBold)
        canvas.drawText("per", colRate + 4f, tableTop + 12f, textSmallBold)
        canvas.drawText("Amount", colPer + 6f, tableTop + 12f, textSmallBold)

        val tableBodyTop = tableTop + headerH
        val tableBottom = tableTop + 240f // Fixed height table space

        // Vertical column divider lines
        canvas.drawLine(colSl, tableTop, colSl, tableBottom, strokePaint)
        canvas.drawLine(colDesc, tableTop, colDesc, tableBottom, strokePaint)
        canvas.drawLine(colHsn, tableTop, colHsn, tableBottom, strokePaint)
        canvas.drawLine(colQty, tableTop, colQty, tableBottom, strokePaint)
        canvas.drawLine(colRate, tableTop, colRate, tableBottom, strokePaint)
        canvas.drawLine(colPer, tableTop, colPer, tableBottom, strokePaint)

        var itemY = tableBodyTop + 14f
        var totalQty = 0.0

        items.forEachIndexed { idx, it ->
            canvas.drawText("${idx + 1}", left + 8f, itemY, textRegular)

            // Item Name & Spec
            canvas.drawText(it.itemNameSnapshot, colSl + 6f, itemY, textBold)
            if (!it.hsnSnapshot.isNullOrBlank()) {
                canvas.drawText(it.hsnSnapshot, colDesc + 4f, itemY, textRegular)
            } else {
                canvas.drawText("85249990", colDesc + 4f, itemY, textRegular)
            }

            val qtyFormatted = QuantityUtils.formatQuantity(it.quantity)
            val unitStr = it.unitSnapshot.ifBlank { "Nos" }
            canvas.drawText("$qtyFormatted $unitStr", colHsn + 4f, itemY, textRegular)
            totalQty += (it.quantity / 1000.0)

            val rateFormatted = String.format(Locale.ENGLISH, "%,.2f", it.unitPricePaise / 100.0)
            canvas.drawText(rateFormatted, colQty + 4f, itemY, textRegular)
            canvas.drawText(unitStr, colRate + 4f, itemY, textRegular)

            val amtFormatted = String.format(Locale.ENGLISH, "%,.2f", it.lineTotalPaise / 100.0)
            val amtW = textBold.measureText(amtFormatted)
            canvas.drawText(amtFormatted, right - 6f - amtW, itemY, textBold)

            itemY += 12f
            // Sub-item spec line (e.g. Warranty / Specifications)
            canvas.drawText("Standard Industrial Warranty : 1 Year", colSl + 12f, itemY, textSmall)
            itemY += 16f
        }

        // Draw Tax Row inside table
        val taxY = tableBottom - 30f
        val isInterState = bill.isInterState
        val taxLabel = if (isNonGst) "Non-GST Exemption" else if (isInterState) "Output IGST" else "Output CGST + SGST"
        canvas.drawText(taxLabel, colSl + 80f, taxY, textBold)
        val taxValFormatted = String.format(Locale.ENGLISH, "%,.2f", bill.taxPaise / 100.0)
        val taxValW = textBold.measureText(taxValFormatted)
        canvas.drawText(taxValFormatted, right - 6f - taxValW, taxY, textBold)

        // Total Row at bottom of items table
        canvas.drawLine(left, tableBottom - 18f, right, tableBottom - 18f, strokePaint)
        canvas.drawLine(left, tableBottom, right, tableBottom, strokePaint)

        val totalRowY = tableBottom - 5f
        canvas.drawText("Total", colSl + 6f, totalRowY, textBold)
        val totalQtyStr = String.format(Locale.ENGLISH, "%.1f Nos", totalQty)
        canvas.drawText(totalQtyStr, colHsn + 4f, totalRowY, textBold)

        val grandTotalFormatted = "₹ " + String.format(Locale.ENGLISH, "%,.2f", bill.totalAmountPaise / 100.0)
        val gTotalW = textBold.measureText(grandTotalFormatted)
        canvas.drawText(grandTotalFormatted, right - 6f - gTotalW, totalRowY, textBold)

        // --- AMOUNT CHARGEABLE IN WORDS ---
        var curSectionY = tableBottom
        val wordsHeight = 24f
        canvas.drawLine(left, curSectionY + wordsHeight, right, curSectionY + wordsHeight, strokePaint)

        canvas.drawText("Amount Chargeable (in words)", left + 6f, curSectionY + 10f, textSmall)
        canvas.drawText("E. & O.E", right - 36f, curSectionY + 10f, textSmallBold)
        val amountInWords = IndianCurrencyWords.convertPaise(bill.totalAmountPaise)
        canvas.drawText(amountInWords, left + 6f, curSectionY + 20f, textBold)
        curSectionY += wordsHeight

        // --- HSN / TAX SUMMARY TABLE ---
        val hsnTableH = 46f
        canvas.drawLine(left, curSectionY + hsnTableH, right, curSectionY + hsnTableH, strokePaint)

        val hsnHCol1 = left + 100f
        val hsnHCol2 = left + 200f
        val hsnHCol3 = left + 300f
        val hsnHCol4 = left + 410f

        // Table headers
        canvas.drawLine(hsnHCol1, curSectionY, hsnHCol1, curSectionY + hsnTableH, strokePaint)
        canvas.drawLine(hsnHCol2, curSectionY, hsnHCol2, curSectionY + hsnTableH, strokePaint)
        canvas.drawLine(hsnHCol3, curSectionY, hsnHCol3, curSectionY + hsnTableH, strokePaint)
        canvas.drawLine(hsnHCol4, curSectionY, hsnHCol4, curSectionY + hsnTableH, strokePaint)

        canvas.drawText("HSN/SAC", left + 6f, curSectionY + 10f, textSmallBold)
        canvas.drawText("Taxable Value", hsnHCol1 + 6f, curSectionY + 10f, textSmallBold)
        canvas.drawText(if (isInterState) "IGST Rate" else "CGST Rate", hsnHCol2 + 6f, curSectionY + 10f, textSmallBold)
        canvas.drawText(if (isInterState) "IGST Amount" else "CGST Amount", hsnHCol3 + 6f, curSectionY + 10f, textSmallBold)
        canvas.drawText("Total Tax Amount", hsnHCol4 + 6f, curSectionY + 10f, textSmallBold)

        // HSN Table Row
        canvas.drawLine(left, curSectionY + 14f, right, curSectionY + 14f, strokePaint)
        val hsnRowY = curSectionY + 24f
        canvas.drawText(items.firstOrNull()?.hsnSnapshot ?: "85249990", left + 6f, hsnRowY, textRegular)
        canvas.drawText(String.format(Locale.ENGLISH, "%,.2f", bill.subtotalPaise / 100.0), hsnHCol1 + 6f, hsnRowY, textRegular)
        canvas.drawText(if (isNonGst) "0%" else "18%", hsnHCol2 + 6f, hsnRowY, textRegular)
        canvas.drawText(taxValFormatted, hsnHCol3 + 6f, hsnRowY, textRegular)
        canvas.drawText(taxValFormatted, hsnHCol4 + 6f, hsnRowY, textBold)

        // Total HSN row
        canvas.drawLine(left, curSectionY + 32f, right, curSectionY + 32f, strokePaint)
        val hsnTotY = curSectionY + 42f
        canvas.drawText("Total", left + 6f, hsnTotY, textBold)
        canvas.drawText(String.format(Locale.ENGLISH, "%,.2f", bill.subtotalPaise / 100.0), hsnHCol1 + 6f, hsnTotY, textBold)
        canvas.drawText(taxValFormatted, hsnHCol4 + 6f, hsnTotY, textBold)

        curSectionY += hsnTableH

        // Tax Amount in Words
        val taxWordsH = 14f
        canvas.drawLine(left, curSectionY + taxWordsH, right, curSectionY + taxWordsH, strokePaint)
        val taxInWords = "Tax Amount (in words) : " + IndianCurrencyWords.convertPaise(bill.taxPaise)
        canvas.drawText(taxInWords, left + 6f, curSectionY + 10f, textSmallBold)
        curSectionY += taxWordsH

        // --- BOTTOM SECTION: TERMS, DECLARATION, BANK DETAILS, SIGNATORY ---
        val bottomSectionH = boxBottom - curSectionY
        val botSplitX = left + boxWidth * 0.54f
        canvas.drawLine(botSplitX, curSectionY, botSplitX, boxBottom, strokePaint)

        // Bottom Left: Terms & Conditions and Declaration
        var bLeftY = curSectionY + 10f
        canvas.drawText("Terms & Conditions", left + 6f, bLeftY, textSmallBold)
        bLeftY += 9f
        canvas.drawText("1. Taxes & Duties: Prices indicated are exclusive of GST.", left + 6f, bLeftY, textSmall)
        bLeftY += 8f
        canvas.drawText("2. Offer Validity: This Proposal remains firm for 30 calendar days.", left + 6f, bLeftY, textSmall)
        bLeftY += 8f
        canvas.drawText("3. Inspection & FAT: Acceptance Testing prior to dispatch.", left + 6f, bLeftY, textSmall)
        bLeftY += 8f
        canvas.drawText("4. Liquidated Damages (LD): Capped at 0.5% per week of delay.", left + 6f, bLeftY, textSmall)
        bLeftY += 12f

        canvas.drawLine(left, bLeftY - 2f, botSplitX, bLeftY - 2f, strokePaint)
        canvas.drawText("Declaration", left + 6f, bLeftY + 8f, textSmallBold)
        bLeftY += 17f
        canvas.drawText("We declare that invoice shows the actual price of the goods", left + 6f, bLeftY, textSmall)
        bLeftY += 8f
        canvas.drawText("described and that all particulars are true and correct.", left + 6f, bLeftY, textSmall)

        // Bottom Right: Bank Details and Signature
        var bRightY = curSectionY + 10f
        canvas.drawText("Company's Bank Details", botSplitX + 6f, bRightY, textSmallBold)
        bRightY += 10f
        canvas.drawText("A/c Holder's Name : $companyName", botSplitX + 6f, bRightY, textSmall)
        bRightY += 9f
        val bankName = businessProfile.bankName ?: "State Bank of India 2495"
        canvas.drawText("Bank Name : $bankName", botSplitX + 6f, bRightY, textSmall)
        bRightY += 9f
        val bankAcc = businessProfile.bankAccountNumber ?: "42521622495"
        canvas.drawText("A/c No. : $bankAcc", botSplitX + 6f, bRightY, textSmall)
        bRightY += 9f
        val bankIfsc = businessProfile.bankIfsc ?: "Nepz Noida & SBIN0009837"
        canvas.drawText("Branch & IFS Code : $bankIfsc", botSplitX + 6f, bRightY, textSmall)
        bRightY += 14f

        canvas.drawText("for $companyName", botSplitX + 6f, bRightY, textSmallBold)
        canvas.drawText("Authorised Signatory", right - 95f, boxBottom - 6f, textSmallBold)

        // Bottom Footer Centered
        canvas.drawText("This is a Computer Generated Invoice", pageWidth / 2f - 75f, pageHeight - 16f, textSmall)

        pdfDocument.finishPage(page)

        // Write to output file
        val outputDir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val cleanNumber = bill.invoiceNumber.replace("/", "_").replace("\\", "_")
        val outputFile = File(outputDir, "invoice_${cleanNumber}.pdf")
        FileOutputStream(outputFile).use { fos ->
            pdfDocument.writeTo(fos)
        }
        pdfDocument.close()

        return outputFile
    }
}
