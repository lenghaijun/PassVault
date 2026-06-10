package com.passvault.app.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.passvault.app.data.local.db.entity.PasswordEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PasswordEntryDao {

    @Query("SELECT * FROM password_entries ORDER BY updated_at DESC")
    fun getAll(): Flow<List<PasswordEntryEntity>>

    @Query("SELECT * FROM password_entries WHERE id = :id")
    suspend fun getById(id: String): PasswordEntryEntity?

    @Query("""
        SELECT * FROM password_entries 
        WHERE title LIKE '%' || :query || '%' 
           OR username LIKE '%' || :query || '%' 
           OR url LIKE '%' || :query || '%'
        ORDER BY updated_at DESC
    """)
    fun search(query: String): Flow<List<PasswordEntryEntity>>

    @Query("SELECT * FROM password_entries WHERE category_id = :categoryId ORDER BY updated_at DESC")
    fun getByCategory(categoryId: String): Flow<List<PasswordEntryEntity>>

    @Query("SELECT * FROM password_entries WHERE favorite = 1 ORDER BY updated_at DESC")
    fun getFavorites(): Flow<List<PasswordEntryEntity>>

    @Query("SELECT * FROM password_entries")
    suspend fun getAllList(): List<PasswordEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: PasswordEntryEntity)

    @Update
    suspend fun update(entry: PasswordEntryEntity)

    @Delete
    suspend fun delete(entry: PasswordEntryEntity)

    @Query("DELETE FROM password_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM password_entries")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM password_entries")
    suspend fun count(): Int
}
