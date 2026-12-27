package com.lifeos.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "outbox")
data class OutboxOperation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityId: String,
    val operation: String,
    val payload: String,
    val createdAt: Long = System.currentTimeMillis(),
    val attempts: Int = 0
)

@Dao
interface OutboxDao {
    @Insert
    suspend fun insert(operation: OutboxOperation)

    @Query("SELECT * FROM outbox ORDER BY id ASC")
    suspend fun getAll(): List<OutboxOperation>

    @Query("SELECT COUNT(*) FROM outbox")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM outbox WHERE id = :id")
    suspend fun deleteById(id: Long)
}
