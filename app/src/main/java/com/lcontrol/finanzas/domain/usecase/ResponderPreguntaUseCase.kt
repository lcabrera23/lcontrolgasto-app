package com.lcontrol.finanzas.domain.usecase

import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.domain.asistente.AnalisisFinanciero
import com.lcontrol.finanzas.domain.asistente.AnalizadorFinanciero
import com.lcontrol.finanzas.domain.asistente.ConstructorContexto
import com.lcontrol.finanzas.domain.asistente.Evaluacion
import com.lcontrol.finanzas.domain.asistente.EvaluadorFinanciero
import com.lcontrol.finanzas.domain.asistente.GeneradorRecomendaciones
import com.lcontrol.finanzas.domain.asistente.OrigenRespuesta
import com.lcontrol.finanzas.domain.asistente.RespondedorLocal
import com.lcontrol.finanzas.domain.asistente.RespuestaAsistente
import com.lcontrol.finanzas.domain.asistente.ResultadoRemoto
import com.lcontrol.finanzas.domain.asistente.ServicioAsistenteRemoto
import com.lcontrol.finanzas.domain.asistente.TurnoPrevio
import com.lcontrol.finanzas.domain.asistente.VerificadorCifras
import com.lcontrol.finanzas.domain.repository.LecturaFinancieraRepositorio
import java.time.YearMonth
import javax.inject.Inject

data class AnalisisActual(val analisis: AnalisisFinanciero, val evaluacion: Evaluacion)

data class RespuestaFinal(
    val respuesta: RespuestaAsistente,
    val origen: OrigenRespuesta,
    val aviso: String?,
    val actual: AnalisisActual,
)

/**
 * Flujo de una pregunta: lee los datos frescos, calcula en Kotlin y, solo si el usuario lo activó,
 * pide a Claude Haiku que redacte con el resumen. Si el servicio falla, responde el motor local.
 * Nunca modifica datos financieros.
 */
class ResponderPreguntaUseCase @Inject constructor(
    private val lectura: LecturaFinancieraRepositorio,
    private val remoto: ServicioAsistenteRemoto,
    private val reloj: Reloj,
) {

    suspend fun analizar(mes: YearMonth = YearMonth.from(reloj.hoy())): AnalisisActual {
        val a = AnalizadorFinanciero.analizar(lectura.leer(mes))
        return AnalisisActual(a, EvaluadorFinanciero.evaluar(a))
    }

    suspend operator fun invoke(pregunta: String, historial: List<TurnoPrevio>, usarHaiku: Boolean): RespuestaFinal {
        val actual = analizar()
        val (a, e) = actual
        val local = RespondedorLocal.responder(pregunta, a, e)
        if (!usarHaiku) return RespuestaFinal(local, OrigenRespuesta.LOCAL, null, actual)

        val contexto = ConstructorContexto.construir(a, e, GeneradorRecomendaciones.generar(a))
        return when (val r = remoto.preguntar(pregunta, historial, contexto)) {
            is ResultadoRemoto.Exito -> {
                val respuesta = if (r.respuesta.fueraDeTema) {
                    RespuestaAsistente(RespondedorLocal.MENSAJE_FUERA_DE_TEMA, fueraDeTema = true)
                } else {
                    r.respuesta
                }
                // Se revisa el texto y las recomendaciones: toda cifra debe salir de los registros.
                val redactado = buildString {
                    append(respuesta.texto)
                    respuesta.recomendaciones.forEach { append(' ').append(it.accion).append(' ').append(it.resultadoEstimado.orEmpty()) }
                }
                val aviso = if (!respuesta.fueraDeTema && !VerificadorCifras.respaldada(redactado, a.montosConocidos())) VerificadorCifras.AVISO else null
                RespuestaFinal(respuesta, OrigenRespuesta.HAIKU, aviso, actual)
            }
            is ResultadoRemoto.Fallo -> RespuestaFinal(local, OrigenRespuesta.LOCAL, r.mensaje, actual)
        }
    }
}
