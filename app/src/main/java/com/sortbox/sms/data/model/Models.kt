package com.sortbox.sms.data.model

enum class SmsCategory(val displayName: String, val shortLabel: String) {
    PERSONAL("Personal", "Personal"),
    TRANSACTION("Transactions", "Finance"),
    OTP("OTPs", "OTP"),
    SHOPPING("Shopping & Deliveries", "Orders"),
    REMINDER("Reminders", "Bills & Travel"),
    PROMOTION("Promotions", "Promos"),
    SPAM("Spam", "Spam")
}

enum class DeliveryStatus(val label: String) {
    ORDER_PLACED("Ordered"),
    SHIPPED("Shipped"),
    OUT_FOR_DELIVERY("Out for delivery"),
    DELIVERED("Delivered"),
    DELAYED("Delayed"),
    RETURNED("Return / Exchange")
}

enum class TransactionType {
    DEBIT, CREDIT, REFUND, BILL_DUE, FAILED
}

enum class SpendBucket(val label: String) {
    FOOD("Food & Dining"),
    TRAVEL("Travel & Fuel"),
    SHOPPING("Shopping"),
    BILLS("Bills & Utilities"),
    TRANSFERS("Transfers & UPI"),
    GROCERIES("Groceries"),
    SUBSCRIPTIONS("Subscriptions"),
    INCOME("Income & Refunds"),
    OTHER("Other")
}

enum class ReminderType(val label: String) {
    BILL("Bill Due"),
    FLIGHT("Flight"),
    TRAIN("Train"),
    DELIVERY("Delivery"),
    APPOINTMENT("Appointment"),
    GENERAL("Reminder")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED Black")
}

data class ExtractedEntities(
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
    val urls: List<String> = emptyList(),
    val dltHeader: String? = null,
    val isPromotionalDltSuffix: Boolean = false
)

data class FeatureContribution(
    val feature: String,
    val weight: Double
)

data class ScamAssessment(
    val score: Int, // 0..100
    val isSuspicious: Boolean,
    val reasons: List<String> = emptyList()
)

data class AiClassification(
    val category: SmsCategory,
    val confidence: Float, // 0..1
    val probabilities: Map<SmsCategory, Float>,
    val entities: ExtractedEntities,
    val scam: ScamAssessment,
    val topReasons: List<String>,
    val usedUserOverride: Boolean = false,
    val modelTier: String = "Tier 1+2 Local Hybrid"
)

data class SenderFeedback(
    val senderKey: String,
    val preferredCategory: SmsCategory,
    val count: Int = 1
)

data class TokenFeedback(
    val token: String,
    val category: SmsCategory,
    val delta: Float
)

data class ThreadSummary(
    val threadKey: String,
    val sender: String,
    val displaySender: String,
    val lastMessage: String,
    val lastTimestamp: Long,
    val unreadCount: Int,
    val messageCount: Int,
    val category: SmsCategory,
    val lastConfidence: Float,
    val lastOtpCode: String?,
    val lastOtpTimestamp: Long?,
    val lastAmount: Double?,
    val lastCurrency: String,
    val lastTransactionType: TransactionType?,
    val lastReminderType: ReminderType?,
    val lastDueDate: String?,
    val lastDeliveryStatus: DeliveryStatus? = null,
    val lastTrackingRef: String? = null,
    val maxSpamScore: Int,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val userOverridden: Boolean = false
)

enum class TimeRangeFilter(val label: String, val shortLabel: String) {
    LAST_1_MONTH("Last 1 month", "1M"),
    THIS_MONTH("This month", "This Mo"),
    LAST_3_MONTHS("Last 3 months", "3M"),
    LAST_6_MONTHS("Last 6 months", "6M"),
    LAST_YEAR("Last 1 year", "1Y"),
    ALL_TIME("All time", "All");

    fun startTimestamp(nowMillis: Long = System.currentTimeMillis()): Long {
        if (this == ALL_TIME) return 0L
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when (this) {
            THIS_MONTH -> {
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
                cal.set(java.util.Calendar.MINUTE, 0)
                cal.set(java.util.Calendar.SECOND, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            LAST_1_MONTH -> nowMillis - 30L * 86_400_000L
            LAST_3_MONTHS -> nowMillis - 90L * 86_400_000L
            LAST_6_MONTHS -> nowMillis - 180L * 86_400_000L
            LAST_YEAR -> nowMillis - 365L * 86_400_000L
            ALL_TIME -> 0L
        }
    }
}

enum class TransactionTypeFilter(val label: String) {
    ALL("All"),
    DEBIT("Debits"),
    CREDIT("Credits"),
    REFUND("Refunds")
}

data class AccountBalance(
    val bank: String,
    val accountLast4: String?,
    val balance: Double,
    val currency: String = "INR",
    val timestamp: Long,
    val threadKey: String = ""
)

data class RecurringCharge(
    val merchant: String,
    val sender: String,
    val bucket: SpendBucket,
    val averageAmount: Double,
    val latestAmount: Double,
    val currency: String = "INR",
    val occurrences: Int,
    val avgIntervalDays: Int,
    val lastChargedAt: Long,
    val nextExpectedAt: Long,
    val priceChangePct: Double = 0.0,
    val threadKey: String = ""
)

data class FinanceSummary(
    val totalDebit: Double,
    val totalCredit: Double,
    val totalRefund: Double,
    val transactionCount: Int,
    val duplicatesMerged: Int = 0,
    val availableAccounts: List<String> = emptyList(),
    val byBucket: Map<SpendBucket, Double>,
    val topMerchants: List<Pair<String, Double>>,
    val recentTransactions: List<TransactionItem>,
    val latestBalances: List<AccountBalance> = emptyList(),
    val recurringCharges: List<RecurringCharge> = emptyList(),
    val currency: String = "INR"
)

data class TransactionItem(
    val messageId: Long,
    val threadKey: String = "",
    val sender: String,
    val merchant: String,
    val amount: Double,
    val currency: String,
    val type: TransactionType,
    val bucket: SpendBucket,
    val accountLast4: String?,
    val upiRef: String? = null,
    val timestamp: Long,
    val snippet: String
)

data class QueryAnswer(
    val headline: String,
    val detail: String,
    val matchedMessageIds: List<Long>,
    val highlightedValue: String? = null,
    val chips: List<String> = emptyList()
)

data class AutoCleanupRules(
    val deleteOtpAfterHours: Int = 24,
    val deletePromoAfterDays: Int = 30,
    val deleteSpamAfterDays: Int = 7,
    val enabled: Boolean = false
)
