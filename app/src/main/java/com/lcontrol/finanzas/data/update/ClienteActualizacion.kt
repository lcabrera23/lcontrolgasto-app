package com.lcontrol.finanzas.data.update

import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.InfoVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/**
 * Único código de la app que usa la red: GET de version.json y del APK.
 * Sin parámetros, cookies ni identificadores: el servidor no recibe nada del usuario.
 */
class ClienteActualizacion(private val json: Json = Json { ignoreUnknownKeys = true }) {

    suspend fun leerManifiesto(url: String): InfoVersion = withContext(Dispatchers.IO) {
        val texto = abrir(url).use { c ->
            val bytes = c.inputStream.use { it.readNBytesCompat(MAX_MANIFIESTO + 1) }
            if (bytes.size > MAX_MANIFIESTO) throw ErrorNegocio("La respuesta del servidor es demasiado grande")
            bytes.decodeToString()
        }
        try {
            json.decodeFromString(InfoVersion.serializer(), texto)
        } catch (_: SerializationException) {
            throw ErrorNegocio("El archivo version.json del servidor no es válido")
        } catch (_: IllegalArgumentException) {
            throw ErrorNegocio("El archivo version.json del servidor no es válido")
        }
    }

    /** Descarga a [destino] informando el progreso; devuelve el SHA-256 en hexadecimal. */
    suspend fun descargar(url: String, tamanoEsperado: Long, destino: File, onProgreso: (Float) -> Unit): String =
        withContext(Dispatchers.IO) {
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            abrir(url).use { c ->
                c.inputStream.use { entrada ->
                    destino.outputStream().use { salida ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = entrada.read(buffer)
                            if (n < 0) break
                            total += n
                            if (total > tamanoEsperado) throw ErrorNegocio("El archivo descargado no coincide con el publicado")
                            digest.update(buffer, 0, n)
                            salida.write(buffer, 0, n)
                            onProgreso(total.toFloat() / tamanoEsperado)
                        }
                    }
                }
            }
            if (total != tamanoEsperado) throw ErrorNegocio("La descarga quedó incompleta. Inténtalo de nuevo.")
            digest.digest().joinToString("") { "%02x".format(it) }
        }

    private fun abrir(url: String): Conexion {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.instanceFollowRedirects = true // Android no sigue redirecciones de HTTPS a HTTP.
        c.useCaches = false
        c.setRequestProperty("Accept-Encoding", "identity")
        try {
            val codigo = c.responseCode
            if (codigo != HttpURLConnection.HTTP_OK) {
                c.disconnect()
                throw ErrorNegocio(if (codigo == 404) "No se encontró la actualización en el servidor" else "El servidor respondió con error $codigo")
            }
        } catch (e: IOException) {
            c.disconnect()
            throw ErrorNegocio("Sin conexión con el servidor de actualizaciones")
        }
        return Conexion(c)
    }

    private class Conexion(private val c: HttpURLConnection) : AutoCloseable {
        val inputStream get() = c.inputStream
        override fun close() = c.disconnect()
    }

    private companion object {
        const val MAX_MANIFIESTO = 64 * 1024
    }
}

private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
    val salida = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (salida.size() < max) {
        val n = read(buffer, 0, minOf(buffer.size, max - salida.size()))
        if (n < 0) break
        salida.write(buffer, 0, n)
    }
    return salida.toByteArray()
}
