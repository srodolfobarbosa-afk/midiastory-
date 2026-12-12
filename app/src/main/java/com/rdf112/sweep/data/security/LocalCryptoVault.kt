package com.rdf112.sweep.data.security

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.MessageDigest
import java.security.ProviderException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Redacted container for decrypted credentials so accidental string formatting or crash stack
 * traces never print secret material to Logcat.
 */
class RedactedSecret(private val rawValue: String) {
    fun expose(): String = rawValue

    override fun toString(): String = "RedactedSecret([REDACTED])"

    override fun equals(other: Any?): Boolean =
        other is RedactedSecret && MessageDigest.isEqual(
            rawValue.toByteArray(StandardCharsets.UTF_8),
            other.rawValue.toByteArray(StandardCharsets.UTF_8),
        )

    override fun hashCode(): Int = 31
}

interface SecureKeyValueBackingStore {
    fun getString(hashedKey: String): String?
    fun putString(hashedKey: String, encryptedValue: String)
    fun remove(hashedKey: String)
    fun clear()
}

class SharedPrefsKeyValueBackingStore(
    private val prefs: SharedPreferences,
) : SecureKeyValueBackingStore {
    override fun getString(hashedKey: String): String? = prefs.getString(hashedKey, null)

    override fun putString(hashedKey: String, encryptedValue: String) {
        prefs.edit().putString(hashedKey, encryptedValue).apply()
    }

    override fun remove(hashedKey: String) {
        prefs.edit().remove(hashedKey).apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }
}

/**
 * Pure AES-256-GCM AEAD provider interface so production uses Android Keystore (StrongBox/TEE)
 * envelope encryption while JVM unit tests can exercise real 256-bit AES-GCM crypto deterministically.
 */
interface VaultAeadEngine {
    val isHardwareStrongBoxAttempted: Boolean
    fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray
    fun decrypt(envelope: ByteArray, associatedData: ByteArray): ByteArray?
}

/**
 * Pure JCA AES-256-GCM implementation (`AES/GCM/NoPadding`, 128-bit auth tag, 96-bit fresh IV).
 */
class JcaAes256GcmEngine(
    private val dataEncryptionKey: SecretKey,
    override val isHardwareStrongBoxAttempted: Boolean = false,
    private val secureRandom: SecureRandom = SecureRandom(),
) : VaultAeadEngine {

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray {
        val iv = ByteArray(GCM_IV_LENGTH_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, dataEncryptionKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        if (associatedData.isNotEmpty()) {
            cipher.updateAAD(associatedData)
        }
        val cipherBytes = cipher.doFinal(plaintext)
        return ByteBuffer.allocate(2 + iv.size + cipherBytes.size)
            .put(WIRE_VERSION_V1)
            .put(iv.size.toByte())
            .put(iv)
            .put(cipherBytes)
            .array()
    }

    override fun decrypt(envelope: ByteArray, associatedData: ByteArray): ByteArray? {
        if (envelope.size < 2 + GCM_IV_LENGTH_BYTES + GCM_TAG_LENGTH_BYTES) return null
        val version = envelope[0]
        if (version != WIRE_VERSION_V1) return null
        val ivLength = envelope[1].toInt() and 0xFF
        if (ivLength != GCM_IV_LENGTH_BYTES || envelope.size < 2 + ivLength + GCM_TAG_LENGTH_BYTES) {
            return null
        }
        val iv = envelope.copyOfRange(2, 2 + ivLength)
        val cipherBytes = envelope.copyOfRange(2 + ivLength, envelope.size)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, dataEncryptionKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            if (associatedData.isNotEmpty()) {
                cipher.updateAAD(associatedData)
            }
            cipher.doFinal(cipherBytes)
        } catch (_: GeneralSecurityException) {
            // Zero Logcat leakage: never log keys, IVs, AAD, or ciphertext details on auth failure.
            null
        } catch (_: RuntimeException) {
            null
        }
    }

    companion object {
        const val TRANSFORMATION: String = "AES/GCM/NoPadding"
        const val AES_KEY_SIZE_BITS: Int = 256
        const val AES_KEY_SIZE_BYTES: Int = 32
        const val GCM_IV_LENGTH_BYTES: Int = 12
        const val GCM_TAG_LENGTH_BITS: Int = 128
        const val GCM_TAG_LENGTH_BYTES: Int = 16
        const val WIRE_VERSION_V1: Byte = 0x01

        fun generateRandom256BitKey(random: SecureRandom = SecureRandom()): SecretKey {
            val raw = ByteArray(AES_KEY_SIZE_BYTES)
            random.nextBytes(raw)
            return try {
                SecretKeySpec(raw, "AES")
            } finally {
                raw.fill(0)
            }
        }
    }
}

