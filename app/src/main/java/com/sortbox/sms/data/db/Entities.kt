package com.sortbox.sms.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sortbox.sms.data.model.DeliveryStatus
import com.sortbox.sms.data.model.ReminderType
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.SpendBucket
import com.sortbox.sms.data.model.TransactionType

@Entity(
    tableName = "sms_messages",
    indices = [
        Index(value = ["systemSmsId"], unique = false),
        Index(value = ["threadKey"]),
        Index(value = ["category"]),
        Index(value = ["timestamp"])
    ]
)
data class SmsMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val systemSmsId: Long? = null,
    val threadKey: String,
    val sender: String,
    val displaySender: String,
    val body: String,
    val timestamp: Long,
    val isOutgoing: Boolean = false,
    val isRead: Boolean = false,
    val isDemo: Boolean = false,
    val category: SmsCategory,
    val confidence: Float,
    val topReasonsJoined: String, // "||"-separated human-readable explanations
    val otpCode: String? = null,
    val amount: Double? = null,
    val currency: String = "INR",
    val transactionType: TransactionType? = null,
    val accountLast4: String? = null,
    val merchant: String? = null,
    val spendBucket: SpendBucket? = null,
    val upiRef: String? = null,
    val balance: Double? = null,
    val pnrOrRef: String? = null,
    val dueDateLabel: String? = null,
    val reminderType: ReminderType? = null,
    val deliveryStatus: DeliveryStatus? = null,
    val reminderDone: Boolean = false,
    val spamScore: Int = 0,
    val spamReasonsJoined: String = "",
    val userOverridden: Boolean = false
) {
    val topReasons: List<String>
        get() = topReasonsJoined.split("||").filter { it.isNotBlank() }

    val spamReasons: List<String>
        get() = spamReasonsJoined.split("||").filter { it.isNotBlank() }
}

@Entity(tableName = "sender_overrides")
data class SenderOverrideEntity(
    @PrimaryKey val senderKey: String,
    val category: SmsCategory,
    val count: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "token_feedback", primaryKeys = ["token", "category"])
data class TokenFeedbackEntity(
    val token: String,
    val category: SmsCategory,
    val delta: Float
)

@Entity(tableName = "thread_meta")
data class ThreadMetaEntity(
    @PrimaryKey val threadKey: String,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false
)
