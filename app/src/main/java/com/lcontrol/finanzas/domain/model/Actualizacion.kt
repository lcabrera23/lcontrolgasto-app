package com.lcontrol.finanzas.domain.model

import kotlinx.serialization.Serializable

/** Contenido de version.json en el servidor. No se envía ningún dato del usuario para obtenerlo. */
@Serializable
data class InfoVersion(
    val versionCode: Int,
    val versionName: String,
    val minSupportedVersionCode: Int = 0,
    val apkUrl: String,
    val apkSha256: String,
    val apkSizeBytes: Long,
    val publishedAt: String? = null,
    val releaseNotes: List<String> = emptyList(),
)

sealed interface EstadoActualizacion {
    data object Inactivo : EstadoActualizacion
    data object Buscando : EstadoActualizacion
    data class AlDia(val versionName: String) : EstadoActualizacion
    data class Disponible(val info: InfoVersion, val obligatoria: Boolean) : EstadoActualizacion
    data class Descargando(val info: InfoVersion, val progreso: Float) : EstadoActualizacion
    data class Verificando(val info: InfoVersion) : EstadoActualizacion
    /** Falta que el usuario permita "instalar apps desconocidas" para LControlGasto. */
    data class FaltaPermiso(val info: InfoVersion) : EstadoActualizacion
    data class Instalando(val info: InfoVersion) : EstadoActualizacion
    data class Error(val mensaje: String, val info: InfoVersion? = null) : EstadoActualizacion
}

object ReglasActualizacion {
    private val HEX64 = Regex("^[0-9a-fA-F]{64}$")

    /** Devuelve el problema del manifiesto o null si es válido. */
    fun problema(info: InfoVersion, permitirHttpLocal: Boolean = false): String? {
        val url = info.apkUrl
        val urlValida = url.startsWith("https://") ||
            (permitirHttpLocal && (url.startsWith("http://localhost:") || url.startsWith("http://127.0.0.1:")))
        return when {
            info.versionCode <= 0 -> "versionCode no válido"
            !urlValida -> "El APK debe descargarse por HTTPS"
            !HEX64.matches(info.apkSha256) -> "apkSha256 no válido"
            info.apkSizeBytes !in 1..MAX_APK -> "Tamaño del APK no válido"
            else -> null
        }
    }

    fun evaluar(info: InfoVersion, versionActual: Int): EstadoActualizacion =
        if (info.versionCode > versionActual) {
            EstadoActualizacion.Disponible(info, obligatoria = versionActual < info.minSupportedVersionCode)
        } else {
            EstadoActualizacion.AlDia(info.versionName)
        }

    const val MAX_APK = 200L * 1024 * 1024
}
