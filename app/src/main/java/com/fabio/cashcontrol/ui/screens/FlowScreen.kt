package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.*
import com.fabio.cashcontrol.ui.components.*
import com.fabio.cashcontrol.ui.theme.*
import java.time.YearMonth

/** Lista de despesas ou de receitas do mês, com as etiquetas de categoria. */
@Composable
fun FlowScreen(
    type: TxType,
    state: UiState,
    viewModel: AppViewModel,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    nav: Nav
) {
    val hidden = state.prefs.hideValues
    var query by remember { mutableStateOf("") }
    val summary = monthSummary(state.transactions, month)
    val total = if (type == TxType.INCOME) summary.plannedIncomeCents else summary.plannedExpenseCents
    val color = if (type == TxType.INCOME) IncomeColor else ExpenseColor
    val list = state.transactions.filter {
        it.type == type && YearMonth.from(it.date) == month &&
            (query.isBlank() || it.description.contains(query.trim(), ignoreCase = true))
    }.sortedByDescending { it.date }

    Box(Modifier.fillMaxSize()) {
        Column {
            TopBar(if (type == TxType.INCOME) "Receitas" else "Despesas", money(total, hidden), nav.back)
            MonthSelector(month, onMonth)
            Box(Modifier.padding(horizontal = 16.dp)) { TextInput("Buscar", query, { query = it }) }
            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                if (list.isEmpty()) item { EmptyText("Nada por aqui neste mês.") }
                items(list, key = { it.id }) { tx ->
                    FlowItem(tx, state, onToggle = { viewModel.togglePending(tx) }) { nav.form(Draft(existing = tx)) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }
            }
        }
        FloatingActionButton(
            onClick = { nav.form(Draft(type = type)) },
            containerColor = color,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp)
        ) { Icon(Icons.Default.Add, "Adicionar") }
    }
}

/** O círculo marca como pago/pendente; o restante abre a edição. */
@Composable
private fun FlowItem(tx: Transaction, state: UiState, onToggle: () -> Unit, onClick: () -> Unit) {
    val category = state.categories.firstOrNull { it.id == tx.categoryId }
    val parent = state.categories.firstOrNull { it.id == category?.parentId } ?: category
    val many = tx.splits.mapNotNull { split -> state.categories.firstOrNull { it.id == split.categoryId } }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.clip(CircleShape).clickable(onClick = onToggle)) {
            IconCircle(
                if (tx.pending) Icons.Default.Schedule else Icons.Default.Check,
                if (tx.pending) Color(0xFFF29F30) else IncomeColor
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(whereOf(tx, state), style = MaterialTheme.typography.bodySmall, color = Gray, maxLines = 1)
            Text(tx.description, maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (many.size > 1) {
                    // Multicategorias: mostra as duas primeiras e quantas faltam
                    many.take(2).forEach { Tag(it.name, Color(it.color)) }
                    if (many.size > 2) Tag("+${many.size - 2}", Gray)
                } else {
                    parent?.let { Tag(it.name, Color(it.color)) }
                    category?.takeIf { it.parentId != null }?.let { Tag(it.name, Color(it.color)) }
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                tx.date.weekLabel() + (tx.time?.let { " ${it.label()}" } ?: ""),
                style = MaterialTheme.typography.bodySmall, color = Gray)
            MoneyText(money(tx.amountCents, state.prefs.hideValues))
        }
    }
}
