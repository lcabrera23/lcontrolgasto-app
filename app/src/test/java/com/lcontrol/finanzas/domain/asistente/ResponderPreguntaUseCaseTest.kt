package com.lcontrol.finanzas.domain.asistente

import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.domain.repository.LecturaFinancieraRepositorio
import com.lcontrol.finanzas.domain.usecase.ResponderPreguntaUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class ResponderPreguntaUseCaseTest {

    private object RelojFijo : Reloj {
        override fun hoy(): LocalDate = EscenarioFinanciero.hoy
        override fun ahora(): Instant = Instant.parse("2026-12-11T12:00:00Z")
    }

    private class LecturaFalsa : LecturaFinancieraRepositorio {
        var lecturas = 0
        override suspend fun leer(mes: YearMonth): DatosFinancieros { lecturas++; return EscenarioFinanciero.datos() }
    }

    private class RemotoFalso(var resultado: ResultadoRemoto) : ServicioAsistenteRemoto {
        var contexto: ContextoFinanciero? = null
        var llamadas = 0
        override suspend fun preguntar(pregunta: String, historial: List<TurnoPrevio>, contexto: ContextoFinanciero): ResultadoRemoto {
            llamadas++; this.contexto = contexto; return resultado
        }
        override suspend fun olvidarRegistro() = Unit
    }

    private val lectura = LecturaFalsa()

    private fun caso(r: ResultadoRemoto) = RemotoFalso(r).let { it to ResponderPreguntaUseCase(lectura, it, RelojFijo) }

    @Test fun `sin consentimiento nunca llama al servicio`() = runBlocking<Unit> {
        val (remoto, uc) = caso(ResultadoRemoto.Exito(RespuestaAsistente("x")))
        val r = uc("Analiza mis finanzas", emptyList(), usarHaiku = false)
        assertEquals(0, remoto.llamadas)
        assertEquals(OrigenRespuesta.LOCAL, r.origen)
        assertTrue(r.respuesta.texto.contains("RD$ 60,000.00"))
        assertEquals(1, lectura.lecturas) // datos frescos en cada pregunta
    }

    @Test fun `con haiku usa su redaccion y verifica cifras`() = runBlocking<Unit> {
        val (remoto, uc) = caso(ResultadoRemoto.Exito(RespuestaAsistente("Tu margen estimado es RD$ 36,000.00 (proyección).")))
        val r = uc("¿Cuánto puedo ahorrar?", emptyList(), usarHaiku = true)
        assertEquals(OrigenRespuesta.HAIKU, r.origen)
        assertNull(r.aviso)
        assertEquals("RD$ 60,000.00", remoto.contexto!!.ingresos.recibidos)
    }

    @Test fun `cifra inventada por la ia genera aviso`() = runBlocking<Unit> {
        val (_, uc) = caso(ResultadoRemoto.Exito(RespuestaAsistente("Tienes RD$ 250,000.00 disponibles.")))
        assertEquals(VerificadorCifras.AVISO, uc("¿Cuánto tengo?", emptyList(), usarHaiku = true).aviso)
    }

    @Test fun `fuera de tema usa el mensaje fijo`() = runBlocking<Unit> {
        val (_, uc) = caso(ResultadoRemoto.Exito(RespuestaAsistente("Lo siento...", fueraDeTema = true)))
        val r = uc("¿Quién ganó el partido?", emptyList(), usarHaiku = true)
        assertEquals(RespondedorLocal.MENSAJE_FUERA_DE_TEMA, r.respuesta.texto)
        assertNull(r.aviso)
    }

    @Test fun `si el servicio falla responde el motor local con aviso`() = runBlocking<Unit> {
        val (_, uc) = caso(ResultadoRemoto.Fallo(ResultadoRemoto.Motivo.CUOTA_AGOTADA, "Límite diario alcanzado"))
        val r = uc("¿Qué pagos debo priorizar?", emptyList(), usarHaiku = true)
        assertEquals(OrigenRespuesta.LOCAL, r.origen)
        assertEquals("Límite diario alcanzado", r.aviso)
        assertTrue(r.respuesta.texto.contains("Luz"))
    }
}
