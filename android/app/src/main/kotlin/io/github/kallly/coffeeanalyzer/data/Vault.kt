package io.github.kallly.coffeeanalyzer.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Chiffre le code d'accès avant de l'écrire. */
interface Vault {
    fun seal(text: String): String
    /** Null si illisible, par exemple après un changement de téléphone. */
    fun open(sealed: String): String?
}

/** Clé gardée par le téléphone, impossible à extraire. */
class KeystoreVault : Vault {
    private fun key(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build(),
            )
        }.generateKey()
    }

    override fun seal(text: String): String {
        val c = Cipher.getInstance(MODE).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.getEncoder().encodeToString(c.iv + c.doFinal(text.encodeToByteArray()))
    }

    override fun open(sealed: String): String? = runCatching {
        val b = Base64.getDecoder().decode(sealed)
        val c = Cipher.getInstance(MODE).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, IV)) }
        c.doFinal(b, IV, b.size - IV).decodeToString()
    }.getOrNull()

    private companion object { const val STORE = "AndroidKeyStore"; const val ALIAS = "server-code"; const val MODE = "AES/GCM/NoPadding"; const val IV = 12 }
}
