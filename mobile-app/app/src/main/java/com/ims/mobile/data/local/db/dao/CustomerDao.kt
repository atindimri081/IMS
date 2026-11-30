package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ims.mobile.data.local.db.entity.CustomerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(customer: CustomerEntity): Long

    @Update
    suspend fun update(customer: CustomerEntity)

    @Delete
    suspend fun delete(customer: CustomerEntity)

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getById(id: Long): CustomerEntity?

    @Query("SELECT * FROM customers WHERE id = :id")
    fun getByIdFlow(id: Long): Flow<CustomerEntity?>

    @Query("UPDATE customers SET notes = :notes, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateNotes(id: Long, notes: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE customers SET current_balance_paise = :balancePaise, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateBalance(id: Long, balancePaise: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE ASC")
    fun getAll(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE is_active = 1 ORDER BY name COLLATE NOCASE ASC")
    fun getAllActive(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE is_active = 0 ORDER BY name COLLATE NOCASE ASC")
    fun getAllInactive(): Flow<List<CustomerEntity>>

    @Query("""
        SELECT * FROM customers 
        WHERE (name LIKE '%' || :query || '%' OR (phone IS NOT NULL AND phone LIKE '%' || :query || '%'))
        ORDER BY name COLLATE NOCASE ASC
    """)
    fun search(query: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun getByName(name: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) AND id != :excludeId LIMIT 1")
    suspend fun getByNameExcludingId(name: String, excludeId: Long): CustomerEntity?

    @Query("SELECT * FROM customers WHERE phone = :phone AND phone IS NOT NULL AND phone != '' LIMIT 1")
    suspend fun getByPhone(phone: String): CustomerEntity?

    @Query("SELECT COUNT(*) FROM customers")
    suspend fun count(): Long

    @Query("SELECT COUNT(*) FROM customers WHERE is_active = 1")
    suspend fun countActive(): Long
}
