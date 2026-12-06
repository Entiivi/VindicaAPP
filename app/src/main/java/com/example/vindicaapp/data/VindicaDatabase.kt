package com.example.vindicaapp.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import com.example.vindicaapp.domain.Account
import com.example.vindicaapp.domain.Entry
import com.example.vindicaapp.domain.Kind
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "accounts")
data class AccountRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val currency: String,
    val opening: Long?, val start: Long?
) {
    fun domain() = Account(id, name, currency, opening, start?.let(LocalDate::ofEpochDay))
}

@Entity(tableName = "imports")
data class ImportRow(
    @PrimaryKey val id: String, val name: String, val created: Long, val status: String, val detail: String,
    val account: Long? = null, val hash: String? = null, val sheet: String? = null, val format: String? = null,
    val firstDay: Long? = null, val lastDay: Long? = null
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(entity = AccountRow::class, parentColumns = ["id"], childColumns = ["account"]),
        ForeignKey(entity = ImportRow::class, parentColumns = ["id"], childColumns = ["batch"])
    ],
    indices = [
        Index(value = ["account", "reference"], unique = true), Index(value = ["account", "date"]),
        Index(value = ["category", "date"]), Index("batch")
    ]
)
data class EntryRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val batch: String, val account: Long, val currency: String,
    val date: Long, val amount: Long, val description: String, val merchant: String, val category: String,
    val kind: String, val source: String, val reference: String?
) {
    fun domain() = Entry(id, batch, account, currency, LocalDate.ofEpochDay(date), amount, description,
        category, Kind.valueOf(kind), source, reference)
}

@Entity(tableName = "categories")
data class CategoryRow(@PrimaryKey val id: String, val label: String)

@Entity(tableName = "category_rules")
data class RuleRow(@PrimaryKey val merchant: String, val category: String)

@Entity(tableName = "sessions")
data class SessionRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val created: Long,
    val firstDay: Long, val lastDay: Long, val count: Int
)

@Entity(
    tableName = "session_parts", primaryKeys = ["session", "kind", "key"],
    foreignKeys = [ForeignKey(entity = SessionRow::class, parentColumns = ["id"],
        childColumns = ["session"], onDelete = ForeignKey.CASCADE)]
)
data class SessionPart(val session: Long, val kind: String, val key: String, val json: String)

@Dao
interface LedgerDao {
    @Query("SELECT * FROM accounts ORDER BY name") fun accounts(): Flow<List<AccountRow>>
    @Query("SELECT * FROM accounts ORDER BY name") suspend fun readAccounts(): List<AccountRow>
    @Insert suspend fun addAccount(row: AccountRow): Long
    @Query("SELECT * FROM imports ORDER BY created DESC") fun imports(): Flow<List<ImportRow>>
    @Query("SELECT * FROM imports WHERE status = :status") suspend fun importsWithStatus(status: String): List<ImportRow>
    @Query("SELECT * FROM imports WHERE id = :id") suspend fun readImport(id: String): ImportRow?
    @Query("SELECT COUNT(*) FROM imports WHERE status = 'READY' AND account = :account AND hash = :hash AND sheet = :sheet")
    suspend fun previouslyImported(account: Long, hash: String, sheet: String): Int
    @Insert suspend fun addImport(row: ImportRow)
    @Update suspend fun updateImport(row: ImportRow)
    @Query("DELETE FROM imports WHERE id = :id AND status != 'READY'") suspend fun discardImport(id: String)
    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC") fun entries(): Flow<List<EntryRow>>
    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC") suspend fun readEntries(): List<EntryRow>
    @Query("SELECT * FROM transactions WHERE account = :account") suspend fun accountEntries(account: Long): List<EntryRow>
    @Query("SELECT * FROM transactions WHERE id = :id") suspend fun entry(id: Long): EntryRow?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addEntries(rows: List<EntryRow>): List<Long>
    @Update suspend fun updateEntry(row: EntryRow)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun seedCategories(rows: List<CategoryRow>)
    @Query("SELECT * FROM category_rules") suspend fun rules(): List<RuleRow>
    @Query("UPDATE transactions SET category = :category, source = 'RULE' WHERE merchant = :merchant AND id != :editedId")
    suspend fun applyCategoryRule(merchant: String, category: String, editedId: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveRule(row: RuleRow)
    @Query("SELECT * FROM sessions ORDER BY created DESC") fun sessions(): Flow<List<SessionRow>>
    @Insert suspend fun addSession(row: SessionRow): Long
    @Insert suspend fun addParts(rows: List<SessionPart>)
    @Query("DELETE FROM transactions WHERE batch = :id") suspend fun deleteImportEntries(id: String)
    @Query("DELETE FROM imports WHERE id = :id") suspend fun deleteImport(id: String)
    @Query("SELECT EXISTS(SELECT 1 FROM session_parts WHERE kind = 'source' AND `key` = :id)")
    suspend fun hasArchivedSource(id: String): Boolean

    @Query("SELECT * FROM session_parts WHERE session = :id") suspend fun parts(id: Long): List<SessionPart>
}

@Database(entities = [AccountRow::class, ImportRow::class, EntryRow::class, CategoryRow::class, RuleRow::class,
    SessionRow::class, SessionPart::class], version = 1)
abstract class VindicaDatabase : RoomDatabase() {
    abstract fun ledger(): LedgerDao
}
