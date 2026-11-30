package com.ims.mobile.presentation.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ims.mobile.data.local.db.model.BusinessProfile
import com.ims.mobile.data.local.db.model.InvoiceSettings
import com.ims.mobile.data.repository.BusinessProfileRepository
import com.ims.mobile.util.GstValidationUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BusinessProfileViewModel @Inject constructor(
    private val repository: BusinessProfileRepository
) : ViewModel() {

    val businessProfile: StateFlow<BusinessProfile> = repository.businessProfileFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            BusinessProfile()
        )

    val invoiceSettings: StateFlow<InvoiceSettings> = repository.invoiceSettingsFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            InvoiceSettings()
        )

    private val _nextInvoiceNumberPreview = MutableStateFlow("JPT/26-27/0001")
    val nextInvoiceNumberPreview: StateFlow<String> = _nextInvoiceNumberPreview.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _saveSuccess = MutableStateFlow(false)
    val saveSuccess: StateFlow<Boolean> = _saveSuccess.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        refreshPreview()
    }

    fun refreshPreview() {
        viewModelScope.launch {
            val preview = repository.peekNextInvoiceNumber()
            _nextInvoiceNumberPreview.value = preview
        }
    }

    fun saveBusinessProfile(profile: BusinessProfile, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            _errorMessage.value = null
            _saveSuccess.value = false

            // Validate GSTIN if non-blank
            if (profile.gstin.isNotBlank()) {
                if (!GstValidationUtils.isValidGstin(profile.gstin)) {
                    _isSaving.value = false
                    _errorMessage.value = "Invalid 15-character GSTIN format"
                    return@launch
                }
                if (profile.stateCode.isNotBlank() && !GstValidationUtils.isStateMatchingGstin(profile.gstin, profile.stateCode)) {
                    _isSaving.value = false
                    _errorMessage.value = "GSTIN state prefix does not match selected state (${profile.stateCode})"
                    return@launch
                }
            }

            try {
                repository.saveBusinessProfile(profile)
                _isSaving.value = false
                _saveSuccess.value = true
                refreshPreview()
                onSuccess()
            } catch (err: Exception) {
                _isSaving.value = false
                _errorMessage.value = err.message ?: "Failed to save business profile"
            }
        }
    }

    fun saveInvoiceSettings(settings: InvoiceSettings, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            _errorMessage.value = null
            _saveSuccess.value = false

            try {
                repository.saveInvoiceSettings(settings)
                _isSaving.value = false
                _saveSuccess.value = true
                refreshPreview()
                onSuccess()
            } catch (err: Exception) {
                _isSaving.value = false
                _errorMessage.value = err.message ?: "Failed to save invoice settings"
            }
        }
    }

    fun clearMessages() {
        _saveSuccess.value = false
        _errorMessage.value = null
    }
}
