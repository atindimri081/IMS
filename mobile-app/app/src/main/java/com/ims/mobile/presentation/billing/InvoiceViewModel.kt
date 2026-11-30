package com.ims.mobile.presentation.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ims.mobile.data.local.db.entity.CategoryEntity
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.local.db.entity.ItemEntity
import com.ims.mobile.data.local.db.entity.ParentCategoryEntity
import com.ims.mobile.data.local.db.model.BillWithCustomer
import com.ims.mobile.data.local.db.model.BusinessProfile
import com.ims.mobile.data.local.db.model.InvoiceDetails
import com.ims.mobile.data.local.db.model.InvoiceDraft
import com.ims.mobile.data.local.db.model.InvoiceItemDraft
import com.ims.mobile.data.local.db.model.ItemWithCategory
import com.ims.mobile.data.repository.BusinessProfileRepository
import com.ims.mobile.data.repository.CustomerRepository
import com.ims.mobile.data.repository.InventoryRepository
import com.ims.mobile.data.repository.InvoiceRepository
import com.ims.mobile.util.GstCalculationEngine
import com.ims.mobile.util.GstInvoiceCalculationResult
import com.ims.mobile.util.GstLineInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class InvoiceStatusFilter(val displayName: String) {
    ALL("All Invoices"),
    UNPAID("Unpaid"),
    PARTIAL("Partially Paid"),
    PAID("Paid"),
    CANCELLED("Cancelled")
}

sealed interface BillingSubScreen {
    data object InvoiceList : BillingSubScreen
    data object CreateInvoice : BillingSubScreen
    data class InvoiceDetailsView(val billId: Long) : BillingSubScreen
}

enum class InvoiceCreationStep(val stepNumber: Int, val title: String) {
    CUSTOMER(1, "Customer"),
    PRODUCTS(2, "Products"),
    QUANTITIES(3, "Quantities"),
    TAX_DISCOUNTS(4, "Taxes & Engine"),
    PAYMENT(5, "Payment"),
    REVIEW(6, "Review & Finalize")
}

data class InvoiceCreationDraftState(
    val currentStep: InvoiceCreationStep = InvoiceCreationStep.CUSTOMER,
    val invoiceNumber: String = "",
    val selectedCustomer: CustomerEntity? = null,
    val invoiceDate: Long = System.currentTimeMillis(),
    val dueDate: Long? = null,
    val placeOfSupplyState: String = "Uttar Pradesh",
    val placeOfSupplyCode: String = "09",
    val paymentTerms: String? = "Net 30",
    val deliveryTerms: String? = "Ex-Works Noida",
    val items: List<InvoiceItemDraft> = emptyList(),
    val discountPaise: Long = 0L,
    val immediatePaymentPaise: Long = 0L,
    val paymentMode: String = "CASH",
    val paymentReference: String? = null,
    val notes: String = ""
)

