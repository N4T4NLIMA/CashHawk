package com.fabio.cashcontrol.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/* Regras de negócio em Kotlin puro (sem Android), para serem fáceis de testar. */

// ---------- Dinheiro ----------

/** 123456 -> "R$ 1.234,56" */
fun formatMoney(cents: Long): String =
    NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(BigDecimal.valueOf(cents, 2))

/** 123456 -> "1234,56", para preencher campos. */
fun editMoney(cents: Long): String = BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',')

/** Aceita "1.234,56", "1234,5", "R$ 10" ou "10.50". Retorna null se for inválido. */
fun parseMoney(text: String): Long? {
    var s = text.replace("R$", "").filterNot { it.isWhitespace() || it == '\u00a0' }
    s = when {
        ',' in s -> s.replace(".", "").replace(',', '.')
        s.matches(Regex("""-?\d{1,3}(\.\d{3})+""")) -> s.replace(".", "")
        else -> s
    }
    return s.toBigDecimalOrNull()?.movePointRight(2)?.setScale(0, RoundingMode.HALF_UP)?.toLong()
}

// ---------- Saldos e totais ----------

/** Saldo da conta até [until]. Pendentes só entram na previsão ([withPending]). */
fun accountBalance(
    account: Account,
    all: List<Transaction>,
    until: LocalDate = LocalDate.now(),
    withPending: Boolean = false
): Long = account.initialCents + all.filter { !it.date.isAfter(until) && (withPending || !it.pending) }.sumOf { tx ->
    when {
        // Compra no cartão não sai da conta: quem sai é o pagamento da fatura
        tx.cardId != null && tx.type != TxType.CARD_PAYMENT -> 0L
        tx.type == TxType.TRANSFER && tx.toAccountId == account.id -> tx.amountCents
        tx.accountId != account.id -> 0L
        tx.type == TxType.INCOME || tx.type == TxType.REPAYMENT -> tx.amountCents
        else -> -tx.amountCents
    }
}

/** [incomeCents]/[expenseCents] são o realizado; os "planned" incluem os pendentes. */
data class Summary(
    val incomeCents: Long,
    val expenseCents: Long,
    val plannedIncomeCents: Long = incomeCents,
    val plannedExpenseCents: Long = expenseCents
)

/**
 * Receitas e despesas do mês (compras no cartão contam na data da compra/parcela).
 * Nas despesas entra só a sua parte.
 */
fun monthSummary(all: List<Transaction>, month: YearMonth): Summary {
    val inMonth = all.filter { YearMonth.from(it.date) == month && Ignore.TOTALS !in it.ignore }
    fun total(type: TxType, withPending: Boolean) =
        inMonth.filter { it.type == type && (withPending || !it.pending) }.sumOf { it.ownCents }
    return Summary(
        total(TxType.INCOME, false), total(TxType.EXPENSE, false),
        total(TxType.INCOME, true), total(TxType.EXPENSE, true)
    )
}

/** Gasto que conta para o limite mensal. */
fun budgetSpent(all: List<Transaction>, month: YearMonth): Long =
    all.filter { it.type == TxType.EXPENSE && YearMonth.from(it.date) == month && Ignore.BUDGET !in it.ignore }
        .sumOf { it.ownCents }

data class Savings(val incomeCents: Long, val expenseCents: Long) {
    val savedCents get() = incomeCents - expenseCents
    val percent get() = if (incomeCents <= 0) 0 else (savedCents * 100 / incomeCents).toInt()
}

fun monthSavings(all: List<Transaction>, month: YearMonth): Savings {
    val inMonth = all.filter { YearMonth.from(it.date) == month && Ignore.SAVINGS !in it.ignore }
    return Savings(
        inMonth.filter { it.type == TxType.INCOME }.sumOf { it.ownCents },
        inMonth.filter { it.type == TxType.EXPENSE }.sumOf { it.ownCents }
    )
}

// ---------- Categorias ----------

/** [category] nulo = sem categoria. */
data class CategoryTotal(val category: Category?, val cents: Long)

/** Lançamentos do mês que aparecem nos gráficos. O que é 100% de outra pessoa fica fora. */
fun chartItems(all: List<Transaction>, month: YearMonth, type: TxType): List<Transaction> =
    all.filter {
        it.type == type && it.ownCents > 0 && YearMonth.from(it.date) == month && Ignore.CHARTS !in it.ignore
    }

/** Total por categoria principal, da maior para a menor. */
fun categoryTotals(
    all: List<Transaction>,
    categories: List<Category>,
    month: YearMonth,
    type: TxType = TxType.EXPENSE
): List<CategoryTotal> {
    val byId = categories.associateBy { it.id }
    return chartItems(all, month, type)
        .flatMap { it.categoryParts }
        .groupBy { (id, _) ->
            val category = byId[id]
            byId[category?.parentId] ?: category
        }
        .map { (category, parts) -> CategoryTotal(category, parts.sumOf { it.second }) }
        .sortedByDescending { it.cents }
}

// ---------- Quem me deve ----------

