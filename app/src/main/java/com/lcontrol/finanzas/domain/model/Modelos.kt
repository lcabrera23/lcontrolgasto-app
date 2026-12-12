package com.lcontrol.finanzas.domain.model

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.domain.calculo.CalculadoraPrestamo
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

/** Deuda con una persona o entidad. Solo sus cuotas y abonos (compromisos) cuentan en el dashboard. */
data class Prestamo(
    val id: Long,
    val descripcion: String,
    val beneficiarioId: Long,
    val beneficiario: String,
    val categoriaId: Long,
    val categoria: String,
    val montoInicial: Dinero?,
    val fechaPrestamo: LocalDate,
    val cuota: Dinero,
    val recurrencia: Recurrencia,
    /** Estado guardado; si ya se abonó todo se muestra como SALDADO. */
    val estado: EstadoPrestamo,
    val observaciones: String?,
    val situacion: CalculadoraPrestamo.Situacion,
) {
    val estadoVisible get() = if (situacion.saldado) EstadoPrestamo.SALDADO else estado
}

data class BorradorPrestamo(
    val id: Long = 0,
    val descripcion: String,
    val beneficiarioId: Long,
    val categoriaId: Long,
    val montoInicial: Dinero?,
    val fechaPrestamo: LocalDate,
    val cuota: Dinero,
    /** fechaInicio = vencimiento de la primera cuota. */
    val recurrencia: Recurrencia,
    val observaciones: String?,
)

/** Abono extraordinario: se guarda como compromiso ABONO_PRESTAMO ya pagado. */
data class BorradorAbono(
    val prestamoId: Long,
    val monto: Dinero,
    val fecha: LocalDate,
    val metodo: MetodoPago?,
    val observaciones: String?,
)

/** Abono registrado a un compromiso. */
data class Pago(
    val id: Long,
    val compromisoId: Long,
    val fecha: LocalDate,
    val monto: Dinero,
    val metodo: MetodoPago?,
    val observaciones: String?,
)

/**
 * Resultado del check de pagado: un pago rápido hecho, o (con [desmarcado]) el último pago quitado para
 * volver a pendiente. Guarda lo necesario para deshacerlo desde el aviso.
 */
data class PagoRapido(
    val pagoId: Long,
    val compromisoId: Long,
    val descripcion: String,
    val monto: Dinero,
    val desmarcado: Boolean = false,
    val fecha: LocalDate? = null,
    val metodo: MetodoPago? = null,
    val observaciones: String? = null,
)

data class BorradorPago(
    val id: Long = 0,
    val compromisoId: Long,
    val monto: Dinero,
    val fecha: LocalDate,
    val metodo: MetodoPago?,
    val observaciones: String?,
    /** Solo gastos variables: si el pago supera el saldo, sube el monto del compromiso para cubrirlo. */
    val ajustarMonto: Boolean = false,
)

/** Error de regla de negocio con mensaje listo para mostrar al usuario. */
open class ErrorNegocio(mensaje: String) : Exception(mensaje)

/**
 * El pago supera el saldo. [permiteAjuste] indica si es un gasto variable cuyo monto puede
 * actualizarse a [montoAjustado] para que el pago quepa.
 */
class ErrorExcedeSaldo(val saldo: Dinero, val montoAjustado: Dinero, val permiteAjuste: Boolean) :
    ErrorNegocio("El pago supera lo que resta (${saldo.formatear()}). No se permiten pagos de más.")
