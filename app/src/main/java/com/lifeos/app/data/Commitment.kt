package com.lifeos.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.util.UUID

enum class CommitmentType { MONEY, APPOINTMENT, PROMISE, HOME }

@Entity(tableName = "commitments")
data class Commitment(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val type: String = CommitmentType.MONEY.name,
    val amount: Double? = null,
    val dueAt: Long? = null,
    val person: String? = null,
    val isDone: Boolean = false,
    val isDeleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface CommitmentDao {
    @Query("SELECT * FROM commitments WHERE isDeleted = 0 ORDER BY isDone ASC, dueAt IS NULL ASC, dueAt ASC, createdAt DESC")
    fun observeAll(): Flow<List<Commitment>>

    @Insert
    suspend fun insert(commitment: Commitment)

    @Update
    suspend fun update(commitment: Commitment)
}

@Database(entities = [Commitment::class], version = 1, exportSchema = false)
abstract class LifeOsDatabase : RoomDatabase() {
    abstract fun commitmentDao(): CommitmentDao

    companion object {
        @Volatile private var instance: LifeOsDatabase? = null

        fun get(context: Context): LifeOsDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LifeOsDatabase::class.java,
                    "lifeos.db"
                ).build().also { instance = it }
            }
    }
}
