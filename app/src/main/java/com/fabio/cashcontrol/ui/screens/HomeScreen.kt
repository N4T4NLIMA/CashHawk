package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.fabio.cashcontrol.ui.theme.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.foundation.clickable
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.AppViewModel
import com.fabio.cashcontrol.ui.UiState
import com.fabio.cashcontrol.ui.components.*
import java.time.YearMonth

/** Visão geral: saldo, mês, sugestões pendentes, categorias e contas. */
@Composable
fun HomeScreen(
    state: UiState,
    viewModel: AppViewModel,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    open: (Draft) -> Unit,
    modifier: Modifier = Modifier
) {
    val hidden = state.prefs.hideValues
    val balances = state.accounts.map { it to accountBalance(it, state.transactions) }
    val summary = monthSummary(state.transactions, month)
    val byCategory = expensesByCategory(state.transactions, state.categories, month)

    var expanded by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { MonthSelector(month, onMonth) }
                    IconButton(
                        onClick = viewModel::toggleHideValues,
                        modifier = Modifier.padding(start = 8.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                    ) {
                        Icon(
                            if (hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            if (hidden) "Mostrar valores" else "Ocultar valores"
                        )
                    }
                }
                Column(Modifier.padding(start = 8.dp)) {
                    Text("Saldo nas contas", color = Gray)
                    Text(
                        money(balances.sumOf { it.second }, hidden),
                        style = MaterialTheme.typography.displaySmall,
                        fontFamily = NumberFont,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Despesas usa o degradê invertido em relação ao fundo, como no Ivy
                    val ink = MaterialTheme.colorScheme.onSurface
                    FlowCard("Receitas", money(summary.incomeCents, hidden), Icons.Default.ArrowDownward,
                        IncomeGradient, Color.White)
                    FlowCard("Despesas", money(summary.expenseCents, hidden), Icons.Default.ArrowUpward,
                        Brush.horizontalGradient(listOf(ink, Gray)), MaterialTheme.colorScheme.background)
                }
            }
        }

        if (state.suggestions.isNotEmpty()) item {
            Section("Para confirmar (${state.suggestions.size})") {
                state.suggestions.forEach { s ->
                    ItemRow(
                        s.description,
                        "${s.bank} · ${s.method.label} · toque para revisar",
                        money(s.amountCents, hidden),
                        if (s.type == TxType.INCOME) IncomeColor else ExpenseColor
                    ) { open(Draft(suggestion = s)) }
                    TextButton(onClick = { viewModel.ignore(s) }, modifier = Modifier.padding(start = 4.dp)) {
                        Text("Ignorar")
                    }
                }
            }
        }

        state.prefs.limitCents?.takeIf { it > 0 }?.let { limit ->
            item {
                val over = summary.expenseCents > limit
                Section("Limite do mês") {
                    Bar(
                        "Limite de ${money(limit, hidden)}" + if (over) " · ultrapassado" else "",
                        summary.expenseCents.toFloat() / limit,
                        if (over) ExpenseColor else Purple
                    )
                }
            }
        }

        item { BillsSection(state, viewModel, open) }
        item { DebtorsSection(state, open) }
        item { InstallmentsSection(state) }

        item {
            Section("Gastos por categoria") {
                if (byCategory.isEmpty()) EmptyText("Nenhuma despesa neste mês.")
                byCategory.forEach { (name, total) ->
                    // Toque na categoria para ver as subcategorias
                    Column(Modifier.clickable { expanded = if (expanded == name) null else name }) {
                        Bar("$name · ${money(total, hidden)}", total.toFloat() / byCategory.first().second, colorFor(name))
                    }
                    if (expanded == name) {
                        expensesBySubcategory(state.transactions, state.categories, month, name).forEach { (sub, value) ->
                            ItemRow("    $sub", value = money(value, hidden))
                        }
                    }
                }
            }
        }

        item {
            Section("Contas") {
                balances.forEach { (account, balance) -> ItemRow(account.name, value = money(balance, hidden)) }
            }
        }

    }
}

/** Barra fina usada no limite e nas categorias (dispensa biblioteca de gráficos). */
@Composable
private fun Bar(
    label: String,
    fraction: Float,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = color,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Cartão colorido de receitas ou despesas. */
@Composable
private fun RowScope.FlowCard(label: String, value: String, icon: ImageVector, background: Brush, ink: Color) {
    Column(
        Modifier.weight(1f).background(background, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp), ink)
            Text(label, color = ink, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 8.dp))
        }
        Text(value, color = ink, fontFamily = NumberFont, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
