package com.lcontrol.finanzas.data.asistente

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Token de instalación del servicio LControl AI, cifrado con AES-GCM y una clave no exportable
 * del Android Keystore (mismo esquema que ProveedorClaveBaseDatos), en noBackupFilesDir.
 * No es la clave de Anthropic: esa nunca llega al dispositivo.
 */
interface AlmacenToken {
    fun leer(): String?
    fun guardar(token: String)
    fun borrar()
}

@Singleton
class AlmacenTokenAsistente @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : AlmacenToken {

    private val archivo get() = File(context.noBackupFilesDir, ARCHIVO)

    @Synchronized
    override fun leer(): String? {
        if (!archivo.exists()) return null
        return runCatching {
            val datos = AtomicFile(archivo).readFully()
            val cipher = Cipher.getInstance(TRANSFORMACION)
            cipher.init(Cipher.DECRYPT_MODE, llave(), GCMParameterSpec(TAG_BITS, datos.copyOfRange(0, IV_BYTES)))
            cipher.doFinal(datos.copyOfRange(IV_BYTES, datos.size)).decodeToString()
        }.getOrElse {
            // Clave del Keystore perdida o archivo dañado: se registra de nuevo.
            borrar()
            null
        }
    }

    @Synchronized
    override fun guardar(token: String) {
        val cipher = Cipher.getInstance(TRANSFORMACION)
        cipher.init(Cipher.ENCRYPT_MODE, llave())
        val salida = cipher.iv + cipher.doFinal(token.encodeToByteArray())
        val f = AtomicFile(archivo)
        val stream = f.startWrite()
        try {
            stream.write(salida)
            f.finishWrite(stream)
        } catch (e: Exception) {
            f.failWrite(stream)
            throw e
        }
    }

    @Synchronized
    override fun borrar() {
        AtomicFile(archivo).delete()
    }

    private fun llave(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generador.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generador.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "lcontrol_ai_token_key"
        const val ARCHIVO = "lcontrol_ai.token"
        const val TRANSFORMACION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
