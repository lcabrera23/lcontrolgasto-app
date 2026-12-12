package com.lcontrol.finanzas.presentation.theme

import androidx.compose.ui.graphics.Color

/**
 * Paleta oficial de LControl. ÚNICO lugar del proyecto con valores HEX:
 * los componentes usan MaterialTheme.colorScheme o LControlTheme.colores, nunca Color(0x…) directo.
 */
internal object Paleta {
    // Identidad
    val AzulMarino = Color(0xFF0B1F3A)
    val VerdeFinanciero = Color(0xFF16C76B)
    val VerdeFinancieroOscuro = Color(0xFF0E9F55)
    /** Fondo de la tarjeta de balance: verde profundo para que el texto blanco se lea sin cansar. */
    val VerdeProfundo = Color(0xFF0A7A42)
    /** Tarjeta de balance en negativo: rojo profundo con el mismo texto blanco suave. */
    val RojoProfundo = Color(0xFF8E1B1B)
    val RojoBalance = Color(0xFFC62828)
    /** Blanco suave (ligeramente verdoso) para texto sobre verde. */
    val BlancoSuave = Color(0xFFEFF8F2)
    val Blanco = Color(0xFFFFFFFF)
    val GrisClaro = Color(0xFFF4F7FB)

    // Estados financieros (base: iconos, gráficos, indicadores)
    val Ingreso = Color(0xFF16A34A)
    val Gasto = Color(0xFF2563EB)
    val Pagado = Color(0xFF16A34A)
    val Pendiente = Color(0xFFF59E0B)
    val Parcial = Color(0xFFD97706)
    val Vencido = Color(0xFFDC2626)
    val Prestamo = Color(0xFF7C3AED)
    val Informacion = Color(0xFF0284C7)

    // Variantes claras de los mismos tonos para TEXTO sobre fondos oscuros (contraste AA)
    val IngresoClaro = Color(0xFF4ADE80)
    val GastoClaro = Color(0xFF60A5FA)
    val PendienteClaro = Color(0xFFFBBF24)
    val ParcialClaro = Color(0xFFF59E0B)
    val VencidoClaro = Color(0xFFF87171)
    val PrestamoClaro = Color(0xFFA78BFA)
    val InformacionClaro = Color(0xFF38BDF8)

    // Variantes oscuras para TEXTO sobre fondo claro cuando el tono base no alcanza contraste AA
    val IngresoTexto = Color(0xFF15803D)
    val InformacionTexto = Color(0xFF0369A1)
    val PendienteTexto = Color(0xFFB45309)
    val ParcialTexto = Color(0xFF9A3412)

    // Tema claro
    val ClaroTextoSecundario = Color(0xFF64748B)
    val ClaroBorde = Color(0xFFE2E8F0)
    val ClaroSuperficieAlta = Color(0xFFEEF2F7)

    // Tema oscuro (sin negro absoluto)
    val OscuroFondo = Color(0xFF081426)
    val OscuroSuperficie = Color(0xFF12243B)
    val OscuroSuperficieElevada = Color(0xFF1A2E49)
    val OscuroSuperficieMaxima = Color(0xFF223857)
    val OscuroTexto = Color(0xFFF8FAFC)
    val OscuroTextoSecundario = Color(0xFFA8B7CB)
    val OscuroBorde = Color(0xFF263A54)
}
