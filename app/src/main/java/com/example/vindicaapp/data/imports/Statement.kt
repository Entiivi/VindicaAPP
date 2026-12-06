package com.example.vindicaapp.data.imports

import com.example.vindicaapp.domain.minorUnits
import com.example.vindicaapp.domain.safely
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

internal const val ROW_LIMIT = 25_001
internal const val COLUMN_LIMIT = 100
internal const val CELL_LIMIT = 8_192

data class Cell(val text: String, val numeric: Boolean = false, val formula: Boolean = false)
data class Row(val number: Int, val cells: List<Cell>)
data class Sheet(val name: String, val rows: List<Row>, val date1904: Boolean? = null) {
    val headers get() = rows.first().cells.map(Cell::text)
}
data class Statement(val format: String, val sheets: List<Sheet>)
data class Mapping(
    val date: Int = -1, val description: Int = -1, val amount: Int = -1, val debit: Int = -1,
    val credit: Int = -1, val reference: Int = -1, val currency: Int = -1, val comma: Boolean = true,
    val dayFirst: Boolean = true, val payee: Int = -1
) {
    val valid: Boolean get() {
        val required = listOf(date, description) + if (amount >= 0) listOf(amount) else listOf(debit, credit)
        val all = required + listOf(reference, currency).filter { it >= 0 }
        return required.all { it >= 0 } && all.toSet().size == all.size
    }
}
data class Parsed(val row: Int, val day: LocalDate, val description: String, val amount: Long,
                  val reference: String?, val payee: String? = null)
data class InvalidRow(val row: Int, val reason: String)
data class ParsedSheet(val rows: List<Parsed>, val problems: List<InvalidRow>)

fun guess(headers: List<String>): Mapping {
    fun normalize(header: String) = header.trim().lowercase(Locale.ROOT).replace(Regex("[\\s_-]+"), "")
    val names = headers.map(::normalize)
    fun index(vararg aliases: String): Int =
        aliases.firstNotNullOfOrNull { names.indexOf(normalize(it)).takeIf { index -> index >= 0 } } ?: -1
    return Mapping(
        date = index("data", "operacijos data", "įvykdymo data", "booking date", "transaction date", "date"),
        description = index("aprašymas", "mokėjimo paskirtis", "paskirtis", "gavėjas", "description", "payee", "merchant"),
        amount = index("suma", "amount", "transaction amount"),
        debit = index("debetas", "išlaidos", "debit", "withdrawal"),
        credit = index("kreditas", "pajamos", "credit", "deposit"),
        reference = index("operacijos id", "transaction id", "reference"),
        currency = index("valiuta", "currency"),
        payee = index("gavėjas", "prekybininkas", "merchant", "payee")
    )
}

fun guess(sheet: Sheet): Mapping {
    val mapping = guess(sheet.headers)
    val columns = if (mapping.amount >= 0) listOf(mapping.amount) else listOf(mapping.debit, mapping.credit)
    val separators = sheet.rows.asSequence().drop(1).take(100).flatMap { row ->
        columns.asSequence().mapNotNull { row.cells.getOrNull(it) }
    }.filterNot { it.numeric || it.formula }.mapNotNull { cell ->
        val value = cell.text.trim()
        val separator = value.lastIndexOfAny(charArrayOf('.', ','))
        if (separator >= 0 && value.length - separator in 2..3 &&
            value.substring(separator + 1).all { it in '0'..'9' }
        ) value[separator] else null
    }.toSet()
    return if (separators.size == 1) mapping.copy(comma = separators.single() == ',') else mapping
}

