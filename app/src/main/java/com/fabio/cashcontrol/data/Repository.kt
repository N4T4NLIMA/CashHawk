package com.fabio.cashcontrol.data

import androidx.room.withTransaction
import com.fabio.cashcontrol.domain.Account
import com.fabio.cashcontrol.domain.Category
import com.fabio.cashcontrol.domain.Suggestion
import com.fabio.cashcontrol.domain.Transaction
import com.fabio.cashcontrol.domain.TxType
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
        dao.save(Account(id = "wallet", name = "Carteira"))

        fun id(name: String) = "seed-$name"
        suspend fun group(type: TxType, name: String, vararg children: String) {
            dao.save(Category(id(name), name, type))
            children.forEach { dao.save(Category(id("$name-$it"), it, type, parentId = id(name))) }
        }
        group(TxType.EXPENSE, "Alimentação", "Mercado", "Restaurante", "Delivery")
        group(TxType.EXPENSE, "Moradia", "Aluguel", "Contas", "Manutenção")
        group(TxType.EXPENSE, "Transporte", "Combustível", "Aplicativo", "Público")
        group(TxType.EXPENSE, "Saúde", "Farmácia", "Consultas")
        group(TxType.EXPENSE, "Lazer", "Assinaturas", "Viagem")
        group(TxType.EXPENSE, "Educação")
        group(TxType.EXPENSE, "Outros")
        group(TxType.INCOME, "Salário")
        group(TxType.INCOME, "Renda extra")
        group(TxType.INCOME, "Outras receitas")
    }

    /** Salva a sugestão, ignorando a mesma notificação repetida em até 2 minutos. */
    suspend fun addSuggestion(suggestion: Suggestion) = suggestionLock.withLock {
        if (dao.countSimilar(suggestion.fingerprint, suggestion.postedAt, 120_000) == 0) dao.save(suggestion)
    }

    /** Grava a movimentação e, se veio de notificação, baixa a sugestão junto. */
    suspend fun saveTransactions(items: List<Transaction>, suggestionId: String? = null) = db.withTransaction {
        dao.save(items)
        suggestionId?.let { dao.resolve(it) }
    }

    suspend fun snapshot(limitCents: Long?) = db.withTransaction {
        BackupData(
            dao.accounts().first(), dao.cards().first(), dao.categories().first(),
            dao.transactions().first(), limitCents, dao.recurring().first()
        )
    }

    /** Substitui todos os dados pelos do backup. Se falhar no meio, nada muda. */
    suspend fun restore(data: BackupData) = db.withTransaction {
        dao.clearTransactions()
        dao.clearAccounts()
        dao.clearCards()
        dao.clearCategories()
        dao.clearSuggestions()
        dao.clearRecurring()
        data.recurring.forEach { dao.save(it) }
        data.accounts.forEach { dao.save(it) }
        data.cards.forEach { dao.save(it) }
        data.categories.forEach { dao.save(it) }
        dao.save(data.transactions)
    }

    suspend fun deleteCategory(id: String) = db.withTransaction {
        dao.clearCategory(id)
        dao.clearRecurringCategory(id)
        dao.deleteCategory(id)
    }
}
