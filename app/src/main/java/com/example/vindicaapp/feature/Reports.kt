package com.example.vindicaapp.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.vindicaapp.app.LedgerState
import com.example.vindicaapp.domain.Entry
import com.example.vindicaapp.domain.Kind
import com.example.vindicaapp.domain.Report
import com.example.vindicaapp.domain.categories
import com.example.vindicaapp.domain.lt
import com.example.vindicaapp.domain.money
import com.example.vindicaapp.domain.report
import com.example.vindicaapp.ui.Action
import com.example.vindicaapp.ui.Heading
import com.example.vindicaapp.ui.Line
import com.example.vindicaapp.ui.LoadingNotice
import com.example.vindicaapp.ui.Note
import com.example.vindicaapp.ui.Panel
import com.example.vindicaapp.ui.PrimaryAction
import com.example.vindicaapp.ui.Screen
import com.example.vindicaapp.ui.TransactionLine
import com.example.vindicaapp.ui.theme.amountLarge
import com.example.vindicaapp.ui.theme.amountMedium
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun liveReport(state: LedgerState, from: LocalDate, through: LocalDate): List<Report>? {
    val result by produceState<List<Report>?>(null, state.entries, state.accounts, from to through) {
        value = null
        value = withContext(Dispatchers.Default) { report(state.entries, state.accounts, from, through) }
    }
    return result.takeUnless { state.loading }
}

@Composable
fun Monthly(title: String, data: List<Report>?, detail: (String, String) -> Unit) {
    Screen {
        item { Heading(title) }
        if (data == null) item { LoadingNotice("Skaičiuojama ataskaita…") }
        if (data?.isEmpty() == true) item { Note("Šiame laikotarpyje operacijų nėra.") }
        items(data.orEmpty(), key = { it.currency }) { row ->
            Column(verticalArrangement = Arrangement.spacedBy(13.8.dp)) {
                Panel {
                    Note("Grynasis mėnesio pinigų srautas")
                    Text(money(row.total.net, row.currency), style = MaterialTheme.typography.amountLarge)
                    row.balances.forEach { balance ->
                        Note("Likutis · ${balance.account} · ${money(balance.amount, row.currency)}")
                    }
                }
                Line("Išlaidos", "Detaliau", money(row.total.expenses, row.currency)) {
                    detail("expenses", row.currency)
                }
                Line("Pajamos", "Detaliau", money(row.total.income, row.currency)) {
                    detail("income", row.currency)
                }
            }
        }
    }
}

@Composable
fun YearMenu(year: String, open: (String) -> Unit) {
    Screen {
        item { Heading(year) }
        item {
            Panel {
                PrimaryAction("Vizualizacija") { open("chart") }
                Action("Didžiausios išlaidos") { open("spending") }
                Action("Rekomendacijos") { open("recommendations") }
            }
        }
    }
}

@Composable
fun Annual(year: String, view: String, data: List<Report>?, entries: List<Entry>) {
    var selection by rememberSaveable { mutableStateOf<String?>(null) }
    val title = when (view) {
        "chart" -> "Vizualizacija"
        "spending" -> "Didžiausios išlaidos"
        else -> "Rekomendacijos"
    }
    Screen {
        item { Heading("${title} · ${year}") }
        if (data == null) item { LoadingNotice("Skaičiuojama ataskaita…") }
        if (data?.isEmpty() == true) item { Note("Šiame laikotarpyje operacijų nėra.") }
        if (view == "recommendations" && data?.all { it.recommendations.isEmpty() } == true) {
            item { Note("Rekomendacijoms reikia bent dviejų mėnesių operacijų.") }
        }
        for (row in data.orEmpty()) {
            val label = row.currency
            item(key = "overview-${label}") {
                Column(verticalArrangement = Arrangement.spacedBy(13.8.dp)) {
                    if (view == "chart") {
                        Panel {
                            Note("Grynasis metinis pinigų srautas")
                            Text(money(row.total.net, label), style = MaterialTheme.typography.amountLarge)
                        }
                        if (row.spending.isNotEmpty()) {
                            Panel {
                                Heading("Išlaidos pagal kategorijas")
                                Note("Pasirinkite kategoriją, kad po diagramomis matytumėte jos operacijas.")
                                CategoryMap(row, selection) { selection = it }
                            }
                        }
                        Panel {
                            Heading("Mėnesio išlaidos")
                            Note("Pasirinkite mėnesį, kad po diagrama matytumėte jo operacijas.")
                            MonthBars(row, selection) { selection = it }
                        }
                    } else {
                        Heading(label)
                        if (view == "recommendations") {
                            if (row.recommendations.isNotEmpty() && row.spending.firstOrNull()?.category == "other") {
                                Note("„Be kategorijos“ žymi operacijas, kurioms dar nepriskirta kategorija. Kategoriją galite parinkti atvėrę operaciją skiltyje „Įrašai“.")
                            }
                            row.recommendations.forEach { Line(it) }
                        }
                        if (view == "spending" && row.spending.isEmpty()) Note("Išlaidų nėra.")
                    }
                }
            }
            if (view == "spending") {
                items(row.spending, key = { "${label}/${it.category}" }) { category ->
                    Line(categories[category.category].orEmpty(), trailing = money(category.amount, label)) {
                        selection = "${label}/category/${category.category}"
                    }
                }
            }
            val key = selection?.split('/')?.takeIf { it.first() == label }
            if (key != null && view != "recommendations") {
                val value = key[2]
                val isMonth = key[1] == "month"
                val matches = entries.filter {
                    it.currency == label && (it.kind == Kind.EXPENSE || it.kind == Kind.REFUND) &&
                        if (isMonth) it.day.monthValue.toString() == value else it.category == value
                }
                item(key = "details-${label}") {
                    Heading(if (isMonth) monthName(value.toInt()) else categories[value].orEmpty())
                    if (matches.isEmpty()) Note("Išlaidų nėra.")
                }
                items(matches, key = { "transaction-${it.id}" }) { TransactionLine(it) }
            }
        }
    }
}

