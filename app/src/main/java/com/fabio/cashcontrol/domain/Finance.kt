package com.fabio.cashcontrol.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import java.util.UUID

/* Regras de negócio em Kotlin puro (sem Android), para serem fáceis de testar. */

// ---------- Dinheiro ----------

/** 123456 -> "R$ 1.234,56" */
fun formatMoney(cents: Long): String =
    NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(BigDecimal.valueOf(cents, 2))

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

// ---------- Saldos ----------

/** Saldo da conta até [today]. Lançamentos futuros não entram. */
fun accountBalance(account: Account, all: List<Transaction>, today: LocalDate = LocalDate.now()): Long =
    account.initialCents + all.filter { !it.date.isAfter(today) }.sumOf { tx ->
        when {
            tx.type == TxType.TRANSFER && tx.toAccountId == account.id -> tx.amountCents
            tx.accountId != account.id -> 0L
            tx.type == TxType.INCOME || tx.type == TxType.REPAYMENT -> tx.amountCents
            else -> -tx.amountCents
        }
    }

data class Summary(val incomeCents: Long, val expenseCents: Long) {
    val balanceCents get() = incomeCents - expenseCents
}

/**
 * Receitas e despesas do mês (compras no cartão contam na data da compra/parcela).
 * Nas despesas entra só a sua parte.
 */
fun monthSummary(all: List<Transaction>, month: YearMonth): Summary {
    val inMonth = all.filter { YearMonth.from(it.date) == month }
    fun total(type: TxType) = inMonth.filter { it.type == type }.sumOf { it.ownCents }
    return Summary(total(TxType.INCOME), total(TxType.EXPENSE))
}

/** Despesas do mês somadas pela categoria principal, da maior para a menor. */
fun expensesByCategory(
    all: List<Transaction>,
    categories: List<Category>,
    month: YearMonth
): List<Pair<String, Long>> {
    val byId = categories.associateBy { it.id }
    return all.filter { it.type == TxType.EXPENSE && it.ownCents > 0 && YearMonth.from(it.date) == month }
        .groupBy { tx ->
            val category = byId[tx.categoryId]
            (byId[category?.parentId] ?: category)?.name ?: "Sem categoria"
        }
        .map { (name, list) -> name to list.sumOf { it.ownCents } }
        .sortedByDescending { it.second }
}

/** Detalha uma categoria principal pelas subcategorias. */
fun expensesBySubcategory(
    all: List<Transaction>,
    categories: List<Category>,
    month: YearMonth,
    parentName: String
): List<Pair<String, Long>> {
    val byId = categories.associateBy { it.id }
    return all.filter { it.type == TxType.EXPENSE && it.ownCents > 0 && YearMonth.from(it.date) == month }
        .mapNotNull { tx ->
            val child = byId[tx.categoryId] ?: return@mapNotNull null
            if (byId[child.parentId]?.name == parentName) child.name to tx.ownCents else null
        }
        .groupBy({ it.first }, { it.second })
        .map { (name, values) -> name to values.sum() }
        .sortedByDescending { it.second }
}

// ---------- Quem me deve ----------

/** [totalCents] inclui parcelas futuras; [futureCents] diz quanto disso ainda não venceu. */
data class Debtor(val name: String, val totalCents: Long, val futureCents: Long)

/** Saldo devedor por pessoa (o nome ignora maiúsculas e espaços nas pontas). */
fun debtors(all: List<Transaction>, today: LocalDate = LocalDate.now()): List<Debtor> =
    all.filter { !it.person.isNullOrBlank() }
        .groupBy { it.person!!.trim().lowercase() }
        .map { (_, list) ->
            val owed = list.sumOf { if (it.type == TxType.REPAYMENT) -it.amountCents else it.sharedCents }
            val future = list.filter { it.date.isAfter(today) }.sumOf { it.sharedCents }
            Debtor(list.first().person!!.trim(), owed, future.coerceAtMost(owed.coerceAtLeast(0)))
        }
        .filter { it.totalCents > 0 }
        .sortedByDescending { it.totalCents }

// ---------- Contas fixas ----------

