package com.example.vindicaapp.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.vindicaapp.R
import com.example.vindicaapp.domain.Entry
import com.example.vindicaapp.domain.Kind
import com.example.vindicaapp.feature.AddAccount
import com.example.vindicaapp.feature.Annual
import com.example.vindicaapp.feature.ArchiveDetail
import com.example.vindicaapp.feature.ArchiveIndex
import com.example.vindicaapp.feature.Batch
import com.example.vindicaapp.feature.Edit
import com.example.vindicaapp.feature.Entries
import com.example.vindicaapp.feature.ImportScreen
import com.example.vindicaapp.feature.Monthly
import com.example.vindicaapp.feature.Periods
import com.example.vindicaapp.feature.Records
import com.example.vindicaapp.feature.YearMenu
import com.example.vindicaapp.feature.liveReport
import com.example.vindicaapp.feature.monthTitle
import com.example.vindicaapp.ui.Action
import com.example.vindicaapp.ui.Choice
import com.example.vindicaapp.ui.Heading
import com.example.vindicaapp.ui.Line
import com.example.vindicaapp.ui.LoadingNotice
import com.example.vindicaapp.ui.Note
import com.example.vindicaapp.ui.Panel
import com.example.vindicaapp.ui.PrimaryAction
import com.example.vindicaapp.ui.Screen
import com.example.vindicaapp.ui.cardFog
import com.example.vindicaapp.ui.theme.VindicaAPPTheme
import com.example.vindicaapp.ui.theme.wordmark
import java.time.Year
import java.time.YearMonth

