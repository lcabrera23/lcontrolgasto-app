package com.lcontrol.finanzas.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lcontrol.finanzas.domain.model.ConfigRecordatorios
import com.lcontrol.finanzas.domain.model.ConfigSeguridad
import com.lcontrol.finanzas.domain.model.DatosPin
import com.lcontrol.finanzas.domain.model.ModoTema
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "preferencias")

/** Preferencias de la app (no financieras). Los datos financieros viven solo en Room. */
@Singleton
class PreferenciasDataStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : PreferenciasRepositorio {

    private val datos: Flow<Preferences> = context.dataStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    override val modoTema: Flow<ModoTema> = datos
        .map { p -> p[CLAVE_TEMA]?.let { v -> ModoTema.entries.firstOrNull { it.name == v } } ?: ModoTema.SISTEMA }
        .distinctUntilChanged()

    override suspend fun guardarModoTema(modo: ModoTema) {
        context.dataStore.edit { it[CLAVE_TEMA] = modo.name }
    }

    override val recordatorios: Flow<ConfigRecordatorios> = datos
        .map { p ->
            val defecto = ConfigRecordatorios()
            ConfigRecordatorios(
                activos = p[CLAVE_AVISOS] ?: defecto.activos,
                diasAnticipacion = p[CLAVE_DIAS] ?: defecto.diasAnticipacion,
                hora = p[CLAVE_HORA] ?: defecto.hora,
            )
        }
        .distinctUntilChanged()

    override suspend fun guardarRecordatorios(config: ConfigRecordatorios) {
        context.dataStore.edit {
            it[CLAVE_AVISOS] = config.activos
            it[CLAVE_DIAS] = config.diasAnticipacion.coerceIn(0, 7)
            it[CLAVE_HORA] = config.hora.coerceIn(0, 23)
        }
    }

    override suspend fun ultimoAviso(): LocalDate? = datos.first()[CLAVE_ULTIMO_AVISO]?.let(LocalDate::ofEpochDay)

    override suspend fun guardarUltimoAviso(fecha: LocalDate) {
        context.dataStore.edit { it[CLAVE_ULTIMO_AVISO] = fecha.toEpochDay() }
    }

    override val ultimoRespaldo: Flow<LocalDate?> = datos
        .map { p -> p[CLAVE_ULTIMO_RESPALDO]?.let(LocalDate::ofEpochDay) }
        .distinctUntilChanged()

    override suspend fun guardarUltimoRespaldo(fecha: LocalDate) {
        context.dataStore.edit { it[CLAVE_ULTIMO_RESPALDO] = fecha.toEpochDay() }
    }

    override val seguridad: Flow<ConfigSeguridad> = datos
        .map { p ->
            ConfigSeguridad(
                pinActivo = p[CLAVE_PIN_HASH] != null,
                biometria = p[CLAVE_PIN_HASH] != null && (p[CLAVE_BIOMETRIA] ?: false),
                bloqueoMinutos = p[CLAVE_BLOQUEO_MIN] ?: 0,
                ocultarPantalla = p[CLAVE_OCULTAR] ?: false,
            )
        }
        .distinctUntilChanged()

    override suspend fun guardarSeguridad(config: ConfigSeguridad) {
        context.dataStore.edit {
            it[CLAVE_BIOMETRIA] = config.biometria
            it[CLAVE_BLOQUEO_MIN] = config.bloqueoMinutos.coerceIn(0, 60)
            it[CLAVE_OCULTAR] = config.ocultarPantalla
        }
    }

    override suspend fun pin(): DatosPin? {
        val p = datos.first()
        val hash = p[CLAVE_PIN_HASH] ?: return null
        return DatosPin(hash, p[CLAVE_PIN_SAL] ?: return null, p[CLAVE_PIN_ITER] ?: return null, p[CLAVE_PIN_FALLIDOS] ?: 0, p[CLAVE_PIN_ESPERA] ?: 0)
    }

    override suspend fun guardarPin(datos: DatosPin?) {
        context.dataStore.edit {
            if (datos == null) {
                it.remove(CLAVE_PIN_HASH)
                it.remove(CLAVE_PIN_SAL)
                it.remove(CLAVE_PIN_ITER)
                it.remove(CLAVE_PIN_FALLIDOS)
                it.remove(CLAVE_PIN_ESPERA)
                it[CLAVE_BIOMETRIA] = false
            } else {
                it[CLAVE_PIN_HASH] = datos.hash
                it[CLAVE_PIN_SAL] = datos.sal
                it[CLAVE_PIN_ITER] = datos.iteraciones
                it[CLAVE_PIN_FALLIDOS] = datos.fallidos
                it[CLAVE_PIN_ESPERA] = datos.esperarHastaMillis
            }
        }
    }

    override val asistenteVisto: Flow<Boolean> = datos.map { it[CLAVE_ASISTENTE] ?: false }.distinctUntilChanged()

    override suspend fun marcarAsistenteVisto() {
        context.dataStore.edit { it[CLAVE_ASISTENTE] = true }
    }

    override suspend fun ultimaVerificacion(): Long? = datos.first()[CLAVE_ULTIMA_VERIFICACION]

    override suspend fun guardarUltimaVerificacion(millis: Long) {
        context.dataStore.edit { it[CLAVE_ULTIMA_VERIFICACION] = millis }
    }

    private companion object {
        val CLAVE_ULTIMA_VERIFICACION = longPreferencesKey("actualizacion_ultima")
        val CLAVE_PIN_HASH = stringPreferencesKey("pin_hash")
        val CLAVE_PIN_SAL = stringPreferencesKey("pin_sal")
        val CLAVE_PIN_ITER = intPreferencesKey("pin_iteraciones")
        val CLAVE_PIN_FALLIDOS = intPreferencesKey("pin_fallidos")
        val CLAVE_PIN_ESPERA = longPreferencesKey("pin_esperar_hasta")
        val CLAVE_BIOMETRIA = booleanPreferencesKey("biometria")
        val CLAVE_BLOQUEO_MIN = intPreferencesKey("bloqueo_minutos")
        val CLAVE_OCULTAR = booleanPreferencesKey("ocultar_pantalla")
        val CLAVE_ASISTENTE = booleanPreferencesKey("asistente_visto")
        val CLAVE_ULTIMO_RESPALDO = longPreferencesKey("respaldo_ultimo")
        val CLAVE_TEMA = stringPreferencesKey("modo_tema")
        val CLAVE_AVISOS = booleanPreferencesKey("avisos_activos")
        val CLAVE_DIAS = intPreferencesKey("avisos_dias")
        val CLAVE_HORA = intPreferencesKey("avisos_hora")
        val CLAVE_ULTIMO_AVISO = longPreferencesKey("avisos_ultimo")
    }
}
