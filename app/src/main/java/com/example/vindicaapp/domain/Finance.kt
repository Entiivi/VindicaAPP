package com.example.vindicaapp.domain

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Currency
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

val lt: Locale = Locale.forLanguageTag("lt-LT")

enum class Status(val title: String) {
    ERROR("Reikia dėmesio"), PROCESSING("Apdorojama"), READY("Paruošta")
}

enum class Kind(val title: String) {
    INCOME("Pajamos"), EXPENSE("Išlaidos"), REFUND("Grąžinimas"), TRANSFER("Pervedimas")
}

val categories = linkedMapOf(
    "other" to "Be kategorijos", "food" to "Maistas", "transport" to "Transportas",
    "home" to "Būstas", "health" to "Sveikata", "leisure" to "Laisvalaikis",
    "shopping" to "Pirkiniai", "salary" to "Atlyginimas"
)

fun merchant(description: String) = description.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

fun categorize(merchant: String): String = when {
    listOf("lidl", "rimi", "maxima", "norfa", "iki ").any(merchant::startsWith) -> "food"
    listOf("bolt", "circle k", "viada").any(merchant::startsWith) -> "transport"
    listOf("eurovaistin", "camelia").any(merchant::startsWith) -> "health"
    listOf("spotify", "netflix").any(merchant::startsWith) -> "leisure"
    "atlyginimas" in merchant || "salary" in merchant -> "salary"
    else -> "other"
}

fun currencyScale(currency: String): Int = Currency.getInstance(currency).defaultFractionDigits.also {
    require(it >= 0) { "Nepalaikoma valiuta." }
}

fun money(amount: Long, currency: String): String = NumberFormat.getCurrencyInstance(lt).apply {
    this.currency = Currency.getInstance(currency)
    minimumFractionDigits = currencyScale(currency)
    maximumFractionDigits = currencyScale(currency)
}.format(BigDecimal.valueOf(amount, currencyScale(currency)))

fun minorUnits(text: String, comma: Boolean, currency: String, numericCell: Boolean = false): Long {
    val value = text.trim().replace('−', '-')
    val parsed = if (numericCell) {
        value.toBigDecimal()
    } else {
        val decimal = if (comma) "," else "\\."
        val group = if (comma) "[. \\u00a0\\u202f]" else "[, \\u00a0\\u202f]"
        require(value.matches(Regex("[+-]?(?:\\d+|\\d{1,3}(?:${group}\\d{3})+)(?:${decimal}\\d+)?"))) {
            "Neteisingas sumos formatas."
        }
        val clean = value.replace(Regex(group), "")
        (if (comma) clean.replace(',', '.') else clean).toBigDecimal()
    }
    val result = parsed.movePointRight(currencyScale(currency)).longValueExact()
    require(result in -1_000_000_000_000L..1_000_000_000_000L) { "Suma per didelė." }
    return result
}

data class Account(val id: Long, val name: String, val currency: String, val opening: Long?, val start: LocalDate?)
data class Entry(
    val id: Long, val batch: String, val account: Long, val currency: String, val day: LocalDate,
    val amount: Long, val description: String, val category: String, val kind: Kind, val source: String,
    val reference: String?
)
data class Total(val income: Long, val expenses: Long) { val net: Long get() = income - expenses }
data class Balance(val account: String, val amount: Long)
data class Spending(val category: String, val amount: Long)
data class Report(
    val currency: String, val total: Total, val spending: List<Spending>, val months: Map<Int, Long>,
    val balances: List<Balance>, val recommendations: List<String>
)

fun report(entries: List<Entry>, accounts: List<Account>, from: LocalDate, through: LocalDate): List<Report> {
    val period = entries.filter { it.day in from..through }
    val applicableAccounts = accounts.filter { it.start != null && it.start <= through && it.opening != null }
    return (period.map { it.currency } + applicableAccounts.map { it.currency }).distinct().sorted().map { unit ->
        val rows = period.filter { it.currency == unit }
        val monthRows = rows.groupBy { YearMonth.from(it.day) }
        val spending = rows.filter { it.kind == Kind.EXPENSE || it.kind == Kind.REFUND }
            .groupBy { it.category }.map { (category, grouped) -> Spending(category, -grouped.sumOf { it.amount }) }
            .filter { it.amount > 0 }.sortedWith(compareByDescending<Spending> { it.amount }.thenBy { it.category })
        val balances = applicableAccounts.filter { it.currency == unit }.map { account ->
            val start = requireNotNull(account.start)
            Balance(account.name, requireNotNull(account.opening) +
                entries.filter { it.account == account.id && it.day in start..through }.sumOf { it.amount })
        }
        val tips = buildList {
            if (monthRows.size >= 2) {
                spending.firstOrNull()?.let {
                    add("Peržiūrėkite kategoriją „${categories[it.category]}“ – šiuo laikotarpiu išleidote ${money(it.amount, unit)}.")
                }
                val netMonths = monthRows.values.map { total(it).net }
                if (netMonths.all { it > 0 } && netMonths.min() >= 10) {
                    add("Apsvarstykite fiksuotą sumą taupymui: ${money(netMonths.min() / 10, unit)}. " +
                        "Tai dešimtadalis mažiausio mėnesinio pertekliaus šiame laikotarpyje.")
                }
            }
        }
        Report(unit, total(rows), spending, monthRows.mapKeys { it.key.monthValue }.mapValues { total(it.value).expenses },
            balances, tips)
    }
}

private fun total(rows: List<Entry>) = Total(
    rows.filter { it.kind == Kind.INCOME }.sumOf { it.amount },
    -rows.filter { it.kind == Kind.EXPENSE || it.kind == Kind.REFUND }.sumOf { it.amount }
)

inline fun <T> safely(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (error: CancellationException) {
    throw error
} catch (error: Exception) {
    Result.failure(error)
}
