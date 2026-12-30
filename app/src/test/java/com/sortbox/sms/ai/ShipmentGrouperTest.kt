package com.sortbox.sms.ai

import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.DeliveryStatus
import com.sortbox.sms.data.model.SmsCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShipmentGrouperTest {

    private fun orderMsg(
        id: Long,
        sender: String,
        body: String,
        ts: Long,
        status: DeliveryStatus,
        ref: String? = null,
        otp: String? = null
    ) = SmsMessageEntity(
        id = id,
        systemSmsId = id,
        threadKey = sender.lowercase(),
        sender = sender,
        displaySender = sender,
        body = body,
        timestamp = ts,
        category = SmsCategory.SHOPPING,
        confidence = 0.95f,
        topReasonsJoined = "",
        deliveryStatus = status,
        pnrOrRef = ref,
        otpCode = otp
    )

    @Test
    fun groupsUpdatesSharingTrackingRefAndPromotesLatestStatus() {
        val base = 1_767_000_000_000L
        val msgs = listOf(
            orderMsg(1, "Amazon", "Order shipped AWB77129041", base, DeliveryStatus.SHIPPED, "AWB77129041"),
            orderMsg(2, "Delhivery", "Out for delivery AWB-77129041 OTP 4912", base + 3_600_000L, DeliveryStatus.OUT_FOR_DELIVERY, "AWB-77129041", otp = "4912"),
            orderMsg(3, "Delhivery", "Delivered AWB77129041", base + 7_200_000L, DeliveryStatus.DELIVERED, "awb77129041")
        )

        val groups = ShipmentGrouper.group(msgs)
        assertEquals(1, groups.size)
        val g = groups.first()
        assertEquals(DeliveryStatus.DELIVERED, g.latestStatus)
        assertEquals("4912", g.deliveryOtp)
        assertEquals(3, g.events.size)
        assertEquals(DeliveryStatus.SHIPPED, g.events.first().deliveryStatus)
        assertEquals(DeliveryStatus.DELIVERED, g.events.last().deliveryStatus)
    }

    @Test
    fun keepsDifferentRefsAndReflessOrdersSeparate() {
        val base = 1_767_000_000_000L
        val msgs = listOf(
            orderMsg(1, "Ekart", "Shipped OD11111", base, DeliveryStatus.SHIPPED, "OD11111"),
            orderMsg(2, "BlueDart", "Delivered AWB99999", base + 1000L, DeliveryStatus.DELIVERED, "AWB99999"),
            orderMsg(3, "Porter", "Goods on the way", base + 2000L, DeliveryStatus.SHIPPED, null)
        )
        val groups = ShipmentGrouper.group(msgs)
        assertEquals(3, groups.size)
        assertNull(groups.first { it.displaySender == "Porter" }.trackingRef)
    }
}
