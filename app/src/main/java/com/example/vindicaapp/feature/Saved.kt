package com.example.vindicaapp.feature

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.vindicaapp.app.VindicaModel
import com.example.vindicaapp.data.Archive
import com.example.vindicaapp.data.SessionRow
import com.example.vindicaapp.ui.Action
import com.example.vindicaapp.ui.Heading
import com.example.vindicaapp.ui.Line
import com.example.vindicaapp.ui.LoadingNotice
import com.example.vindicaapp.ui.Note
import com.example.vindicaapp.ui.Panel
import com.example.vindicaapp.ui.PrimaryAction
import com.example.vindicaapp.ui.Screen
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ArchiveIndex(rows: List<SessionRow>, loading: Boolean, open: (Long) -> Unit) {
    Screen {
        item { Heading("Išsaugoti įrašai") }
        if (loading) item { LoadingNotice("Įkeliamos išsaugotos sesijos…") }
        else if (rows.isEmpty()) item { Note("Išsaugokite sesiją pradiniame lange. Ataskaitų kopija bus rodoma čia.") }
        items(rows, key = { it.id }) { row -> Line(savedDate(row), savedPeriod(row)) { open(row.id) } }
    }
}

@Composable
fun ArchiveDetail(model: VindicaModel, row: SessionRow?, data: Archive?, navigate: (String, String) -> Unit) {
    var exporting by rememberSaveable { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) exporting?.let { model.export(it, uri) }
        exporting = null
    }
    Screen {
        item { Heading("Išsaugota sesija") }
        if (row != null) item { Line(savedDate(row), savedPeriod(row)) }
        if (data == null) {
            item { LoadingNotice("Atveriama išsaugota sesija…") }
        } else {
            item { PrimaryAction("Peržiūrėti operacijas") { navigate("savedtransactions", "all") } }
            item { Heading("Mėnesinės operacijos") }
            items(data.monthly.keys.toList(), key = { "m/${it}" }) { month ->
                Line(monthTitle(YearMonth.parse(month)), onClick = { navigate("savedmonth", month) })
            }
            item { Heading("Metiniai rezultatai") }
            items(data.annual.keys.toList(), key = { "y/${it}" }) { year ->
                Line(year, onClick = { navigate("savedyear", year) })
            }
            item { Heading("Pradiniai failai") }
            items(data.sources, key = { it.id }) { source ->
                Panel {
                    Heading(source.name)
                    Note(source.detail)
                    Action("Išsaugoti failo kopiją") {
                        exporting = source.id
                        save.launch(source.name.substringAfterLast('/').substringAfterLast('\\'))
                    }
                }
            }
        }
    }
}

private fun savedDate(row: SessionRow) = Instant.ofEpochMilli(row.created).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm"))

private fun savedPeriod(row: SessionRow) = "${LocalDate.ofEpochDay(row.firstDay)} – ${LocalDate.ofEpochDay(row.lastDay)}" +
    " · Operacijos: ${row.count}"
