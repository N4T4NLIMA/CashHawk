package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.*
import com.fabio.cashcontrol.ui.components.*
import com.fabio.cashcontrol.ui.theme.*

/** Quem me deve: cadastro das pessoas e quanto cada uma deve. */
@Composable
fun PeopleScreen(state: UiState, viewModel: AppViewModel, nav: Nav) {
    val hidden = state.prefs.hideValues
    val list = debts(state.transactions, state.people)
    var creating by remember { mutableStateOf<Person?>(null) }

    Column(Modifier.fillMaxSize()) {
        TopBar("Quem me deve", money(list.sumOf { it.totalCents.coerceAtLeast(0) }, hidden), nav.back) {
            IconButton(onClick = { creating = Person(name = "") }) { Icon(Icons.Default.PersonAdd, "Cadastrar pessoa") }
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (list.isEmpty()) item { EmptyText("Cadastre uma pessoa para dividir despesas com ela.") }
            items(list, key = { it.person.id }) { debt ->
                Panel {
                    ListRow(
                        debt.person.name,
                        if (debt.futureCents > 0) "${money(debt.futureCents, hidden)} ainda a vencer" else "Ver extrato",
                        onClick = { nav.push(Screen.PersonDetail(debt.person.id)) },
                        leading = { IconCircle(Icons.Default.Person, Color(0xFFF27AA2)) },
                        trailing = { MoneyText(money(debt.totalCents, hidden), color = IncomeColor) }
                    )
                }
            }
        }
    }

    creating?.let { PersonDialog(it, viewModel::save, onDelete = null, onDismiss = { creating = null }) }
}

/** Cadastrar ou renomear uma pessoa. */
@Composable
fun PersonDialog(person: Person, onSave: (Person) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var name by remember(person.id) { mutableStateOf(person.name) }
    FormDialog(
        "Pessoa", name.isNotBlank(),
        onSave = { onSave(person.copy(name = name.trim())) },
        onDelete = onDelete,
        onDismiss = onDismiss
    ) { TextInput("Nome", name, { name = it }) }
}
