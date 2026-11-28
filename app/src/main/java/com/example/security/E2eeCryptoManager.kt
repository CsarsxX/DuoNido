package com.example.security

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedPayload(
    val ciphertextB64: String,
    val ivB64: String
)

data class DecryptedMessageBody(
    val text: String,
    val photoBase64: String?
)

/**
 * Client-side End-to-End Encryption manager using ECDH (secp256r1 / P-256)
 * key agreement + SHA-256 domain-separated key derivation + AES-256-GCM.
 */
class E2eeCryptoManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    fun getOrCreateKeyPair(uid: String): KeyPair {
        val privKeyB64 = prefs.getString("priv_$uid", null)
        val pubKeyB64 = prefs.getString("pub_$uid", null)
        if (!privKeyB64.isNullOrBlank() && !pubKeyB64.isNullOrBlank()) {
            try {
                val kf = KeyFactory.getInstance("EC")
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(Base64.decode(privKeyB64, Base64.NO_WRAP)))
                val pub = kf.generatePublic(X509EncodedKeySpec(Base64.decode(pubKeyB64, Base64.NO_WRAP)))
                return KeyPair(pub, priv)
            } catch (_: Exception) {
                // Regenerate if stored key material is corrupted
            }
        }
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val pair = kpg.generateKeyPair()
        val encodedPriv = Base64.encodeToString(pair.private.encoded, Base64.NO_WRAP)
        val encodedPub = Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP)
        prefs.edit()
            .putString("priv_$uid", encodedPriv)
            .putString("pub_$uid", encodedPub)
            .apply()
        return pair
    }

    fun getPublicKeyB64(uid: String): String {
        val pair = getOrCreateKeyPair(uid)
        return Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP)
    }

    fun deriveDuoKey(myUid: String, partnerUid: String, partnerPubB64: String): SecretKey? {
        return try {
            val pair = getOrCreateKeyPair(myUid)
            val partnerPub = decodePublicKey(partnerPubB64) ?: return null
            val sharedSecret = performEcdh(pair.private, partnerPub)
            val sortedUids = listOf(myUid, partnerUid).sorted().joinToString(":")
            deriveAesKey(sharedSecret, "duonido-e2ee-v1:$sortedUids")
        } catch (_: Exception) {
            null
        }
    }

    fun deriveSoloKey(myUid: String): SecretKey {
        val pair = getOrCreateKeyPair(myUid)
        val sharedSecret = performEcdh(pair.private, pair.public)
        return deriveAesKey(sharedSecret, "duonido-solo-v1:$myUid")
    }

    fun encryptMessageBody(text: String, photoBase64: String?, key: SecretKey): EncryptedPayload {
        val json = JSONObject().apply {
            put("t", text)
            if (!photoBase64.isNullOrBlank()) {
                put("p", photoBase64)
            }
        }.toString()
        return encryptBytes(json.toByteArray(Charsets.UTF_8), key)
    }

    fun decryptMessageBody(ciphertextB64: String, ivB64: String, key: SecretKey): DecryptedMessageBody? {
        val plainBytes = decryptBytes(ciphertextB64, ivB64, key) ?: return null
        return try {
            val obj = JSONObject(String(plainBytes, Charsets.UTF_8))
            DecryptedMessageBody(
                text = obj.optString("t", ""),
                photoBase64 = obj.optString("p", "").ifBlank { null }
            )
        } catch (_: Exception) {
            null
        }
    }

    fun encryptString(plainText: String, key: SecretKey): EncryptedPayload {
        return encryptBytes(plainText.toByteArray(Charsets.UTF_8), key)
    }

    fun decryptString(ciphertextB64: String, ivB64: String, key: SecretKey): String? {
        val plainBytes = decryptBytes(ciphertextB64, ivB64, key) ?: return null
        return String(plainBytes, Charsets.UTF_8)
    }

    fun computeSafetyFingerprint(pubKeyA: String?, pubKeyB: String?): String {
        if (pubKeyA.isNullOrBlank() || pubKeyB.isNullOrBlank()) return "PENDIENTE"
        val sorted = listOf(pubKeyA, pubKeyB).sorted().joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256").digest(sorted.toByteArray(Charsets.UTF_8))
        return digest.take(12).chunked(2).joinToString(" ") { bytes ->
            bytes.joinToString("") { "%02X".format(it) }
        }
    }

    private fun decodePublicKey(b64: String): PublicKey? {
        return try {
            val bytes = Base64.decode(b64, Base64.NO_WRAP)
            KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes))
        } catch (_: Exception) {
            null
        }
    }

    private fun performEcdh(privateKey: PrivateKey, publicKey: PublicKey): ByteArray {
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(privateKey)
        agreement.doPhase(publicKey, true)
        return agreement.generateSecret()
    }

    private fun deriveAesKey(sharedSecret: ByteArray, contextInfo: String): SecretKey {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(sharedSecret)
        digest.update(contextInfo.toByteArray(Charsets.UTF_8))
        val keyBytes = digest.digest()
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun encryptBytes(plainBytes: ByteArray, key: SecretKey): EncryptedPayload {
        val iv = ByteArray(GCM_IV_LENGTH)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plainBytes)
        return EncryptedPayload(
            ciphertextB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
            ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        )
    }

    private fun decryptBytes(ciphertextB64: String, ivB64: String, key: SecretKey): ByteArray? {
        return try {
            val cipherBytes = Base64.decode(ciphertextB64, Base64.NO_WRAP)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(cipherBytes)
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val PREFS_NAME = "duonido_e2ee_keys"
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_BITS = 128
    }
}
