package com.fabio.cashcontrol.domain

/*
 * Interpreta o texto de notificações bancárias.
 * Regra de ouro: na dúvida, ignora. É melhor lançar à mão do que sugerir algo errado.
 */

/** Apps monitorados por padrão: pacote Android -> nome do banco. */
val KNOWN_BANKS = mapOf(
    "com.nu.production" to "Nubank",
    "br.com.intermedium" to "Inter",
    "com.itau" to "Itaú",
    "com.itaucard.android" to "Itaú Cartões",
    "com.bradesco" to "Bradesco",
    "br.com.bradesco.cartoes" to "Bradesco Cartões",
    "br.com.bradesco.next" to "Next",
    "com.santander.app" to "Santander",
    "br.com.bb.android" to "Banco do Brasil",
    "br.com.gabba.Caixa" to "Caixa",
    "br.gov.caixa.tem" to "Caixa Tem",
    "com.c6bank.app" to "C6 Bank",
    "com.picpay" to "PicPay",
    "com.mercadopago.wallet" to "Mercado Pago",
    "br.com.uol.ps.myaccount" to "PagBank",
    "br.com.neon" to "Neon",
    "com.btg.pactual.banking" to "BTG"
)

data class Parsed(
    val description: String,
    val amountCents: Long,
    val type: TxType,
    val method: PayMethod
)

/** Aceita com ou sem centavos ("R$ 25"), mas não abreviações como "R$ 5 mil". */
private val AMOUNT = Regex("""R\$[\s\u00a0]*(\d{1,3}(?:\.\d{3})+(?:,\d{2})?|\d+(?:,\d{2})?)(?![.,]?\d)(?!\s*mil)""")

/** Mensagens que têm valor, mas não são uma movimentação concluída. */
private val IGNORE = Regex(
    "recusad|negad|não autorizad|não aprovad|cancelad|agendad|oferta|empréstimo|pré-aprovad|" +
        "simul|cobrança|fatura|\\bvence\\b|\\bvenceu\\b|vencimento|recebemos|código"
)
private val PURCHASE = Regex("""\bcompra""")
private val INCOME = Regex("recebeu|recebid[oa]|depósito|creditad[oa]|estorno|reembolso|caiu na")
private val EXPENSE = Regex("""pagou|pagamento|enviou|enviad[oa]|saque|transferência realizada|pix realizado|débito em""")

/** Nome do estabelecimento ou da pessoa, procurado depois do valor. */
private val PARTY = Regex(
    """\b(?:em|para|de)\s+(.+?)(?=\.\s|\.$|,| para o cart| no cart| com o cart| no débito| no crédito| às | em \d| no dia|$)""",
    RegexOption.IGNORE_CASE
)

fun parseNotification(title: String, text: String): Parsed? {
    val full = "$title. $text".replace('\n', ' ')
    val lower = full.lowercase()
    if (IGNORE.containsMatchIn(lower)) return null

    val match = AMOUNT.find(full) ?: return null
    val cents = parseMoney(match.groupValues[1])?.takeIf { it > 0 } ?: return null

    val type = when {
        "estorno" in lower -> TxType.INCOME
        PURCHASE.containsMatchIn(lower) -> TxType.EXPENSE
        INCOME.containsMatchIn(lower) -> TxType.INCOME
        EXPENSE.containsMatchIn(lower) -> TxType.EXPENSE
        else -> return null // propaganda, aviso de saldo etc.
    }

    val method = when {
        "pix" in lower -> PayMethod.PIX
        "débito" in lower -> PayMethod.DEBIT
        "crédito" in lower || ("cartão" in lower && PURCHASE.containsMatchIn(lower)) -> PayMethod.CREDIT
        else -> PayMethod.OTHER
    }

    val party = PARTY.findAll(full.substring(match.range.last + 1))
        .map { it.groupValues[1].trim() }
        .firstOrNull { it.length > 1 && !it.first().isDigit() && !it.startsWith("R$") }

    val fallback = if (type == TxType.INCOME) "Recebimento" else "Pagamento"
    return Parsed(party?.take(60) ?: "$fallback ${method.label}", cents, type, method)
}
