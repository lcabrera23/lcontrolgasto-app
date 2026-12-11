package com.lcontrol.finanzas.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.lcontrol.finanzas.domain.model.ModoTema

private val EsquemaClaro: ColorScheme = lightColorScheme(
    // Verde para acciones principales; texto azul marino encima (contraste 7:1, el blanco no llega a AA)
    primary = Paleta.VerdeFinanciero,
    onPrimary = Paleta.AzulMarino,
    primaryContainer = Paleta.VerdeFinanciero.copy(alpha = 0.16f),
    onPrimaryContainer = Paleta.AzulMarino,
    secondary = Paleta.AzulMarino,
    onSecondary = Paleta.Blanco,
    secondaryContainer = Paleta.ClaroSuperficieAlta,
    onSecondaryContainer = Paleta.AzulMarino,
    tertiary = Paleta.Prestamo,
    onTertiary = Paleta.Blanco,
    background = Paleta.GrisClaro,
    onBackground = Paleta.AzulMarino,
    surface = Paleta.Blanco,
    onSurface = Paleta.AzulMarino,
    surfaceVariant = Paleta.GrisClaro,
    onSurfaceVariant = Paleta.ClaroTextoSecundario,
    surfaceContainerLowest = Paleta.Blanco,
    surfaceContainerLow = Paleta.Blanco,
    surfaceContainer = Paleta.Blanco,
    surfaceContainerHigh = Paleta.ClaroSuperficieAlta,
    surfaceContainerHighest = Paleta.ClaroBorde,
    outline = Paleta.ClaroBorde,
    outlineVariant = Paleta.ClaroBorde,
    error = Paleta.Vencido,
    onError = Paleta.Blanco,
    inverseSurface = Paleta.AzulMarino,
    inverseOnSurface = Paleta.Blanco,
    inversePrimary = Paleta.VerdeFinanciero,
)

private val EsquemaOscuro: ColorScheme = darkColorScheme(
    primary = Paleta.VerdeFinanciero,
    onPrimary = Paleta.AzulMarino,
    primaryContainer = Paleta.VerdeFinanciero.copy(alpha = 0.22f),
    onPrimaryContainer = Paleta.OscuroTexto,
    secondary = Paleta.OscuroTextoSecundario,
    onSecondary = Paleta.AzulMarino,
    secondaryContainer = Paleta.OscuroSuperficieElevada,
    onSecondaryContainer = Paleta.OscuroTexto,
    tertiary = Paleta.PrestamoClaro,
    onTertiary = Paleta.AzulMarino,
    background = Paleta.OscuroFondo,
    onBackground = Paleta.OscuroTexto,
    surface = Paleta.OscuroSuperficie,
    onSurface = Paleta.OscuroTexto,
    surfaceVariant = Paleta.OscuroSuperficieElevada,
    onSurfaceVariant = Paleta.OscuroTextoSecundario,
    surfaceContainerLowest = Paleta.OscuroFondo,
    surfaceContainerLow = Paleta.OscuroSuperficie,
    surfaceContainer = Paleta.OscuroSuperficie,
    surfaceContainerHigh = Paleta.OscuroSuperficieElevada,
    surfaceContainerHighest = Paleta.OscuroSuperficieMaxima,
    outline = Paleta.OscuroBorde,
    outlineVariant = Paleta.OscuroBorde,
    error = Paleta.VencidoClaro,
    onError = Paleta.AzulMarino,
    inverseSurface = Paleta.OscuroTexto,
    inverseOnSurface = Paleta.AzulMarino,
    inversePrimary = Paleta.VerdeFinancieroOscuro,
)

/** Esquinas: 10–12 dp en controles, 12–16 dp en tarjetas. */
private val FormasLControl = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/** Resuelve si se debe pintar en oscuro según la preferencia y el sistema. */
@Composable
fun ModoTema.esOscuro(): Boolean = when (this) {
    ModoTema.SISTEMA -> isSystemInDarkTheme()
    ModoTema.CLARO -> false
    ModoTema.OSCURO -> true
}

@Composable
fun LControlTheme(
    modoTema: ModoTema = ModoTema.SISTEMA,
    content: @Composable () -> Unit,
) {
    val oscuro = modoTema.esOscuro()
    CompositionLocalProvider(
        LocalColoresFinancieros provides if (oscuro) ColoresFinancierosOscuro else ColoresFinancierosClaro,
        LocalEsTemaOscuro provides oscuro,
    ) {
        MaterialTheme(
            colorScheme = if (oscuro) EsquemaOscuro else EsquemaClaro,
            typography = TipografiaLControl,
            shapes = FormasLControl,
            content = content,
        )
    }
}

/** Acceso uniforme a los tokens propios de LControl. */
object LControlTheme {
    val colores: ColoresFinancieros
        @Composable @ReadOnlyComposable get() = LocalColoresFinancieros.current
    val esOscuro: Boolean
        @Composable @ReadOnlyComposable get() = LocalEsTemaOscuro.current
}

internal val LocalEsTemaOscuro = staticCompositionLocalOf { false }
