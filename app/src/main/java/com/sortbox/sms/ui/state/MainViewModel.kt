package com.sortbox.sms.ui.state

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sortbox.sms.SortboxApp
import com.sortbox.sms.ai.ExtractiveLocalSummarizer
import com.sortbox.sms.ai.FinanceAnalytics
import com.sortbox.sms.ai.LocalQueryEngine
import com.sortbox.sms.ai.ShipmentGroup
import com.sortbox.sms.ai.ShipmentGrouper
import com.sortbox.sms.ai.TransactionDeduplicator
import com.sortbox.sms.data.db.SenderOverrideEntity
import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.db.ThreadMetaEntity
import com.sortbox.sms.data.db.TokenFeedbackEntity
import com.sortbox.sms.data.model.AutoCleanupRules
import com.sortbox.sms.data.model.FinanceSummary
import com.sortbox.sms.data.model.QueryAnswer
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.SpendBucket
import com.sortbox.sms.data.model.ThemeMode
import com.sortbox.sms.data.model.ThreadSummary
import com.sortbox.sms.data.model.TimeRangeFilter
import com.sortbox.sms.data.model.TransactionItem
import com.sortbox.sms.data.model.TransactionType
import com.sortbox.sms.data.model.TransactionTypeFilter
import com.sortbox.sms.data.seed.DemoDataSeeder
import com.sortbox.sms.data.sms.BackupManager
import com.sortbox.sms.data.sms.SmsSystemSync
import com.sortbox.sms.receivers.AutoCleanupWorker
import com.sortbox.sms.receivers.ReminderNotificationWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SortboxApp
    private val dao = app.database.smsDao()
    private val aiEngine = app.aiEngine
    private val prefs = app.preferences
    private val summarizer = ExtractiveLocalSummarizer()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage = _toastMessage.asSharedFlow()

    private val _selectedCategory = MutableStateFlow<SmsCategory?>(null) // null = Smart Inbox (all non-spam)
    val selectedCategory: StateFlow<SmsCategory?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _askQuery = MutableStateFlow("")
    val askQuery: StateFlow<String> = _askQuery.asStateFlow()

    private val _threadSummary = MutableStateFlow<String?>(null)
    val threadSummary: StateFlow<String?> = _threadSummary.asStateFlow()

    private val _hasSmsPermission = MutableStateFlow(SmsSystemSync.hasReadSmsPermission(application))
    val hasSmsPermission: StateFlow<Boolean> = _hasSmsPermission.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    // Universal Analytics Filters
    private val _financeTimeRange = MutableStateFlow(TimeRangeFilter.LAST_1_MONTH)
    val financeTimeRange: StateFlow<TimeRangeFilter> = _financeTimeRange.asStateFlow()

    private val _financeTypeFilter = MutableStateFlow(TransactionTypeFilter.ALL)
    val financeTypeFilter: StateFlow<TransactionTypeFilter> = _financeTypeFilter.asStateFlow()

    private val _financeAccountFilter = MutableStateFlow<String?>(null)
    val financeAccountFilter: StateFlow<String?> = _financeAccountFilter.asStateFlow()

    private val _financeBucketFilter = MutableStateFlow<SpendBucket?>(null)
    val financeBucketFilter: StateFlow<SpendBucket?> = _financeBucketFilter.asStateFlow()

    private val _ordersTimeRange = MutableStateFlow(TimeRangeFilter.LAST_3_MONTHS)
    val ordersTimeRange: StateFlow<TimeRangeFilter> = _ordersTimeRange.asStateFlow()

    private val _remindersTimeRange = MutableStateFlow(TimeRangeFilter.ALL_TIME)
    val remindersTimeRange: StateFlow<TimeRangeFilter> = _remindersTimeRange.asStateFlow()

    private val _askTimeRange = MutableStateFlow(TimeRangeFilter.LAST_1_MONTH)
    val askTimeRange: StateFlow<TimeRangeFilter> = _askTimeRange.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.DARK)

    val dynamicColor: StateFlow<Boolean> = prefs.dynamicColor
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val otpNotifications: StateFlow<Boolean> = prefs.otpNotifications
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val cleanupRules: StateFlow<AutoCleanupRules> = prefs.cleanupRules
        .stateIn(viewModelScope, SharingStarted.Eagerly, AutoCleanupRules())

    val allMessages: StateFlow<List<SmsMessageEntity>> = dao.observeAllMessages()
        .conflate()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isDemoMode: StateFlow<Boolean> = combine(allMessages) { (msgs) ->
        msgs.isNotEmpty() && msgs.all { it.isDemo }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val threadSummaries: StateFlow<List<ThreadSummary>> = combine(
        allMessages,
        dao.observeThreadMeta().conflate()
    ) { messages, metas ->
        val metaMap = metas.associateBy { it.threadKey }
        messages.groupBy { it.threadKey }
            .map { (key, list) ->
                val sorted = list.sortedByDescending { it.timestamp }
                val latest = sorted.first()
                val latestOtp = sorted.firstOrNull { !it.otpCode.isNullOrBlank() }
                val latestTx = sorted.firstOrNull { it.amount != null && it.transactionType != null }
                val latestReminder = sorted.firstOrNull { it.reminderType != null }
                val latestDelivery = sorted.firstOrNull { it.deliveryStatus != null }
                val meta = metaMap[key]
                ThreadSummary(
                    threadKey = key,
                    sender = latest.sender,
                    displaySender = latest.displaySender,
                    lastMessage = latest.body,
                    lastTimestamp = latest.timestamp,
                    unreadCount = list.count { !it.isRead && !it.isOutgoing },
                    messageCount = list.size,
                    category = latest.category,
                    lastConfidence = latest.confidence,
                    lastOtpCode = latestOtp?.otpCode,
                    lastOtpTimestamp = latestOtp?.timestamp,
                    lastAmount = latestTx?.amount,
                    lastCurrency = latestTx?.currency ?: "INR",
                    lastTransactionType = latestTx?.transactionType,
                    lastReminderType = latestReminder?.reminderType,
                    lastDueDate = latestReminder?.dueDateLabel,
                    lastDeliveryStatus = latestDelivery?.deliveryStatus,
                    lastTrackingRef = latestDelivery?.pnrOrRef,
                    maxSpamScore = list.maxOfOrNull { it.spamScore } ?: 0,
                    isPinned = meta?.isPinned ?: false,
                    isMuted = meta?.isMuted ?: false,
                    userOverridden = list.any { it.userOverridden }
                )
            }
            .sortedWith(compareByDescending<ThreadSummary> { it.isPinned }.thenByDescending { it.lastTimestamp })
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categoryUnreadCounts: StateFlow<Map<SmsCategory, Int>> = combine(threadSummaries) { (threads) ->
        SmsCategory.entries.associateWith { cat ->
            threads.filter { it.category == cat }.sumOf { it.unreadCount }
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val latestActiveOtp: StateFlow<SmsMessageEntity?> = combine(allMessages) { (msgs) ->
        val cutoff = System.currentTimeMillis() - 60 * 60_000L * 24 // active within last 24h
        msgs.firstOrNull { !it.otpCode.isNullOrBlank() && it.timestamp >= cutoff && it.category == SmsCategory.OTP }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val financeSummary: StateFlow<FinanceSummary> = combine(
        allMessages,
        financeTimeRange,
        financeTypeFilter,
        financeAccountFilter,
        financeBucketFilter
    ) { msgs, timeRange, typeFilter, accountFilter, bucketFilter ->
        val startTs = timeRange.startTimestamp()
        val inRange = if (startTs > 0L) msgs.filter { it.timestamp >= startTs } else msgs
        val dedupedAll = TransactionDeduplicator.deduplicate(msgs)
        val deduped = if (startTs > 0L) TransactionDeduplicator.deduplicate(inRange) else dedupedAll

        // Discover available bank/account pills from deduplicated transactions in this window
        val availableAccounts = deduped.unique
            .map { it.displaySender }
            .distinct()
            .sorted()

        val accountScoped = if (accountFilter == null) {
            deduped.unique
        } else {
            deduped.unique.filter { it.displaySender == accountFilter || it.accountLast4 == accountFilter }
        }

        val debits = accountScoped.filter { it.transactionType == TransactionType.DEBIT }
        val credits = accountScoped.filter { it.transactionType == TransactionType.CREDIT }
        val refunds = accountScoped.filter { it.transactionType == TransactionType.REFUND }

        val byBucket = mutableMapOf<SpendBucket, Double>()
        val byMerchant = mutableMapOf<String, Double>()
        debits.forEach { m ->
            val bucket = m.spendBucket ?: SpendBucket.OTHER
            byBucket[bucket] = (byBucket[bucket] ?: 0.0) + (m.amount ?: 0.0)
            val merch = m.merchant ?: m.displaySender
            byMerchant[merch] = (byMerchant[merch] ?: 0.0) + (m.amount ?: 0.0)
        }

        val displayTx = accountScoped.filter { m ->
            val typeOk = when (typeFilter) {
                TransactionTypeFilter.ALL -> true
                TransactionTypeFilter.DEBIT -> m.transactionType == TransactionType.DEBIT
                TransactionTypeFilter.CREDIT -> m.transactionType == TransactionType.CREDIT
                TransactionTypeFilter.REFUND -> m.transactionType == TransactionType.REFUND
            }
            val bucketOk = bucketFilter == null || (m.spendBucket ?: SpendBucket.OTHER) == bucketFilter
            typeOk && bucketOk
        }

        val items = displayTx.take(60).map { m ->
            TransactionItem(
                messageId = m.id,
                threadKey = m.threadKey,
                sender = m.displaySender,
                merchant = m.merchant ?: m.displaySender,
                amount = m.amount ?: 0.0,
                currency = m.currency,
                type = m.transactionType ?: TransactionType.DEBIT,
                bucket = m.spendBucket ?: SpendBucket.OTHER,
                accountLast4 = m.accountLast4,
                upiRef = m.upiRef,
                timestamp = m.timestamp,
                snippet = m.body
            )
        }

        val latestBalances = FinanceAnalytics.extractLatestBalances(msgs)
        val recurringCharges = FinanceAnalytics.detectRecurringFromUnique(dedupedAll.unique)

        FinanceSummary(
            totalDebit = debits.sumOf { it.amount ?: 0.0 },
            totalCredit = credits.sumOf { it.amount ?: 0.0 },
            totalRefund = refunds.sumOf { it.amount ?: 0.0 },
            transactionCount = accountScoped.size,
            duplicatesMerged = deduped.duplicatesMerged,
            availableAccounts = availableAccounts,
            byBucket = byBucket.entries.sortedByDescending { it.value }.associate { it.key to it.value },
            topMerchants = byMerchant.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value },
            recentTransactions = items,
            latestBalances = latestBalances,
            recurringCharges = recurringCharges,
            currency = accountScoped.firstOrNull()?.currency ?: "INR"
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            FinanceSummary(0.0, 0.0, 0.0, 0, 0, emptyList(), emptyMap(), emptyList(), emptyList())
        )

    val orders: StateFlow<List<SmsMessageEntity>> = combine(allMessages, ordersTimeRange) { msgs, range ->
        val startTs = range.startTimestamp()
        msgs.filter {
            (it.category == SmsCategory.SHOPPING || it.deliveryStatus != null) &&
                (startTs == 0L || it.timestamp >= startTs)
        }.distinctBy { it.systemSmsId ?: it.id }
            .sortedByDescending { it.timestamp }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val orderGroups: StateFlow<List<ShipmentGroup>> = combine(orders) { (list) ->
        ShipmentGrouper.group(list)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<SmsMessageEntity>> = combine(allMessages, remindersTimeRange) { msgs, range ->
        val startTs = range.startTimestamp()
        msgs.filter {
            (it.category == SmsCategory.REMINDER || it.reminderType != null) &&
                it.category != SmsCategory.SHOPPING &&
                it.deliveryStatus == null &&
                (startTs == 0L || it.timestamp >= startTs)
        }.distinctBy { it.systemSmsId ?: it.id }
            .sortedWith(compareBy<SmsMessageEntity> { it.reminderDone }.thenByDescending { it.timestamp })
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val spamMessages: StateFlow<List<SmsMessageEntity>> = combine(allMessages) { (msgs) ->
        msgs.filter { it.category == SmsCategory.SPAM || it.spamScore >= 45 }
            .sortedByDescending { it.spamScore }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val promoMessages: StateFlow<List<SmsMessageEntity>> = combine(allMessages) { (msgs) ->
        msgs.filter { it.category == SmsCategory.PROMOTION }
            .sortedByDescending { it.timestamp }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val oldOtpCount: StateFlow<Int> = combine(allMessages, cleanupRules) { msgs, rules ->
        val cutoff = System.currentTimeMillis() - rules.deleteOtpAfterHours * 3_600_000L
        msgs.count { !it.otpCode.isNullOrBlank() && it.timestamp < cutoff }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val askAnswer: StateFlow<QueryAnswer> = combine(askQuery, allMessages, askTimeRange) { q, msgs, range ->
        LocalQueryEngine.answer(q, msgs, range)
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            LocalQueryEngine.answer("", emptyList(), TimeRangeFilter.LAST_1_MONTH)
        )

    init {
        viewModelScope.launch {
            hydrateAiFeedback()
            if (prefs.senderFixVersion.first() < 4) {
                val removedDupes = dao.deleteDuplicateSystemSmsRows()
                val fixed = SmsSystemSync.repairSyncedMessages(app, dao, aiEngine)
                prefs.setSenderFixVersion(4)
                if (removedDupes > 0 || fixed > 0) {
                    emitToast("Re-indexed $fixed messages with improved AI")
                }
            }
            refreshPermissionAndAutoSync()
        }
    }

    fun setAskTimeRange(range: TimeRangeFilter) {
        _askTimeRange.value = range
    }

    fun setFinanceTimeRange(range: TimeRangeFilter) {
        _financeTimeRange.value = range
    }

    fun setFinanceTypeFilter(filter: TransactionTypeFilter) {
        _financeTypeFilter.value = filter
    }

    fun setFinanceAccountFilter(account: String?) {
        _financeAccountFilter.value = if (_financeAccountFilter.value == account) null else account
    }

    fun setFinanceBucketFilter(bucket: SpendBucket?) {
        _financeBucketFilter.value = if (_financeBucketFilter.value == bucket) null else bucket
    }

    fun setOrdersTimeRange(range: TimeRangeFilter) {
        _ordersTimeRange.value = range
    }

    fun setRemindersTimeRange(range: TimeRangeFilter) {
        _remindersTimeRange.value = range
    }

    fun refreshPermissionAndAutoSync() {
        val granted = SmsSystemSync.hasReadSmsPermission(app)
        _hasSmsPermission.value = granted
        if (granted) {
            viewModelScope.launch {
                val hasReal = dao.getSyncedSystemIds().isNotEmpty()
                val hasDemo = dao.countDemoMessages() > 0
                if (!hasReal || hasDemo) {
                    syncDeviceSms(silentIfZero = hasReal)
                }
            }
        }
    }

    fun clearDemoMessages() {
        viewModelScope.launch {
            dao.deleteDemoMessages()
            emitToast("Cleared sample messages")
        }
    }

    private suspend fun hydrateAiFeedback() {
        val overrides = dao.getSenderOverrides().associate { it.senderKey to it.category }
        aiEngine.setSenderOverrides(overrides)
        val tokens = dao.getTokenFeedback().map { Triple(it.token, it.category, it.delta) }
        aiEngine.setTokenFeedback(tokens)
    }

    private suspend fun seedDemo() {
        val demo = DemoDataSeeder.buildDemoMessages(aiEngine)
        dao.insertMessages(demo)
    }

    fun selectCategory(category: SmsCategory?) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateAskQuery(query: String) {
        _askQuery.value = query
    }

    fun observeThread(threadKey: String): Flow<List<SmsMessageEntity>> =
        dao.observeThreadMessages(threadKey)

    fun summarizeThread(messages: List<SmsMessageEntity>) {
        viewModelScope.launch {
            _threadSummary.value = summarizer.summarizeThread(messages.map { it.body })
        }
    }

    fun clearThreadSummary() {
        _threadSummary.value = null
    }

    fun markThreadRead(threadKey: String) {
        viewModelScope.launch {
            dao.markThreadRead(threadKey)
            val sampleSender = allMessages.value.firstOrNull { it.threadKey == threadKey }?.sender
            if (sampleSender != null) {
                SmsSystemSync.markSystemThreadRead(app, sampleSender)
            }
        }
    }

    fun togglePin(thread: ThreadSummary) {
        viewModelScope.launch {
            dao.upsertThreadMeta(
                ThreadMetaEntity(
                    threadKey = thread.threadKey,
                    isPinned = !thread.isPinned,
                    isMuted = thread.isMuted
                )
            )
            emitToast(if (!thread.isPinned) "Pinned ${thread.displaySender}" else "Unpinned ${thread.displaySender}")
        }
    }

    fun deleteThread(threadKey: String) {
        viewModelScope.launch {
            val sysIds = dao.getThreadSystemIds(threadKey)
            if (sysIds.isNotEmpty()) {
                SmsSystemSync.deleteSystemSmsByIds(app, sysIds)
            }
            dao.deleteThread(threadKey)
            emitToast("Conversation deleted")
        }
    }

    fun deleteMessage(messageId: Long) {
        viewModelScope.launch {
            val sysId = dao.getMessageSystemId(messageId)
            if (sysId != null) {
                SmsSystemSync.deleteSystemSmsByIds(app, listOf(sysId))
            }
            dao.deleteMessageById(messageId)
            emitToast("Message removed")
        }
    }

    fun setReminderDone(messageId: Long, done: Boolean) {
        viewModelScope.launch {
            dao.setReminderDone(messageId, done)
            if (done) {
                ReminderNotificationWorker.cancel(app, messageId)
            }
            emitToast(if (done) "Marked complete" else "Restored reminder")
        }
    }

    fun scheduleReminderNotification(msg: SmsMessageEntity) {
        val triggerAt = ReminderNotificationWorker.schedule(
            context = app,
            messageId = msg.id,
            threadKey = msg.threadKey,
            title = "${msg.reminderType?.label ?: "Reminder"} · ${msg.displaySender}",
            body = msg.body,
            dueDateLabel = msg.dueDateLabel
        )
        if (triggerAt != null) {
            val fmt = java.text.SimpleDateFormat("dd MMM, hh:mm a", java.util.Locale.getDefault())
            emitToast("Reminder set for ${fmt.format(java.util.Date(triggerAt))}")
        } else {
            emitToast("No upcoming date found to schedule")
        }
    }

    /**
     * Moves a message or sender to a new category AND teaches the on-device AI engine.
     */
    fun recategorizeThread(threadKey: String, sender: String, sampleBody: String, newCategory: SmsCategory) {
        viewModelScope.launch {
            dao.overrideThreadCategory(threadKey, newCategory)
            val normKey = aiEngine.normalizeSenderKey(sender)
            dao.upsertSenderOverride(SenderOverrideEntity(senderKey = normKey, category = newCategory))

            // Lightweight continual token feedback
            aiEngine.tokenizeForLearning(sampleBody).forEach { token ->
                val existing = dao.getTokenFeedbackItem(token, newCategory)
                dao.upsertTokenFeedback(
                    TokenFeedbackEntity(
                        token = token,
                        category = newCategory,
                        delta = ((existing?.delta ?: 0f) + 0.6f).coerceAtMost(3.0f)
                    )
                )
            }
            hydrateAiFeedback()
            emitToast("Moved to ${newCategory.displayName} · Local AI learned!")
        }
    }

    fun sendReply(threadKey: String, destination: String, displaySender: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val sentViaRadio = SmsSystemSync.sendSms(app, destination, text)
            val sysId = if (sentViaRadio) {
                SmsSystemSync.insertOutgoingToTelephony(app, destination, text.trim(), now)
            } else null
            val msg = SmsMessageEntity(
                systemSmsId = sysId,
                threadKey = threadKey,
                sender = destination,
                displaySender = displaySender,
                body = text.trim(),
                timestamp = now,
                isOutgoing = true,
                isRead = true,
                isDemo = !sentViaRadio,
                category = SmsCategory.PERSONAL,
                confidence = 1f,
                topReasonsJoined = "Outgoing reply"
            )
            dao.insertMessage(msg)
            if (!sentViaRadio) {
                emitToast("Saved locally (grant Send SMS for carrier delivery)")
            }
        }
    }

    /**
     * Simulates an incoming SMS through the real on-device AI pipeline so users can test
     * classification, OTP extraction, and scam detection live in-app.
     */
    fun simulateIncomingSms(sender: String, body: String) {
        if (sender.isBlank() || body.isBlank()) return
        viewModelScope.launch {
            val result = aiEngine.classify(sender = sender.trim(), body = body.trim(), isContact = false)
            val entity = SmsMessageEntity(
                threadKey = aiEngine.normalizeSenderKey(sender),
                sender = sender.trim(),
                displaySender = com.sortbox.sms.ai.EntityExtractor.cleanSenderDisplay(sender),
                body = body.trim(),
                timestamp = System.currentTimeMillis(),
                isRead = false,
                isDemo = isDemoMode.value,
                category = result.category,
                confidence = result.confidence,
                topReasonsJoined = result.topReasons.joinToString("||"),
                otpCode = result.entities.otpCode,
                amount = result.entities.amount,
                currency = result.entities.currency,
                transactionType = result.entities.transactionType,
                accountLast4 = result.entities.accountLast4,
                merchant = result.entities.merchant,
                spendBucket = result.entities.spendBucket,
                upiRef = result.entities.upiRef,
                balance = result.entities.balance,
                pnrOrRef = result.entities.pnrOrRef,
                dueDateLabel = result.entities.dueDateLabel,
                reminderType = result.entities.reminderType,
                deliveryStatus = result.entities.deliveryStatus,
                spamScore = result.scam.score,
                spamReasonsJoined = result.scam.reasons.joinToString("||"),
                userOverridden = result.usedUserOverride
            )
            dao.insertMessage(entity)
            val pct = (result.confidence * 100).toInt()
            emitToast("AI sorted → ${result.category.displayName} ($pct%)")
        }
    }

    fun syncDeviceSms(silentIfZero: Boolean = false) {
        val granted = SmsSystemSync.hasReadSmsPermission(app)
        _hasSmsPermission.value = granted
        if (!granted) {
            emitToast("SMS permission needed — tap Allow SMS Access")
            return
        }
        if (_isSyncing.value) return
        _isSyncing.value = true
        viewModelScope.launch {
            try {
                val count = SmsSystemSync.syncFromDevice(app, dao, aiEngine)
                when {
                    count < 0 -> emitToast("SMS permission blocked — enable in App Settings")
                    count > 0 -> emitToast("Synced & sorted $count SMS")
                    !silentIfZero -> emitToast("Inbox is up to date")
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _hasSmsPermission.value = granted
        if (granted) {
            syncDeviceSms(silentIfZero = false)
        } else {
            emitToast("Allow SMS access (or set as Default SMS App) to view your messages")
        }
    }

    fun loadDemoInbox() {
        viewModelScope.launch {
            dao.deleteDemoMessages()
            seedDemo()
            emitToast("Loaded sample inbox")
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val cb = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText(label, text))
        emitToast("Copied $label: $text")
    }

    fun runCleanupNow(type: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val rules = cleanupRules.value
            val deleted = when (type) {
                "OTP" -> {
                    val cutoff = now - rules.deleteOtpAfterHours * 3_600_000L
                    val sysIds = dao.getOldOtpSystemIds(cutoff)
                    if (sysIds.isNotEmpty()) SmsSystemSync.deleteSystemSmsByIds(app, sysIds)
                    dao.deleteOldOtps(cutoff)
                }
                "PROMO" -> {
                    val cutoff = now + 1000L
                    val sysIds = dao.getOldPromoSystemIds(cutoff)
                    if (sysIds.isNotEmpty()) SmsSystemSync.deleteSystemSmsByIds(app, sysIds)
                    dao.deleteOldPromotions(cutoff)
                }
                "SPAM" -> {
                    val cutoff = now + 1000L
                    val sysIds = dao.getOldSpamSystemIds(cutoff)
                    if (sysIds.isNotEmpty()) SmsSystemSync.deleteSystemSmsByIds(app, sysIds)
                    dao.deleteOldSpam(cutoff)
                }
                else -> 0
            }
            emitToast("Cleaned $deleted message(s)")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefs.setDynamicColor(enabled) }
    }

    fun setOtpNotifications(enabled: Boolean) {
        viewModelScope.launch { prefs.setOtpNotifications(enabled) }
    }

    fun updateCleanupRules(rules: AutoCleanupRules) {
        viewModelScope.launch {
            prefs.setCleanupRules(rules)
            AutoCleanupWorker.schedule(app, rules.enabled)
            emitToast(if (rules.enabled) "Auto-cleanup scheduled (every 12h)" else "Auto-cleanup paused")
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val count = BackupManager.exportToUri(app, uri, dao)
            emitToast("Exported $count messages + AI rules locally")
        }
    }

    fun exportFinanceCsv(uri: Uri) {
        viewModelScope.launch {
            val items = financeSummary.value.recentTransactions
            val csv = FinanceAnalytics.toCsv(items)
            runCatching {
                app.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(csv.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                emitToast("Exported ${items.size} transaction(s) to CSV")
            }.onFailure {
                emitToast("Failed to write CSV file")
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val count = BackupManager.importFromUri(app, uri, dao, aiEngine)
            hydrateAiFeedback()
            emitToast("Restored $count new message(s) + AI rules")
        }
    }

    fun resetDemoData() {
        viewModelScope.launch {
            dao.deleteDemoMessages()
            seedDemo()
            emitToast("Sample inbox refreshed")
        }
    }

    fun resetAiMemory() {
        viewModelScope.launch {
            dao.clearSenderOverrides()
            dao.clearTokenFeedback()
            hydrateAiFeedback()
            emitToast("On-device AI feedback reset")
        }
    }

    private fun emitToast(message: String) {
        _toastMessage.tryEmit(message)
    }
}
