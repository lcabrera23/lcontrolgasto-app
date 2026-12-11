package com.lcontrol.finanzas.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lcontrol.finanzas.domain.model.ModoTema
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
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

    private companion object {
        val CLAVE_TEMA = stringPreferencesKey("modo_tema")
    }
}
