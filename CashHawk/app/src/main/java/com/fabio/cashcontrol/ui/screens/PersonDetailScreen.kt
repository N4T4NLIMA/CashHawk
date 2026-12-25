package com.fabio.cashcontrol.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.*
import com.fabio.cashcontrol.ui.components.*
import com.fabio.cashcontrol.ui.export.shareStatementPdf
import com.fabio.cashcontrol.ui.theme.*
import java.time.YearMonth

/** Extrato de uma pessoa: os gastos dela que vencem no mês, pagamentos e exportação em PDF. */
@Composable
fun PersonDetailScreen(
    id: String,
    state: UiState,
    viewModel: AppViewModel,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    nav: Nav
) {
    val person = state.people.firstOrNull { it.id == id } ?: return
    val context = LocalContext.current
    val hidden = state.prefs.hideValues
    var editing by remember { mutableStateOf(false) }

    val statement = personStatement(person, month, state.transactions, state.categories, state.cards, state.accounts)
    val payments = state.transactions.filter {
        it.type == TxType.REPAYMENT && it.personId == id && YearMonth.from(it.date) == month
    }
    // Só exclui quem não aparece em nenhum lançamento
    val used = state.transactions.any { tx -> tx.personId == id || tx.shares.any { it.personId == id } } ||
        state.recurring.any { r -> r.shares.any { it.personId == id } }

    Column(Modifier.fillMaxSize()) {
        TopBar(person.name, "Em aberto: ${money(statement.balanceCents, hidden)}", nav.back) {
            IconButton(onClick = { editing = true }) { Icon(Icons.Default.Edit, "Editar") }
        }
        MonthSelector(month, onMonth)
        LazyColumn(contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 24.dp)) {
            item {
                Panel {
                    Row(Modifier.padding(horizontal = 16.dp)) {
                        Info("Total do mês", money(statement.totalCents, hidden), Alignment.Start)
                        Info("Parceladas", money(statement.installmentCents, hidden), Alignment.CenterHorizontally)
                        Info("Recebido", money(statement.receivedCents, hidden), Alignment.End, IncomeColor)
                    }
                    Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                runCatching { shareStatementPdf(context, statement) }.onFailure {
                                    Toast.makeText(context, "Não foi possível gerar o PDF.", Toast.LENGTH_LONG).show()
                                }
                            },
                            enabled = statement.lines.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) { Text("Exportar PDF") }
                        OutlinedButton(
                            onClick = {
                                nav.form(
                                    Draft(
                                        type = TxType.INCOME, personId = id,
                                        amountCents = statement.balanceCents.takeIf { it > 0 }
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Receber") }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (statement.lines.isEmpty()) item { EmptyText("Nenhum gasto vencendo neste mês.") }
            items(statement.lines, key = { it.tx.id }) { line ->
                ListRow(
                    line.tx.description,
                    "${line.launched.label()} · vence ${line.due.shortLabel()}" +
                        (line.card.takeIf { it.isNotEmpty() }?.let { " · $it" } ?: ""),
                    onClick = { nav.form(Draft(existing = line.tx)) },
                    trailing = { MoneyText(money(line.cents, hidden)) }
                )
            }
            if (payments.isNotEmpty()) {
                item { DayHeader("Pagamentos recebidos") }
                items(payments, key = { it.id }) { tx -> CompactRow(tx, state) { nav.form(Draft(existing = tx)) } }
            }
        }
    }

    if (editing) {
        PersonDialog(
            person, viewModel::save,
            onDelete = if (!used) ({ viewModel.delete(person); nav.back() }) else null,
            onDismiss = { editing = false }
        )
    }
}
