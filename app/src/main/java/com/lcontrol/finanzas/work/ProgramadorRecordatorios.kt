package com.lcontrol.finanzas.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.lcontrol.finanzas.domain.model.ConfigRecordatorios
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Programa la tarea diaria cerca de la hora elegida. Sin alarmas exactas:
 * Android puede retrasarla unos minutos para ahorrar batería.
 */
@Singleton
class ProgramadorRecordatorios @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val wm get() = WorkManager.getInstance(context)

    /** La tarea también genera los compromisos recurrentes, así que se programa aunque los avisos estén apagados. */
    fun programar(config: ConfigRecordatorios, reemplazar: Boolean = false) {
        val ahora = LocalDateTime.now()
        var proxima = ahora.toLocalDate().atTime(LocalTime.of(config.hora, 0))
        if (!proxima.isAfter(ahora)) proxima = proxima.plusDays(1)
        val solicitud = PeriodicWorkRequestBuilder<RecordatoriosWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(Duration.between(ahora, proxima).toMinutes(), TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(
            NOMBRE,
            if (reemplazar) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
            solicitud,
        )
    }

    /** Muestra ahora los avisos actuales (para probar la configuración). */
    fun probarAhora() {
        wm.enqueue(OneTimeWorkRequestBuilder<RecordatoriosWorker>().setInputData(workDataOf(RecordatoriosWorker.FORZAR to true)).build())
    }

    private companion object {
        const val NOMBRE = "recordatorios_diarios"
    }
}
