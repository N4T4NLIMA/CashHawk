package com.fabio.cashcontrol.ui.screens

import androidx.compose.runtime.*
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.components.*

private val BRANDS = listOf("Mastercard", "Visa", "Elo", "American Express", "Hipercard", "Outra")

/** Cadastro do cartão. Escolher o banco já preenche o nome e a conta. */
@Composable
fun CardDialog(
    card: CreditCard?,
    accounts: List<Account>,
    position: Int,
    onSave: (CreditCard) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var bank by remember { mutableStateOf(card?.bank ?: "other") }
    var name by remember { mutableStateOf(card?.name ?: "") }
    var brand by remember { mutableStateOf(card?.brand ?: "Mastercard") }
    var accountId by remember { mutableStateOf(card?.accountId) }
    var limit by remember { mutableStateOf(card?.let { editMoney(it.limitCents) } ?: "") }
    var closing by remember { mutableStateOf(card?.closingDay ?: 1) }
    var due by remember { mutableStateOf(card?.dueDay ?: 10) }
    val days = (1..31).map { it to "Dia $it" }
    val cents = parseMoney(limit)

    FormDialog(
        title = if (card == null) "Novo cartão" else "Editar cartão",
        canSave = name.isNotBlank() && cents != null && cents > 0,
        onSave = {
            val base = card ?: CreditCard(name = "", limitCents = 0, closingDay = 1, dueDay = 10, position = position)
            onSave(
                base.copy(
                    name = name.trim(), limitCents = cents!!, closingDay = closing, dueDay = due,
                    bank = bank, brand = brand, accountId = accountId
                )
            )
        },
        onDelete = onDelete,
        onDismiss = onDismiss
    ) {
        BankPicker(bank) { chosen ->
            // Só troca o nome se o usuário não tiver digitado um próprio
            if (name.isBlank() || name == bankOf(bank).name) name = chosen.name
            bank = chosen.key
            accountId = accounts.firstOrNull { it.bank == chosen.key }?.id ?: accountId
        }
        TextInput("Nome do cartão", name, { name = it })
        Picker("Bandeira", BRANDS.map { it to it }, brand) { brand = it }
        TextInput("Limite (R$)", limit, { limit = it }, number = true)
        Picker("Fechamento", days, closing) { closing = it }
        Picker("Vencimento", days, due) { due = it }
        Picker("Conta que paga", accounts.map { it.id as String? to it.name }, accountId) { accountId = it }
    }
}
