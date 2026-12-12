package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "local_study_decks")
data class LocalStudyDeckEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val subject: String,
    val extractionMode: String,
    val sourceType: String,
    val difficulty: String,
    val modulesJson: String,
    val totalQuestions: Int,
    val bestScore: Int,
    val timesPlayed: Int,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "local_quiz_logs")
data class LocalQuizLogEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val deckId: String,
    val deckTitle: String,
    val moduleTitle: String,
    val subject: String,
    val correctCount: Int,
    val totalCount: Int,
    val xpEarned: Int,
    val maxCombo: Int,
    val completedDate: String,
    val createdAtMillis: Long
)

@Dao
interface LocalStudyDao {
    @Query("SELECT * FROM local_study_decks WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeDecks(userId: String): Flow<List<LocalStudyDeckEntity>>

    @Query("SELECT COUNT(*) FROM local_study_decks WHERE userId = :userId")
    suspend fun countDecks(userId: String): Int

    @Query("SELECT * FROM local_study_decks WHERE userId = :userId AND id = :deckId LIMIT 1")
    suspend fun getDeck(userId: String, deckId: String): LocalStudyDeckEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeck(deck: LocalStudyDeckEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDecks(decks: List<LocalStudyDeckEntity>)

    @Query("DELETE FROM local_study_decks WHERE userId = :userId AND id = :deckId")
    suspend fun deleteDeck(userId: String, deckId: String)

    @Query("SELECT * FROM local_quiz_logs WHERE userId = :userId ORDER BY createdAtMillis DESC LIMIT 50")
    fun observeQuizLogs(userId: String): Flow<List<LocalQuizLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuizLog(log: LocalQuizLogEntity)
}

@Database(
    entities = [LocalStudyDeckEntity::class, LocalQuizLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class LocalStudyDatabase : RoomDatabase() {
    abstract fun localStudyDao(): LocalStudyDao

    companion object {
        @Volatile
        private var instance: LocalStudyDatabase? = null

        fun getInstance(context: Context): LocalStudyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalStudyDatabase::class.java,
                    "streakstudy_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
