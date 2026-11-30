package com.ims.mobile.presentation.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ims.mobile.data.local.db.model.LedgerTransactionWithCustomer
import com.ims.mobile.presentation.theme.AppColors
import com.ims.mobile.util.CurrencyUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LedgerTransactionCard(
    transaction: LedgerTransactionWithCustomer,
    showCustomerName: Boolean = true,
    onReverseClick: ((LedgerTransactionWithCustomer) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDebit = transaction.debitAmountPaise > 0L
    val amountPaise = if (isDebit) transaction.debitAmountPaise else transaction.creditAmountPaise
    val badgeBg = if (isDebit) AppColors.current.secondarySurface else AppColors.current.successContainer
    val badgeColor = if (isDebit) MaterialTheme.colorScheme.onSurface else AppColors.current.success
    val signPrefix = if (isDebit) "+ " else "- "
    val isReversal = transaction.referenceType == "REVERSAL"

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header Row: Customer Name / Description & Amount Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (showCustomerName) {
                        Text(
                            text = transaction.customerName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = transaction.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (showCustomerName) AppColors.current.secondaryText else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (showCustomerName) FontWeight.Normal else FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Amount Pill
                Column(horizontalAlignment = Alignment.End) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeBg)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "$signPrefix${CurrencyUtils.formatPaise(amountPaise)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            isReversal -> "Reversal"
                            isDebit -> "Debit (+)"
                            else -> "Credit (-)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.current.secondaryText
                    )
                }
            }

            // Footer Row: Date, Resulting Running Balance & Optional Reverse Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = formatDateTime(transaction.transactionDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.current.secondaryText
                    )
                    Text(
                        text = "Balance: ${formatBalanceWithStatus(transaction.runningBalancePaise)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (onReverseClick != null && !isReversal && !transaction.isVoided) {
                    androidx.compose.material3.TextButton(
                        onClick = { onReverseClick(transaction) },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Reverse",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

fun formatBalanceWithStatus(paise: Long): String {
    return when {
        paise > 0L -> "${CurrencyUtils.formatPaise(paise)} Due"
        paise < 0L -> "${CurrencyUtils.formatPaise(kotlin.math.abs(paise))} Advance"
        else -> "₹0.00 Settled"
    }
}

@Composable
fun getBalanceTextColor(paise: Long) = when {
    paise > 0L -> MaterialTheme.colorScheme.primary
    paise < 0L -> AppColors.current.info
    else -> AppColors.current.success
}

private fun formatDateTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
