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
import com.example.vindicaapp.ui.Action
import com.example.vindicaapp.ui.Choice
import com.example.vindicaapp.ui.Heading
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
            if (status == Status.READY) items(entries.filter { it.batch == row.id }, key = { it.id }) { entry ->
                TransactionLine(entry) { edit(entry.id) }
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
        if (keys.isEmpty() && !state.loading) item { Note("Importuokite banko išrašą skiltyje „Įrašai“.") }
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
    Screen {
        item { Heading(title) }
        if (entries.isEmpty()) item { Note("Šiame laikotarpyje operacijų nėra.") }
        items(entries, key = { it.id }) { entry ->
            TransactionLine(entry, edit?.let { callback -> { callback(entry.id) } })
        }
    }
}

@Composable
fun Edit(model: VindicaModel, entry: Entry?, busy: Boolean, done: () -> Unit) {
    if (entry == null) {
        Screen { item { Note("Operacija nerasta.") } }
        return
    }
    var description by rememberSaveable(entry.id) { mutableStateOf(entry.description) }
    var amount by rememberSaveable(entry.id) {
        mutableStateOf(BigDecimal.valueOf(entry.amount, currencyScale(entry.currency)).toPlainString().replace('.', ','))
    }
    var kind by rememberSaveable(entry.id) { mutableStateOf(entry.kind.name) }
    var category by rememberSaveable(entry.id) { mutableStateOf(entry.category) }
    var remember by rememberSaveable(entry.id) { mutableStateOf(false) }
    Screen {
        item { Heading("Koreguoti operaciją") }
        item {
            Panel {
                Note(entry.day.toString())
                Field("Aprašymas", description, busy) { description = it }
                Field("Suma (${entry.currency})", amount, busy, KeyboardType.Decimal) { amount = it }
                Choice("Operacija", Kind.valueOf(kind), Kind.entries, !busy, Kind::title) { kind = it.name }
                Choice("Kategorija", category, categories.keys.toList(), !busy, { categories[it].orEmpty() }) {
                    category = it
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(remember, { remember = it }, enabled = !busy)
                    Text("Taikyti šią kategoriją esamoms ir būsimoms to paties gavėjo operacijoms")
                }
                PrimaryAction("Įrašyti", description.isNotBlank() && amount.isNotBlank() && !busy) {
                    model.edit(entry, description, amount, Kind.valueOf(kind), category, remember, done)
                }
            }
        }
    }
}

@Composable
fun AddAccount(model: VindicaModel, busy: Boolean, done: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf("EUR") }
    var opening by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }
    Screen {
        item { Heading("Pridėti sąskaitą") }
        item {
            Panel {
                Field("Pavadinimas", name, busy) { name = it }
                Field("Valiutos kodas", currency, busy) { currency = it.take(3) }
                Field("Pradinis likutis (nebūtina)", opening, busy, KeyboardType.Decimal) { opening = it }
                Field("Pradinio likučio data (YYYY-MM-DD)", date, busy) { date = it }
                Note("Likutį nurodykite dienos pradžiai ir importuokite visas operacijas nuo tos datos.")
                PrimaryAction("Įrašyti", !busy && name.isNotBlank()) {
                    model.addAccount(name, currency, opening, date, done)
                }
            }
        }
    }
}

@Composable
private fun Field(title: String, value: String, busy: Boolean, keyboard: KeyboardType = KeyboardType.Text,
                  change: (String) -> Unit) {
    val surface = MaterialTheme.colorScheme.surface
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), label = { Text(title) }, enabled = !busy,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = surface, unfocusedContainerColor = surface),
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = keyboard))
}