@Composable
fun VindicaApp(model: VindicaModel, onDarkThemeChanged: (Boolean) -> Unit) {
    val ledger by model.ledger.collectAsStateWithLifecycle()
    val theme by model.theme.collectAsStateWithLifecycle()
    val busy by model.busy.collectAsStateWithLifecycle()
    val message by model.message.collectAsStateWithLifecycle()
    val archive by model.archive.collectAsStateWithLifecycle()
    val archiveError by model.archiveError.collectAsStateWithLifecycle()
    val importer by model.importer.collectAsStateWithLifecycle()
    var stack by rememberSaveable { mutableStateOf(arrayListOf("home")) }
    var cancelImport by rememberSaveable { mutableStateOf(false) }
    val screenState = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }
    val route = stack.last()
    var formDirty by remember(route) { mutableStateOf(false) }
    var discardForm by rememberSaveable(route) { mutableStateOf(false) }
    val parts = route.split('/')
    val target = parts.first()
    val key = parts.getOrElse(1) { "" }
    val period = parts.getOrElse(2) { "" }
    val sessionId = key.toLongOrNull()?.takeIf { target.startsWith("saved") }
    val snapshot = archive?.takeIf { it.first == sessionId }?.second

    fun push(next: String) {
        if (next != stack.last()) stack = ArrayList(stack + next)
    }
    fun pop() {
        if (stack.size > 1) {
            screenState.removeState(stack.last())
            stack = ArrayList(stack.dropLast(1))
        }
    }
    fun back() {
        if (busy) return
        when {
            target == "import" && importer.draft != null -> cancelImport = true
            formDirty -> discardForm = true
            else -> pop()
        }
    }
    fun edit(id: Long) = push("entry/${id}")

    BackHandler(stack.size > 1, ::back)
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            model.clearMessage()
        }
    }
    LaunchedEffect(sessionId) { sessionId?.let(model::loadArchive) }

    val dark = when (theme) {
        Theme.SYSTEM -> isSystemInDarkTheme()
        Theme.LIGHT -> false
        Theme.DARK -> true
    }
    LaunchedEffect(dark) { onDarkThemeChanged(dark) }
    VindicaAPPTheme(darkTheme = dark) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing, snackbarHost = { SnackbarHost(snackbar) }) { insets ->
            Column(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("VINDICA", style = MaterialTheme.typography.wordmark)
                    if (stack.size > 1) TextButton(
                        onClick = ::back,
                        enabled = !busy,
                        colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)
                    ) { Text(stringResource(R.string.back)) }
                    else TextButton(
                        onClick = { push("settings") },
                        colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)
                    ) { Text(stringResource(R.string.settings)) }
                }
                HorizontalDivider()
                screenState.SaveableStateProvider(route) {
                    if (sessionId != null && archiveError == sessionId) {
                        Screen {
                            item {
                                Panel {
                                    Heading("Nepavyko atverti sesijos")
                                    Note("Bandykite dar kartą arba grįžkite į išsaugotų įrašų sąrašą.")
                                    PrimaryAction("Bandyti dar kartą") { model.loadArchive(sessionId) }
                                }
                            }
                        }
                    } else if (sessionId != null && snapshot == null && target != "saved") {
                        Screen { item { LoadingNotice("Atveriama išsaugota sesija…") } }
                    } else when (target) {
                        "home" -> Home(ledger, busy, ::push) {
                            model.save { push("saved/${it}") }
                        }
                        "records" -> Records(ledger, ::push)
                        "import" -> ImportScreen(model, ledger.accounts, busy, { push("account") }) {
                            pop()
                            push("batch/${it}")
                        }
                        "account" -> AddAccount(model, busy, ::pop) { formDirty = it }
                        "batch" -> Batch(
                            ledger.imports.firstOrNull { it.id == key }, ledger.entries, busy,
                            pickAgain = { push("import") }, edit = ::edit,
                            delete = { model.deleteImport(key, ::pop) }
                        )
                        "period" -> {
                            val month = YearMonth.parse(key)
                            Entries(monthTitle(month), ledger.entries.filter { YearMonth.from(it.day) == month }, ::edit)
                        }
                        "entry" -> Edit(model, ledger.entries.firstOrNull { it.id == key.toLongOrNull() }, busy, ::pop) {
                            formDirty = it
                        }
                        "months" -> Periods(ledger, false, ::push)
                        "years" -> Periods(ledger, true, ::push)
                        "month" -> {
                            val month = YearMonth.parse(key)
                            AccountFilter(ledger) { selected, filtered ->
                                Monthly(monthTitle(month), liveReport(filtered, month.atDay(1), month.atEndOfMonth())) { kind, currency ->
                                    push("details/${month}/${kind}/${currency}/${selected}")
                                }
                            }
                        }
                        "details" -> {
                            val accountId = parts.getOrNull(4)?.toLongOrNull() ?: 0L
                            MonthEntries(ledger.entries.filter { accountId == 0L || it.account == accountId },
                                key, period, parts[3], ::edit)
                        }
                        "year" -> YearMenu(key) { push("annual/${key}/${it}") }
                        "annual" -> {
                            val year = Year.parse(key)
                            AccountFilter(ledger) { _, filtered ->
                                Annual(key, period, liveReport(filtered, year.atDay(1), year.atMonth(12).atEndOfMonth()),
                                    filtered.entries.filter { it.day.year == year.value })
                            }
                        }
                        "archive" -> ArchiveIndex(ledger.sessions, ledger.loading) { push("saved/${it}") }
                        "saved" -> ArchiveDetail(model, ledger.sessions.firstOrNull { it.id == sessionId }, snapshot) { section, date ->
                            push("${section}/${key}/${date}")
                        }
                        "savedtransactions" -> Entries("Išsaugotos operacijos", snapshot?.entries.orEmpty())
                        "savedmonth" -> Monthly(monthTitle(YearMonth.parse(period)), snapshot?.monthly?.get(period)) { kind, currency ->
                            push("saveddetails/${key}/${period}/${kind}/${currency}")
                        }
                        "saveddetails" -> MonthEntries(snapshot?.entries.orEmpty(), period, parts[3], parts[4])
                        "savedyear" -> YearMenu(period) { push("savedannual/${key}/${period}/${it}") }
                        "savedannual" -> Annual(period, parts[3], snapshot?.annual?.get(period),
                            snapshot?.entries.orEmpty().filter { it.day.year.toString() == period })
                        "settings" -> Screen {
                            item { Heading(stringResource(R.string.settings)) }
                            item {
                                Panel {
                                    Choice("Tema", theme, Theme.entries, !busy, Theme::title, model::setTheme)
                                    Action("Sąskaitos") { push("accounts") }
                                    Action("Naudojimo pagalba") { push("help") }
                                }
                            }
                        }
                        "help" -> Help()
                        "accounts" -> Screen {
                            item { Heading("Sąskaitos") }
                            items(ledger.accounts, key = { it.id }) { Line(it.name, it.currency) }
                            item { PrimaryAction("Pridėti sąskaitą") { push("account") } }
                        }
                    }
                }
            }
        }
        if (discardForm) {
            Confirm("Atmesti pakeitimus?", "Neįrašyti pakeitimai bus prarasti.", "Atmesti", "Tęsti redagavimą",
                dismiss = { discardForm = false }, accept = { discardForm = false; pop() })
        }
        if (cancelImport) {
            Confirm("Atšaukti importą?", "Nepatvirtintos operacijos nebus išsaugotos.", "Atšaukti importą", "Tęsti",
                dismiss = { cancelImport = false }, accept = { cancelImport = false; model.cancel(::pop) })
        }
    }
}

