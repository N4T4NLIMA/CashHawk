package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import com.fabio.cashcontrol.ui.theme.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.AppViewModel
import com.fabio.cashcontrol.ui.UiState
import com.fabio.cashcontrol.ui.components.*
import java.time.LocalDate
import java.time.YearMonth

/** Área de cartão de crédito: limite, faturas por mês e pagamento. */
@Composable
fun CardsScreen(state: UiState, viewModel: AppViewModel, open: (Draft) -> Unit, modifier: Modifier = Modifier) {
    var editing by remember { mutableStateOf<CreditCard?>(null) }
    var creating by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        items(state.cards, key = { it.id }) { card ->
            CardPanel(card, state, open) { editing = card }
        }
        item {
            if (state.cards.isEmpty()) EmptyText("Cadastre um cartão para acompanhar as faturas.")
            OutlinedButton(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) { Text("Adicionar cartão") }
        }
    }

    if (creating || editing != null) {
        val card = editing
        CardDialog(
            card = card,
            // Só permite excluir cartão sem lançamentos, para não deixar dados soltos
            onDelete = card?.takeIf { c ->
                state.transactions.none { it.cardId == c.id } && state.recurring.none { it.cardId == c.id }
            }
                ?.let { c -> { viewModel.delete(c) } },
            onSave = viewModel::save,
            onDismiss = { creating = false; editing = null }
        )
    }
}

@Composable
private fun CardPanel(card: CreditCard, state: UiState, open: (Draft) -> Unit, onEdit: () -> Unit) {
    val hidden = state.prefs.hideValues
    var invoice by remember(card) { mutableStateOf(invoiceOf(LocalDate.now(), card)) }
    val total = invoiceTotal(card, invoice, state.transactions)
    val paid = invoicePaid(card, invoice, state.transactions)
    val used = usedLimit(card, state.transactions)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Topo colorido do cartão (toque para editar)
        val color = colorFor(card.name)
        val ink = if (color.luminance() > 0.35f) Color(0xFF111114) else Color.White
        Column(
            Modifier.fillMaxWidth().background(color, RoundedCornerShape(32.dp))
                .clickable(onClick = onEdit).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(card.name, color = ink, style = MaterialTheme.typography.titleMedium)
            Text(
                money(card.limitCents - used, hidden), color = ink,
                style = MaterialTheme.typography.headlineLarge,
                fontFamily = NumberFont, fontWeight = FontWeight.ExtraBold
            )
            Text("disponível de ${money(card.limitCents, hidden)}", color = ink, style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(
                progress = { (used.toFloat() / card.limitCents.coerceAtLeast(1)).coerceIn(0f, 1f) },
                color = ink,
                trackColor = ink.copy(alpha = 0.3f),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Section("Faturas") {
            MonthSelector(invoice) { invoice = it }
            ItemRow(
                when {
                    total > 0 && paid >= total -> "Fatura paga"
                    invoice > invoiceOf(LocalDate.now(), card) -> "Fatura futura"
                    invoice == invoiceOf(LocalDate.now(), card) -> "Fatura aberta"
                    else -> "Fatura fechada"
                },
                "Vence em ${dueDate(invoice, card).label()}",
                money(total, hidden)
            )
            invoiceItems(card, invoice, state.transactions).forEach { tx ->
                ItemRow(tx.description, tx.date.label(), money(tx.amountCents, hidden)) { open(Draft(existing = tx)) }
            }
            // Pagamentos já feitos (toque para corrigir ou excluir)
            state.transactions
                .filter { it.cardId == card.id && it.type == TxType.CARD_PAYMENT && it.invoice == invoice }
                .forEach { tx ->
                    ItemRow("Pagamento", tx.date.label(), money(tx.amountCents, hidden)) { open(Draft(existing = tx)) }
                }
            if (total > paid) {
                Button(
                    onClick = { open(Draft(card = card, invoice = invoice, amountCents = total - paid)) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) { Text("Pagar ${money(total - paid, hidden)}") }
            }
        }
    }
}

@Composable
private fun CardDialog(
    card: CreditCard?,
    onSave: (CreditCard) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(card?.name ?: "") }
    var limit by remember { mutableStateOf(card?.let { "%d,%02d".format(it.limitCents / 100, it.limitCents % 100) } ?: "") }
    var closing by remember { mutableStateOf(card?.closingDay ?: 1) }
    var due by remember { mutableStateOf(card?.dueDay ?: 10) }
    val days = (1..31).map { it to "Dia $it" }
    val cents = parseMoney(limit)

    FormDialog(
        title = if (card == null) "Novo cartão" else "Editar cartão",
        canSave = name.isNotBlank() && cents != null && cents > 0,
        onSave = {
            val base = card ?: CreditCard(name = "", limitCents = 0, closingDay = 1, dueDay = 10)
            onSave(base.copy(name = name.trim(), limitCents = cents!!, closingDay = closing, dueDay = due))
        },
        onDelete = onDelete,
        onDismiss = onDismiss
    ) {
        TextInput("Nome (ex.: Nubank)", name, { name = it })
        TextInput("Limite (R$)", limit, { limit = it }, number = true)
        Picker("Fechamento", days, closing) { closing = it }
        Picker("Vencimento", days, due) { due = it }
    }
}
