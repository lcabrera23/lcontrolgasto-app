package com.lcontrol.finanzas.presentation.components

import androidx.compose.material3.SnackbarDuration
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
        val r = snackbar.showSnackbar(
            message = "${p.descripcion}: pagado ${p.monto.formatear()}",
            actionLabel = "Deshacer",
            duration = SnackbarDuration.Long,
        )
        if (r == SnackbarResult.ActionPerformed) onDeshacer(p)
        onVisto()
    }
}