private val categoryColors = mapOf(
    "other" to Color(0xFFD8D8CF),
    "food" to Color(0xFFF2C6AE),
    "transport" to Color(0xFFBFD9EF),
    "home" to Color(0xFFE6D1F1),
    "health" to Color(0xFFC3E4D1),
    "leisure" to Color(0xFFF4DEA6),
    "shopping" to Color(0xFFF0C3D7),
    "salary" to Color(0xFFC3E4E6)
)

@Composable
private fun CategoryMap(row: Report, selected: String?, select: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val nodes = row.spending
    val rowHeight = 68.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val labelStart = maxWidth * 0.30f
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(24.dp.toPx(), size.height / 2)
            nodes.forEachIndexed { index, spending ->
                drawLine(
                    categoryColors[spending.category] ?: categoryColors.getValue("other"),
                    center,
                    Offset(labelStart.toPx() + 14.dp.toPx(), (index + 0.5f) * rowHeight.toPx()),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }
        Box(
            Modifier.align(Alignment.CenterStart).size(48.dp)
                .background(scheme.surface, CircleShape).border(1.dp, scheme.outline, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(row.currency, style = MaterialTheme.typography.labelSmall)
        }
        Column(Modifier.fillMaxWidth().padding(start = labelStart)) {
            nodes.forEach { spending ->
                val key = "${row.currency}/category/${spending.category}"
                val active = key == selected
                val color = categoryColors[spending.category] ?: categoryColors.getValue("other")
                Row(
                    Modifier.fillMaxWidth().heightIn(min = rowHeight)
                        .selectable(active, role = Role.Button, onClick = { select(key) }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.5.dp)
                ) {
                    Box(
                        Modifier.size(28.dp).background(color, CircleShape)
                            .border(if (active) 3.dp else 1.dp, scheme.outline, CircleShape)
                    )
                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                        Text(categories[spending.category] ?: categories.getValue("other"))
                        Text(money(spending.amount, row.currency), style = MaterialTheme.typography.amountMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthBars(row: Report, selected: String?, select: (String) -> Unit) {
    val max = row.months.values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val scheme = MaterialTheme.colorScheme
    val gap = 4.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = ((maxWidth + gap) / (48.dp + gap)).toInt().coerceIn(1, 6)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (group in (1..12).chunked(columns)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (month in group) {
                        val key = "${row.currency}/month/${month}"
                        val amount = row.months[month] ?: 0L
                        val label = "${monthName(month)} · ${money(amount, row.currency)}"
                        val active = key == selected
                        val foreground = if (active) scheme.onPrimaryContainer else scheme.onSurface
                        Column(
                            Modifier.weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) scheme.primaryContainer else scheme.surface)
                                .semantics { contentDescription = label }
                                .selectable(active, role = Role.Button, onClick = { select(key) })
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(Modifier.height(55.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                                val fraction = (amount.toFloat() / max).coerceIn(0f, 1f)
                                val barColor = if (active) foreground else scheme.primary
                                val outline = if (active) foreground else scheme.onSurfaceVariant
                                Box(
                                    Modifier.fillMaxWidth(0.65f).height((2 + 53 * fraction).dp)
                                        .background(barColor)
                                        .border(1.dp, outline)
                                )
                            }
                            Text(month.toString(), color = foreground, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    repeat(columns - group.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
    val month = selected?.split('/')?.takeIf { it.first() == row.currency && it[1] == "month" }?.get(2)?.toInt()
    if (month != null) Note("${monthName(month)} · ${money(row.months[month] ?: 0L, row.currency)}")
}

private fun monthName(number: Int) = Month.of(number).getDisplayName(TextStyle.FULL_STANDALONE, lt)
