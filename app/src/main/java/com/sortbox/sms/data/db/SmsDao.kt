package com.sortbox.sms.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.TypeConverter
import com.sortbox.sms.data.model.DeliveryStatus
import com.sortbox.sms.data.model.ReminderType
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.SpendBucket
import com.sortbox.sms.data.model.TransactionType
import kotlinx.coroutines.flow.Flow

class SortboxConverters {
    @TypeConverter fun toCategory(v: String): SmsCategory = runCatching { SmsCategory.valueOf(v) }.getOrDefault(SmsCategory.PERSONAL)
    @TypeConverter fun fromCategory(v: SmsCategory): String = v.name

    @TypeConverter fun toTxType(v: String?): TransactionType? = v?.let { runCatching { TransactionType.valueOf(it) }.getOrNull() }
    @TypeConverter fun fromTxType(v: TransactionType?): String? = v?.name

    @TypeConverter fun toBucket(v: String?): SpendBucket? = v?.let { runCatching { SpendBucket.valueOf(it) }.getOrNull() }
    @TypeConverter fun fromBucket(v: SpendBucket?): String? = v?.name

    @TypeConverter fun toReminderType(v: String?): ReminderType? = v?.let { runCatching { ReminderType.valueOf(it) }.getOrNull() }
    @TypeConverter fun fromReminderType(v: ReminderType?): String? = v?.name

    @TypeConverter fun toDeliveryStatus(v: String?): DeliveryStatus? = v?.let { runCatching { DeliveryStatus.valueOf(it) }.getOrNull() }
    @TypeConverter fun fromDeliveryStatus(v: DeliveryStatus?): String? = v?.name
}

@Dao
interface SmsDao {
    @Query("SELECT * FROM sms_messages ORDER BY timestamp DESC")
    fun observeAllMessages(): Flow<List<SmsMessageEntity>>

    @Query("SELECT * FROM sms_messages ORDER BY timestamp DESC")
    suspend fun getAllMessages(): List<SmsMessageEntity>

    @Query("SELECT * FROM sms_messages WHERE threadKey = :threadKey ORDER BY timestamp ASC")
    fun observeThreadMessages(threadKey: String): Flow<List<SmsMessageEntity>>

    @Query("SELECT * FROM thread_meta")
    fun observeThreadMeta(): Flow<List<ThreadMetaEntity>>

    @Query("SELECT * FROM sender_overrides")
    suspend fun getSenderOverrides(): List<SenderOverrideEntity>

    @Query("SELECT * FROM token_feedback")
    suspend fun getTokenFeedback(): List<TokenFeedbackEntity>

    @Query("SELECT COUNT(*) FROM sms_messages")
    suspend fun countMessages(): Int

    @Query("SELECT COUNT(*) FROM sms_messages WHERE isDemo = 1")
    suspend fun countDemoMessages(): Int

    @Query("SELECT systemSmsId FROM sms_messages WHERE systemSmsId IS NOT NULL")
    suspend fun getSyncedSystemIds(): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(msg: SmsMessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(msgs: List<SmsMessageEntity>)

    @Query("UPDATE sms_messages SET isRead = 1 WHERE threadKey = :threadKey")
    suspend fun markThreadRead(threadKey: String)

    @Query("UPDATE sms_messages SET isRead = 1 WHERE category = :category")
    suspend fun markCategoryRead(category: SmsCategory)

    @Query("UPDATE sms_messages SET category = :category, userOverridden = 1, confidence = 0.99 WHERE id = :messageId")
    suspend fun overrideMessageCategory(messageId: Long, category: SmsCategory)

    @Query("UPDATE sms_messages SET category = :category, userOverridden = 1, confidence = 0.96 WHERE threadKey = :threadKey")
    suspend fun overrideThreadCategory(threadKey: String, category: SmsCategory)

    @Query("UPDATE sms_messages SET reminderDone = :done WHERE id = :messageId")
    suspend fun setReminderDone(messageId: Long, done: Boolean)

    @Query("DELETE FROM sms_messages WHERE id = :id")
    suspend fun deleteMessageById(id: Long)

    @Query("DELETE FROM sms_messages WHERE threadKey = :threadKey")
    suspend fun deleteThread(threadKey: String)

    @Query("DELETE FROM sms_messages WHERE isDemo = 1")
    suspend fun deleteDemoMessages()

    @Query("""
        DELETE FROM sms_messages
        WHERE systemSmsId IS NOT NULL
        AND id NOT IN (
            SELECT MIN(id) FROM sms_messages
            WHERE systemSmsId IS NOT NULL
            GROUP BY systemSmsId
        )
    """)
    suspend fun deleteDuplicateSystemSmsRows(): Int

    @Query("DELETE FROM sms_messages WHERE otpCode IS NOT NULL AND timestamp < :cutoff")
    suspend fun deleteOldOtps(cutoff: Long): Int

    @Query("DELETE FROM sms_messages WHERE category = 'PROMOTION' AND timestamp < :cutoff")
    suspend fun deleteOldPromotions(cutoff: Long): Int

    @Query("DELETE FROM sms_messages WHERE category = 'SPAM' AND timestamp < :cutoff")
    suspend fun deleteOldSpam(cutoff: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSenderOverride(entity: SenderOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTokenFeedback(entity: TokenFeedbackEntity)

    @Query("SELECT * FROM token_feedback WHERE token = :token AND category = :category LIMIT 1")
    suspend fun getTokenFeedbackItem(token: String, category: SmsCategory): TokenFeedbackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThreadMeta(meta: ThreadMetaEntity)

    @Query("SELECT * FROM thread_meta")
    suspend fun getAllThreadMeta(): List<ThreadMetaEntity>

    @Query("SELECT systemSmsId FROM sms_messages WHERE threadKey = :threadKey AND systemSmsId IS NOT NULL")
    suspend fun getThreadSystemIds(threadKey: String): List<Long>

    @Query("SELECT systemSmsId FROM sms_messages WHERE id = :id LIMIT 1")
    suspend fun getMessageSystemId(id: Long): Long?

    @Query("SELECT systemSmsId FROM sms_messages WHERE otpCode IS NOT NULL AND timestamp < :cutoff AND systemSmsId IS NOT NULL")
    suspend fun getOldOtpSystemIds(cutoff: Long): List<Long>

    @Query("SELECT systemSmsId FROM sms_messages WHERE category = 'PROMOTION' AND timestamp < :cutoff AND systemSmsId IS NOT NULL")
    suspend fun getOldPromoSystemIds(cutoff: Long): List<Long>

    @Query("SELECT systemSmsId FROM sms_messages WHERE category = 'SPAM' AND timestamp < :cutoff AND systemSmsId IS NOT NULL")
    suspend fun getOldSpamSystemIds(cutoff: Long): List<Long>

    @Query("SELECT * FROM sms_messages WHERE id = :id LIMIT 1")
    suspend fun getMessageById(id: Long): SmsMessageEntity?

    @Query("DELETE FROM sender_overrides")
    suspend fun clearSenderOverrides()

    @Query("DELETE FROM token_feedback")
    suspend fun clearTokenFeedback()
}
