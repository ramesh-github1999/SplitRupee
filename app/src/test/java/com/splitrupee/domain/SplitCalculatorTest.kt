package com.splitrupee.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitCalculatorTest {

    private fun member(id: String) = Member(id, id.uppercase(), 0)

    @Test fun equalSplitKeepsEveryPaisa() {
        val s = SplitCalculator.equal(10000, listOf("a", "b", "c")) // ₹100 / 3
        assertEquals(10000L, s.values.sum())
        assertEquals(mapOf("a" to 3334L, "b" to 3333L, "c" to 3333L), s)
    }

    @Test fun exactSplitMustMatchTotal() {
        val ok = SplitCalculator.exact(5000, mapOf("a" to 3000L, "b" to 2000L, "c" to 0L))
        assertEquals(mapOf("a" to 3000L, "b" to 2000L), ok)
        val err = runCatching { SplitCalculator.exact(5000, mapOf("a" to 3000L)) }.exceptionOrNull()
        assertTrue(err is IllegalArgumentException)
    }

    @Test fun percentSplitRoundsToTotal() {
        val s = SplitCalculator.percent(10001, mapOf("a" to 33.33, "b" to 33.33, "c" to 33.34))
        assertEquals(10001L, s.values.sum())
        val err = runCatching { SplitCalculator.percent(100, mapOf("a" to 50.0, "b" to 40.0)) }.exceptionOrNull()
        assertTrue(err is IllegalArgumentException)
    }

    @Test fun balancesAndSimplify() {
        // A paid ₹300 for A,B,C. B paid ₹90 for B,C. Then C paid A ₹50.
        val g = Group(
            id = "g", name = "Trip", updatedAt = 0,
            members = listOf(member("a"), member("b"), member("c")),
            expenses = listOf(
                Expense("e1", "Dinner", 30000, "a", SplitType.EQUAL,
                    SplitCalculator.equal(30000, listOf("a", "b", "c")), 1, 1),
                Expense("e2", "Cab", 9000, "b", SplitType.EQUAL,
                    SplitCalculator.equal(9000, listOf("b", "c")), 2, 2),
            ),
            settlements = listOf(Settlement("s1", "c", "a", 5000, 3, 3)),
        )
        val net = SplitCalculator.balances(g)
        // a: +300 -100 -50 = 150 ; b: +90 -100 -45 = -55 ; c: -100 -45 +50 = -95
        assertEquals(mapOf("a" to 15000L, "b" to -5500L, "c" to -9500L), net)
        assertEquals(0L, net.values.sum())

        val t = SplitCalculator.simplify(net)
        assertEquals(listOf(Transfer("c", "a", 9500), Transfer("b", "a", 5500)), t)
    }

    @Test fun simplifyChainCollapses() {
        // a owes b 100, b owes c 100 -> a pays c directly
        val t = SplitCalculator.simplify(mapOf("a" to -100L, "b" to 0L, "c" to 100L))
        assertEquals(listOf(Transfer("a", "c", 100)), t)
    }

    @Test fun moneyParseAndFormat() {
        assertEquals(123450L, Money.parse("1,234.5"))
        assertEquals(100L, Money.parse("₹1"))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("-5"))
        assertEquals("₹1,23,456.78", Money.format(12345678))
        assertEquals("₹999", Money.format(99900))
        assertEquals("₹1,00,00,000", Money.format(1000000000))
        assertEquals("₹0.05", Money.format(5))
        assertEquals("123.45", Money.toInput(12345))
        assertEquals("100", Money.toInput(10000))
    }

    @Test fun mergeKeepsNewestAndDeletions() {
        val base = Group("g", "Trip", 1, listOf(member("a")), emptyList(), emptyList())
        val e = Expense("e1", "Tea", 100, "a", SplitType.EQUAL, mapOf("a" to 100L), 1, 1)
        val mine = base.copy(expenses = listOf(e))
        val theirs = base.copy(
            updatedAt = 5, name = "Goa Trip",
            expenses = listOf(e.copy(deleted = true, updatedAt = 5)),
            members = listOf(member("a"), member("b")),
        )
        val merged = Merge.groups(mine, theirs)
        assertEquals("Goa Trip", merged.name)
        assertEquals(2, merged.members.size)
        assertTrue(merged.expenses.single().deleted)
    }
}
