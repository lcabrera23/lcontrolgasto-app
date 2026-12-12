package com.lcontrol.finanzas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.data.asistente.ConversacionRepositorioImpl
import com.lcontrol.finanzas.database.asistente.AsistenteDatabase
import com.lcontrol.finanzas.domain.asistente.MensajeAsistente
import com.lcontrol.finanzas.domain.asistente.OrigenRespuesta
import com.lcontrol.finanzas.domain.asistente.Recomendacion
import com.lcontrol.finanzas.domain.asistente.RolMensaje
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AsistenteDatabaseTest {

    private class RelojFijo : Reloj {
        override fun hoy(): LocalDate = LocalDate.of(2026, 12, 11)
        override fun ahora(): Instant = Instant.parse("2026-12-11T12:00:00Z")
    }

    private lateinit var db: AsistenteDatabase
    private lateinit var repo: ConversacionRepositorioImpl

    @Before fun crear() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AsistenteDatabase::class.java).build()
        repo = ConversacionRepositorioImpl(db.conversacionDao(), RelojFijo())
    }

    @After fun cerrar() = db.close()

    private fun msg(conv: Long, rol: RolMensaje, texto: String, t: Long, recs: List<Recomendacion> = emptyList()) =
        MensajeAsistente(conversacionId = conv, rol = rol, texto = texto, origen = if (rol == RolMensaje.ASISTENTE) OrigenRespuesta.LOCAL else null, recomendaciones = recs, creadoEn = t)

    @Test fun `guarda mensajes con recomendaciones y devuelve los ultimos en orden`() = runBlocking<Unit> {
        val conv = repo.crear("¿Cuánto puedo ahorrar?")
        repo.agregar(msg(conv, RolMensaje.USUARIO, "uno", 1))
        repo.agregar(msg(conv, RolMensaje.ASISTENTE, "dos", 2, listOf(Recomendacion(titulo = "Ahorra", accion = "Aparta RD$ 1,000.00"))))
        repo.agregar(msg(conv, RolMensaje.USUARIO, "tres", 3))

        val todos = repo.observarMensajes(conv).first()
        assertEquals(listOf("uno", "dos", "tres"), todos.map { it.texto })
        assertEquals("Ahorra", todos[1].recomendaciones.single().titulo)
        assertEquals(OrigenRespuesta.LOCAL, todos[1].origen)
        assertEquals(listOf("dos", "tres"), repo.ultimos(conv, 2).map { it.texto })
        assertEquals(3L, repo.observarConversaciones().first().single().actualizadaEn)
    }

    @Test fun `borrar una conversacion elimina sus mensajes y borrar todo vacia el historial`() = runBlocking<Unit> {
        val a = repo.crear("A")
        val b = repo.crear("B")
        repo.agregar(msg(a, RolMensaje.USUARIO, "a1", 1))
        repo.agregar(msg(b, RolMensaje.USUARIO, "b1", 2))

        repo.eliminar(a)
        assertTrue(repo.observarMensajes(a).first().isEmpty())
        assertEquals(listOf("B"), repo.observarConversaciones().first().map { it.titulo })

        repo.eliminarTodo()
        assertTrue(repo.observarConversaciones().first().isEmpty())
        assertTrue(repo.observarMensajes(b).first().isEmpty())
    }
}
