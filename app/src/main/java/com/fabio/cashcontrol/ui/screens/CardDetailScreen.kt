package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.*
import com.fabio.cashcontrol.ui.components.*
import java.time.YearMonth

/** A fatura de um cartão, com os gastos separados por dia. */
@Composable
fun CardDetailScreen(
    cardId: String,
    state: UiState,
    viewModel: AppViewModel,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    nav: Nav
) {
    val card = state.cards.firstOrNull { it.id == cardId } ?: return
    val hidden = state.prefs.hideValues
    val total = invoiceTotal(card, month, state.transactions)
    val paid = invoicePaid(card, month, state.transactions)
    val items = invoiceItems(card, month, state.transactions)

    Column(Modifier.fillMaxSize()) {
        TopBar(card.name, "Vence em ${dueDate(month, card).label()}", nav.back) {
            IconButton(onClick = {
                nav.form(Draft(type = TxType.EXPENSE, onCard = true, cardId = card.id))
            }) { Icon(Icons.Default.Add, "Nova despesa no cartão") }
        }
        MonthSelector(month, onMonth)
        LazyColumn(contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 24.dp)) {
            item {
                Panel {
                    Row(Modifier.padding(horizontal = 16.dp)) {
                        Info("Limite", money(card.limitCents, hidden), Alignment.Start)
                        Info(
                            "Limite disp.", money(card.limitCents - usedLimit(card, state.transactions), hidden),
                            Alignment.CenterHorizontally
                        )
                        Info("Fatura", money(total, hidden), Alignment.End)
                    }
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        InvoiceStatus(card, month, total, paid, state, viewModel, nav)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (items.isEmpty()) item { EmptyText("Nenhum gasto nesta fatura.") }
            items.groupBy { it.date }.entries.sortedByDescending { it.key }.forEach { (date, list) ->
                item(key = date.toString()) { DayHeader(date.headerLabel()) }
                items(list, key = { it.id }) { tx -> CompactRow(tx, state) { nav.form(Draft(existing = tx)) } }
            }
            val payments = invoicePayments(card, month, state.transactions)
            if (payments.isNotEmpty()) {
                item { DayHeader("Pagamentos") }
                items(payments, key = { it.id }) { tx -> CompactRow(tx, state) { nav.form(Draft(existing = tx)) } }
            }
        }
    }
}
