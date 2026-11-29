package com.splitrupee.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.splitrupee.data.JsonCodec
import com.splitrupee.data.Repository
import com.splitrupee.domain.Expense
import com.splitrupee.domain.Group
import com.splitrupee.domain.Member
import com.splitrupee.domain.Merge
import com.splitrupee.domain.Money
import com.splitrupee.domain.Settlement
import com.splitrupee.domain.SplitType
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.UUID

sealed interface Screen {
    data object Groups : Screen
    data class GroupDetail(val groupId: String) : Screen
    data class AddExpense(val groupId: String) : Screen
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Repository(File(app.filesDir, "data.json"))
    val groups: StateFlow<List<Group>> = repo.groups

    // ---- Navigation (a tiny back stack; no extra library needed) ----
    var stack by mutableStateOf(listOf<Screen>(Screen.Groups))
        private set

    fun open(screen: Screen) { stack = stack + screen }
    fun back() { if (stack.size > 1) stack = stack.dropLast(1) }

    // ---- Groups ----
    fun createGroup(name: String, memberNames: List<String>): String {
        val now = now()
        val group = Group(
            id = newId(),
            name = name.trim(),
            updatedAt = now,
            members = memberNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                .map { Member(newId(), it, now) },
            expenses = emptyList(),
            settlements = emptyList(),
        )
        repo.update { it + group }
        return group.id
    }

    fun renameGroup(groupId: String, name: String) =
        editGroup(groupId) { it.copy(name = name.trim()) }

    fun deleteGroup(groupId: String) = repo.update { list -> list.filterNot { it.id == groupId } }

    // ---- Members ----
    fun addMember(groupId: String, name: String) = editGroup(groupId) { g ->
        g.copy(members = g.members + Member(newId(), name.trim(), now()))
    }

    fun removeMember(groupId: String, memberId: String) = editGroup(groupId) { g ->
        g.copy(members = g.members.map {
            if (it.id == memberId) it.copy(deleted = true, updatedAt = now()) else it
        })
    }

    // ---- Expenses ----
    fun addExpense(
        groupId: String,
        description: String,
        amountPaise: Long,
        paidBy: String,
        splitType: SplitType,
        shares: Map<String, Long>,
    ) = editGroup(groupId) { g ->
        val now = now()
        g.copy(expenses = g.expenses + Expense(
            id = newId(),
            description = description.trim().ifEmpty { "Expense" },
            amountPaise = amountPaise,
            paidBy = paidBy,
            splitType = splitType,
            shares = shares,
            createdAt = now,
            updatedAt = now,
        ))
    }

    fun deleteExpense(groupId: String, expenseId: String) = editGroup(groupId) { g ->
        g.copy(expenses = g.expenses.map {
            if (it.id == expenseId) it.copy(deleted = true, updatedAt = now()) else it
        })
    }

    // ---- Settlements ----
    fun addSettlement(groupId: String, fromId: String, toId: String, amountPaise: Long) =
        editGroup(groupId) { g ->
            val now = now()
            g.copy(settlements = g.settlements + Settlement(newId(), fromId, toId, amountPaise, now, now))
        }

    fun deleteSettlement(groupId: String, settlementId: String) = editGroup(groupId) { g ->
        g.copy(settlements = g.settlements.map {
            if (it.id == settlementId) it.copy(deleted = true, updatedAt = now()) else it
        })
    }

    // ---- Sharing with friends (no server: send the group as a message, friend pastes it) ----
    fun shareText(group: Group): String =
        "SplitRupee group \"${group.name}\" (total ${Money.format(group.totalSpentPaise)}).\n" +
            "To add it: open SplitRupee, tap Import, and paste this whole message.\n\n" +
            JsonCodec.encodeGroup(group)

    /** Returns a short message for the user. */
    fun importShared(text: String): String {
        val incoming = JsonCodec.decodeSharedGroup(text)
            ?: return "That doesn't look like a shared SplitRupee group."
        var result = ""
        repo.update { list ->
            val existing = list.firstOrNull { it.id == incoming.id }
            if (existing == null) {
                result = "Added \"${incoming.name}\""
                list + incoming
            } else {
                result = "Updated \"${incoming.name}\" with your friend's changes"
                list.map { if (it.id == incoming.id) Merge.groups(it, incoming) else it }
            }
        }
        return result
    }

    private fun editGroup(groupId: String, change: (Group) -> Group) = repo.update { list ->
        list.map { if (it.id == groupId) change(it).copy(updatedAt = now()) else it }
    }

    private fun newId() = UUID.randomUUID().toString()
    private fun now() = System.currentTimeMillis()
}
