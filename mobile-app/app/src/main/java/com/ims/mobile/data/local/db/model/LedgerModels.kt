package com.ims.mobile.data.local.db.model

enum class LedgerTransactionType(val code: String, val displayName: String, val signText: String) {
    DEBIT("DEBIT", "Debit (Sold / Issued)", "+"),
    CREDIT("CREDIT", "Credit (Payment Received)", "-");

    companion object {
        fun fromCode(code: String): LedgerTransactionType {
            return entries.find { it.code.equals(code, ignoreCase = true) } ?: DEBIT
        }
    }
}

data class LedgerSummary(
    val totalDebitPaise: Long = 0L,
    val totalCreditPaise: Long = 0L,
    val netReceivablePaise: Long = 0L,
    val totalTransactionsCount: Long = 0L
)

data class BalanceAuditResult(
    val customerId: Long,
    val customerName: String,
    val openingBalancePaise: Long,
    val cachedBalancePaise: Long,
    val authoritativeBalancePaise: Long,
    val isConsistent: Boolean
)

enum class PaymentMethod(val code: String, val displayName: String) {
    CASH("CASH", "Cash"),
    UPI("UPI", "UPI"),
    BANK_TRANSFER("BANK_TRANSFER", "Bank Transfer"),
    CHEQUE("CHEQUE", "Cheque"),
    OTHER("OTHER", "Other");

    companion object {
        fun fromCode(code: String): PaymentMethod {
            return entries.find { it.code.equals(code, ignoreCase = true) } ?: CASH
        }
    }
}

data class CustomerStatement(
    val customer: com.ims.mobile.data.local.db.entity.CustomerEntity,
    val startDate: Long?,
    val endDate: Long?,
    val openingBalancePaise: Long,
    val transactions: List<com.ims.mobile.data.local.db.entity.LedgerTransactionEntity>,
    val totalDebitPaise: Long,
    val totalCreditPaise: Long,
    val closingBalancePaise: Long
)
