package com.example.vindicaapp.data.imports

import android.util.Xml
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.zip.ZipInputStream
import org.xmlpull.v1.XmlPullParser

private const val workbookPath = "xl/workbook.xml"
private const val relationshipPath = "xl/_rels/workbook.xml.rels"
private const val stringsPath = "xl/sharedStrings.xml"

fun readXlsx(bytes: ByteArray): Statement {
    val files = unzip(bytes)
    val workbook = files[workbookPath] ?: error("Faile nerasta XLSX darbaknygė.")
    val relationships = files[relationshipPath] ?: error("Faile nerasti XLSX darbalapiai.")
    val targets = mutableMapOf<String, String>()
    scan(relationships) { xml ->
        if (xml.name == "Relationship" && xml.attr("Type").orEmpty().endsWith("/worksheet") &&
            xml.attr("TargetMode") != "External"
        ) {
            val path = URI("/xl/workbook.xml").resolve(xml.attr("Target").orEmpty()).normalize()
            val relative = path.path.orEmpty().removePrefix("/")
            if (path.scheme == null && path.authority == null && relative.startsWith("xl/worksheets/")) {
                targets[xml.attr("Id").orEmpty()] = relative
            }
        }
    }
    var date1904 = false
    val worksheets = mutableListOf<Pair<String, String>>()
    scan(workbook) { xml ->
        when (xml.name) {
            "workbookPr" -> date1904 = xml.attr("date1904") in setOf("1", "true")
            "sheet" -> targets[xml.attr("id")]?.let { worksheets += xml.attr("name").orEmpty() to it }
        }
    }
    require(worksheets.size in 1..32) { "XLSX faile turi būti nuo 1 iki 32 darbalapių." }
    val strings = mutableListOf<String>()
    files[stringsPath]?.let { shared ->
        scan(shared) { xml ->
            if (xml.name == "si") {
                require(strings.size < 100_000) { "XLSX faile per daug reikšmių." }
                strings += xml.readRichText()
            }
        }
    }
    var rowCount = 0
    val sheets = worksheets.map { (name, path) ->
        val records = mutableListOf<Row>()
        var previousRow = 0
        val data = files[path] ?: error("Nepavyko rasti darbalapio.")
        scan(data) { xml ->
            if (xml.name == "row") {
                require(++rowCount <= ROW_LIMIT) { "XLSX faile per daug eilučių." }
                val record = xml.readRow(strings, previousRow + 1)
                require(record.number in (previousRow + 1)..1_048_576) { "Neteisinga XLSX eilučių seka." }
                previousRow = record.number
                if (record.cells.any { it.text.isNotBlank() || it.formula }) records += record
            }
        }
        Sheet(name, records, date1904)
    }.filter { it.rows.size >= 2 && it.headers.size >= 3 }
    require(sheets.isNotEmpty()) { "XLSX darbalapyje reikia antraštės ir duomenų eilučių." }
    return Statement("XLSX", sheets)
}

private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
    val result = mutableMapOf<String, ByteArray>()
    var expanded = 0
    var entries = 0
    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        val buffer = ByteArray(8192)
        while (true) {
            val entry = zip.nextEntry ?: break
            require(++entries <= 512) { "XLSX faile per daug vidinių failų." }
            val name = entry.name
            val wanted = name in setOf(workbookPath, relationshipPath, stringsPath) ||
                (name.startsWith("xl/worksheets/") && name.endsWith(".xml"))
            val output = if (wanted) ByteArrayOutputStream() else null
            while (true) {
                val size = zip.read(buffer)
                if (size < 0) break
                expanded += size
                require(expanded <= 24 * 1024 * 1024) { "Išskleistas XLSX failas per didelis." }
                output?.write(buffer, 0, size)
            }
            if (output != null) {
                require(name !in result) { "XLSX faile pasikartoja vidinis failas." }
                result[name] = output.toByteArray()
            }
        }
    }
    return result
}

private fun scan(bytes: ByteArray, tag: (XmlPullParser) -> Unit) {
    val xml = Xml.newPullParser()
    xml.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
    xml.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
    xml.setInput(ByteArrayInputStream(bytes), null)
    while (xml.advance() != XmlPullParser.END_DOCUMENT) {
        if (xml.eventType == XmlPullParser.START_TAG) tag(xml)
    }
}

private fun XmlPullParser.advance(): Int = nextToken().also {
    require(it != XmlPullParser.DOCDECL) { "XLSX faile yra neleistina XML deklaracija." }
}

private fun XmlPullParser.attr(name: String): String? =
    (0 until attributeCount).firstOrNull { getAttributeName(it) == name }?.let { getAttributeValue(it) }

private fun XmlPullParser.readSimpleText(): String {
    val end = depth
    val result = StringBuilder()
    while (advance() != XmlPullParser.END_DOCUMENT) {
        if (eventType == XmlPullParser.END_TAG && depth == end) break
        if (eventType in textEvents) result.append(text.orEmpty())
        require(result.length <= CELL_LIMIT) { "XLSX laukelis per ilgas." }
    }
    return result.toString()
}

private val textEvents = setOf(XmlPullParser.TEXT, XmlPullParser.CDSECT, XmlPullParser.ENTITY_REF,
    XmlPullParser.IGNORABLE_WHITESPACE)

private fun XmlPullParser.readRichText(): String {
    val end = depth
    val result = StringBuilder()
    while (advance() != XmlPullParser.END_DOCUMENT) {
        if (eventType == XmlPullParser.END_TAG && depth == end) break
        if (eventType == XmlPullParser.START_TAG && name == "t") result.append(readSimpleText())
        require(result.length <= CELL_LIMIT) { "XLSX laukelis per ilgas." }
    }
    return result.toString()
}

private fun XmlPullParser.readRow(shared: List<String>, fallback: Int): Row {
    val number = attr("r")?.toIntOrNull() ?: fallback
    val end = depth
    val cells = mutableListOf<Cell>()
    while (advance() != XmlPullParser.END_DOCUMENT) {
        if (eventType == XmlPullParser.END_TAG && depth == end) break
        if (eventType != XmlPullParser.START_TAG || name != "c") continue
        val letters = attr("r").orEmpty().takeWhile { it in 'A'..'Z' }
        require(letters.length <= 3) { "XLSX faile per daug stulpelių." }
        val index = if (letters.isEmpty()) cells.size else letters.fold(0) { sum, letter -> sum * 26 + (letter - 'A' + 1) } - 1
        require(index in 0 until COLUMN_LIMIT) { "XLSX faile per daug stulpelių." }
        while (cells.size <= index) cells += Cell("")
        val type = attr("t")
        val cellEnd = depth
        var value = ""
        var formula = false
        while (advance() != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.END_TAG && depth == cellEnd) break
            if (eventType != XmlPullParser.START_TAG) continue
            when (name) {
                "v" -> value = readSimpleText()
                "is" -> value = readRichText()
                "f" -> formula = true
            }
        }
        cells[index] = if (type == "s") {
            val position = value.toIntOrNull()
            require(position != null && position in shared.indices) { "Neteisinga XLSX teksto nuoroda." }
            Cell(shared[position], formula = formula)
        } else {
            Cell(value, numeric = type == null || type == "n", formula = formula || type == "e")
        }
    }
    return Row(number, cells)
}
