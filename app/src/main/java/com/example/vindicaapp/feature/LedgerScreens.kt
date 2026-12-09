package com.example.vindicaapp.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.vindicaapp.app.LedgerState
import com.example.vindicaapp.app.VindicaModel
import com.example.vindicaapp.data.ImportRow
import com.example.vindicaapp.domain.Entry
import com.example.vindicaapp.domain.Kind
import com.example.vindicaapp.domain.Status
import com.example.vindicaapp.domain.categories
import com.example.vindicaapp.domain.currencyScale
import com.example.vindicaapp.domain.lt
import com.example.vindicaapp.domain.minorUnits
import com.example.vindicaapp.domain.safely
import com.example.vindicaapp.ui.Action
import com.example.vindicaapp.ui.Choice
import com.example.vindicaapp.ui.Heading
import com.example.vindicaapp.ui.LoadingNotice
import com.example.vindicaapp.ui.Note
import com.example.vindicaapp.ui.Panel
import com.example.vindicaapp.ui.PrimaryAction
import com.example.vindicaapp.ui.Screen
import com.example.vindicaapp.ui.StatusMark
import com.example.vindicaapp.ui.TransactionLine
import java.math.BigDecimal
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

fun monthTitle(month: YearMonth): String = month.format(DateTimeFormatter.ofPattern("LLLL yyyy", lt))

@Composable
fun Records(state: LedgerState, navigate: (String) -> Unit) {
    val periods = state.entries.map { YearMonth.from(it.day) }.distinct().sortedDescending()
    Screen {
        item { Heading("Įrašai") }
        item {
            Panel {
                if (!state.loading && periods.isEmpty() && state.imports.isEmpty()) {
                    Note("Pasirinkite CSV arba XLSX banko išrašą.")
                }
                PrimaryAction("Importuoti banko išrašą") { navigate("import") }
            }
        }
        if (state.imports.isNotEmpty()) item { Heading("Banko išrašai") }
        items(state.imports, key = { it.id }) { row ->
            Panel(onClick = { navigate("batch/${row.id}") }) {
                PeriodHeading(row.name, Status.valueOf(row.status))
            }
        }
        if (state.loading) item { LoadingNotice("Įkeliami įrašai…") }
        if (periods.isNotEmpty()) item { Heading("Laikotarpiai") }
        items(periods, key = { it.toString() }) { month ->
            val issue = periodIssue(state.imports, month.atDay(1), month.atEndOfMonth())
            Panel {
                PeriodHeading(monthTitle(month), issue?.status?.let(Status::valueOf) ?: Status.READY)
                if (issue != null) Action("Žiūrėti būseną") { navigate("batch/${issue.id}") }
                Action("Koreguoti") { navigate("period/${month}") }
            }
        }
    }
}

@Composable
fun Batch(row: ImportRow?, entries: List<Entry>, busy: Boolean, pickAgain: () -> Unit,
          edit: (Long) -> Unit, delete: () -> Unit) {
    var confirm by rememberSaveable(row?.id) { mutableStateOf(false) }
    var query by rememberSaveable(row?.id) { mutableStateOf("") }
    if (confirm && row != null) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Ištrinti importą?") },
            text = { Text("Importas ir jo operacijos bus pašalinti. Išsaugotos sesijos išliks.") },
            confirmButton = {
                TextButton(onClick = { confirm = false; delete() }, enabled = !busy) { Text("Ištrinti") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Atšaukti") } }
        )
    }
    Screen {
        if (row == null) {
            item { Note("Įrašas nerastas.") }
        } else {
            val status = Status.valueOf(row.status)
            item {
                Panel {
                    PeriodHeading(row.name, status)
                    Note(row.detail)
                    if (status == Status.ERROR) PrimaryAction("Pasirinkti failą dar kartą", !busy, pickAgain)
                    Action("Ištrinti importą", !busy) { confirm = true }
                }
            }
            if (status == Status.READY) {
                val matches = matchingEntries(entries.filter { it.batch == row.id }, query)
                item { EntrySearch(query, matches.size) { query = it } }
                items(matches, key = { it.id }) { entry -> TransactionLine(entry) { edit(entry.id) } }
            }
        }
    }
}

