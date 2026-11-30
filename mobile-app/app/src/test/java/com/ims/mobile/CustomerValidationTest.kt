package com.ims.mobile

import com.ims.mobile.data.local.db.dao.CustomerDao
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.repository.CustomerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeCustomerDao : CustomerDao {
    val customers = mutableListOf<CustomerEntity>()
    private var nextId = 1L

    override suspend fun insert(customer: CustomerEntity): Long {
        val id = if (customer.id == 0L) nextId++ else customer.id
        val entity = customer.copy(id = id)
        customers.add(entity)
        return id
    }

    override suspend fun update(customer: CustomerEntity) {
        val index = customers.indexOfFirst { it.id == customer.id }
        if (index != -1) {
            customers[index] = customer
        }
    }

    override suspend fun delete(customer: CustomerEntity) {
        customers.removeAll { it.id == customer.id }
    }

    override suspend fun getById(id: Long): CustomerEntity? {
        return customers.firstOrNull { it.id == id }
    }

    override fun getByIdFlow(id: Long): Flow<CustomerEntity?> = flowOf(customers.firstOrNull { it.id == id })

    override suspend fun updateNotes(id: Long, notes: String?, updatedAt: Long) {
        val index = customers.indexOfFirst { it.id == id }
        if (index != -1) {
            customers[index] = customers[index].copy(notes = notes, updatedAt = updatedAt)
        }
    }

    override suspend fun updateBalance(id: Long, balancePaise: Long, updatedAt: Long) {
        val index = customers.indexOfFirst { it.id == id }
        if (index != -1) {
            customers[index] = customers[index].copy(currentBalancePaise = balancePaise, updatedAt = updatedAt)
        }
    }

    override fun getAll(): Flow<List<CustomerEntity>> = flowOf(customers.sortedBy { it.name.lowercase() })

    override fun getAllActive(): Flow<List<CustomerEntity>> = flowOf(customers.filter { it.isActive }.sortedBy { it.name.lowercase() })

    override fun getAllInactive(): Flow<List<CustomerEntity>> = flowOf(customers.filter { !it.isActive }.sortedBy { it.name.lowercase() })

    override fun search(query: String): Flow<List<CustomerEntity>> {
        val q = query.lowercase()
        return flowOf(customers.filter {
            it.name.lowercase().contains(q) || (it.phone != null && it.phone.contains(q))
        }.sortedBy { it.name.lowercase() })
    }

    override suspend fun getByName(name: String): CustomerEntity? {
        val trimmed = name.trim().lowercase()
        return customers.firstOrNull { it.name.trim().lowercase() == trimmed }
    }

    override suspend fun getByNameExcludingId(name: String, excludeId: Long): CustomerEntity? {
        val trimmed = name.trim().lowercase()
        return customers.firstOrNull { it.id != excludeId && it.name.trim().lowercase() == trimmed }
    }

    override suspend fun getByPhone(phone: String): CustomerEntity? {
        return customers.firstOrNull { it.phone == phone }
    }

    override suspend fun count(): Long = customers.size.toLong()

    override suspend fun countActive(): Long = customers.count { it.isActive }.toLong()
}

class CustomerValidationTest {

    private lateinit var fakeDao: FakeCustomerDao
    private lateinit var customerRepository: CustomerRepository

    @Before
    fun setup() {
        fakeDao = FakeCustomerDao()
        customerRepository = CustomerRepository(fakeDao)
    }

    @Test
    fun `saveCustomer fails when name is empty or blank`() = runBlocking {
        val resultEmpty = customerRepository.saveCustomer(
            id = 0L,
            name = "",
            phone = "9876543210"
        )
        assertTrue(resultEmpty.isFailure)
        assertEquals("Customer name is required", resultEmpty.exceptionOrNull()?.message)

        val resultBlank = customerRepository.saveCustomer(
            id = 0L,
            name = "    ",
            phone = "9876543210"
        )
        assertTrue(resultBlank.isFailure)
        assertEquals("Customer name is required", resultBlank.exceptionOrNull()?.message)
    }

