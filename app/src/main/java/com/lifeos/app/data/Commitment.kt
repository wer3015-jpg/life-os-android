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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.UUID
import kotlinx.coroutines.flow.Flow

enum class CommitmentType { MONEY, APPOINTMENT, PROMISE, HOME }

@Entity(tableName = "commitments")
data class Commitment(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val type: String = CommitmentType.MONEY.name,
    val amount: Double? = null,
    val dueAt: Long? = null,
    val person: String? = null,
    val direction: String = "PAY",
    val repeat: String = "NONE",
    val isDone: Boolean = false,
    val isDeleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface CommitmentDao {
    @Query("SELECT * FROM commitments WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<Commitment>>

    @Insert
    suspend fun insert(commitment: Commitment)

    @Update
    suspend fun update(commitment: Commitment)
}

@Database(
    entities = [Commitment::class, OutboxOperation::class],
    version = 3,
    exportSchema = false
)
abstract class LifeOsDatabase : RoomDatabase() {
    abstract fun commitmentDao(): CommitmentDao
    abstract fun outboxDao(): OutboxDao

    companion object {
        @Volatile private var instance: LifeOsDatabase? = null

        fun get(context: Context): LifeOsDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LifeOsDatabase::class.java,
                    "lifeos.db"
                            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build().also { instance = it }
            }
    }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `outbox` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`entityId` TEXT NOT NULL, " +
                "`operation` TEXT NOT NULL, " +
                "`payload` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, " +
                "`attempts` INTEGER NOT NULL)"
        )
    }
}
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE commitments ADD COLUMN " +
                "`direction` TEXT NOT NULL DEFAULT 'PAY'"
        )
        db.execSQL(
            "ALTER TABLE commitments ADD COLUMN " +
                "`repeat` TEXT NOT NULL DEFAULT 'NONE'"
        )
    }
}
