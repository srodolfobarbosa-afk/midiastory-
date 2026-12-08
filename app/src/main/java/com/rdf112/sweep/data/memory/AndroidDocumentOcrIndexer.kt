package com.rdf112.sweep.data.memory

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.Normalizer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ImageCandidate(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long,
    val dateModifiedSeconds: Long,
    val mimeType: String?,
)

/** Queries and OCRs only locally accessible MediaStore images; no remote model or upload is used. */
class AndroidDocumentOcrIndexer(
    private val context: Context,
    private val store: DocumentIndexStore = DocumentIndexStore(context),
    private val resolver: ContentResolver = context.applicationContext.contentResolver,
) {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun index(candidate: ImageCandidate): IndexedDocument {
        val existing = store.getMetadata(candidate.uri)
        val text = if (existing != null && existing.sizeBytes == candidate.sizeBytes &&
            existing.dateModifiedSeconds == candidate.dateModifiedSeconds
        ) existing.extractedText else recognize(candidate.uri)
        val category = classify("${candidate.displayName}\n$text")
        val record = IndexedDocument(
            mediaUri = candidate.uri,
            displayName = candidate.displayName,
            extractedText = text,
            category = category,
            isProtected = existing?.isProtected == true,
            indexedAt = System.currentTimeMillis(),
            sizeBytes = candidate.sizeBytes,
            dateModifiedSeconds = candidate.dateModifiedSeconds,
            mimeType = candidate.mimeType,
        )
        store.upsert(record)
        return record
    }

    private suspend fun recognize(uriString: String): String = suspendCancellableCoroutine { continuation ->
        val task = try {
            recognizer.process(InputImage.fromFilePath(context, Uri.parse(uriString)))
        } catch (error: Exception) {
            continuation.resumeWithException(error)
            return@suspendCancellableCoroutine
        }
        task.addOnSuccessListener { result ->
            if (continuation.isActive) continuation.resume(result.text.take(MAX_EXTRACTED_CHARS))
        }.addOnFailureListener { error ->
            if (continuation.isActive) continuation.resumeWithException(error)
        }
    }

    fun close() = recognizer.close()

    companion object {
        private const val MAX_EXTRACTED_CHARS = 32_000

        fun queryRecentImages(
            resolver: ContentResolver,
            maxItems: Int? = null,
        ): Sequence<ImageCandidate> = sequence {
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.DATE_MODIFIED,
                MediaStore.Images.Media.MIME_TYPE,
            )
            val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val sort = "${MediaStore.Images.Media.DATE_ADDED} DESC"
            val cursor = try {
                if (maxItems != null && android.os.Build.VERSION.SDK_INT >= 26) {
                    val args = android.os.Bundle().apply {
                        putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, sort)
                        putInt(ContentResolver.QUERY_ARG_LIMIT, maxItems.coerceAtLeast(0))
                    }
                    resolver.query(collection, projection, args, null)
                } else {
                    resolver.query(collection, projection, null, null, sort)
                }
            } catch (_: SecurityException) {
                null
            } ?: return@sequence
            cursor.use { c ->
                val idCol = c.getColumnIndex(MediaStore.Images.Media._ID)
                val nameCol = c.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val sizeCol = c.getColumnIndex(MediaStore.Images.Media.SIZE)
                val modifiedCol = c.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED)
                val mimeCol = c.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
                var count = 0
                while (c.moveToNext() && (maxItems == null || count < maxItems)) {
                    val id = if (idCol >= 0 && !c.isNull(idCol)) c.getLong(idCol) else continue
                    val uri = Uri.withAppendedPath(collection, id.toString()).toString()
                    yield(
                        ImageCandidate(
                            uri = uri,
                            displayName = if (nameCol >= 0 && !c.isNull(nameCol)) c.getString(nameCol).orEmpty() else "",
                            sizeBytes = if (sizeCol >= 0 && !c.isNull(sizeCol)) c.getLong(sizeCol) else 0L,
                            dateModifiedSeconds = if (modifiedCol >= 0 && !c.isNull(modifiedCol)) c.getLong(modifiedCol) else 0L,
                            mimeType = if (mimeCol >= 0 && !c.isNull(mimeCol)) c.getString(mimeCol) else null,
                        ),
                    )
                    count++
                }
            }
        }

        fun classify(value: String): MemoryCategory {
            val text = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "").lowercase()
            return when {
                PIX_TERMS.any(text::contains) -> MemoryCategory.PIX_RECEIPT
                BILL_TERMS.any(text::contains) -> MemoryCategory.BILL_BOLETO
                PASSWORD_TERMS.any(text::contains) -> MemoryCategory.PASSWORD_WIFI
                HEALTH_TERMS.any(text::contains) -> MemoryCategory.DOC_HEALTH
                else -> MemoryCategory.OTHER
            }
        }

        // The keyword dictionary covers names and Latin-script text across the supported locales.
        // The bundled ML Kit recognizer is Latin-script OCR; Arabic/Indic/CJK OCR is not claimed.
        private val PIX_TERMS = listOf(
            "pix", "comprovante", "recibo", "receipt", "transfer", "transferencia", "transaccion", "bukti", "pembayaran berhasil",
            "virement", "überweisung", "bonifico", "transferencia realizada", "transferencia bancaria", "перевод", "перевод выполнен",
            "支付成功", "转账", "振込", "送金", "이체", "송금", "লেনদেন", "টাকা পাঠানো", "تحويل", "تم التحويل",
            "\u092f\u0942\u092a\u0940\u0906\u0908", "\u092d\u0941\u0917\u0924\u093e\u0928 \u0938\u092b\u0932", "\u0930\u0938\u0940\u0926",
        )
        private val BILL_TERMS = listOf(
            "boleto", "fatura", "invoice", "bill payment", "bill", "tagihan", "factura", "facture", "rechnung", "fattura",
            "conta a pagar", "vencimento", "zahlung", "facture a payer", "счет", "квитанция за оплату", "账单", "請求書", "청구서", "বিল", "فاتورة",
            "\u092c\u093f\u0932", "\u091a\u093e\u0932\u093e\u0928",
        )
        private val PASSWORD_TERMS = listOf(
            "senha", "wifi", "wi-fi", "password", "passcode", "sandi", "kata sandi", "mot de passe", "passwort", "contraseña",
            "parola", "пароль", "密码", "パスワード", "비밀번호", "ওয়াইফাই", "ইন্টারনেট পাসওয়ার্ড", "كلمة المرور",
            "\u092a\u093e\u0938\u0935\u0930\u094d\u0921", "\u0935\u093e\u0908\u092b\u093e\u0908",
        )
        private val HEALTH_TERMS = listOf(
            "cpf", "rg", "receita", "prescription", "medical", "health", "consulta", "exame", "medical report", "ktp", "passport",
            "prescripcion", "receta medica", "ordonnance", "ärztliche verordnung", "ricetta", "рецепт", "病历", "処方箋", "처방전", "স্বাস্থ্য", "وصفة طبية",
            "\u0938\u094d\u0935\u093e\u0938\u094d\u0925\u094d\u092f", "\u091a\u093f\u0915\u093f\u0924\u094d\u0938\u093e", "\u0928\u0941\u0938\u094d\u0916\u093e",
        )
    }
}
