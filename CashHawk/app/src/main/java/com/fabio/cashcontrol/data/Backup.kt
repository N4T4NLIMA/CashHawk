package com.fabio.cashcontrol.data

import com.fabio.cashcontrol.domain.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Tudo que vai para o arquivo de backup. Sugestões de notificações ficam de fora. */
data class BackupData(
    val accounts: List<Account>,
    val cards: List<CreditCard>,
    val categories: List<Category>,
    val transactions: List<Transaction>,
    val people: List<Person> = emptyList(),
    val recurring: List<Recurring> = emptyList(),
    val limitCents: Long? = null
)

private const val VERSION = 3

fun BackupData.toJson(): String = JSONObject()
    .put("app", "CashHawk")
    .put("version", VERSION)
    .putOpt("limit", limitCents)
    .put("accounts", accounts.toArray {
        put("id", it.id).put("name", it.name).put("initial", it.initialCents)
            .put("bank", it.bank).put("position", it.position)
    })
    .put("cards", cards.toArray {
        put("id", it.id).put("name", it.name).put("limit", it.limitCents)
            .put("closing", it.closingDay).put("due", it.dueDay).put("bank", it.bank)
            .put("brand", it.brand).putOpt("account", it.accountId).put("position", it.position)
    })
    .put("categories", categories.toArray {
        put("id", it.id).put("name", it.name).put("type", it.type.name).putOpt("parent", it.parentId)
            .put("icon", it.icon).put("color", it.color)
    })
    .put("people", people.toArray { put("id", it.id).put("name", it.name) })
    .put("transactions", transactions.toArray {
        put("id", it.id).put("description", it.description).put("amount", it.amountCents)
            .put("type", it.type.name).put("date", it.date.toString())
            .putOpt("category", it.categoryId).putOpt("account", it.accountId)
            .putOpt("toAccount", it.toAccountId).putOpt("card", it.cardId)
            .putOpt("invoice", it.invoice?.toString()).putOpt("group", it.groupId)
            .putOpt("person", it.personId).put("shares", encodeShares(it.shares))
            .putOpt("recurring", it.recurringId).putOpt("recurringMonth", it.recurringMonth?.toString())
            .put("pending", it.pending).put("charge", it.chargeCents).put("notes", it.notes)
            .put("tags", it.tags).put("ignore", encodeIgnore(it.ignore))
            .putOpt("time", it.time?.toString()).put("splits", encodeSplits(it.splits))
    })
    .put("recurring", recurring.toArray {
        put("id", it.id).put("description", it.description).put("amount", it.amountCents)
            .put("type", it.type.name).put("day", it.day).put("start", it.start.toString())
            .putOpt("category", it.categoryId).putOpt("account", it.accountId)
            .putOpt("card", it.cardId).put("skipped", it.skipped).put("shares", encodeShares(it.shares))
            .put("splits", encodeSplits(it.splits))
    })
    .toString()

/** Lê o arquivo inteiro antes de qualquer alteração: se algo estiver errado, lança exceção. */
fun parseBackup(text: String): BackupData {
    val root = JSONObject(text)
    require(root.getString("app") == "CashHawk" && root.getInt("version") == VERSION) { "Arquivo não reconhecido" }
    return BackupData(
        accounts = root.list("accounts") {
            Account(getString("id"), getString("name"), getLong("initial"), getString("bank"), getInt("position"))
        },
        cards = root.list("cards") {
            CreditCard(
                getString("id"), getString("name"), getLong("limit"), getInt("closing"), getInt("due"),
                getString("bank"), getString("brand"), text("account"), getInt("position")
            )
        },
        categories = root.list("categories") {
            Category(
                getString("id"), getString("name"), TxType.valueOf(getString("type")), text("parent"),
                getString("icon"), getLong("color")
            )
        },
        people = root.list("people") { Person(getString("id"), getString("name")) },
        transactions = root.list("transactions") {
            Transaction(
                id = getString("id"),
                description = getString("description"),
                amountCents = getLong("amount"),
                type = TxType.valueOf(getString("type")),
                date = LocalDate.parse(getString("date")),
                categoryId = text("category"),
                accountId = text("account"),
                toAccountId = text("toAccount"),
                cardId = text("card"),
                invoice = text("invoice")?.let(YearMonth::parse),
                groupId = text("group"),
                personId = text("person"),
                shares = decodeShares(getString("shares")),
                recurringId = text("recurring"),
                recurringMonth = text("recurringMonth")?.let(YearMonth::parse),
                pending = getBoolean("pending"),
                chargeCents = getLong("charge"),
                notes = getString("notes"),
                tags = getString("tags"),
                ignore = decodeIgnore(getString("ignore")),
                time = text("time")?.let(LocalTime::parse),
                splits = decodeSplits(getString("splits"))
            )
        },
        recurring = root.list("recurring") {
            Recurring(
                getString("id"), getString("description"), getLong("amount"), TxType.valueOf(getString("type")),
                getInt("day"), LocalDate.parse(getString("start")),
                text("category"), text("account"), text("card"), getString("skipped"),
                decodeShares(getString("shares")), decodeSplits(getString("splits"))
            )
        },
        limitCents = if (root.has("limit")) root.getLong("limit") else null
    )
}

private fun <T> List<T>.toArray(fill: JSONObject.(T) -> Unit) =
    JSONArray().also { array -> forEach { array.put(JSONObject().apply { fill(it) }) } }

private fun <T> JSONObject.list(key: String, read: JSONObject.() -> T): List<T> {
    val array = getJSONArray(key)
    return List(array.length()) { array.getJSONObject(it).read() }
}

private fun JSONObject.text(key: String): String? = if (has(key)) getString(key) else null