    @Test
    fun `saveCustomer trims customer name and optional fields`() = runBlocking {
        val result = customerRepository.saveCustomer(
            id = 0L,
            name = "   Apex Tooling Ltd   ",
            phone = "  9876543210  ",
            address = "   Plot 42, GIDC   ",
            notes = "   High volume mold customer   "
        )

        assertTrue(result.isSuccess)
        val createdId = result.getOrNull()!!
        val customer = fakeDao.getById(createdId)

        assertNotNull(customer)
        assertEquals("Apex Tooling Ltd", customer?.name)
        assertEquals("9876543210", customer?.phone)
        assertEquals("Plot 42, GIDC", customer?.address)
        assertEquals("High volume mold customer", customer?.notes)
    }

    @Test
    fun `saveCustomer converts blank optional fields to null`() = runBlocking {
        val result = customerRepository.saveCustomer(
            id = 0L,
            name = "Omega Dies",
            phone = "   ",
            address = "",
            notes = "   "
        )

        assertTrue(result.isSuccess)
        val customer = fakeDao.getById(result.getOrNull()!!)

        assertNotNull(customer)
        assertNull(customer?.phone)
        assertNull(customer?.address)
        assertNull(customer?.notes)
    }

    @Test
    fun `saveCustomer rejects duplicate customer name on create case-insensitively`() = runBlocking {
        // Pre-insert existing customer
        fakeDao.insert(CustomerEntity(name = "Apex Tooling Ltd", phone = "9876543210", isActive = true))

        // Attempt to insert with different case and whitespace
        val result = customerRepository.saveCustomer(
            id = 0L,
            name = "  apex tooling ltd  ",
            phone = "9999999999"
        )

        assertTrue(result.isFailure)
        assertEquals("Customer 'apex tooling ltd' already exists", result.exceptionOrNull()?.message)
    }

    @Test
    fun `saveCustomer rejects duplicate customer name on update when another customer has same name`() = runBlocking {
        val id1 = fakeDao.insert(CustomerEntity(name = "Apex Tooling Ltd", isActive = true))
        val id2 = fakeDao.insert(CustomerEntity(name = "Omega Dies", isActive = true))

        // Try to rename Omega Dies to Apex Tooling Ltd
        val result = customerRepository.saveCustomer(
            id = id2,
            name = "Apex Tooling Ltd",
            phone = "9123456789"
        )

        assertTrue(result.isFailure)
        assertEquals("Another customer named 'Apex Tooling Ltd' already exists", result.exceptionOrNull()?.message)
    }

    @Test
    fun `saveCustomer allows updating customer while keeping existing name`() = runBlocking {
        val id = fakeDao.insert(CustomerEntity(name = "Apex Tooling Ltd", phone = "9876543210", isActive = true))

        // Update phone and address, keeping same name
        val result = customerRepository.saveCustomer(
            id = id,
            name = "Apex Tooling Ltd",
            phone = "9876543211",
            address = "Updated address"
        )

        assertTrue(result.isSuccess)
        val updated = fakeDao.getById(id)
        assertNotNull(updated)
        assertEquals("9876543211", updated?.phone)
        assertEquals("Updated address", updated?.address)
    }

    @Test
    fun `toggleCustomerActive flips active status correctly`() = runBlocking {
        val id = fakeDao.insert(CustomerEntity(name = "Precision Tooling", isActive = true))

        // First toggle: true -> false
        val toggleResult1 = customerRepository.toggleCustomerActive(id)
        assertTrue(toggleResult1.isSuccess)
        assertFalse(toggleResult1.getOrNull()!!)
        assertFalse(fakeDao.getById(id)!!.isActive)

        // Second toggle: false -> true
        val toggleResult2 = customerRepository.toggleCustomerActive(id)
        assertTrue(toggleResult2.isSuccess)
        assertTrue(toggleResult2.getOrNull()!!)
        assertTrue(fakeDao.getById(id)!!.isActive)
    }

