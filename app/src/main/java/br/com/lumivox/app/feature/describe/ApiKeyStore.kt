package br.com.lumivox.app.feature.describe

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Tira os espaços que vêm ao colar. Retorna null se não puder ser uma chave. */
internal fun cleanApiKey(value: String): String? = value
    .filterNot { it.isWhitespace() }
    .takeIf { key -> key.length in 20..500 && key.all { it in '!'..'~' } }

/**
 * Guarda a chave do Gemini cifrada por uma chave que nunca sai do cofre do Android,
 * e fora do backup automático.
 */
class ApiKeyStore(context: Context) {

    private val file = File(context.noBackupFilesDir, "gemini.chave")

    fun load(): String? {
        if (!file.exists()) return null
        return guarded {
            val bytes = file.readBytes()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, bytes, 0, IV_LENGTH)
            )
            cipher.doFinal(bytes, IV_LENGTH, bytes.size - IV_LENGTH).decodeToString()
        }
    }

    fun save(key: String): Boolean = guarded {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        check(cipher.iv.size == IV_LENGTH)
        file.writeBytes(cipher.iv + cipher.doFinal(key.toByteArray()))
        true
    } ?: false

    fun delete(): Boolean = !file.exists() || file.delete()

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(
            ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
            .apply { init(spec) }
            .generateKey()
    }

    private fun <T> guarded(block: () -> T): T? = try {
        block()
    } catch (error: GeneralSecurityException) {
        null
    } catch (error: IOException) {
        null
    } catch (error: RuntimeException) {
        // Alguns aparelhos lançam erros próprios quando o cofre falha.
        null
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "lumivox-gemini"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LENGTH = 12
    }
}
