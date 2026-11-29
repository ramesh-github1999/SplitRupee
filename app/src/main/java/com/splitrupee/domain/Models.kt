package com.splitrupee.domain

/** All money is stored as whole paise (1 rupee = 100 paise) so totals never drift. */

enum class SplitType { EQUAL, EXACT, PERCENT }

data class Member(
    val id: String,
    val name: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

data class Expense(
    val id: String,
    val description: String,
    val amountPaise: Long,
    val paidBy: String,
    val splitType: SplitType,
    /** memberId -> how many paise of this expense that member owes. Sums to amountPaise. */
    val shares: Map<String, Long>,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

/** "fromId paid toId amountPaise" to settle up. */
data class Settlement(
    val id: String,
    val fromId: String,
    val toId: String,
    val amountPaise: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

data class Group(
    val id: String,
    val name: String,
    val updatedAt: Long,
    val members: List<Member>,
    val expenses: List<Expense>,
    val settlements: List<Settlement>,
) {
    val activeMembers: List<Member> get() = members.filter { !it.deleted }
    val activeExpenses: List<Expense> get() = expenses.filter { !it.deleted }
    val activeSettlements: List<Settlement> get() = settlements.filter { !it.deleted }
    val totalSpentPaise: Long get() = activeExpenses.sumOf { it.amountPaise }

    fun memberName(id: String): String = members.firstOrNull { it.id == id }?.name ?: "Unknown"
}

/** A suggested payment: fromId should pay toId. */
data class Transfer(val fromId: String, val toId: String, val amountPaise: Long)
