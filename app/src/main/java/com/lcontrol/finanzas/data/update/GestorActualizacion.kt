package com.lcontrol.finanzas.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import com.lcontrol.finanzas.BuildConfig
import com.lcontrol.finanzas.domain.model.EstadoActualizacion
import com.lcontrol.finanzas.domain.model.InfoVersion
import com.lcontrol.finanzas.domain.model.ReglasActualizacion
import com.lcontrol.finanzas.domain.repository.PreferenciasRepositorio
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Busca, descarga, verifica e instala actualizaciones. Una sola instancia: la pantalla y el aviso ven el mismo estado. */
@Singleton
class GestorActualizacion @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferencias: PreferenciasRepositorio,
) {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val cliente = ClienteActualizacion()
    private val verificador = VerificadorApk(context)
    private val instalador = InstaladorApk(context)
    private var trabajo: Job? = null

    private val _estado = MutableStateFlow<EstadoActualizacion>(EstadoActualizacion.Inactivo)
    val estado: StateFlow<EstadoActualizacion> = _estado

    /** Si el aviso al abrir la app ya se cerró en esta sesión. */
    val avisoDescartado = MutableStateFlow(false)

    val configurado: Boolean get() = !BuildConfig.UPDATE_MANIFEST_URL.contains("example")

    private var ultimaAutomatica = 0L

    /**
     * [manual] = botón "Buscar". Si no, se busca cada vez que la app se abre o vuelve a primer plano
     * (como mucho cada 5 min) y en silencio si falla; cada búsqueda vuelve a mostrar el aviso.
     */
    fun buscar(manual: Boolean) {
        if (!configurado || trabajo?.isActive == true) return
        if (!manual) {
            if (actualizando()) return
            val ahora = SystemClock.elapsedRealtime()
            if (ultimaAutomatica != 0L && ahora - ultimaAutomatica < 5 * 60_000L) return
            ultimaAutomatica = ahora
            avisoDescartado.value = false
        }
        trabajo = alcance.launch {
            if (manual) _estado.value = EstadoActualizacion.Buscando
            runCatching { cliente.leerManifiesto(BuildConfig.UPDATE_MANIFEST_URL) }
                .onSuccess { info ->
                    preferencias.guardarUltimaVerificacion(System.currentTimeMillis())
                    val problema = ReglasActualizacion.problema(info, permitirHttpLocal = BuildConfig.DEBUG)
                    _estado.value = if (problema != null) {
                        EstadoActualizacion.Error("Actualización publicada con datos no válidos: $problema")
                    } else {
                        when (val e = ReglasActualizacion.evaluar(info, BuildConfig.VERSION_CODE)) {
                            is EstadoActualizacion.AlDia -> EstadoActualizacion.AlDia(BuildConfig.VERSION_NAME)
                            else -> e
                        }
                    }
                }
                .onFailure { e ->
                    Log.i("LControl", "Sin actualización: ${e.message}")
                    // En automático, sin red se conserva lo que ya se sabía (un aviso pendiente sigue visible).
                    if (manual) _estado.value = EstadoActualizacion.Error(e.message ?: "No se pudo buscar la actualización")
                }
        }
    }

    /** Hay una descarga, verificación o instalación en curso: no se vuelve a buscar encima. */
    private fun actualizando(): Boolean = when (_estado.value) {
        is EstadoActualizacion.Descargando, is EstadoActualizacion.Verificando,
        is EstadoActualizacion.FaltaPermiso, is EstadoActualizacion.Instalando,
        EstadoActualizacion.Buscando -> true
        else -> false
    }

    fun descargarEInstalar() {
        val info = when (val e = _estado.value) {
            is EstadoActualizacion.Disponible -> e.info
            is EstadoActualizacion.FaltaPermiso -> e.info
            is EstadoActualizacion.Error -> e.info ?: return
            else -> return
        }
        if (!instalador.puedeInstalar()) {
            _estado.value = EstadoActualizacion.FaltaPermiso(info)
            return
        }
        trabajo = alcance.launch {
            val carpeta = File(context.cacheDir, "updates").apply { mkdirs() }
            carpeta.listFiles()?.forEach { it.delete() }
            val apk = File(carpeta, "LControlGasto-${info.versionName}.apk")
            try {
                _estado.value = EstadoActualizacion.Descargando(info, 0f)
                val sha = cliente.descargar(info.apkUrl, info.apkSizeBytes, apk) { p ->
                    _estado.value = EstadoActualizacion.Descargando(info, p.coerceIn(0f, 1f))
                }
                _estado.value = EstadoActualizacion.Verificando(info)
                if (!sha.equals(info.apkSha256, ignoreCase = true)) error("El archivo descargado no coincide con el publicado (SHA-256). No se instalará.")
                withContext(Dispatchers.IO) { verificador.verificar(apk, info.versionCode) }
                _estado.value = EstadoActualizacion.Instalando(info)
                withContext(Dispatchers.IO) { instalador.instalar(apk) }
            } catch (e: Exception) {
                apk.delete()
                Log.w("LControl", "Actualización fallida", e)
                _estado.value = EstadoActualizacion.Error(e.message ?: "No se pudo actualizar", info)
            }
        }
    }

    /** Abre el ajuste de Android para permitir instalar actualizaciones desde LControlGasto. */
    fun abrirAjustePermiso() {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Al volver del ajuste, si ya hay permiso, sigue solo. */
    fun revisarPermiso() {
        val e = _estado.value
        if (e is EstadoActualizacion.FaltaPermiso && instalador.puedeInstalar()) descargarEInstalar()
    }

    fun instalacionFallida(mensaje: String) {
        val info = (_estado.value as? EstadoActualizacion.Instalando)?.info
        _estado.value = EstadoActualizacion.Error(mensaje, info)
    }

    /** Para mostrar en la pantalla "Actualizaciones" la versión publicada aunque esté al día. */
    fun infoActual(): InfoVersion? = when (val e = _estado.value) {
        is EstadoActualizacion.Disponible -> e.info
        is EstadoActualizacion.Descargando -> e.info
        is EstadoActualizacion.Verificando -> e.info
        is EstadoActualizacion.FaltaPermiso -> e.info
        is EstadoActualizacion.Instalando -> e.info
        is EstadoActualizacion.Error -> e.info
        else -> null
    }
}
