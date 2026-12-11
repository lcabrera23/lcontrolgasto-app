package com.lcontrol.finanzas.data.repository

import com.lcontrol.finanzas.core.dinero.Dinero
import com.lcontrol.finanzas.database.dao.IngresoConCategoria
import com.lcontrol.finanzas.database.dao.IngresoRecurrenteConCategoria
import com.lcontrol.finanzas.database.entities.BeneficiarioEntity
import com.lcontrol.finanzas.database.entities.CategoriaEntity
import com.lcontrol.finanzas.database.entities.IngresoRecurrenteEntity
import com.lcontrol.finanzas.database.entities.GastoRecurrenteEntity
import com.lcontrol.finanzas.database.dao.GastoRecurrenteConDetalle
import com.lcontrol.finanzas.domain.model.GastoRecurrente
import com.lcontrol.finanzas.domain.calculo.Recurrencia
import com.lcontrol.finanzas.domain.model.Beneficiario
import com.lcontrol.finanzas.domain.model.Categoria
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.Ingreso
import com.lcontrol.finanzas.domain.model.IngresoRecurrente

internal fun CategoriaEntity.aDominio() = Categoria(id, nombre, tipo, icono, activa)

internal fun BeneficiarioEntity.aDominio() = Beneficiario(id, nombre, telefono, notas, activo)

internal fun IngresoConCategoria.aDominio() = Ingreso(
    id = ingreso.id,
    descripcion = ingreso.descripcion,
    categoriaId = ingreso.categoriaId,
    categoria = categoriaNombre,
    categoriaIcono = categoriaIcono,
    origen = ingreso.origen,
    monto = Dinero(ingreso.montoCentavos),
    fechaRecepcion = ingreso.fechaRecepcion,
    tipo = ingreso.tipo,
    estado = ingreso.estado,
    observaciones = ingreso.observaciones,
    ingresoRecurrenteId = ingreso.ingresoRecurrenteId,
)

internal fun IngresoRecurrenteEntity.recurrencia() = Recurrencia(frecuencia, dia1, dia2, mesAnual, fechaInicio, fechaFin)

internal fun IngresoRecurrenteConCategoria.aDominio() = plantilla.aDominio(categoriaNombre)

internal fun IngresoRecurrenteEntity.aDominio(categoria: String) = IngresoRecurrente(
    id = id,
    descripcion = descripcion,
    categoriaId = categoriaId,
    categoria = categoria,
    origen = origen,
    monto = Dinero(montoCentavos),
    recurrencia = recurrencia(),
    estado = estado,
    observaciones = observaciones,
)

internal fun GastoRecurrenteEntity.recurrencia() = Recurrencia(frecuencia, dia1, dia2, mesAnual, fechaInicio, fechaFin)

internal fun GastoRecurrenteConDetalle.aDominio() = GastoRecurrente(
    id = plantilla.id,
    nombre = plantilla.nombre,
    categoriaId = plantilla.categoriaId,
    categoria = categoriaNombre,
    categoriaIcono = categoriaIcono,
    beneficiarioId = plantilla.beneficiarioId,
    beneficiario = beneficiarioNombre,
    monto = Dinero(plantilla.montoEsperadoCentavos),
    tipoMonto = plantilla.tipoMonto,
    recurrencia = plantilla.recurrencia(),
    estado = plantilla.estado,
    observaciones = plantilla.observaciones,
)

/** Validaciones comunes de formularios (docs/ARQUITECTURA.md §9). */
internal object Validar {
    const val LARGO_MAXIMO = 80

    fun texto(valor: String, campo: String): String {
        val limpio = valor.trim()
        if (limpio.isEmpty()) throw ErrorNegocio("$campo es obligatorio")
        if (limpio.length > LARGO_MAXIMO) throw ErrorNegocio("$campo admite hasta $LARGO_MAXIMO caracteres")
        return limpio
    }

    fun opcional(valor: String?): String? = valor?.trim()?.takeIf { it.isNotEmpty() }

    fun monto(monto: Dinero) {
        if (!monto.esPositivo) throw ErrorNegocio("El monto debe ser mayor que cero")
        if (monto.centavos > Dinero.MAXIMO_CENTAVOS) throw ErrorNegocio("El monto supera el máximo permitido")
    }
}
