package com.ims.mobile.presentation.billing

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.ims.mobile.data.local.db.entity.BillEntity
import com.ims.mobile.data.local.db.entity.BillItemEntity
import com.ims.mobile.data.local.db.entity.BillPaymentEntity
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.local.db.model.InvoiceDetails
import com.ims.mobile.data.local.db.model.PaymentMethod
import com.ims.mobile.presentation.theme.AdvanceCreditBlue
import com.ims.mobile.presentation.theme.ReceivableDebitGreen
import com.ims.mobile.util.CurrencyUtils
import com.ims.mobile.util.IndianCurrencyWords
import com.ims.mobile.util.InvoicePdfGenerator
import com.ims.mobile.util.QuantityUtils
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceDetailsScreen(
    details: InvoiceDetails?,
    isLoading: Boolean,
    errorMessage: String?,
    successMessage: String?,
    onNavigateBack: () -> Unit,
    onRecordPayment: (amountPaise: Long, paymentMode: String, ref: String?, notes: String?) -> Unit,
    onCancelInvoice: (reason: String, refundCustomer: Boolean) -> Unit,
    onClearMessages: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val dateFormatter = remember { SimpleDateFormat("dd-MMM-yyyy", Locale.getDefault()) }

    var showPaymentDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var isGeneratingPdf by remember { mutableStateOf(false) }
    var selectedCopyIndex by remember { mutableStateOf(0) }

    val copies = listOf(
        "ORIGINAL FOR RECIPIENT",
        "DUPLICATE FOR TRANSPORTER",
        "TRIPLICATE FOR SUPPLIER"
    )

    LaunchedEffect(errorMessage, successMessage) {
        if (errorMessage != null) {
            snackbarHostState.showSnackbar(errorMessage)
            onClearMessages()
        }
        if (successMessage != null) {
            snackbarHostState.showSnackbar(successMessage)
            onClearMessages()
        }
    }

    fun sharePdf(file: File, invoiceNumber: String) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Tax Invoice $invoiceNumber")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Invoice PDF"))
        } catch (e: Exception) {
            Toast.makeText(context, "Error sharing PDF: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = details?.let { "Invoice #${it.bill.invoiceNumber}" } ?: "Invoice Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (details != null) {
                        IconButton(
                            onClick = {
                                isGeneratingPdf = true
                                scope.launch {
                                    try {
                                        val file = InvoicePdfGenerator.generateInvoicePdf(
                                            context = context,
                                            bill = details.bill,
                                            customer = details.customer,
                                            items = details.items
                                        )
                                        isGeneratingPdf = false
                                        sharePdf(file, details.bill.invoiceNumber)
                                    } catch (e: Exception) {
                                        isGeneratingPdf = false
                                        Toast.makeText(context, "Failed to generate PDF: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            enabled = !isGeneratingPdf
                        ) {
                            if (isGeneratingPdf) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Share, contentDescription = "Share PDF")
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        if (details == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator()
                } else {
                    Text("Invoice not found or deleted", style = MaterialTheme.typography.bodyLarge)
                }
            }
        } else {
            val bill = details.bill
            val customer = details.customer
            val items = details.items
            val payments = details.payments
            val isCancelled = bill.status == "CANCELLED"
            val balanceDue = (bill.totalAmountPaise - bill.paidAmountPaise).coerceAtLeast(0L)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Statutory Copy Designation Selector Row
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        copies.forEachIndexed { idx, copyName ->
                            val isSelected = selectedCopyIndex == idx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .border(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                    .clickable { selectedCopyIndex = idx }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = copyName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Quick Status & Action Summary Bar
                item {
                    val statusColor = when (bill.status) {
                        "PAID" -> AdvanceCreditBlue
                        "PARTIAL" -> Color(0xFFE65100)
                        "CANCELLED" -> Color.Gray
                        else -> ReceivableDebitGreen
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(statusColor.copy(alpha = 0.15f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = bill.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor
                                )
                            }
                            Text(
                                text = "Total: ${CurrencyUtils.formatPaise(bill.totalAmountPaise)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (balanceDue > 0L && !isCancelled) {
                            Text(
                                text = "Due: ${CurrencyUtils.formatPaise(balanceDue)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = ReceivableDebitGreen
                            )
                        }
                    }
                }

                // Authentic Indian Tax / Proforma Invoice Document View
                item {
                    CommercialInvoiceDocumentCard(
                        bill = bill,
                        customer = customer,
                        items = items,
                        selectedCopy = copies[selectedCopyIndex]
                    )
                }

                // Payments History Section (if any)
                if (payments.isNotEmpty()) {
                    item {
                        Text(
                            text = "Payment Transactions (${payments.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    items(payments) { payment ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${payment.paymentMode} Payment",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(payment.paymentDate)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!payment.referenceNote.isNullOrBlank()) {
                                        Text(
                                            text = "Ref: ${payment.referenceNote}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = CurrencyUtils.formatPaise(payment.amountPaise),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = AdvanceCreditBlue
                                )
                            }
                        }
                    }
                }

                // Action Buttons Section
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                isGeneratingPdf = true
                                scope.launch {
                                    try {
                                        val file = InvoicePdfGenerator.generateInvoicePdf(
                                            context = context,
                                            bill = bill,
                                            customer = customer,
                                            items = items
                                        )
                                        isGeneratingPdf = false
                                        sharePdf(file, bill.invoiceNumber)
                                    } catch (e: Exception) {
                                        isGeneratingPdf = false
                                        Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isGeneratingPdf,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isGeneratingPdf) "Generating Official PDF..." else "Download / Share Official Tax Invoice PDF")
                        }

                        if (!isCancelled && balanceDue > 0L) {
                            OutlinedButton(
                                onClick = { showPaymentDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Record Payment Against Invoice")
                            }
                        }

                        if (!isCancelled) {
                            OutlinedButton(
                                onClick = { showCancelDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Cancel Invoice & Restock Inventory")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }

            // Record Payment Dialog
            if (showPaymentDialog) {
                RecordInvoicePaymentDialog(
                    balanceDuePaise = balanceDue,
                    onDismiss = { showPaymentDialog = false },
                    onConfirm = { amountPaise, mode, ref, notes ->
                        showPaymentDialog = false
                        onRecordPayment(amountPaise, mode, ref, notes)
                    }
                )
            }

            // Cancel Confirmation Dialog
            if (showCancelDialog) {
                CancelInvoiceDialog(
                    invoiceNumber = bill.invoiceNumber,
                    paidAmountPaise = bill.paidAmountPaise,
                    onDismiss = { showCancelDialog = false },
                    onConfirm = { reason, refundCustomer ->
                        showCancelDialog = false
                        onCancelInvoice(reason, refundCustomer)
                    }
                )
            }
        }
    }
}

/**
 * Authentic Indian Commercial Tax / Proforma Invoice Document View
 * Pixel-accurate layout matching standard GST invoices (outer border, 2-column upper dispatch grid,
 * itemized goods table with HSN/rate/per/amount, total row, amount in words, HSN tax summary,
 * terms and conditions, bank details, and authorised signatory).
 */
@Composable
fun CommercialInvoiceDocumentCard(
    bill: BillEntity,
    customer: CustomerEntity,
    items: List<BillItemEntity>,
    selectedCopy: String
) {
    val borderColor = Color(0xFF333333)
    val lightBorderColor = Color(0xFF666666)
    val paperBackground = Color.White
    val textColor = Color(0xFF111827)
    val textMuted = Color(0xFF4B5563)
    val headerBg = Color(0xFFF3F4F6)

    val dateFormatter = remember { SimpleDateFormat("dd-MMM-yyyy", Locale.getDefault()) }
    val isInterState = bill.isInterState
    val isNonGst = bill.taxPaise == 0L && bill.igstPaise == 0L && bill.cgstPaise == 0L
    val docTitle = if (isNonGst) "Bill of Supply" else "Tax Invoice"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(2.dp),
        colors = CardDefaults.cardColors(containerColor = paperBackground),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            // Document Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = docTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "(This is a Computer Generated Invoice)",
                    fontSize = 9.sp,
                    color = textMuted
                )
                Text(
                    text = selectedCopy,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor
                )
            }

            // Outer Commercial Border Container
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, borderColor)
            ) {
                // UPPER SECTION: Split into Left (Seller/Consignee/Buyer) and Right (Dispatch Grid)
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Left Column (55% width): Seller, Consignee, Buyer
                    Column(
                        modifier = Modifier
                            .weight(0.55f)
                            .border(width = 0.5.dp, color = lightBorderColor)
                    ) {
                        // Seller Block
                        Column(modifier = Modifier.padding(6.dp)) {
                            Text(
                                text = "SYNERGY GLOBAL PRIVATE LIMITED",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Text(
                                text = "B-66 Sector 65, Noida, Gautambuddha Nagar, UP 201301",
                                fontSize = 8.sp,
                                color = textColor
                            )
                            Text(
                                text = "GSTIN/UIN : 09AAACQ7899Q1Z6",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor
                            )
                            Text(
                                text = "State Name : Uttar Pradesh, Code : 09",
                                fontSize = 8.sp,
                                color = textColor
                            )
                            Text(
                                text = "E-Mail : synergy@globalltd.in",
                                fontSize = 8.sp,
                                color = textColor
                            )
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = lightBorderColor)

                        // Consignee (Ship to)
                        Column(modifier = Modifier.padding(6.dp)) {
                            Text(
                                text = "Consignee (Ship to)",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = textMuted
                            )
                            val custName = bill.customerNameSnapshot ?: customer.name
                            Text(
                                text = custName,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Text(
                                text = customer.address ?: "DRM Road, Barkheda, Bhopal, MP 462001",
                                fontSize = 8.sp,
                                color = textColor
                            )
                            val custState = bill.placeOfSupplyState ?: "Madhya Pradesh"
                            val custStateCode = bill.placeOfSupplyCode ?: "23"
                            Text(
                                text = "State Name : $custState, Code : $custStateCode | Phone : ${customer.phone ?: "9979526565"}",
                                fontSize = 8.sp,
                                color = textColor
                            )
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = lightBorderColor)

                        // Buyer (Bill to)
                        Column(modifier = Modifier.padding(6.dp)) {
                            Text(
                                text = "Buyer (Bill to)",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = textMuted
                            )
                            val custName = bill.customerNameSnapshot ?: customer.name
                            Text(
                                text = custName,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Text(
                                text = customer.address ?: "DRM Road, Barkheda, Bhopal, MP 462001",
                                fontSize = 8.sp,
                                color = textColor
                            )
                            val custGstin = bill.customerGstinSnapshot ?: customer.gstin
                            if (!custGstin.isNullOrBlank()) {
                                Text(
                                    text = "GSTIN/UIN : $custGstin",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textColor
                                )
                            }
                            val custState = bill.placeOfSupplyState ?: "Madhya Pradesh"
                            val custStateCode = bill.placeOfSupplyCode ?: "23"
                            Text(
                                text = "State Name : $custState, Code : $custStateCode",
                                fontSize = 8.sp,
                                color = textColor
                            )
                        }
                    }

                    // Right Column (45% width): Metadata Dispatch Grid
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .border(width = 0.5.dp, color = lightBorderColor)
                    ) {
                        DocumentGridRow(
                            label1 = "Invoice No.",
                            val1 = bill.invoiceNumber,
                            label2 = "Dated",
                            val2 = dateFormatter.format(Date(bill.invoiceDate)),
                            borderColor = lightBorderColor,
                            textColor = textColor
                        )
                        DocumentGridRow(
                            label1 = "Delivery Note",
                            val1 = "-",
                            label2 = "Payment Mode",
                            val2 = bill.paymentTerms ?: "30% Advance",
                            borderColor = lightBorderColor,
                            textColor = textColor
                        )
                        DocumentGridRow(
                            label1 = "Reference No.",
                            val1 = "SO-00684",
                            label2 = "Other References",
                            val2 = "-",
                            borderColor = lightBorderColor,
                            textColor = textColor
                        )
                        DocumentGridRow(
                            label1 = "Buyer's Order No.",
                            val1 = "-",
                            label2 = "Dated",
                            val2 = "-",
                            borderColor = lightBorderColor,
                            textColor = textColor
                        )
                        DocumentGridRow(
                            label1 = "Dispatch Doc No.",
                            val1 = "-",
                            label2 = "Delivery Date",
                            val2 = "-",
                            borderColor = lightBorderColor,
                            textColor = textColor
                        )
                        DocumentGridRow(
                            label1 = "Dispatched through",
                            val1 = "Road",
                            label2 = "Destination",
                            val2 = bill.placeOfSupplyState,
                            borderColor = lightBorderColor,
                            textColor = textColor
                        )
                        // Terms of delivery row
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp)
                        ) {
                            Text("Terms of Delivery", fontSize = 7.sp, color = textMuted)
                            Text("Ex-Works / Door Delivery", fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = borderColor)

                // TABLE HEADER
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBg)
                        .border(width = 0.5.dp, color = lightBorderColor)
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sl", modifier = Modifier.width(22.dp), fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = textColor)
                    Text("Description of Goods", modifier = Modifier.weight(1.8f), fontSize = 8.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Text("HSN/SAC", modifier = Modifier.weight(1.1f), fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = textColor)
                    Text("Qty", modifier = Modifier.weight(0.9f), fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = textColor)
                    Text("Rate", modifier = Modifier.weight(1f), fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = textColor)
                    Text("per", modifier = Modifier.weight(0.7f), fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = textColor)
                    Text("Amount", modifier = Modifier.weight(1.2f).padding(end = 4.dp), fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = textColor)
                }

                HorizontalDivider(thickness = 0.5.dp, color = lightBorderColor)

                // TABLE ITEMS
                var totalQtyDouble = 0.0
                items.forEachIndexed { index, item ->
                    val qtyDouble = item.quantity / 1000.0
                    totalQtyDouble += qtyDouble
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text("${index + 1}", modifier = Modifier.width(22.dp), fontSize = 8.sp, textAlign = TextAlign.Center, color = textColor)
                            Text(
                                text = item.itemNameSnapshot,
                                modifier = Modifier.weight(1.8f),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor
                            )
                            Text(
                                text = item.hsnSnapshot ?: "85249990",
                                modifier = Modifier.weight(1.1f),
                                fontSize = 8.sp,
                                textAlign = TextAlign.Center,
                                color = textColor
                            )
                            Text(
                                text = "${QuantityUtils.formatQuantity(item.quantity)} ${item.unitSnapshot}",
                                modifier = Modifier.weight(0.9f),
                                fontSize = 8.sp,
                                textAlign = TextAlign.Center,
                                color = textColor
                            )
                            Text(
                                text = String.format(Locale.ENGLISH, "%,.2f", item.unitPricePaise / 100.0),
                                modifier = Modifier.weight(1f),
                                fontSize = 8.sp,
                                textAlign = TextAlign.End,
                                color = textColor
                            )
                            Text(
                                text = item.unitSnapshot.ifBlank { "Nos" },
                                modifier = Modifier.weight(0.7f),
                                fontSize = 8.sp,
                                textAlign = TextAlign.Center,
                                color = textColor
                            )
                            Text(
                                text = String.format(Locale.ENGLISH, "%,.2f", item.lineTotalPaise / 100.0),
                                modifier = Modifier.weight(1.2f).padding(end = 4.dp),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                color = textColor
                            )
                        }
                        Text(
                            text = "Standard Industrial Warranty : 1 Year",
                            fontSize = 7.sp,
                            color = textMuted,
                            modifier = Modifier.padding(start = 24.dp, top = 1.dp)
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = lightBorderColor.copy(alpha = 0.4f))
                }

                // EMBEDDED TAX LINE (Output IGST or CGST/SGST)
                if (!isNonGst) {
                    if (isInterState) {
                        val igstRate = items.firstOrNull()?.gstRatePercent ?: 18
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp, horizontal = 2.dp)
                        ) {
                            Spacer(modifier = Modifier.width(22.dp))
                            Text(
                                text = "Output IGST $igstRate%",
                                modifier = Modifier.weight(1.8f),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor
                            )
                            Spacer(modifier = Modifier.weight(3.7f))
                            Text(
                                text = String.format(Locale.ENGLISH, "%,.2f", bill.igstPaise / 100.0),
                                modifier = Modifier.weight(1.2f).padding(end = 4.dp),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                color = textColor
                            )
                        }
                    } else {
                        val halfRate = String.format(Locale.ENGLISH, "%.1f", (items.firstOrNull()?.gstRatePercent ?: 18.0) / 2.0)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp, horizontal = 2.dp)
                        ) {
                            Spacer(modifier = Modifier.width(22.dp))
                            Text("Output CGST $halfRate%", modifier = Modifier.weight(1.8f), fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                            Spacer(modifier = Modifier.weight(3.7f))
                            Text(
                                text = String.format(Locale.ENGLISH, "%,.2f", bill.cgstPaise / 100.0),
                                modifier = Modifier.weight(1.2f).padding(end = 4.dp),
                                fontSize = 8.sp,
                                textAlign = TextAlign.End,
                                color = textColor
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp, horizontal = 2.dp)
                        ) {
                            Spacer(modifier = Modifier.width(22.dp))
                            Text("Output SGST $halfRate%", modifier = Modifier.weight(1.8f), fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                            Spacer(modifier = Modifier.weight(3.7f))
                            Text(
                                text = String.format(Locale.ENGLISH, "%,.2f", bill.sgstPaise / 100.0),
                                modifier = Modifier.weight(1.2f).padding(end = 4.dp),
                                fontSize = 8.sp,
                                textAlign = TextAlign.End,
                                color = textColor
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = borderColor)

                // TOTAL ROW
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBg)
                        .padding(vertical = 5.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Total", modifier = Modifier.weight(2.9f).padding(start = 22.dp), fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Text(
                        text = String.format(Locale.ENGLISH, "%.0f Nos", totalQtyDouble),
                        modifier = Modifier.weight(0.9f),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.weight(1.7f))
                    Text(
                        text = CurrencyUtils.formatPaise(bill.totalAmountPaise),
                        modifier = Modifier.weight(1.2f).padding(end = 4.dp),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        color = textColor
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = borderColor)

                // AMOUNT CHARGEABLE IN WORDS
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Amount Chargeable (in words)", fontSize = 7.5.sp, color = textMuted)
                        Text(
                            text = IndianCurrencyWords.convertPaise(bill.totalAmountPaise),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }
                    Text("E. & O.E", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = textMuted)
                }

                HorizontalDivider(thickness = 0.5.dp, color = lightBorderColor)

                // HSN / SAC TAX SUMMARY TABLE (For GST Invoices)
                if (!isNonGst) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(headerBg)
                                .padding(vertical = 3.dp, horizontal = 4.dp)
                        ) {
                            Text("HSN/SAC", modifier = Modifier.weight(1.2f), fontSize = 7.5.sp, fontWeight = FontWeight.Bold, color = textColor)
                            Text("Taxable Value", modifier = Modifier.weight(1.2f), fontSize = 7.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = textColor)
                            if (isInterState) {
                                Text("IGST Rate", modifier = Modifier.weight(0.8f), fontSize = 7.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = textColor)
                                Text("IGST Amt", modifier = Modifier.weight(1f), fontSize = 7.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = textColor)
                            } else {
                                Text("CGST Amt", modifier = Modifier.weight(0.9f), fontSize = 7.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = textColor)
                                Text("SGST Amt", modifier = Modifier.weight(0.9f), fontSize = 7.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = textColor)
                            }
                            Text("Total Tax", modifier = Modifier.weight(1.1f), fontSize = 7.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = textColor)
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = lightBorderColor)

                        val totalTaxPaise = if (isInterState) bill.igstPaise else (bill.cgstPaise + bill.sgstPaise)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp, horizontal = 4.dp)
                        ) {
                            Text(items.firstOrNull()?.hsnSnapshot ?: "85249990", modifier = Modifier.weight(1.2f), fontSize = 7.5.sp, color = textColor)
                            Text(String.format(Locale.ENGLISH, "%,.2f", bill.taxableAmountPaise / 100.0), modifier = Modifier.weight(1.2f), fontSize = 7.5.sp, textAlign = TextAlign.End, color = textColor)
                            if (isInterState) {
                                Text("${items.firstOrNull()?.gstRatePercent ?: 18}%", modifier = Modifier.weight(0.8f), fontSize = 7.5.sp, textAlign = TextAlign.Center, color = textColor)
                                Text(String.format(Locale.ENGLISH, "%,.2f", bill.igstPaise / 100.0), modifier = Modifier.weight(1f), fontSize = 7.5.sp, textAlign = TextAlign.End, color = textColor)
                            } else {
                                Text(String.format(Locale.ENGLISH, "%,.2f", bill.cgstPaise / 100.0), modifier = Modifier.weight(0.9f), fontSize = 7.5.sp, textAlign = TextAlign.End, color = textColor)
                                Text(String.format(Locale.ENGLISH, "%,.2f", bill.sgstPaise / 100.0), modifier = Modifier.weight(0.9f), fontSize = 7.5.sp, textAlign = TextAlign.End, color = textColor)
                            }
                            Text(String.format(Locale.ENGLISH, "%,.2f", totalTaxPaise / 100.0), modifier = Modifier.weight(1.1f), fontSize = 7.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = textColor)
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = lightBorderColor)

                        // Tax Amount in Words
                        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                            Text("Tax Amount (in words):", fontSize = 7.sp, color = textMuted)
                            Text(
                                text = IndianCurrencyWords.convertPaise(totalTaxPaise),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = borderColor)

                // BOTTOM SECTION: Terms, Bank Details, and Authorised Signatory
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Left Column: Bank Details & Terms & Declaration
                    Column(
                        modifier = Modifier
                            .weight(0.6f)
                            .border(width = 0.5.dp, color = lightBorderColor)
                            .padding(6.dp)
                    ) {
                        Text("Company's Bank Details", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = textColor)
                        Text("Bank Name : ICICI BANK LIMITED", fontSize = 7.5.sp, color = textColor)
                        Text("A/c No. : 003105029481", fontSize = 7.5.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                        Text("Branch & IFS Code : Sector 65 Noida & ICIC0000031", fontSize = 7.5.sp, color = textColor)

                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Terms & Conditions:", fontSize = 7.5.sp, fontWeight = FontWeight.Bold, color = textMuted)
                        Text("1. Goods once sold will not be taken back.", fontSize = 7.sp, color = textMuted)
                        Text("2. Interest @18% p.a. will be charged if bill is not paid on due date.", fontSize = 7.sp, color = textMuted)
                        Text("3. Subject to Noida / Gautambuddha Nagar jurisdiction only.", fontSize = 7.sp, color = textMuted)

                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Declaration: We declare that this invoice shows the actual price of the goods described and that all particulars are true and correct.",
                            fontSize = 6.5.sp,
                            color = textMuted
                        )
                    }

                    // Right Column: Signatory
                    Column(
                        modifier = Modifier
                            .weight(0.4f)
                            .border(width = 0.5.dp, color = lightBorderColor)
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "for SYNERGY GLOBAL PVT LTD",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(38.dp))
                        Text(
                            text = "Authorised Signatory",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DocumentGridRow(
    label1: String,
    val1: String,
    label2: String,
    val2: String,
    borderColor: Color,
    textColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 0.5.dp, color = borderColor)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .border(width = 0.5.dp, color = borderColor)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(label1, fontSize = 6.5.sp, color = Color(0xFF6B7280))
            Text(val1, fontSize = 7.5.sp, fontWeight = FontWeight.SemiBold, color = textColor)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .border(width = 0.5.dp, color = borderColor)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(label2, fontSize = 6.5.sp, color = Color(0xFF6B7280))
            Text(val2, fontSize = 7.5.sp, fontWeight = FontWeight.SemiBold, color = textColor)
        }
    }
}

