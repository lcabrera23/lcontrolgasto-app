package com.lcontrol.finanzas.presentation.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import com.lcontrol.finanzas.core.dinero.FormatoMoneda
import com.lcontrol.finanzas.presentation.theme.EstilosImporte

private val ALTURA_CONTROL = 52.dp

/** El Scaffold raíz ya aplica los insets del sistema; las barras no deben sumarlos otra vez. */
private val SIN_INSETS = WindowInsets(0, 0, 0, 0)

/** Acción principal: verde de marca con texto azul marino. */
@Composable
fun BotonPrincipal(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, habilitado: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = habilitado,
        modifier = modifier.fillMaxWidth().heightIn(min = ALTURA_CONTROL),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(),
    ) { Text(texto, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun BotonSecundario(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, habilitado: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = habilitado,
        modifier = modifier.fillMaxWidth().heightIn(min = ALTURA_CONTROL),
        shape = MaterialTheme.shapes.medium,
    ) { Text(texto, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface) }
}

@Composable
private fun coloresCampo() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
)

/** Campo de texto estándar de los formularios. */
@Composable
fun CampoTexto(
    valor: String,
    onCambio: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    unaLinea: Boolean = true,
    teclado: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        modifier = modifier.fillMaxWidth(),
        singleLine = unaLinea,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        shape = MaterialTheme.shapes.medium,
        colors = coloresCampo(),
        keyboardOptions = teclado,
    )
}

/** Contraseña o PIN oculto, con botón para mostrarlo. [soloNumeros] usa el teclado numérico. */
@Composable
fun CampoContrasena(
    valor: String,
    onCambio: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    soloNumeros: Boolean = false,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        shape = MaterialTheme.shapes.medium,
        colors = coloresCampo(),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (soloNumeros) KeyboardType.NumberPassword else KeyboardType.Password,
            imeAction = ImeAction.Next,
            autoCorrectEnabled = false,
        ),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (visible) "Ocultar" else "Mostrar",
                )
            }
        },
    )
}

/** Campo de importe: teclado decimal, prefijo RD$ y validación con [FormatoMoneda.leer]. */
@Composable
fun CampoMonto(
    valor: String,
    onCambio: (String) -> Unit,
    modifier: Modifier = Modifier,
    etiqueta: String = "Monto",
    error: String? = null,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = { nuevo -> if (nuevo.all { it.isDigit() || it == '.' || it == ',' }) onCambio(nuevo) },
        label = { Text(etiqueta) },
        prefix = { Text("${FormatoMoneda.SIMBOLO} ") },
        textStyle = EstilosImporte.tarjeta,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        shape = MaterialTheme.shapes.medium,
        colors = coloresCampo(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
    )
}

/** Diálogo de confirmación; [destructivo] pinta la acción en rojo (eliminar, restaurar…). */
@Composable
fun DialogoConfirmacion(
    titulo: String,
    mensaje: String,
    textoConfirmar: String,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
    destructivo: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = { Text(mensaje) },
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
        confirmButton = {
            TextButton(onClick = onConfirmar) {
                Text(textoConfirmar, color = if (destructivo) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant) } },
    )
}

/** Barra superior de pantallas secundarias, con botón atrás opcional. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarraSuperior(
    titulo: String,
    onAtras: (() -> Unit)? = null,
    acciones: @Composable RowScope.() -> Unit = {},
) {
    val colores = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
    if (onAtras == null) {
        TopAppBar(title = { Text(titulo) }, actions = acciones, colors = colores, windowInsets = SIN_INSETS)
    } else {
        CenterAlignedTopAppBar(
            title = { Text(titulo) },
            navigationIcon = {
                IconButton(onClick = onAtras) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Atrás") }
            },
            actions = acciones,
            colors = colores,
            windowInsets = SIN_INSETS,
        )
    }
}