/**
 * Hardware-rooted envelope engine:
 * 1. Generates/loads a non-exportable 256-bit AES-GCM Key Encryption Key (KEK) in Android Keystore,
 *    preferring StrongBox (`FEATURE_STRONGBOX_KEYSTORE`) and falling back cleanly to TEE.
 * 2. Wraps a 256-bit Data Encryption Key (DEK) stored exclusively in `Context.noBackupFilesDir`
 *    (excluded from Cloud Backup and Device Transfer).
 * 3. Performs fast in-process AES-256-GCM operations with the unwrapped DEK without Binder bottlenecks.
 */
class AndroidKeystoreEnvelopeEngine(
    context: Context,
) : VaultAeadEngine {
    private val appContext = context.applicationContext
    private val lock = Any()
    private val wrappedDekFile = File(appContext.noBackupFilesDir, WRAPPED_DEK_FILENAME)

    @Volatile
    private var cachedDelegate: JcaAes256GcmEngine? = null

    @Volatile
    private var strongBoxRequested: Boolean = false

    override val isHardwareStrongBoxAttempted: Boolean
        get() {
            ensureDelegate()
            return strongBoxRequested
        }

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray =
        ensureDelegate().encrypt(plaintext, associatedData)

    override fun decrypt(envelope: ByteArray, associatedData: ByteArray): ByteArray? =
        ensureDelegate().decrypt(envelope, associatedData)

    private fun ensureDelegate(): JcaAes256GcmEngine {
        cachedDelegate?.let { return it }
        synchronized(lock) {
            cachedDelegate?.let { return it }
            val engine = loadOrCreateEnvelopeDelegate()
            cachedDelegate = engine
            return engine
        }
    }

    private fun loadOrCreateEnvelopeDelegate(): JcaAes256GcmEngine {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply { load(null) }
        val kek = getOrCreateMasterKey(keyStore)

        if (wrappedDekFile.isFile) {
            val unwrapped = runCatching { unwrapDekFromDisk(kek) }.getOrNull()
            if (unwrapped != null && unwrapped.encoded.size == JcaAes256GcmEngine.AES_KEY_SIZE_BYTES) {
                return JcaAes256GcmEngine(unwrapped, isHardwareStrongBoxAttempted = strongBoxRequested)
            }
        }

        // Either first launch or Keystore key was invalidated/reset by OS lockscreen change:
        // rotate cleanly instead of crashing the application.
        val freshKek = runCatching {
            if (!keyStore.containsAlias(KEYSTORE_MASTER_ALIAS)) getOrCreateMasterKey(keyStore) else kek
        }.getOrElse {
            runCatching { keyStore.deleteEntry(KEYSTORE_MASTER_ALIAS) }
            createMasterKey()
        }

        val freshDek = JcaAes256GcmEngine.generateRandom256BitKey()
        wrapDekToDisk(freshKek, freshDek)
        return JcaAes256GcmEngine(freshDek, isHardwareStrongBoxAttempted = strongBoxRequested)
    }

    private fun getOrCreateMasterKey(keyStore: KeyStore): SecretKey {
        val existing = runCatching {
            (keyStore.getEntry(KEYSTORE_MASTER_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        }.getOrNull()
        if (existing != null) {
            strongBoxRequested = hasStrongBoxFeature()
            return existing
        }
        return createMasterKey()
    }

    private fun createMasterKey(): SecretKey {
        val tryStrongBox = hasStrongBoxFeature()
        strongBoxRequested = tryStrongBox
        if (tryStrongBox) {
            try {
                return generateKeystoreAesKey(useStrongBox = true)
            } catch (_: StrongBoxUnavailableException) {
                // Fallback transparently to hardware TEE when StrongBox slots are unavailable.
            } catch (_: ProviderException) {
                // Some OEMs throw ProviderException when StrongBox is advertised but unsupported.
            } catch (_: GeneralSecurityException) {
                // Fallback to standard TEE Keystore.
            }
        }
        return generateKeystoreAesKey(useStrongBox = false)
    }

    private fun generateKeystoreAesKey(useStrongBox: Boolean): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_MASTER_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(JcaAes256GcmEngine.AES_KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .setIsStrongBoxBacked(useStrongBox)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun wrapDekToDisk(kek: SecretKey, dek: SecretKey) {
        val dekBytes = dek.encoded
        try {
            val cipher = Cipher.getInstance(JcaAes256GcmEngine.TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, kek)
            cipher.updateAAD(DEK_WRAP_AAD)
            val iv = cipher.iv
            val wrapped = cipher.doFinal(dekBytes)
            val payload = ByteBuffer.allocate(2 + iv.size + wrapped.size)
                .put(JcaAes256GcmEngine.WIRE_VERSION_V1)
                .put(iv.size.toByte())
                .put(iv)
                .put(wrapped)
                .array()

            wrappedDekFile.parentFile?.mkdirs()
            val tempFile = File(wrappedDekFile.parentFile, "$WRAPPED_DEK_FILENAME.tmp")
            tempFile.writeBytes(payload)
            if (!tempFile.renameTo(wrappedDekFile)) {
                wrappedDekFile.writeBytes(payload)
                tempFile.delete()
            }
        } finally {
            dekBytes.fill(0)
        }
    }

    private fun unwrapDekFromDisk(kek: SecretKey): SecretKey? {
        val payload = wrappedDekFile.readBytes()
        if (payload.size < 2 + JcaAes256GcmEngine.GCM_IV_LENGTH_BYTES + JcaAes256GcmEngine.GCM_TAG_LENGTH_BYTES) {
            return null
        }
        if (payload[0] != JcaAes256GcmEngine.WIRE_VERSION_V1) return null
        val ivLen = payload[1].toInt() and 0xFF
        if (ivLen <= 0 || payload.size <= 2 + ivLen + JcaAes256GcmEngine.GCM_TAG_LENGTH_BYTES) return null

        val iv = payload.copyOfRange(2, 2 + ivLen)
        val wrapped = payload.copyOfRange(2 + ivLen, payload.size)
        val cipher = Cipher.getInstance(JcaAes256GcmEngine.TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, kek, GCMParameterSpec(JcaAes256GcmEngine.GCM_TAG_LENGTH_BITS, iv))
        cipher.updateAAD(DEK_WRAP_AAD)
        val rawDek = cipher.doFinal(wrapped)
        return try {
            if (rawDek.size != JcaAes256GcmEngine.AES_KEY_SIZE_BYTES) null else SecretKeySpec(rawDek, "AES")
        } finally {
            rawDek.fill(0)
        }
    }

    private fun hasStrongBoxFeature(): Boolean =
        appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)

    companion object {
        private const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEYSTORE_MASTER_ALIAS = "midiastore_local_vault_kek_v1"
        private const val WRAPPED_DEK_FILENAME = "midiastore_vault_dek_v1.bin"
        private val DEK_WRAP_AAD = "midiastore:dek:wrap:v1".toByteArray(StandardCharsets.UTF_8)
    }
}

/**
 * Local cryptographic vault (`AES-256-GCM` + Android Keystore TEE/StrongBox) protecting:
 * 1. Memória Instantânea (on-device OCR document payloads in SQLite).
 * 2. Sensitive preferences (hashed keys + AEAD values bound to key context).
 * 3. Future credentials (scoped provider/account tokens wrapped in [RedactedSecret]).
 *
 * Security invariants:
 * - Backup disabled (`allowBackup="false"`, `noBackupFilesDir`, and `data_extraction_rules.xml`).
 * - Zero Logcat output of keys, IVs, plaintext, URIs, or credential values.
 */
class LocalCryptoVault internal constructor(
    private val aeadEngine: VaultAeadEngine,
    private val sensitivePrefsStore: SecureKeyValueBackingStore,
    private val credentialsStore: SecureKeyValueBackingStore,
) {
    val isStrongBoxAttempted: Boolean
        get() = aeadEngine.isHardwareStrongBoxAttempted

    /**
     * Encrypts extracted OCR text for Memória Instantânea, binding [mediaUri] as GCM AAD
     * so ciphertexts cannot be swapped across different media records.
     */
    fun encryptInstantMemory(plaintext: String, mediaUri: String): String {
        if (plaintext.isEmpty()) return ""
        val aad = "instant_memory:$mediaUri".toByteArray(StandardCharsets.UTF_8)
        val cipherBytes = aeadEngine.encrypt(plaintext.toByteArray(StandardCharsets.UTF_8), aad)
        return ENCRYPTED_PREFIX + Base64.getEncoder().encodeToString(cipherBytes)
    }

    /**
     * Decrypts Memória Instantânea text. Fails closed to `null` if tampered, wrong URI AAD, or corrupted.
     */
    fun decryptInstantMemory(storedPayload: String, mediaUri: String): String? {
        if (storedPayload.isEmpty()) return ""
        if (!isEncryptedPayload(storedPayload)) return null
        val encoded = storedPayload.removePrefix(ENCRYPTED_PREFIX)
        val rawEnvelope = try {
            Base64.getDecoder().decode(encoded)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val aad = "instant_memory:$mediaUri".toByteArray(StandardCharsets.UTF_8)
        val plainBytes = aeadEngine.decrypt(rawEnvelope, aad) ?: return null
        return String(plainBytes, StandardCharsets.UTF_8)
    }

    fun putSensitiveString(key: String, value: String) {
        require(key.isNotBlank()) { "Preference key must not be blank" }
        val aad = "sensitive_pref:$key".toByteArray(StandardCharsets.UTF_8)
        val cipherBytes = aeadEngine.encrypt(value.toByteArray(StandardCharsets.UTF_8), aad)
        val payload = ENCRYPTED_PREFIX + Base64.getEncoder().encodeToString(cipherBytes)
        sensitivePrefsStore.putString(hashKey("pref", key), payload)
    }

    fun getSensitiveString(key: String, defaultValue: String? = null): String? {
        if (key.isBlank()) return defaultValue
        val stored = sensitivePrefsStore.getString(hashKey("pref", key)) ?: return defaultValue
        if (!isEncryptedPayload(stored)) return defaultValue
        val rawEnvelope = try {
            Base64.getDecoder().decode(stored.removePrefix(ENCRYPTED_PREFIX))
        } catch (_: IllegalArgumentException) {
            return defaultValue
        }
        val aad = "sensitive_pref:$key".toByteArray(StandardCharsets.UTF_8)
        val plainBytes = aeadEngine.decrypt(rawEnvelope, aad) ?: return defaultValue
        return String(plainBytes, StandardCharsets.UTF_8)
    }

    fun putSensitiveBoolean(key: String, value: Boolean) {
        putSensitiveString(key, if (value) "1" else "0")
    }

    fun getSensitiveBoolean(key: String, defaultValue: Boolean = false): Boolean =
        when (getSensitiveString(key)) {
            "1" -> true
            "0" -> false
            else -> defaultValue
        }

    fun putSensitiveLong(key: String, value: Long) {
        putSensitiveString(key, value.toString())
    }

    fun getSensitiveLong(key: String, defaultValue: Long = 0L): Long =
        getSensitiveString(key)?.toLongOrNull() ?: defaultValue

    fun removeSensitivePreference(key: String) {
        if (key.isBlank()) return
        sensitivePrefsStore.remove(hashKey("pref", key))
    }

    fun clearSensitivePreferences() {
        sensitivePrefsStore.clear()
    }

    /**
     * Stores an encrypted credential scoped to [providerId] and [accountId].
     */
    fun putCredential(providerId: String, accountId: String, secretValue: String) {
        require(providerId.isNotBlank() && accountId.isNotBlank()) { "Credential scope must not be blank" }
        val scope = "$providerId:$accountId"
        val aad = "credential:$scope".toByteArray(StandardCharsets.UTF_8)
        val cipherBytes = aeadEngine.encrypt(secretValue.toByteArray(StandardCharsets.UTF_8), aad)
        val payload = ENCRYPTED_PREFIX + Base64.getEncoder().encodeToString(cipherBytes)
        credentialsStore.putString(hashKey("cred", scope), payload)
    }

    /**
     * Reads a scoped credential wrapped in [RedactedSecret] to prevent accidental Logcat exposure.
     */
    fun getCredential(providerId: String, accountId: String): RedactedSecret? {
        if (providerId.isBlank() || accountId.isBlank()) return null
        val scope = "$providerId:$accountId"
        val stored = credentialsStore.getString(hashKey("cred", scope)) ?: return null
        if (!isEncryptedPayload(stored)) return null
        val rawEnvelope = try {
            Base64.getDecoder().decode(stored.removePrefix(ENCRYPTED_PREFIX))
        } catch (_: IllegalArgumentException) {
            return null
        }
        val aad = "credential:$scope".toByteArray(StandardCharsets.UTF_8)
        val plainBytes = aeadEngine.decrypt(rawEnvelope, aad) ?: return null
        return try {
            RedactedSecret(String(plainBytes, StandardCharsets.UTF_8))
        } finally {
            plainBytes.fill(0)
        }
    }

    fun hasCredential(providerId: String, accountId: String): Boolean =
        getCredential(providerId, accountId) != null

    fun deleteCredential(providerId: String, accountId: String) {
        if (providerId.isBlank() || accountId.isBlank()) return
        credentialsStore.remove(hashKey("cred", "$providerId:$accountId"))
    }

    fun clearAllCredentials() {
        credentialsStore.clear()
    }

    override fun toString(): String = "LocalCryptoVault([PROTECTED])"

    companion object {
        const val ENCRYPTED_PREFIX: String = "enc:v1:"
        private const val SENSITIVE_PREFS_FILE = "midiastore_vault_secure_prefs"
        private const val CREDENTIALS_PREFS_FILE = "midiastore_vault_credentials_prefs"

        @Volatile
        private var instance: LocalCryptoVault? = null

        fun isEncryptedPayload(value: String?): Boolean =
            value != null && value.startsWith(ENCRYPTED_PREFIX) && value.length > ENCRYPTED_PREFIX.length

        fun getInstance(context: Context): LocalCryptoVault {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: buildAndroidVault(context.applicationContext).also { instance = it }
            }
        }

        private fun buildAndroidVault(appContext: Context): LocalCryptoVault {
            val engine = AndroidKeystoreEnvelopeEngine(appContext)
            val sensitivePrefs = appContext.getSharedPreferences(SENSITIVE_PREFS_FILE, Context.MODE_PRIVATE)
            val credentialPrefs = appContext.getSharedPreferences(CREDENTIALS_PREFS_FILE, Context.MODE_PRIVATE)
            return LocalCryptoVault(
                aeadEngine = engine,
                sensitivePrefsStore = SharedPrefsKeyValueBackingStore(sensitivePrefs),
                credentialsStore = SharedPrefsKeyValueBackingStore(credentialPrefs),
            )
        }

        internal fun createForTesting(
            aeadEngine: VaultAeadEngine = JcaAes256GcmEngine(JcaAes256GcmEngine.generateRandom256BitKey()),
            sensitivePrefsStore: SecureKeyValueBackingStore,
            credentialsStore: SecureKeyValueBackingStore,
        ): LocalCryptoVault = LocalCryptoVault(
            aeadEngine = aeadEngine,
            sensitivePrefsStore = sensitivePrefsStore,
            credentialsStore = credentialsStore,
        )

        internal fun hashKey(domain: String, logicalKey: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("$domain:$logicalKey".toByteArray(StandardCharsets.UTF_8))
            val sb = StringBuilder(domain.length + 1 + digest.size * 2)
            sb.append(domain).append('_')
            for (b in digest) {
                sb.append(HEX_CHARS[(b.toInt() ushr 4) and 0x0F])
                sb.append(HEX_CHARS[b.toInt() and 0x0F])
            }
            return sb.toString()
        }

        private val HEX_CHARS = "0123456789abcdef".toCharArray()
    }
}
