package com.fabio.cashcontrol.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabio.cashcontrol.domain.TxType
import com.fabio.cashcontrol.ui.components.IconCircle
import com.fabio.cashcontrol.ui.form.TransactionForm
import com.fabio.cashcontrol.ui.screens.*
import com.fabio.cashcontrol.ui.theme.*
import java.time.YearMonth

/** Estrutura principal: abas embaixo, botão "+", telas internas e o formulário por cima. */
@Composable
fun App(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var draft by remember { mutableStateOf<Draft?>(null) }
    var stack by remember { mutableStateOf(listOf<Screen>()) }
    var expanded by remember { mutableStateOf(false) }

    val nav = remember {
        Nav(
            push = { stack = stack + it },
            back = { stack = stack.dropLast(1) },
            tab = { tab = it; stack = emptyList() },
            form = { draft = it }
        )
    }
    val onMonth: (YearMonth) -> Unit = { month = it }

    // O último BackHandler ativo é o que vale
    BackHandler(enabled = tab != MainTab.HOME) { tab = MainTab.HOME }
    BackHandler(enabled = stack.isNotEmpty()) { nav.back() }
    BackHandler(enabled = expanded) { expanded = false }

    Box(Modifier.fillMaxSize()) {
        Scaffold(bottomBar = {
            if (stack.isEmpty()) {
                BottomBar(tab, expanded, { tab = it; expanded = false }, { expanded = !expanded })
            }
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (val screen = stack.lastOrNull()) {
                    null -> when (tab) {
                        MainTab.HOME -> HomeScreen(state, viewModel, month, onMonth, nav)
                        MainTab.STATEMENT -> StatementScreen(state, month, onMonth, nav)
                        MainTab.CARDS -> CardsScreen(state, viewModel, month, onMonth, nav)
                        MainTab.MORE -> MoreScreen(state, viewModel, nav)
                    }
                    is Screen.Flow -> FlowScreen(screen.type, state, viewModel, month, onMonth, nav)
                    Screen.Categories -> CategoriesScreen(state, viewModel, month, onMonth, nav)
                    is Screen.CategoryDetail -> CategoryDetailScreen(screen.id, state, viewModel, month, onMonth, nav)
                    is Screen.CardDetail -> CardDetailScreen(screen.id, state, viewModel, month, onMonth, nav)
                    Screen.People -> PeopleScreen(state, viewModel, nav)
                    is Screen.PersonDetail -> PersonDetailScreen(screen.id, state, viewModel, month, onMonth, nav)
                    Screen.Accounts -> AccountsScreen(state, viewModel, nav)
                    Screen.Recurring -> RecurringScreen(state, viewModel, nav)
                }
                if (expanded && stack.isEmpty()) AddMenu(onClose = { expanded = false }) {
                    expanded = false
                    draft = it
                }
            }
        }

        // O formulário fica por cima, sem perder a posição da tela de baixo
        draft?.let { current ->
            BackHandler { draft = null }
            TransactionForm(current, state, viewModel, onClose = { draft = null })
        }
    }
}

/** Duas abas de cada lado e o botão "+" roxo no meio. */
@Composable
private fun BottomBar(tab: MainTab, expanded: Boolean, select: (MainTab) -> Unit, toggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MainTab.entries.forEachIndexed { index, item ->
            if (index == 2) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(PurpleGradient).clickable(onClick = toggle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Add, "Adicionar", Modifier.rotate(if (expanded) 45f else 0f), Color.White)
                }
            }
            val icon = when (item) {
                MainTab.HOME -> Icons.Default.Home
                MainTab.STATEMENT -> Icons.AutoMirrored.Filled.ListAlt
                MainTab.CARDS -> Icons.Default.CreditCard
                MainTab.MORE -> Icons.Default.MoreHoriz
            }
            val color = if (tab == item) Purple else Gray
            Column(
                Modifier.weight(1f).clickable { select(item) }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, null, tint = color)
                Text(item.label, color = color, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** Opções que aparecem sobre a tela ao tocar no "+". */
@Composable
private fun AddMenu(onClose: () -> Unit, add: (Draft) -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.95f))
            .clickable(onClick = onClose)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.Bottom),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth()) {
            AddOption("Receita", Icons.Default.ArrowDownward, IncomeColor) { add(Draft(type = TxType.INCOME)) }
            AddOption("Despesa", Icons.Default.ArrowUpward, ExpenseColor) { add(Draft(type = TxType.EXPENSE)) }
        }
        Row(Modifier.fillMaxWidth()) {
            AddOption("Despesa no cartão", Icons.Default.CreditCard, Color(0xFF4CC3FF)) {
                add(Draft(type = TxType.EXPENSE, onCard = true))
            }
            AddOption("Transferência", Icons.Default.SwapHoriz, Purple) { add(Draft(type = TxType.TRANSFER)) }
        }
    }
}

@Composable
private fun RowScope.AddOption(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Column(
        Modifier.weight(1f).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconCircle(icon, color, 72.dp)
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}
