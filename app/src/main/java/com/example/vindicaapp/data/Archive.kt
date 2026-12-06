package com.example.vindicaapp.data

import com.example.vindicaapp.domain.Account
import com.example.vindicaapp.domain.Balance
import com.example.vindicaapp.domain.Entry
import com.example.vindicaapp.domain.Kind
import com.example.vindicaapp.domain.Report
import com.example.vindicaapp.domain.Spending
import com.example.vindicaapp.domain.Total
import com.example.vindicaapp.domain.report
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import org.json.JSONArray
import org.json.JSONObject

data class ArchivedSource(val id: String, val name: String, val detail: String)
data class Archive(
    val entries: List<Entry>, val monthly: Map<String, List<Report>>, val annual: Map<String, List<Report>>,
    val sources: List<ArchivedSource>
)

internal suspend fun saveArchive(
    dao: LedgerDao, id: Long, entries: List<Entry>, accounts: List<Account>, sources: List<ImportRow>
) {
    for (chunk in entries.chunked(200)) {
        dao.addParts(chunk.map { row ->
            SessionPart(id, "entry", row.id.toString(), JSONObject().apply {
                put("id", row.id)
                put("batch", row.batch)
                put("account", row.account)
                put("currency", row.currency)
                put("day", row.day.toString())
                put("amount", row.amount)
                put("description", row.description)
                put("category", row.category)
                put("kind", row.kind.name)
                put("source", row.source)
                put("reference", row.reference ?: JSONObject.NULL)
            }.toString())
        })
    }
    val parts = mutableListOf<SessionPart>()
    entries.map { YearMonth.from(it.day) }.distinct().forEach { month ->
        report(entries, accounts, month.atDay(1), month.atEndOfMonth()).forEach {
            parts += SessionPart(id, "month", "${month}|${it.currency}", encode(it).toString())
        }
    }
    entries.map { Year.from(it.day) }.distinct().forEach { year ->
        report(entries, accounts, year.atDay(1), year.atMonth(12).atEndOfMonth()).forEach {
            parts += SessionPart(id, "year", "${year}|${it.currency}", encode(it).toString())
        }
    }
    sources.forEach {
        val suffix = it.format?.lowercase()?.let { format -> ".${format}" }.orEmpty()
        val name = if (it.name.endsWith(suffix, true)) it.name else it.name + suffix
        parts += SessionPart(id, "source", it.id, JSONObject().put("name", name).put("detail", it.detail).toString())
    }
    dao.addParts(parts)
}

internal fun decodeArchive(parts: List<SessionPart>) = Archive(
    entries = parts.filter { it.kind == "entry" }.map { part ->
        JSONObject(part.json).run {
            Entry(getLong("id"), getString("batch"), getLong("account"), getString("currency"),
                LocalDate.parse(getString("day")), getLong("amount"), getString("description"), getString("category"),
                Kind.valueOf(getString("kind")), getString("source"), if (isNull("reference")) null else getString("reference"))
        }
    }.sortedWith(compareByDescending<Entry> { it.day }.thenByDescending { it.id }),
    monthly = decodePeriods(parts, "month"),
    annual = decodePeriods(parts, "year"),
    sources = parts.filter { it.kind == "source" }.map {
        val json = JSONObject(it.json)
        ArchivedSource(it.key, json.getString("name"), json.getString("detail"))
    }.sortedBy { it.name }
)

private fun decodePeriods(parts: List<SessionPart>, kind: String) =
    parts.filter { it.kind == kind }.groupBy { it.key.substringBefore('|') }
        .mapValues { (_, rows) -> rows.sortedBy { it.key }.map { decode(JSONObject(it.json)) } }
        .toSortedMap(reverseOrder())

private fun encode(report: Report) = JSONObject().apply {
    put("currency", report.currency)
    put("income", report.total.income)
    put("expenses", report.total.expenses)
    put("spending", JSONArray().apply {
        report.spending.forEach { put(JSONObject().put("category", it.category).put("amount", it.amount)) }
    })
    put("months", JSONArray().apply {
        report.months.forEach { (month, amount) -> put(JSONObject().put("month", month).put("amount", amount)) }
    })
    put("balances", JSONArray().apply {
        report.balances.forEach { put(JSONObject().put("name", it.account).put("amount", it.amount)) }
    })
    put("recommendations", JSONArray(report.recommendations))
}

private fun decode(json: JSONObject): Report = with(json) {
    fun <T> read(name: String, transform: (JSONObject) -> T): List<T> {
        val arr = getJSONArray(name)
        return List(arr.length()) { transform(arr.getJSONObject(it)) }
    }
    val tips = getJSONArray("recommendations")
    Report(getString("currency"), Total(getLong("income"), getLong("expenses")),
        read("spending") { Spending(it.getString("category"), it.getLong("amount")) },
        read("months") { it.getInt("month") to it.getLong("amount") }.toMap(),
        read("balances") { Balance(it.getString("name"), it.getLong("amount")) },
        List(tips.length()) { tips.getString(it) })
}
