package com.fabio.cashcontrol.data

import androidx.room.withTransaction
import com.fabio.cashcontrol.domain.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Única porta de entrada para os dados. Operações simples usam [dao] direto. */
class Repository(private val db: AppDatabase) {

    val dao = db.dao()
    private val suggestionLock = Mutex()

    /** Cria a carteira e as categorias iniciais no primeiro uso. */
    suspend fun seedIfEmpty() = db.withTransaction {
        if (dao.categoryCount() > 0) return@withTransaction
        dao.save(Account(id = "wallet", name = "Carteira", bank = "wallet"))
        defaultCategories().forEach { dao.save(it) }
    }

    /** Salva a sugestão, ignorando a mesma notificação repetida em até 2 minutos. */
    suspend fun addSuggestion(suggestion: Suggestion) = suggestionLock.withLock {
        if (dao.countSimilar(suggestion.fingerprint, suggestion.postedAt, 120_000) == 0) dao.save(suggestion)
    }

    /** Grava tudo junto: lançamentos, a conta fixa criada e a baixa da sugestão. */
    suspend fun saveTransactions(items: List<Transaction>, recurring: Recurring?, suggestionId: String?) =
        db.withTransaction {
            recurring?.let { dao.save(it) }
            dao.save(items)
            suggestionId?.let { dao.resolve(it) }
        }

    suspend fun snapshot(limitCents: Long?) = db.withTransaction {
        BackupData(
            accounts = dao.accounts().first(),
            cards = dao.cards().first(),
            categories = dao.categories().first(),
            transactions = dao.transactions().first(),
            people = dao.people().first(),
            recurring = dao.recurring().first(),
            limitCents = limitCents
        )
    }

    /** Substitui todos os dados pelos do backup. Se falhar no meio, nada muda. */
    suspend fun restore(data: BackupData) = db.withTransaction {
        dao.clearTransactions()
        dao.clearAccounts()
        dao.clearCards()
        dao.clearCategories()
        dao.clearPeople()
        dao.clearRecurring()
        dao.clearSuggestions()
        data.accounts.forEach { dao.save(it) }
        data.cards.forEach { dao.save(it) }
        data.categories.forEach { dao.save(it) }
        data.people.forEach { dao.save(it) }
        data.recurring.forEach { dao.save(it) }
        dao.save(data.transactions)
    }

    suspend fun deleteCategory(id: String) = db.withTransaction {
        dao.clearCategory(id)
        dao.clearRecurringCategory(id)
        dao.deleteCategory(id)
    }
}
