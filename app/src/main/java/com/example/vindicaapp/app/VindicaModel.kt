package com.example.vindicaapp.app

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vindicaapp.data.Archive
import com.example.vindicaapp.data.Draft
import com.example.vindicaapp.data.ImportRow
import com.example.vindicaapp.data.LedgerRepository
import com.example.vindicaapp.data.Preview
import com.example.vindicaapp.data.SessionRow
import com.example.vindicaapp.data.imports.Mapping
import com.example.vindicaapp.data.imports.guess
import com.example.vindicaapp.domain.Account
import com.example.vindicaapp.domain.Entry
import com.example.vindicaapp.domain.Kind
import com.example.vindicaapp.domain.minorUnits
import com.example.vindicaapp.domain.safely
import java.io.IOException
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Theme(val title: String) { SYSTEM("Sistemos"), LIGHT("Šviesi"), DARK("Tamsi") }
private val Context.settings by preferencesDataStore("vindica_settings")
private val themeKey = stringPreferencesKey("theme")

data class LedgerState(
    val entries: List<Entry> = emptyList(), val accounts: List<Account> = emptyList(),
    val imports: List<ImportRow> = emptyList(), val sessions: List<SessionRow> = emptyList(),
    val loading: Boolean = true
)
data class ImportState(
    val draft: Draft? = null, val account: Long? = null, val sheet: Int = 0, val mapping: Mapping = Mapping(),
    val preview: Preview? = null, val keep: Set<Int> = emptySet(), val error: String? = null
)

class VindicaModel(private val context: Context, private val repository: LedgerRepository) : ViewModel() {
    val ledger = combine(repository.entries, repository.accounts, repository.imports, repository.sessions) {
            entries, accounts, imports, sessions -> LedgerState(entries, accounts, imports, sessions, false)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LedgerState())
    val theme = context.settings.data.catch {
        if (it is IOException) emit(emptyPreferences()) else throw it
    }.map { prefs -> Theme.entries.firstOrNull { it.name == prefs[themeKey] } ?: Theme.SYSTEM }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Theme.SYSTEM)

    private val operationBusy = MutableStateFlow(false)
    val busy = operationBusy.asStateFlow()
    private val notice = MutableStateFlow<String?>(null)
    val message = notice.asStateFlow()
    private val import = MutableStateFlow(ImportState())
    val importer = import.asStateFlow()
    private val openedArchive = MutableStateFlow<Pair<Long, Archive>?>(null)
    val archive = openedArchive.asStateFlow()
    private val failedArchive = MutableStateFlow<Long?>(null)
    val archiveError = failedArchive.asStateFlow()
    private val init = viewModelScope.launch {
        safely { repository.initialize() }.onFailure { notice.value = "Nepavyko paruošti duomenų bazės." }
    }

    fun clearMessage() { notice.value = null }
    fun setTheme(value: Theme) = operation { context.settings.edit { it[themeKey] = value.name } }

    fun addAccount(name: String, currency: String, opening: String, date: String, done: () -> Unit) = operation {
        val unit = currency.trim().uppercase(Locale.ROOT)
        require(unit.length == 3) { "Įveskite trijų raidžių valiutos kodą." }
        val value = opening.takeIf(String::isNotBlank)?.let { minorUnits(it, ',' in it, unit) }
        val day = date.takeIf(String::isNotBlank)?.let {
            safely { LocalDate.parse(it) }.getOrElse { error("Įveskite datą YYYY-MM-DD.") }
        }
        chooseAccount(repository.addAccount(name, unit, value, day))
        done()
    }

    fun open(uri: Uri) = operation {
        val previous = import.value
        previous.draft?.let { repository.cancel(it.id) }
        import.value = ImportState(account = previous.account ?: ledger.value.accounts.firstOrNull()?.id)
        safely { repository.open(uri) }.onSuccess {
            import.value = import.value.copy(draft = it, mapping = guess(it.statement.sheets.first()))
        }.onFailure {
            import.value = import.value.copy(error = it.message ?: "Nepavyko atidaryti failo.")
        }
    }

    fun chooseAccount(id: Long) {
        import.value = import.value.copy(account = id.takeIf { it > 0 }, preview = null, keep = emptySet())
    }

    fun chooseSheet(index: Int) {
        val current = import.value
        val sheet = current.draft?.statement?.sheets?.get(index) ?: return
        import.value = current.copy(sheet = index, mapping = guess(sheet), preview = null, keep = emptySet())
    }

    fun configure(mapping: Mapping) {
        import.value = import.value.copy(mapping = mapping, preview = null, keep = emptySet())
    }

    fun keepRow(row: Int, keep: Boolean) {
        val current = import.value
        import.value = current.copy(keep = if (keep) current.keep + row else current.keep - row)
    }

    fun preview() = operation {
        val current = import.value
        val draft = current.draft ?: return@operation
        val account = current.account ?: return@operation
        import.value = current.copy(preview = repository.preview(draft, current.sheet, current.mapping, account))
    }

    fun commit(done: (String) -> Unit) = operation {
        val current = import.value
        val draft = current.draft ?: return@operation
        val account = current.account ?: return@operation
        safely { repository.commit(draft, current.sheet, current.mapping, account, current.keep) }.onSuccess { count ->
            import.value = ImportState(account = account)
            notice.value = "Importuota operacijų: ${count}."
            done(draft.id)
        }.onFailure {
            import.value = ImportState(account = account, error = it.message ?: "Nepavyko importuoti.")
        }
    }

    fun deleteImport(id: String, done: () -> Unit) = operation {
        repository.deleteImport(id)
        if (import.value.draft?.id == id) import.value = ImportState(account = import.value.account)
        notice.value = "Importas ištrintas."
        done()
    }

    fun cancel(done: () -> Unit) = operation {
        import.value.draft?.let { repository.cancel(it.id) }
        import.value = ImportState(account = import.value.account)
        done()
    }

    fun edit(entry: Entry, description: String, input: String, kind: Kind, category: String,
             rememberRule: Boolean, done: () -> Unit) = operation {
        val amount = minorUnits(input, ',' in input, entry.currency)
        val signed = when (kind) {
            Kind.INCOME, Kind.REFUND -> kotlin.math.abs(amount)
            Kind.EXPENSE -> -kotlin.math.abs(amount)
            Kind.TRANSFER -> amount
        }
        repository.edit(entry.id, description, signed, kind, category, rememberRule)
        notice.value = "Operacija išsaugota."
        done()
    }

    fun save(done: (Long) -> Unit) = operation {
        val id = repository.saveSession()
        notice.value = "Sesijos rezultatai išsaugoti."
        done(id)
    }

    fun loadArchive(id: Long) {
        if (archive.value?.first == id) return
        viewModelScope.launch {
            if (failedArchive.value == id) failedArchive.value = null
            safely { repository.archive(id) }
                .onSuccess { openedArchive.value = id to it }
                .onFailure { failedArchive.value = id }
        }
    }

    fun export(id: String, uri: Uri) = operation {
        repository.exportSource(id, uri)
        notice.value = "Pradinis failas išsaugotas."
    }

    private fun operation(task: suspend () -> Unit) {
        if (operationBusy.value) return
        operationBusy.value = true
        viewModelScope.launch {
            try {
                init.join()
                safely { task() }.onFailure {
                    notice.value = when (it) {
                        is IllegalArgumentException, is IllegalStateException ->
                            it.message ?: "Nepavyko atlikti veiksmo."
                        else -> "Nepavyko atlikti veiksmo."
                    }
                }
            } finally {
                operationBusy.value = false
            }
        }
    }
}
