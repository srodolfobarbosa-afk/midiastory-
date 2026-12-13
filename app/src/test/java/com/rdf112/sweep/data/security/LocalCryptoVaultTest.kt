package com.rdf112.sweep.data.security

import com.rdf112.sweep.data.memory.DocumentIndexStore
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalCryptoVaultTest {

    private class InMemorySecureStore : SecureKeyValueBackingStore {
        val entries = linkedMapOf<String, String>()

        override fun getString(hashedKey: String): String? = entries[hashedKey]
        override fun putString(hashedKey: String, encryptedValue: String) {
            entries[hashedKey] = encryptedValue
        }
        override fun remove(hashedKey: String) {
            entries.remove(hashedKey)
        }
        override fun clear() {
            entries.clear()
        }
    }

    private fun newTestVault(): Triple<LocalCryptoVault, InMemorySecureStore, InMemorySecureStore> {
        val prefs = InMemorySecureStore()
        val creds = InMemorySecureStore()
        val vault = LocalCryptoVault.createForTesting(
            aeadEngine = JcaAes256GcmEngine(JcaAes256GcmEngine.generateRandom256BitKey()),
            sensitivePrefsStore = prefs,
            credentialsStore = creds,
        )
        return Triple(vault, prefs, creds)
    }

    @Test
    fun `encrypts Instant Memory with randomized IVs and enforces URI AAD binding`() {
        val (vault, _, _) = newTestVault()
        val uriA = "content://media/external/images/media/101"
        val uriB = "content://media/external/images/media/202"
        val ocrSecret = "Comprovante PIX R$ 1.250,00 - CPF 123.456.789-00 - Senha WiFi: Familia2026!"

        val cipher1 = vault.encryptInstantMemory(ocrSecret, uriA)
        val cipher2 = vault.encryptInstantMemory(ocrSecret, uriA)

        assertTrue(LocalCryptoVault.isEncryptedPayload(cipher1))
        assertNotEquals("Randomized AES-GCM IV must produce distinct ciphertexts", cipher1, cipher2)
        assertFalse(cipher1.contains("Familia2026"))
        assertFalse(cipher1.contains("123.456.789"))

        assertEquals(ocrSecret, vault.decryptInstantMemory(cipher1, uriA))
        assertEquals(ocrSecret, vault.decryptInstantMemory(cipher2, uriA))

        // Cross-URI substitution attack must fail closed to null
        assertNull(vault.decryptInstantMemory(cipher1, uriB))
    }

    @Test
    fun `fails closed to null when AES-256-GCM ciphertext or auth tag is tampered`() {
        val (vault, _, _) = newTestVault()
        val uri = "content://media/external/images/media/555"
        val encrypted = vault.encryptInstantMemory("Receita Médica Confidencial", uri)
        val rawBytes = Base64.getDecoder().decode(encrypted.removePrefix(LocalCryptoVault.ENCRYPTED_PREFIX))

        // Flip 1 bit in the authentication tag (last byte)
        rawBytes[rawBytes.lastIndex] = (rawBytes[rawBytes.lastIndex].toInt() xor 0x01).toByte()
        val tampered = LocalCryptoVault.ENCRYPTED_PREFIX + Base64.getEncoder().encodeToString(rawBytes)

        assertNull(vault.decryptInstantMemory(tampered, uri))
        assertNull(vault.decryptInstantMemory("plaintext_without_prefix", uri))
        assertNull(vault.decryptInstantMemory("enc:v1:@@@invalid_base64@@@", uri))
    }

    @Test
    fun `protects sensitive preferences with SHA-256 hashed keys and AES-256-GCM values`() {
        val (vault, prefsBacking, _) = newTestVault()

        vault.putSensitiveString("user_private_note", "segredo-local-99")
        vault.putSensitiveBoolean("shield_opt_in", true)
        vault.putSensitiveLong("last_alert_epoch", 1_765_550_123_456L)

        // Raw key names and raw plaintext values must NEVER appear in the backing store
        assertFalse(prefsBacking.entries.keys.any { it.contains("user_private_note") })
        assertFalse(prefsBacking.entries.values.any { it.contains("segredo-local-99") })

        assertEquals("segredo-local-99", vault.getSensitiveString("user_private_note"))
        assertTrue(vault.getSensitiveBoolean("shield_opt_in"))
        assertEquals(1_765_550_123_456L, vault.getSensitiveLong("last_alert_epoch"))

        vault.removeSensitivePreference("user_private_note")
        assertNull(vault.getSensitiveString("user_private_note"))
    }

    @Test
    fun `protects scoped credentials and redacts secrets from toString to prevent Logcat leaks`() {
        val (vault, _, credsBacking) = newTestVault()
        val rawToken = "ya29.a0AfH6SMBxSuperSecretOAuthTokenValue"

        vault.putCredential("google_workspace", "account_primary", rawToken)
        assertTrue(vault.hasCredential("google_workspace", "account_primary"))
        assertFalse(vault.hasCredential("google_workspace", "other_account"))
        assertFalse(credsBacking.entries.values.any { it.contains(rawToken) })

        val secret = vault.getCredential("google_workspace", "account_primary")
        assertNotNull(secret)
        assertEquals("RedactedSecret([REDACTED])", secret.toString())
        assertFalse(vault.toString().contains(rawToken))
        assertEquals(rawToken, secret?.expose())

        vault.deleteCredential("google_workspace", "account_primary")
        assertNull(vault.getCredential("google_workspace", "account_primary"))
    }

    @Test
    fun `DocumentIndexStore storage codecs keep plaintext column empty and match accent-insensitive queries`() {
        val (vault, _, _) = newTestVault()
        val uri = "content://media/external/images/media/777"
        val ocrBody = "Transferência PIX enviada - Chave Secreta 998877"

        val (plainCol, encryptedCol) = DocumentIndexStore.encodeStoredTextColumns(
            vault = vault,
            mediaUri = uri,
            plaintext = ocrBody,
        )
        assertEquals("Plaintext SQLite column must remain empty", "", plainCol)
        assertTrue(LocalCryptoVault.isEncryptedPayload(encryptedCol))
        assertFalse(encryptedCol.contains("998877"))

        val decoded = DocumentIndexStore.decodeStoredTextColumns(
            vault = vault,
            mediaUri = uri,
            legacyPlain = plainCol,
            encryptedPayload = encryptedCol,
        )
        assertEquals(ocrBody, decoded)
        assertTrue(DocumentIndexStore.matchesQueryTokens("comprovante.png", decoded, "transferencia 998877"))
        assertFalse(DocumentIndexStore.matchesQueryTokens("comprovante.png", decoded, "inexistente"))

        // Tampered or mismatched URI fails closed to empty string instead of crashing
        val wrongUriDecoded = DocumentIndexStore.decodeStoredTextColumns(
            vault = vault,
            mediaUri = "content://media/external/images/media/999",
            legacyPlain = "",
            encryptedPayload = encryptedCol,
        )
        assertEquals("", wrongUriDecoded)
    }
}
