package com.example.vindicaapp.feature

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.vindicaapp.app.ImportState
import com.example.vindicaapp.app.VindicaModel
import com.example.vindicaapp.data.Duplicate
import com.example.vindicaapp.domain.Account
import com.example.vindicaapp.domain.Status
import com.example.vindicaapp.domain.money
import com.example.vindicaapp.ui.Action
import com.example.vindicaapp.ui.Choice
import com.example.vindicaapp.ui.Heading
import com.example.vindicaapp.ui.Note
import com.example.vindicaapp.ui.Line
import com.example.vindicaapp.ui.LoadingNotice
import com.example.vindicaapp.ui.Panel
import com.example.vindicaapp.ui.PrimaryAction
import com.example.vindicaapp.ui.Screen
import com.example.vindicaapp.ui.StatusMark
import kotlinx.coroutines.flow.first

@Composable
fun ImportScreen(model: VindicaModel, accounts: List<Account>, busy: Boolean, add: () -> Unit, done: (String) -> Unit) {
    val state by model.importer.collectAsStateWithLifecycle()
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(model::open) }
    val draft = state.draft
    val account = accounts.firstOrNull { it.id == state.account }
    val preview = state.preview
    val list = rememberLazyListState()
    var jumpToPreview by rememberSaveable { mutableStateOf(false) }
    // The preview follows the screen title and the three import steps.
    val previewIndex = 4
    LaunchedEffect(preview, jumpToPreview) {
        if (preview != null && account != null && jumpToPreview) {
            snapshotFlow { list.layoutInfo.totalItemsCount }.first { it > previewIndex }
            list.animateScrollToItem(previewIndex)
            jumpToPreview = false
        }
    }
    Screen(state = list) {
        item { Heading("Importuoti banko išrašą") }
        item(key = "file") {
            Panel {
                Heading("1. Pasirinkite banko išrašą")
                Note(draft?.filename ?: "Pasirinkite CSV arba XLSX failą. Operacijas galėsite peržiūrėti prieš įrašydami.")
                PrimaryAction(if (draft == null) "Pasirinkti CSV arba XLSX" else "Pasirinkti kitą failą", !busy) {
                    open.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                }
                if (busy) {
                    LoadingNotice("Apdorojamas banko išrašas…")
                }
                state.error?.let { error ->
                    StatusMark(Status.ERROR)
                    Note(error)
                }
            }
        }
        if (draft != null) {
            item(key = "account") {
                Panel {
                    Heading("2. Pasirinkite sąskaitą")
                    if (accounts.isEmpty()) {
                        Note("Dar nėra sąskaitos. Spauskite „Pridėti sąskaitą“ ir nurodykite išrašo valiutą.")
                    } else {
                        if (account == null) Note("Pasirinkite, į kurią sąskaitą įrašyti operacijas.")
                        Choice("Sąskaita", account?.id ?: -1, listOf(-1L) + accounts.map { it.id }, !busy, { id ->
                            accounts.firstOrNull { it.id == id }?.let { "${it.name} (${it.currency})" } ?: "Pasirinkti"
                        }, model::chooseAccount)
                    }
                    Action("Pridėti sąskaitą", !busy, add)
                }
            }
            item(key = "mapping") {
                Panel {
                    Heading("3. Patikrinkite duomenis")
                    if (draft.statement.sheets.size > 1) {
                        Choice("Darbalapis", state.sheet, draft.statement.sheets.indices.toList(), !busy, {
                            draft.statement.sheets[it].name
                        }, model::chooseSheet)
                    }
                    ImportColumns(state, model, busy)
                    if (!state.mapping.valid) Note(mappingHint(state))
                    if (!busy && account != null && state.mapping.valid && preview == null) {
                        Note("Viskas paruošta peržiūrai. Spauskite „Peržiūrėti operacijas“.")
                    }
                    PrimaryAction("Peržiūrėti operacijas", !busy && account != null && state.mapping.valid) {
                        jumpToPreview = true
                        model.preview()
                    }
                }
            }
            if (preview != null && account != null) {
                val count = preview.accepted(state.keep).size
                item(key = "preview") {
                    Panel {
                        Heading("Importo peržiūra")
                        if (preview.repeat || preview.rows.isEmpty() || preview.rows.all { it.duplicate == Duplicate.CONFIRMED }) {
                            StatusMark(Status.ERROR)
                        }
                        Text(
                            "Įrašyti: ${count} · Praleisti pasikartojimai: ${preview.rows.size - count} · Klaidos: ${preview.errors.size}",
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                        if (preview.repeat) Note("Šis failas arba darbalapis jau importuotas į pasirinktą sąskaitą.")
                        if (count == 0 && !preview.repeat && preview.errors.isNotEmpty()) {
                            Note("Nėra tinkamų operacijų. Žemiau rasite klaidas. Pataisę nustatymus dar kartą spauskite „Peržiūrėti operacijas“.")
                        } else if (preview.errors.isNotEmpty()) {
                            Note("Patvirtinus netinkamos eilutės bus praleistos.")
                        }
                        if (!preview.repeat && preview.rows.isNotEmpty() && count == 0) {
                            Note("Naujos operacijos nerastos. Jei panaši eilutė yra atskira operacija, pažymėkite ją žemiau.")
                        }
                        PrimaryAction("Patvirtinti importą", !busy && !preview.repeat && count > 0) { model.commit(done) }
                    }
                }
                items(preview.errors, key = { "error-${it.row}" }) { Line("Eilutė ${it.row}", it.reason) }
                items(preview.rows, key = { "row-${it.parsed.row}" }) { reviewed ->
                    val row = reviewed.parsed
                    val amount = money(row.amount, account.currency)
                    when (reviewed.duplicate) {
                        Duplicate.NONE -> Line(row.description, row.day.toString(), amount)
                        Duplicate.CONFIRMED -> Line(row.description, "${row.day} · Pasikartojanti operacija bus praleista.", amount)
                        Duplicate.POSSIBLE -> Panel {
                            Text(row.description)
                            Note("${row.day} · ${amount}")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(row.row in state.keep, { model.keepRow(row.row, it) }, enabled = !busy)
                                Text("Panaši operacija jau yra. Importuoti ir šią")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun mappingHint(state: ImportState): String {
    val map = state.mapping
    val missing = buildList {
        if (map.date < 0) add("datą")
        if (map.description < 0) add("aprašymą")
        if (map.amount < 0 && (map.debit < 0 || map.credit < 0)) add("sumą arba abu debeto ir kredito stulpelius")
    }
    return if (missing.isEmpty()) "Kiekvienam laukui pasirinkite skirtingą stulpelį."
    else "Dar pasirinkite: ${missing.joinToString(", ")}."
}

@Composable
private fun ImportColumns(state: ImportState, model: VindicaModel, busy: Boolean) {
    val headers = state.draft?.statement?.sheets?.get(state.sheet)?.headers ?: return
    val choices = listOf(-1) + headers.indices
    val map = state.mapping
    fun label(index: Int) = if (index < 0) "Nepasirinktas" else "${index + 1}. ${headers[index].take(48)}"
    var showSettings by rememberSaveable(state.draft.id, state.sheet) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.6.dp)) {
        if (map.valid && !showSettings) {
            val sums = if (map.amount >= 0) label(map.amount) else "${label(map.debit)} / ${label(map.credit)}"
            Note("Data: ${label(map.date)} · Aprašymas: ${label(map.description)} · Suma: ${sums}")
            Note(if (map.comma) "Dešimtainis skirtukas: kablelis (12,50)." else "Dešimtainis skirtukas: taškas (12.50).")
            Action("Keisti importo nustatymus", !busy) { showSettings = true }
            return@Column
        }
        if (map.valid) Action("Suskleisti nustatymus", !busy) { showSettings = false }
        Choice("Data", map.date, choices, !busy, ::label) { model.configure(map.copy(date = it)) }
        Choice("Aprašymas", map.description, choices, !busy, ::label) { model.configure(map.copy(description = it)) }
        Choice("Suma su ženklu", map.amount, choices, !busy, ::label) { model.configure(map.copy(amount = it)) }
        if (map.amount < 0) {
            Choice("Debetas", map.debit, choices, !busy, ::label) { model.configure(map.copy(debit = it)) }
            Choice("Kreditas", map.credit, choices, !busy, ::label) { model.configure(map.copy(credit = it)) }
        }
        Choice("Gavėjas (nebūtina)", map.payee, choices, !busy, ::label) { model.configure(map.copy(payee = it)) }
        Choice("Operacijos ID (nebūtina)", map.reference, choices, !busy, ::label) { model.configure(map.copy(reference = it)) }
        Choice("Valiuta (nebūtina)", map.currency, choices, !busy, ::label) { model.configure(map.copy(currency = it)) }
        Choice("Datos tvarka", map.dayFirst, listOf(true, false), !busy, {
            if (it) "Diena / mėnuo / metai" else "Mėnuo / diena / metai"
        }) { model.configure(map.copy(dayFirst = it)) }
        Choice("Dešimtainis skirtukas", map.comma, listOf(true, false), !busy, { if (it) "Kablelis" else "Taškas" }) {
            model.configure(map.copy(comma = it))
        }
    }
}
