package com.fabio.cashcontrol.domain

import java.time.LocalDate
import java.time.YearMonth

/*
 * Extrato de uma pessoa de "Quem me deve": os gastos dela que VENCEM no mês escolhido.
 * Compra no cartão vence junto com a fatura; o resto, na própria data.
 */

/** Uma linha do extrato. [cents] é só a parte da pessoa. */
data class StatementLine(
    val tx: Transaction,
    val cents: Long,
    /** Data da compra (em parcelas, a da compra original). */
    val launched: LocalDate,
    val due: LocalDate,
    /** Quando a despesa foi paga; nulo = pendente. */
    val settled: LocalDate?,
    val category: String,
    val subcategory: String,
    val card: String,
    val account: String
)

data class PersonStatement(
    val person: Person,
    val month: YearMonth,
    val lines: List<StatementLine>,
    /** Quanto a pessoa te pagou dentro do mês. */
    val receivedCents: Long,
    /** Tudo o que ela ainda deve, de qualquer mês. */
    val balanceCents: Long
) {
    private fun sum(filter: (StatementLine) -> Boolean) = lines.filter(filter).sumOf { it.cents }
    private fun counted(line: StatementLine) = Ignore.TOTALS !in line.tx.ignore

    val totalCents get() = sum { counted(it) }
    /** Marcadas com "ignorar nos totais". */
    val ignoredCents get() = sum { !counted(it) }
    val fixedCents get() = sum { counted(it) && it.tx.recurringId != null }
    val installmentCents get() = sum { counted(it) && it.tx.groupId != null }
    val variableCents get() = totalCents - fixedCents - installmentCents
    val settledCents get() = sum { counted(it) && it.settled != null }
    val pendingCents get() = totalCents - settledCents
}

fun personStatement(
    person: Person,
    month: YearMonth,
    all: List<Transaction>,
    categories: List<Category>,
    cards: List<CreditCard>,
    accounts: List<Account>
): PersonStatement {
    val categoryById = categories.associateBy { it.id }
    val cardById = cards.associateBy { it.id }
    val accountById = accounts.associateBy { it.id }
    val purchaseDates = all.filter { it.groupId != null }.groupBy { it.groupId }
        .mapValues { (_, parts) -> parts.minOf { it.date.toEpochDay() } }

    val lines = all.mapNotNull { tx ->
        val cents = tx.shares.filter { it.personId == person.id }.sumOf { it.cents }
        if (cents == 0L) return@mapNotNull null

        val card = cardById[tx.cardId]
        val invoice = card?.let { tx.invoice ?: invoiceOf(tx.date, it) }
        val due = if (card != null && invoice != null) dueDate(invoice, card) else tx.date
        if (YearMonth.from(due) != month) return@mapNotNull null

        // No cartão, a despesa só está paga quando a fatura inteira foi paga
        val settled = if (card != null && invoice != null) {
            val payments = invoicePayments(card, invoice, all)
            if (payments.isNotEmpty() && payments.sumOf { it.amountCents } >= invoiceTotal(card, invoice, all)) {
                LocalDate.ofEpochDay(payments.maxOf { it.date.toEpochDay() })
            } else null
        } else tx.date.takeUnless { tx.pending }

        val chosen = tx.categoryParts.mapNotNull { categoryById[it.first] }
        val parents = chosen.map { categoryById[it.parentId] ?: it }.map { it.name }.distinct()
        val children = chosen.filter { it.parentId != null }.map { it.name }

        StatementLine(
            tx = tx,
            cents = cents,
            launched = purchaseDates[tx.groupId]?.let { LocalDate.ofEpochDay(it) } ?: tx.date,
            due = due,
            settled = settled,
            category = parents.joinToString(", "),
            subcategory = children.joinToString(", "),
            card = card?.name ?: "",
            account = accountById[card?.accountId ?: tx.accountId]?.name ?: ""
        )
    }.sortedByDescending { it.launched.toEpochDay() }

    val received = all.filter {
        it.type == TxType.REPAYMENT && it.personId == person.id && !it.pending && YearMonth.from(it.date) == month
    }.sumOf { it.amountCents }

    return PersonStatement(person, month, lines, received, debts(all, listOf(person)).single().totalCents)
}
