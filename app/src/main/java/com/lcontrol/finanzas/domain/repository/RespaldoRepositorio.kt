package com.lcontrol.finanzas.domain.repository

import java.io.InputStream
import java.io.OutputStream
import java.time.Instant

/** Qué contiene un respaldo, para mostrarlo antes de restaurar. */
data class ResumenRespaldo(
    val creadoEn: Instant,
    val versionApp: String,
    val categorias: Int,
    val beneficiarios: Int,
    val ingresos: Int,
    val gastos: Int,
    val pagos: Int,
    val prestamos: Int,
    val plantillas: Int,
)

/** Respaldo ya descifrado y validado, listo para restaurar. */
interface RespaldoLeido {
    val resumen: ResumenRespaldo
}

interface RespaldoRepositorio {
    /** Escribe un respaldo cifrado con la contraseña. El destino lo elige el usuario (selector de archivos). */
    suspend fun exportar(destino: OutputStream, contrasena: CharArray): ResumenRespaldo

    /** Descifra y valida sin tocar la base de datos. Lanza ErrorNegocio si la contraseña o el archivo no sirven. */
    suspend fun leer(origen: InputStream, contrasena: CharArray): RespaldoLeido

    /** Reemplaza todos los datos por los del respaldo, en una sola transacción (todo o nada). */
    suspend fun restaurar(respaldo: RespaldoLeido)

    /** Movimientos en CSV (UTF-8 con BOM, compatible con Excel). Devuelve la cantidad de filas. */
    suspend fun exportarCsv(destino: OutputStream): Int
}
