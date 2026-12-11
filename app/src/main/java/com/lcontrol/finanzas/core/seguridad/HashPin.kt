package com.lcontrol.finanzas.core.seguridad

import com.lcontrol.finanzas.domain.model.DatosPin
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** El PIN nunca se guarda: solo su hash PBKDF2-HMAC-SHA256 con sal aleatoria. */
object HashPin {
    const val ITERACIONES = 120_000
    private val PATRON = Regex("^\\d{4,6}$")

    fun valido(pin: String) = PATRON.matches(pin)

    fun crear(pin: String, iteraciones: Int = ITERACIONES): DatosPin {
        require(valido(pin))
        val sal = ByteArray(16).also(SecureRandom()::nextBytes)
        val b64 = Base64.getEncoder()
        return DatosPin(b64.encodeToString(derivar(pin, sal, iteraciones)), b64.encodeToString(sal), iteraciones)
    }

    fun verificar(pin: String, datos: DatosPin): Boolean {
        if (!valido(pin)) return false
        val dec = Base64.getDecoder()
        return MessageDigest.isEqual(derivar(pin, dec.decode(datos.sal), datos.iteraciones), dec.decode(datos.hash))
    }

    private fun derivar(pin: String, sal: ByteArray, iteraciones: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), sal, iteraciones, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/** Tras 5 fallos hay que esperar 30 s, y el tiempo se duplica con cada fallo siguiente (máximo 15 min). */
object PoliticaIntentos {
    const val LIBRES = 5

    fun esperaSegundos(fallidos: Int): Long {
        if (fallidos < LIBRES) return 0
        val exponente = (fallidos - LIBRES).coerceAtMost(5)
        return (30L shl exponente).coerceAtMost(900)
    }
}
