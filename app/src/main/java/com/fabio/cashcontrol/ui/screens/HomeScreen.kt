package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.data.HomeBlock
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.*
import com.fabio.cashcontrol.ui.components.*
import com.fabio.cashcontrol.ui.theme.*
import java.time.YearMonth

/** Tela inicial: saldo, atalhos do mês, sugestões e os blocos na ordem escolhida. */
@Composable
fun HomeScreen(
    state: UiState,
    viewModel: AppViewModel,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    nav: Nav
) {
    val hidden = state.prefs.hideValues
    val summary = monthSummary(state.transactions, month)
    val balance = state.accounts.sumOf { accountBalance(it, state.transactions) }
    val forecast = state.accounts.sumOf {
        accountBalance(it, state.transactions, month.atEndOfMonth(), withPending = true)
    }
    var organizing by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MonthSelector(month, onMonth, Modifier.weight(1f))
                IconButton(onClick = viewModel::toggleHideValues) {
                    Icon(
                        if (hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        if (hidden) "Mostrar valores" else "Ocultar valores"
                    )
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Saldo", color = Gray)
                Text(
                    money(balance, hidden), style = MaterialTheme.typography.displaySmall,
                    fontFamily = NumberFont, fontWeight = FontWeight.ExtraBold
                )
                Text("Previsto ${money(forecast, hidden)}", style = MaterialTheme.typography.bodySmall, color = Gray)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val ink = MaterialTheme.colorScheme.onSurface
                FlowCard(
                    "Receitas", money(summary.incomeCents, hidden), money(summary.plannedIncomeCents, hidden),
                    Icons.Default.ArrowDownward, IncomeGradient, Color.White
                ) { nav.push(Screen.Flow(TxType.INCOME)) }
                FlowCard(
                    "Despesas", money(summary.expenseCents, hidden), money(summary.plannedExpenseCents, hidden),
                    Icons.Default.ArrowUpward, Brush.horizontalGradient(listOf(ink, Gray)),
                    MaterialTheme.colorScheme.background
                ) { nav.push(Screen.Flow(TxType.EXPENSE)) }
            }
        }
        item {
            val invoices = state.cards.sumOf { invoiceTotal(it, month, state.transactions) }
            val open = state.cards.sumOf { usedLimit(it, state.transactions) }
            Panel(onClick = { nav.tab(MainTab.CARDS) }) {
                ListRow(
                    title = money(invoices, hidden),
                    detail = "Faturas de cartão no mês",
                    leading = { IconCircle(Icons.Default.CreditCard, Color(0xFF4CC3FF)) },
                    trailing = {
                        Column(horizontalAlignment = Alignment.End) {
                            MoneyText(money(open, hidden))
                            Text("em aberto", style = MaterialTheme.typography.bodySmall, color = Gray)
                        }
                    }
                )
            }
        }

        // Notificações lidas, esperando confirmação
        if (state.suggestions.isNotEmpty()) item {
            Panel("Para confirmar (${state.suggestions.size})") {
                state.suggestions.forEach { s ->
                    ListRow(
                        s.description, "${s.bank} · ${s.method.label} · toque para revisar",
                        onClick = { nav.form(Draft(suggestion = s)) },
                        leading = { BankAvatar(s.bankKey, 32.dp) },
                        trailing = {
                            MoneyText(money(s.amountCents, hidden))
                            IconButton(onClick = { viewModel.ignore(s) }) { Icon(Icons.Default.Close, "Ignorar") }
                        }
                    )
                }
            }
        }

        items(state.prefs.homeOrder, key = { it.name }) { block ->
            when (block) {
                HomeBlock.ACCOUNTS -> AccountsBlock(state, nav)
                HomeBlock.BILLS -> BillsBlock(state, viewModel, nav)
                HomeBlock.PEOPLE -> PeopleBlock(state, nav)
                HomeBlock.CHART -> ChartBlock(state, month, nav)
                HomeBlock.SAVINGS -> SavingsBlock(state, month)
                HomeBlock.INSTALLMENTS -> InstallmentsBlock(state)
                HomeBlock.LIMIT -> LimitBlock(state, month)
            }
        }

        item {
            TextButton(onClick = { organizing = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.Sort, null)
                Spacer(Modifier.width(8.dp))
                Text("Organizar início")
            }
        }
    }

    if (organizing) {
        OrderDialog(state.prefs.homeOrder, viewModel::setHomeOrder) { organizing = false }
    }
}

/** Cartão colorido de receitas ou despesas; toque para abrir a lista. */
@Composable
private fun RowScope.FlowCard(
    label: String,
    value: String,
    planned: String,
    icon: ImageVector,
    background: Brush,
    ink: Color,
    onClick: () -> Unit
) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(background)
            .clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp), ink)
            Text(label, color = ink, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 8.dp))
        }
        MoneyText(value, color = ink)
        Text("Previsto $planned", color = ink, style = MaterialTheme.typography.bodySmall, maxLines = 1)
    }
}

/** Sobe e desce os blocos da tela inicial. */
@Composable
private fun OrderDialog(order: List<HomeBlock>, onChange: (List<HomeBlock>) -> Unit, onDismiss: () -> Unit) {
    fun move(from: Int, to: Int) {
        if (to in order.indices) onChange(order.toMutableList().apply { add(to, removeAt(from)) })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Organizar início") },
        text = {
            Column {
                order.forEachIndexed { i, block ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(block.label, Modifier.weight(1f))
                        IconButton(onClick = { move(i, i - 1) }, enabled = i > 0) {
                            Icon(Icons.Default.KeyboardArrowUp, "Subir")
                        }
                        IconButton(onClick = { move(i, i + 1) }, enabled = i < order.lastIndex) {
                            Icon(Icons.Default.KeyboardArrowDown, "Descer")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Pronto") } }
    )
}
