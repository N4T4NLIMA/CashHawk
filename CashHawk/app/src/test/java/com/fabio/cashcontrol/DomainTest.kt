package com.fabio.cashcontrol

import com.fabio.cashcontrol.data.BackupData
import com.fabio.cashcontrol.data.parseBackup
import com.fabio.cashcontrol.data.toJson
import com.fabio.cashcontrol.domain.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class DomainTest {

    private val card = CreditCard("c", "Cartão", 100_000, closingDay = 10, dueDay = 17)
    private val day = LocalDate.of(2026, 12, 5)
    private val dec = YearMonth.of(2026, 12)

    private fun tx(
        cents: Long, type: TxType = TxType.EXPENSE, account: String? = "a", cardId: String? = null,
        category: String? = null, shares: List<Share> = emptyList()
    ) = Transaction(
        description = "x", amountCents = cents, type = type, date = day,
        accountId = account, cardId = cardId, categoryId = category, shares = shares
    )

    @Test fun money() {
        assertEquals(123456L, parseMoney("R$ 1.234,56"))
        assertEquals(1050L, parseMoney("10.50"))
        assertEquals(100000L, parseMoney("1.000"))
        assertEquals("1234,56", editMoney(123456))
        assertNull(parseMoney("abc"))
    }

    @Test fun purchaseOnCredit() {
        val p = parseNotification("Compra no crédito aprovada", "Compra de R$ 45,90 APROVADA em PADARIA SAO JOAO para o cartão com final 1234.")!!
        assertEquals(Parsed("PADARIA SAO JOAO", 4590, TxType.EXPENSE, PayMethod.CREDIT), p)
    }

    @Test fun pixSentAndReceived() {
        val sent = parseNotification("Pix enviado", "Você enviou um Pix de R$ 50,00 para Maria Silva.")!!
        assertEquals(Parsed("Maria Silva", 5000, TxType.EXPENSE, PayMethod.PIX), sent)
        val got = parseNotification("Transferência recebida", "Você recebeu um Pix de R$ 1.200,00 de João Souza.")!!
        assertEquals(Parsed("João Souza", 120000, TxType.INCOME, PayMethod.PIX), got)
    }

    @Test fun ignoresWhatIsNotAMovement() {
        assertNull(parseNotification("Compra recusada", "Compra de R$ 10,00 recusada"))
        assertNull(parseNotification("Fatura fechada", "Sua fatura de R$ 900,00 vence dia 17"))
        assertNull(parseNotification("Empréstimo", "Você tem R$ 5.000,00 pré-aprovado"))
        assertNull(parseNotification("Pix agendado", "Pix de R$ 30,00 agendado para amanhã"))
        assertNull(parseNotification("Pix", "Você recebeu R$ 5 mil"))
    }

    @Test fun invoiceCycle() {
        assertEquals(dec, invoiceOf(LocalDate.of(2026, 12, 9), card))
        assertEquals(YearMonth.of(2027, 1), invoiceOf(LocalDate.of(2026, 12, 10), card))
        assertEquals(LocalDate.of(2027, 1, 17), dueDate(YearMonth.of(2027, 1), card))
    }

    @Test fun chosenInvoiceWins() {
        val buy = tx(500, cardId = "c", account = null).copy(invoice = YearMonth.of(2027, 1))
        assertEquals(0L, invoiceTotal(card, dec, listOf(buy)))
        assertEquals(500L, invoiceTotal(card, YearMonth.of(2027, 1), listOf(buy)))
    }

    @Test fun installmentsKeepTotalAndLimit() {
        val parts = splitInstallments(tx(10000, cardId = "c", account = null), 3)
        assertEquals(listOf(3334L, 3333L, 3333L), parts.map { it.amountCents })
        assertEquals(10000L, usedLimit(card, parts))
    }

    @Test fun limitFollowsPaymentsAndIgnoreFlag() {
        val buy = tx(700, cardId = "c", account = null)
        val free = tx(300, cardId = "c", account = null).copy(ignore = setOf(Ignore.CARD_LIMIT))
        assertEquals(700L, usedLimit(card, listOf(buy, free)))
        val paid = tx(1000, TxType.CARD_PAYMENT, cardId = "c").copy(invoice = dec)
        assertEquals(0L, usedLimit(card, listOf(buy, free, paid)))
    }

    @Test fun balanceSkipsCardAndPending() {
        val account = Account("a", "Banco", 1000)
        val list = listOf(
            tx(500, TxType.INCOME),
            tx(200).copy(pending = true),
            tx(900, account = null, cardId = "c"),
            tx(100, TxType.CARD_PAYMENT, cardId = "c")
        )
        assertEquals(1400L, accountBalance(account, list, day))
        assertEquals(1200L, accountBalance(account, list, day, withPending = true))
        assertEquals(Summary(500, 900, 500, 1100), monthSummary(list, dec))
    }

    @Test fun sharesFromForm() {
        assertEquals(listOf(Share("ana", 300), Share("bia", 700)), resolveShares(1000, listOf("ana" to "3,00", "bia" to "")))
        assertNull(resolveShares(1000, listOf("ana" to "", "bia" to "")))
        assertNull(resolveShares(1000, listOf("ana" to "11,00")))
        assertNull(resolveShares(1000, listOf("ana" to "1,00", "ana" to "1,00")))
    }

    @Test fun onlyMyPartGoesToCategory() {
        val food = Category("food", "Alimentação", TxType.EXPENSE)
        val lunch = Category("lunch", "Almoço", TxType.EXPENSE, parentId = "food")
        val list = listOf(
            tx(1000, category = "lunch", shares = listOf(Share("ana", 400))),
            tx(500, category = "food", shares = listOf(Share("ana", 500)))
        )
        assertEquals(listOf(CategoryTotal(food, 600)), categoryTotals(list, listOf(food, lunch), dec))
        assertEquals(600L, monthSummary(list, dec).expenseCents)
    }

    @Test fun installmentsSharedByTwoPeople() {
        val buy = tx(1000, shares = listOf(Share("ana", 500), Share("bia", 300)))
        val parts = splitInstallments(buy, 3)
        fun of(id: String) = parts.sumOf { p -> p.shares.filter { it.personId == id }.sumOf { it.cents } }
        assertEquals(500L, of("ana"))
        assertEquals(300L, of("bia"))
        assertEquals(true, parts.all { it.ownCents >= 0 })
        val paid = tx(100, TxType.REPAYMENT).copy(personId = "ana")
        val result = debts(parts + paid, listOf(Person("ana", "Ana"), Person("bia", "Bia")), day)
        assertEquals(listOf(400L, 300L), result.map { it.totalCents })
    }

    @Test fun savingsAndTotalsCanBeIgnored() {
        val list = listOf(tx(1000, TxType.INCOME), tx(560), tx(999).copy(ignore = setOf(Ignore.SAVINGS, Ignore.TOTALS)))
        assertEquals(44, monthSavings(list, dec).percent)
        assertEquals(560L, monthSummary(list, dec).expenseCents)
    }

    @Test fun backupRoundTrip() {
        val data = BackupData(
            accounts = listOf(Account("a", "Banco \"x\"", -5, "inter", 2)),
            cards = listOf(card.copy(bank = "nubank", brand = "Visa", accountId = "a")),
            categories = defaultCategories().take(3),
            transactions = listOf(
                tx(123, shares = listOf(Share("p", 23))).copy(
                    pending = true, chargeCents = -5, notes = "n", tags = "a,b",
                    ignore = setOf(Ignore.BUDGET), invoice = dec,
                    time = java.time.LocalTime.of(15, 18), splits = listOf(CategorySplit("k", 100))
                )
            ),
            people = listOf(Person("p", "Ana")),
            recurring = listOf(Recurring("r", "Net", 990, TxType.EXPENSE, 5, day, accountId = "a")),
            limitCents = 300000
        )
        assertEquals(data, parseBackup(data.toJson()))
    }

    @Test fun recurringBillsPendingUntilPaidOrSkipped() {
        val rent = Recurring("r", "Aluguel", 100, TxType.EXPENSE, day = 31, start = LocalDate.of(2026, 10, 1), skipped = "2026-11")
        val paid = tx(100).copy(recurringId = "r", recurringMonth = YearMonth.of(2026, 10))
        val pending = pendingBills(listOf(rent), listOf(paid), LocalDate.of(2026, 12, 23))
        assertEquals(listOf(dec), pending.map { it.month })
        assertEquals(LocalDate.of(2026, 12, 31), pending.single().due)
    }

    @Test fun multiCategories() {
        val food = Category("food", "Alimentação", TxType.EXPENSE)
        val car = Category("car", "Carro", TxType.EXPENSE)
        assertNull(resolveSplits(1000, listOf("food" to "3,00", "car" to "3,00")))
        val splits = resolveSplits(1000, listOf("food" to "3,00", "car" to ""))!!
        val buy = tx(1500, category = "food", shares = listOf(Share("ana", 500))).copy(splits = splits)
        assertEquals(
            listOf(CategoryTotal(car, 700), CategoryTotal(food, 300)),
            categoryTotals(listOf(buy), listOf(food, car), dec)
        )
        val parts = splitInstallments(buy, 3)
        assertEquals(true, parts.all { p -> p.splits.sumOf { it.cents } == p.ownCents })
        assertEquals(700L, parts.sumOf { p -> p.splits.filter { it.categoryId == "car" }.sumOf { it.cents } })
    }

    @Test fun personStatementByDueDate() {
        val ana = Person("p", "Ana")
        // Compra de novembro no cartão: vence em 17/12
        val onCard = tx(1000, account = null, cardId = "c", shares = listOf(Share("p", 400)))
            .copy(date = LocalDate.of(2026, 11, 20))
        val cash = tx(300, shares = listOf(Share("p", 300)))
        val list = listOf(onCard, cash, tx(999))
        val before = personStatement(ana, dec, list, emptyList(), listOf(card), emptyList())
        assertEquals(700L, before.totalCents)
        assertEquals(400L, before.pendingCents)
        val payment = tx(1000, TxType.CARD_PAYMENT, cardId = "c").copy(invoice = dec)
        val after = personStatement(ana, dec, list + payment, emptyList(), listOf(card), emptyList())
        assertEquals(700L, after.settledCents)
        assertEquals(0, personStatement(ana, YearMonth.of(2026, 11), list, emptyList(), listOf(card), emptyList()).lines.size)
    }

    @Test fun defaultCategoriesHaveUniqueIds() {
        val all = defaultCategories()
        assertEquals(all.size, all.map { it.id }.toSet().size)
    }
}
