package com.lcontrol.finanzas.data.backup

import androidx.room.withTransaction
import com.lcontrol.finanzas.BuildConfig
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.data.repository.aDominio
import com.lcontrol.finanzas.database.LControlDatabase
import com.lcontrol.finanzas.database.dao.RespaldoDao
import com.lcontrol.finanzas.database.entities.BeneficiarioEntity
import com.lcontrol.finanzas.database.entities.CategoriaEntity
import com.lcontrol.finanzas.database.entities.CompromisoEntity
import com.lcontrol.finanzas.database.entities.GastoRecurrenteEntity
import com.lcontrol.finanzas.database.entities.IngresoEntity
import com.lcontrol.finanzas.database.entities.IngresoRecurrenteEntity
import com.lcontrol.finanzas.database.entities.PagoEntity
import com.lcontrol.finanzas.database.entities.PrestamoEntity
import com.lcontrol.finanzas.database.views.CompromisoDetalleView
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.repository.RespaldoLeido
import com.lcontrol.finanzas.domain.repository.RespaldoRepositorio
import com.lcontrol.finanzas.domain.repository.ResumenRespaldo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.math.BigDecimal
import java.time.Instant
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.inject.Inject

/** Contenido del respaldo antes de cifrar. [esquema] = versión de la base de datos Room. */
@Serializable
internal data class DatosRespaldo(
    val formato: Int = 1,
    val esquema: Int,
    val app: String,
    val creadoEn: Long,
    val categorias: List<CategoriaEntity>,
    val beneficiarios: List<BeneficiarioEntity>,
    val ingresosRecurrentes: List<IngresoRecurrenteEntity>,
    val ingresos: List<IngresoEntity>,
    val gastosRecurrentes: List<GastoRecurrenteEntity>,
    val prestamos: List<PrestamoEntity>,
    val compromisos: List<CompromisoEntity>,
    val pagos: List<PagoEntity>,
) {
    fun resumen() = ResumenRespaldo(
        creadoEn = Instant.ofEpochMilli(creadoEn), versionApp = app, categorias = categorias.size, beneficiarios = beneficiarios.size,
        ingresos = ingresos.size, gastos = compromisos.size, pagos = pagos.size, prestamos = prestamos.size,
        plantillas = ingresosRecurrentes.size + gastosRecurrentes.size,
    )
}

private class RespaldoLeidoImpl(val datos: DatosRespaldo) : RespaldoLeido {
    override val resumen = datos.resumen()
}

