package com.rdf112.sweep.data.security

import android.content.Context
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rdf112.sweep.data.memory.DocumentIndexStore
import com.rdf112.sweep.data.memory.IndexedDocument
import com.rdf112.sweep.data.memory.MemoryCategory
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalCryptoVaultInstrumentedTest {

    @Test
    fun androidKeystoreVaultAndDocumentIndexStoreEncryptAtRestAndMigrateLegacyPlaintext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = LocalCryptoVault.getInstance(context)

        // Verify hardware-backed Keystore envelope round-trip
        val uri = "content://media/external/images/media/4242"
        val secretText = "PIX Comprovante 4242 - Senha WiFi: CasaSegura2026"
        val cipherPayload = vault.encryptInstantMemory(secretText, uri)
        assertTrue(LocalCryptoVault.isEncryptedPayload(cipherPayload))
        assertEquals(secretText, vault.decryptInstantMemory(cipherPayload, uri))
        assertNull(vault.decryptInstantMemory(cipherPayload, "content://media/external/images/media/9999"))

        // Verify isolated SQLite DB encryption at rest and legacy plaintext migration
        val tempDbFile = File(context.noBackupFilesDir, "test_vault_memory_${System.nanoTime()}.db")
        try {
            val driver = BundledSQLiteDriver()
            driver.open(tempDbFile.absolutePath).use { legacyDb ->
                legacyDb.execSQL(
                    """CREATE TABLE documents (
                        media_uri TEXT PRIMARY KEY NOT NULL,
                        display_name TEXT NOT NULL,
                        extracted_text TEXT NOT NULL,
                        category TEXT NOT NULL,
                        is_protected INTEGER NOT NULL DEFAULT 0,
                        indexed_at INTEGER NOT NULL,
                        size_bytes INTEGER NOT NULL DEFAULT 0,
                        date_modified_sec INTEGER NOT NULL DEFAULT 0,
                        mime_type TEXT
                    )""".trimIndent(),
                )
                legacyDb.execSQL(
                    "INSERT INTO documents VALUES ('content://media/1', 'roteador.jpg', 'Senha WiFi Antiga: Roteador9876', 'PASSWORD_WIFI', 1, 1000, 2048, 500, 'image/jpeg')",
                )
            }

            DocumentIndexStore(dbFile = tempDbFile.absolutePath, cryptoVault = vault).use { store ->
                store.upsert(
                    IndexedDocument(
                        mediaUri = "content://media/2",
                        displayName = "pix_nubank.png",
                        extractedText = "Transferência PIX enviada Chave 776655",
                        category = MemoryCategory.PIX_RECEIPT,
                        isProtected = false,
                        indexedAt = 2000L,
                        sizeBytes = 4096L,
                        dateModifiedSeconds = 600L,
                        mimeType = "image/png",
                    ),
                )

                assertEquals("Senha WiFi Antiga: Roteador9876", store.getMetadata("content://media/1")?.extractedText)
                val hits = store.search("transferencia 776655", category = MemoryCategory.PIX_RECEIPT)
                assertEquals(1, hits.size)
                assertEquals("content://media/2", hits.first().mediaUri)
            }

            driver.open(tempDbFile.absolutePath).use { rawDb ->
                rawDb.prepare("SELECT extracted_text, encrypted_text FROM documents").use { stmt ->
                    var count = 0
                    while (stmt.step()) {
                        count++
                        assertEquals("", stmt.getText(0))
                        assertTrue(LocalCryptoVault.isEncryptedPayload(stmt.getText(1)))
                    }
                    assertEquals(2, count)
                }
                rawDb.prepare("SELECT COUNT(*) FROM documents_fts WHERE documents_fts MATCH ?").use { stmt ->
                    stmt.bindText(1, "roteador")
                    assertTrue(stmt.step())
                    assertEquals(1, stmt.getInt(0))
                }
                rawDb.prepare("SELECT COUNT(*) FROM documents_fts WHERE documents_fts MATCH ?").use { stmt ->
                    stmt.bindText(1, "senha")
                    assertTrue(stmt.step())
                    assertEquals(0, stmt.getInt(0))
                }
            }
        } finally {
            tempDbFile.delete()
            File("${tempDbFile.absolutePath}-wal").delete()
            File("${tempDbFile.absolutePath}-shm").delete()
        }
    }
}