fun parseSheet(sheet: Sheet, mapping: Mapping, unit: String): ParsedSheet {
    require(mapping.valid) { "Patikrinkite stulpelių pasirinkimą." }
    val rows = mutableListOf<Parsed>()
    val problems = mutableListOf<InvalidRow>()
    for (row in sheet.rows.drop(1)) {
        fun cell(index: Int): Cell {
            val value = row.cells.getOrNull(index) ?: Cell("")
            require(!value.formula) { "Formulių laukelius pakeiskite reikšmėmis." }
            return value.copy(text = value.text.trim())
        }
        fun amount(index: Int): Long {
            val value = cell(index)
            if (value.text.isBlank()) return 0
            return safely { minorUnits(value.text, mapping.comma, unit, value.numeric) }.getOrElse { error ->
                if (error is ArithmeticException) throw error
                val example = if (mapping.comma) "-12,50" else "-12.50"
                throw IllegalArgumentException("Neteisinga suma. Tikimasi formato „${example}“. Patikrinkite dešimtainį skirtuką.")
            }
        }
        safely {
            val day = parseDate(cell(mapping.date), sheet.date1904, mapping.dayFirst)
            val description = cell(mapping.description).text
            require(description.isNotBlank() && description.length <= 1_000) { "Neteisingas operacijos aprašymas." }
            if (mapping.currency >= 0) require(cell(mapping.currency).text.equals(unit, true)) {
                "Eilutės valiuta nesutampa su sąskaitos valiuta."
            }
            val value = if (mapping.amount >= 0) amount(mapping.amount) else {
                val debit = amount(mapping.debit)
                val credit = amount(mapping.credit)
                require(credit >= 0 && (debit == 0L || credit == 0L)) { "Patikrinkite debetą ir kreditą." }
                credit - kotlin.math.abs(debit)
            }
            require(value != 0L) { "Suma turi skirtis nuo nulio." }
            val reference = cell(mapping.reference).text.ifBlank { null }
            require(reference == null || reference.length <= 250) { "Operacijos ID per ilgas." }
            val payee = cell(mapping.payee).text.takeIf { it.isNotBlank() && it.length <= 1_000 }
            Parsed(row.number, day, description, value, reference, payee)
        }.onSuccess { rows += it }.onFailure {
            val reason = when (it) {
                is ArithmeticException -> "Per didelė suma arba per daug skaitmenų po kablelio."
                is IllegalArgumentException -> it.message ?: "Netinkama eilutė."
                else -> "Netinkama eilutė."
            }
            problems += InvalidRow(row.number, reason)
        }
    }
    return ParsedSheet(rows, problems)
}

private fun parseDate(cell: Cell, date1904: Boolean?, dayFirst: Boolean): LocalDate {
    val input = cell.text
    val day = safely {
        if (cell.numeric && date1904 != null) {
            val serial = input.toBigDecimal().toLong()
            require(serial in 0..110_000 && (date1904 || serial != 60L))
            if (date1904) LocalDate.of(1904, 1, 1).plusDays(serial) else {
                LocalDate.of(1899, 12, 31).plusDays(if (serial > 60) serial - 1 else serial)
            }
        } else {
            val text = input.replace('.', '/').replace('-', '/')
            val pattern = when {
                text.substringBefore('/').length == 4 -> "uuuu/M/d"
                dayFirst -> "d/M/uuuu"
                else -> "M/d/uuuu"
            }
            LocalDate.parse(text, DateTimeFormatter.ofPattern(pattern).withResolverStyle(ResolverStyle.STRICT))
        }
    }.getOrNull()
    require(day != null && day.year in 1900..2200) { "Neteisinga operacijos data." }
    return day
}

fun readCsv(bytes: ByteArray): Statement {
    val source = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
    require('\u0000' !in source) { "Pasirinkite UTF-8 CSV failą." }
    val delimiter = csvDelimiter(source)
    val rows = mutableListOf<Row>()
    val cells = mutableListOf<Cell>()
    val value = StringBuilder()
    var quoted = false
    var closed = false
    var index = 0
    var number = 1
    fun finishCell() {
        require(cells.size < COLUMN_LIMIT) { "CSV faile per daug stulpelių." }
        cells += Cell(value.toString())
        value.clear()
        closed = false
    }
    fun finishRow() {
        finishCell()
        require(number <= ROW_LIMIT) { "CSV faile per daug eilučių." }
        if (cells.any { it.text.isNotBlank() }) rows += Row(number, cells.toList())
        cells.clear()
        number++
    }
    while (index < source.length) {
        val char = source[index++]
        when {
            quoted -> when {
                char != '"' -> value.append(char)
                source.getOrNull(index) == '"' -> { value.append('"'); index++ }
                else -> { quoted = false; closed = true }
            }
            char == delimiter -> finishCell()
            char == '\r' || char == '\n' -> {
                if (char == '\r' && source.getOrNull(index) == '\n') index++
                finishRow()
            }
            char == '"' && value.isEmpty() && !closed -> quoted = true
            closed && char.isWhitespace() -> Unit
            closed || char == '"' -> throw IllegalArgumentException("Patikrinkite CSV įrašo ${number} kabutes.")
            else -> value.append(char)
        }
        require(value.length <= CELL_LIMIT) { "CSV laukelis per ilgas." }
    }
    require(!quoted) { "CSV įraše ${number} neužvertos kabutės." }
    if (cells.isNotEmpty() || value.isNotEmpty() || closed) finishRow()
    require(rows.size >= 2 && rows.first().cells.size >= 3) { "CSV faile reikia antraštės ir duomenų eilučių." }
    return Statement("CSV", listOf(Sheet("CSV", rows)))
}

private fun csvDelimiter(source: String): Char {
    val counts = linkedMapOf(';' to 0, ',' to 0, '\t' to 0)
    var quoted = false
    for (char in source) {
        if (char == '"') quoted = !quoted
        if (!quoted && (char == '\r' || char == '\n') && counts.values.any { it > 0 }) break
        if (!quoted && char in counts) counts[char] = counts.getValue(char) + 1
    }
    return counts.maxBy { it.value }.key
}
