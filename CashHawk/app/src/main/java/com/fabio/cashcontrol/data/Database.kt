package com.fabio.cashcontrol.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import com.fabio.cashcontrol.domain.*
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Ensina o Room a salvar datas e listas como texto ou número. */
class Converters {
    @TypeConverter fun dateToLong(date: LocalDate): Long = date.toEpochDay()
    @TypeConverter fun longToDate(value: Long): LocalDate = LocalDate.ofEpochDay(value)
    @TypeConverter fun monthToText(month: YearMonth?): String? = month?.toString()
    @TypeConverter fun textToMonth(value: String?): YearMonth? = value?.let(YearMonth::parse)
    @TypeConverter fun timeToMinutes(time: LocalTime?): Int? = time?.let { it.hour * 60 + it.minute }
    @TypeConverter fun minutesToTime(value: Int?): LocalTime? = value?.let { LocalTime.of(it / 60, it % 60) }
    @TypeConverter fun splitsToText(splits: List<CategorySplit>): String = encodeSplits(splits)
    @TypeConverter fun textToSplits(value: String): List<CategorySplit> = decodeSplits(value)
    @TypeConverter fun sharesToText(shares: List<Share>): String = encodeShares(shares)
    @TypeConverter fun textToShares(value: String): List<Share> = decodeShares(value)
    @TypeConverter fun ignoreToText(ignore: Set<Ignore>): String = encodeIgnore(ignore)
    @TypeConverter fun textToIgnore(value: String): Set<Ignore> = decodeIgnore(value)
}

@Dao
interface CashDao {
    @Query("SELECT * FROM transactions ORDER BY date DESC, time DESC") fun transactions(): Flow<List<Transaction>>
    @Query("SELECT * FROM accounts ORDER BY position, name") fun accounts(): Flow<List<Account>>
    @Query("SELECT * FROM cards ORDER BY position, name") fun cards(): Flow<List<CreditCard>>
    @Query("SELECT * FROM categories ORDER BY name") fun categories(): Flow<List<Category>>
    @Query("SELECT * FROM people ORDER BY name") fun people(): Flow<List<Person>>
    @Query("SELECT * FROM recurring ORDER BY day") fun recurring(): Flow<List<Recurring>>
    @Query("SELECT * FROM suggestions WHERE pending = 1 ORDER BY postedAt DESC") fun pending(): Flow<List<Suggestion>>

    @Upsert suspend fun save(items: List<Transaction>)
    @Upsert suspend fun saveAccounts(items: List<Account>)
    @Upsert suspend fun save(account: Account)
    @Upsert suspend fun save(card: CreditCard)
    @Upsert suspend fun save(category: Category)
    @Upsert suspend fun save(person: Person)
    @Upsert suspend fun save(recurring: Recurring)
    @Upsert suspend fun save(suggestion: Suggestion)

    @Delete suspend fun delete(account: Account)
    @Delete suspend fun delete(card: CreditCard)
    @Delete suspend fun delete(person: Person)
    @Delete suspend fun delete(recurring: Recurring)

    @Query("DELETE FROM transactions WHERE id = :id OR groupId = :groupId")
    suspend fun deleteTransaction(id: String, groupId: String?)

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteTransactions(ids: List<String>)

    // Excluir uma categoria também remove as subcategorias e solta os lançamentos
    @Query("DELETE FROM categories WHERE id = :id OR parentId = :id")
    suspend fun deleteCategory(id: String)

    @Query("UPDATE transactions SET categoryId = NULL WHERE categoryId IN (SELECT id FROM categories WHERE id = :id OR parentId = :id)")
    suspend fun clearCategory(id: String)

    @Query("UPDATE recurring SET categoryId = NULL WHERE categoryId IN (SELECT id FROM categories WHERE id = :id OR parentId = :id)")
    suspend fun clearRecurringCategory(id: String)

    // Usados só na restauração do backup
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM accounts") suspend fun clearAccounts()
    @Query("DELETE FROM cards") suspend fun clearCards()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM people") suspend fun clearPeople()
    @Query("DELETE FROM recurring") suspend fun clearRecurring()
    @Query("DELETE FROM suggestions") suspend fun clearSuggestions()

    @Query("SELECT COUNT(*) FROM categories") suspend fun categoryCount(): Int

    @Query("SELECT COUNT(*) FROM suggestions WHERE fingerprint = :fingerprint AND ABS(postedAt - :postedAt) < :windowMs")
    suspend fun countSimilar(fingerprint: Int, postedAt: Long, windowMs: Long): Int

    /** Ao resolver a sugestão, apaga o texto da notificação (privacidade). */
    @Query("UPDATE suggestions SET pending = 0, rawText = '' WHERE id = :id")
    suspend fun resolve(id: String)
}

@Database(
    entities = [
        Transaction::class, Account::class, CreditCard::class, Category::class,
        Person::class, Recurring::class, Suggestion::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): CashDao

    companion object {
        /** O app ainda não foi distribuído, então o esquema recomeça num arquivo novo. */
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "cashhawk-app.db").build()
    }
}
