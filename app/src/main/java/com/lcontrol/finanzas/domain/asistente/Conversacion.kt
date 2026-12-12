package com.lcontrol.finanzas.domain.asistente

import kotlinx.coroutines.flow.Flow

enum class RolMensaje { USUARIO, ASISTENTE }

/** Quién redactó la respuesta: el motor de reglas del dispositivo o Claude Haiku vía el servicio de LControl. */
enum class OrigenRespuesta(val etiqueta: String) {
    LOCAL("Análisis local por reglas · calculado en tu dispositivo"),
    HAIKU("Redactado con Claude Haiku · se envió un resumen de tus cifras"),
}

data class Conversacion(val id: Long, val titulo: String, val actualizadaEn: Long)

data class MensajeAsistente(
    val id: Long = 0,
    val conversacionId: Long,
    val rol: RolMensaje,
    val texto: String,
    val origen: OrigenRespuesta? = null,
    val recomendaciones: List<Recomendacion> = emptyList(),
    /** Aviso adicional (cifras no respaldadas, servicio no disponible, etc.). */
    val aviso: String? = null,
    val creadoEn: Long,
)

/** Historial de LControl AI: solo en el dispositivo, cifrado, y se puede borrar. */
interface ConversacionRepositorio {
    fun observarConversaciones(): Flow<List<Conversacion>>
    fun observarMensajes(conversacionId: Long): Flow<List<MensajeAsistente>>
    suspend fun crear(titulo: String): Long
    suspend fun agregar(mensaje: MensajeAsistente): Long
    /** Últimos [cantidad] mensajes, del más antiguo al más reciente (contexto de seguimiento). */
    suspend fun ultimos(conversacionId: Long, cantidad: Int): List<MensajeAsistente>
    suspend fun eliminar(conversacionId: Long)
    suspend fun eliminarTodo()
}
