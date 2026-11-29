package com.splitrupee.domain

import kotlin.math.abs
import kotlin.math.floor

object SplitCalculator {

    /** Splits equally; leftover paise go one each to the first members so the total is exact. */
    fun equal(totalPaise: Long, memberIds: List<String>): Map<String, Long> {
        require(totalPaise > 0) { "Enter an amount greater than zero" }
        require(memberIds.isNotEmpty()) { "Pick at least one person to split with" }
        val n = memberIds.size
        val base = totalPaise / n
        val remainder = totalPaise % n
        return memberIds.mapIndexed { i, id -> id to base + if (i < remainder) 1 else 0 }.toMap()
    }

    /** Each person's exact amount; must add up to the total. */
    fun exact(totalPaise: Long, amounts: Map<String, Long>): Map<String, Long> {
        require(totalPaise > 0) { "Enter an amount greater than zero" }
        require(amounts.values.all { it >= 0 }) { "Amounts can't be negative" }
        val nonZero = amounts.filterValues { it > 0 }
        require(nonZero.isNotEmpty()) { "Enter at least one person's amount" }
        val sum = nonZero.values.sum()
        require(sum == totalPaise) {
            "Amounts add up to ${Money.format(sum)}, but the total is ${Money.format(totalPaise)}"
        }
        return nonZero
    }

    /** Percentages must add up to 100. Rounding paise go to the largest fractional parts. */
    fun percent(totalPaise: Long, percents: Map<String, Double>): Map<String, Long> {
        require(totalPaise > 0) { "Enter an amount greater than zero" }
        require(percents.values.all { it >= 0.0 }) { "Percentages can't be negative" }
        val nonZero = percents.filterValues { it > 0.0 }
        require(nonZero.isNotEmpty()) { "Enter at least one person's percentage" }
        val sum = nonZero.values.sum()
        require(abs(sum - 100.0) < 0.01) { "Percentages add up to ${"%.2f".format(sum)}%, need 100%" }

        val raw = nonZero.mapValues { totalPaise * it.value / sum }
        val result = raw.mapValues { floor(it.value).toLong() }.toMutableMap()
        var remaining = totalPaise - result.values.sum()
        val byFraction = raw.entries.sortedByDescending { it.value - floor(it.value) }
        var i = 0
        while (remaining > 0) {
            val key = byFraction[i % byFraction.size].key
            result[key] = result.getValue(key) + 1
            remaining--
            i++
        }
        return result
    }

    /**
     * Net balance per member: positive = they should get money back, negative = they owe.
     * Every member of the group gets an entry (0 if settled).
     */
    fun balances(group: Group): Map<String, Long> {
        val net = linkedMapOf<String, Long>()
        group.members.forEach { net[it.id] = 0L }
        for (e in group.activeExpenses) {
            net[e.paidBy] = (net[e.paidBy] ?: 0L) + e.amountPaise
            for ((id, owed) in e.shares) net[id] = (net[id] ?: 0L) - owed
        }
        for (s in group.activeSettlements) {
            net[s.fromId] = (net[s.fromId] ?: 0L) + s.amountPaise
            net[s.toId] = (net[s.toId] ?: 0L) - s.amountPaise
        }
        return net
    }

    /**
     * Fewest-payments style settle up: repeatedly match the person who owes the most
     * with the person owed the most. Produces at most (n - 1) payments.
     */
    fun simplify(net: Map<String, Long>): List<Transfer> {
        val debtors = net.filterValues { it < 0 }.mapValues { -it.value }.toMutableMap()
        val creditors = net.filterValues { it > 0 }.toMutableMap()
        val transfers = mutableListOf<Transfer>()
        while (debtors.isNotEmpty() && creditors.isNotEmpty()) {
            val d = debtors.maxBy { it.value }
            val c = creditors.maxBy { it.value }
            val amount = minOf(d.value, c.value)
            transfers += Transfer(d.key, c.key, amount)
            if (d.value == amount) debtors.remove(d.key) else debtors[d.key] = d.value - amount
            if (c.value == amount) creditors.remove(c.key) else creditors[c.key] = c.value - amount
        }
        return transfers
    }
}
