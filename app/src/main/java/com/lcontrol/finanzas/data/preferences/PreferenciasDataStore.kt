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

    private companion object {
        val CLAVE_ULTIMO_RESPALDO = longPreferencesKey("respaldo_ultimo")
        val CLAVE_TEMA = stringPreferencesKey("modo_tema")
        val CLAVE_AVISOS = booleanPreferencesKey("avisos_activos")
        val CLAVE_DIAS = intPreferencesKey("avisos_dias")
        val CLAVE_HORA = intPreferencesKey("avisos_hora")
        val CLAVE_ULTIMO_AVISO = longPreferencesKey("avisos_ultimo")
    }
}
