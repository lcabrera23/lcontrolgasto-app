package com.lcontrol.finanzas.domain.asistente

import kotlinx.coroutines.flow.Flow

/** Turno previo enviado como contexto de seguimiento (solo texto, sin cifras guardadas). */
data class TurnoPrevio(val rol: RolMensaje, val texto: String)

sealed interface ResultadoRemoto {
    data class Exito(val respuesta: RespuestaAsistente) : ResultadoRemoto

    data class Fallo(val motivo: Motivo, val mensaje: String) : ResultadoRemoto

    enum class Motivo { SIN_CONEXION, CUOTA_AGOTADA, NO_AUTORIZADO, SERVICIO_NO_DISPONIBLE, NO_CONFIGURADO }
}

/**
 * Redacción opcional con Claude Haiku a través del servicio propio de LControl (la clave de Anthropic
 * vive solo en el servidor). Recibe un resumen agregado, nunca la base de datos.
 */
interface ServicioAsistenteRemoto {
    suspend fun preguntar(pregunta: String, historial: List<TurnoPrevio>, contexto: ContextoFinanciero): ResultadoRemoto
    /** Olvida el token de instalación (al revocar el consentimiento). */
    suspend fun olvidarRegistro()
}

/** Consentimiento explícito para enviar el resumen al servicio remoto. Desactivado por defecto. */
interface PreferenciasAsistente {
    val haikuActivo: Flow<Boolean>
    suspend fun guardarHaikuActivo(activo: Boolean)
}