/**
 * Lê as linhas "item + valor" do formulário. Uma linha sem valor fica com o que sobrar.
 * Retorna null se algo estiver errado (item repetido, soma maior que o total etc.).
 */
private fun resolveParts(total: Long, rows: List<Pair<String, String>>): List<Pair<String, Long>>? {
    if (rows.isEmpty()) return emptyList()
    if (rows.map { it.first }.toSet().size != rows.size) return null
    if (rows.count { it.second.isBlank() } > 1) return null
    val typed = rows.map { (_, text) -> if (text.isBlank()) 0L else parseMoney(text) ?: return null }
    val rest = total - typed.sum()
    val parts = rows.mapIndexed { i, (id, text) -> id to if (text.isBlank()) rest else typed[i] }
    return parts.takeIf { list -> rest >= 0 && list.all { it.second > 0 } }
}

/** Quem me deve: linhas "pessoa + valor"; pode sobrar uma parte sua. */
fun resolveShares(total: Long, rows: List<Pair<String, String>>): List<Share>? =
    resolveParts(total, rows)?.map { Share(it.first, it.second) }

/** Multicategorias: linhas "categoria + valor"; precisam somar exatamente [own]. */
fun resolveSplits(own: Long, rows: List<Pair<String, String>>): List<CategorySplit>? =
    resolveParts(own, rows)?.takeIf { list -> list.sumOf { it.second } == own }
        ?.map { CategorySplit(it.first, it.second) }

/** [totalCents] inclui parcelas futuras; [futureCents] diz quanto disso ainda não venceu. */
data class Debt(val person: Person, val totalCents: Long, val futureCents: Long)

/** Quanto cada pessoa cadastrada ainda deve (partes das despesas menos o que já pagou). */
fun debts(all: List<Transaction>, people: List<Person>, today: LocalDate = LocalDate.now()): List<Debt> =
    people.map { person ->
        fun shareOf(tx: Transaction) = tx.shares.filter { it.personId == person.id }.sumOf { it.cents }
        val paid = all.filter { it.type == TxType.REPAYMENT && it.personId == person.id && !it.pending }
            .sumOf { it.amountCents }
        val owed = all.sumOf { shareOf(it) } - paid
        val future = all.filter { it.date.isAfter(today) }.sumOf { shareOf(it) }
        Debt(person, owed, future.coerceAtMost(owed.coerceAtLeast(0)))
    }.sortedByDescending { it.totalCents }

// ---------- Contas fixas ----------

data class Bill(val recurring: Recurring, val month: YearMonth) {
    val due: LocalDate get() = month.safeDay(recurring.day)
}

/** Pendências desde o início de cada conta fixa até o mês de [today]. */
fun pendingBills(list: List<Recurring>, all: List<Transaction>, today: LocalDate = LocalDate.now()): List<Bill> {
    val done = all.mapNotNull { tx -> tx.recurringId?.let { it to tx.recurringMonth } }.toSet()
    val current = YearMonth.from(today)
    return list.flatMap { r ->
        generateSequence(YearMonth.from(r.start)) { it.plusMonths(1) }
            .takeWhile { it <= current }
            .filter { (r.id to it) !in done && it.toString() !in r.skipped.split(',') }
            .map { Bill(r, it) }
            .toList()
    }.sortedBy { it.due }
}

// ---------- Parcelamentos ----------

data class Installment(val name: String, val paid: Int, val count: Int, val remainingCents: Long)

/** Compras parceladas que ainda têm parcelas por vencer. */
fun activeInstallments(all: List<Transaction>, today: LocalDate = LocalDate.now()): List<Installment> =
    all.filter { it.groupId != null }.groupBy { it.groupId }.values.mapNotNull { parts ->
        val future = parts.filter { it.date.isAfter(today) }
        if (future.isEmpty()) return@mapNotNull null
        Installment(
            parts.first().description.substringBeforeLast(" ("),
            parts.size - future.size, parts.size, future.sumOf { it.amountCents }
        )
    }.sortedByDescending { it.remainingCents }

/** Divide a compra em parcelas mensais; os centavos que sobram vão na primeira. */
fun splitInstallments(purchase: Transaction, count: Int): List<Transaction> {
    if (count <= 1) return listOf(purchase)
    val amount = purchase.amountCents
    val base = amount / count
    val rest = amount % count
    val group = newId()
    val owed = purchase.shares.map { it.cents }.toMutableList() // o que falta distribuir de cada pessoa
    var total = 0L
    var sharedDone = 0L
    var chargeDone = 0L
    val left = purchase.splits.map { it.cents }.toMutableList() // o que falta de cada categoria
    return List(count) { i ->
        val value = base + if (i == 0) rest else 0
        total += value
        // Proporcional ao acumulado: a parte das pessoas nunca passa do valor da parcela
        var shared = purchase.sharedCents * total / amount - sharedDone
        sharedDone += shared
        val charge = purchase.chargeCents * total / amount - chargeDone
        chargeDone += charge
        val shares = purchase.shares.mapIndexedNotNull { p, share ->
            val part = minOf(shared, owed[p])
            owed[p] -= part
            shared -= part
            if (part > 0) Share(share.personId, part) else null
        }
        // A sua parte desta parcela é distribuída entre as categorias, em ordem
        var own = value - shares.sumOf { it.cents }
        val splits = purchase.splits.mapIndexedNotNull { c, split ->
            val part = minOf(own, left[c])
            left[c] -= part
            own -= part
            if (part > 0) CategorySplit(split.categoryId, part) else null
        }
        purchase.copy(
            id = newId(),
            categoryId = splits.firstOrNull()?.categoryId ?: purchase.categoryId,
            splits = splits,
            description = "${purchase.description} (${i + 1}/$count)",
            amountCents = value,
            chargeCents = charge,
            shares = shares,
            date = purchase.date.plusMonths(i.toLong()),
            invoice = purchase.invoice?.plusMonths(i.toLong()),
            groupId = group
        )
    }
}

