package com.fabio.cashcontrol.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fabio.cashcontrol.CashHawkApp
import com.fabio.cashcontrol.data.HomeBlock
import com.fabio.cashcontrol.data.Prefs
import com.fabio.cashcontrol.data.parseBackup
import com.fabio.cashcontrol.data.toJson
import com.fabio.cashcontrol.domain.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tudo que as telas precisam para desenhar. */
data class UiState(
    val transactions: List<Transaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val cards: List<CreditCard> = emptyList(),
    val categories: List<Category> = emptyList(),
    val people: List<Person> = emptyList(),
    val recurring: List<Recurring> = emptyList(),
    val suggestions: List<Suggestion> = emptyList(),
    val prefs: Prefs = Prefs()
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as CashHawkApp
    private val repo = app.repository
    private val dao = repo.dao

    private val registry = combine(dao.accounts(), dao.cards(), dao.categories(), dao.people(), dao.recurring()) {
            accounts, cards, categories, people, recurring ->
        UiState(accounts = accounts, cards = cards, categories = categories, people = people, recurring = recurring)
    }

    val state = combine(dao.transactions(), registry, dao.pending(), app.settings.prefs) { tx, reg, pending, prefs ->
        reg.copy(transactions = tx, suggestions = pending, prefs = prefs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    init {
        launch { repo.seedIfEmpty() }
    }

    private fun launch(block: suspend CoroutineScope.() -> Unit) {
        viewModelScope.launch(block = block)
    }

    // ---------- Lançamentos ----------

    fun save(items: List<Transaction>, recurring: Recurring? = null, suggestionId: String? = null) =
        launch { repo.saveTransactions(items, recurring, suggestionId) }

    /** Apaga o lançamento; se for parcelado, apaga todas as parcelas. */
    fun delete(tx: Transaction) = launch { dao.deleteTransaction(tx.id, tx.groupId) }

    /** Reabrir fatura = apagar os pagamentos dela. */
    fun deleteAll(items: List<Transaction>) = launch { dao.deleteTransactions(items.map { it.id }) }

    fun togglePending(tx: Transaction) = save(listOf(tx.copy(pending = !tx.pending)))
    fun ignore(suggestion: Suggestion) = launch { dao.resolve(suggestion.id) }

    // ---------- Cadastros ----------

    fun save(recurring: Recurring) = launch { dao.save(recurring) }
    fun delete(recurring: Recurring) = launch { dao.delete(recurring) }
    fun skip(bill: Bill) = save(
        bill.recurring.copy(skipped = (bill.recurring.skipped.split(',') + bill.month.toString())
            .filter { it.isNotEmpty() }.joinToString(","))
    )

    fun save(account: Account) = launch { dao.save(account) }
    fun save(card: CreditCard) = launch { dao.save(card) }
    fun save(category: Category) = launch { dao.save(category) }
    fun save(person: Person) = launch { dao.save(person) }
    fun delete(account: Account) = launch { dao.delete(account) }
    fun delete(card: CreditCard) = launch { dao.delete(card) }
    fun delete(category: Category) = launch { repo.deleteCategory(category.id) }
    fun delete(person: Person) = launch { dao.delete(person) }

    /** Troca a conta de lugar com a vizinha ([step] = -1 sobe, 1 desce). */
    fun move(account: Account, step: Int) {
        val list = state.value.accounts.toMutableList()
        val from = list.indexOfFirst { it.id == account.id }
        val to = from + step
        if (from < 0 || to !in list.indices) return
        list.add(to, list.removeAt(from))
        launch { dao.saveAccounts(list.mapIndexed { i, a -> a.copy(position = i) }) }
    }

    // ---------- Ajustes ----------

    fun setLimit(cents: Long?) = launch { app.settings.setLimit(cents) }
    fun setAppEnabled(pkg: String, enabled: Boolean) = launch { app.settings.setEnabled(pkg, enabled) }
    fun toggleHideValues() = launch { app.settings.toggleHideValues() }
    fun setHomeOrder(order: List<HomeBlock>) = launch { app.settings.setHomeOrder(order) }

    // ---------- Backup ----------

    /** Aviso do último backup ou restauração. */
    var backupMessage by mutableStateOf<String?>(null)
        private set

    fun exportBackup(uri: Uri) = launch {
        backupMessage = runCatching {
            val data = repo.snapshot(app.settings.prefs.first().limitCents)
            withContext(Dispatchers.IO) {
                // "wt" apaga o conteúdo anterior quando se grava sobre um arquivo existente
                app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(data.toJson().toByteArray()) }
            }
        }.fold({ "Backup salvo." }, { "Não foi possível salvar o backup." })
    }

    fun importBackup(uri: Uri) = launch {
        backupMessage = runCatching {
            val data = withContext(Dispatchers.IO) {
                parseBackup(app.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() })
            }
            repo.restore(data)
            app.settings.setLimit(data.limitCents)
        }.fold({ "Backup restaurado." }, { "Arquivo inválido. Nada foi alterado." })
    }
}
