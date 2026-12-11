package com.lcontrol.finanzas.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lcontrol.finanzas.presentation.theme.Espaciado

/**
 * Hoja inferior de edición rápida (categorías, beneficiarios…): título, campos, Guardar
 * y, si se indica, Eliminar con confirmación.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaEdicion(
    titulo: String,
    onCerrar: () -> Unit,
    onGuardar: () -> Unit,
    error: String? = null,
    guardando: Boolean = false,
    onEliminar: (() -> Unit)? = null,
    mensajeEliminar: String = "Esta acción no se puede deshacer.",
    textoGuardar: String = "Guardar",
    contenido: @Composable ColumnScope.() -> Unit,
) {
    var confirmar by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Espaciado.xxl)
                .padding(bottom = Espaciado.l)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(Espaciado.m),
        ) {
            Text(titulo, style = MaterialTheme.typography.titleLarge)
            contenido()
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            BotonPrincipal(textoGuardar, onGuardar, habilitado = !guardando)
            if (onEliminar != null) {
                TextButton(onClick = { confirmar = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (confirmar && onEliminar != null) {
        DialogoConfirmacion(
            titulo = "¿Eliminar?",
            mensaje = mensajeEliminar,
            textoConfirmar = "Eliminar",
            onConfirmar = { confirmar = false; onEliminar() },
            onCancelar = { confirmar = false },
            destructivo = true,
        )
    }
}

/** Alta rápida de un nombre (categoría o beneficiario) sin salir del formulario. */
@Composable
fun HojaNombreRapido(titulo: String, etiqueta: String, error: String?, onCerrar: () -> Unit, onCrear: (String) -> Unit) {
    var nombre by remember { mutableStateOf("") }
    HojaEdicion(titulo = titulo, onCerrar = onCerrar, onGuardar = { onCrear(nombre) }, error = error, textoGuardar = "Crear") {
        CampoTexto(nombre, { nombre = it }, etiqueta)
    }
}
