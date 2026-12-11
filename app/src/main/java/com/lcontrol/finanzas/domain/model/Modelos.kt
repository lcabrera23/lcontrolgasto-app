package com.lcontrol.finanzas.domain.model

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.domain.calculo.Recurrencia
import java.time.LocalDate

data class Categoria(
    val id: Long,
    val nombre: String,
    val tipo: TipoCategoria,
    val icono: String?,
    val activa: Boolean,
)

data class Beneficiario(
    val id: Long,
    val nombre: String,
    val telefono: String?,
    val notas: String?,
    val activo: Boolean,
)

data class Ingreso(
    val id: Long,
    val descripcion: String,
    val categoriaId: Long,
    val categoria: String,
    val categoriaIcono: String?,
    val origen: String?,
    val monto: Dinero,
    val fechaRecepcion: LocalDate,
    val tipo: TipoIngreso,
    val estado: EstadoIngreso,
    val observaciones: String?,
    val ingresoRecurrenteId: Long?,
)

data class IngresoRecurrente(
    val id: Long,
    val descripcion: String,
    val categoriaId: Long,
    val categoria: String,
    val origen: String?,
    val monto: Dinero,
    val recurrencia: Recurrencia,
    val estado: EstadoPlantilla,
    val observaciones: String?,
)

/** Datos que captura el formulario de gasto (alta o edición). */
data class BorradorGasto(
    val id: Long = 0,
    val descripcion: String,
    val categoriaId: Long,
    val beneficiarioId: Long?,
    val monto: Dinero,
    val fechaRegistro: LocalDate,
    val fechaVencimiento: LocalDate,
    val tipoGasto: TipoGasto,
    val observaciones: String?,
    /** Solo en alta: registra en la misma transacción un pago por el total. */
    val pagadoAhora: Boolean = false,
    val metodoPago: MetodoPago? = null,
)

data class BorradorIngreso(
    val id: Long = 0,
    val descripcion: String,
    val categoriaId: Long,
    val origen: String?,
    val monto: Dinero,
    val fechaRecepcion: LocalDate,
    val tipo: TipoIngreso,
    val estado: EstadoIngreso,
    val observaciones: String?,
)

data class BorradorIngresoRecurrente(
    val id: Long = 0,
    val descripcion: String,
    val categoriaId: Long,
    val origen: String?,
    val monto: Dinero,
    val recurrencia: Recurrencia,
    val observaciones: String?,
)

/** Plantilla de gasto que se repite (gasto fijo). Sus períodos se materializan como compromisos. */
data class GastoRecurrente(
    val id: Long,
    val nombre: String,
    val categoriaId: Long,
    val categoria: String,
    val categoriaIcono: String?,
    val beneficiarioId: Long?,
    val beneficiario: String?,
    val monto: Dinero,
    val tipoMonto: TipoMonto,
    val recurrencia: Recurrencia,
    val estado: EstadoPlantilla,
    val observaciones: String?,
)

data class BorradorGastoRecurrente(
    val id: Long = 0,
    val nombre: String,
    val categoriaId: Long,
    val beneficiarioId: Long?,
    val monto: Dinero,
    val tipoMonto: TipoMonto,
    val recurrencia: Recurrencia,
    val observaciones: String?,
)

/** Error de regla de negocio con mensaje listo para mostrar al usuario. */
class ErrorNegocio(mensaje: String) : Exception(mensaje)
