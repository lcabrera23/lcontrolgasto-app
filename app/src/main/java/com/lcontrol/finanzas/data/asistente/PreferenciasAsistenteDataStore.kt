package com.lcontrol.finanzas.data.asistente

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.domain.asistente.PreferenciasAsistente
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.preferenciasAsistente: DataStore<Preferences> by preferencesDataStore(name = "preferencias_asistente")

@Singleton
class PreferenciasAsistenteDataStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val reloj: Reloj,
) : PreferenciasAsistente {

    override val haikuActivo: Flow<Boolean> = context.preferenciasAsistente.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[CLAVE_CONSENTIMIENTO] ?: false }
        .distinctUntilChanged()

    override suspend fun guardarHaikuActivo(activo: Boolean) {
        context.preferenciasAsistente.edit {
            it[CLAVE_CONSENTIMIENTO] = activo
            if (activo) it[CLAVE_FECHA] = reloj.ahora().toEpochMilli() else it.remove(CLAVE_FECHA)
        }
    }

    private companion object {
        val CLAVE_CONSENTIMIENTO = booleanPreferencesKey("lcontrol_ai_consentimiento")
        val CLAVE_FECHA = longPreferencesKey("lcontrol_ai_consentimiento_fecha")
    }
}
