package com.gharledger.app.domain

import com.gharledger.app.TestData.tx
import com.gharledger.app.domain.DefaultCategories.FOODPANDA
import com.gharledger.app.domain.DefaultCategories.MAINTENANCE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvAndBackupTest {
    @Test fun csvEscaping() {
        assertEquals("plain", CsvExporter.escape("plain"))
        assertEquals("\"a,b\"", CsvExporter.escape("a,b"))
        assertEquals("\"He said \"\"hi\"\"\"", CsvExporter.escape("He said \"hi\""))
        assertEquals("'=SUM(A1)", CsvExporter.escape("=SUM(A1)"))
    }

    @Test fun csvContainsRowsAndSkipsDeleted() {
        val csv = CsvExporter.export(
            listOf(tx(MAINTENANCE, 5_000, description = "Dec, bill"), tx(FOODPANDA, 10, deleted = true))
        )
        assertTrue(csv.startsWith("\uFEFFDate,Type,Category"))
        assertTrue(csv.contains("2026-12-10,Expense,Maintenance Bill,5000.00,\"Dec, bill\""))
        assertFalse(csv.contains("Foodpanda"))
        assertEquals(2, csv.trim().lines().size)
    }

    @Test fun backupRoundTrip() {
        val backup = BackupFile(
            exportedAt = 123L,
            categories = DefaultCategories.all,
            transactions = listOf(tx(MAINTENANCE, 5_000, id = "a"), tx(FOODPANDA, 900, id = "b", deleted = true)),
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(backup))
        assertEquals(backup, decoded)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonBackupFile() {
        BackupCodec.decode("{\"hello\": 1}")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidAmounts() {
        val bad = BackupFile(exportedAt = 1L, categories = emptyList(), transactions = listOf(tx(MAINTENANCE, 0)))
        BackupCodec.decode(BackupCodec.encode(bad))
    }
}
