package com.fabio.cashcontrol.domain

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

/*
 * Modelos do app. Todo valor em dinheiro é guardado em CENTAVOS (Long),
 * porque Double acumula erro de arredondamento (0.1 + 0.2 != 0.3).
 */

fun newId() = UUID.randomUUID().toString()

/**
 * TRANSFER, CARD_PAYMENT e REPAYMENT (alguém te pagando de volta) movem dinheiro,
 * mas não contam como receita nem despesa.
 */
enum class TxType { INCOME, EXPENSE, TRANSFER, CARD_PAYMENT, REPAYMENT }

/** Onde o lançamento pode ser ignorado. */
enum class Ignore(val label: String) {
    CARD_LIMIT("Ignorar no limite do cartão"),
    CHARTS("Ignorar em estatísticas e gráficos"),
    BUDGET("Ignorar em orçamentos"),
    SAVINGS("Ignorar em economia mensal"),
    TOTALS("Ignorar nos totais")
}

/** Parte de uma despesa que outra pessoa vai pagar. */
data class Share(val personId: String, val cents: Long)

/** Pedaço do valor que vai para uma categoria (lançamento com multicategorias). */
data class CategorySplit(val categoryId: String, val cents: Long)

@Entity(tableName = "people")
data class Person(
    @PrimaryKey val id: String = newId(),
    val name: String
)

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
    val skipped: String = "",
    val shares: List<Share> = emptyList(),
    val splits: List<CategorySplit> = emptyList()
)

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val initialCents: Long = 0,
    /** Chave em [BANKS]. */
    val bank: String = "other",
    /** Ordem escolhida pelo usuário. */
    val position: Int = 0
)

@Entity(tableName = "cards")
data class CreditCard(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val limitCents: Long,
    val closingDay: Int,
    val dueDay: Int,
    val bank: String = "other",
    /** Bandeira: Mastercard, Visa, Elo... */
    val brand: String = "",
    /** Conta que costuma pagar a fatura. */
    val accountId: String? = null,
    val position: Int = 0
)

/** Subcategoria é uma categoria com [parentId] preenchido (um nível só). */
@Entity(tableName = "categories")
data class Category(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val type: TxType,
    val parentId: String? = null,
    /** Nome do ícone (ver ui/components/CategoryIcons). */
    val icon: String = "Category",
    /** Cor ARGB. */
    val color: Long = 0xFF6B4DFF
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
    /** Valor final, já com encargos ou desconto. */
    val amountCents: Long,
    val type: TxType,
    val date: LocalDate = LocalDate.now(),
    val categoryId: String? = null,
    val accountId: String? = null,
    val toAccountId: String? = null,
    val cardId: String? = null,
    /** Fatura em que a compra entra, ou fatura que foi paga. */
    val invoice: YearMonth? = null,
    /** Liga as parcelas de uma mesma compra. */
    val groupId: String? = null,
    /** Quem está pagando (só em REPAYMENT). */
    val personId: String? = null,
    /** Partes da despesa que são de outras pessoas; ficam fora do seu orçamento. */
    val shares: List<Share> = emptyList(),
    /** Conta fixa que gerou o lançamento e o mês a que se refere. */
    val recurringId: String? = null,
    val recurringMonth: YearMonth? = null,
    /** Ainda não pago/recebido: não mexe no saldo. */
    val pending: Boolean = false,
    /** Encargos (positivo) ou desconto (negativo) já somados em [amountCents]. */
    val chargeCents: Long = 0,
    val notes: String = "",
    /** Separadas por vírgula. */
    val tags: String = "",
    val ignore: Set<Ignore> = emptySet(),
    /** Horário do lançamento. */
    val time: LocalTime? = null,
    /** Multicategorias: somam [ownCents]. Vazio = vale só [categoryId]. */
    val splits: List<CategorySplit> = emptyList()
) {
    val sharedCents get() = shares.sumOf { it.cents }

    /** O que é realmente seu. */
    val ownCents get() = amountCents - sharedCents

    /** A sua parte, separada por categoria. */
    val categoryParts: List<Pair<String?, Long>>
        get() = if (splits.isEmpty()) listOf(categoryId to ownCents) else splits.map { it.categoryId to it.cents }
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
    val pending: Boolean = true,
    /** Chave em [BANKS], para escolher a conta ou o cartão certo. */
    val bankKey: String? = null
)
