package com.ims.mobile.data.repository

import com.ims.mobile.data.local.datastore.PreferencesManager
import com.ims.mobile.data.local.db.dao.AppSettingDao
import com.ims.mobile.data.local.db.dao.InvoiceSequenceDao
import com.ims.mobile.data.local.db.entity.AppSettingEntity
import com.ims.mobile.data.local.db.entity.InvoiceSequenceEntity
import com.ims.mobile.data.local.db.model.BusinessProfile
import com.ims.mobile.data.local.db.model.InvoiceSettings
import com.ims.mobile.util.GstValidationUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BusinessProfileRepository @Inject constructor(
    private val appSettingDao: AppSettingDao,
    private val invoiceSequenceDao: InvoiceSequenceDao,
    private val preferencesManager: PreferencesManager
) {
    companion object {
        // Business Profile Keys
        const val KEY_OWNER_NAME = "biz_owner_name"
        const val KEY_BUSINESS_NAME = "biz_business_name"
        const val KEY_ADDR_1 = "biz_address_line1"
        const val KEY_ADDR_2 = "biz_address_line2"
        const val KEY_SECTOR = "biz_sector_area"
        const val KEY_CITY = "biz_city"
        const val KEY_DISTRICT = "biz_district"
        const val KEY_STATE = "biz_state"
        const val KEY_STATE_CODE = "biz_state_code"
        const val KEY_GSTIN = "biz_gstin"
        const val KEY_PHONE = "biz_phone"
        const val KEY_EMAIL = "biz_email"
        const val KEY_WEBSITE = "biz_website"
        const val KEY_PAN = "biz_pan"
        const val KEY_UDYAM = "biz_udyam"
        const val KEY_BANK_HOLDER = "biz_bank_holder"
        const val KEY_BANK_NAME = "biz_bank_name"
        const val KEY_BANK_ACC = "biz_bank_acc"
        const val KEY_BANK_IFSC = "biz_bank_ifsc"
        const val KEY_BANK_BRANCH = "biz_bank_branch"
        const val KEY_SIGNATORY = "biz_signatory"
        const val KEY_DECLARATIONS = "biz_declarations"
        const val KEY_TERMS = "biz_terms"
        const val KEY_JURISDICTION = "biz_jurisdiction"

        // Invoice Settings Keys
        const val KEY_INV_PREFIX = "inv_prefix"
        const val KEY_INV_USE_FY = "inv_use_financial_year"
        const val KEY_INV_START_NUM = "inv_starting_number"
        const val KEY_INV_PAY_TERMS = "inv_default_pay_terms"
        const val KEY_INV_DEL_TERMS = "inv_default_del_terms"
        const val KEY_INV_DECLARATIONS = "inv_default_declarations"
        const val KEY_INV_DISCOUNT = "inv_default_discount_pct"
        const val KEY_INV_POS_STATE = "inv_default_pos_state"
        const val KEY_INV_POS_CODE = "inv_default_pos_code"
    }

    /**
     * Observes the active Business Profile.
     */
    val businessProfileFlow: Flow<BusinessProfile> = appSettingDao.observe(KEY_BUSINESS_NAME)
        .map { loadBusinessProfileInternal() }
        .distinctUntilChanged()

    /**
     * Observes the active Invoice Settings.
     */
    val invoiceSettingsFlow: Flow<InvoiceSettings> = appSettingDao.observe(KEY_INV_PREFIX)
        .map { loadInvoiceSettingsInternal() }
        .distinctUntilChanged()

    suspend fun getBusinessProfile(): BusinessProfile = withContext(Dispatchers.IO) {
        loadBusinessProfileInternal()
    }

    suspend fun getInvoiceSettings(): InvoiceSettings = withContext(Dispatchers.IO) {
        loadInvoiceSettingsInternal()
    }

    private suspend fun loadBusinessProfileInternal(): BusinessProfile {
        val bizName = appSettingDao.get(KEY_BUSINESS_NAME)
        if (bizName == null) {
            // First time initialization with authoritative JP Tools info
            val defaultProfile = BusinessProfile()
            saveBusinessProfileInternal(defaultProfile)
            return defaultProfile
        }

        return BusinessProfile(
            ownerName = appSettingDao.get(KEY_OWNER_NAME) ?: "Rohit Kumar",
            businessName = bizName.ifBlank { "JP Tools" },
            addressLine1 = appSettingDao.get(KEY_ADDR_1) ?: "C-196",
            addressLine2 = appSettingDao.get(KEY_ADDR_2) ?: "First Floor",
            sectorOrArea = appSettingDao.get(KEY_SECTOR) ?: "Sector-10",
            city = appSettingDao.get(KEY_CITY) ?: "Noida",
            district = appSettingDao.get(KEY_DISTRICT) ?: "Gautambuddha Nagar",
            state = appSettingDao.get(KEY_STATE) ?: "Uttar Pradesh",
            stateCode = appSettingDao.get(KEY_STATE_CODE) ?: "09",
            gstin = appSettingDao.get(KEY_GSTIN) ?: "09CGNPK6044B1ZE",
            phone = appSettingDao.get(KEY_PHONE),
            email = appSettingDao.get(KEY_EMAIL),
            website = appSettingDao.get(KEY_WEBSITE),
            pan = appSettingDao.get(KEY_PAN) ?: "CGNPK6044B",
            udyamRegistration = appSettingDao.get(KEY_UDYAM),
            bankAccountHolder = appSettingDao.get(KEY_BANK_HOLDER),
            bankName = appSettingDao.get(KEY_BANK_NAME),
            bankAccountNumber = appSettingDao.get(KEY_BANK_ACC),
            bankIfsc = appSettingDao.get(KEY_BANK_IFSC),
            bankBranch = appSettingDao.get(KEY_BANK_BRANCH),
            authorizedSignatory = appSettingDao.get(KEY_SIGNATORY),
            businessDeclarations = appSettingDao.get(KEY_DECLARATIONS),
            termsAndConditions = appSettingDao.get(KEY_TERMS),
            jurisdiction = appSettingDao.get(KEY_JURISDICTION)
        )
    }

    private suspend fun loadInvoiceSettingsInternal(): InvoiceSettings {
        val prefix = appSettingDao.get(KEY_INV_PREFIX) ?: "JPT"
        val useFy = appSettingDao.get(KEY_INV_USE_FY)?.toBooleanStrictOrNull() ?: true
        val startNum = appSettingDao.get(KEY_INV_START_NUM)?.toLongOrNull() ?: 1L
        val payTerms = appSettingDao.get(KEY_INV_PAY_TERMS) ?: "Due on Receipt"
        val delTerms = appSettingDao.get(KEY_INV_DEL_TERMS) ?: "Ex-Warehouse"
        val decl = appSettingDao.get(KEY_INV_DECLARATIONS)
            ?: "We declare that this invoice shows the actual price of the goods described and that all particulars are true and correct."
        val discount = appSettingDao.get(KEY_INV_DISCOUNT)?.toDoubleOrNull() ?: 0.0
        val posState = appSettingDao.get(KEY_INV_POS_STATE) ?: "Uttar Pradesh"
        val posCode = appSettingDao.get(KEY_INV_POS_CODE) ?: "09"

        return InvoiceSettings(
            invoicePrefix = prefix,
            useFinancialYear = useFy,
            startingNumber = startNum,
            defaultPaymentTerms = payTerms,
            defaultDeliveryTerms = delTerms,
            defaultDeclarations = decl,
            defaultDiscountPercent = discount,
            defaultPlaceOfSupplyState = posState,
            defaultPlaceOfSupplyCode = posCode
        )
    }

    suspend fun saveBusinessProfile(profile: BusinessProfile) = withContext(Dispatchers.IO) {
        saveBusinessProfileInternal(profile)
        // Keep DataStore business name synchronized for main title bars
        preferencesManager.setBusinessName(profile.businessName)
    }

    private suspend fun saveBusinessProfileInternal(profile: BusinessProfile) {
        val now = System.currentTimeMillis()
        listOf(
            AppSettingEntity(KEY_OWNER_NAME, profile.ownerName, now),
            AppSettingEntity(KEY_BUSINESS_NAME, profile.businessName, now),
            AppSettingEntity(KEY_ADDR_1, profile.addressLine1, now),
            AppSettingEntity(KEY_ADDR_2, profile.addressLine2, now),
            AppSettingEntity(KEY_SECTOR, profile.sectorOrArea, now),
            AppSettingEntity(KEY_CITY, profile.city, now),
            AppSettingEntity(KEY_DISTRICT, profile.district, now),
            AppSettingEntity(KEY_STATE, profile.state, now),
            AppSettingEntity(KEY_STATE_CODE, profile.stateCode, now),
            AppSettingEntity(KEY_GSTIN, profile.gstin, now),
            AppSettingEntity(KEY_PHONE, profile.phone ?: "", now),
            AppSettingEntity(KEY_EMAIL, profile.email ?: "", now),
            AppSettingEntity(KEY_WEBSITE, profile.website ?: "", now),
            AppSettingEntity(KEY_PAN, profile.pan ?: "", now),
            AppSettingEntity(KEY_UDYAM, profile.udyamRegistration ?: "", now),
            AppSettingEntity(KEY_BANK_HOLDER, profile.bankAccountHolder ?: "", now),
            AppSettingEntity(KEY_BANK_NAME, profile.bankName ?: "", now),
            AppSettingEntity(KEY_BANK_ACC, profile.bankAccountNumber ?: "", now),
            AppSettingEntity(KEY_BANK_IFSC, profile.bankIfsc ?: "", now),
            AppSettingEntity(KEY_BANK_BRANCH, profile.bankBranch ?: "", now),
            AppSettingEntity(KEY_SIGNATORY, profile.authorizedSignatory ?: "", now),
            AppSettingEntity(KEY_DECLARATIONS, profile.businessDeclarations ?: "", now),
            AppSettingEntity(KEY_TERMS, profile.termsAndConditions ?: "", now),
            AppSettingEntity(KEY_JURISDICTION, profile.jurisdiction ?: "", now)
        ).forEach { appSettingDao.set(it) }
    }

    suspend fun saveInvoiceSettings(settings: InvoiceSettings) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        listOf(
            AppSettingEntity(KEY_INV_PREFIX, settings.invoicePrefix, now),
            AppSettingEntity(KEY_INV_USE_FY, settings.useFinancialYear.toString(), now),
            AppSettingEntity(KEY_INV_START_NUM, settings.startingNumber.toString(), now),
            AppSettingEntity(KEY_INV_PAY_TERMS, settings.defaultPaymentTerms, now),
            AppSettingEntity(KEY_INV_DEL_TERMS, settings.defaultDeliveryTerms, now),
            AppSettingEntity(KEY_INV_DECLARATIONS, settings.defaultDeclarations, now),
            AppSettingEntity(KEY_INV_DISCOUNT, settings.defaultDiscountPercent.toString(), now),
            AppSettingEntity(KEY_INV_POS_STATE, settings.defaultPlaceOfSupplyState, now),
            AppSettingEntity(KEY_INV_POS_CODE, settings.defaultPlaceOfSupplyCode, now)
        ).forEach { appSettingDao.set(it) }
    }

    /**
     * Computes the Indian Financial Year representation for a given epoch timestamp.
     * Indian FY starts on April 1 and ends on March 31.
     * E.g. Nov 2026 -> "26-27". Feb 2027 -> "26-27".
     */
    fun computeFinancialYearCode(timestamp: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) // 0-based: Jan=0, Mar=2, Apr=3
        val startYear = if (month >= Calendar.APRIL) year else year - 1
        val endYear = startYear + 1
        val startStr = (startYear % 100).toString().padStart(2, '0')
        val endStr = (endYear % 100).toString().padStart(2, '0')
        return "$startStr-$endStr"
    }

    /**
     * Resolves the sequence prefix string based on current settings and date.
     * e.g. "JPT/26-27" or "JPT"
     */
    fun resolveSequencePrefix(settings: InvoiceSettings, timestamp: Long = System.currentTimeMillis()): String {
        val prefix = settings.invoicePrefix.trim().ifBlank { "JPT" }
        return if (settings.useFinancialYear) {
            val fy = computeFinancialYearCode(timestamp)
            "$prefix/$fy"
        } else {
            prefix
        }
    }

    /**
     * Generates a safe, non-consuming preview of the next invoice number.
     */
    suspend fun peekNextInvoiceNumber(timestamp: Long = System.currentTimeMillis()): String = withContext(Dispatchers.IO) {
        val settings = getInvoiceSettings()
        val prefix = resolveSequencePrefix(settings, timestamp)
        val existingSeq = invoiceSequenceDao.getByPrefix(prefix)
        val nextNum = if (existingSeq != null) existingSeq.lastNumber + 1L else settings.startingNumber
        String.format(Locale.getDefault(), "%s/%04d", prefix, nextNum)
    }

    /**
     * Atomic Reservation: Must be called inside the final Room database transaction.
     * Increments and persists the sequence counter.
     * If the transaction rolls back, this increment rolls back automatically!
     */
    suspend fun reserveNextInvoiceNumberInTransaction(
        timestamp: Long = System.currentTimeMillis()
    ): String {
        val settings = getInvoiceSettings()
        val prefix = resolveSequencePrefix(settings, timestamp)
        val existingSeq = invoiceSequenceDao.getByPrefix(prefix)
        val nextNum = if (existingSeq != null) {
            existingSeq.lastNumber + 1L
        } else {
            settings.startingNumber
        }
        val now = System.currentTimeMillis()
        invoiceSequenceDao.insertOrUpdate(
            InvoiceSequenceEntity(
                prefix = prefix,
                lastNumber = nextNum,
                updatedAt = now
            )
        )
        return String.format(Locale.getDefault(), "%s/%04d", prefix, nextNum)
    }
}
