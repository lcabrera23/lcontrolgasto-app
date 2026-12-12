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

data class RespuestaHttp(val codigo: Int, val cuerpo: String)

/** POST JSON. Separado para poder probar el cliente sin red. */
fun interface TransporteHttp {
    @Throws(IOException::class)
    fun post(url: String, cuerpo: String, token: String?): RespuestaHttp
}

class TransporteHttpUrlConnection @Inject constructor() : TransporteHttp {
    override fun post(url: String, cuerpo: String, token: String?): RespuestaHttp {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 15_000
            c.readTimeout = 45_000
            c.doOutput = true
            c.useCaches = false
            c.instanceFollowRedirects = false
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.setRequestProperty("Accept", "application/json")
            token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
            c.outputStream.use { it.write(cuerpo.encodeToByteArray()) }
            val codigo = c.responseCode
            val flujo = if (codigo in 200..299) c.inputStream else c.errorStream
            val texto = flujo?.use { s -> s.readBytes().take(MAX_RESPUESTA).toByteArray().decodeToString() }.orEmpty()
            return RespuestaHttp(codigo, texto)
        } finally {
            c.disconnect()
        }
    }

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
            var respuesta = enviarChat(cuerpo, token() ?: return@withContext falloRegistro())
            if (respuesta.codigo == HttpURLConnection.HTTP_UNAUTHORIZED) {
                // Token revocado o vencido: un único reintento con registro nuevo.
                almacen.borrar()
                respuesta = enviarChat(cuerpo, token() ?: return@withContext falloRegistro())
            }
            interpretar(respuesta)
        } catch (_: IOException) {
            ResultadoRemoto.Fallo(Motivo.SIN_CONEXION, "Sin conexión con LControl AI. Respondo con el análisis local.")
        }
    }

    override suspend fun olvidarRegistro() = withContext(Dispatchers.IO) { almacen.borrar() }

    private fun enviarChat(cuerpo: String, token: String) = transporte.post("$urlBase/v1/chat", cuerpo, token)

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
    }
}
