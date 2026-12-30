package com.sortbox.sms.receivers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class ReminderDateParserTest {

    @Test
    fun parsesStandardIndianAndRelativeDates() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 30, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val jan4 = ReminderNotificationWorker.parseDueDateEpoch("04 Jan 2027", now)
        assertNotNull(jan4)
        val cal = Calendar.getInstance().apply { timeInMillis = jan4!! }
        assertEquals(2027, cal.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, cal.get(Calendar.MONTH))
        assertEquals(4, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, cal.get(Calendar.HOUR_OF_DAY))

        val dashDate = ReminderNotificationWorker.parseDueDateEpoch("06-01-2027", now)
        assertNotNull(dashDate)

        val ordinalDate = ReminderNotificationWorker.parseDueDateEpoch("2nd Feb 2027", now)
        assertNotNull(ordinalDate)

        val tomorrow = ReminderNotificationWorker.parseDueDateEpoch("tomorrow", now)
        assertNotNull(tomorrow)
        val tomCal = Calendar.getInstance().apply { timeInMillis = tomorrow!! }
        assertEquals(31, tomCal.get(Calendar.DAY_OF_MONTH))

        assertNull(ReminderNotificationWorker.parseDueDateEpoch("soon", now))
        assertNull(ReminderNotificationWorker.parseDueDateEpoch(null, now))
    }
}
