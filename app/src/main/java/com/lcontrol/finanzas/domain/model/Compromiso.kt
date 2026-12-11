package com.lcontrol.finanzas.domain.model

import com.lcontrol.finanzas.core.dinero.Dinero
import java.time.LocalDate

/** Compromiso listo para mostrar: importes exactos y estado ya calculado. */
data class CompromisoDetalle(
    val id: Long,
    val descripcion: String,
    val categoriaId: Long,
    val categoria: String,
    val categoriaIcono: String? = null,
    val beneficiarioId: Long?,
    val beneficiario: String?,
    val monto: Dinero,
    val pagado: Dinero,
    val saldo: Dinero,
    val cantidadPagos: Int,
    val fechaVencimiento: LocalDate,
    val origen: OrigenCompromiso,
    val tipoGasto: TipoGasto,
    val estado: EstadoCompromiso,
    val prestamoId: Long?,
    val gastoRecurrenteId: Long?,
    val observaciones: String? = null,
    val anulado: Boolean = false,
)