class RespaldoRepositorioImpl internal constructor(
    private val db: LControlDatabase,
    private val dao: RespaldoDao,
    private val reloj: Reloj,
    private val iteraciones: Int,
) : RespaldoRepositorio {

    @Inject constructor(db: LControlDatabase, dao: RespaldoDao, reloj: Reloj) : this(db, dao, reloj, CifradoRespaldo.ITERACIONES)

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    override suspend fun exportar(destino: OutputStream, contrasena: CharArray): ResumenRespaldo {
        val datos = db.withTransaction {
            DatosRespaldo(
                esquema = ESQUEMA, app = BuildConfig.VERSION_NAME, creadoEn = reloj.ahora().toEpochMilli(),
                categorias = dao.categorias(), beneficiarios = dao.beneficiarios(), ingresosRecurrentes = dao.ingresosRecurrentes(),
                ingresos = dao.ingresos(), gastosRecurrentes = dao.gastosRecurrentes(), prestamos = dao.prestamos(),
                compromisos = dao.compromisos(), pagos = dao.pagos(),
            )
        }
        withContext(Dispatchers.Default) {
            val comprimido = ByteArrayOutputStream().also { b -> GZIPOutputStream(b).use { it.write(json.encodeToString(DatosRespaldo.serializer(), datos).toByteArray()) } }
            val cifrado = CifradoRespaldo.cifrar(comprimido.toByteArray(), contrasena, iteraciones)
            withContext(Dispatchers.IO) { destino.write(cifrado); destino.flush() }
        }
        return datos.resumen()
    }

    override suspend fun leer(origen: InputStream, contrasena: CharArray): RespaldoLeido = withContext(Dispatchers.Default) {
        val bytes = withContext(Dispatchers.IO) { origen.readBytes() }
        val plano = CifradoRespaldo.descifrar(bytes, contrasena)
        val datos = try {
            val texto = GZIPInputStream(ByteArrayInputStream(plano)).use { it.readBytes().decodeToString() }
            json.decodeFromString(DatosRespaldo.serializer(), texto)
        } catch (e: SerializationException) {
            throw ErrorNegocio("El respaldo está dañado")
        }
        if (datos.formato != 1 || datos.esquema > ESQUEMA) {
            throw ErrorNegocio("Este respaldo es de una versión más nueva de la app. Actualízala primero.")
        }
        validarReferencias(datos)
        RespaldoLeidoImpl(datos)
    }

    override suspend fun restaurar(respaldo: RespaldoLeido) {
        val d = (respaldo as RespaldoLeidoImpl).datos
        db.withTransaction {
            dao.borrarPagos(); dao.borrarCompromisos(); dao.borrarIngresos(); dao.borrarPrestamos()
            dao.borrarGastosRecurrentes(); dao.borrarIngresosRecurrentes(); dao.borrarBeneficiarios(); dao.borrarCategorias()
            dao.insertarCategorias(d.categorias); dao.insertarBeneficiarios(d.beneficiarios)
            dao.insertarIngresosRecurrentes(d.ingresosRecurrentes); dao.insertarIngresos(d.ingresos)
            dao.insertarGastosRecurrentes(d.gastosRecurrentes); dao.insertarPrestamos(d.prestamos)
            dao.insertarCompromisos(d.compromisos); dao.insertarPagos(d.pagos)
        }
    }

    override suspend fun exportarCsv(destino: OutputStream): Int {
        val hoy = reloj.hoy()
        var ingresos: List<IngresoEntity> = emptyList()
        var categorias: List<CategoriaEntity> = emptyList()
        var compromisos: List<CompromisoDetalleView> = emptyList()
        var pagos: List<PagoEntity> = emptyList()
        db.withTransaction {
            ingresos = dao.ingresos(); categorias = dao.categorias(); compromisos = dao.compromisosDetalle(); pagos = dao.pagos()
        }
        val nombreCategoria = categorias.associate { it.id to it.nombre }
        val porCompromiso = compromisos.associateBy { it.id }

        val filas = mutableListOf<List<String>>()
        ingresos.sortedBy { it.fechaRecepcion }.forEach {
            filas += listOf("Ingreso", it.fechaRecepcion.toString(), "", it.descripcion, nombreCategoria[it.categoriaId].orEmpty(), it.origen.orEmpty(),
                monto(it.montoCentavos), "", "", it.estado.etiqueta, "", it.observaciones.orEmpty())
        }
        compromisos.sortedBy { it.fechaVencimiento }.forEach { v ->
            val c = v.aDominio(hoy)
            filas += listOf("Gasto", v.fechaRegistro.toString(), v.fechaVencimiento.toString(), v.descripcion, v.categoriaNombre, v.beneficiarioNombre.orEmpty(),
                monto(v.montoCentavos), monto(c.pagado.centavos), monto(c.saldo.centavos), if (v.anulado) "Anulado" else c.estado.etiqueta, "", v.observaciones.orEmpty())
        }
        pagos.sortedBy { it.fecha }.forEach { p ->
            val c = porCompromiso[p.compromisoId]
            filas += listOf("Pago", p.fecha.toString(), "", c?.descripcion.orEmpty(), c?.categoriaNombre.orEmpty(), c?.beneficiarioNombre.orEmpty(),
                monto(p.montoCentavos), "", "", "", p.metodo?.etiqueta.orEmpty(), p.observaciones.orEmpty())
        }
        withContext(Dispatchers.IO) {
            val w = destino.bufferedWriter(Charsets.UTF_8)
            w.write("﻿")
            w.write(CABECERA_CSV.joinToString(",") { csv(it) }); w.write("\r\n")
            filas.forEach { f -> w.write(f.joinToString(",") { csv(it) }); w.write("\r\n") }
            w.flush()
        }
        return filas.size
    }

    private fun validarReferencias(d: DatosRespaldo) {
        val cat = d.categorias.map { it.id }.toSet()
        val ben = d.beneficiarios.map { it.id }.toSet()
        val ir = d.ingresosRecurrentes.map { it.id }.toSet()
        val gr = d.gastosRecurrentes.map { it.id }.toSet()
        val pr = d.prestamos.map { it.id }.toSet()
        val co = d.compromisos.map { it.id }.toSet()
        val ok = d.ingresosRecurrentes.all { it.categoriaId in cat } &&
            d.ingresos.all { it.categoriaId in cat && (it.ingresoRecurrenteId == null || it.ingresoRecurrenteId in ir) } &&
            d.gastosRecurrentes.all { it.categoriaId in cat && (it.beneficiarioId == null || it.beneficiarioId in ben) } &&
            d.prestamos.all { it.categoriaId in cat && it.beneficiarioId in ben } &&
            d.compromisos.all {
                it.categoriaId in cat && (it.beneficiarioId == null || it.beneficiarioId in ben) &&
                    (it.gastoRecurrenteId == null || it.gastoRecurrenteId in gr) && (it.prestamoId == null || it.prestamoId in pr)
            } &&
            d.pagos.all { it.compromisoId in co && it.montoCentavos > 0 }
        if (!ok) throw ErrorNegocio("El respaldo está incompleto o dañado (referencias rotas). No se restauró nada.")
    }

    private companion object {
        const val ESQUEMA = 1
        val CABECERA_CSV = listOf("Tipo", "Fecha", "Vencimiento", "Descripción", "Categoría", "Beneficiario/Origen", "Monto", "Pagado", "Saldo", "Estado", "Método", "Notas")

        fun monto(centavos: Long): String = BigDecimal.valueOf(centavos, 2).toPlainString()

        /** Comillas solo si hace falta; evita fórmulas al abrir en Excel (=, +, -, @). */
        fun csv(v: String): String {
            val seguro = if (v.isNotEmpty() && v[0] in "=+@") "'$v" else v
            return if (seguro.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + seguro.replace("\"", "\"\"") + "\"" else seguro
        }
    }
}
