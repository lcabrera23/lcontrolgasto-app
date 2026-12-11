package com.lcontrol.finanzas.domain.model

/** Se guardan en Room por nombre (TEXT): no renombrar constantes existentes sin migración. */

enum class TipoCategoria { INGRESO, GASTO }

enum class Frecuencia(val etiqueta: String) {
    SEMANAL("Semanal"),
    QUINCENAL("Quincenal"),
    MENSUAL("Mensual"),
    ANUAL("Anual"),
}

enum class EstadoPlantilla(val etiqueta: String) {
    ACTIVO("Activo"),
    PAUSADO("Pausado"),
    FINALIZADO("Finalizado"),
}

enum class EstadoPrestamo(val etiqueta: String) {
    ACTIVO("Activo"),
    PAUSADO("Pausado"),
    SALDADO("Saldado"),
}

enum class TipoIngreso(val etiqueta: String) {
    RECURRENTE("Recurrente"),
    EXTRAORDINARIO("Extraordinario"),
}

/** Un ingreso ESPERADO (generado por una plantilla) no cuenta en balances hasta confirmarse RECIBIDO. */
enum class EstadoIngreso(val etiqueta: String) {
    ESPERADO("Esperado"),
    RECIBIDO("Recibido"),

    /** Ingreso generado que no se recibió en ese período: se conserva para no volver a generarlo. */
    OMITIDO("No recibido"),
}

/** De dónde nace un compromiso de pago. */
enum class OrigenCompromiso(val etiqueta: String) {
    UNICO("Gasto único"),
    RECURRENTE("Gasto recurrente"),
    CUOTA_PRESTAMO("Cuota de préstamo"),
    ABONO_PRESTAMO("Abono a préstamo"),
    ;

    /** Cuenta como gasto fijo en el dashboard. */
    val esFijo: Boolean get() = this == RECURRENTE || this == CUOTA_PRESTAMO
}

enum class TipoGasto(val etiqueta: String) {
    FIJO("Fijo"),
    VARIABLE("Variable"),
    EVENTUAL("Eventual"),
}

enum class TipoMonto(val etiqueta: String) {
    FIJO("Monto fijo"),
    VARIABLE("Monto variable"),
}

enum class MetodoPago(val etiqueta: String) {
    EFECTIVO("Efectivo"),
    TRANSFERENCIA("Transferencia"),
    TARJETA("Tarjeta"),
    OTRO("Otro"),
}

/** Estado calculado de un compromiso: nunca se guarda ni lo cambia el usuario. */
enum class EstadoCompromiso(val etiqueta: String) {
    PENDIENTE("Pendiente"),
    PARCIAL("Parcialmente pagado"),
    PAGADO("Pagado"),
    VENCIDO("Vencido"),
}
