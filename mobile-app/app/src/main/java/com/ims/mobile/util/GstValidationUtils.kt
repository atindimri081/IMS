package com.ims.mobile.util

/**
 * Validation and parsing utilities for Indian GSTIN (Goods and Services Tax Identification Number),
 * PAN (Permanent Account Number), and State Codes.
 */
object GstValidationUtils {

    // Standard 15-character Indian GSTIN pattern
    // Structure: 2-digit State Code + 10-char PAN + 1 entity code + 'Z' + 1 checksum char
    private val GSTIN_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$")
    private val PAN_REGEX = Regex("^[A-Z]{5}[0-9]{4}[A-Z]{1}$")

    /**
     * Complete official list of Indian States and Union Territories with 2-digit GST state codes.
     */
    val INDIAN_STATES = listOf(
        StateInfo("01", "Jammu and Kashmir"),
        StateInfo("02", "Himachal Pradesh"),
        StateInfo("03", "Punjab"),
        StateInfo("04", "Chandigarh"),
        StateInfo("05", "Uttarakhand"),
        StateInfo("06", "Haryana"),
        StateInfo("07", "Delhi"),
        StateInfo("08", "Rajasthan"),
        StateInfo("09", "Uttar Pradesh"),
        StateInfo("10", "Bihar"),
        StateInfo("11", "Sikkim"),
        StateInfo("12", "Arunachal Pradesh"),
        StateInfo("13", "Nagaland"),
        StateInfo("14", "Manipur"),
        StateInfo("15", "Mizoram"),
        StateInfo("16", "Tripura"),
        StateInfo("17", "Meghalaya"),
        StateInfo("18", "Assam"),
        StateInfo("19", "West Bengal"),
        StateInfo("20", "Jharkhand"),
        StateInfo("21", "Odisha"),
        StateInfo("22", "Chhattisgarh"),
        StateInfo("23", "Madhya Pradesh"),
        StateInfo("24", "Gujarat"),
        StateInfo("26", "Dadra and Nagar Haveli and Daman and Diu"),
        StateInfo("27", "Maharashtra"),
        StateInfo("28", "Andhra Pradesh (Old)"),
        StateInfo("29", "Karnataka"),
        StateInfo("30", "Goa"),
        StateInfo("31", "Lakshadweep"),
        StateInfo("32", "Kerala"),
        StateInfo("33", "Tamil Nadu"),
        StateInfo("34", "Puducherry"),
        StateInfo("35", "Andaman and Nicobar Islands"),
        StateInfo("36", "Telangana"),
        StateInfo("37", "Andhra Pradesh"),
        StateInfo("38", "Ladakh"),
        StateInfo("97", "Other Territory")
    )

    data class StateInfo(val code: String, val name: String)

    fun getStateByCode(code: String): StateInfo? {
        val clean = code.trim()
        return INDIAN_STATES.firstOrNull { it.code == clean }
    }

    fun getStateByName(name: String): StateInfo? {
        val clean = name.trim().lowercase()
        return INDIAN_STATES.firstOrNull { it.name.lowercase() == clean }
    }

    fun getStateNameByCode(code: String): String? = getStateByCode(code)?.name

    data class GstinValidationResult(
        val isValid: Boolean,
        val stateCode: String? = null,
        val stateName: String? = null,
        val pan: String? = null,
        val errorMessage: String? = null
    )

    /**
     * Comprehensive validation and parsing of Indian GSTIN.
     */
    fun validateGstin(gstin: String?): GstinValidationResult {
        if (gstin.isNullOrBlank()) {
            return GstinValidationResult(isValid = false, errorMessage = "GSTIN cannot be empty")
        }
        val clean = gstin.trim().uppercase()
        if (clean.length != 15) {
            return GstinValidationResult(isValid = false, errorMessage = "GSTIN must be exactly 15 characters (currently ${clean.length})")
        }
        if (!isValidGstin(clean)) {
            return GstinValidationResult(isValid = false, errorMessage = "Invalid 15-character GSTIN pattern")
        }
        val code = extractStateCode(clean)
        val state = code?.let { getStateByCode(it) }
        val pan = extractPan(clean)
        return GstinValidationResult(
            isValid = true,
            stateCode = code,
            stateName = state?.name,
            pan = pan
        )
    }

    /**
     * Checks if the given string matches the standard 15-character GSTIN format.
     */
    fun isValidGstin(gstin: String?): Boolean {
        if (gstin.isNullOrBlank()) return false
        return GSTIN_REGEX.matches(gstin.trim().uppercase())
    }

    /**
     * Checks if the given string matches standard 10-character Indian PAN format.
     */
    fun isValidPan(pan: String?): Boolean {
        if (pan.isNullOrBlank()) return false
        return PAN_REGEX.matches(pan.trim().uppercase())
    }

    /**
     * Extracts the 2-digit state code from a valid 15-char GSTIN.
     */
    fun extractStateCode(gstin: String?): String? {
        if (gstin == null || gstin.trim().length < 2) return null
        val code = gstin.trim().take(2)
        return if (code.all { it.isDigit() }) code else null
    }

    /**
     * Extracts the 10-character PAN from a valid 15-char GSTIN.
     */
    fun extractPan(gstin: String?): String? {
        val clean = gstin?.trim()?.uppercase() ?: return null
        if (clean.length == 15) {
            val pan = clean.substring(2, 12)
            if (isValidPan(pan)) return pan
        }
        return null
    }

    /**
     * Validates that the first two digits of the GSTIN match the given state code.
     */
    fun isStateCodeConsistent(gstin: String?, stateCode: String?): Boolean {
        if (gstin.isNullOrBlank() || stateCode.isNullOrBlank()) return true
        val gstinCode = extractStateCode(gstin) ?: return false
        return gstinCode == stateCode.trim()
    }

    fun isStateMatchingGstin(gstin: String?, stateCode: String?): Boolean = isStateCodeConsistent(gstin, stateCode)
}
