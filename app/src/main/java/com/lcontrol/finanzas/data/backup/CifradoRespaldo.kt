package com.lcontrol.finanzas.data.backup

import com.lcontrol.finanzas.domain.model.ErrorNegocio
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cifrado del archivo .lcbak: AES-256-GCM con clave derivada de la contraseña (PBKDF2-HMAC-SHA256).
 * Formato: "LCBAK" | versión (1 byte) | iteraciones (int) | sal (16) | IV (12) | datos cifrados + etiqueta GCM.
 * La cabecera va como datos autenticados: si alguien la altera, el descifrado falla.
 */
object CifradoRespaldo {
    private val MAGIA = "LCBAK".toByteArray(Charsets.US_ASCII)
    private const val VERSION: Byte = 1
    const val ITERACIONES = 210_000
    private const val LARGO_SAL = 16
    private const val LARGO_IV = 12
    private const val LARGO_CABECERA = 5 + 1 + 4 + LARGO_SAL + LARGO_IV

    fun cifrar(plano: ByteArray, contrasena: CharArray, iteraciones: Int = ITERACIONES): ByteArray {
        val azar = SecureRandom()
        val sal = ByteArray(LARGO_SAL).also(azar::nextBytes)
        val iv = ByteArray(LARGO_IV).also(azar::nextBytes)
        val cabecera = ByteBuffer.allocate(LARGO_CABECERA).put(MAGIA).put(VERSION).putInt(iteraciones).put(sal).put(iv).array()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, clave(contrasena, sal, iteraciones), GCMParameterSpec(128, iv))
        cipher.updateAAD(cabecera)
        return cabecera + cipher.doFinal(plano)
    }

    fun descifrar(datos: ByteArray, contrasena: CharArray): ByteArray {
        if (datos.size <= LARGO_CABECERA || !datos.copyOfRange(0, 5).contentEquals(MAGIA)) {
            throw ErrorNegocio("El archivo no es un respaldo de LControlGasto")
        }
        val b = ByteBuffer.wrap(datos)
        b.position(5)
        if (b.get() != VERSION) throw ErrorNegocio("Este respaldo es de una versión más nueva de la app. Actualízala primero.")
        val iteraciones = b.int
        if (iteraciones !in 10_000..5_000_000) throw ErrorNegocio("El respaldo está dañado")
        val sal = ByteArray(LARGO_SAL).also { b.get(it) }
        val iv = ByteArray(LARGO_IV).also { b.get(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, clave(contrasena, sal, iteraciones), GCMParameterSpec(128, iv))
        cipher.updateAAD(datos, 0, LARGO_CABECERA)
        return try {
            cipher.doFinal(datos, LARGO_CABECERA, datos.size - LARGO_CABECERA)
        } catch (_: AEADBadTagException) {
            throw ErrorNegocio("Contraseña incorrecta o archivo dañado")
        }
    }

    private fun clave(contrasena: CharArray, sal: ByteArray, iteraciones: Int): SecretKeySpec {
        val spec = PBEKeySpec(contrasena, sal, iteraciones, 256)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
