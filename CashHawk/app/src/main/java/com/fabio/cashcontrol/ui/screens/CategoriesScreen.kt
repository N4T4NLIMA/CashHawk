package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.*
import com.fabio.cashcontrol.ui.components.*
import com.fabio.cashcontrol.ui.form.CategoryDialog
import java.time.YearMonth

/** Todas as categorias, com gráfico e quanto foi gasto (ou recebido) no mês. */
@Composable
fun CategoriesScreen(
    state: UiState,
    viewModel: AppViewModel,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    nav: Nav
) {
    val hidden = state.prefs.hideValues
    var type by remember { mutableStateOf(TxType.EXPENSE) }
    var creating by remember { mutableStateOf<Category?>(null) }

    val totals = categoryTotals(state.transactions, state.categories, month, type)
    val byId = totals.associate { it.category?.id to it.cents }
    // Primeiro as que têm movimento (maior para menor), depois o resto em ordem alfabética
    val parents = state.categories.filter { it.type == type && it.parentId == null }
        .sortedByDescending { byId[it.id] ?: 0L }
    val sum = totals.sumOf { it.cents }

    Column(Modifier.fillMaxSize()) {
        TopBar("Categorias", money(sum, hidden), nav.back) {
            IconButton(onClick = { creating = Category(name = "", type = type) }) {
                Icon(Icons.Default.Add, "Nova categoria")
            }
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(type == TxType.EXPENSE, { type = TxType.EXPENSE }, { Text("Despesas") })
            FilterChip(type == TxType.INCOME, { type = TxType.INCOME }, { Text("Receitas") })
        }
        MonthSelector(month, onMonth)
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            if (totals.isNotEmpty()) item {
                DonutChart(totals.map { it.cents to Color(it.category?.color ?: 0xFF9E9E9E) }, money(sum, hidden))
                Spacer(Modifier.height(16.dp))
            }
            byId[null]?.let { none ->
                item { ListRow("Sem categoria", money(none, hidden), leading = { CategoryBadge(null) }) }
            }
            items(parents, key = { it.id }) { category ->
                val value = byId[category.id] ?: 0L
                ListRow(
                    category.name,
                    money(value, hidden) + if (sum > 0 && value > 0) " · ${value * 100 / sum}%" else "",
                    onClick = { nav.push(Screen.CategoryDetail(category.id)) },
                    leading = { CategoryBadge(category) },
                    trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            }
        }
    }

    creating?.let { current ->
        CategoryDialog(current, onSave = viewModel::save, onDelete = null, onDismiss = { creating = null })
    }
}

/** Uma categoria: subcategorias e lançamentos do mês. */
@Composable
fun CategoryDetailScreen(
    id: String,
    state: UiState,
    viewModel: AppViewModel,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    nav: Nav
) {
    val category = state.categories.firstOrNull { it.id == id } ?: return
    val hidden = state.prefs.hideValues
    var editing by remember { mutableStateOf<Category?>(null) }

    val children = state.categories.filter { it.parentId == id }
    val ids = children.map { it.id }.toSet() + id
    val items = chartItems(state.transactions, month, category.type)
        .filter { tx -> tx.categoryParts.any { it.first in ids } }
    // Com multicategorias, só o pedaço desta categoria entra na soma
    val parts = items.flatMap { it.categoryParts }.filter { it.first in ids }
    fun totalOf(categoryId: String) = parts.filter { it.first == categoryId }.sumOf { it.second }

    Column(Modifier.fillMaxSize()) {
        TopBar(category.name, money(parts.sumOf { it.second }, hidden), nav.back) {
            IconButton(onClick = { editing = category }) { Icon(Icons.Default.Edit, "Editar categoria") }
            IconButton(onClick = {
                editing = Category(name = "", type = category.type, parentId = id, color = category.color)
            }) { Icon(Icons.Default.Add, "Nova subcategoria") }
        }
        MonthSelector(month, onMonth)
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { DayHeader("Subcategorias") }
            if (children.isEmpty()) item { EmptyText("Toque em + para criar uma subcategoria.") }
            items(children, key = { it.id }) { child ->
                ListRow(
                    child.name, money(totalOf(child.id), hidden),
                    onClick = { editing = child },
                    leading = { CategoryBadge(child) },
                    trailing = { Icon(Icons.Default.Edit, "Editar") }
                )
            }
            item { DayHeader("Lançamentos do mês") }
            items(items, key = { "tx-${it.id}" }) { tx -> CompactRow(tx, state) { nav.form(Draft(existing = tx)) } }
        }
    }

    editing?.let { current ->
        val exists = state.categories.any { it.id == current.id }
        CategoryDialog(
            current,
            onSave = viewModel::save,
            onDelete = if (exists) ({
                viewModel.delete(current)
                if (current.id == id) nav.back()
            }) else null,
            onDismiss = { editing = null }
        )
    }
}