@Composable
fun Periods(state: LedgerState, annual: Boolean, navigate: (String) -> Unit) {
    val keys = state.entries.map {
        if (annual) Year.from(it.day).toString() else YearMonth.from(it.day).toString()
    }.distinct().sortedDescending()
    Screen {
        item { Heading(if (annual) "Metiniai rezultatai" else "Mėnesinės operacijos") }
        if (state.loading) item { LoadingNotice("Įkeliami laikotarpiai…") }
        else if (keys.isEmpty()) item { Note("Importuokite banko išrašą skiltyje „Įrašai“.") }
        items(keys, key = { it }) { key ->
            val start = if (annual) Year.parse(key).atDay(1) else YearMonth.parse(key).atDay(1)
            val through = if (annual) start.plusYears(1).minusDays(1) else start.plusMonths(1).minusDays(1)
            val issue = periodIssue(state.imports, start, through)
            val status = issue?.status?.let(Status::valueOf) ?: Status.READY
            Panel {
                PeriodHeading(if (annual) key else monthTitle(YearMonth.parse(key)), status)
                if (issue != null) Action("Žiūrėti būseną") { navigate("batch/${issue.id}") }
                Action("Peržiūrėti") { navigate(if (annual) "year/${key}" else "month/${key}") }
            }
        }
    }
}

@Composable
private fun PeriodHeading(title: String, status: Status) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(13.8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) { Heading(title) }
        StatusMark(status)
    }
}

private fun periodIssue(rows: List<ImportRow>, from: LocalDate, through: LocalDate): ImportRow? {
    val related = rows.filter { overlaps(it, from, through) }
    return related.firstOrNull { it.status == Status.ERROR.name }
        ?: related.firstOrNull { it.status == Status.PROCESSING.name }
}

private fun overlaps(row: ImportRow, from: LocalDate, through: LocalDate): Boolean {
    val first = row.firstDay ?: return false
    val last = row.lastDay ?: return false
    return first <= through.toEpochDay() && last >= from.toEpochDay()
}

@Composable
fun Entries(title: String, entries: List<Entry>, edit: ((Long) -> Unit)? = null) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = matchingEntries(entries, query)
    Screen {
        item { Heading(title) }
        if (entries.isEmpty()) item { Note("Šiame laikotarpyje operacijų nėra.") }
        else item { EntrySearch(query, matches.size) { query = it } }
        items(matches, key = { it.id }) { entry ->
            TransactionLine(entry, edit?.let { callback -> { callback(entry.id) } })
        }
    }
}

private fun matchingEntries(entries: List<Entry>, query: String): List<Entry> {
    val term = query.trim()
    if (term.isEmpty()) return entries
    return entries.filter { entry ->
        entry.description.contains(term, ignoreCase = true) ||
            categories[entry.category].orEmpty().contains(term, ignoreCase = true) ||
            entry.day.toString().contains(term)
    }
}

@Composable
private fun EntrySearch(query: String, resultCount: Int, change: (String) -> Unit) {
    Panel {
        Field("Ieškoti operacijų", query, busy = false, change = change)
        if (query.isNotBlank()) {
            Note(if (resultCount == 0) "Atitinkančių operacijų nėra." else "Rasta operacijų: ${resultCount}")
            Action("Išvalyti paiešką") { change("") }
        }
    }
}

