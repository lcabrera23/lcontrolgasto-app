package com.lcontrol.finanzas.data

import com.lcontrol.finanzas.data.asistente.AlmacenToken
import com.lcontrol.finanzas.data.asistente.ClienteAsistenteRemoto
import com.lcontrol.finanzas.data.asistente.RespuestaHttp
import com.lcontrol.finanzas.data.asistente.TransporteHttp
import com.lcontrol.finanzas.domain.asistente.ConstructorContexto
import com.lcontrol.finanzas.domain.asistente.EscenarioFinanciero
import com.lcontrol.finanzas.domain.asistente.EvaluadorFinanciero
import com.lcontrol.finanzas.domain.asistente.ResultadoRemoto
import com.lcontrol.finanzas.domain.asistente.RolMensaje
import com.lcontrol.finanzas.domain.asistente.TurnoPrevio
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ClienteAsistenteRemotoTest {

    private class AlmacenMemoria(var token: String? = null) : AlmacenToken {
        override fun leer() = token
        override fun guardar(token: String) { this.token = token }
        override fun borrar() { token = null }
    }

    private data class Llamada(val url: String, val cuerpo: String, val token: String?)

    /** Usa el postStream por defecto de TransporteHttp: entrega el cuerpo 2xx línea a línea. */
    private class TransporteFalso(vararg respuestas: RespuestaHttp) : TransporteHttp {
        val cola = ArrayDeque(respuestas.toList())
        val llamadas = mutableListOf<Llamada>()
        var fallarRed = false
        override fun post(url: String, cuerpo: String, token: String?): RespuestaHttp {
            if (fallarRed) throw IOException("sin red")
            llamadas += Llamada(url, cuerpo, token)
            return cola.removeFirst()
        }
    }

    private val contexto = EscenarioFinanciero.analisis().let { ConstructorContexto.construir(it, EvaluadorFinanciero.evaluar(it), emptyList()) }

    private fun sse(vararg eventos: String) = RespuestaHttp(200, eventos.joinToString("") { "data: $it\n\n" })

    private val ok = sse(
        """{"tipo":"texto","texto":"Tu margen "}""",
        """{"tipo":"texto","texto":"es RD$ 36,000.00"}""",
        """{"tipo":"fin","fueraDeTema":false,"extra":1}""",
    )

    private fun cliente(t: TransporteHttp, a: AlmacenToken, url: String = "https://srv/ai") = ClienteAsistenteRemoto(url, t, a, "0.3.0")

    private fun ClienteAsistenteRemoto.preguntar(p: String, historial: List<TurnoPrevio> = emptyList(), parciales: MutableList<String>? = null) =
        runBlocking { preguntar(p, historial, contexto) { parciales?.add(it) } }

    @Test fun `registra la instalacion una vez y recibe la respuesta en streaming`() {
        val t = TransporteFalso(RespuestaHttp(200, """{"token":"tok-1"}"""), ok)
        val almacen = AlmacenMemoria()
        val parciales = mutableListOf<String>()
        val r = cliente(t, almacen).preguntar("¿Cuánto puedo ahorrar?", listOf(TurnoPrevio(RolMensaje.USUARIO, "hola")), parciales)

        r as ResultadoRemoto.Exito
        assertEquals("Tu margen es RD$ 36,000.00", r.respuesta.texto)
        assertEquals(listOf("Tu margen ", "Tu margen es RD$ 36,000.00"), parciales)
        assertEquals("tok-1", almacen.token)
        assertEquals("https://srv/ai/v1/registro", t.llamadas[0].url)
        assertNull(t.llamadas[0].token)
        val chat = t.llamadas[1]
        assertEquals("https://srv/ai/v1/chat/stream", chat.url)
        assertEquals("tok-1", chat.token)
        assertTrue(chat.cuerpo.contains("\"rol\":\"usuario\""))
        assertTrue(chat.cuerpo.contains("\"recibidos\":\"RD$ 60,000.00\""))
    }

    @Test fun `el texto del evento fin sustituye a lo recibido`() {
        val t = TransporteFalso(
            sse("""{"tipo":"texto","texto":"Soy LControl AI…"}""", """{"tipo":"fin","fueraDeTema":true,"texto":"Mensaje fijo"}"""),
        )
        val r = cliente(t, AlmacenMemoria("tok")).preguntar("¿Quién ganó?") as ResultadoRemoto.Exito
        assertEquals("Mensaje fijo", r.respuesta.texto)
        assertTrue(r.respuesta.fueraDeTema)
    }

    @Test fun `ante 401 se registra de nuevo una sola vez`() {
        val t = TransporteFalso(RespuestaHttp(401, ""), RespuestaHttp(200, """{"token":"tok-2"}"""), ok)
        val almacen = AlmacenMemoria("viejo")
        assertTrue(cliente(t, almacen).preguntar("hola") is ResultadoRemoto.Exito)
        assertEquals("tok-2", almacen.token)
        assertEquals(3, t.llamadas.size)
    }

    @Test fun `servidor sin streaming usa v1 chat`() {
        val json = RespuestaHttp(200, """{"respuesta":"Tu margen es RD$ 36,000.00","recomendaciones":[{"titulo":"Ahorra","accion":"Aparta RD$ 10,800.00"}],"fueraDeTema":false}""")
        val t = TransporteFalso(RespuestaHttp(404, ""), json)
        val r = cliente(t, AlmacenMemoria("tok")).preguntar("hola") as ResultadoRemoto.Exito
        assertEquals("Ahorra", r.respuesta.recomendaciones.single().titulo)
        assertEquals("https://srv/ai/v1/chat", t.llamadas[1].url)
    }

    @Test fun `cuota agotada usa el mensaje del servidor`() {
        val t = TransporteFalso(RespuestaHttp(429, """{"error":"Límite diario alcanzado"}"""))
        val r = cliente(t, AlmacenMemoria("tok")).preguntar("hola") as ResultadoRemoto.Fallo
        assertEquals(ResultadoRemoto.Motivo.CUOTA_AGOTADA, r.motivo)
        assertEquals("Límite diario alcanzado", r.mensaje)
    }

    @Test fun `sin red o sin url no falla la app`() {
        val t = TransporteFalso().apply { fallarRed = true }
        assertEquals(ResultadoRemoto.Motivo.SIN_CONEXION, (cliente(t, AlmacenMemoria("tok")).preguntar("hola") as ResultadoRemoto.Fallo).motivo)
        val sinUrl = cliente(TransporteFalso(), AlmacenMemoria(), url = "").preguntar("hola") as ResultadoRemoto.Fallo
        assertEquals(ResultadoRemoto.Motivo.NO_CONFIGURADO, sinUrl.motivo)
    }

    @Test fun `stream cortado, evento de error o error del servidor`() {
        val t = TransporteFalso(
            sse("""{"tipo":"texto","texto":"Tu margen"}"""), // sin evento fin
            sse("""{"tipo":"error","error":"El asesor no está disponible"}"""),
            RespuestaHttp(503, ""),
        )
        val c = cliente(t, AlmacenMemoria("tok"))
        assertEquals(ResultadoRemoto.Motivo.SIN_CONEXION, (c.preguntar("a") as ResultadoRemoto.Fallo).motivo)
        val error = c.preguntar("a") as ResultadoRemoto.Fallo
        assertEquals(ResultadoRemoto.Motivo.SERVICIO_NO_DISPONIBLE, error.motivo)
        assertEquals("El asesor no está disponible", error.mensaje)
        assertEquals(ResultadoRemoto.Motivo.SERVICIO_NO_DISPONIBLE, (c.preguntar("a") as ResultadoRemoto.Fallo).motivo)
    }
}
