package com.lcontrol.finanzas.data.asistente

import com.lcontrol.finanzas.BuildConfig
import com.lcontrol.finanzas.domain.asistente.ContextoFinanciero
import com.lcontrol.finanzas.domain.asistente.Recomendacion
import com.lcontrol.finanzas.domain.asistente.RespuestaAsistente
import com.lcontrol.finanzas.domain.asistente.ResultadoRemoto
import com.lcontrol.finanzas.domain.asistente.ResultadoRemoto.Motivo
import com.lcontrol.finanzas.domain.asistente.RolMensaje
import com.lcontrol.finanzas.domain.asistente.ServicioAsistenteRemoto
import com.lcontrol.finanzas.domain.asistente.TurnoPrevio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Serializable internal data class SolicitudRegistro(val versionApp: String)
@Serializable internal data class RespuestaRegistro(val token: String)
@Serializable internal data class TurnoDto(val rol: String, val texto: String)
@Serializable internal data class SolicitudChat(val pregunta: String, val historial: List<TurnoDto>, val contexto: JsonElement)
@Serializable internal data class RecomendacionDto(val titulo: String, val accion: String, val resultadoEstimado: String? = null)
@Serializable internal data class RespuestaChat(
    val respuesta: String,
    val recomendaciones: List<RecomendacionDto> = emptyList(),
    val fueraDeTema: Boolean = false,
)
@Serializable internal data class RespuestaError(val error: String? = null)
@Serializable internal data class EventoStreamDto(
    val tipo: String,
    val texto: String? = null,
    val fueraDeTema: Boolean? = null,
    val error: String? = null,
)

data class RespuestaHttp(val codigo: Int, val cuerpo: String)

/** POST JSON. Separado para poder probar el cliente sin red. */
fun interface TransporteHttp {
    @Throws(IOException::class)
    fun post(url: String, cuerpo: String, token: String?): RespuestaHttp

    /**
     * POST cuya respuesta 2xx se lee línea a línea (Server-Sent Events) y se entrega a [alLinea] en cuanto
     * llega; en ese caso el cuerpo devuelto va vacío. Si no es 2xx devuelve el cuerpo completo del error.
     */
    @Throws(IOException::class)
    fun postStream(url: String, cuerpo: String, token: String?, alLinea: (String) -> Unit): RespuestaHttp {
        val r = post(url, cuerpo, token)
        if (r.codigo !in 200..299) return r
        r.cuerpo.lineSequence().forEach(alLinea)
        return RespuestaHttp(r.codigo, "")
    }
}

class TransporteHttpUrlConnection @Inject constructor() : TransporteHttp {
    override fun post(url: String, cuerpo: String, token: String?): RespuestaHttp {
        val c = abrir(url, cuerpo, token, "application/json")
        try {
            val codigo = c.responseCode
            val flujo = if (codigo in 200..299) c.inputStream else c.errorStream
            return RespuestaHttp(codigo, leerLimitado(flujo))
        } finally {
            c.disconnect()
        }
    }

    override fun postStream(url: String, cuerpo: String, token: String?, alLinea: (String) -> Unit): RespuestaHttp {
        val c = abrir(url, cuerpo, token, "text/event-stream")
        try {
            val codigo = c.responseCode
            if (codigo !in 200..299) return RespuestaHttp(codigo, leerLimitado(c.errorStream))
            c.inputStream.bufferedReader(Charsets.UTF_8).use { lector ->
                var leidos = 0
                while (true) {
                    val linea = lector.readLine() ?: break
                    leidos += linea.length
                    if (leidos > MAX_RESPUESTA) break
                    alLinea(linea)
                }
            }
            return RespuestaHttp(codigo, "")
        } finally {
            c.disconnect()
        }
    }

