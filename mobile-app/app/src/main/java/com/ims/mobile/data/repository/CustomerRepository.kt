package com.ims.mobile.data.repository

import com.ims.mobile.data.local.db.dao.CustomerDao
import com.ims.mobile.data.local.db.entity.CustomerEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CustomerRepository @Inject constructor(
    private val customerDao: CustomerDao
) {
    private val submitMutex = Mutex()
    private var lastSubmitTime = 0L
    private var lastSubmittedSignature = ""

    fun getAllCustomers(): Flow<List<CustomerEntity>> = customerDao.getAll()

    fun getActiveCustomers(): Flow<List<CustomerEntity>> = customerDao.getAllActive()

    fun searchCustomers(query: String): Flow<List<CustomerEntity>> = customerDao.search(query.trim())

    suspend fun getCustomerById(id: Long): CustomerEntity? = withContext(Dispatchers.IO) {
        customerDao.getById(id)
    }

    fun getCustomerByIdFlow(id: Long): Flow<CustomerEntity?> = customerDao.getByIdFlow(id)

    suspend fun saveCustomer(
        id: Long = 0L,
        name: String,
        phone: String? = null,
        email: String? = null,
        address: String? = null,
        gstin: String? = null,
        state: String? = null,
        stateCode: String? = null,
        notes: String? = null,
        isActive: Boolean = true
    ): Result<Long> = withContext(Dispatchers.IO) {
        submitMutex.withLock {
            val trimmedName = name.trim()
            if (trimmedName.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Customer name is required"))
            }

            val cleanPhone = phone?.trim()?.ifBlank { null }
            val cleanEmail = email?.trim()?.ifBlank { null }
            val cleanAddress = address?.trim()?.ifBlank { null }
            val cleanNotes = notes?.trim()?.ifBlank { null }

            // Duplicate submission protection (prevent double-clicks within 1200ms)
            val signature = "$id:$trimmedName:$cleanPhone:$isActive"
            val now = System.currentTimeMillis()
            if (now - lastSubmitTime < 1200L && signature == lastSubmittedSignature) {
                return@withContext Result.failure(IllegalStateException("Duplicate submission detected. Please wait."))
            }

            // Check duplicate name
            if (id == 0L) {
                val existing = customerDao.getByName(trimmedName)
                if (existing != null) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Customer '$trimmedName' already exists")
                    )
                }

                val cleanGstin = gstin?.trim()?.uppercase()?.ifBlank { null }
                val cleanState = state?.trim()?.ifBlank { null }
                val cleanStateCode = stateCode?.trim()?.ifBlank { null }

                val newCustomer = CustomerEntity(
                    id = 0L,
                    name = trimmedName,
                    phone = cleanPhone,
                    email = cleanEmail,
                    address = cleanAddress,
                    gstin = cleanGstin,
                    state = cleanState,
                    stateCode = cleanStateCode,
                    notes = cleanNotes,
                    creditLimitPaise = 0L,
                    openingBalancePaise = 0L,
                    currentBalancePaise = 0L,
                    isActive = isActive,
                    createdAt = now,
                    updatedAt = now
                )
                val newId = customerDao.insert(newCustomer)
                lastSubmitTime = now
                lastSubmittedSignature = signature
                Result.success(newId)
            } else {
                val existing = customerDao.getById(id)
                    ?: return@withContext Result.failure(IllegalArgumentException("Customer #$id not found"))

                val duplicate = customerDao.getByNameExcludingId(trimmedName, id)
                if (duplicate != null) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Another customer named '$trimmedName' already exists")
                    )
                }

                val cleanGstin = gstin?.trim()?.uppercase()?.ifBlank { null } ?: existing.gstin
                val cleanState = state?.trim()?.ifBlank { null } ?: existing.state
                val cleanStateCode = stateCode?.trim()?.ifBlank { null } ?: existing.stateCode

                val updatedCustomer = existing.copy(
                    name = trimmedName,
                    phone = cleanPhone,
                    email = cleanEmail,
                    address = cleanAddress,
                    gstin = cleanGstin,
                    state = cleanState,
                    stateCode = cleanStateCode,
                    notes = cleanNotes,
                    isActive = isActive,
                    updatedAt = now
                )
                customerDao.update(updatedCustomer)
                lastSubmitTime = now
                lastSubmittedSignature = signature
                Result.success(id)
            }
        }
    }

    suspend fun toggleCustomerActive(id: Long): Result<Boolean> = withContext(Dispatchers.IO) {
        val existing = customerDao.getById(id)
            ?: return@withContext Result.failure(IllegalArgumentException("Customer #$id not found"))

        val newStatus = !existing.isActive
        val updated = existing.copy(
            isActive = newStatus,
            updatedAt = System.currentTimeMillis()
        )
        customerDao.update(updated)
        Result.success(newStatus)
    }

    suspend fun updateCustomerNotes(id: Long, notes: String?): Result<Unit> = withContext(Dispatchers.IO) {
        val existing = customerDao.getById(id)
            ?: return@withContext Result.failure(IllegalArgumentException("Customer #$id not found"))

        val cleanNotes = notes?.trim()?.ifBlank { null }
        val now = System.currentTimeMillis()
        customerDao.updateNotes(id, cleanNotes, now)
        Result.success(Unit)
    }

    suspend fun getCustomerCount(): Long = withContext(Dispatchers.IO) {
        customerDao.count()
    }

    suspend fun getActiveCustomerCount(): Long = withContext(Dispatchers.IO) {
        customerDao.countActive()
    }
}
