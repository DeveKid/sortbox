package com.sortbox.sms.data.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmsSystemSyncTest {

    @Test
    fun rejectsAlphanumericBlankAndShortSenders() {
        assertNull(SmsSystemSync.normalizePhone(""))
        assertNull(SmsSystemSync.normalizePhone("   "))
        assertNull(SmsSystemSync.normalizePhone("VM-HDFCBK-S"))
        assertNull(SmsSystemSync.normalizePhone("AD-ICICIB-P"))
        assertNull(SmsSystemSync.normalizePhone("PagerDuty"))
        assertNull(SmsSystemSync.normalizePhone("+"))
        assertNull(SmsSystemSync.normalizePhone("56767"))
        assertNull(SmsSystemSync.normalizePhone("123456"))
    }

    @Test
    fun normalizesValidPhoneNumbers() {
        assertEquals("9845011223", SmsSystemSync.normalizePhone("+91 98450-11223"))
        assertEquals("9845011223", SmsSystemSync.normalizePhone("09845011223"))
        assertEquals("9845011223", SmsSystemSync.normalizePhone("9845011223"))
        assertEquals("8001234567", SmsSystemSync.normalizePhone("1800-123-4567"))
    }
}
