package com.fabio.cashcontrol.domain

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/*
 * Modelos do app. Todo valor em dinheiro é guardado em CENTAVOS (Long),
 * porque Double acumula erro de arredondamento (0.1 + 0.2 != 0.3).
 */

private fun newId() = UUID.randomUUID().toString()

/**
 * TRANSFER, CARD_PAYMENT e REPAYMENT (alguém te pagando de volta) movem dinheiro,
 * mas não contam como receita nem despesa.
 */
enum class TxType { INCOME, EXPENSE, TRANSFER, CARD_PAYMENT, REPAYMENT }

/** Conta fixa (aluguel, salário, assinatura): todo mês vira uma pendência a confirmar. */
@Entity(tableName = "recurring")
data class Recurring(
    @PrimaryKey val id: String = newId(),
    val description: String,
    val amountCents: Long,
    val type: TxType,
    /** Dia do vencimento ou recebimento. */
    val day: Int,
    /** A partir de quando cobrar. */
    val start: LocalDate = LocalDate.now(),
    val categoryId: String? = null,
    val accountId: String? = null,
    val cardId: String? = null,
    /** Meses pulados, separados por vírgula (ex.: "2026-12,2027-03"). */
    val skipped: String = ""
)

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val initialCents: Long = 0
)

@Entity(tableName = "cards")
data class CreditCard(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val limitCents: Long,
    val closingDay: Int,
    val dueDay: Int
)

/** Subcategoria é uma categoria com [parentId] preenchido (um nível só). */
@Entity(tableName = "categories")
data class Category(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val type: TxType,
    val parentId: String? = null
)

/**
 * Uma movimentação. Receita/despesa usa [accountId] OU [cardId].
 * Transferência usa [accountId] (origem) e [toAccountId] (destino).
 * Pagamento de fatura usa [accountId], [cardId] e [invoice].
 */
@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey val id: String = newId(),
    val description: String,
    val amountCents: Long,
    val type: TxType,
    val date: LocalDate = LocalDate.now(),
    val categoryId: String? = null,
    val accountId: String? = null,
    val toAccountId: String? = null,
    val cardId: String? = null,
    /** Fatura paga; em conta fixa, o mês a que o lançamento se refere. */
    val invoice: YearMonth? = null,
    /** Liga as parcelas de uma mesma compra. */
    val groupId: String? = null,
    /** Quem te deve (ou quem está pagando, em REPAYMENT). */
    val person: String? = null,
    /** Parte da despesa que é de [person]; fica fora do seu orçamento. */
    val sharedCents: Long = 0,
    /** Conta fixa que gerou o lançamento. */
    val recurringId: String? = null
) {
    /** O que é realmente seu. */
    val ownCents get() = amountCents - sharedCents
}

enum class PayMethod(val label: String) {
    PIX("Pix"), DEBIT("Débito"), CREDIT("Crédito"), OTHER("Outros")
}

/** Sugestão lida de uma notificação; só vira movimentação se o usuário confirmar. */
@Entity(tableName = "suggestions")
data class Suggestion(
    @PrimaryKey val id: String = newId(),
    val bank: String,
    val rawText: String,
    val description: String,
    val amountCents: Long,
    val type: TxType,
    val method: PayMethod,
    val postedAt: Long,
    /** Identifica notificações repetidas sem precisar guardar o texto. */
    val fingerprint: Int,
    val pending: Boolean = true
)
