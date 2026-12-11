package com.lcontrol.finanzas.data.update

import com.lcontrol.finanzas.domain.model.ErrorNegocio
import com.lcontrol.finanzas.domain.model.EstadoActualizacion
import com.lcontrol.finanzas.domain.model.InfoVersion
import com.lcontrol.finanzas.domain.model.ReglasActualizacion
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.security.MessageDigest

class ActualizacionTest {

    private val info = InfoVersion(
        versionCode = 3,
        versionName = "1.2.0",
        minSupportedVersionCode = 2,
        apkUrl = "https://servidor/lcontrol/LControlGasto-1.2.0.apk",
        apkSha256 = "a".repeat(64),
        apkSizeBytes = 1000,
    )

    private lateinit var servidor: HttpServer
    private val rutas = mutableMapOf<String, ByteArray>()

    @Before fun arrancar() {
        servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/") { ex ->
            val cuerpo = rutas[ex.requestURI.path]
            if (cuerpo == null) {
                ex.sendResponseHeaders(404, -1)
            } else {
                ex.sendResponseHeaders(200, cuerpo.size.toLong())
                ex.responseBody.use { it.write(cuerpo) }
            }
            ex.close()
        }
        servidor.start()
    }

    @After fun parar() = servidor.stop(0)

    private fun url(ruta: String) = "http://127.0.0.1:${servidor.address.port}$ruta"

    @Test fun compara_versiones_y_marca_obligatoria() {
        assertEquals(EstadoActualizacion.Disponible(info, obligatoria = false), ReglasActualizacion.evaluar(info, versionActual = 2))
        assertEquals(EstadoActualizacion.Disponible(info, obligatoria = true), ReglasActualizacion.evaluar(info, versionActual = 1))
        assertTrue(ReglasActualizacion.evaluar(info, versionActual = 3) is EstadoActualizacion.AlDia)
        assertTrue(ReglasActualizacion.evaluar(info, versionActual = 4) is EstadoActualizacion.AlDia)
    }

    @Test fun rechaza_manifiestos_inseguros_o_incompletos() {
        assertNull(ReglasActualizacion.problema(info))
        assertNotNull(ReglasActualizacion.problema(info.copy(apkUrl = "http://servidor/app.apk")))
        assertNotNull(ReglasActualizacion.problema(info.copy(apkUrl = "http://localhost:8765/app.apk")))
        assertNull(ReglasActualizacion.problema(info.copy(apkUrl = "http://localhost:8765/app.apk"), permitirHttpLocal = true))
        assertNotNull(ReglasActualizacion.problema(info.copy(apkSha256 = "xyz")))
        assertNotNull(ReglasActualizacion.problema(info.copy(apkSizeBytes = 0)))
        assertNotNull(ReglasActualizacion.problema(info.copy(versionCode = 0)))
    }

    @Test fun lee_version_json_ignorando_campos_nuevos() = runBlocking {
        rutas["/version.json"] = """
            {"versionCode":3,"versionName":"1.2.0","minSupportedVersionCode":2,
             "apkUrl":"https://servidor/a.apk","apkSha256":"${"b".repeat(64)}","apkSizeBytes":10,
             "publishedAt":"2026-12-11","releaseNotes":["Préstamos","Correcciones"],"campoFuturo":true}
        """.trimIndent().toByteArray()
        val leido = ClienteActualizacion().leerManifiesto(url("/version.json"))
        assertEquals(3, leido.versionCode)
        assertEquals(listOf("Préstamos", "Correcciones"), leido.releaseNotes)
    }

    @Test fun errores_de_servidor_y_json_dan_mensajes_claros() = runBlocking {
        rutas["/malo.json"] = "{no es json".toByteArray()
        val noExiste = runCatching { ClienteActualizacion().leerManifiesto(url("/nada.json")) }.exceptionOrNull()
        assertTrue(noExiste is ErrorNegocio && noExiste.message!!.contains("No se encontró"))
        val malo = runCatching { ClienteActualizacion().leerManifiesto(url("/malo.json")) }.exceptionOrNull()
        assertTrue(malo is ErrorNegocio && malo.message!!.contains("no es válido"))
    }

    @Test fun descarga_calcula_sha256_y_rechaza_tamano_distinto() = runBlocking {
        val apk = ByteArray(200_000) { (it % 251).toByte() }
        rutas["/app.apk"] = apk
        val destino = File.createTempFile("lcontrol", ".apk").apply { deleteOnExit() }
        var ultimo = 0f
        val sha = ClienteActualizacion().descargar(url("/app.apk"), apk.size.toLong(), destino) { ultimo = it }
        val esperado = MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }
        assertEquals(esperado, sha)
        assertEquals(1f, ultimo)
        assertTrue(destino.readBytes().contentEquals(apk))

        val menor = runCatching { ClienteActualizacion().descargar(url("/app.apk"), apk.size - 1L, destino) {} }.exceptionOrNull()
        assertTrue(menor is ErrorNegocio)
        val mayor = runCatching { ClienteActualizacion().descargar(url("/app.apk"), apk.size + 1L, destino) {} }.exceptionOrNull()
        assertTrue(mayor is ErrorNegocio && mayor.message!!.contains("incompleta"))
    }
}