    @Test
    fun `toggleCustomerActive fails when customer not found`() = runBlocking {
        val result = customerRepository.toggleCustomerActive(999L)
        assertTrue(result.isFailure)
        assertEquals("Customer #999 not found", result.exceptionOrNull()?.message)
    }

    @Test
    fun `customer search filters by name or phone`() = runBlocking {
        fakeDao.insert(CustomerEntity(name = "Apex Tooling Ltd", phone = "9876543210"))
        fakeDao.insert(CustomerEntity(name = "Omega Dies & Molds", phone = "9123456780"))
        fakeDao.insert(CustomerEntity(name = "Precision Mold Works", phone = "8888899999"))
        fakeDao.insert(CustomerEntity(name = "Apex Casting Co", phone = null))

        // Search by name "apex"
        val apexResults = customerRepository.searchCustomers("apex").first()
        assertEquals(2, apexResults.size)
        assertTrue(apexResults.any { it.name == "Apex Tooling Ltd" })
        assertTrue(apexResults.any { it.name == "Apex Casting Co" })

        // Search by phone "9123"
        val phoneResults = customerRepository.searchCustomers("9123").first()
        assertEquals(1, phoneResults.size)
        assertEquals("Omega Dies & Molds", phoneResults.first().name)
    }

    @Test
    fun `updateCustomerNotes updates notes and timestamps successfully`() = runBlocking {
        val id = fakeDao.insert(CustomerEntity(name = "Kavita Industries", notes = "Initial note"))

        val result = customerRepository.updateCustomerNotes(id, "Updated preferences: Ship by blue dart")
        assertTrue(result.isSuccess)

        val updated = fakeDao.getById(id)
        assertNotNull(updated)
        assertEquals("Updated preferences: Ship by blue dart", updated?.notes)
    }

    @Test
    fun `updateCustomerNotes trims whitespace and converts blank notes to null`() = runBlocking {
        val id = fakeDao.insert(CustomerEntity(name = "Kavita Industries", notes = "Existing note"))

        val result = customerRepository.updateCustomerNotes(id, "     ")
        assertTrue(result.isSuccess)

        val updated = fakeDao.getById(id)
        assertNotNull(updated)
        assertNull(updated?.notes)
    }

    @Test
    fun `updateCustomerNotes fails when customer not found`() = runBlocking {
        val result = customerRepository.updateCustomerNotes(888L, "Any note")
        assertTrue(result.isFailure)
        assertEquals("Customer #888 not found", result.exceptionOrNull()?.message)
    }

    @Test
    fun `getCustomerByIdFlow emits customer correctly`() = runBlocking {
        val id = fakeDao.insert(CustomerEntity(name = "Precision Mold Works", phone = "9988776655"))

        val flowCustomer = customerRepository.getCustomerByIdFlow(id).first()
        assertNotNull(flowCustomer)
        assertEquals("Precision Mold Works", flowCustomer?.name)
        assertEquals("9988776655", flowCustomer?.phone)
    }

    @Test
    fun `saveCustomer preserves existing notes when updating other profile fields`() = runBlocking {
        val id = fakeDao.insert(
            CustomerEntity(
                name = "Zenith Die Makers",
                phone = "9112233445",
                notes = "Special mold steel requirement"
            )
        )

        // User updates phone only; existing notes passed along
        val existing = fakeDao.getById(id)!!
        val result = customerRepository.saveCustomer(
            id = id,
            name = existing.name,
            phone = "9998887776",
            address = "New Industrial Area",
            notes = existing.notes,
            isActive = existing.isActive
        )

        assertTrue(result.isSuccess)
        val updated = fakeDao.getById(id)
        assertNotNull(updated)
        assertEquals("9998887776", updated?.phone)
        assertEquals("New Industrial Area", updated?.address)
        assertEquals("Special mold steel requirement", updated?.notes)
    }
}
