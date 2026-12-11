package com.lcontrol.finanzas.core

import com.lcontrol.finanzas.core.seguridad.HashPin
import com.lcontrol.finanzas.core.seguridad.PoliticaIntentos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeguridadTest {
    @Test fun `el PIN se verifica sin guardarse en claro`() {
        val datos = HashPin.crear("4821", iteraciones = 1_000)
        assertTrue(HashPin.verificar("4821", datos))
        assertFalse(HashPin.verificar("4822", datos))
        assertFalse(datos.hash.contains("4821"))
        // Misma clave, distinta sal: hashes distintos.
        assertNotEquals(datos.hash, HashPin.crear("4821", iteraciones = 1_000).hash)
    }

    @Test fun `solo de 4 a 6 números`() {
        assertTrue(HashPin.valido("1234") && HashPin.valido("123456"))
        assertFalse(HashPin.valido("123") || HashPin.valido("1234567") || HashPin.valido("12a4"))
    }

    @Test fun `la espera crece tras 5 fallos y tiene tope`() {
        assertEquals(0, PoliticaIntentos.esperaSegundos(4))
        assertEquals(30, PoliticaIntentos.esperaSegundos(5))
        assertEquals(60, PoliticaIntentos.esperaSegundos(6))
        assertEquals(900, PoliticaIntentos.esperaSegundos(50))
    }
}
