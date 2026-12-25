package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.*
import com.fabio.cashcontrol.ui.components.*
import com.fabio.cashcontrol.ui.theme.*
import java.time.LocalDate
import java.time.YearMonth

/** Área de cartões: um bloco por cartão com limite, datas e a fatura do mês. */
@Composable
fun CardsScreen(
    state: UiState,
    viewModel: AppViewModel,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    nav: Nav
) {
    var editing by remember { mutableStateOf<CreditCard?>(null) }
    var creating by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { MonthSelector(month, onMonth) }
        items(state.cards, key = { it.id }) { card ->
            CardPanel(card, state, viewModel, month, nav) { editing = card }
        }
        item {
            if (state.cards.isEmpty()) EmptyText("Cadastre um cartão para acompanhar as faturas.")
            OutlinedButton(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) { Text("Adicionar cartão") }
        }
    }

    val card = editing
    if (creating || card != null) {
        // Só permite excluir cartão sem lançamentos, para não deixar dados soltos
        val unused = card != null && state.transactions.none { it.cardId == card.id } &&
            state.recurring.none { it.cardId == card.id }
        CardDialog(
            card = card,
            accounts = state.accounts,
            position = state.cards.size,
            onSave = viewModel::save,
            onDelete = if (unused) ({ viewModel.delete(card!!) }) else null,
            onDismiss = { creating = false; editing = null }
        )
    }
}

@Composable
private fun CardPanel(
    card: CreditCard,
    state: UiState,
    viewModel: AppViewModel,
    month: YearMonth,
    nav: Nav,
    onEdit: () -> Unit
) {
    val hidden = state.prefs.hideValues
    val total = invoiceTotal(card, month, state.transactions)
    val paid = invoicePaid(card, month, state.transactions)
    val used = usedLimit(card, state.transactions)
    val fraction = used.toFloat() / card.limitCents.coerceAtLeast(1)
    val account = state.accounts.firstOrNull { it.id == card.accountId }

    Panel {
        ListRow(
            card.name, card.brand,
            onClick = { nav.push(Screen.CardDetail(card.id)) },
            leading = { BankAvatar(card.bank, 44.dp) },
            trailing = {
                IconButton(onClick = { nav.form(Draft(type = TxType.EXPENSE, onCard = true, cardId = card.id)) }) {
                    Icon(Icons.Default.Add, "Nova despesa no cartão")
                }
                IconButton(onClick = { nav.push(Screen.CardDetail(card.id)) }) {
                    Icon(Icons.AutoMirrored.Filled.ListAlt, "Ver fatura")
                }
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "Editar cartão") }
            }
        )
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row {
                Info("Limite", money(card.limitCents, hidden), Alignment.Start)
                Info("Em aberto", money(used, hidden), Alignment.CenterHorizontally)
                Info("Disponível", money(card.limitCents - used, hidden), Alignment.End, IncomeColor)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { fraction.coerceIn(0f, 1f) },
                    color = Color(0xFFF29F30),
                    trackColor = MaterialTheme.colorScheme.background,
                    modifier = Modifier.weight(1f).height(10.dp)
                )
                Text(" ${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
            }
            HorizontalDivider()
            Row {
                Info("Conta", account?.name ?: "—", Alignment.Start)
                Info("Fechamento", closingDate(month, card).shortLabel(), Alignment.CenterHorizontally)
                Info("Vencimento", dueDate(month, card).shortLabel(), Alignment.End)
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Fatura", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                MoneyText(money(total, hidden))
            }
            InvoiceStatus(card, month, total, paid, state, viewModel, nav)
        }
    }
}

/** Situação da fatura com o botão de pagar ou reabrir. */
@Composable
fun InvoiceStatus(
    card: CreditCard,
    month: YearMonth,
    total: Long,
    paid: Long,
    state: UiState,
    viewModel: AppViewModel,
    nav: Nav
) {
    val current = invoiceOf(LocalDate.now(), card)
    val isPaid = total > 0 && paid >= total
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            when {
                isPaid -> Tag("✓ Paga", IncomeColor)
                month > current -> Tag("Futura", Gray)
                month == current -> Tag("Aberta", Color(0xFF4CC3FF))
                else -> Tag("Fechada", ExpenseColor)
            }
        }
        if (paid > 0) {
            TextButton(onClick = { viewModel.deleteAll(invoicePayments(card, month, state.transactions)) }) {
                Text("Reabrir fatura")
            }
        }
        if (total > paid) {
            TextButton(onClick = {
                nav.form(Draft(type = TxType.CARD_PAYMENT, cardId = card.id, invoice = month, amountCents = total - paid))
            }) { Text("Pagar") }
        }
    }
}

/** Título pequeno e valor, dividindo a linha em colunas iguais. */
@Composable
fun RowScope.Info(label: String, value: String, align: Alignment.Horizontal, color: Color = Color.Unspecified) {
    Column(Modifier.weight(1f), horizontalAlignment = align) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Gray)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = color, maxLines = 1)
    }
}
