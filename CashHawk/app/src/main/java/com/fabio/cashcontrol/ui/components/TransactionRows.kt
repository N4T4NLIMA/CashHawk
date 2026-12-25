package com.fabio.cashcontrol.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.UiState
import com.fabio.cashcontrol.ui.theme.*

/** Nome da conta ou cartão do lançamento. */
fun whereOf(tx: Transaction, state: UiState): String {
    val account = state.accounts.firstOrNull { it.id == tx.accountId }?.name
    val card = state.cards.firstOrNull { it.id == tx.cardId }?.name
    return when (tx.type) {
        TxType.TRANSFER -> "${account ?: "?"} → ${state.accounts.firstOrNull { it.id == tx.toAccountId }?.name ?: "?"}"
        TxType.CARD_PAYMENT -> "${account ?: "?"} → Fatura ${card ?: ""}"
        else -> card ?: account ?: "?"
    }
}

/** Linha compacta usada no extrato, nas faturas e nas categorias. */
@Composable
fun CompactRow(tx: Transaction, state: UiState, onClick: () -> Unit) {
    val category = state.categories.firstOrNull { it.id == tx.categoryId }
    val incoming = tx.type == TxType.INCOME || tx.type == TxType.REPAYMENT
    val color = when {
        incoming -> IncomeColor
        tx.type == TxType.EXPENSE -> ExpenseColor
        else -> Purple
    }
    val people = state.people.associate { it.id to it.name }
    val shared = tx.shares.joinToString(", ") { people[it.personId] ?: "?" }

    ListRow(
        title = tx.description,
        detail = whereOf(tx, state) +
            (if (shared.isNotEmpty()) " · com $shared" else "") +
            (if (tx.splits.size > 1) " · ${tx.splits.size} categorias" else "") +
            (tx.time?.let { " · ${it.label()}" } ?: "") +
            (if (tx.pending) " · pendente" else ""),
        onClick = onClick,
        leading = {
            when (tx.type) {
                TxType.TRANSFER -> IconCircle(Icons.Default.SwapHoriz, Purple, 32.dp)
                TxType.CARD_PAYMENT -> IconCircle(Icons.Default.CreditCard, Purple, 32.dp)
                TxType.REPAYMENT -> IconCircle(Icons.Default.Person, IncomeColor, 32.dp)
                else -> CategoryBadge(category, 32.dp)
            }
        },
        trailing = {
            MoneyText((if (incoming) "+ " else "- ") + money(tx.amountCents, state.prefs.hideValues), color = color)
        }
    )
}
