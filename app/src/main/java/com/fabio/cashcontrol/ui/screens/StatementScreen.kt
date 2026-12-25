package com.fabio.cashcontrol.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.*
import com.fabio.cashcontrol.ui.components.*
import java.io.File
import java.time.YearMonth

private enum class Filter(val label: String, val types: Set<TxType>) {
    ALL("Todas", TxType.entries.toSet()),
    EXPENSES("Despesas", setOf(TxType.EXPENSE)),
    INCOMES("Receitas", setOf(TxType.INCOME, TxType.REPAYMENT)),
    TRANSFERS("Transferências", setOf(TxType.TRANSFER))
}

/** Extrato do mês: todas as movimentações, em linhas compactas. */
@Composable
fun StatementScreen(state: UiState, month: YearMonth, onMonth: (YearMonth) -> Unit, nav: Nav) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(Filter.ALL) }

    val categories = state.categories.associateBy { it.id }
    val list = state.transactions.filter { tx ->
        YearMonth.from(tx.date) == month && tx.type in filter.types &&
            (query.isBlank() || (listOf(tx.description, categories[tx.categoryId]?.name, tx.tags, tx.notes) +
                tx.splits.map { categories[it.categoryId]?.name })
                .any { it?.contains(query.trim(), ignoreCase = true) == true })
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        MonthSelector(month, onMonth)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { TextInput("Buscar", query, { query = it }) }
            IconButton(onClick = { share(context, toCsv(list, state.categories, state.people)) }) {
                Icon(Icons.Default.Share, "Exportar CSV")
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Filter.entries.forEach { FilterChip(filter == it, { filter = it }, { Text(it.label) }) }
        }

        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            if (list.isEmpty()) item { EmptyText("Nada por aqui neste mês.") }
            list.groupBy { it.date }.entries.sortedByDescending { it.key }.forEach { (date, items) ->
                item(key = date.toString()) { DayHeader(date.weekLabel()) }
                items(items, key = { it.id }) { tx -> CompactRow(tx, state) { nav.form(Draft(existing = tx)) } }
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
