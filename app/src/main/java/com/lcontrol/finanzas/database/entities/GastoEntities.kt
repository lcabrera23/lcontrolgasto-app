@file:UseSerializers(FechaSerializer::class)

package com.lcontrol.finanzas.database.entities

import com.lcontrol.finanzas.database.converters.FechaSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lcontrol.finanzas.domain.model.EstadoPlantilla
import com.lcontrol.finanzas.domain.model.EstadoPrestamo
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.domain.model.MetodoPago
import com.lcontrol.finanzas.domain.model.OrigenCompromiso
import com.lcontrol.finanzas.domain.model.TipoGasto
import com.lcontrol.finanzas.domain.model.TipoMonto
import java.time.LocalDate
import java.util.UUID

/**
 * Configuración de un gasto que se repite. Editarla NO modifica compromisos ya generados
 * (el histórico vive en la tabla compromiso).
 */
@Entity(
    tableName = "gasto_recurrente",
    foreignKeys = [
        ForeignKey(CategoriaEntity::class, ["id"], ["categoriaId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(BeneficiarioEntity::class, ["id"], ["beneficiarioId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index(value = ["uuid"], unique = true), Index("categoriaId"), Index("beneficiarioId")],
)
@Serializable
data class GastoRecurrenteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val nombre: String,
    val categoriaId: Long,
    val beneficiarioId: Long? = null,
    val montoEsperadoCentavos: Long,
    val tipoMonto: TipoMonto,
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

/** Deuda global con una persona/entidad. Sus cuotas se materializan como compromisos. */
@Entity(
    tableName = "prestamo",
    foreignKeys = [
        ForeignKey(BeneficiarioEntity::class, ["id"], ["beneficiarioId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(CategoriaEntity::class, ["id"], ["categoriaId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index(value = ["uuid"], unique = true), Index("beneficiarioId"), Index("categoriaId")],
)
@Serializable
data class PrestamoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val beneficiarioId: Long,
    val categoriaId: Long,
    val descripcion: String,
    /** NULL cuando la deuda total no está definida (solo hay cuota acordada). */
    val montoInicialCentavos: Long? = null,
    val fechaPrestamo: LocalDate,
    val cuotaCentavos: Long,
    val frecuencia: Frecuencia,
    val dia1: Int,
    val dia2: Int? = null,
    val fechaPrimerVencimiento: LocalDate,
    val fechaFin: LocalDate? = null,
    val estado: EstadoPrestamo = EstadoPrestamo.ACTIVO,
    val observaciones: String? = null,
    /** Al reactivar se fija en "hoy" para no generar los períodos en pausa. */
    val generarDesde: LocalDate? = null,
    val creadoEn: Long,
    val actualizadoEn: Long,
)

/**
 * Obligación concreta de pago con vencimiento: gasto único, período de un gasto recurrente,
 * cuota o abono de un préstamo. Su estado se calcula a partir de sus pagos.
 */
@Entity(
    tableName = "compromiso",
    foreignKeys = [
        ForeignKey(CategoriaEntity::class, ["id"], ["categoriaId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(BeneficiarioEntity::class, ["id"], ["beneficiarioId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(GastoRecurrenteEntity::class, ["id"], ["gastoRecurrenteId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(PrestamoEntity::class, ["id"], ["prestamoId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["claveGeneracion"], unique = true),
        Index("categoriaId"),
        Index("beneficiarioId"),
        Index("gastoRecurrenteId"),
        Index("prestamoId"),
        Index("fechaVencimiento"),
    ],
)
@Serializable
data class CompromisoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val descripcion: String,
    val categoriaId: Long,
    val beneficiarioId: Long? = null,
    val montoCentavos: Long,
    val fechaRegistro: LocalDate,
    val fechaVencimiento: LocalDate,
    val origen: OrigenCompromiso,
    val tipoGasto: TipoGasto,
    val gastoRecurrenteId: Long? = null,
    val prestamoId: Long? = null,
    val observaciones: String? = null,
    val anulado: Boolean = false,
    /** "R:{plantillaId}:{fecha}" o "P:{prestamoId}:{fecha}" si fue generado; NULL si es manual. */
    val claveGeneracion: String? = null,
    val creadoEn: Long,
    val actualizadoEn: Long,
)

/** Abono a un compromiso. El historial de pagos nunca se borra en cascada. */
@Entity(
    tableName = "pago",
    foreignKeys = [
        ForeignKey(CompromisoEntity::class, ["id"], ["compromisoId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index(value = ["uuid"], unique = true), Index("compromisoId"), Index("fecha")],
)
@Serializable
data class PagoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val compromisoId: Long,
    val fecha: LocalDate,
    val montoCentavos: Long,
    val metodo: MetodoPago? = null,
    val observaciones: String? = null,
    val creadoEn: Long,
    val actualizadoEn: Long,
)

object ClaveGeneracion {
    fun recurrente(plantillaId: Long, fecha: LocalDate) = "R:$plantillaId:$fecha"
    fun cuotaPrestamo(prestamoId: Long, fecha: LocalDate) = "P:$prestamoId:$fecha"
    fun ingreso(plantillaId: Long, fecha: LocalDate) = "I:$plantillaId:$fecha"
}
