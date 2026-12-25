package com.fabio.cashcontrol.domain

/*
 * Bancos brasileiros conhecidos. O ícone mostrado é o do app do banco instalado no aparelho;
 * sem o app, fica um círculo com a cor e as iniciais daqui.
 */
data class Bank(
    val key: String,
    val name: String,
    val color: Long,
    val initials: String,
    val packages: List<String> = emptyList()
)

val BANKS = listOf(
    Bank("nubank", "Nubank", 0xFF820AD1, "Nu", listOf("com.nu.production")),
    Bank("inter", "Inter", 0xFFFF7A00, "In", listOf("br.com.intermedium")),
    Bank("bradesco", "Bradesco", 0xFFCC092F, "Br", listOf("com.bradesco", "br.com.bradesco.cartoes")),
    Bank("itau", "Itaú", 0xFFEC7000, "It", listOf("com.itau", "com.itaucard.android")),
    Bank("santander", "Santander", 0xFFEC0000, "Sa", listOf("com.santander.app")),
    Bank("bb", "Banco do Brasil", 0xFFF9DD16, "BB", listOf("br.com.bb.android")),
    Bank("caixa", "Caixa", 0xFF0070AF, "Cx", listOf("br.com.gabba.Caixa", "br.gov.caixa.tem")),
    Bank("c6", "C6 Bank", 0xFF242424, "C6", listOf("com.c6bank.app")),
    Bank("btg", "BTG", 0xFF001E62, "BTG", listOf("com.btg.pactual.banking")),
    Bank("picpay", "PicPay", 0xFF21C25E, "PP", listOf("com.picpay")),
    Bank("mercadopago", "Mercado Pago", 0xFF00B1EA, "MP", listOf("com.mercadopago.wallet")),
    Bank("pagbank", "PagBank", 0xFF00A859, "PB", listOf("br.com.uol.ps.myaccount")),
    Bank("neon", "Neon", 0xFF00BBD6, "Ne", listOf("br.com.neon")),
    Bank("next", "Next", 0xFF00A857, "Nx", listOf("br.com.bradesco.next")),
    Bank("sicoob", "Sicoob", 0xFF003641, "Sc", listOf("br.com.sicoobnet")),
    Bank("sicredi", "Sicredi", 0xFF3FA110, "Si", listOf("br.com.sicredimobi.smart")),
    Bank("wallet", "Carteira", 0xFF14CC9E, "$"),
    Bank("other", "Outro", 0xFF6B4DFF, "?")
)

fun bankOf(key: String?): Bank = BANKS.firstOrNull { it.key == key } ?: BANKS.last()

fun bankByPackage(pkg: String): Bank? = BANKS.firstOrNull { pkg in it.packages }
