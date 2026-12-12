package com.lcontrol.finanzas.database.asistente

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.lcontrol.finanzas.domain.asistente.OrigenRespuesta
import com.lcontrol.finanzas.domain.asistente.RolMensaje
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "conversacion")
data class ConversacionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titulo: String,
    val creadaEn: Long,
    val actualizadaEn: Long,
)

@Entity(
    tableName = "mensaje_asistente",
    foreignKeys = [ForeignKey(ConversacionEntity::class, ["id"], ["conversacionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("conversacionId")],
)
data class MensajeAsistenteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversacionId: Long,
    val rol: RolMensaje,
    val texto: String,
    val origen: OrigenRespuesta?,
    /** Lista de recomendaciones serializada en JSON. */
    val recomendacionesJson: String?,
    val aviso: String?,
    val creadoEn: Long,
)

@Dao
interface ConversacionDao {
    @Query("SELECT * FROM conversacion ORDER BY actualizadaEn DESC")
    fun observarConversaciones(): Flow<List<ConversacionEntity>>

    @Query("SELECT * FROM mensaje_asistente WHERE conversacionId = :conversacionId ORDER BY creadoEn, id")
    fun observarMensajes(conversacionId: Long): Flow<List<MensajeAsistenteEntity>>

    @Query("SELECT * FROM (SELECT * FROM mensaje_asistente WHERE conversacionId = :conversacionId ORDER BY creadoEn DESC, id DESC LIMIT :cantidad) ORDER BY creadoEn, id")
    suspend fun ultimos(conversacionId: Long, cantidad: Int): List<MensajeAsistenteEntity>

    @Insert suspend fun insertar(conversacion: ConversacionEntity): Long

    @Insert suspend fun insertar(mensaje: MensajeAsistenteEntity): Long

    @Query("UPDATE conversacion SET actualizadaEn = :momento WHERE id = :id")
    suspend fun tocar(id: Long, momento: Long)

    @Transaction
    suspend fun agregar(mensaje: MensajeAsistenteEntity): Long {
        val id = insertar(mensaje)
        tocar(mensaje.conversacionId, mensaje.creadoEn)
        return id
    }

    @Query("DELETE FROM conversacion WHERE id = :id")
    suspend fun eliminar(id: Long)

    @Query("DELETE FROM conversacion")
    suspend fun eliminarTodo()
}

/**
 * Base de datos propia de LControl AI (lcontrol_ai.db), separada de la financiera para no tocar
 * su esquema ni su respaldo. Cifrada con SQLCipher con la misma clave del dispositivo.
 */
@Database(entities = [ConversacionEntity::class, MensajeAsistenteEntity::class], version = 1, exportSchema = true)
abstract class AsistenteDatabase : RoomDatabase() {
    abstract fun conversacionDao(): ConversacionDao

    companion object {
        const val NOMBRE_ARCHIVO = "lcontrol_ai.db"
    }
}
