package com.lcontrol.finanzas.presentation.components

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.domain.model.PagoRapido

/** Aviso tras un pago rápido, con "Deshacer" por si se tocó sin querer. */
@Composable
fun AvisoPagoRapido(
    pago: PagoRapido?,
    snackbar: SnackbarHostState,
    onDeshacer: (PagoRapido) -> Unit,
    onVisto: () -> Unit,
) {
    LaunchedEffect(pago) {
        val p = pago ?: return@LaunchedEffect
        val texto = if (p.desmarcado) "${p.descripcion}: vuelve a pendiente" else "${p.descripcion}: pagado ${p.monto.formatear()}"
        val r = snackbar.avisar(texto, "Deshacer")
        if (r == SnackbarResult.ActionPerformed) onDeshacer(p)
        onVisto()
    }
}