// ---------- Cartão de crédito ----------

/** Dia ajustado ao tamanho do mês (ex.: dia 31 em fevereiro vira 28/29). */
fun YearMonth.safeDay(day: Int): LocalDate = atDay(day.coerceIn(1, lengthOfMonth()))

/** Fatura (mês de fechamento) da compra. Compra no dia do fechamento vai para a próxima. */
fun invoiceOf(date: LocalDate, card: CreditCard): YearMonth {
    val month = YearMonth.from(date)
    return if (date.isBefore(month.safeDay(card.closingDay))) month else month.plusMonths(1)
}

fun closingDate(invoice: YearMonth, card: CreditCard): LocalDate = invoice.safeDay(card.closingDay)

fun dueDate(invoice: YearMonth, card: CreditCard): LocalDate =
    (if (card.dueDay > card.closingDay) invoice else invoice.plusMonths(1)).safeDay(card.dueDay)

/** Fatura do lançamento: a escolhida no formulário ou a calculada pela data. */
private fun invoiceFor(tx: Transaction, card: CreditCard) = tx.invoice ?: invoiceOf(tx.date, card)

fun invoiceItems(card: CreditCard, invoice: YearMonth, all: List<Transaction>) =
    all.filter { it.cardId == card.id && it.type != TxType.CARD_PAYMENT && invoiceFor(it, card) == invoice }

private fun signed(tx: Transaction) = if (tx.type == TxType.INCOME) -tx.amountCents else tx.amountCents

/** Total da fatura. Estornos (receita no cartão) abatem o valor. */
fun invoiceTotal(card: CreditCard, invoice: YearMonth, all: List<Transaction>): Long =
    invoiceItems(card, invoice, all).sumOf { signed(it) }

fun invoicePayments(card: CreditCard, invoice: YearMonth, all: List<Transaction>) =
    all.filter { it.cardId == card.id && it.type == TxType.CARD_PAYMENT && it.invoice == invoice }

fun invoicePaid(card: CreditCard, invoice: YearMonth, all: List<Transaction>): Long =
    invoicePayments(card, invoice, all).sumOf { it.amountCents }

/** Limite comprometido, incluindo parcelas futuras. */
fun usedLimit(card: CreditCard, all: List<Transaction>): Long {
    val mine = all.filter { it.cardId == card.id }
    val paid = mine.filter { it.type == TxType.CARD_PAYMENT }.groupBy { it.invoice }
        .mapValues { (_, list) -> list.sumOf { it.amountCents } }
    val items = mine.filter { it.type != TxType.CARD_PAYMENT }.groupBy { invoiceFor(it, card) }
    return (items.keys + paid.keys.filterNotNull()).sumOf { month ->
        val list = items[month].orEmpty()
        val open = list.sumOf { signed(it) } - (paid[month] ?: 0L)
        val ignored = list.filter { Ignore.CARD_LIMIT in it.ignore }.sumOf { signed(it) }
        if (open > 0) (open - ignored).coerceAtLeast(0) else open
    }.coerceAtLeast(0)
}

// ---------- Exportação ----------

/** CSV separado por ";" com vírgula decimal, o formato que o Excel em português abre direto. */
fun toCsv(list: List<Transaction>, categories: List<Category>, people: List<Person>): String {
    val names = categories.associate { it.id to it.name }
    val persons = people.associate { it.id to it.name }
    fun clean(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
    val rows = list.joinToString("\n") { tx ->
        val who = tx.shares.joinToString(", ") { "${persons[it.personId]}: ${editMoney(it.cents)}" }
            .ifEmpty { persons[tx.personId] ?: "" }
        val category = if (tx.splits.isEmpty()) names[tx.categoryId] ?: ""
        else tx.splits.joinToString(", ") { "${names[it.categoryId] ?: ""}: ${editMoney(it.cents)}" }
        listOf(
            tx.date.toString(), tx.time?.toString() ?: "", clean(tx.description), editMoney(tx.amountCents), tx.type.name,
            clean(category), clean(who), editMoney(tx.sharedCents)
        ).joinToString(";")
    }
    return "data;hora;descricao;valor;tipo;categoria;pessoas;parte_das_pessoas\n$rows"
}
