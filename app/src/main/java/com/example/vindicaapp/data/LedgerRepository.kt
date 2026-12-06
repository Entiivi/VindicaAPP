package com.example.vindicaapp.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import com.example.vindicaapp.data.imports.InvalidRow
import com.example.vindicaapp.data.imports.Mapping
import com.example.vindicaapp.data.imports.Parsed
import com.example.vindicaapp.data.imports.Statement
import com.example.vindicaapp.data.imports.parseSheet
import com.example.vindicaapp.data.imports.readCsv
import com.example.vindicaapp.data.imports.readXlsx
import com.example.vindicaapp.domain.Kind
import com.example.vindicaapp.domain.Status
import com.example.vindicaapp.domain.categories
import com.example.vindicaapp.domain.categorize
import com.example.vindicaapp.domain.currencyScale
import com.example.vindicaapp.domain.merchant
import com.example.vindicaapp.domain.safely
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class Draft(val id: String, val filename: String, val statement: Statement)
enum class Duplicate { NONE, CONFIRMED, POSSIBLE }
data class Reviewed(val parsed: Parsed, val duplicate: Duplicate)
data class Preview(val rows: List<Reviewed>, val errors: List<InvalidRow>, val repeat: Boolean) {
    fun accepted(keep: Set<Int>) = rows.filter {
        it.duplicate == Duplicate.NONE || (it.duplicate == Duplicate.POSSIBLE && it.parsed.row in keep)
    }
}

