package com.splitrupee.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun App(vm: MainViewModel = viewModel()) {
    val groups by vm.groups.collectAsState()
    val stack = vm.stack

    BackHandler(enabled = stack.size > 1) { vm.back() }

    when (val screen = stack.last()) {
        Screen.Groups -> GroupsScreen(vm, groups)

        is Screen.GroupDetail -> {
            val group = groups.firstOrNull { it.id == screen.groupId }
            if (group == null) LaunchedEffect(screen) { vm.back() } else GroupScreen(vm, group)
        }

        is Screen.AddExpense -> {
            val group = groups.firstOrNull { it.id == screen.groupId }
            if (group == null) LaunchedEffect(screen) { vm.back() } else AddExpenseScreen(vm, group)
        }
    }
}
