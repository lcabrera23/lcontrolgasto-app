package com.lcontrol.finanzas.domain.repository

import com.lcontrol.finanzas.domain.model.Beneficiario
import com.lcontrol.finanzas.domain.model.BorradorGasto
import com.lcontrol.finanzas.domain.model.BorradorIngreso
import com.lcontrol.finanzas.domain.model.BorradorIngresoRecurrente
import com.lcontrol.finanzas.domain.model.Categoria
import com.lcontrol.finanzas.domain.model.CompromisoDetalle
import com.lcontrol.finanzas.domain.model.EstadoPlantilla
import com.lcontrol.finanzas.domain.model.BorradorGastoRecurrente
import com.lcontrol.finanzas.domain.model.GastoRecurrente
import com.lcontrol.finanzas.domain.model.BorradorPago
import com.lcontrol.finanzas.domain.model.EstadoIngreso
import com.lcontrol.finanzas.domain.model.PagoRapido
import com.lcontrol.finanzas.domain.model.Pago
import com.lcontrol.finanzas.domain.model.BorradorAbono
import com.lcontrol.finanzas.domain.model.BorradorPrestamo
import com.lcontrol.finanzas.domain.model.EstadoPrestamo
import com.lcontrol.finanzas.domain.model.Prestamo
import com.lcontrol.finanzas.domain.model.Ingreso
import com.lcontrol.finanzas.domain.model.IngresoRecurrente
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.core.dinero.Dinero
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

/** Resultado de eliminar algo que puede estar referenciado por el historial. */
enum class ResultadoEliminacion { ELIMINADO, DESACTIVADO }

interface CategoriaRepositorio {
    fun observar(tipo: TipoCategoria, incluirInactivas: Boolean = false): Flow<List<Categoria>>
    suspend fun obtener(id: Long): Categoria?
    /** Crea o actualiza; lanza ErrorNegocio si el nombre está vacío o duplicado. */
    suspend fun guardar(id: Long, nombre: String, tipo: TipoCategoria, icono: String?, activa: Boolean): Long
    /** Si está en uso solo se desactiva, para no romper el historial. */
    suspend fun eliminar(id: Long): ResultadoEliminacion
    /** Crea las categorías por defecto la primera vez que se abre la app. */
    suspend fun sembrarSiVacio()
}

interface BeneficiarioRepositorio {
    fun observar(incluirInactivos: Boolean = false): Flow<List<Beneficiario>>
    suspend fun obtener(id: Long): Beneficiario?
    suspend fun guardar(id: Long, nombre: String, telefono: String?, notas: String?, activo: Boolean): Long
    suspend fun eliminar(id: Long): ResultadoEliminacion
}

interface IngresoRepositorio {
    fun observarDelMes(mes: YearMonth): Flow<List<Ingreso>>
    suspend fun obtener(id: Long): Ingreso?
    suspend fun guardar(borrador: BorradorIngreso): Long
    /** Confirma un ingreso ESPERADO como RECIBIDO, permitiendo ajustar monto y fecha. */
    /** Marca como recibido; una fecha futura se cambia por hoy. */
    suspend fun confirmarRecibido(id: Long, monto: Dinero, fecha: LocalDate)
    /** Check de ingresos: desmarcar (vuelve a esperado) o deshacer, dejando estado, monto y fecha indicados. */
    suspend fun restaurar(id: Long, estado: EstadoIngreso, monto: Dinero, fecha: LocalDate)
    suspend fun eliminar(id: Long)

    fun observarRecurrentes(): Flow<List<IngresoRecurrente>>
    suspend fun obtenerRecurrente(id: Long): IngresoRecurrente?
    suspend fun guardarRecurrente(borrador: BorradorIngresoRecurrente): Long
    suspend fun cambiarEstadoRecurrente(id: Long, estado: EstadoPlantilla)
    /** Genera los ingresos esperados pendientes de todas las plantillas activas (idempotente). */
    suspend fun generarEsperados(): Int
}

interface GastoRepositorio {
    fun observarDelMes(mes: YearMonth): Flow<List<CompromisoDetalle>>
    suspend fun obtenerBorrador(id: Long): BorradorGasto?
    /** Alta o edición. En alta con pagadoAhora crea compromiso + pago en una sola transacción. */
    suspend fun guardar(borrador: BorradorGasto): Long
    /** Sin pagos se elimina; con pagos se anula y el historial se conserva. */
    suspend fun eliminar(id: Long): ResultadoEliminacion
}

interface GastoRecurrenteRepositorio {
    fun observar(): Flow<List<GastoRecurrente>>
    suspend fun obtener(id: Long): GastoRecurrente?
    /**
     * Alta o edición. Una edición solo afecta los compromisos desde hoy que no tienen abonos;
     * los meses pasados y lo ya pagado conservan sus valores.
     */
    suspend fun guardar(borrador: BorradorGastoRecurrente): Long
    /** Pausar/finalizar quita los compromisos futuros sin abonos; reactivar genera desde hoy. */
    suspend fun cambiarEstado(id: Long, estado: EstadoPlantilla)
    /** Genera los compromisos pendientes de todas las plantillas activas (idempotente). */
    suspend fun generarCompromisos(): Int
}

interface PagoRepositorio {
    /** Compromiso con su estado calculado (incluye anulados, para ver su historial). */
    fun observarCompromiso(id: Long): Flow<CompromisoDetalle?>
    fun observarPagos(compromisoId: Long): Flow<List<Pago>>
    suspend fun obtener(id: Long): Pago?
    /**
     * Registra o corrige un pago. Nunca permite pagar más del saldo: lanza [com.lcontrol.finanzas.domain.model.ErrorExcedeSaldo]
     * salvo que sea un gasto variable y [BorradorPago.ajustarMonto] esté activo. Los pagos no se borran.
     */
    suspend fun guardar(borrador: BorradorPago): Long

    /** Pago rápido: abona hoy todo el saldo pendiente. Devuelve el pago creado y el monto abonado. */
    suspend fun pagarSaldo(compromisoId: Long): PagoRapido

    /** Desmarcar el check de pagado: quita el último pago y el gasto vuelve a pendiente. */
    suspend fun quitarUltimoPago(compromisoId: Long): PagoRapido

    /** Deshace un pago rápido o un desmarcado recién hecho (botón "Deshacer" del aviso). */
    suspend fun deshacerPagoRapido(pago: PagoRapido)
}

interface PrestamoRepositorio {
    fun observar(): Flow<List<Prestamo>>
    fun observarUno(id: Long): Flow<Prestamo?>
    /** Cuotas y abonos del préstamo (sin anulados), por vencimiento. */
    fun observarCuotas(id: Long): Flow<List<CompromisoDetalle>>
    suspend fun obtener(id: Long): Prestamo?
    /** Alta o edición; al editar se replanifican desde hoy las cuotas sin pagos. */
    suspend fun guardar(borrador: BorradorPrestamo): Long
    /** Solo ACTIVO o PAUSADO; SALDADO se calcula al cubrir el monto total. */
    suspend fun cambiarEstado(id: Long, estado: EstadoPrestamo)
    /** Abono fuera de las cuotas; nunca más de lo que se debe. Recorta las cuotas futuras. */
    suspend fun registrarAbono(borrador: BorradorAbono): Long
    /** Genera las cuotas pendientes de los préstamos activos (idempotente). */
    suspend fun generarCuotas(): Int
}
