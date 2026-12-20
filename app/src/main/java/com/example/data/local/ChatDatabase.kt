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
import com.example.data.model.ChatMessage
import com.example.data.model.MessageRole

@Entity(tableName = "chat_messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val role: String,
    val text: String,
    val timestampMillis: Long,
)

fun MessageEntity.toDomain(): ChatMessage = ChatMessage(
    id = id,
    role = if (role == MessageRole.USER.name) MessageRole.USER else MessageRole.ASSISTANT,
    text = text,
    timestampMillis = timestampMillis,
    isStreaming = false,
)

@Dao
interface MessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestampMillis ASC, id ASC")
    suspend fun getAllMessages(): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(entity: MessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAllMessages()
}

@Database(
    entities = [MessageEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class RudraDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao

    companion object {
        @Volatile
        private var INSTANCE: RudraDatabase? = null

        fun getInstance(context: Context): RudraDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RudraDatabase::class.java,
                    "rudra_ai_chat.db",
                ).build().also { INSTANCE = it }
            }
    }
}
