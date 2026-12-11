package com.lcontrol.finanzas.domain.model

/** Preferencia de apariencia; SISTEMA sigue el modo claro/oscuro del teléfono. */
enum class ModoTema(val etiqueta: String) {
    SISTEMA("Según el sistema"),
    CLARO("Claro"),
    OSCURO("Oscuro"),
}