data class BillingUiState(
    val currentSubScreen: BillingSubScreen = BillingSubScreen.InvoiceList,
    val invoices: List<BillWithCustomer> = emptyList(),
    val filteredInvoices: List<BillWithCustomer> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val products: List<ItemEntity> = emptyList(),
    val itemsWithCategory: List<ItemWithCategory> = emptyList(),
    val parentCategories: List<ParentCategoryEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val businessProfile: BusinessProfile = BusinessProfile(),
    val statusFilter: InvoiceStatusFilter = InvoiceStatusFilter.ALL,
    val searchQuery: String = "",
    val creationDraft: InvoiceCreationDraftState = InvoiceCreationDraftState(),
    val liveGstCalculation: GstInvoiceCalculationResult? = null,
    val selectedInvoiceDetails: InvoiceDetails? = null,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class InvoiceViewModel @Inject constructor(
    private val invoiceRepository: InvoiceRepository,
    private val customerRepository: CustomerRepository,
    private val inventoryRepository: InventoryRepository,
    private val businessProfileRepository: BusinessProfileRepository
) : ViewModel() {

    private val _currentSubScreen = MutableStateFlow<BillingSubScreen>(BillingSubScreen.InvoiceList)
    private val _statusFilter = MutableStateFlow(InvoiceStatusFilter.ALL)
    private val _searchQuery = MutableStateFlow("")
    private val _creationDraft = MutableStateFlow(InvoiceCreationDraftState())
    private val _selectedInvoiceDetails = MutableStateFlow<InvoiceDetails?>(null)
    private val _isSubmitting = MutableStateFlow(false)
    private val _messages = MutableStateFlow<Pair<String?, String?>>(Pair(null, null))

    private val _baseData = combine(
        invoiceRepository.getAllInvoices(),
        customerRepository.getAllCustomers(),
        inventoryRepository.getAllActiveItems(),
        inventoryRepository.getAllItemsWithCategory(),
        inventoryRepository.getAllActiveParentCategories(),
        inventoryRepository.getAllActiveCategories(),
        businessProfileRepository.businessProfileFlow
    ) { args ->
        args
    }

    private val _filters = combine(
        _currentSubScreen,
        _statusFilter,
        _searchQuery
    ) { screen, filter, query ->
        Triple(screen, filter, query)
    }

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<BillingUiState> = combine(
        _baseData,
        _filters,
        _creationDraft,
        _selectedInvoiceDetails,
        _isSubmitting,
        _messages
    ) { args ->
        val rawData = args[0] as Array<*>
        val allInvoices = rawData[0] as List<BillWithCustomer>
        val allCustomers = rawData[1] as List<CustomerEntity>
        val allProducts = rawData[2] as List<ItemEntity>
        val itemsWithCat = rawData[3] as List<ItemWithCategory>
        val parentCats = rawData[4] as List<ParentCategoryEntity>
        val cats = rawData[5] as List<CategoryEntity>
        val bizProfile = rawData[6] as BusinessProfile

        val filterTriple = args[1] as Triple<*, *, *>
        val screen = filterTriple.first as BillingSubScreen
        val statusFilter = filterTriple.second as InvoiceStatusFilter
        val query = filterTriple.third as String

        val draft = args[2] as InvoiceCreationDraftState
        val details = args[3] as? InvoiceDetails
        val submitting = args[4] as Boolean

        val msgPair = args[5] as Pair<*, *>
        val errorMsg = msgPair.first as? String
        val successMsg = msgPair.second as? String
        val trimmedQuery = query.trim()

        val filtered = allInvoices.filter { inv ->
            val matchesStatus = when (statusFilter) {
                InvoiceStatusFilter.ALL -> true
                InvoiceStatusFilter.UNPAID -> inv.status == "ISSUED" || inv.status == "DRAFT"
                InvoiceStatusFilter.PARTIAL -> inv.status == "PARTIAL"
                InvoiceStatusFilter.PAID -> inv.status == "PAID"
                InvoiceStatusFilter.CANCELLED -> inv.status == "CANCELLED"
            }

            val matchesSearch = if (trimmedQuery.isEmpty()) {
                true
            } else {
                inv.invoiceNumber.contains(trimmedQuery, ignoreCase = true) ||
                        inv.customerName.contains(trimmedQuery, ignoreCase = true)
            }

            matchesStatus && matchesSearch
        }

        // Compute live GST calculation for creation draft
        val gstCalc = if (draft.items.isNotEmpty()) {
            val gstLines = draft.items.map { item ->
                GstCalculationEngine.ItemInput(
                    itemId = item.itemId,
                    itemName = item.itemName,
                    quantityMilli = item.quantityMilli,
                    unitPricePaise = item.unitPricePaise,
                    itemDiscountPaise = item.discountPaise,
                    gstRatePercent = item.gstRatePercent ?: 0.0,
                    hsnCode = item.hsnCode
                )
            }
            GstCalculationEngine.calculateInvoice(
                items = gstLines,
                invoiceDiscountPaise = draft.discountPaise,
                supplierStateCode = bizProfile.stateCode.ifBlank { "09" },
                placeOfSupplyCode = draft.placeOfSupplyCode.ifBlank { "09" }
            )
        } else null

        BillingUiState(
            currentSubScreen = screen,
            invoices = allInvoices,
            filteredInvoices = filtered,
            customers = allCustomers,
            products = allProducts,
            itemsWithCategory = itemsWithCat,
            parentCategories = parentCats,
            categories = cats,
            businessProfile = bizProfile,
            statusFilter = statusFilter,
            searchQuery = query,
            creationDraft = draft,
            liveGstCalculation = gstCalc,
            selectedInvoiceDetails = details,
            isSubmitting = submitting,
            errorMessage = errorMsg,
            successMessage = successMsg
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        BillingUiState()
    )

    fun navigateTo(screen: BillingSubScreen) {
        _currentSubScreen.value = screen
        _messages.value = Pair(null, null)
        if (screen is BillingSubScreen.CreateInvoice) {
            initNewDraft()
        } else if (screen is BillingSubScreen.InvoiceDetailsView) {
            loadInvoiceDetails(screen.billId)
        }
    }

    fun navigateBack() {
        _currentSubScreen.value = BillingSubScreen.InvoiceList
        _selectedInvoiceDetails.value = null
        _messages.value = Pair(null, null)
    }

    fun setStatusFilter(filter: InvoiceStatusFilter) {
        _statusFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun loadInvoiceDetails(billId: Long) {
        viewModelScope.launch {
            val details = invoiceRepository.getInvoiceDetails(billId)
            _selectedInvoiceDetails.value = details
        }
    }

    private fun initNewDraft() {
        viewModelScope.launch {
            val nextNumber = invoiceRepository.generateNextInvoiceNumber()
            val invSettings = businessProfileRepository.getInvoiceSettings()
            _creationDraft.value = InvoiceCreationDraftState(
                currentStep = InvoiceCreationStep.CUSTOMER,
                invoiceNumber = nextNumber,
                invoiceDate = System.currentTimeMillis(),
                placeOfSupplyState = invSettings.defaultPlaceOfSupplyState,
                placeOfSupplyCode = invSettings.defaultPlaceOfSupplyCode,
                paymentTerms = invSettings.defaultPaymentTerms,
                deliveryTerms = invSettings.defaultDeliveryTerms
            )
        }
    }

    fun setCreationStep(step: InvoiceCreationStep) {
        _creationDraft.update { it.copy(currentStep = step) }
    }

    fun nextCreationStep() {
        val current = _creationDraft.value.currentStep
        val next = when (current) {
            InvoiceCreationStep.CUSTOMER -> InvoiceCreationStep.PRODUCTS
            InvoiceCreationStep.PRODUCTS -> InvoiceCreationStep.QUANTITIES
            InvoiceCreationStep.QUANTITIES -> InvoiceCreationStep.TAX_DISCOUNTS
            InvoiceCreationStep.TAX_DISCOUNTS -> InvoiceCreationStep.PAYMENT
            InvoiceCreationStep.PAYMENT -> InvoiceCreationStep.REVIEW
            InvoiceCreationStep.REVIEW -> InvoiceCreationStep.REVIEW
        }
        _creationDraft.update { it.copy(currentStep = next) }
    }

    fun previousCreationStep() {
        val current = _creationDraft.value.currentStep
        val prev = when (current) {
            InvoiceCreationStep.CUSTOMER -> InvoiceCreationStep.CUSTOMER
            InvoiceCreationStep.PRODUCTS -> InvoiceCreationStep.CUSTOMER
            InvoiceCreationStep.QUANTITIES -> InvoiceCreationStep.PRODUCTS
            InvoiceCreationStep.TAX_DISCOUNTS -> InvoiceCreationStep.QUANTITIES
            InvoiceCreationStep.PAYMENT -> InvoiceCreationStep.TAX_DISCOUNTS
            InvoiceCreationStep.REVIEW -> InvoiceCreationStep.PAYMENT
        }
        _creationDraft.update { it.copy(currentStep = prev) }
    }

    fun selectDraftCustomer(customer: CustomerEntity) {
        val customerState = customer.state?.ifBlank { null } ?: "Uttar Pradesh"
        val customerStateCode = customer.stateCode?.ifBlank { null } ?: "09"
        _creationDraft.update {
            it.copy(
                selectedCustomer = customer,
                placeOfSupplyState = customerState,
                placeOfSupplyCode = customerStateCode
            )
        }
    }

    fun quickAddCustomer(
        name: String,
        phone: String?,
        gstin: String?,
        state: String?,
        stateCode: String?,
        address: String?,
        onComplete: (CustomerEntity) -> Unit
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = customerRepository.saveCustomer(
                name = name,
                phone = phone,
                gstin = gstin,
                state = state,
                stateCode = stateCode,
                address = address
            )
            result.fold(
                onSuccess = { customerId ->
                    _isSubmitting.value = false
                    val created = customerRepository.getCustomerById(customerId)
                    if (created != null) {
                        selectDraftCustomer(created)
                        onComplete(created)
                    }
                },
                onFailure = { err ->
                    _isSubmitting.value = false
                    _messages.value = Pair(err.message ?: "Failed to add customer", null)
                }
            )
        }
    }

    fun addDraftProduct(product: ItemWithCategory) {
        _creationDraft.update { draft ->
            val existingIdx = draft.items.indexOfFirst { it.itemId == product.id }
            if (existingIdx >= 0) {
                // If already added, increase quantity by 1 unit (1000 milli)
                val existing = draft.items[existingIdx]
                val newQty = existing.quantityMilli + 1000L
                val newTotal = (newQty * existing.unitPricePaise) / 1000L
                val updated = existing.copy(quantityMilli = newQty, lineTotalPaise = newTotal)
                val list = draft.items.toMutableList()
                list[existingIdx] = updated
                draft.copy(items = list)
            } else {
                val unitPrice = product.sellingPricePaise ?: 0L
                val initialQty = 1000L
                val lineTotal = (initialQty * unitPrice) / 1000L
                val newItem = InvoiceItemDraft(
                    itemId = product.id,
                    itemName = product.name,
                    unit = product.unit,
                    availableStockMilli = product.currentStockQty,
                    quantityMilli = initialQty,
                    unitPricePaise = unitPrice,
                    discountPaise = 0L,
                    hsnCode = product.hsnCode,
                    gstRatePercent = product.gstRatePercent ?: 18.0,
                    lineTotalPaise = lineTotal
                )
                draft.copy(items = draft.items + newItem)
            }
        }
    }

    fun updateDraftItemQuantity(itemId: Long, quantityMilli: Long) {
        if (quantityMilli <= 0L) {
            removeDraftItem(itemId)
            return
        }
        _creationDraft.update { draft ->
            val updated = draft.items.map { item ->
                if (item.itemId == itemId) {
                    val newTotal = (quantityMilli * item.unitPricePaise) / 1000L
                    item.copy(quantityMilli = quantityMilli, lineTotalPaise = newTotal)
                } else item
            }
            draft.copy(items = updated)
        }
    }

    fun updateDraftItemDiscount(itemId: Long, discountPaise: Long) {
        _creationDraft.update { draft ->
            val updated = draft.items.map { item ->
                if (item.itemId == itemId) {
                    item.copy(discountPaise = discountPaise.coerceAtLeast(0L))
                } else item
            }
            draft.copy(items = updated)
        }
    }

    fun removeDraftItem(itemId: Long) {
        _creationDraft.update { draft ->
            draft.copy(items = draft.items.filter { it.itemId != itemId })
        }
    }

    fun updatePlaceOfSupply(state: String, code: String) {
        _creationDraft.update {
            it.copy(placeOfSupplyState = state, placeOfSupplyCode = code)
        }
    }

    fun updateInvoiceDiscount(discountPaise: Long) {
        _creationDraft.update {
            it.copy(discountPaise = discountPaise.coerceAtLeast(0L))
        }
    }

    fun updatePaymentDetails(
        immediatePaymentPaise: Long,
        paymentMode: String,
        paymentReference: String?,
        paymentTerms: String?,
        deliveryTerms: String?,
        notes: String
    ) {
        _creationDraft.update {
            it.copy(
                immediatePaymentPaise = immediatePaymentPaise.coerceAtLeast(0L),
                paymentMode = paymentMode,
                paymentReference = paymentReference,
                paymentTerms = paymentTerms,
                deliveryTerms = deliveryTerms,
                notes = notes
            )
        }
    }

    fun finalizeCurrentInvoice(onSuccess: (Long) -> Unit) {
        val draft = _creationDraft.value
        val customer = draft.selectedCustomer
        if (customer == null) {
            _messages.value = Pair("Please select a customer for this invoice", null)
            return
        }
        if (draft.items.isEmpty()) {
            _messages.value = Pair("Please add at least one line item to the invoice", null)
            return
        }

        // Run validation
        val state = uiState.value
        val gstCalc = state.liveGstCalculation
        if (gstCalc == null) {
            _messages.value = Pair("Unable to compute invoice tax calculation", null)
            return
        }

        val fullDraft = InvoiceDraft(
            customerId = customer.id,
            invoiceNumber = draft.invoiceNumber,
            invoiceDate = draft.invoiceDate,
            dueDate = draft.dueDate,
            placeOfSupplyState = draft.placeOfSupplyState,
            placeOfSupplyCode = draft.placeOfSupplyCode,
            paymentTerms = draft.paymentTerms,
            deliveryTerms = draft.deliveryTerms,
            items = draft.items,
            subtotalPaise = gstCalc.subtotalPaise,
            discountPaise = gstCalc.totalDiscountPaise,
            taxPaise = gstCalc.totalTaxPaise,
            roundOffPaise = gstCalc.roundOffPaise,
            totalAmountPaise = gstCalc.grandTotalPaise,
            immediatePaymentPaise = draft.immediatePaymentPaise,
            paymentMode = draft.paymentMode,
            notes = draft.notes.ifBlank { null }
        )

        viewModelScope.launch {
            _isSubmitting.value = true
            _messages.value = Pair(null, null)

            val result = invoiceRepository.finalizeInvoice(fullDraft)
            result.fold(
                onSuccess = { billId ->
                    _isSubmitting.value = false
                    _messages.value = Pair(null, "Invoice #${draft.invoiceNumber} finalized successfully")
                    onSuccess(billId)
                },
                onFailure = { error ->
                    _isSubmitting.value = false
                    _messages.value = Pair(error.message ?: "Failed to finalize invoice", null)
                }
            )
        }
    }

    fun recordPayment(
        billId: Long,
        amountPaise: Long,
        paymentMode: String,
        referenceNumber: String?,
        notes: String?
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _messages.value = Pair(null, null)

            val result = invoiceRepository.recordInvoicePayment(
                billId = billId,
                amountPaise = amountPaise,
                paymentMode = paymentMode,
                referenceNumber = referenceNumber,
                notes = notes
            )

            result.fold(
                onSuccess = {
                    _isSubmitting.value = false
                    loadInvoiceDetails(billId)
                    _messages.value = Pair(null, "Payment recorded successfully")
                },
                onFailure = { error ->
                    _isSubmitting.value = false
                    _messages.value = Pair(error.message ?: "Failed to record payment", null)
                }
            )
        }
    }

    fun cancelInvoice(billId: Long, reason: String, refundCustomer: Boolean = false) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _messages.value = Pair(null, null)

            val result = invoiceRepository.cancelInvoice(billId, reason, refundCustomer)
            result.fold(
                onSuccess = {
                    _isSubmitting.value = false
                    loadInvoiceDetails(billId)
                    _messages.value = Pair(null, "Invoice cancelled and inventory restocked")
                },
                onFailure = { error ->
                    _isSubmitting.value = false
                    _messages.value = Pair(error.message ?: "Failed to cancel invoice", null)
                }
            )
        }
    }

    fun clearMessages() {
        _messages.value = Pair(null, null)
    }
}
