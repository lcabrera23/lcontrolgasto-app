package com.lcontrol.finanzas.data.asistente

import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.database.asistente.ConversacionDao
import com.lcontrol.finanzas.database.asistente.ConversacionEntity
import com.lcontrol.finanzas.database.asistente.MensajeAsistenteEntity
import com.lcontrol.finanzas.domain.asistente.Conversacion
import com.lcontrol.finanzas.domain.asistente.ConversacionRepositorio
import com.lcontrol.finanzas.domain.asistente.MensajeAsistente
import com.lcontrol.finanzas.domain.asistente.Recomendacion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject

class ConversacionRepositorioImpl @Inject constructor(
    private val dao: ConversacionDao,
    private val reloj: Reloj,
) : ConversacionRepositorio {

    override fun observarConversaciones(): Flow<List<Conversacion>> =
        dao.observarConversaciones().map { l -> l.map { Conversacion(it.id, it.titulo, it.actualizadaEn) } }

    override fun observarMensajes(conversacionId: Long): Flow<List<MensajeAsistente>> =
        dao.observarMensajes(conversacionId).map { l -> l.map { it.aDominio() } }

    override suspend fun crear(titulo: String): Long {
        val ahora = reloj.ahora().toEpochMilli()
        return dao.insertar(ConversacionEntity(titulo = titulo.trim().take(80).ifEmpty { "Conversación" }, creadaEn = ahora, actualizadaEn = ahora))
    }

    override suspend fun agregar(mensaje: MensajeAsistente): Long = dao.agregar(
        MensajeAsistenteEntity(
            conversacionId = mensaje.conversacionId,
            rol = mensaje.rol,
            texto = mensaje.texto,
            origen = mensaje.origen,
            recomendacionesJson = mensaje.recomendaciones.takeIf { it.isNotEmpty() }?.let { JSON.encodeToString(LISTA, it) },
            aviso = mensaje.aviso,
            creadoEn = mensaje.creadoEn,
        ),
    )

    override suspend fun ultimos(conversacionId: Long, cantidad: Int): List<MensajeAsistente> =
        dao.ultimos(conversacionId, cantidad).map { it.aDominio() }

    override suspend fun eliminar(conversacionId: Long) = dao.eliminar(conversacionId)

    override suspend fun eliminarTodo() = dao.eliminarTodo()

    private fun MensajeAsistenteEntity.aDominio() = MensajeAsistente(
        id = id,
        conversacionId = conversacionId,
        rol = rol,
        texto = texto,
        origen = origen,
        recomendaciones = recomendacionesJson?.let { runCatching { JSON.decodeFromString(LISTA, it) }.getOrNull() }.orEmpty(),
        aviso = aviso,
        creadoEn = creadoEn,
    )

    private companion object {
        val JSON = Json { ignoreUnknownKeys = true }
        val LISTA = ListSerializer(Recomendacion.serializer())
    }
}
