package com.lcontrol.finanzas.domain.model

/** Preferencia de apariencia; SISTEMA sigue el modo claro/oscuro del teléfono. */
enum class ModoTema(val etiqueta: String) {
    SISTEMA("Según el sistema"),
    CLARO("Claro"),
    OSCURO("Oscuro"),
}

/** Cuándo avisar de vencimientos. [hora] 0–23; [diasAnticipacion] 0 = solo el mismo día. */
data class ConfigRecordatorios(
    val activos: Boolean = true,
    val diasAnticipacion: Int = 1,
    val hora: Int = 8,
)

/** Opciones de seguridad (sin el PIN, que se guarda aparte como hash). */
data class ConfigSeguridad(
    val pinActivo: Boolean = false,
    val biometria: Boolean = false,
    /** Minutos en segundo plano antes de pedir el PIN otra vez; 0 = siempre. */
    val bloqueoMinutos: Int = 0,
    /** Oculta la app en "Recientes" e impide capturas de pantalla. */
    val ocultarPantalla: Boolean = false,
)

/** Hash PBKDF2 del PIN (nunca el PIN) y los intentos fallidos, para frenar a quien intente adivinarlo. */
data class DatosPin(
    val hash: String,
    val sal: String,
    val iteraciones: Int,
    val fallidos: Int = 0,
    val esperarHastaMillis: Long = 0,
)
