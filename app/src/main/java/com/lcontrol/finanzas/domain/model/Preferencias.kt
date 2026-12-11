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