data class Bill(val recurring: Recurring, val month: YearMonth) {
    val due: LocalDate get() = month.safeDay(recurring.day)
}

/** Pendências desde o início de cada conta fixa até o mês de [today]. */
fun pendingBills(list: List<Recurring>, all: List<Transaction>, today: LocalDate = LocalDate.now()): List<Bill> {
    val done = all.mapNotNull { tx -> tx.recurringId?.let { it to tx.invoice } }.toSet()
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

// ---------- Cartão de crédito ----------

/** Dia ajustado ao tamanho do mês (ex.: dia 31 em fevereiro vira 28/29). */
private fun YearMonth.safeDay(day: Int): LocalDate = atDay(day.coerceIn(1, lengthOfMonth()))

/** Fatura (mês de fechamento) da compra. Compra no dia do fechamento vai para a próxima. */
fun invoiceOf(date: LocalDate, card: CreditCard): YearMonth {
    val month = YearMonth.from(date)
    return if (date.isBefore(month.safeDay(card.closingDay))) month else month.plusMonths(1)
}

fun dueDate(invoice: YearMonth, card: CreditCard): LocalDate =
    (if (card.dueDay > card.closingDay) invoice else invoice.plusMonths(1)).safeDay(card.dueDay)

fun invoiceItems(card: CreditCard, invoice: YearMonth, all: List<Transaction>) =
    all.filter { it.cardId == card.id && it.type != TxType.CARD_PAYMENT && invoiceOf(it.date, card) == invoice }

/** Total da fatura. Estornos (receita no cartão) abatem o valor. */
fun invoiceTotal(card: CreditCard, invoice: YearMonth, all: List<Transaction>): Long =
    invoiceItems(card, invoice, all).sumOf { if (it.type == TxType.INCOME) -it.amountCents else it.amountCents }

fun invoicePaid(card: CreditCard, invoice: YearMonth, all: List<Transaction>): Long =
    all.filter { it.cardId == card.id && it.type == TxType.CARD_PAYMENT && it.invoice == invoice }
        .sumOf { it.amountCents }

/** Limite comprometido, incluindo parcelas futuras. */
fun usedLimit(card: CreditCard, all: List<Transaction>): Long =
    all.filter { it.cardId == card.id }
        .sumOf { if (it.type == TxType.EXPENSE) it.amountCents else -it.amountCents }
        .coerceAtLeast(0)

/** Divide a compra em parcelas mensais; os centavos que sobram vão na primeira. */
fun splitInstallments(purchase: Transaction, count: Int): List<Transaction> {
    if (count <= 1) return listOf(purchase)
    val base = purchase.amountCents / count
    val rest = purchase.amountCents % count
    val group = UUID.randomUUID().toString()
    var total = 0L    // soma das parcelas já geradas
    var shared = 0L   // parte da outra pessoa já distribuída
    return List(count) { i ->
        val value = base + if (i == 0) rest else 0
        total += value
        // Proporcional ao acumulado: a parte dela nunca passa do valor da parcela
        val part = purchase.sharedCents * total / purchase.amountCents - shared
        shared += part
        purchase.copy(
            id = UUID.randomUUID().toString(),
            description = "${purchase.description} (${i + 1}/$count)",
            amountCents = value,
            sharedCents = part,
            date = purchase.date.plusMonths(i.toLong()),
            groupId = group
        )
    }
}

// ---------- Exportação ----------

/** CSV separado por ";" com vírgula decimal, o formato que o Excel em português abre direto. */
fun toCsv(list: List<Transaction>, categories: List<Category>): String {
    val names = categories.associate { it.id to it.name }
    fun clean(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
    val rows = list.joinToString("\n") {
        val value = "%d,%02d".format(it.amountCents / 100, it.amountCents % 100)
        listOf(it.date.toString(), clean(it.description), value, it.type.name, clean(names[it.categoryId] ?: ""),
            clean(it.person ?: ""), "%d,%02d".format(it.sharedCents / 100, it.sharedCents % 100))
            .joinToString(";")
    }
    return "data;descricao;valor;tipo;categoria;pessoa;parte_da_pessoa\n$rows"
}
