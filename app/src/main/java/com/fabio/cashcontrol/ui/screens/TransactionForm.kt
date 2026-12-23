package com.fabio.cashcontrol.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.AppViewModel
import com.fabio.cashcontrol.ui.UiState
import com.fabio.cashcontrol.ui.components.*
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Dados iniciais do formulário.
 * [existing] = edição; [suggestion] = veio de notificação; [card]/[invoice] = pagar fatura.
 */
data class Draft(
    val existing: Transaction? = null,
    val suggestion: Suggestion? = null,
    val card: CreditCard? = null,
    val invoice: YearMonth? = null,
    val amountCents: Long? = null,
    /** Tipo escolhido no menu do "+". */
    val type: TxType? = null,
    /** Confirmar uma conta fixa. */
    val bill: Bill? = null,
    /** Receber de quem te deve. */
    val debtor: Debtor? = null
)

/** Origem do dinheiro: uma conta ou um cartão. */
private data class Source(val accountId: String? = null, val cardId: String? = null)

private val typeLabels = mapOf(
    TxType.EXPENSE to "Despesa",
    TxType.INCOME to "Receita",
    TxType.TRANSFER to "Transferência"
)

@Composable
fun TransactionForm(draft: Draft, state: UiState, viewModel: AppViewModel, onClose: () -> Unit) {
    val old = draft.existing
    val suggestion = draft.suggestion
    val bill = draft.bill
    val fixed = bill?.recurring
    val payingInvoice = draft.invoice != null || old?.type == TxType.CARD_PAYMENT

    // Tenta adivinhar a conta/cartão pelo nome do banco da notificação
    fun matches(name: String) = suggestion != null &&
        name.contains(suggestion.bank.substringBefore(' '), ignoreCase = true)

    val initialSource = when {
        old != null -> Source(old.accountId, old.cardId)
        fixed != null -> Source(fixed.accountId, fixed.cardId)
        suggestion?.method == PayMethod.CREDIT ->
            Source(cardId = (state.cards.firstOrNull { matches(it.name) } ?: state.cards.firstOrNull())?.id)
        else -> Source((state.accounts.firstOrNull { matches(it.name) } ?: state.accounts.firstOrNull())?.id)
    }

    var type by remember { mutableStateOf(old?.type?.takeUnless { it == TxType.REPAYMENT }
        ?: suggestion?.type ?: fixed?.type ?: draft.type
        ?: if (old != null || draft.debtor != null) TxType.INCOME else TxType.EXPENSE) }
    var description by remember {
        mutableStateOf(old?.description ?: suggestion?.description ?: fixed?.description
            ?: draft.debtor?.let { "Pagamento de ${it.name}" } ?: draft.card?.let { "Fatura ${it.name}" } ?: "")
    }
    var amount by remember {
        val cents = old?.amountCents ?: suggestion?.amountCents ?: fixed?.amountCents
            ?: draft.debtor?.totalCents ?: draft.amountCents
        mutableStateOf(cents?.let { "%d,%02d".format(it / 100, it % 100) } ?: "")
    }
    var date by remember {
        mutableStateOf(
            old?.date
                ?: suggestion?.let { Instant.ofEpochMilli(it.postedAt).atZone(ZoneId.systemDefault()).toLocalDate() }
                // Conta fixa: no cartão vale o vencimento; na conta, nunca uma data futura
                ?: bill?.let { if (it.recurring.cardId != null) it.due else minOf(it.due, LocalDate.now()) }
                ?: LocalDate.now()
        )
    }
    var source by remember { mutableStateOf(initialSource) }
    var toAccount by remember { mutableStateOf(old?.toAccountId) }
    var categoryId by remember { mutableStateOf(old?.categoryId ?: fixed?.categoryId) }
    var installments by remember { mutableStateOf(1) }
    // Quem está te pagando (em receitas) ou quem te deve parte da despesa
    var payer by remember { mutableStateOf(draft.debtor?.name ?: old?.takeIf { it.type == TxType.REPAYMENT }?.person) }
    var shared by remember { mutableStateOf((old?.sharedCents ?: 0) > 0) }
    var person by remember { mutableStateOf(old?.person ?: "") }
    var sharedText by remember {
        mutableStateOf(old?.sharedCents?.takeIf { it > 0 }?.let { "%d,%02d".format(it / 100, it % 100) } ?: "")
    }

    val cents = parseMoney(amount)
    val transfer = type == TxType.TRANSFER
    val repaying = type == TxType.INCOME && payer != null
    val onCard = !payingInvoice && !transfer && !repaying && source.cardId != null
    val splitting = shared && type == TxType.EXPENSE && !payingInvoice
    // Campo vazio = a despesa inteira é da outra pessoa
    val sharedCents = if (!splitting) 0L else if (sharedText.isBlank()) cents else parseMoney(sharedText)
    val sharedOk = !splitting ||
        (person.isNotBlank() && sharedCents != null && cents != null && sharedCents in 1..cents)
    val valid = sharedOk && cents != null && cents > 0 && description.isNotBlank() &&
        (source.accountId != null || onCard) &&
        (!transfer || (source.accountId != null && toAccount != null && toAccount != source.accountId))

    fun save() {
        val tx = Transaction(
            id = old?.id ?: java.util.UUID.randomUUID().toString(),
            description = description.trim(),
            amountCents = cents!!,
            type = if (payingInvoice) TxType.CARD_PAYMENT else if (repaying) TxType.REPAYMENT else type,
            date = date,
            categoryId = categoryId.takeUnless { transfer || payingInvoice || repaying },
            accountId = source.accountId,
            toAccountId = toAccount.takeIf { transfer },
            cardId = if (payingInvoice) old?.cardId ?: draft.card?.id else source.cardId.takeIf { onCard },
            invoice = old?.invoice ?: bill?.month ?: draft.invoice,
            groupId = old?.groupId,
            person = if (repaying) payer else person.trim().takeIf { splitting },
            sharedCents = sharedCents ?: 0,
            recurringId = old?.recurringId ?: fixed?.id
        )
        val parcels = if (old == null && bill == null && type == TxType.EXPENSE && !payingInvoice) installments else 1
        viewModel.save(splitInstallments(tx, parcels), suggestion?.id)
        onClose()
    }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        payingInvoice -> "Pagar fatura"
                        old != null -> "Editar"
                        suggestion != null -> "Confirmar ${suggestion.bank}"
                        else -> "Nova movimentação"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Fechar") }
            }

            suggestion?.let {
                Text(it.rawText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (!payingInvoice && bill == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    typeLabels.forEach { (value, label) ->
                        FilterChip(
                            selected = type == value,
                            onClick = {
                                type = value
                                payer = null
                                categoryId = null
                                if (value == TxType.TRANSFER) source = Source(source.accountId ?: state.accounts.firstOrNull()?.id)
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            TextInput(if (installments > 1) "Valor total (R$)" else "Valor (R$)", amount, { amount = it }, number = true)
            TextInput("Descrição", description, { description = it })
            DateInput(date) { date = it }

            val accounts = state.accounts.map { Source(accountId = it.id) to it.name }
            val cards = if (transfer || payingInvoice || repaying) emptyList()
            else state.cards.map { Source(cardId = it.id) to "Cartão ${it.name}" }
            Picker(if (transfer) "Da conta" else "Pago com / recebido em", accounts + cards, source) { source = it }

            if (transfer) {
                Picker("Para a conta", state.accounts.map { it.id to it.name }, toAccount ?: "") { toAccount = it }
            } else if (!payingInvoice && !repaying) {
                val ofType = state.categories.filter { it.type == type }
                val selected = ofType.firstOrNull { it.id == categoryId }
                val parentId = selected?.parentId ?: selected?.id
                val parents = listOf<Pair<String?, String>>(null to "Sem categoria") +
                    ofType.filter { it.parentId == null }.map { it.id to it.name }
                Picker("Categoria", parents, parentId) { categoryId = it }

                val children = ofType.filter { parentId != null && it.parentId == parentId }
                if (children.isNotEmpty()) {
                    val options = listOf<Pair<String?, String>>(parentId to "Nenhuma") + children.map { it.id to it.name }
                    Picker("Subcategoria", options, categoryId) { categoryId = it }
                }
            }

            // Recebimento de quem te deve não conta como receita
            val owing = (debtors(state.transactions).map { it.name } + listOfNotNull(payer)).distinct()
            if (type == TxType.INCOME && bill == null && owing.isNotEmpty()) {
                val options = listOf<Pair<String?, String>>(null to "Ninguém (é receita)") + owing.map { it to it }
                Picker("Pagamento de quem me deve", options, payer) {
                    payer = it
                    if (it != null) source = Source(source.accountId ?: state.accounts.firstOrNull()?.id)
                }
            }

            if (type == TxType.EXPENSE && !payingInvoice) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("É de outra pessoa (tudo ou parte)", Modifier.weight(1f))
                    Switch(checked = shared, onCheckedChange = { shared = it })
                }
                if (shared) {
                    TextInput("Quem te deve", person, { person = it })
                    TextInput("Parte da pessoa (vazio = tudo)", sharedText, { sharedText = it }, number = true)
                }
            }

            if (old == null && bill == null && type == TxType.EXPENSE && !payingInvoice) {
                val options = (1..48).map { n ->
                    n to if (n == 1) "À vista" else "${n}x" + (cents?.let { " de ${formatMoney(it / n)}" } ?: "")
                }
                Picker("Parcelas", options, installments) { installments = it }
            }

            Button(onClick = ::save, enabled = valid, modifier = Modifier.fillMaxWidth()) { Text("Salvar") }

            if (old != null) {
                TextButton(onClick = { viewModel.delete(old); onClose() }, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (old.groupId != null) "Excluir todas as parcelas" else "Excluir",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
