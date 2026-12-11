package com.lcontrol.finanzas.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.core.fecha.primerDia
import com.lcontrol.finanzas.domain.calculo.ArmadorRecordatorios
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import com.lcontrol.finanzas.domain.repository.ResumenRepositorio
import com.lcontrol.finanzas.domain.usecase.GenerarRecurrentesUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.YearMonth

/**
 * Tarea diaria: genera los compromisos del período (idempotente) y avisa de lo que vence.
 * No usa red. Con [FORZAR] = true muestra los avisos aunque ya se hayan mostrado hoy (botón "Probar").
 */
@HiltWorker
class RecordatoriosWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val generarRecurrentes: GenerarRecurrentesUseCase,
    private val resumen: ResumenRepositorio,
    private val preferencias: PreferenciasRepositorio,
    private val notificador: Notificador,
    private val reloj: Reloj,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        generarRecurrentes()
        val config = preferencias.recordatorios.first()
        val hoy = reloj.hoy()
        val forzar = inputData.getBoolean(FORZAR, false)
        if ((config.activos && preferencias.ultimoAviso() != hoy) || forzar) {
            val mes = YearMonth.from(hoy)
            val compromisos = resumen.observarAtrasados(mes).first() +
                resumen.observarPorVencer(mes.primerDia, hoy.plusDays(config.diasAnticipacion.toLong())).first()
            val avisos = ArmadorRecordatorios.armar(compromisos, hoy, config.diasAnticipacion)
            notificador.mostrar(avisos)
            if (!forzar) preferencias.guardarUltimoAviso(hoy)
        }
        Result.success()
    } catch (e: Exception) {
        Log.e("LControl", "Error en recordatorios", e)
        Result.retry()
    }

    companion object {
        const val FORZAR = "forzar"
    }
}
