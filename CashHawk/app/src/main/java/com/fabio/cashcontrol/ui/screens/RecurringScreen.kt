package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.*
import com.fabio.cashcontrol.ui.components.*

/** Contas fixas cadastradas. Para criar, lance uma despesa com repetição "Fixa mensal". */
@Composable
fun RecurringScreen(state: UiState, viewModel: AppViewModel, nav: Nav) {
    var editing by remember { mutableStateOf<Recurring?>(null) }

    Column(Modifier.fillMaxSize()) {
        TopBar("Contas fixas", "", nav.back) {
            IconButton(onClick = { nav.form(Draft(type = TxType.EXPENSE)) }) {
                Icon(Icons.Default.Add, "Novo lançamento")
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            if (state.recurring.isEmpty()) item {
                EmptyText("Para criar, lance uma despesa ou receita e escolha Repetição: Fixa mensal.")
            }
            items(state.recurring, key = { it.id }) { item ->
                ListRow(
                    item.description,
                    (if (item.type == TxType.INCOME) "Recebe" else "Vence") + " todo dia ${item.day}",
                    onClick = { editing = item },
                    leading = { CategoryBadge(state.categories.firstOrNull { it.id == item.categoryId }) },
                    trailing = { MoneyText(money(item.amountCents, state.prefs.hideValues)) }
                )
            }
        }
    }

    editing?.let { current ->
        var description by remember(current.id) { mutableStateOf(current.description) }
        var amount by remember(current.id) { mutableStateOf(editMoney(current.amountCents)) }
        var day by remember(current.id) { mutableStateOf(current.day) }
        val cents = parseMoney(amount)
        val sharedTotal = current.shares.sumOf { it.cents }
        FormDialog(
            "Conta fixa", description.isNotBlank() && cents != null && cents > 0 && cents >= sharedTotal,
            onSave = {
                // Mudou o valor: a divisão por categorias deixa de fechar, então fica só a principal
                val splits = if (cents == current.amountCents) current.splits else emptyList()
                viewModel.save(
                    current.copy(description = description.trim(), amountCents = cents!!, day = day, splits = splits)
                )
            },
            onDelete = { viewModel.delete(current) },
            onDismiss = { editing = null }
        ) {
            TextInput("Descrição", description, { description = it })
            TextInput("Valor (R$)", amount, { amount = it }, number = true)
            Picker("Dia", (1..31).map { it to "Dia $it" }, day) { day = it }
        }
    }
}
