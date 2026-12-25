package com.fabio.cashcontrol.ui

import com.fabio.cashcontrol.domain.*
import java.time.YearMonth

/** Abas da barra inferior. */
enum class MainTab(val label: String) { HOME("Início"), STATEMENT("Extrato"), CARDS("Cartões"), MORE("Mais") }

/** Telas que abrem por cima das abas. */
sealed interface Screen {
    /** Lista de despesas ou de receitas. */
    data class Flow(val type: TxType) : Screen
    data object Categories : Screen
    data class CategoryDetail(val id: String) : Screen
    data class CardDetail(val id: String) : Screen
    data object People : Screen
    data class PersonDetail(val id: String) : Screen
    data object Accounts : Screen
    data object Recurring : Screen
}

/** O que as telas podem pedir para a navegação. */
class Nav(
    val push: (Screen) -> Unit,
    val back: () -> Unit,
    val tab: (MainTab) -> Unit,
    val form: (Draft) -> Unit
)

/** Dados iniciais do formulário de lançamento. */
data class Draft(
    /** Preenchido na edição. */
    val existing: Transaction? = null,
    /** Veio de uma notificação. */
    val suggestion: Suggestion? = null,
    val type: TxType? = null,
    /** "Despesa no cartão". */
    val onCard: Boolean = false,
    val cardId: String? = null,
    val categoryId: String? = null,
    /** Confirmar uma conta fixa. */
    val bill: Bill? = null,
    /** Receber de quem te deve. */
    val personId: String? = null,
    val amountCents: Long? = null,
    /** Fatura a pagar ou onde lançar a compra. */
    val invoice: YearMonth? = null
)
