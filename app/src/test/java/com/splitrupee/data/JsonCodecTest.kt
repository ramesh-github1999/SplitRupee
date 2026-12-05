package com.splitrupee.data

import com.splitrupee.domain.Expense
import com.splitrupee.domain.Group
import com.splitrupee.domain.Member
import com.splitrupee.domain.Settlement
import com.splitrupee.domain.SplitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonCodecTest {

    private val group = Group(
        "g1", "Goa \"trip\" 🌴", 5,
        listOf(Member("a", "Me", 1), Member("b", "Rahul", 1, true)),
        listOf(Expense("e", "Fish thali ₹", 12345, "a", SplitType.PERCENT, mapOf("a" to 6000L, "b" to 6345L), 2, 3)),
        listOf(Settlement("s", "b", "a", 500, 4, 4)),
    )

    @Test fun saveFileRoundTrips() {
        assertEquals(listOf(group), JsonCodec.decodeAll(JsonCodec.encodeAll(listOf(group))))
    }

    @Test fun shareCodeRoundTripsInsideAChatMessage() {
        val message = "Join my SplitRupee group \"Goa\"\n\n1. Install: https://example.com/a.apk\n\n" +
            JsonCodec.encodeShareCode(group) + "\n\nthanks!"
        assertEquals(group, JsonCodec.decodeSharedGroup(message))
    }

    @Test fun shareCodeIsOneLineWithNoSpaces() {
        val code = JsonCodec.encodeShareCode(group)
        assertTrue(code.startsWith("SPLITRUPEE:"))
        assertTrue(code.none { it.isWhitespace() })
    }

    @Test fun olderPlainJsonShareStillImports() {
        val old = "SplitRupee group...\n\n" + JsonCodec.encodeGroup(group)
        assertEquals(group, JsonCodec.decodeSharedGroup(old))
    }

    @Test fun otherTextIsNotAGroup() {
        assertNull(JsonCodec.decodeSharedGroup("hello {not json}"))
        assertNull(JsonCodec.decodeSharedGroup("SPLITRUPEE:abc"))
        assertNull(JsonCodec.decodeSharedGroup(""))
    }
}
