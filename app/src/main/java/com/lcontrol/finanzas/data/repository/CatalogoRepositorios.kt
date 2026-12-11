package com.lcontrol.finanzas.data.repository

import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.database.dao.BeneficiarioDao
import com.lcontrol.finanzas.database.dao.CategoriaDao
import com.lcontrol.finanzas.database.entities.BeneficiarioEntity
import com.lcontrol.finanzas.database.entities.CategoriaEntity
import com.lcontrol.finanzas.domain.model.Beneficiario
import com.lcontrol.finanzas.domain.model.Categoria
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.repository.BeneficiarioRepositorio
import com.lcontrol.finanzas.domain.repository.CategoriaRepositorio
import com.lcontrol.finanzas.domain.repository.ResultadoEliminacion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class CategoriaRepositorioImpl @Inject constructor(
    private val dao: CategoriaDao,
    private val reloj: Reloj,
) : CategoriaRepositorio {

    override fun observar(tipo: TipoCategoria, incluirInactivas: Boolean): Flow<List<Categoria>> =
        dao.observarPorTipo(tipo, incluirInactivas).map { lista -> lista.map { it.aDominio() } }

    override suspend fun obtener(id: Long): Categoria? = dao.obtener(id)?.aDominio()

    override suspend fun guardar(id: Long, nombre: String, tipo: TipoCategoria, icono: String?, activa: Boolean): Long {
        val limpio = Validar.texto(nombre, "El nombre")
        val existente = dao.buscarPorNombre(tipo, limpio)
        if (existente != null && existente.id != id) throw ErrorNegocio("Ya existe la categoría \"${existente.nombre}\"")
        val ahora = reloj.ahora().toEpochMilli()
        if (id == 0L) {
            return dao.insertar(CategoriaEntity(nombre = limpio, tipo = tipo, icono = icono, activa = activa, creadoEn = ahora, actualizadoEn = ahora))
        }
        val actual = dao.obtener(id) ?: throw ErrorNegocio("La categoría ya no existe")
        dao.actualizar(actual.copy(nombre = limpio, icono = icono, activa = activa, actualizadoEn = ahora))
        return id
    }

    override suspend fun eliminar(id: Long): ResultadoEliminacion {
        if (dao.estaEnUso(id)) {
            val actual = dao.obtener(id) ?: return ResultadoEliminacion.ELIMINADO
            dao.actualizar(actual.copy(activa = false, actualizadoEn = reloj.ahora().toEpochMilli()))
            return ResultadoEliminacion.DESACTIVADO
        }
        dao.eliminar(id)
        return ResultadoEliminacion.ELIMINADO
    }

    override suspend fun sembrarSiVacio() {
        if (dao.contar() > 0) return
        val ahora = reloj.ahora().toEpochMilli()
        val semilla = CATEGORIAS_GASTO.map { (n, i) -> CategoriaEntity(nombre = n, tipo = TipoCategoria.GASTO, icono = i, creadoEn = ahora, actualizadoEn = ahora) } +
            CATEGORIAS_INGRESO.map { (n, i) -> CategoriaEntity(nombre = n, tipo = TipoCategoria.INGRESO, icono = i, creadoEn = ahora, actualizadoEn = ahora) }
        dao.insertarSiNoExiste(semilla)
    }

    private companion object {
        /** Basadas en lo que el usuario registraba en la web (Casa, Luz, Internet, Comida, Niños, Gym, pasaje, préstamo, tarjeta, ahorros). */
        val CATEGORIAS_GASTO = listOf(
            "Casa" to "casa", "Luz" to "luz", "Internet" to "internet", "Agua" to "agua", "Comida" to "comida",
            "Niños" to "ninos", "Gimnasio" to "gimnasio", "Transporte" to "transporte", "Préstamos" to "prestamo",
            "Tarjeta" to "tarjeta", "Ahorros" to "ahorro", "Salud" to "salud", "Educación" to "educacion", "Otros" to "otros",
        )
        val CATEGORIAS_INGRESO = listOf(
            "Sueldo" to "sueldo", "Trabajos independientes" to "freelance", "Ingresos adicionales" to "extra", "Otros ingresos" to "otros",
        )
    }
}

class BeneficiarioRepositorioImpl @Inject constructor(
    private val dao: BeneficiarioDao,
    private val reloj: Reloj,
) : BeneficiarioRepositorio {

    override fun observar(incluirInactivos: Boolean): Flow<List<Beneficiario>> =
        dao.observarTodos(incluirInactivos).map { lista -> lista.map { it.aDominio() } }

    override suspend fun obtener(id: Long): Beneficiario? = dao.obtener(id)?.aDominio()

    override suspend fun guardar(id: Long, nombre: String, telefono: String?, notas: String?, activo: Boolean): Long {
        val limpio = Validar.texto(nombre, "El nombre")
        val existente = dao.buscarPorNombre(limpio)
        if (existente != null && existente.id != id) throw ErrorNegocio("Ya existe \"${existente.nombre}\"")
        val ahora = reloj.ahora().toEpochMilli()
        if (id == 0L) {
            return dao.insertar(
                BeneficiarioEntity(nombre = limpio, telefono = Validar.opcional(telefono), notas = Validar.opcional(notas), activo = activo, creadoEn = ahora, actualizadoEn = ahora),
            )
        }
        val actual = dao.obtener(id) ?: throw ErrorNegocio("El beneficiario ya no existe")
        dao.actualizar(actual.copy(nombre = limpio, telefono = Validar.opcional(telefono), notas = Validar.opcional(notas), activo = activo, actualizadoEn = ahora))
        return id
    }

    override suspend fun eliminar(id: Long): ResultadoEliminacion {
        if (dao.estaEnUso(id)) {
            val actual = dao.obtener(id) ?: return ResultadoEliminacion.ELIMINADO
            dao.actualizar(actual.copy(activo = false, actualizadoEn = reloj.ahora().toEpochMilli()))
            return ResultadoEliminacion.DESACTIVADO
        }
        dao.eliminar(id)
        return ResultadoEliminacion.ELIMINADO
    }
}
