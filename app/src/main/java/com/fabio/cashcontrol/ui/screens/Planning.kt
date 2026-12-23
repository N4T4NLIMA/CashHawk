package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.AppViewModel
import com.fabio.cashcontrol.ui.UiState
import com.fabio.cashcontrol.ui.components.*

/* Contas fixas, quem me deve e parcelamentos. */

/** Contas fixas que ainda não foram confirmadas (inclui meses atrasados). */
@Composable
fun BillsSection(state: UiState, viewModel: AppViewModel, open: (Draft) -> Unit) {
    val bills = pendingBills(state.recurring, state.transactions)
    if (bills.isEmpty()) return
    Section("Contas fixas pendentes") {
        bills.forEach { bill ->
            val verb = if (bill.recurring.type == TxType.INCOME) "Recebe" else "Vence"
            ItemRow(
                bill.recurring.description,
                "$verb em ${bill.due.label()} · toque para confirmar",
                money(bill.recurring.amountCents, state.prefs.hideValues)
            ) { open(Draft(bill = bill)) }
            TextButton(onClick = { viewModel.skip(bill) }, modifier = Modifier.padding(start = 8.dp)) {
                Text("Pular este mês")
            }
        }
    }
}

@Composable
fun DebtorsSection(state: UiState, open: (Draft) -> Unit) {
    val list = debtors(state.transactions)
    if (list.isEmpty()) return
    val hidden = state.prefs.hideValues
    Section("Quem me deve") {
        list.forEach { debtor ->
            val detail = if (debtor.futureCents > 0) "${money(debtor.futureCents, hidden)} em parcelas futuras"
            else "Toque para registrar o pagamento"
            ItemRow(debtor.name, detail, money(debtor.totalCents, hidden)) { open(Draft(debtor = debtor)) }
        }
    }
}

@Composable
fun InstallmentsSection(state: UiState) {
    val list = activeInstallments(state.transactions)
    if (list.isEmpty()) return
    Section("Parcelamentos") {
        list.forEach {
            ItemRow(it.name, "${it.paid} de ${it.count} já lançadas · falta", money(it.remainingCents, state.prefs.hideValues))
        }
    }
}

/** Cadastro das contas fixas (aba Mais). */
@Composable
fun RecurringSection(state: UiState, viewModel: AppViewModel) {
    var editing by remember { mutableStateOf<Recurring?>(null) }

    Section("Contas fixas") {
        state.recurring.forEach {
            val kind = if (it.type == TxType.INCOME) "Receita" else "Despesa"
            ItemRow(it.description, "$kind · dia ${it.day}", money(it.amountCents, state.prefs.hideValues)) { editing = it }
        }
        TextButton(onClick = { editing = Recurring(description = "", amountCents = 0, type = TxType.EXPENSE, day = 5) }) {
            Text("Adicionar conta fixa")
        }
    }

    editing?.let { current ->
        val exists = state.recurring.any { it.id == current.id }
        RecurringDialog(
            current, state,
            onSave = viewModel::save,
            onDelete = if (exists) ({ viewModel.delete(current) }) else null,
            onDismiss = { editing = null }
        )
    }
}

@Composable
private fun RecurringDialog(
    item: Recurring,
    state: UiState,
    onSave: (Recurring) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var description by remember { mutableStateOf(item.description) }
    var amount by remember {
        mutableStateOf(if (item.amountCents > 0) "%d,%02d".format(item.amountCents / 100, item.amountCents % 100) else "")
    }
    var type by remember { mutableStateOf(item.type) }
    var day by remember { mutableStateOf(item.day) }
    var categoryId by remember { mutableStateOf(item.categoryId) }
    // Destino codificado como (é cartão, id)
    var source by remember {
        mutableStateOf(item.cardId?.let { true to it } ?: (false to (item.accountId ?: state.accounts.firstOrNull()?.id)))
    }
    val cents = parseMoney(amount)

    FormDialog(
        "Conta fixa",
        canSave = description.isNotBlank() && cents != null && cents > 0 && source.second != null,
        onSave = {
            onSave(
                item.copy(
                    description = description.trim(), amountCents = cents!!, type = type, day = day,
                    categoryId = categoryId,
                    accountId = source.second.takeIf { !source.first },
                    cardId = source.second.takeIf { source.first }
                )
            )
        },
        onDelete = onDelete,
        onDismiss = onDismiss
    ) {
        Picker("Tipo", listOf(TxType.EXPENSE to "Despesa", TxType.INCOME to "Receita"), type) {
            type = it
            categoryId = null
            if (it == TxType.INCOME && source.first) source = false to state.accounts.firstOrNull()?.id
        }
        TextInput("Nome (ex.: Aluguel)", description, { description = it })
        TextInput("Valor (R$)", amount, { amount = it }, number = true)
        Picker("Dia", (1..31).map { it to "Dia $it" }, day) { day = it }

        val accounts = state.accounts.map { (false to (it.id as String?)) to it.name }
        val cards = if (type == TxType.INCOME) emptyList()
        else state.cards.map { (true to (it.id as String?)) to "Cartão ${it.name}" }
        Picker("Conta ou cartão", accounts + cards, source) { source = it }

        val names = state.categories.associate { it.id to it.name }
        val categories = listOf<Pair<String?, String>>(null to "Sem categoria") +
            state.categories.filter { it.type == type }
                .map { c -> c.id to (c.parentId?.let { "${names[it]} › ${c.name}" } ?: c.name) }
                .sortedBy { it.second }
        Picker("Categoria", categories, categoryId) { categoryId = it }
    }
}
