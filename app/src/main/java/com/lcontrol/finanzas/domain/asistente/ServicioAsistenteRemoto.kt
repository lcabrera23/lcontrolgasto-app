package com.lcontrol.finanzas.domain.asistente

/** Turno previo enviado como contexto de seguimiento (solo texto, sin cifras guardadas). */
data class TurnoPrevio(val rol: RolMensaje, val texto: String)

sealed interface ResultadoRemoto {
    data class Exito(val respuesta: RespuestaAsistente) : ResultadoRemoto

    data class Fallo(val motivo: Motivo, val mensaje: String) : ResultadoRemoto

    enum class Motivo { SIN_CONEXION, CUOTA_AGOTADA, NO_AUTORIZADO, SERVICIO_NO_DISPONIBLE, NO_CONFIGURADO }
}

/**
 * Redacción con Claude Haiku a través del servicio propio de LControl (la clave de Anthropic
 * vive solo en el servidor). Recibe un resumen agregado, nunca la base de datos.
 */
interface ServicioAsistenteRemoto {
    /**
     * Pregunta en streaming: [alEscribir] recibe el texto acumulado cada vez que llega un trozo nuevo
     * (desde un hilo de fondo). El resultado trae el texto final completo.
     */
    suspend fun preguntar(
        pregunta: String,
        historial: List<TurnoPrevio>,
        contexto: ContextoFinanciero,
        alEscribir: (String) -> Unit,
    ): ResultadoRemoto
}
