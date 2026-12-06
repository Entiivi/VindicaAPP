package com.example.vindicaapp

import com.example.vindicaapp.data.imports.Mapping
import com.example.vindicaapp.data.imports.guess
import com.example.vindicaapp.data.imports.parseSheet
import com.example.vindicaapp.data.imports.readCsv
import com.example.vindicaapp.domain.Account
import com.example.vindicaapp.domain.Entry
import com.example.vindicaapp.domain.Kind
import com.example.vindicaapp.domain.Total
import com.example.vindicaapp.domain.report
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class FinanceTest {
    @Test
    fun handlesLocalizedCsvAndRejectsImpossibleDates() {
        val csv = "\uFEFFData;Aprašymas;Suma\r\n" +
            "2026-11-02;\"Pirkimas; su \"\"kabutėmis\"\"\";-1.234,56\r\n" +
            "2026-11-31;Klaida;12,34\r\n"
        val preview = parseSheet(readCsv(csv.toByteArray()).sheets.single(), Mapping(0, 1, 2), "EUR")
        assertEquals(-123456L, preview.rows.single().amount)
        assertEquals("Pirkimas; su \"kabutėmis\"", preview.rows.single().description)
        assertEquals(3, preview.problems.single().row)
    }

    @Test
    fun recognizesEnglishBankExportWithDecimalPoints() {
        val csv = "TransactionID,Date,Merchant,Description,Category,TransactionType,Amount,Currency,Balance,DataSource\n" +
            "DEMO-0001,2026-09-01,Rental payment,Monthly rent,Housing,Transfer,-620.00,EUR,1180.00,Synthetic\n"
        val sheet = readCsv(csv.toByteArray()).sheets.single()
        val mapping = guess(sheet)
        val preview = parseSheet(sheet, mapping, "EUR")
        assertEquals(false, mapping.comma)
        assertEquals(emptyList<Any>(), preview.problems)
        val row = preview.rows.single()
        assertEquals(-62_000L, row.amount)
        assertEquals("Monthly rent", row.description)
        assertEquals("DEMO-0001", row.reference)
    }

    @Test
    fun reportsKeepCurrenciesSeparateAndTransfersOnlyUpdateBalances() {
        val from = LocalDate.parse("2026-01-01")
        val accounts = listOf(Account(1, "EUR", "EUR", 10_000, from), Account(2, "USD", "USD", null, null))
        val rows = listOf(
            entry(1, 1, "EUR", 5_000, Kind.INCOME), entry(2, 1, "EUR", -3_000, Kind.EXPENSE),
            entry(3, 1, "EUR", 500, Kind.REFUND), entry(4, 1, "EUR", -1_000, Kind.TRANSFER),
            entry(5, 2, "USD", 2_000, Kind.INCOME)
        )
        val reports = report(rows, accounts, from, from.plusMonths(1).minusDays(1))
        assertEquals(Total(5_000, 2_500), reports[0].total)
        assertEquals(11_500L, reports[0].balances.single().amount)
        assertEquals(Total(2_000, 0), reports[1].total)
    }

    private fun entry(id: Long, account: Long, currency: String, amount: Long, kind: Kind) =
        Entry(id, "batch", account, currency, LocalDate.parse("2026-01-10"), amount, "Test", "food", kind, "AUTO", null)
}