    private fun abrir(url: String, cuerpo: String, token: String?, acepta: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 15_000
        c.readTimeout = 45_000 // entre trozos: el streaming manda datos continuamente
        c.doOutput = true
        c.useCaches = false
        c.instanceFollowRedirects = false
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.setRequestProperty("Accept", acepta)
        token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
        c.outputStream.use { it.write(cuerpo.encodeToByteArray()) }
        return c
    }

    private fun leerLimitado(flujo: java.io.InputStream?): String =
        flujo?.use { s -> s.readBytes().take(MAX_RESPUESTA).toByteArray().decodeToString() }.orEmpty()

    private companion object {
        const val MAX_RESPUESTA = 256 * 1024
    }
}

/**
 * Cliente del servicio LControl AI (proxy propio). Solo envía la pregunta, hasta 10 turnos
 * previos en texto y el resumen agregado. Nunca registra ni guarda lo que envía.
 */
@Singleton
class ClienteAsistenteRemoto(
    private val urlBase: String,
    private val transporte: TransporteHttp,
    private val almacen: AlmacenToken,
    private val versionApp: String,
) : ServicioAsistenteRemoto {

    @Inject constructor(transporte: TransporteHttp, almacen: AlmacenToken) :
        this(BuildConfig.LCONTROL_AI_URL, transporte, almacen, BuildConfig.VERSION_NAME)

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    override suspend fun preguntar(
        pregunta: String,
        historial: List<TurnoPrevio>,
        contexto: ContextoFinanciero,
        alEscribir: (String) -> Unit,
    ): ResultadoRemoto = withContext(Dispatchers.IO) {
        if (urlBase.isBlank()) {
            return@withContext ResultadoRemoto.Fallo(Motivo.NO_CONFIGURADO, "El servicio LControl AI no está configurado en esta versión.")
        }
        val cuerpo = json.encodeToString(
            SolicitudChat.serializer(),
            SolicitudChat(
                pregunta = pregunta.trim().take(MAX_PREGUNTA),
                historial = historial.takeLast(MAX_TURNOS).map {
                    TurnoDto(if (it.rol == RolMensaje.USUARIO) "usuario" else "asistente", it.texto.take(MAX_TEXTO_TURNO))
                },
                contexto = ContextoFinanciero.JSON.encodeToJsonElement(ContextoFinanciero.serializer(), contexto),
            ),
        )
        try {
            var token = token() ?: return@withContext falloRegistro()
            var lector = LectorStream(alEscribir)
            var respuesta = enviarStream(cuerpo, token, lector)
            if (respuesta.codigo == HttpURLConnection.HTTP_UNAUTHORIZED) {
                // Token revocado o vencido: un único reintento con registro nuevo.
                almacen.borrar()
                token = token() ?: return@withContext falloRegistro()
                lector = LectorStream(alEscribir)
                respuesta = enviarStream(cuerpo, token, lector)
            }
            when {
                respuesta.codigo in 200..299 -> lector.resultado()
                // Servidor anterior, sin streaming: respuesta completa de una vez.
                respuesta.codigo == HttpURLConnection.HTTP_NOT_FOUND -> interpretar(enviarChat(cuerpo, token))
                else -> interpretar(respuesta)
            }
        } catch (_: IOException) {
            ResultadoRemoto.Fallo(Motivo.SIN_CONEXION, "Sin conexión con LControl AI. Respondo con el análisis local.")
        }
    }

    private fun enviarChat(cuerpo: String, token: String) = transporte.post("$urlBase/v1/chat", cuerpo, token)

    private fun enviarStream(cuerpo: String, token: String, lector: LectorStream) =
        transporte.postStream("$urlBase/v1/chat/stream", cuerpo, token, lector::linea)

    /** Acumula los eventos `data: {json}` de /v1/chat/stream. */
    private inner class LectorStream(private val alEscribir: (String) -> Unit) {
        private val texto = StringBuilder()
        private var fin: EventoStreamDto? = null
        private var error: String? = null

        fun linea(linea: String) {
            if (!linea.startsWith("data:")) return
            val evento = runCatching { json.decodeFromString(EventoStreamDto.serializer(), linea.removePrefix("data:").trim()) }
                .getOrNull() ?: return
            when (evento.tipo) {
                "texto" -> evento.texto?.takeIf { it.isNotEmpty() && texto.length < MAX_TEXTO_RESPUESTA }?.let {
                    texto.append(it)
                    alEscribir(texto.toString())
                }
                "fin" -> fin = evento
                "error" -> error = evento.error?.take(200) ?: "LControl AI no está disponible en este momento."
            }
        }

        fun resultado(): ResultadoRemoto {
            error?.let { return ResultadoRemoto.Fallo(Motivo.SERVICIO_NO_DISPONIBLE, it) }
            val f = fin ?: return ResultadoRemoto.Fallo(
                Motivo.SIN_CONEXION,
                "Se cortó la conexión con LControl AI. Respondo con el análisis local.",
            )
            val final = (f.texto ?: texto.toString()).trim()
            if (final.isEmpty()) return ResultadoRemoto.Fallo(Motivo.SERVICIO_NO_DISPONIBLE, "La respuesta de LControl AI no es válida.")
            return ResultadoRemoto.Exito(RespuestaAsistente(final, fueraDeTema = f.fueraDeTema == true))
        }
    }

    /** Token guardado o uno nuevo del servicio; null si el registro falla. */
    private fun token(): String? {
        almacen.leer()?.let { return it }
        val r = transporte.post("$urlBase/v1/registro", json.encodeToString(SolicitudRegistro.serializer(), SolicitudRegistro(versionApp)), null)
        if (r.codigo !in 200..299) return null
        val token = runCatching { json.decodeFromString(RespuestaRegistro.serializer(), r.cuerpo).token }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: return null
        almacen.guardar(token)
        return token
    }

    private fun falloRegistro() =
        ResultadoRemoto.Fallo(Motivo.NO_AUTORIZADO, "No se pudo registrar este dispositivo en LControl AI. Inténtalo más tarde.")

    private fun interpretar(r: RespuestaHttp): ResultadoRemoto = when (r.codigo) {
        in 200..299 -> runCatching { json.decodeFromString(RespuestaChat.serializer(), r.cuerpo) }
            .map { dto ->
                ResultadoRemoto.Exito(
                    RespuestaAsistente(
                        texto = dto.respuesta.trim(),
                        recomendaciones = dto.recomendaciones.take(MAX_RECOMENDACIONES).map {
                            Recomendacion(titulo = it.titulo, accion = it.accion, resultadoEstimado = it.resultadoEstimado)
                        },
                        fueraDeTema = dto.fueraDeTema,
                    ),
                )
            }
            .getOrElse { ResultadoRemoto.Fallo(Motivo.SERVICIO_NO_DISPONIBLE, "La respuesta de LControl AI no es válida.") }
        429 -> ResultadoRemoto.Fallo(Motivo.CUOTA_AGOTADA, mensajeError(r) ?: "Alcanzaste el límite diario de consultas a LControl AI.")
        401, 403 -> ResultadoRemoto.Fallo(Motivo.NO_AUTORIZADO, "Este dispositivo no está autorizado en LControl AI.")
        else -> ResultadoRemoto.Fallo(Motivo.SERVICIO_NO_DISPONIBLE, mensajeError(r) ?: "LControl AI no está disponible en este momento.")
    }

    private fun mensajeError(r: RespuestaHttp): String? =
        runCatching { json.decodeFromString(RespuestaError.serializer(), r.cuerpo).error }.getOrNull()?.take(200)

    companion object {
        const val MAX_PREGUNTA = 1000
        const val MAX_TURNOS = 10
        const val MAX_TEXTO_TURNO = 1500
        const val MAX_RECOMENDACIONES = 5
        const val MAX_TEXTO_RESPUESTA = 20_000
    }
}