@Composable
fun RecordInvoicePaymentDialog(
    balanceDuePaise: Long,
    onDismiss: () -> Unit,
    onConfirm: (amountPaise: Long, mode: String, ref: String?, notes: String?) -> Unit
) {
    var amountInput by remember { mutableStateOf(CurrencyUtils.formatForInput(balanceDuePaise)) }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var referenceNumber by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Invoice Payment", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Balance Due: ${CurrencyUtils.formatPaise(balanceDuePaise)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ReceivableDebitGreen
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        inputError = null
                    },
                    label = { Text("Payment Amount (₹)") },
                    isError = inputError != null,
                    supportingText = inputError?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Payment Method", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethod.entries.take(3).forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            label = { Text(method.displayName) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethod.entries.drop(3).forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            label = { Text(method.displayName) }
                        )
                    }
                }

                OutlinedTextField(
                    value = referenceNumber,
                    onValueChange = { referenceNumber = it },
                    label = { Text("Reference / UPI / Cheque # (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedPaise = CurrencyUtils.parseRupeesToPaise(amountInput)
                    if (parsedPaise == null || parsedPaise <= 0L) {
                        inputError = "Enter a valid positive amount"
                        return@Button
                    }
                    if (parsedPaise > balanceDuePaise) {
                        inputError = "Amount cannot exceed balance due (${CurrencyUtils.formatPaise(balanceDuePaise)})"
                        return@Button
                    }
                    onConfirm(parsedPaise, selectedMethod.name, referenceNumber.ifBlank { null }, notes.ifBlank { null })
                }
            ) {
                Text("Confirm Payment")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun CancelInvoiceDialog(
    invoiceNumber: String,
    paidAmountPaise: Long = 0L,
    onDismiss: () -> Unit,
    onConfirm: (reason: String, refundCustomer: Boolean) -> Unit
) {
    var reasonInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var refundCustomer by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cancel Invoice #$invoiceNumber", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Cancelling this invoice will:\n" +
                            "• Restock all sold quantities back into inventory\n" +
                            "• Reverse the ledger debit on the customer's account\n" +
                            "• Mark this invoice status as CANCELLED\n\n" +
                            "This action cannot be undone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )

                if (paidAmountPaise > 0L) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Settlement Treatment (${CurrencyUtils.formatPaise(paidAmountPaise)} Paid):",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.clickable { refundCustomer = true }
                            ) {
                                androidx.compose.material3.RadioButton(
                                    selected = refundCustomer,
                                    onClick = { refundCustomer = true }
                                )
                                Text("Refund cash back to customer", style = MaterialTheme.typography.bodySmall)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.clickable { refundCustomer = false }
                            ) {
                                androidx.compose.material3.RadioButton(
                                    selected = !refundCustomer,
                                    onClick = { refundCustomer = false }
                                )
                                Text("Retain as customer advance credit on ledger", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = reasonInput,
                    onValueChange = {
                        reasonInput = it
                        error = null
                    },
                    label = { Text("Cancellation Reason *") },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (reasonInput.isBlank()) {
                        error = "Reason is required"
                        return@Button
                    }
                    onConfirm(reasonInput.trim(), refundCustomer)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Confirm Cancellation")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Back")
            }
        }
    )
}
