package com.example.vindicaapp

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vindicaapp.data.LedgerRepository
import com.example.vindicaapp.data.VindicaDatabase
import com.example.vindicaapp.data.imports.guess
import com.example.vindicaapp.domain.Kind
import com.example.vindicaapp.domain.Status
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportArchiveTest {
    @Test
    fun xlsxStatusAndSessionSnapshotRetainOriginalData() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, UUID.randomUUID().toString()).apply { mkdirs() }
        val database = Room.inMemoryDatabaseBuilder(context, VindicaDatabase::class.java).build()
        try {
            val repository = LedgerRepository(database, context.contentResolver, File(directory, "statements"))
            repository.initialize()
            val account = repository.addAccount("Sąskaita", "EUR", null, null)
            val bad = File(directory, "bad.csv").apply { writeText("broken") }
            assertTrue(runCatching { repository.open(Uri.fromFile(bad)) }.isFailure)
            assertEquals(Status.ERROR.name, repository.imports.first().single().status)

            val workbook = File(directory, "statement.xlsx").also(::writeWorkbook)
            val draft = repository.open(Uri.fromFile(workbook))
            assertEquals(Status.PROCESSING.name, repository.imports.first().single { it.id == draft.id }.status)
            val mapping = guess(draft.statement.sheets.single().headers)
            val misMapped = mapping.copy(date = mapping.description, description = mapping.date)
            assertTrue(repository.preview(draft, 0, misMapped, account).errors.isNotEmpty())
            assertEquals(Status.ERROR.name, repository.imports.first().single { it.id == draft.id }.status)
            assertTrue(repository.preview(draft, 0, mapping, account).errors.isEmpty())
            assertEquals(1, repository.commit(draft, 0, mapping, account, emptySet()))
            assertEquals(Status.READY.name, repository.imports.first().single { it.id == draft.id }.status)

            val saved = repository.saveSession()
            val row = repository.entries.first().single()
            repository.edit(row.id, row.description, -1234, Kind.EXPENSE, "transport", true)
            val session = repository.archive(saved)
            assertEquals(-3010L, session.entries.single().amount)
            assertEquals("food", session.entries.single().category)
            assertEquals(3010L, session.annual.getValue("2026").single().total.expenses)
            val copy = File(directory, "copy.xlsx")
            repository.exportSource(session.sources.single().id, Uri.fromFile(copy))
            assertArrayEquals(workbook.readBytes(), copy.readBytes())
        } finally {
            database.close()
            directory.deleteRecursively()
        }
    }

    @Test
    fun categoryRuleUpdatesExistingAndFutureTransactionsForSameMerchant() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, UUID.randomUUID().toString()).apply { mkdirs() }
        val database = Room.inMemoryDatabaseBuilder(context, VindicaDatabase::class.java).build()
        try {
            val repository = LedgerRepository(database, context.contentResolver, File(directory, "statements"))
            val account = repository.addAccount("EUR", "EUR", null, null)
            suspend fun importStatement(name: String, rows: String) {
                val file = File(directory, name).apply {
                    writeText("Date,Merchant,Description,Amount\n" + rows)
                }
                val draft = repository.open(Uri.fromFile(file))
                repository.commit(draft, 0, guess(draft.statement.sheets.single()), account, emptySet())
            }
            importStatement("first.csv",
                "2026-09-01,Example Shop,First order,-3.50\n2026-09-02,Example Shop,Second order,-7.00\n" +
                    "2026-09-03,Other Shop,Other order,-8.00\n")
            val first = repository.entries.first().single { it.description == "First order" }
            repository.edit(first.id, "Renamed order", first.amount, Kind.EXPENSE, "shopping", true)
            assertEquals("shopping", repository.entries.first().single { it.description == "Second order" }.category)
            assertEquals("other", repository.entries.first().single { it.description == "Other order" }.category)
            importStatement("later.csv", "2026-09-04,Example Shop,Third order,-8.00\n")
            assertEquals("shopping", repository.entries.first().single { it.description == "Third order" }.category)
        } finally {
            database.close()
            directory.deleteRecursively()
        }
    }

    private fun writeWorkbook(file: File) {
        val parts = mapOf(
            "xl/workbook.xml" to """
                <workbook xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets><sheet name="Išrašas" r:id="rId1"/></sheets>
                </workbook>
            """.trimIndent(),
            "xl/_rels/workbook.xml.rels" to """
                <Relationships><Relationship Id="rId1" Type="https://example.test/worksheet"
                  Target="worksheets/sheet1.xml"/></Relationships>
            """.trimIndent(),
            "xl/worksheets/sheet1.xml" to """
                <worksheet><sheetData>
                  <row r="1"><c r="A1" t="inlineStr"><is><t>Data</t></is></c>
                    <c r="B1" t="inlineStr"><is><t>Aprašymas</t></is></c>
                    <c r="C1" t="inlineStr"><is><t>Suma</t></is></c></row>
                  <row r="2"><c r="A2" t="inlineStr"><is><t>2026-11-02</t></is></c>
                    <c r="B2" t="inlineStr"><is><t>LIDL</t></is></c><c r="C2"><v>-30.10</v></c></row>
                </sheetData></worksheet>
            """.trimIndent()
        )
        ZipOutputStream(file.outputStream()).use { zip ->
            parts.forEach { (name, value) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(value.toByteArray())
                zip.closeEntry()
            }
        }
    }
}
