package com.lcontrol.finanzas.database

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Clave de SQLCipher: 32 bytes aleatorios generados en el primer arranque, guardados cifrados
 * (AES-GCM) con una clave no exportable del Android Keystore en noBackupFilesDir.
 * Room por sí solo NO cifra la base de datos; el cifrado lo aporta SQLCipher con esta clave.
 */
@Singleton
class ProveedorClaveBaseDatos @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val archivo get() = AtomicFile(File(context.noBackupFilesDir, ARCHIVO))

    @Synchronized
    fun obtenerClave(): ByteArray {
        val llave = obtenerOCrearLlaveKeystore()
        val existente = File(context.noBackupFilesDir, ARCHIVO)
        if (existente.exists()) {
            val datos = archivo.readFully()
            val iv = datos.copyOfRange(0, IV_BYTES)
            val cifrado = datos.copyOfRange(IV_BYTES, datos.size)
            val cipher = Cipher.getInstance(TRANSFORMACION)
            cipher.init(Cipher.DECRYPT_MODE, llave, GCMParameterSpec(TAG_BITS, iv))
            return cipher.doFinal(cifrado)
        }
        val clave = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMACION)
        cipher.init(Cipher.ENCRYPT_MODE, llave)
        val salida = cipher.iv + cipher.doFinal(clave)
        val f = archivo
        val stream = f.startWrite()
        try {
            stream.write(salida)
            f.finishWrite(stream)
        } catch (e: Exception) {
            f.failWrite(stream)
            throw e
        }
        return clave
    }

    private fun obtenerOCrearLlaveKeystore(): SecretKey {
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
        const val ALIAS = "lcontrol_db_key"
        const val ARCHIVO = "lcontrol_db.key"
        const val TRANSFORMACION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
