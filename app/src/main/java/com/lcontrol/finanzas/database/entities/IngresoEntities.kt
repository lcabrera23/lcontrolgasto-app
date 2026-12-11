@file:UseSerializers(FechaSerializer::class)

package com.lcontrol.finanzas.database.entities

import com.lcontrol.finanzas.database.converters.FechaSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lcontrol.finanzas.domain.model.EstadoIngreso
import com.lcontrol.finanzas.domain.model.EstadoPlantilla
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.domain.model.TipoIngreso
import java.time.LocalDate
import java.util.UUID

/** Plantilla de ingreso recurrente (p. ej. sueldo quincenal). Genera ingresos ESPERADO. */
@Entity(
    tableName = "ingreso_recurrente",
    foreignKeys = [
        ForeignKey(CategoriaEntity::class, ["id"], ["categoriaId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index(value = ["uuid"], unique = true), Index("categoriaId")],
)
@Serializable
data class IngresoRecurrenteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val descripcion: String,
    val categoriaId: Long,
    val origen: String? = null,
    val montoCentavos: Long,
    val frecuencia: Frecuencia,
    val dia1: Int,
    val dia2: Int? = null,
    val mesAnual: Int? = null,
    val fechaInicio: LocalDate,
    val fechaFin: LocalDate? = null,
    val estado: EstadoPlantilla = EstadoPlantilla.ACTIVO,
    val observaciones: String? = null,
    /** Al reactivar se fija en "hoy" para no generar los períodos en pausa. */
    val generarDesde: LocalDate? = null,
    val creadoEn: Long,
    val actualizadoEn: Long,
)

@Entity(
    tableName = "ingreso",
    foreignKeys = [
        ForeignKey(CategoriaEntity::class, ["id"], ["categoriaId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(IngresoRecurrenteEntity::class, ["id"], ["ingresoRecurrenteId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["claveGeneracion"], unique = true),
        Index("categoriaId"),
        Index("ingresoRecurrenteId"),
        Index("fechaRecepcion"),
    ],
)
@Serializable
data class IngresoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val descripcion: String,
    val categoriaId: Long,
    val origen: String? = null,
    val montoCentavos: Long,
    val fechaRecepcion: LocalDate,
    val tipo: TipoIngreso,
    val estado: EstadoIngreso,
    val observaciones: String? = null,
    val ingresoRecurrenteId: Long? = null,
    /** "I:{plantillaId}:{fecha}" para ingresos generados; NULL si es manual. Evita duplicados. */
    val claveGeneracion: String? = null,
    val creadoEn: Long,
    val actualizadoEn: Long,
)