@Composable
private fun AccountFilter(ledger: LedgerState, content: @Composable (Long, LedgerState) -> Unit) {
    var selected by rememberSaveable { mutableStateOf(0L) }
    val filtered = remember(ledger, selected) {
        if (selected == 0L) ledger else ledger.copy(
            accounts = ledger.accounts.filter { it.id == selected },
            entries = ledger.entries.filter { it.account == selected }
        )
    }
    Column(Modifier.fillMaxSize()) {
        if (ledger.accounts.size > 1) {
            Box(Modifier.padding(horizontal = 24.dp, vertical = 6.dp)) {
                Choice("Sąskaita", selected, listOf(0L) + ledger.accounts.map { it.id }, label = { id ->
                    ledger.accounts.firstOrNull { it.id == id }?.name ?: "Visos sąskaitos"
                }) { selected = it }
            }
        }
        Box(Modifier.weight(1f)) { content(selected, filtered) }
    }
}

@Composable
private fun MonthEntries(entries: List<Entry>, period: String, kind: String, currency: String,
                         edit: ((Long) -> Unit)? = null) {
    val month = YearMonth.parse(period)
    val income = kind == "income"
    val rows = entries.filter {
        it.currency == currency && YearMonth.from(it.day) == month &&
            (if (income) it.kind == Kind.INCOME else it.kind == Kind.EXPENSE || it.kind == Kind.REFUND)
    }
    Entries("${if (income) "Pajamos" else "Išlaidos"} · ${monthTitle(month)} · ${currency}", rows, edit)
}

@Composable
private fun Home(ledger: LedgerState, busy: Boolean, navigate: (String) -> Unit, save: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    Screen {
        item {
            Column(
                Modifier.fillMaxWidth()
                    .padding(top = 4.8.dp)
                    .cardFog(MaterialTheme.colorScheme.primary, 26.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(26.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(11.5.dp)
            ) {
                Note("Finansų apžvalga")
                if (ledger.loading) {
                    LoadingNotice("Įkeliami įrašai…")
                } else {
                    Text("Operacijos · ${ledger.entries.size}", style = MaterialTheme.typography.headlineSmall)
                }
                PrimaryAction("Importuoti banko išrašą", !busy) { navigate("import") }
            }
        }
        item {
            Column(
                modifier = Modifier.padding(top = 42.6.dp, bottom = 25.dp),
                verticalArrangement = Arrangement.spacedBy(31.4.dp)
            ) {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(19.044.dp)) {
                    HomeTile(stringResource(R.string.records), "Banko išrašai", Modifier.weight(1f)) { navigate("records") }
                    HomeTile(stringResource(R.string.monthly), "Pajamos ir išlaidos", Modifier.weight(1f)) { navigate("months") }
                }
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(19.044.dp)) {
                    HomeTile(stringResource(R.string.annual), "Diagramos ir įžvalgos", Modifier.weight(1f)) { navigate("years") }
                    HomeTile(stringResource(R.string.archive), "Sesijų kopijos", Modifier.weight(1f)) { navigate("archive") }
                }
            }
        }
        item {
            Column(Modifier.padding(top = 11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!ledger.loading && ledger.entries.isEmpty()) {
                    Note("Sesiją galėsite išsaugoti, kai importuosite operacijas.")
                }
                PrimaryAction(stringResource(R.string.save_session), ledger.entries.isNotEmpty() && !busy) {
                    confirm = true
                }
            }
        }
    }
    if (confirm) {
        Confirm("Saugoti sesijos rezultatus", "Bus išsaugotos importuotos operacijos, pradiniai failai ir dabartinės ataskaitos.",
            "Išsaugoti", "Atšaukti", dismiss = { confirm = false }, accept = { confirm = false; save() })
    }
}

@Composable
private fun HomeTile(title: String, detail: String, modifier: Modifier, open: () -> Unit) {
    Surface(
        onClick = open,
        modifier = modifier.heightIn(min = 112.dp).fillMaxHeight().cardFog(MaterialTheme.colorScheme.primary, 22.dp),
        shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.9.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Note(detail)
        }
    }
}

@Composable
private fun Help() {
    Screen {
        item { Heading("Naudojimo pagalba") }
        item {
            Panel {
                Heading("Banko išrašai")
                Note("Pasirinkite CSV arba XLSX failą. Pasirinkę sąskaitą patikrinkite stulpelius ir peržiūrėkite operacijas prieš patvirtindami importą.")
                Heading("Ataskaitos")
                Note("Mėnesio ataskaitoje atverkite pajamas ar išlaidas. Metinėje vizualizacijoje pasirinkite kategoriją arba mėnesį, kad pamatytumėte operacijas.")
                Heading("Išsaugotos sesijos")
                Note("Išsaugota sesija yra eksportuojamų išrašų ir tuo metu sugeneruotų ataskaitų kopija. Vėlesni operacijų pakeitimai jos neatnaujina.")
            }
        }
    }
}

@Composable
private fun Confirm(title: String, detail: String, yes: String, no: String, dismiss: () -> Unit, accept: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = { Text(detail) },
        confirmButton = { TextButton(onClick = accept) { Text(yes) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(no) } })
}
