package com.rdf112.sweep.data.memory

import android.content.Context
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.rdf112.sweep.data.security.LocalCryptoVault
import java.io.Closeable
import java.text.Normalizer
import java.util.Locale

enum class MemoryCategory {
    PIX_RECEIPT, BILL_BOLETO, PASSWORD_WIFI, DOC_HEALTH, OTHER;

    val isSensitive: Boolean get() = this != OTHER
}

data class IndexedDocument(
    val mediaUri: String,
    val displayName: String,
    val extractedText: String,
    val category: MemoryCategory,
    val isProtected: Boolean,
    val indexedAt: Long,
    val sizeBytes: Long = 0L,
    val dateModifiedSeconds: Long = 0L,
    val mimeType: String? = null,
) {
    /** Derived category safety state; the separate manual shield stays capped on Free. */
    val isAutoProtected: Boolean get() = category.isSensitive
    val isProtectedForCleanup: Boolean get() = isProtected || isAutoProtected
}

/**
 * Local bundled SQLite index with AES-256-GCM encryption at rest via [LocalCryptoVault]
 * for all extracted OCR content (Memória Instantânea).
 */
class DocumentIndexStore internal constructor(
    private val dbFile: String,
    private val cryptoVault: LocalCryptoVault,
) : Closeable {

    constructor(context: Context) : this(
        dbFile = context.applicationContext.getDatabasePath(DB_NAME).apply {
            parentFile?.mkdirs()
        }.absolutePath,
        cryptoVault = LocalCryptoVault.getInstance(context.applicationContext),
    )

    private val driver = BundledSQLiteDriver()
    private val lock = Any()
    private var connection: SQLiteConnection? = null
    private var closed = false

    init {
        synchronized(SCHEMA_LOCK) {
            withConnection { db ->
                db.execSQL("PRAGMA journal_mode=WAL")
                db.execSQL("PRAGMA synchronous=NORMAL")
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS documents (
                        media_uri TEXT PRIMARY KEY NOT NULL,
                        display_name TEXT NOT NULL,
                        extracted_text TEXT NOT NULL,
                        category TEXT NOT NULL,
                        is_protected INTEGER NOT NULL DEFAULT 0,
                        indexed_at INTEGER NOT NULL,
                        size_bytes INTEGER NOT NULL DEFAULT 0,
                        date_modified_sec INTEGER NOT NULL DEFAULT 0,
                        mime_type TEXT,
                        encrypted_text TEXT NOT NULL DEFAULT ''
                    )""".trimIndent(),
                )
                ensureEncryptedColumn(db)
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_documents_category ON documents(category)")
                db.execSQL(
                    """CREATE VIRTUAL TABLE IF NOT EXISTS documents_fts USING fts5(
                        display_name, extracted_text, content='documents', content_rowid='rowid', tokenize='unicode61'
                    )""".trimIndent(),
                )
                db.execSQL(
                    """CREATE TRIGGER IF NOT EXISTS documents_ai AFTER INSERT ON documents BEGIN
                        INSERT INTO documents_fts(rowid, display_name, extracted_text)
                        VALUES (new.rowid, new.display_name, new.extracted_text);
                    END""".trimIndent(),
                )
                db.execSQL(
                    """CREATE TRIGGER IF NOT EXISTS documents_ad AFTER DELETE ON documents BEGIN
                        INSERT INTO documents_fts(documents_fts, rowid, display_name, extracted_text)
                        VALUES ('delete', old.rowid, old.display_name, old.extracted_text);
                    END""".trimIndent(),
                )
                migrateLegacyPlaintextRows(db)
                db.execSQL(
                    """CREATE TRIGGER IF NOT EXISTS documents_au AFTER UPDATE ON documents BEGIN
                        INSERT INTO documents_fts(documents_fts, rowid, display_name, extracted_text)
                        VALUES ('delete', old.rowid, old.display_name, old.extracted_text);
                        INSERT INTO documents_fts(rowid, display_name, extracted_text)
                        VALUES (new.rowid, new.display_name, new.extracted_text);
                    END""".trimIndent(),
                )
            }
        }
    }

    private fun ensureEncryptedColumn(db: SQLiteConnection) {
        var hasEncryptedColumn = false
        db.prepare("PRAGMA table_info(documents)").use { stmt ->
            while (stmt.step()) {
                if (stmt.getText(1).equals("encrypted_text", ignoreCase = true)) {
                    hasEncryptedColumn = true
                    break
                }
            }
        }
        if (!hasEncryptedColumn) {
            db.execSQL("ALTER TABLE documents ADD COLUMN encrypted_text TEXT NOT NULL DEFAULT ''")
        }
    }

    private fun migrateLegacyPlaintextRows(db: SQLiteConnection) {
        val legacyRows = mutableListOf<Pair<String, String>>()
        db.prepare("SELECT media_uri, extracted_text FROM documents WHERE extracted_text != ''").use { stmt ->
            while (stmt.step()) {
                legacyRows += stmt.getText(0) to stmt.getText(1)
            }
        }
        if (legacyRows.isEmpty()) return

        // Legacy rows may predate the external-content FTS index. Its UPDATE
        // trigger would try to remove terms that were never indexed, which
        // makes FTS5 report a malformed index. Encrypt first with that trigger
        // paused, then rebuild from the now-safe documents table.
        db.execSQL("DROP TRIGGER IF EXISTS documents_au")
        db.prepare("UPDATE documents SET encrypted_text = ?, extracted_text = '' WHERE media_uri = ?").use { update ->
            for ((uri, plain) in legacyRows) {
                val cipherPayload = cryptoVault.encryptInstantMemory(plain, uri)
                update.bindText(1, cipherPayload)
                update.bindText(2, uri)
                update.step()
                update.reset()
            }
        }
        db.execSQL("INSERT INTO documents_fts(documents_fts) VALUES('rebuild')")
    }

    fun upsert(document: IndexedDocument) = withConnection { db ->
        val (plainColumnValue, encryptedPayload) = encodeStoredTextColumns(
            vault = cryptoVault,
            mediaUri = document.mediaUri,
            plaintext = document.extractedText,
        )
        db.prepare(
            """INSERT INTO documents(media_uri,display_name,extracted_text,category,is_protected,indexed_at,size_bytes,date_modified_sec,mime_type,encrypted_text)
                VALUES(?,?,?,?,?,?,?,?,?,?) ON CONFLICT(media_uri) DO UPDATE SET
                display_name=excluded.display_name, extracted_text='', category=excluded.category,
                is_protected=CASE WHEN documents.is_protected=1 THEN 1 ELSE excluded.is_protected END,
                indexed_at=excluded.indexed_at, size_bytes=excluded.size_bytes,
                date_modified_sec=excluded.date_modified_sec, mime_type=excluded.mime_type,
                encrypted_text=excluded.encrypted_text""".trimIndent(),
        ).use { s ->
            s.bindText(1, document.mediaUri)
            s.bindText(2, document.displayName)
            // Plaintext column stays empty so SQLite tables, WAL, and FTS5 hold zero raw OCR secrets.
            s.bindText(3, plainColumnValue)
            s.bindText(4, document.category.name)
            s.bindInt(5, if (document.isProtected) 1 else 0)
            s.bindLong(6, document.indexedAt)
            s.bindLong(7, document.sizeBytes)
            s.bindLong(8, document.dateModifiedSeconds)
            document.mimeType?.let { s.bindText(9, it) } ?: s.bindNull(9)
            s.bindText(10, encryptedPayload)
            s.step()
        }
        if (document.mediaUri.startsWith(SHARED_SOURCE_URI_PREFIX)) {
            db.execSQL(
                "DELETE FROM documents WHERE media_uri LIKE 'shared:%' AND rowid NOT IN " +
                    "(SELECT rowid FROM documents WHERE media_uri LIKE 'shared:%' ORDER BY indexed_at DESC LIMIT $MAX_SHARED_DOCUMENTS)"
            )
        }
    }

    fun getMetadata(mediaUri: String): IndexedDocument? = withConnection { db ->
        db.prepare(
            "SELECT media_uri,display_name,extracted_text,category,is_protected,indexed_at,size_bytes,date_modified_sec,mime_type,encrypted_text FROM documents WHERE media_uri=? LIMIT 1",
        ).use { s ->
            s.bindText(1, mediaUri)
            if (!s.step()) null else s.toDocument()
        }
    }

    /** Fail closed: if the local index cannot be read, a cleanup operation must assume protected. */
    fun isProtectedOrCritical(mediaUri: String): Boolean = runCatching {
        getMetadata(mediaUri)?.isProtectedForCleanup ?: false
    }.getOrDefault(true)

    fun hasProtectedOrCritical(mediaUris: Collection<String>): Boolean = runCatching {
        withConnection { db ->
            for (slice in mediaUris.distinct().chunked(SQLITE_BIND_LIMIT)) {
                if (slice.isEmpty()) continue
                val placeholders = slice.joinToString(",") { "?" }
                val sql = "SELECT 1 FROM documents WHERE media_uri IN ($placeholders) " +
                    "AND (is_protected=1 OR category IN ('PIX_RECEIPT','BILL_BOLETO','PASSWORD_WIFI','DOC_HEALTH')) LIMIT 1"
                val found = db.prepare(sql).use { statement ->
                    slice.forEachIndexed { index, uri -> statement.bindText(index + 1, uri) }
                    statement.step()
                }
                if (found) return@withConnection true
            }
            false
        }
    }.getOrDefault(true)

    /** Keep the free tier's retained OCR index bounded to the currently visible recent-item window. */
    fun retainOnlyUris(mediaUris: Set<String>) = withConnection { db ->
        if (mediaUris.isEmpty()) {
            db.execSQL("DELETE FROM documents WHERE media_uri NOT LIKE 'shared:%'")
            return@withConnection
        }
        val values = mediaUris.take(SQLITE_BIND_LIMIT)
        val placeholders = values.joinToString(",") { "?" }
        db.prepare("DELETE FROM documents WHERE media_uri NOT LIKE 'shared:%' AND media_uri NOT IN ($placeholders)").use { statement ->
            values.forEachIndexed { index, uri -> statement.bindText(index + 1, uri) }
            statement.step()
        }
    }

    fun setProtected(mediaUri: String, protected: Boolean, isPro: Boolean): ProtectionUpdate = withConnection { db ->
        if (!protected) {
            db.prepare("UPDATE documents SET is_protected=0 WHERE media_uri=?").use { it.bindText(1, mediaUri); it.step() }
            return@withConnection if (exists(db, mediaUri)) ProtectionUpdate.Updated else ProtectionUpdate.Missing
        }
        if (!isPro && protectedCount(db) >= FREE_PROTECTED_LIMIT && !isProtected(db, mediaUri)) {
            return@withConnection ProtectionUpdate.FreeLimitReached
        }
        db.prepare("UPDATE documents SET is_protected=1 WHERE media_uri=?").use { it.bindText(1, mediaUri); it.step() }
        if (exists(db, mediaUri)) ProtectionUpdate.Updated else ProtectionUpdate.Missing
    }

    fun protectedCount(): Int = withConnection(::protectedCount)

    fun unprotectedCount(): Int = withConnection { db ->
        db.prepare("SELECT COUNT(*) FROM documents WHERE is_protected=0 AND category='OTHER'")
            .use { if (it.step()) it.getInt(0) else 0 }
    }

    fun categoryCounts(): Map<MemoryCategory, Int> = withConnection { db ->
        val counts = MemoryCategory.entries.associateWith { 0 }.toMutableMap()
        db.prepare("SELECT category,COUNT(*) FROM documents GROUP BY category").use { s ->
            while (s.step()) {
                val category = runCatching { MemoryCategory.valueOf(s.getText(0)) }.getOrNull() ?: continue
                counts[category] = s.getInt(1)
            }
        }
        counts
    }

    fun search(query: String, category: MemoryCategory? = null, limit: Int = 100): List<IndexedDocument> = withConnection { db ->
        val clampedLimit = limit.coerceIn(1, 500)
        val normalizedTokens = normalizeForSearch(query)
            .split(WHITESPACE_REGEX)
            .filter(String::isNotBlank)
        if (query.isNotBlank() && normalizedTokens.isEmpty()) return@withConnection emptyList()

        if (normalizedTokens.isEmpty()) {
            val sql = "SELECT media_uri,display_name,extracted_text,category,is_protected,indexed_at,size_bytes,date_modified_sec,mime_type,encrypted_text FROM documents" +
                "${if (category != null) " WHERE category=?" else ""} ORDER BY indexed_at DESC LIMIT ?"
            return@withConnection db.prepare(sql).use { s ->
                var i = 1
                if (category != null) s.bindText(i++, category.name)
                s.bindInt(i, clampedLimit)
                buildList { while (s.step()) add(s.toDocument()) }
            }
        }

        val sql = "SELECT media_uri,display_name,extracted_text,category,is_protected,indexed_at,size_bytes,date_modified_sec,mime_type,encrypted_text FROM documents" +
            "${if (category != null) " WHERE category=?" else ""} ORDER BY indexed_at DESC"
        db.prepare(sql).use { s ->
            if (category != null) s.bindText(1, category.name)
            buildList {
                while (s.step() && size < clampedLimit) {
                    val doc = s.toDocument()
                    val haystack = normalizeForSearch("${doc.displayName}\n${doc.extractedText}")
                    if (normalizedTokens.all { haystack.contains(it) }) {
                        add(doc)
                    }
                }
            }
        }
    }

    fun getByUri(mediaUri: String): IndexedDocument? = getMetadata(mediaUri)

    fun count(): Int = withConnection { db -> db.prepare("SELECT COUNT(*) FROM documents").use { if (it.step()) it.getInt(0) else 0 } }

    override fun close() = synchronized(lock) {
        connection?.close()
        connection = null
        closed = true
    }

    private fun exists(db: SQLiteConnection, uri: String): Boolean = db.prepare("SELECT 1 FROM documents WHERE media_uri=? LIMIT 1").use { it.bindText(1, uri); it.step() }
    private fun isProtected(db: SQLiteConnection, uri: String): Boolean = db.prepare("SELECT is_protected FROM documents WHERE media_uri=? LIMIT 1").use { it.bindText(1, uri); it.step() && it.getInt(0) == 1 }
    private fun protectedCount(db: SQLiteConnection): Int = db.prepare("SELECT COUNT(*) FROM documents WHERE is_protected=1").use { if (it.step()) it.getInt(0) else 0 }

    private inline fun <T> withConnection(block: (SQLiteConnection) -> T): T = synchronized(lock) {
        check(!closed) { "DocumentIndexStore is closed" }
        val db = connection ?: driver.open(dbFile).also { connection = it }
        block(db)
    }

    private fun SQLiteStatement.toDocument(): IndexedDocument {
        val uri = getText(0)
        val legacyPlain = getText(2)
        val encryptedPayload = if (isNull(9)) "" else getText(9)
        val resolvedText = decodeStoredTextColumns(
            vault = cryptoVault,
            mediaUri = uri,
            legacyPlain = legacyPlain,
            encryptedPayload = encryptedPayload,
        )
        return IndexedDocument(
            mediaUri = uri,
            displayName = getText(1),
            extractedText = resolvedText,
            category = runCatching { MemoryCategory.valueOf(getText(3)) }.getOrDefault(MemoryCategory.OTHER),
            isProtected = getInt(4) != 0,
            indexedAt = getLong(5),
            sizeBytes = getLong(6),
            dateModifiedSeconds = getLong(7),
            mimeType = if (isNull(8)) null else getText(8),
        )
    }

    companion object {
        private val SCHEMA_LOCK = Any()
        private val COMBINING_MARKS_REGEX = Regex("\\p{Mn}+")
        private val WHITESPACE_REGEX = Regex("\\s+")
        private const val DB_NAME = "document_memory.db"
        private const val SQLITE_BIND_LIMIT = 900
        const val FREE_PROTECTED_LIMIT = 10
        const val SHARED_SOURCE_URI_PREFIX = "shared:"
        private const val MAX_SHARED_DOCUMENTS = 100

        private fun normalizeForSearch(raw: String): String =
            Normalizer.normalize(raw, Normalizer.Form.NFD)
                .replace(COMBINING_MARKS_REGEX, "")
                .lowercase(Locale.ROOT)
                .trim()

        internal fun encodeStoredTextColumns(
            vault: LocalCryptoVault,
            mediaUri: String,
            plaintext: String,
        ): Pair<String, String> = "" to vault.encryptInstantMemory(plaintext, mediaUri)

        internal fun decodeStoredTextColumns(
            vault: LocalCryptoVault,
            mediaUri: String,
            legacyPlain: String,
            encryptedPayload: String,
        ): String = when {
            encryptedPayload.isNotEmpty() -> vault.decryptInstantMemory(encryptedPayload, mediaUri).orEmpty()
            else -> legacyPlain
        }

        internal fun matchesQueryTokens(
            displayName: String,
            decryptedText: String,
            query: String,
        ): Boolean {
            val tokens = normalizeForSearch(query).split(WHITESPACE_REGEX).filter(String::isNotBlank)
            if (tokens.isEmpty()) return true
            val haystack = normalizeForSearch("$displayName\n$decryptedText")
            return tokens.all { haystack.contains(it) }
        }
    }
}

enum class ProtectionUpdate { Updated, Missing, FreeLimitReached }
