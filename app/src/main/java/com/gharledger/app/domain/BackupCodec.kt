package com.gharledger.app.domain

import com.gharledger.app.data.CategoryEntity
import com.gharledger.app.data.TransactionEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupFile(
    val app: String = "Ghar Ledger",
    val formatVersion: Int = 1,
    val exportedAt: Long,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
)

/** JSON backup/restore. Deleted rows (tombstones) are included so restores stay consistent. */
object BackupCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(backup: BackupFile): String = json.encodeToString(BackupFile.serializer(), backup)

    /** Throws IllegalArgumentException with a friendly message if the file is not a valid backup. */
    fun decode(text: String): BackupFile {
        val b = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: Exception) {
            throw IllegalArgumentException("This file is not a Ghar Ledger backup.")
        }
        if (b.app != "Ghar Ledger") throw IllegalArgumentException("This file is not a Ghar Ledger backup.")
        if (b.formatVersion > 1) throw IllegalArgumentException("This backup was made by a newer version of the app.")
        for (t in b.transactions) {
            if (t.id.isBlank() || t.amountPaisa <= 0 || t.amountPaisa > Money.MAX_PAISA) {
                throw IllegalArgumentException("The backup contains an invalid transaction.")
            }
        }
        return b
    }
}
