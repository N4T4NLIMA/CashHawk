package com.fabio.cashcontrol.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.UiState
import com.fabio.cashcontrol.ui.components.*
import com.fabio.cashcontrol.ui.theme.colorFor
import java.io.File
import java.time.YearMonth

/** Extrato do mês com busca, filtro por tipo e exportação. */
@Composable
fun HistoryScreen(
    state: UiState,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    open: (Draft) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<TxType?>(null) }

    val categories = state.categories.associateBy { it.id }
    val accounts = state.accounts.associate { it.id to it.name }
    val cards = state.cards.associate { it.id to it.name }

    val list = state.transactions.filter { tx ->
        YearMonth.from(tx.date) == month &&
            (filter == null || tx.type == filter) &&
            (query.isBlank() || tx.description.contains(query.trim(), ignoreCase = true) ||
                categories[tx.categoryId]?.name?.contains(query.trim(), ignoreCase = true) == true)
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MonthSelector(month, onMonth)
        Row {
            Box(Modifier.weight(1f)) { TextInput("Buscar", query, { query = it }) }
            IconButton(onClick = { share(context, toCsv(list, state.categories)) }) {
                Icon(Icons.Default.Share, "Exportar CSV")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null to "Tudo", TxType.INCOME to "Receitas", TxType.EXPENSE to "Despesas").forEach { (type, label) ->
                FilterChip(selected = filter == type, onClick = { filter = type }, label = { Text(label) })
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (list.isEmpty()) item { EmptyText("Nada por aqui neste mês.") }
            items(list, key = { it.id }) { tx ->
                val where = cards[tx.cardId] ?: accounts[tx.accountId] ?: "?"
                val kind = when (tx.type) {
                    TxType.TRANSFER -> "Para ${accounts[tx.toAccountId] ?: "?"}"
                    TxType.CARD_PAYMENT -> "Fatura"
                    TxType.REPAYMENT -> "Reembolso"
                    else -> categories[tx.categoryId]?.name ?: "Sem categoria"
                }
                TransactionCard(
                    tx.description,
                    tx.date.label() + if (tx.sharedCents > 0) " · ${tx.person}: ${money(tx.sharedCents, state.prefs.hideValues)}" else "",
                    listOf(kind to colorFor(kind), where to colorFor(where)),
                    money(tx.amountCents, state.prefs.hideValues),
                    tx.type
                ) { open(Draft(existing = tx)) }
            }
        }
    }
}

/** Gera o arquivo na pasta de cache (não precisa de permissão) e abre o compartilhar. */
private fun share(context: Context, csv: String) {
    val file = File(context.cacheDir, "cashhawk.csv").apply { writeText("\uFEFF$csv") } // BOM: acentos no Excel
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
    val intent = Intent(Intent.ACTION_SEND)
        .setType("text/csv")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Exportar CSV"))
}
