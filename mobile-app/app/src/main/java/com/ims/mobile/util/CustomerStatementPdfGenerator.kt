package com.ims.mobile.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.ims.mobile.data.local.db.model.CustomerStatement
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CustomerStatementPdfGenerator {

    private val dateFormatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    private val timeFormatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

    fun generateStatementPdf(
        context: Context,
        statement: CustomerStatement,
        businessName: String = "Inventory Management System",
        businessPhone: String = "",
        businessAddress: String = ""
    ): File {
        val pdfDocument = PdfDocument()
        val pageWidth = 595 // A4 standard width in points (72 dpi)
        val pageHeight = 842 // A4 standard height in points (72 dpi)
        val margin = 36f

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.rgb(27, 67, 50) // Forest green
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val subPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 10f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }

        val headerPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val bodyPaint = Paint().apply {
            color = Color.rgb(30, 30, 30)
            textSize = 9.5f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }

        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }

        val tableHeaderPaint = Paint().apply {
            color = Color.rgb(240, 243, 240)
            style = Paint.Style.FILL
        }

        // Draw Header
        var y = margin + 20f
        canvas.drawText(businessName, margin, y, titlePaint)
        y += 14f
        if (businessAddress.isNotBlank()) {
            canvas.drawText(businessAddress, margin, y, subPaint)
            y += 12f
        }
        if (businessPhone.isNotBlank()) {
            canvas.drawText("Phone: $businessPhone", margin, y, subPaint)
            y += 12f
        }

        y += 8f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 16f

        // Document Title
        canvas.drawText("CUSTOMER ACCOUNT STATEMENT", margin, y, headerPaint)
        val genText = "Generated: ${timeFormatter.format(Date())}"
        val genTextWidth = subPaint.measureText(genText)
        canvas.drawText(genText, pageWidth - margin - genTextWidth, y, subPaint)
        y += 16f

        // Customer Info Card
        canvas.drawText("Customer: ${statement.customer.name}", margin, y, boldPaint)
        if (!statement.customer.phone.isNullOrBlank()) {
            canvas.drawText("Phone: ${statement.customer.phone}", margin + 250f, y, bodyPaint)
        }
        y += 13f

        if (!statement.customer.address.isNullOrBlank()) {
            val addrLines = statement.customer.address.lines()
            for (line in addrLines.take(2)) {
                canvas.drawText("Address: $line", margin, y, bodyPaint)
                y += 13f
            }
        }

        val periodText = buildString {
            append("Period: ")
            if (statement.startDate != null) append(dateFormatter.format(Date(statement.startDate))) else append("Beginning")
            append(" to ")
            if (statement.endDate != null) append(dateFormatter.format(Date(statement.endDate))) else append("Current")
        }
        canvas.drawText(periodText, margin, y, subPaint)
        y += 18f

        // Financial Summary Box
        val boxHeight = 44f
        val boxPaint = Paint().apply {
            color = Color.rgb(245, 247, 245)
            style = Paint.Style.FILL
        }
        canvas.drawRect(margin, y, pageWidth - margin, y + boxHeight, boxPaint)
        canvas.drawRect(margin, y, pageWidth - margin, y + boxHeight, linePaint)

        val colWidth = (pageWidth - 2 * margin) / 4f
        val summaryY1 = y + 16f
        val summaryY2 = y + 32f

        canvas.drawText("Opening Balance", margin + 8f, summaryY1, subPaint)
        canvas.drawText(CurrencyUtils.formatPaise(statement.openingBalancePaise), margin + 8f, summaryY2, boldPaint)

        canvas.drawText("Total Debits (+)", margin + colWidth + 8f, summaryY1, subPaint)
        canvas.drawText(CurrencyUtils.formatPaise(statement.totalDebitPaise), margin + colWidth + 8f, summaryY2, boldPaint)

        canvas.drawText("Total Credits (-)", margin + 2 * colWidth + 8f, summaryY1, subPaint)
        canvas.drawText(CurrencyUtils.formatPaise(statement.totalCreditPaise), margin + 2 * colWidth + 8f, summaryY2, boldPaint)

        canvas.drawText("Closing Balance", margin + 3 * colWidth + 8f, summaryY1, subPaint)
        val closingColor = if (statement.closingBalancePaise > 0) Color.rgb(180, 0, 0) else Color.rgb(0, 120, 50)
        val closingPaint = Paint(boldPaint).apply { color = closingColor }
        canvas.drawText(CurrencyUtils.formatPaise(statement.closingBalancePaise), margin + 3 * colWidth + 8f, summaryY2, closingPaint)

        y += boxHeight + 20f

        // Table Header
        canvas.drawRect(margin, y, pageWidth - margin, y + 20f, tableHeaderPaint)
        canvas.drawRect(margin, y, pageWidth - margin, y + 20f, linePaint)

        val colDate = margin + 6f
        val colDesc = margin + 80f
        val colDebit = margin + 310f
        val colCredit = margin + 380f
        val colBalance = margin + 450f

        canvas.drawText("Date", colDate, y + 14f, boldPaint)
        canvas.drawText("Description", colDesc, y + 14f, boldPaint)
        canvas.drawText("Debit (+)", colDebit, y + 14f, boldPaint)
        canvas.drawText("Credit (-)", colCredit, y + 14f, boldPaint)
        canvas.drawText("Balance", colBalance, y + 14f, boldPaint)
        y += 20f

        // Table Rows
        for (tx in statement.transactions) {
            // Check if page full
            if (y > pageHeight - margin - 40f) {
                // Footer
                canvas.drawText("Page $pageNumber", pageWidth / 2f - 15f, pageHeight - margin, subPaint)
                pdfDocument.finishPage(page)

                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdfDocument.startPage(pageInfo)
                canvas = page.canvas

                y = margin + 20f
                // Re-draw table header on new page
                canvas.drawRect(margin, y, pageWidth - margin, y + 20f, tableHeaderPaint)
                canvas.drawRect(margin, y, pageWidth - margin, y + 20f, linePaint)
                canvas.drawText("Date", colDate, y + 14f, boldPaint)
                canvas.drawText("Description", colDesc, y + 14f, boldPaint)
                canvas.drawText("Debit (+)", colDebit, y + 14f, boldPaint)
                canvas.drawText("Credit (-)", colCredit, y + 14f, boldPaint)
                canvas.drawText("Balance", colBalance, y + 14f, boldPaint)
                y += 20f
            }

            val rowY = y + 13f
            canvas.drawText(dateFormatter.format(Date(tx.transactionDate)), colDate, rowY, bodyPaint)

            val truncatedDesc = if (tx.description.length > 34) tx.description.substring(0, 31) + "..." else tx.description
            canvas.drawText(truncatedDesc, colDesc, rowY, bodyPaint)

            val debitText = if (tx.debitAmountPaise > 0L) CurrencyUtils.formatPaise(tx.debitAmountPaise) else "-"
            canvas.drawText(debitText, colDebit, rowY, bodyPaint)

            val creditText = if (tx.creditAmountPaise > 0L) CurrencyUtils.formatPaise(tx.creditAmountPaise) else "-"
            canvas.drawText(creditText, colCredit, rowY, bodyPaint)

            canvas.drawText(CurrencyUtils.formatPaise(tx.runningBalancePaise), colBalance, rowY, bodyPaint)

            canvas.drawLine(margin, y + 18f, pageWidth - margin, y + 18f, linePaint)
            y += 18f
        }

        // Draw Footer
        canvas.drawText("Page $pageNumber", pageWidth / 2f - 15f, pageHeight - margin, subPaint)
        pdfDocument.finishPage(page)

        // Save PDF to cache directory
        val outputDir = File(context.cacheDir, "statements").apply { mkdirs() }
        val outputFile = File(outputDir, "statement_${statement.customer.id}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outputFile).use { fos ->
            pdfDocument.writeTo(fos)
        }
        pdfDocument.close()

        return outputFile
    }
}
