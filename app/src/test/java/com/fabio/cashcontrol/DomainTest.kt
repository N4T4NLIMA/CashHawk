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

    @Test fun money() {
        assertEquals(123456L, parseMoney("R$ 1.234,56"))
        assertEquals(1050L, parseMoney("10.50"))
        assertEquals(100000L, parseMoney("1.000"))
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

    @Test fun debitWithAvailableLimitText() {
        val p = parseNotification("Compra no débito", "R$ 12,00 em Mercado Azul. Saldo disponível R$ 300,00")!!
        assertEquals(1200L, p.amountCents)
        assertEquals("Mercado Azul", p.description)
        assertEquals(PayMethod.DEBIT, p.method)
    }

    @Test fun ignoresWhatIsNotAMovement() {
        assertNull(parseNotification("Compra recusada", "Compra de R$ 10,00 recusada"))
        assertNull(parseNotification("Fatura fechada", "Sua fatura de R$ 900,00 vence dia 17"))
        assertNull(parseNotification("Empréstimo", "Você tem R$ 5.000,00 pré-aprovado"))
        assertNull(parseNotification("Novidade", "Ganhe R$ 20,00 indicando amigos"))
        assertNull(parseNotification("Pix agendado", "Pix de R$ 30,00 agendado para amanhã"))
    }

    @Test fun invoiceCycle() {
        assertEquals(YearMonth.of(2026, 12), invoiceOf(LocalDate.of(2026, 12, 9), card))
        assertEquals(YearMonth.of(2027, 1), invoiceOf(LocalDate.of(2026, 12, 10), card))
        assertEquals(LocalDate.of(2027, 1, 17), dueDate(YearMonth.of(2027, 1), card))
    }

    @Test fun installmentsKeepTotalAndLimit() {
        val buy = Transaction(description = "TV", amountCents = 10000, type = TxType.EXPENSE, cardId = "c", date = LocalDate.of(2026, 12, 1))
        val parts = splitInstallments(buy, 3)
        assertEquals(listOf(3334L, 3333L, 3333L), parts.map { it.amountCents })
        assertEquals(10000L, usedLimit(card, parts))
        assertEquals(3333L, invoiceTotal(card, YearMonth.of(2027, 1), parts))
    }

    @Test fun balancesIgnoreCardPurchasesUntilPaid() {
        val a = Account("a", "Banco", 100_00)
        val b = Account("b", "Carteira")
        val day = LocalDate.of(2026, 12, 1)
        fun tx(value: Long, type: TxType, account: String? = "a", to: String? = null, cardId: String? = null) =
            Transaction(description = "x", amountCents = value, type = type, accountId = account, toAccountId = to, cardId = cardId, date = day)
        val list = listOf(
            tx(50_00, TxType.INCOME),
            tx(20_00, TxType.TRANSFER, to = "b"),
            tx(70_00, TxType.EXPENSE, account = null, cardId = "c"),
            tx(10_00, TxType.CARD_PAYMENT, cardId = "c")
        )
        assertEquals(120_00L, accountBalance(a, list, day))
        assertEquals(20_00L, accountBalance(b, list, day))
        assertEquals(Summary(50_00, 70_00), monthSummary(list, YearMonth.of(2026, 12)))
    }

    @Test fun notificationsThatUsedToBeMissed() {
        assertEquals("LOJA VENCEDORA", parseNotification("Compra aprovada", "Compra de R$ 30,00 em LOJA VENCEDORA")!!.description)
        assertEquals(TxType.INCOME, parseNotification("Pagamento recebido", "Você recebeu um pagamento de R$ 80,00 de Ana Lima")!!.type)
        assertEquals(2500L, parseNotification("Pix", "Pix enviado no valor de R$ 25 para Jose")!!.amountCents)
        assertEquals(100000L, parseNotification("Pix", "Você recebeu R$ 1.000.")!!.amountCents)
        assertNull(parseNotification("Pix", "Você recebeu R$ 5 mil"))
        assertNull(parseNotification("Pagamento recebido", "Recebemos o pagamento de R$ 500,00"))
    }

    @Test fun backupRoundTrip() {
        val data = BackupData(
            listOf(Account("a", "Banco \"x\"", -5)), listOf(card),
            listOf(Category("k", "Casa", TxType.EXPENSE)),
            listOf(Transaction("t", "Luz", 123, TxType.CARD_PAYMENT, LocalDate.of(2026, 12, 1), accountId = "a", cardId = "c", invoice = YearMonth.of(2026, 12))),
            limitCents = 300000,
            recurring = listOf(Recurring("r", "Net", 990, TxType.EXPENSE, 5, LocalDate.of(2026, 12, 1), accountId = "a"))
        )
        assertEquals(data, parseBackup(data.toJson()))
    }

    @Test fun otherPeoplesShareStaysOutOfBudget() {
        val day = LocalDate.of(2026, 12, 5)
        val buy = Transaction(description = "TV", amountCents = 600, type = TxType.EXPENSE, accountId = "a", date = day, person = "Ana", sharedCents = 500)
        val parts = splitInstallments(buy, 3)
        assertEquals(500L, parts.sumOf { it.sharedCents })
        assertEquals(true, parts.all { it.sharedCents in 0..it.amountCents })
        val paid = Transaction(description = "Ana", amountCents = 100, type = TxType.REPAYMENT, accountId = "a", date = day, person = " ana ")
        val all = parts + paid
        assertEquals(400L, debtors(all, day).single().totalCents)
        assertEquals(Summary(0, parts.first().ownCents), monthSummary(all, YearMonth.of(2026, 12)))
        assertEquals(1000L - 200 + 100, accountBalance(Account("a", "Banco", 1000), all, day))
        assertEquals(Installment("TV", 1, 3, 400), activeInstallments(parts, day).single())
    }

    @Test fun recurringBillsPendingUntilPaidOrSkipped() {
        val rent = Recurring("r", "Aluguel", 100, TxType.EXPENSE, day = 31, start = LocalDate.of(2026, 10, 1), skipped = "2026-11")
        val today = LocalDate.of(2026, 12, 23)
        val paid = Transaction(description = "Aluguel", amountCents = 100, type = TxType.EXPENSE, recurringId = "r", invoice = YearMonth.of(2026, 10))
        val pending = pendingBills(listOf(rent), listOf(paid), today)
        assertEquals(listOf(YearMonth.of(2026, 12)), pending.map { it.month })
        assertEquals(LocalDate.of(2026, 12, 31), pending.single().due)
    }
}
