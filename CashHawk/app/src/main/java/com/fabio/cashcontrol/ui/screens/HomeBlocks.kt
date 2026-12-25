package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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

/* Os blocos da tela inicial. Os que não têm o que mostrar ficam escondidos. */

@Composable
fun AccountsBlock(state: UiState, nav: Nav) {
    val hidden = state.prefs.hideValues
    val balances = state.accounts.map { it to accountBalance(it, state.transactions) }
    Panel("Contas", action = { TextButton(onClick = { nav.push(Screen.Accounts) }) { Text("Ver") } }) {
        balances.forEach { (account, balance) ->
            ListRow(
                account.name,
                onClick = { nav.push(Screen.Accounts) },
                leading = { BankAvatar(account.bank, 36.dp) },
                trailing = { MoneyText(money(balance, hidden)) }
            )
        }
        ListRow("Total", trailing = { MoneyText(money(balances.sumOf { it.second }, hidden)) })
    }
}

@Composable
fun BillsBlock(state: UiState, viewModel: AppViewModel, nav: Nav) {
    val bills = pendingBills(state.recurring, state.transactions)
    if (bills.isEmpty()) return
    Panel("Contas fixas a confirmar") {
        bills.forEach { bill ->
            val late = bill.due.isBefore(LocalDate.now())
            ListRow(
                bill.recurring.description,
                (if (late) "Venceu em " else "Vence em ") + bill.due.label(),
                onClick = { nav.form(Draft(bill = bill)) },
                trailing = {
                    MoneyText(
                        money(bill.recurring.amountCents, state.prefs.hideValues),
                        color = if (late) ExpenseColor else MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(onClick = { viewModel.skip(bill) }) { Text("Pular") }
                }
            )
        }
    }
}

@Composable
fun PeopleBlock(state: UiState, nav: Nav) {
    val owing = debts(state.transactions, state.people).filter { it.totalCents > 0 }
    if (owing.isEmpty()) return
    Panel("Quem me deve", onClick = { nav.push(Screen.People) }) {
        owing.forEach { debt ->
            ListRow(
                debt.person.name,
                leading = { IconCircle(Icons.Default.Person, Color(0xFFF27AA2), 32.dp) },
                trailing = { MoneyText(money(debt.totalCents, state.prefs.hideValues), color = IncomeColor) }
            )
        }
    }
}

/** Gráfico de rosca com as quatro maiores categorias e o restante somado. */
@Composable
fun ChartBlock(state: UiState, month: YearMonth, nav: Nav) {
    val hidden = state.prefs.hideValues
    val totals = categoryTotals(state.transactions, state.categories, month)
    val top = totals.take(4)
    val rest = totals.drop(4).sumOf { it.cents }

    Panel("Despesas por categoria", onClick = { nav.push(Screen.Categories) }) {
        if (totals.isEmpty()) {
            EmptyText("Nenhuma despesa neste mês.")
            return@Panel
        }
        val slices = top.map { it.cents to Color(it.category?.color ?: 0xFF9E9E9E) } +
            if (rest > 0) listOf(rest to Color(0xFF7986CB)) else emptyList()
        Spacer(Modifier.height(12.dp))
        DonutChart(slices, money(totals.sumOf { it.cents }, hidden))
        Spacer(Modifier.height(12.dp))
        top.forEach { total ->
            ListRow(
                total.category?.name ?: "Sem categoria",
                money(total.cents, hidden),
                leading = { CategoryBadge(total.category, 36.dp) }
            )
        }
        if (rest > 0) {
            ListRow(
                "Demais categorias", money(rest, hidden),
                leading = { IconCircle(Icons.Default.Category, Color(0xFF7986CB), 36.dp) }
            )
        }
    }
}

@Composable
fun SavingsBlock(state: UiState, month: YearMonth) {
    val hidden = state.prefs.hideValues
    val savings = monthSavings(state.transactions, month)
    if (savings.incomeCents == 0L && savings.expenseCents == 0L) return
    Panel("Economia mensal") {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Gauge(savings.percent)
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text("Receitas", style = MaterialTheme.typography.bodySmall, color = Gray)
                MoneyText(money(savings.incomeCents, hidden), color = IncomeColor)
                Text("Despesas", style = MaterialTheme.typography.bodySmall, color = Gray)
                MoneyText(money(savings.expenseCents, hidden), color = ExpenseColor)
                Text("Economizado", style = MaterialTheme.typography.bodySmall, color = Gray)
                MoneyText(money(savings.savedCents, hidden))
            }
        }
    }
}

@Composable
fun InstallmentsBlock(state: UiState) {
    val list = activeInstallments(state.transactions)
    if (list.isEmpty()) return
    Panel("Parcelamentos") {
        list.forEach { item ->
            ListRow(
                item.name, "${item.paid} de ${item.count} parcelas",
                trailing = { MoneyText(money(item.remainingCents, state.prefs.hideValues)) }
            )
        }
    }
}

@Composable
fun LimitBlock(state: UiState, month: YearMonth) {
    val limit = state.prefs.limitCents?.takeIf { it > 0 } ?: return
    val spent = budgetSpent(state.transactions, month)
    Panel("Limite do mês") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${money(spent, state.prefs.hideValues)} de ${money(limit, state.prefs.hideValues)}" +
                    if (spent > limit) " · ultrapassado" else ""
            )
            LinearProgressIndicator(
                progress = { (spent.toFloat() / limit).coerceIn(0f, 1f) },
                color = if (spent > limit) ExpenseColor else Purple,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