class LedgerRepository(
    private val database: VindicaDatabase, private val resolver: ContentResolver, private val files: File
) {
    private val dao = database.ledger()
    val entries = dao.entries().map { rows -> rows.map(EntryRow::domain) }
    val accounts = dao.accounts().map { rows -> rows.map(AccountRow::domain) }
    val imports = dao.imports()
    val sessions = dao.sessions()

    suspend fun initialize() = withContext(Dispatchers.IO) {
        dao.seedCategories(categories.map { (id, label) -> CategoryRow(id, label) })
        for (row in dao.importsWithStatus(Status.PROCESSING.name)) {
            fail(row.id, "Apdorojimas nutrūko. Pasirinkite failą dar kartą.")
        }
        dao.importsWithStatus(Status.ERROR.name).forEach { original(it.id).delete() }
    }

    suspend fun addAccount(name: String, currency: String, opening: Long?, date: LocalDate?): Long {
        require(name.trim().length in 1..60) { "Įveskite sąskaitos pavadinimą iki 60 simbolių." }
        currencyScale(currency)
        require((opening == null) == (date == null)) { "Nurodykite pradinį likutį ir jo datą." }
        return dao.addAccount(AccountRow(name = name.trim(), currency = currency, opening = opening,
            start = date?.toEpochDay()))
    }

    suspend fun open(uri: Uri): Draft = withContext(Dispatchers.IO) {
        val filename = safely {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()?.take(160)?.takeIf(String::isNotBlank) ?: uri.lastPathSegment?.substringAfterLast('/')?.take(160) ?: "Išrašas"
        val id = UUID.randomUUID().toString()
        val row = ImportRow(id, filename, System.currentTimeMillis(), Status.PROCESSING.name, "Skaitomas failas.")
        dao.addImport(row)
        safely {
            val bytes = read(uri)
            val zip = bytes.size >= 4 && bytes[0] == 80.toByte() && bytes[1] == 75.toByte()
            val document = when {
                zip -> readXlsx(bytes)
                filename.endsWith(".xlsx", true) -> error("Tai nėra galiojantis XLSX failas.")
                else -> readCsv(bytes)
            }
            check(files.isDirectory || files.mkdirs()) { "Nepavyko paruošti vietos pradiniam failui." }
            original(id).outputStream().use { output -> output.write(bytes); output.fd.sync() }
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            dao.updateImport(row.copy(hash = hash, format = document.format, detail = "Laukiama importo patvirtinimo."))
            Draft(id, filename, document)
        }.getOrElse { error ->
            val detail = importMessage(error)
            fail(id, detail)
            throw IllegalStateException(detail, error)
        }
    }

    suspend fun preview(draft: Draft, sheet: Int, mapping: Mapping, accountId: Long): Preview =
        withContext(Dispatchers.Default) {
            val batch = dao.readImport(draft.id) ?: error("Failas nerastas.")
            val account = dao.readAccounts().firstOrNull { it.id == accountId } ?: error("Pasirinkite sąskaitą.")
            review(draft, sheet, mapping, account, batch).also { result ->
                val problem = when {
                    result.repeat -> "Šis darbalapis jau importuotas į pasirinktą sąskaitą."
                    result.rows.isEmpty() -> result.errors.firstOrNull()?.let { "Eilutė ${it.row}: ${it.reason}" }
                        ?: "Nerasta tinkamų operacijų."
                    result.rows.all { it.duplicate == Duplicate.CONFIRMED } -> "Visos operacijos jau importuotos."
                    else -> null
                }
                dao.updateImport(batch.copy(
                    status = if (problem == null) Status.PROCESSING.name else Status.ERROR.name,
                    account = accountId, sheet = draft.statement.sheets[sheet].name,
                    firstDay = result.rows.minOfOrNull { it.parsed.day.toEpochDay() },
                    lastDay = result.rows.maxOfOrNull { it.parsed.day.toEpochDay() },
                    detail = problem ?: "Laukiama importo patvirtinimo."
                ))
            }
        }

    private suspend fun review(draft: Draft, sheet: Int, mapping: Mapping, account: AccountRow, batch: ImportRow): Preview {
        val table = draft.statement.sheets[sheet]
        val parsed = parseSheet(table, mapping, account.currency)
        val current = dao.accountEntries(account.id)
        val references = current.mapNotNull { it.reference }.toMutableSet()
        val fingerprints = current.mapTo(hashSetOf()) { Triple(it.date, it.amount, merchant(it.description)) }
        val rows = parsed.rows.map {
            val duplicate = when {
                it.reference != null && !references.add(it.reference) -> Duplicate.CONFIRMED
                it.reference == null && Triple(it.day.toEpochDay(), it.amount, merchant(it.description)) in fingerprints ->
                    Duplicate.POSSIBLE
                else -> Duplicate.NONE
            }
            Reviewed(it, duplicate)
        }
        val repeat = dao.previouslyImported(account.id, requireNotNull(batch.hash), table.name) > 0
        return Preview(rows, parsed.problems, repeat)
    }

    suspend fun commit(draft: Draft, sheet: Int, mapping: Mapping, accountId: Long, keep: Set<Int>): Int =
        withContext(Dispatchers.IO) {
            val batch = dao.readImport(draft.id) ?: error("Importas nerastas.")
            check(batch.status == Status.PROCESSING.name && original(draft.id).isFile) { "Importas nebegalimas." }
            dao.updateImport(batch.copy(detail = "Saugomos operacijos."))
            safely {
                database.withTransaction {
                    val account = dao.readAccounts().firstOrNull { it.id == accountId } ?: error("Pasirinkite sąskaitą.")
                    val preview = review(draft, sheet, mapping, account, batch)
                    check(!preview.repeat) { "Šis darbalapis jau importuotas į pasirinktą sąskaitą." }
                    val rules = dao.rules().associate { it.merchant to it.category }
                    val records = preview.accepted(keep).map { (parsed) ->
                        val descriptionKey = merchant(parsed.description)
                        val key = merchant(parsed.payee ?: parsed.description)
                        val rule = rules[key] ?: rules[descriptionKey]
                        val automatic = rule ?: categorize(key)
                        EntryRow(batch = draft.id, account = accountId, currency = account.currency,
                            date = parsed.day.toEpochDay(), amount = parsed.amount, description = parsed.description,
                            merchant = key, category = automatic,
                            kind = (if (parsed.amount > 0) Kind.INCOME else Kind.EXPENSE).name,
                            source = if (rule != null) "RULE" else if (automatic == "other") "NONE" else "AUTO",
                            reference = parsed.reference)
                    }
                    val inserted = records.zip(dao.addEntries(records)).filter { it.second != -1L }.map { it.first }
                    check(inserted.isNotEmpty()) { "Nėra naujų tinkamų operacijų." }
                    val detail = buildString {
                        append("Importuota: ${inserted.size}. Pasikartojimai: ${preview.rows.size - inserted.size}. ")
                        append("Netinkamos eilutės: ${preview.errors.size}.")
                        preview.errors.take(20).forEach { append("\n${it.row}: ${it.reason}") }
                    }
                    dao.updateImport(batch.copy(status = Status.READY.name, detail = detail, account = accountId,
                        sheet = draft.statement.sheets[sheet].name, firstDay = inserted.minOf { it.date },
                        lastDay = inserted.maxOf { it.date }))
                    inserted.size
                }
            }.getOrElse { error ->
                val detail = importMessage(error)
                fail(draft.id, detail)
                throw IllegalStateException(detail, error)
            }
        }

    suspend fun deleteImport(id: String) = withContext(Dispatchers.IO) {
        val keepSource = database.withTransaction {
            dao.deleteImportEntries(id)
            dao.deleteImport(id)
            dao.hasArchivedSource(id)
        }
        if (!keepSource) original(id).delete()
    }

    suspend fun cancel(id: String) = withContext(Dispatchers.IO) {
        val status = dao.readImport(id)?.status
        if (status != null && status != Status.READY.name) {
            dao.discardImport(id)
            original(id).delete()
        }
    }

    private suspend fun fail(id: String, detail: String) {
        val row = dao.readImport(id) ?: return
        if (row.status == Status.PROCESSING.name) {
            dao.updateImport(row.copy(status = Status.ERROR.name, detail = detail))
            original(id).delete()
        }
    }

    suspend fun edit(id: Long, description: String, amount: Long, kind: Kind, category: String, remember: Boolean) {
        require(description.trim().length in 1..1_000 && category in categories) { "Patikrinkite aprašymą ir kategoriją." }
        require(amount != 0L && when (kind) {
            Kind.INCOME, Kind.REFUND -> amount > 0
            Kind.EXPENSE -> amount < 0
            Kind.TRANSFER -> true
        }) { "Sumos ženklas neatitinka operacijos tipo." }
        database.withTransaction {
            val row = dao.entry(id) ?: error("Operacija nerasta.")
            val key = row.merchant.ifBlank { merchant(row.description) }
            dao.updateEntry(row.copy(description = description.trim(), merchant = key, amount = amount,
                kind = kind.name, category = category, source = "MANUAL"))
            if (remember) {
                dao.saveRule(RuleRow(key, category))
                dao.applyCategoryRule(key, category, id)
            }
        }
    }

    suspend fun saveSession(): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
            val entries = dao.readEntries().map(EntryRow::domain)
            check(entries.isNotEmpty()) { "Pirmiausia importuokite operacijas." }
            val sources = dao.importsWithStatus(Status.READY.name)
            check(sources.all { original(it.id).isFile }) { "Vienas iš pradinių failų nerastas." }
            val id = dao.addSession(SessionRow(created = System.currentTimeMillis(),
                firstDay = entries.minOf { it.day.toEpochDay() }, lastDay = entries.maxOf { it.day.toEpochDay() },
                count = entries.size))
            saveArchive(dao, id, entries, dao.readAccounts().map(AccountRow::domain), sources)
            id
        }
    }

    suspend fun archive(id: Long) = withContext(Dispatchers.Default) { decodeArchive(dao.parts(id)) }

    suspend fun exportSource(id: String, target: Uri) = withContext(Dispatchers.IO) {
        val valid = UUID.fromString(id).toString()
        val origin = original(valid)
        check(origin.isFile) { "Pradinis failas nerastas." }
        val output = resolver.openOutputStream(target, "wt") ?: error("Nepavyko atidaryti pasirinktos vietos.")
        output.use { stream -> origin.inputStream().use { input -> input.copyTo(stream) } }
    }

    private fun original(id: String) = File(files, "${id}.statement")

    private fun read(uri: Uri): ByteArray {
        val stream = resolver.openInputStream(uri) ?: error("Nepavyko atidaryti failo.")
        return stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= 8 * 1024 * 1024) { "Failas didesnis nei 8 MB." }
                output.write(buffer, 0, count)
            }
            require(output.size() > 0) { "Failas tuščias." }
            output.toByteArray()
        }
    }
}

private fun importMessage(error: Throwable): String = when (error) {
    is java.nio.charset.CharacterCodingException -> "CSV failas turi būti UTF-8 koduotės."
    is IllegalArgumentException, is IllegalStateException -> error.message ?: "Nepavyko importuoti."
    else -> "Nepavyko perskaityti arba išsaugoti failo."
}