@Composable
fun Edit(model: VindicaModel, entry: Entry?, busy: Boolean, done: () -> Unit, dirty: (Boolean) -> Unit) {
    if (entry == null) {
        Screen { item { Note("Operacija nerasta.") } }
        return
    }
    val originalAmount = BigDecimal.valueOf(entry.amount, currencyScale(entry.currency))
        .toPlainString().replace('.', ',')
    var description by rememberSaveable(entry.id) { mutableStateOf(entry.description) }
    var amount by rememberSaveable(entry.id) { mutableStateOf(originalAmount) }
    var kind by rememberSaveable(entry.id) { mutableStateOf(entry.kind.name) }
    var category by rememberSaveable(entry.id) { mutableStateOf(entry.category) }
    var remember by rememberSaveable(entry.id) { mutableStateOf(false) }
    val amountError = amountError(amount, entry.currency, allowZero = false)
    SideEffect {
        dirty(description != entry.description || amount != originalAmount ||
            kind != entry.kind.name || category != entry.category || remember)
    }
    Screen {
        item { Heading("Koreguoti operaciją") }
        item {
            Panel {
                Note(entry.day.toString())
                Field("Aprašymas", description, busy) { description = it }
                Field("Suma (${entry.currency})", amount, busy, KeyboardType.Decimal, amountError) { amount = it }
                Choice("Operacija", Kind.valueOf(kind), Kind.entries, !busy, Kind::title) { kind = it.name }
                Choice("Kategorija", category, categories.keys.toList(), !busy, { categories[it].orEmpty() }) {
                    category = it
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(remember, { remember = it }, enabled = !busy)
                    Text("Taikyti šią kategoriją esamoms ir būsimoms to paties gavėjo operacijoms")
                }
                PrimaryAction("Įrašyti", description.isNotBlank() && amount.isNotBlank() && amountError == null && !busy) {
                    model.edit(entry, description, amount, Kind.valueOf(kind), category, remember, done)
                }
            }
        }
    }
}

@Composable
fun AddAccount(model: VindicaModel, busy: Boolean, done: () -> Unit, dirty: (Boolean) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf("EUR") }
    var opening by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }
    val unit = currency.trim().uppercase(Locale.ROOT)
    val unitValid = unit.length == 3 && safely { currencyScale(unit) }.isSuccess
    val dateError = when {
        date.isBlank() && opening.isNotBlank() -> "Įveskite pradinio likučio datą."
        date.isNotBlank() && safely { LocalDate.parse(date) }.isFailure -> "Įveskite datą formatu YYYY-MM-DD."
        else -> null
    }
    val openingError = when {
        opening.isBlank() && date.isNotBlank() -> "Įveskite pradinį likutį."
        unitValid -> amountError(opening, unit, allowZero = true)
        else -> null
    }
    SideEffect { dirty(name.isNotEmpty() || currency != "EUR" || opening.isNotEmpty() || date.isNotEmpty()) }
    Screen {
        item { Heading("Pridėti sąskaitą") }
        item {
            Panel {
                Field("Pavadinimas", name, busy) { name = it }
                Field("Valiutos kodas", currency, busy,
                    error = if (unitValid) null else "Įveskite valiutos kodą, pvz., EUR.") { currency = it.take(3) }
                Field("Pradinis likutis (nebūtina)", opening, busy, KeyboardType.Decimal, openingError) { opening = it }
                Field("Pradinio likučio data (YYYY-MM-DD)", date, busy, error = dateError) { date = it }
                Note("Likutį nurodykite dienos pradžiai ir importuokite visas operacijas nuo tos datos.")
                PrimaryAction("Įrašyti", !busy && name.isNotBlank() && unitValid && openingError == null && dateError == null) {
                    model.addAccount(name, currency, opening, date, done)
                }
            }
        }
    }
}

@Composable
private fun Field(title: String, value: String, busy: Boolean, keyboard: KeyboardType = KeyboardType.Text,
                  error: String? = null, change: (String) -> Unit) {
    val surface = MaterialTheme.colorScheme.surface
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), label = { Text(title) }, enabled = !busy,
        shape = RoundedCornerShape(16.dp), isError = error != null,
        supportingText = error?.let { { Text(it) } },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = surface,
            unfocusedContainerColor = surface,
            focusedLabelColor = MaterialTheme.colorScheme.onSurface,
            focusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = keyboard))
}

private fun amountError(value: String, currency: String, allowZero: Boolean): String? {
    if (value.isBlank()) return null
    val amount = safely { minorUnits(value, ',' in value, currency) }.getOrNull()
        ?: return "Patikrinkite sumą. Pavyzdys: 12,50."
    return if (amount == 0L && !allowZero) "Operacijos suma turi skirtis nuo nulio." else null
}
