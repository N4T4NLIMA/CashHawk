package com.fabio.cashcontrol.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.TxType
import com.fabio.cashcontrol.ui.theme.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabio.cashcontrol.ui.screens.*
import java.time.YearMonth

private enum class Tab(val label: String) { HOME("Início"), HISTORY("Extrato"), CARDS("Cartões"), MORE("Mais") }

/** Estrutura principal: abas embaixo, botão "+" e o formulário por cima. */
@Composable
fun App(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var draft by remember { mutableStateOf<Draft?>(null) }

    draft?.let { current ->
        BackHandler { draft = null }
        TransactionForm(current, state, viewModel, onClose = { draft = null })
        return
    }

    BackHandler(enabled = tab != Tab.HOME) { tab = Tab.HOME }

    var expanded by remember { mutableStateOf(false) }
    BackHandler(enabled = expanded) { expanded = false }

    Scaffold(bottomBar = { BottomBar(tab, expanded, { tab = it; expanded = false }, { expanded = !expanded }) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val open: (Draft) -> Unit = { draft = it }
            when (tab) {
                Tab.HOME -> HomeScreen(state, viewModel, month, { month = it }, open)
                Tab.HISTORY -> HistoryScreen(state, month, { month = it }, open)
                Tab.CARDS -> CardsScreen(state, viewModel, open)
                Tab.MORE -> MoreScreen(state, viewModel)
            }
            if (expanded) AddMenu(onClose = { expanded = false }) { type ->
                expanded = false
                draft = Draft(type = type)
            }
        }
    }
}

/** Duas abas de cada lado e o botão "+" roxo no meio. */
@Composable
private fun BottomBar(tab: Tab, expanded: Boolean, select: (Tab) -> Unit, toggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Tab.entries.forEachIndexed { index, item ->
            if (index == 2) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(PurpleGradient).clickable(onClick = toggle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Add, "Adicionar", Modifier.rotate(if (expanded) 45f else 0f), Color.White)
                }
            }
            val icon = when (item) {
                Tab.HOME -> Icons.Default.Home
                Tab.HISTORY -> Icons.AutoMirrored.Filled.List
                Tab.CARDS -> Icons.Default.CreditCard
                Tab.MORE -> Icons.Default.MoreHoriz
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
private fun AddMenu(onClose: () -> Unit, add: (TxType) -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.95f))
            .clickable(onClick = onClose)
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Bottom),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AddOption("Receita", IncomeColor) { add(TxType.INCOME) }
        AddOption("Despesa", ExpenseColor) { add(TxType.EXPENSE) }
        AddOption("Transferência", Purple) { add(TxType.TRANSFER) }
    }
}

@Composable
private fun AddOption(label: String, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().height(56.dp)
    ) { Text(label) }
}
