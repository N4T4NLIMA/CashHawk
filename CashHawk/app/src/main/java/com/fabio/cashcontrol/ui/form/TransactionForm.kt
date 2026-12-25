package com.fabio.cashcontrol.ui.form

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.AppViewModel
import com.fabio.cashcontrol.ui.Draft
import com.fabio.cashcontrol.ui.UiState
import com.fabio.cashcontrol.ui.components.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private enum class Repeat(val label: String) {
    NONE("Não recorrente"), MONTHLY("Fixa mensal"), INSTALLMENTS("Parcelada")
}

/** Uma linha de multicategorias ainda em edição. */
private data class SplitRow(val categoryId: String, val amount: String)

/** Uma linha de "quem me deve" ainda em edição. */
private data class ShareRow(val personId: String, val amount: String)

private fun edit(cents: Long?) = cents?.let(::editMoney) ?: ""

/**
 * Formulário único para criar e editar: despesa, despesa no cartão, receita,
 * transferência e pagamento de fatura.
 */
@Composable
fun TransactionForm(draft: Draft, state: UiState, viewModel: AppViewModel, onClose: () -> Unit) {
    val old = draft.existing
    val suggestion = draft.suggestion
    val bill = draft.bill
    val fixed = bill?.recurring

    // ---------- Valores iniciais ----------
    val startType = old?.type ?: suggestion?.type ?: fixed?.type ?: draft.type ?: TxType.EXPENSE
    val startDate = remember {
        old?.date
            ?: suggestion?.let { Instant.ofEpochMilli(it.postedAt).atZone(ZoneId.systemDefault()).toLocalDate() }
            // Conta fixa: no cartão vale o vencimento; na conta, nunca uma data futura
            ?: bill?.let { if (it.recurring.cardId != null) it.due else minOf(it.due, LocalDate.now()) }
            ?: LocalDate.now()
    }
    val startOnCard = if (old != null) old.cardId != null && old.type != TxType.CARD_PAYMENT
    else draft.onCard || fixed?.cardId != null || suggestion?.method == PayMethod.CREDIT
    // Tenta achar a conta e o cartão do banco da notificação
    val startAccount = old?.accountId ?: fixed?.accountId
        ?: state.accounts.firstOrNull { it.bank == suggestion?.bankKey }?.id
        ?: state.cards.firstOrNull { it.id == draft.cardId }?.accountId
        ?: state.accounts.firstOrNull()?.id
    val startCard = old?.cardId ?: fixed?.cardId ?: draft.cardId
        ?: state.cards.firstOrNull { it.bank == suggestion?.bankKey }?.id
        ?: state.cards.firstOrNull()?.id

    var kind by remember { mutableStateOf(if (startType == TxType.REPAYMENT) TxType.INCOME else startType) }
    var onCard by remember { mutableStateOf(startOnCard) }
    var description by remember {
        mutableStateOf(old?.description ?: suggestion?.description ?: fixed?.description ?: "")
    }
    var value by remember {
        mutableStateOf(
            edit(old?.let { it.amountCents - it.chargeCents } ?: suggestion?.amountCents
                ?: fixed?.amountCents ?: draft.amountCents)
        )
    }
    var discount by remember { mutableStateOf((old?.chargeCents ?: 0L) < 0L) }
    var charge by remember { mutableStateOf(edit(old?.chargeCents?.takeIf { it != 0L }?.let { kotlin.math.abs(it) })) }
    var date by remember { mutableStateOf(startDate) }
    var time by remember {
        mutableStateOf(
            old?.time
                ?: suggestion?.let { Instant.ofEpochMilli(it.postedAt).atZone(ZoneId.systemDefault()).toLocalTime() }
                ?: LocalTime.now()
        )
    }
    val startSplits = old?.splits ?: fixed?.splits ?: emptyList()
    var multi by remember { mutableStateOf(startSplits.isNotEmpty()) }
    var splitRows by remember { mutableStateOf(startSplits.map { SplitRow(it.categoryId, editMoney(it.cents)) }) }
    /** Linha que está escolhendo categoria (-1 = nova linha). */
    var splitTarget by remember { mutableStateOf(-1) }
    var accountId by remember { mutableStateOf(startAccount) }
    var toAccountId by remember { mutableStateOf(old?.toAccountId) }
    var cardId by remember { mutableStateOf(startCard) }
    var invoiceOffset by remember {
        val card = state.cards.firstOrNull { it.id == startCard }
        val chosen = old?.invoice ?: draft.invoice
        mutableStateOf(
            if (card != null && chosen != null) invoiceOf(startDate, card).until(chosen, ChronoUnit.MONTHS) else 0L
        )
    }
    var categoryId by remember { mutableStateOf(old?.categoryId ?: fixed?.categoryId ?: draft.categoryId) }
    var repeat by remember { mutableStateOf(Repeat.NONE) }
    var installments by remember { mutableStateOf(2) }
    var pending by remember { mutableStateOf(old?.pending ?: false) }
    var payer by remember { mutableStateOf(old?.personId ?: draft.personId) }
    var rows by remember {
        mutableStateOf((old?.shares ?: fixed?.shares ?: emptyList()).map { ShareRow(it.personId, editMoney(it.cents)) })
    }
    var tags by remember { mutableStateOf(old?.tags ?: "") }
    var notes by remember { mutableStateOf(old?.notes ?: "") }
    var ignore by remember { mutableStateOf(old?.ignore ?: emptySet()) }
    var keepOpen by remember { mutableStateOf(false) }

    var pickingCategory by remember { mutableStateOf(false) }
    var newCategory by remember { mutableStateOf<Category?>(null) }
    var newPerson by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    // ---------- Regras ----------
    val isExpense = kind == TxType.EXPENSE
    val isIncome = kind == TxType.INCOME
    val isTransfer = kind == TxType.TRANSFER
    val isPayment = kind == TxType.CARD_PAYMENT
    val repaying = isIncome && payer != null
    val usesCard = onCard && (isExpense || (isIncome && !repaying))
    val card = state.cards.firstOrNull { it.id == cardId }
    val invoice = card?.let { invoiceOf(date, it).plusMonths(invoiceOffset) }

    val base = parseMoney(value)
    val extra = if (charge.isBlank()) 0L else parseMoney(charge)?.let { if (discount) -it else it }
    val total = if (base != null && extra != null) base + extra else null
    val shares = if (!isExpense) emptyList() else resolveShares(total ?: 0L, rows.map { it.personId to it.amount })

    val own = (total ?: 0L) - (shares?.sumOf { it.cents } ?: 0L)
    // Despesa toda de outra pessoa não tem o que dividir entre categorias
    val splitting = multi && (isExpense || isIncome && !repaying) && own > 0
    val splits = if (!splitting) emptyList()
    else resolveSplits(own, splitRows.map { it.categoryId to it.amount })

    /** Aplica a categoria escolhida: na categoria única ou numa linha da multicategoria. */
    fun choose(id: String?) {
        if (!multi) categoryId = id
        else if (id != null && splitRows.none { it.categoryId == id }) {
            splitRows = if (splitTarget in splitRows.indices) {
                splitRows.mapIndexed { i, r -> if (i == splitTarget) r.copy(categoryId = id) else r }
            } else {
                splitRows + SplitRow(id, "")
            }
        }
    }

    val problem = when {
        total == null || total <= 0 -> "Informe o valor."
        shares == null -> "Confira os valores de quem te deve."
        splitting && (splits == null || splits.isEmpty()) -> "A soma das categorias precisa dar ${money(own, false)}."
        usesCard && card == null -> "Cadastre um cartão primeiro (aba Cartões)."
        !usesCard && accountId == null -> "Escolha a conta."
        isTransfer && (toAccountId == null || toAccountId == accountId) -> "Escolha contas diferentes."
        else -> null
    }

    fun save() {
        val mainId = splits?.firstOrNull()?.categoryId ?: categoryId
        val category = state.categories.firstOrNull { it.id == mainId }
        val monthly = repeat == Repeat.MONTHLY && old?.recurringId == null && bill == null
        val recurring = if (!monthly) null else Recurring(
            description = description.trim().ifEmpty { category?.name ?: "Conta fixa" },
            amountCents = total!!,
            type = kind,
            day = date.dayOfMonth,
            start = date,
            categoryId = mainId,
            accountId = accountId.takeUnless { usesCard },
            cardId = cardId.takeIf { usesCard },
            shares = shares.orEmpty(),
            splits = splits.orEmpty()
        )
        val tx = Transaction(
            id = old?.id ?: newId(),
            description = description.trim().ifEmpty {
                category?.name ?: when {
                    repaying -> "Pagamento de ${state.people.firstOrNull { it.id == payer }?.name}"
                    isPayment -> "Fatura ${card?.name ?: ""}"
                    isTransfer -> "Transferência"
                    isIncome -> "Receita"
                    else -> "Despesa"
                }
            },
            amountCents = total!!,
            type = if (repaying) TxType.REPAYMENT else kind,
            date = date,
            categoryId = mainId.takeIf { isExpense || (isIncome && !repaying) },
            accountId = accountId.takeUnless { usesCard },
            toAccountId = toAccountId.takeIf { isTransfer },
            cardId = cardId.takeIf { usesCard || isPayment },
            invoice = if (usesCard) invoice else if (isPayment) old?.invoice ?: draft.invoice else null,
            groupId = old?.groupId,
            personId = payer.takeIf { repaying },
            shares = shares.orEmpty(),
            recurringId = old?.recurringId ?: fixed?.id ?: recurring?.id,
            recurringMonth = old?.recurringMonth ?: bill?.month ?: recurring?.let { java.time.YearMonth.from(date) },
            pending = pending,
            chargeCents = extra ?: 0L,
            notes = notes.trim(),
            tags = tags.trim(),
            ignore = ignore,
            time = time,
            splits = splits.orEmpty()
        )
        val count = if (old == null && bill == null && repeat == Repeat.INSTALLMENTS) installments else 1
        viewModel.save(splitInstallments(tx, count), recurring, suggestion?.id)
        if (keepOpen) {
            description = ""; value = ""; charge = ""; notes = ""; tags = ""
            rows = emptyList(); splitRows = emptyList(); repeat = Repeat.NONE
            time = LocalTime.now()
        } else {
            onClose()
        }
    }

    // ---------- Tela ----------
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Fechar") }
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    val noun = when {
                        isPayment -> "Pagamento de fatura"
                        isTransfer -> "Transferência"
                        isIncome -> "Receita"
                        else -> "Despesa"
                    }
                    Text(
                        if (old != null) "Editar $noun" else if (isExpense || isIncome || isTransfer) "Nova $noun" else noun,
                        style = MaterialTheme.typography.titleLarge
                    )
                    val subtitle = suggestion?.bank ?: if (usesCard) "Cartão de crédito" else ""
                    if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = { save() }, enabled = problem == null) { Text("Salvar") }
            }

            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                suggestion?.let { s ->
                    Text(
                        s.rawText, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp)
                    )
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(isExpense && !onCard, { kind = TxType.EXPENSE; onCard = false }, { Text("Despesa") })
                        FilterChip(isExpense && onCard, { kind = TxType.EXPENSE; onCard = true }, { Text("No cartão") })
                        FilterChip(isIncome, { kind = TxType.INCOME; onCard = false; categoryId = null; splitRows = emptyList() }, { Text("Receita") })
                        FilterChip(isTransfer, { kind = TxType.TRANSFER; onCard = false }, { Text("Transf.") })
                    }
                }
                problem?.takeIf { value.isNotEmpty() }?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
                }

                FormRow(icon = Icons.AutoMirrored.Filled.Notes) {
                    PlainField(description, { description = it }, "Descrição", Modifier.weight(1f))
                }
                FormRow(icon = Icons.Default.AttachMoney) {
                    PlainField(value, { value = it }, "R$ 0,00", Modifier.weight(1f), number = true)
                }

                // Repetição
                if (isExpense || isIncome && !repaying) {
                    val fixedNow = old?.recurringId != null || bill != null
                    if (fixedNow || old?.groupId != null) {
                        FormRow(icon = Icons.Default.Repeat) {
                            LabeledValue("Repetição", if (fixedNow) "Fixa mensal" else "Parcela de compra parcelada")
                        }
                    } else {
                        val options = Repeat.entries.filter { old == null || it != Repeat.INSTALLMENTS }
                        SelectRow("Repetição", options.map { it to it.label }, repeat, { repeat = it }, Icons.Default.Repeat)
                        if (repeat == Repeat.INSTALLMENTS) {
                            FormRow(icon = Icons.Default.CalendarMonth) {
                                LabeledValue("Parcelas", "$installments x de ${money((total ?: 0L) / installments, false)}")
                                TextButton(onClick = { if (installments > 2) installments-- }) { Text("−") }
                                TextButton(onClick = { if (installments < 72) installments++ }) { Text("+") }
                            }
                        }
                    }
                }

                // Cartão e fatura
                if (usesCard || isPayment) {
                    SelectRow(
                        "Cartão de crédito", state.cards.map { it.id to it.name }, cardId, { cardId = it },
                        leading = { BankAvatar(card?.bank, 36.dp) },
                        optionIcon = { id -> BankAvatar(state.cards.firstOrNull { it.id == id }?.bank, 28.dp) }
                    )
                }
                if (usesCard && invoice != null) {
                    FormRow(icon = Icons.Default.Event) {
                        Text("Fatura", Modifier.weight(1f))
                        IconButton(onClick = { invoiceOffset-- }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Fatura anterior")
                        }
                        Text(invoice.label())
                        IconButton(onClick = { invoiceOffset++ }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próxima fatura")
                        }
                    }
                }

                if (!isPayment) SwitchRow(Icons.Default.Schedule, "Pendente", pending) { pending = it }

                // Categoria e subcategoria, ou várias categorias
                if (isExpense || isIncome && !repaying) {
                    SwitchRow(Icons.Default.Category, "Multicategorias", multi) { on ->
                        // Ao ligar, a categoria já escolhida vira a primeira linha
                        val current = categoryId
                        if (on && splitRows.isEmpty() && current != null) splitRows = listOf(SplitRow(current, ""))
                        if (!on) categoryId = splitRows.firstOrNull()?.categoryId ?: categoryId
                        multi = on
                    }
                    if (multi) {
                        splitRows.forEachIndexed { index, row ->
                            val item = state.categories.firstOrNull { it.id == row.categoryId }
                            FormRow(
                                leading = { CategoryBadge(item, 36.dp) },
                                onClick = { splitTarget = index; pickingCategory = true }
                            ) {
                                Text(item?.name ?: "Sem categoria", Modifier.weight(1f))
                                PlainField(
                                    row.amount,
                                    { text ->
                                        splitRows = splitRows.mapIndexed { i, r ->
                                            if (i == index) r.copy(amount = text) else r
                                        }
                                    },
                                    "o restante", Modifier.width(150.dp), number = true
                                )
                                IconButton(onClick = { splitRows = splitRows.filterIndexed { i, _ -> i != index } }) {
                                    Icon(Icons.Default.Close, "Remover")
                                }
                            }
                        }
                        FormRow(icon = Icons.Default.Add, onClick = { splitTarget = -1; pickingCategory = true }) {
                            Text("Adicionar categoria", Modifier.weight(1f))
                        }
                    } else {
                        val selected = state.categories.firstOrNull { it.id == categoryId }
                        val parent = state.categories.firstOrNull { it.id == selected?.parentId } ?: selected
                        val sub = selected?.takeIf { it.parentId != null }
                        FormRow(leading = { CategoryBadge(parent, 36.dp) }, onClick = { splitTarget = -1; pickingCategory = true }) {
                            LabeledValue("Categoria", parent?.name ?: "Escolher")
                            IconButton(onClick = { newCategory = Category(name = "", type = kind) }) {
                                Icon(Icons.Default.Add, "Nova categoria")
                            }
                        }
                        if (parent != null) {
                            FormRow(leading = { CategoryBadge(sub, 36.dp) }, onClick = { splitTarget = -1; pickingCategory = true }) {
                                LabeledValue("Subcategoria", sub?.name ?: "Nenhuma")
                                IconButton(onClick = {
                                    newCategory = Category(name = "", type = kind, parentId = parent.id, color = parent.color)
                                }) { Icon(Icons.Default.Add, "Nova subcategoria") }
                            }
                        }
                    }
                }

                // Conta
                if (!usesCard) {
                    SelectRow(
                        if (isTransfer) "Da conta" else "Conta",
                        state.accounts.map { it.id to it.name }, accountId, { accountId = it },
                        leading = { BankAvatar(state.accounts.firstOrNull { it.id == accountId }?.bank, 36.dp) },
                        optionIcon = { id -> BankAvatar(state.accounts.firstOrNull { it.id == id }?.bank, 28.dp) }
                    )
                }
                if (isTransfer) {
                    SelectRow(
                        "Para a conta", state.accounts.map { it.id to it.name }, toAccountId, { toAccountId = it },
                        leading = { BankAvatar(state.accounts.firstOrNull { it.id == toAccountId }?.bank, 36.dp) },
                        optionIcon = { id -> BankAvatar(state.accounts.firstOrNull { it.id == id }?.bank, 28.dp) }
                    )
                }

                // Receita que é alguém te pagando
                if (isIncome && state.people.isNotEmpty()) {
                    val options = listOf<Pair<String?, String>>(null to "Não") + state.people.map { it.id to it.name }
                    SelectRow("Pagamento de quem me deve", options, payer, { payer = it }, Icons.Default.Person)
                }

                // Quem me deve: uma ou mais pessoas
                if (isExpense) {
                    rows.forEachIndexed { index, row ->
                        FormRow(icon = Icons.Default.Person) {
                            Text(state.people.firstOrNull { it.id == row.personId }?.name ?: "?", Modifier.weight(1f))
                            PlainField(
                                row.amount,
                                { text -> rows = rows.mapIndexed { i, r -> if (i == index) r.copy(amount = text) else r } },
                                "o restante", Modifier.width(150.dp), number = true
                            )
                            IconButton(onClick = { rows = rows.filterIndexed { i, _ -> i != index } }) {
                                Icon(Icons.Default.Close, "Remover")
                            }
                        }
                    }
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        FormRow(icon = Icons.Default.PersonAdd, onClick = { menu = true }) {
                            Text(if (rows.isEmpty()) "Quem me deve" else "Adicionar outra pessoa", Modifier.weight(1f))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            state.people.filter { p -> rows.none { it.personId == p.id } }.forEach { person ->
                                DropdownMenuItem(
                                    text = { Text(person.name) },
                                    onClick = { rows = rows + ShareRow(person.id, ""); menu = false }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("+ Cadastrar pessoa") },
                                onClick = { newPerson = true; menu = false }
                            )
                        }
                    }
                    if (rows.isNotEmpty() && total != null && shares != null) {
                        val mine = total - shares.sumOf { it.cents }
                        Text(
                            if (mine == 0L) "Despesa toda de outra pessoa: não entra nas categorias nem no orçamento."
                            else "Na categoria entra só a sua parte: ${money(mine, false)}.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 68.dp, vertical = 6.dp)
                        )
                    }
                }

                FormRow(icon = Icons.AutoMirrored.Filled.Label) {
                    PlainField(tags, { tags = it }, "Tags (separadas por vírgula)", Modifier.weight(1f))
                }
                FormRow(icon = Icons.Default.Event) {
                    Text("Data e hora", Modifier.weight(1f))
                    TextButton(onClick = rememberDatePicker(date) { date = it }) {
                        Text(if (date == LocalDate.now()) "Hoje" else date.label())
                    }
                    TextButton(onClick = rememberTimePicker(time) { time = it }) { Text(time.label()) }
                }

                if (isExpense || isIncome) {
                    FormRow(icon = Icons.Default.Payments) {
                        FilterChip(!discount, { discount = false }, { Text("Encargos") })
                        FilterChip(discount, { discount = true }, { Text("Desconto") })
                    }
                    FormRow {
                        PlainField(charge, { charge = it }, "R$ 0,00", Modifier.weight(1f), number = true)
                        if (charge.isNotBlank() && total != null) Text("Total ${money(total, false)}")
                    }
                }

                FormRow(icon = Icons.Default.Description) {
                    PlainField(notes, { notes = it }, "Observações e hashtags", Modifier.weight(1f), singleLine = false)
                }

                if (isExpense || isIncome) {
                    Ignore.entries.filter { it != Ignore.CARD_LIMIT || usesCard }.forEach { option ->
                        SwitchRow(iconOf(option), option.label, option in ignore) { on ->
                            ignore = if (on) ignore + option else ignore - option
                        }
                    }
                }
                if (old == null && suggestion == null && bill == null && !isPayment) {
                    SwitchRow(Icons.Default.Autorenew, "Salvar e continuar", keepOpen) { keepOpen = it }
                }
                if (old != null) {
                    TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                        Text("Excluir", color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    // ---------- Janelas auxiliares ----------
    if (pickingCategory) {
        CategorySheet(
            state.categories, kind, if (multi) splitRows.getOrNull(splitTarget)?.categoryId else categoryId,
            onSelect = { choose(it); pickingCategory = false },
            onNew = { parentId ->
                val parent = state.categories.firstOrNull { it.id == parentId }
                newCategory = Category(name = "", type = kind, parentId = parentId, color = parent?.color ?: CATEGORY_COLORS.first())
                pickingCategory = false
            },
            onDismiss = { pickingCategory = false }
        )
    }
    newCategory?.let { current ->
        CategoryDialog(
            current,
            onSave = {
                viewModel.save(it)
                choose(it.id)
            },
            onDelete = null,
            onDismiss = { newCategory = null }
        )
    }
    if (newPerson) {
        var name by remember { mutableStateOf("") }
        FormDialog(
            "Nova pessoa", name.isNotBlank(),
            onSave = {
                val person = Person(name = name.trim())
                viewModel.save(person)
                rows = rows + ShareRow(person.id, "")
            },
            onDismiss = { newPerson = false }
        ) { TextInput("Nome", name, { name = it }) }
    }
    if (confirmDelete && old != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir?") },
            text = { Text(if (old.groupId != null) "Todas as parcelas desta compra serão excluídas." else old.description) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(old); confirmDelete = false; onClose() }) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } }
        )
    }
}

private fun iconOf(ignore: Ignore) = when (ignore) {
    Ignore.CARD_LIMIT -> Icons.Default.CreditCardOff
    Ignore.CHARTS -> Icons.Default.BarChart
    Ignore.BUDGET -> Icons.Default.Percent
    Ignore.SAVINGS -> Icons.Default.DataUsage
    Ignore.TOTALS -> Icons.Default.MoneyOff
}

