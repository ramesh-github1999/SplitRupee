package com.splitrupee.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptParserTest {

    @Test fun gpayStylePayment() {
        val text = """
            Paid to
            Rahul Sharma
            ₹1,250
            Completed
            12 Nov 2026, 9:41 PM
            UPI transaction ID
            432198765432
            Paid by
            Priya Nair
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals(125000L, r.amountPaise)
        assertEquals("Rahul Sharma", r.description)
        assertEquals("Priya Nair", r.payerName)
        assertTrue(r.understood)
    }

    @Test fun phonepeStyleSameLine() {
        val text = "Payment Successful\n₹ 450\nPaid to Cafe Coffee Day\nTransaction ID T2611091234\nDebited from XXXX1234"
        val r = ReceiptParser.parse(text)
        assertEquals(45000L, r.amountPaise)
        assertEquals("Cafe Coffee Day", r.description)
    }

    @Test fun receiptWithTotalPrefersTotalOverItems() {
        val text = """
            Swiggy
            Order from: Biryani House
            Paneer Biryani Rs. 220.00
            Raita Rs. 40.00
            Delivery fee Rs. 30
            Total Rs. 290.00
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals(29000L, r.amountPaise)
        assertEquals("Biryani House", r.description)
    }

    @Test fun noteBeatsPayeeAndUpiIdsArePhoneNumbersRemoved() {
        val text = "Sent to Amit 9876543210\n₹300\nNote: Movie tickets"
        val r = ReceiptParser.parse(text)
        assertEquals(30000L, r.amountPaise)
        assertEquals("Movie tickets", r.description)
    }

    @Test fun upiIdIsNotAName() {
        val parsed = ReceiptParser.parse("Paid to\nswiggy@icici\n₹99")
        assertEquals(9900L, parsed.amountPaise)
        assertFalse(parsed.description.orEmpty().contains("@"))
    }

    @Test fun unreadableImageIsNotUnderstood() {
        assertFalse(ReceiptParser.parse("").understood)
        assertFalse(ReceiptParser.parse("Beautiful sunset\nat the beach").understood)
        assertNull(ReceiptParser.parse("hello world").amountPaise)
    }

    @Test fun amountButNoContextIsPartial() {
        val r = ReceiptParser.parse("₹ 500")
        assertEquals(50000L, r.amountPaise)
        assertNull(r.description)
        assertNull(r.payerName)
    }

    @Test fun matchesMemberByFirstNameOrFullName() {
        val ms = listOf(Member("1", "Me", 0), Member("2", "Priya", 0), Member("3", "Rahul Sharma", 0))
        assertEquals("2", ReceiptParser.matchMember("PRIYA NAIR", ms)?.id)
        assertEquals("3", ReceiptParser.matchMember("Rahul Sharma", ms)?.id)
        assertNull(ReceiptParser.matchMember("Karan", ms))
        assertNull(ReceiptParser.matchMember(null, ms))
    }
}
