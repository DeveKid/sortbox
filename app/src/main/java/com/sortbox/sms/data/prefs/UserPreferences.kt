package com.sortbox.sms.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sortbox.sms.data.model.AutoCleanupRules
import com.sortbox.sms.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "sortbox_prefs")

class UserPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val OTP_NOTIFICATION_ACTIONS = booleanPreferencesKey("otp_notification_actions")
        val HIDE_SPAM_BADGE = booleanPreferencesKey("hide_spam_badge")
        val CLEANUP_ENABLED = booleanPreferencesKey("cleanup_enabled")
        val CLEANUP_OTP_HOURS = intPreferencesKey("cleanup_otp_hours")
        val CLEANUP_PROMO_DAYS = intPreferencesKey("cleanup_promo_days")
        val CLEANUP_SPAM_DAYS = intPreferencesKey("cleanup_spam_days")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val SENDER_FIX_VERSION = intPreferencesKey("sender_fix_version")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.DARK)
    }

    val dynamicColor: Flow<Boolean> = context.dataStore.data.map { it[Keys.DYNAMIC_COLOR] ?: false }
    val otpNotifications: Flow<Boolean> = context.dataStore.data.map { it[Keys.OTP_NOTIFICATION_ACTIONS] ?: true }
    val hideSpamBadge: Flow<Boolean> = context.dataStore.data.map { it[Keys.HIDE_SPAM_BADGE] ?: true }
    val onboarded: Flow<Boolean> = context.dataStore.data.map { it[Keys.ONBOARDED] ?: false }
    val senderFixVersion: Flow<Int> = context.dataStore.data.map { it[Keys.SENDER_FIX_VERSION] ?: 0 }

    val cleanupRules: Flow<AutoCleanupRules> = context.dataStore.data.map { prefs ->
        AutoCleanupRules(
            deleteOtpAfterHours = prefs[Keys.CLEANUP_OTP_HOURS] ?: 24,
            deletePromoAfterDays = prefs[Keys.CLEANUP_PROMO_DAYS] ?: 30,
            deleteSpamAfterDays = prefs[Keys.CLEANUP_SPAM_DAYS] ?: 7,
            enabled = prefs[Keys.CLEANUP_ENABLED] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setOtpNotifications(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OTP_NOTIFICATION_ACTIONS] = enabled }
    }

    suspend fun setHideSpamBadge(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_SPAM_BADGE] = enabled }
    }

    suspend fun setCleanupRules(rules: AutoCleanupRules) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CLEANUP_ENABLED] = rules.enabled
            prefs[Keys.CLEANUP_OTP_HOURS] = rules.deleteOtpAfterHours
            prefs[Keys.CLEANUP_PROMO_DAYS] = rules.deletePromoAfterDays
            prefs[Keys.CLEANUP_SPAM_DAYS] = rules.deleteSpamAfterDays
        }
    }

    suspend fun setOnboarded(value: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDED] = value }
    }

    suspend fun setSenderFixVersion(version: Int) {
        context.dataStore.edit { it[Keys.SENDER_FIX_VERSION] = version }
    }
}
