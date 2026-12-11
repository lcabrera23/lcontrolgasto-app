package com.lcontrol.finanzas.features.seguridad

import android.os.SystemClock
import com.lcontrol.finanzas.core.seguridad.HashPin
import com.lcontrol.finanzas.core.seguridad.PoliticaIntentos
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

enum class EstadoBloqueo { CARGANDO, BLOQUEADO, LIBRE }

sealed interface ResultadoPin {
    data object Correcto : ResultadoPin
    data class Incorrecto(val intentosAntesDeEsperar: Int) : ResultadoPin
    data class Esperar(val segundos: Long) : ResultadoPin
}

/**
 * Decide cuándo pedir el PIN: al abrir la app y al volver de segundo plano tras el tiempo elegido.
 * Vive mientras vive el proceso; si Android cierra la app, al abrirla se vuelve a pedir.
 */
@Singleton
class GestorBloqueo @Inject constructor(private val preferencias: PreferenciasRepositorio) {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private val _estado = MutableStateFlow(EstadoBloqueo.CARGANDO)
    val estado: StateFlow<EstadoBloqueo> = _estado

    private var salidaEn: Long? = null
    /** Hasta cuándo (elapsedRealtime) volver a la app no bloquea, por haber abierto un selector o un permiso. */
    private var permitidoHasta = 0L

    init {
        alcance.launch { _estado.value = if (preferencias.pin() != null) EstadoBloqueo.BLOQUEADO else EstadoBloqueo.LIBRE }
    }

    fun alSalir() {
        salidaEn = SystemClock.elapsedRealtime()
    }

    fun alVolver() {
        val salida = salidaEn ?: return
        salidaEn = null
        if (SystemClock.elapsedRealtime() < permitidoHasta) {
            permitidoHasta = 0
            return
        }
        if (_estado.value != EstadoBloqueo.LIBRE) return
        alcance.launch {
            val config = preferencias.seguridad.first()
            if (!config.pinActivo) return@launch
            val fuera = SystemClock.elapsedRealtime() - salida
            if (fuera >= config.bloqueoMinutos * 60_000L) _estado.value = EstadoBloqueo.BLOQUEADO
        }
    }

    /** Para el selector de archivos o un permiso: salir un momento de la app no debe bloquearla. */
    fun permitirSalidaTemporal() {
        permitidoHasta = SystemClock.elapsedRealtime() + 5 * 60_000L
    }

    suspend fun verificar(pin: String): ResultadoPin = mutex.withLock {
        val datos = preferencias.pin() ?: run {
            _estado.value = EstadoBloqueo.LIBRE
            return ResultadoPin.Correcto
        }
        val ahora = System.currentTimeMillis()
        if (datos.esperarHastaMillis > ahora) return ResultadoPin.Esperar((datos.esperarHastaMillis - ahora + 999) / 1000)
        val ok = withContext(Dispatchers.Default) { HashPin.verificar(pin, datos) }
        if (ok) {
            if (datos.fallidos != 0) preferencias.guardarPin(datos.copy(fallidos = 0, esperarHastaMillis = 0))
            _estado.value = EstadoBloqueo.LIBRE
            return ResultadoPin.Correcto
        }
        val fallidos = datos.fallidos + 1
        val espera = PoliticaIntentos.esperaSegundos(fallidos)
        preferencias.guardarPin(datos.copy(fallidos = fallidos, esperarHastaMillis = if (espera > 0) ahora + espera * 1000 else 0))
        return if (espera > 0) ResultadoPin.Esperar(espera) else ResultadoPin.Incorrecto(PoliticaIntentos.LIBRES - fallidos)
    }

    /** La huella ya fue validada por Android (BiometricPrompt). */
    fun desbloquearConBiometria() {
        alcance.launch {
            mutex.withLock {
                preferencias.pin()?.let { if (it.fallidos != 0) preferencias.guardarPin(it.copy(fallidos = 0, esperarHastaMillis = 0)) }
                _estado.value = EstadoBloqueo.LIBRE
            }
        }
    }

    suspend fun activarPin(pin: String) {
        val datos = withContext(Dispatchers.Default) { HashPin.crear(pin) }
        preferencias.guardarPin(datos)
    }

    suspend fun quitarPin() {
        preferencias.guardarPin(null)
        _estado.value = EstadoBloqueo.LIBRE
    }
}
