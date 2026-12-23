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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.fabio.cashcontrol.domain.Recurring
import com.fabio.cashcontrol.domain.Account
import com.fabio.cashcontrol.domain.Category
import com.fabio.cashcontrol.domain.CreditCard
import com.fabio.cashcontrol.domain.Suggestion
import com.fabio.cashcontrol.domain.Transaction
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

/** Ensina o Room a salvar tipos de data. */
class Converters {
    @TypeConverter fun dateToLong(date: LocalDate): Long = date.toEpochDay()
    @TypeConverter fun longToDate(value: Long): LocalDate = LocalDate.ofEpochDay(value)
    @TypeConverter fun monthToText(month: YearMonth?): String? = month?.toString()
    @TypeConverter fun textToMonth(value: String?): YearMonth? = value?.let(YearMonth::parse)
}

@Dao
interface CashDao {
    @Query("SELECT * FROM transactions ORDER BY date DESC") fun transactions(): Flow<List<Transaction>>
    @Query("SELECT * FROM accounts ORDER BY name") fun accounts(): Flow<List<Account>>
    @Query("SELECT * FROM cards ORDER BY name") fun cards(): Flow<List<CreditCard>>
    @Query("SELECT * FROM categories ORDER BY name") fun categories(): Flow<List<Category>>
    @Query("SELECT * FROM suggestions WHERE pending = 1 ORDER BY postedAt DESC") fun pending(): Flow<List<Suggestion>>

    // Usados só na restauração do backup
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM accounts") suspend fun clearAccounts()
    @Query("DELETE FROM cards") suspend fun clearCards()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM suggestions") suspend fun clearSuggestions()

    @Query("SELECT * FROM recurring ORDER BY day") fun recurring(): Flow<List<Recurring>>
    @Upsert suspend fun save(recurring: Recurring)
    @Delete suspend fun delete(recurring: Recurring)
    @Query("DELETE FROM recurring") suspend fun clearRecurring()
    @Query("UPDATE recurring SET categoryId = NULL WHERE categoryId IN (SELECT id FROM categories WHERE id = :id OR parentId = :id)")
    suspend fun clearRecurringCategory(id: String)

    @Upsert suspend fun save(items: List<Transaction>)
    @Upsert suspend fun save(account: Account)
    @Upsert suspend fun save(card: CreditCard)
    @Upsert suspend fun save(category: Category)
    @Upsert suspend fun save(suggestion: Suggestion)

    @Delete suspend fun delete(account: Account)
    @Delete suspend fun delete(card: CreditCard)

    @Query("DELETE FROM transactions WHERE id = :id OR groupId = :groupId")
    suspend fun deleteTransaction(id: String, groupId: String?)

    @Query("DELETE FROM categories WHERE id = :id OR parentId = :id")
    suspend fun deleteCategory(id: String)

    @Query("UPDATE transactions SET categoryId = NULL WHERE categoryId IN (SELECT id FROM categories WHERE id = :id OR parentId = :id)")
    suspend fun clearCategory(id: String)

    @Query("SELECT COUNT(*) FROM categories") suspend fun categoryCount(): Int

    @Query("SELECT COUNT(*) FROM suggestions WHERE fingerprint = :fingerprint AND ABS(postedAt - :postedAt) < :windowMs")
    suspend fun countSimilar(fingerprint: Int, postedAt: Long, windowMs: Long): Int

    /** Ao resolver a sugestão, apaga o texto da notificação (privacidade). */
    @Query("UPDATE suggestions SET pending = 0, rawText = '' WHERE id = :id")
    suspend fun resolve(id: String)
}

@Database(
    entities = [Transaction::class, Account::class, CreditCard::class, Category::class, Suggestion::class, Recurring::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): CashDao

    companion object {
        /** Nome novo: o app começa do zero, sem migrar o banco antigo. */
        private val ADD_DEBTS_AND_RECURRING = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN person TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN sharedCents INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN recurringId TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recurring` (`id` TEXT NOT NULL, `description` TEXT NOT NULL, " +
                        "`amountCents` INTEGER NOT NULL, `type` TEXT NOT NULL, `day` INTEGER NOT NULL, " +
                        "`start` INTEGER NOT NULL, `categoryId` TEXT, `accountId` TEXT, `cardId` TEXT, " +
                        "`skipped` TEXT NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "cashhawk.db")
                .addMigrations(ADD_DEBTS_AND_RECURRING)
                .build()
    }
}
