package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.*
import com.fabio.cashcontrol.ui.components.*

/** Contas: saldo, ordem e cadastro. */
@Composable
fun AccountsScreen(state: UiState, viewModel: AppViewModel, nav: Nav) {
    val hidden = state.prefs.hideValues
    var editing by remember { mutableStateOf<Account?>(null) }

    Column(Modifier.fillMaxSize()) {
        TopBar("Contas", "Toque para editar; setas para ordenar", nav.back) {
            IconButton(onClick = { editing = Account(name = "", position = state.accounts.size) }) {
                Icon(Icons.Default.Add, "Nova conta")
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            itemsIndexed(state.accounts, key = { _, a -> a.id }) { i, account ->
                ListRow(
                    account.name,
                    money(accountBalance(account, state.transactions), hidden),
                    onClick = { editing = account },
                    leading = { BankAvatar(account.bank) },
                    trailing = {
                        IconButton(onClick = { viewModel.move(account, -1) }, enabled = i > 0) {
                            Icon(Icons.Default.KeyboardArrowUp, "Subir")
                        }
                        IconButton(onClick = { viewModel.move(account, 1) }, enabled = i < state.accounts.lastIndex) {
                            Icon(Icons.Default.KeyboardArrowDown, "Descer")
                        }
                    }
                )
            }
        }
    }

    editing?.let { current ->
        val used = state.transactions.any { it.accountId == current.id || it.toAccountId == current.id } ||
            state.recurring.any { it.accountId == current.id } || state.cards.any { it.accountId == current.id }
        val exists = state.accounts.any { it.id == current.id }
        AccountDialog(
            current,
            onSave = viewModel::save,
            onDelete = if (exists && !used) ({ viewModel.delete(current) }) else null,
            onDismiss = { editing = null }
        )
    }
}

/** Escolher o banco já preenche o nome. O saldo inicial é digitado por você. */
@Composable
private fun AccountDialog(account: Account, onSave: (Account) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var bank by remember { mutableStateOf(account.bank) }
    var name by remember { mutableStateOf(account.name) }
    var initial by remember { mutableStateOf(editMoney(account.initialCents)) }

    FormDialog(
        "Conta", name.isNotBlank() && parseMoney(initial) != null,
        onSave = { onSave(account.copy(name = name.trim(), initialCents = parseMoney(initial)!!, bank = bank)) },
        onDelete = onDelete, onDismiss = onDismiss
    ) {
        BankPicker(bank) { chosen ->
            if (name.isBlank() || name == bankOf(bank).name) name = chosen.name
            bank = chosen.key
        }
        TextInput("Nome da conta", name, { name = it })
        TextInput("Saldo inicial (R$)", initial, { initial = it }, number = true)
    }
}
