package com.ims.mobile.data.local.db.model

/**
 * Authoritative Business Profile data model.
 * Initialized with official credentials: Rohit Kumar, JP Tools, Noida UP, GSTIN 09CGNPK6044B1ZE.
 */
data class BusinessProfile(
    val ownerName: String = "Rohit Kumar",
    val businessName: String = "JP Tools",
    val addressLine1: String = "C-196",
    val addressLine2: String = "First Floor",
    val sectorOrArea: String = "Sector-10",
    val city: String = "Noida",
    val district: String = "Gautambuddha Nagar",
    val state: String = "Uttar Pradesh",
    val stateCode: String = "09",
    val gstin: String = "09CGNPK6044B1ZE",
    val phone: String? = null,
    val email: String? = null,
    val website: String? = null,
    val pan: String? = "CGNPK6044B",
    val udyamRegistration: String? = null,
    val bankAccountHolder: String? = null,
    val bankName: String? = null,
    val bankAccountNumber: String? = null,
    val bankIfsc: String? = null,
    val bankBranch: String? = null,
    val authorizedSignatory: String? = null,
    val businessDeclarations: String? = null,
    val termsAndConditions: String? = null,
    val jurisdiction: String? = null
) {
    val fullAddress: String
        get() = listOfNotNull(
            addressLine1.ifBlank { null },
            addressLine2.ifBlank { null },
            sectorOrArea.ifBlank { null },
            city.ifBlank { null },
            district.ifBlank { null },
            state.ifBlank { null }
        ).joinToString(", ")
}

/**
 * Invoice Numbering and Default Commercial Settings.
 */
data class InvoiceSettings(
    val invoicePrefix: String = "JPT",
    val useFinancialYear: Boolean = true,
    val startingNumber: Long = 1L,
    val defaultPaymentTerms: String = "Due on Receipt",
    val defaultDeliveryTerms: String = "Ex-Warehouse",
    val defaultDeclarations: String = "We declare that this invoice shows the actual price of the goods described and that all particulars are true and correct.",
    val defaultDiscountPercent: Double = 0.0,
    val defaultPlaceOfSupplyState: String = "Uttar Pradesh",
    val defaultPlaceOfSupplyCode: String = "09",
    val invoiceCopies: List<String> = listOf(
        "Original for Recipient",
        "Duplicate for Transporter",
        "Triplicate for Supplier"
    )
) {
    val statutoryCopyDesignations: List<String>
        get() = invoiceCopies
}
