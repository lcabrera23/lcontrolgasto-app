package com.lcontrol.finanzas.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import com.lcontrol.finanzas.presentation.theme.Paleta
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.lcontrol.finanzas.core.fecha.formatoCorto
import com.lcontrol.finanzas.presentation.theme.ColorSemantico
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import java.time.LocalDate

private const val MS_POR_DIA = 86_400_000L

@Composable
private fun coloresCampoLectura() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
)

/** Campo de solo lectura que abre un selector al tocarlo (fecha, lista…). */
@Composable
private fun CampoTocable(
    valor: String,
    etiqueta: String,
    icono: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconoInicial: ImageVector? = null,
    error: String? = null,
    accionFinal: (@Composable () -> Unit)? = null,
) {
    // Un campo de solo lectura no deja pasar el toque a otra capa: se escucha su propio "press".
    val fuente = remember { MutableInteractionSource() }
    val alTocar by rememberUpdatedState(onClick)
    LaunchedEffect(fuente) {
        fuente.interactions.collect { if (it is PressInteraction.Release) alTocar() }
    }
    OutlinedTextField(
        value = valor,
        onValueChange = {},
        readOnly = true,
        label = { Text(etiqueta) },
        leadingIcon = iconoInicial?.let { { Icon(it, contentDescription = null) } },
        trailingIcon = accionFinal ?: { Icon(icono, contentDescription = null) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        colors = coloresCampoLectura(),
        interactionSource = fuente,
        modifier = modifier.fillMaxWidth(),
    )
}

/** Fecha con selector de calendario de Material 3. [opcional] permite dejarla vacía. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampoFecha(
    etiqueta: String,
    fecha: LocalDate?,
    onCambio: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    opcional: Boolean = false,
    error: String? = null,
) {
    var abierto by remember { mutableStateOf(false) }
    CampoTocable(
        valor = fecha?.formatoCorto() ?: "Sin fecha",
        etiqueta = etiqueta,
        icono = Icons.Rounded.CalendarMonth,
        onClick = { abierto = true },
        modifier = modifier,
        error = error,
        accionFinal = if (opcional && fecha != null) {
            { IconButton(onClick = { onCambio(null) }) { Icon(Icons.Rounded.Close, contentDescription = "Quitar fecha") } }
        } else {
            null
        },
    )
    if (abierto) {
        val estado = rememberDatePickerState(initialSelectedDateMillis = (fecha ?: LocalDate.now()).toEpochDay() * MS_POR_DIA)
        DatePickerDialog(
            onDismissRequest = { abierto = false },
            confirmButton = {
                TextButton(onClick = {
                    estado.selectedDateMillis?.let { onCambio(LocalDate.ofEpochDay(Math.floorDiv(it, MS_POR_DIA))) }
                    abierto = false
                }) { Text("Aceptar", color = MaterialTheme.colorScheme.onSurface) }
            },
            dismissButton = { TextButton(onClick = { abierto = false }) { Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant) } },
            colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            DatePicker(
                state = estado,
                showModeToggle = false,
                colors = DatePickerDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    selectedDayContainerColor = LControlTheme.colores.marca,
                    selectedDayContentColor = LControlTheme.colores.sobreMarca,
                    todayDateBorderColor = LControlTheme.colores.marca,
                    todayContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        }
    }
}

/** Opción de una lista de selección. */
data class OpcionSeleccion<T>(val valor: T, val texto: String, val icono: ImageVector? = null, val detalle: String? = null)

/** Campo que abre una hoja inferior con opciones (categoría, beneficiario…). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> CampoSeleccion(
    etiqueta: String,
    seleccion: T?,
    opciones: List<OpcionSeleccion<T>>,
    onSeleccion: (T?) -> Unit,
    modifier: Modifier = Modifier,
    textoNinguno: String? = null,
    accionNueva: String? = null,
    onAccionNueva: () -> Unit = {},
    color: ColorSemantico = LControlTheme.colores.gasto,
    error: String? = null,
) {
    var abierto by remember { mutableStateOf(false) }
    val actual = opciones.firstOrNull { it.valor == seleccion }
    CampoTocable(
        valor = actual?.texto ?: textoNinguno ?: "Seleccionar",
        etiqueta = etiqueta,
        icono = Icons.Rounded.ExpandMore,
        iconoInicial = actual?.icono,
        onClick = { abierto = true },
        modifier = modifier,
        error = error,
    )
    if (abierto) {
        ModalBottomSheet(
            onDismissRequest = { abierto = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Text(etiqueta, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = Espaciado.xxl, vertical = Espaciado.s))
            LazyColumn(Modifier.navigationBarsPadding().padding(bottom = Espaciado.l)) {
                if (textoNinguno != null) {
                    item { FilaOpcionSeleccion(textoNinguno, null, null, seleccion == null, color) { onSeleccion(null); abierto = false } }
                }
                items(opciones, key = { it.valor.hashCode() }) { op ->
                    FilaOpcionSeleccion(op.texto, op.detalle, op.icono, op.valor == seleccion, color) { onSeleccion(op.valor); abierto = false }
                }
                if (accionNueva != null) {
                    item {
                        HorizontalDivider(Modifier.padding(vertical = Espaciado.xs), color = MaterialTheme.colorScheme.outlineVariant)
                        FilaOpcionSeleccion(accionNueva, null, Icons.Rounded.Add, false, LControlTheme.colores.ingreso) { abierto = false; onAccionNueva() }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaOpcionSeleccion(texto: String, detalle: String?, icono: ImageVector?, seleccionado: Boolean, color: ColorSemantico, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Espaciado.xxl, vertical = Espaciado.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) {
            IconoCircular(icono, color)
            Spacer(Modifier.width(Espaciado.m))
        }
        Column(Modifier.weight(1f)) {
            Text(texto, style = MaterialTheme.typography.bodyLarge)
            if (detalle != null) Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (seleccionado) Icon(Icons.Rounded.Check, contentDescription = "Seleccionado", tint = LControlTheme.colores.marcaOscura)
    }
}

/**
 * Primero se elige la categoría y luego el monto: al elegirla (de la lista o con alta rápida),
 * si el monto sigue vacío el cursor salta a él con el teclado abierto.
 */
@Composable
fun EnfocarMontoAlElegir(categoria: Any?, montoVacio: Boolean, foco: FocusRequester) {
    val teclado = LocalSoftwareKeyboardController.current
    val vacio by rememberUpdatedState(montoVacio)
    LaunchedEffect(categoria) {
        if (categoria != null && vacio) {
            runCatching { foco.requestFocus() }
            teclado?.show()
        }
    }
}

/** Hoja de alta rápida desde Inicio: elige qué registrar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaRegistrar(onGasto: () -> Unit, onIngreso: () -> Unit, onCerrar: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Text("¿Qué quieres registrar?", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = Espaciado.xxl, vertical = Espaciado.s))
        Column(Modifier.navigationBarsPadding().padding(bottom = Espaciado.l)) {
            FilaOpcionSeleccion("Gasto", "Algo que pagaste o debes pagar", Icons.Rounded.CreditCard, false, LControlTheme.colores.gasto, onGasto)
            FilaOpcionSeleccion("Ingreso", "Dinero que recibiste o esperas", Icons.Rounded.ArrowDownward, false, LControlTheme.colores.ingreso, onIngreso)
        }
    }
}

/**
 * Sección plegable para los campos opcionales de un formulario.
 * [expandidaInicial] se evalúa una sola vez (p. ej. abierta al editar si ya hay datos dentro).
 */
@Composable
fun SeccionPlegable(titulo: String, expandidaInicial: Boolean, modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    var abierta by rememberSaveable { mutableStateOf(expandidaInicial) }
    val giro by animateFloatAsState(if (abierta) 180f else 0f, label = "giroPlegable")
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClickLabel = if (abierta) "Ocultar" else "Mostrar") { abierta = !abierta }
                .padding(vertical = Espaciado.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(titulo, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.rotate(giro))
        }
        AnimatedVisibility(abierta, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(top = Espaciado.s), verticalArrangement = Arrangement.spacedBy(Espaciado.m), content = contenido)
        }
    }
}

/** Elección única entre pocas opciones, como fichas. */
@Composable
fun <T> SelectorOpciones(
    opciones: List<OpcionSeleccion<T>>,
    seleccion: T?,
    onSeleccion: (T) -> Unit,
    modifier: Modifier = Modifier,
    etiqueta: String? = null,
) {
    Column(modifier) {
        if (etiqueta != null) {
            Text(etiqueta, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Espaciado.xs))
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Espaciado.s)) {
            opciones.forEach { op ->
                FichaFiltro(op.texto, op.valor == seleccion, { onSeleccion(op.valor) }, op.icono)
            }
        }
    }
}

/** Ficha seleccionable con los colores de marca (filtros y opciones). */
@Composable
fun FichaFiltro(texto: String, seleccionada: Boolean, onClick: () -> Unit, icono: ImageVector? = null) {
    FilterChip(
        selected = seleccionada,
        onClick = onClick,
        label = { Text(texto) },
        leadingIcon = icono?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) } },
        shape = MaterialTheme.shapes.small,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
            selectedLeadingIconColor = LControlTheme.colores.marcaOscura,
        ),
    )
}

/** Fila con interruptor (activo, pagado ahora…). */
@Composable
fun FilaInterruptor(titulo: String, marcado: Boolean, onCambio: (Boolean) -> Unit, modifier: Modifier = Modifier, detalle: String? = null) {
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onCambio(!marcado) }.padding(vertical = Espaciado.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            if (detalle != null) Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = marcado,
            onCheckedChange = onCambio,
            colors = SwitchDefaults.colors(
                checkedTrackColor = LControlTheme.colores.marca,
                checkedThumbColor = LControlTheme.colores.sobreMarca,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
            ),
        )
    }
}

/** Campo numérico entero corto (días del mes, etc.). */
@Composable
fun CampoNumero(valor: String, onCambio: (String) -> Unit, etiqueta: String, modifier: Modifier = Modifier, error: String? = null) {
    CampoTexto(
        valor = valor,
        onCambio = { nuevo -> if (nuevo.length <= 2 && nuevo.all(Char::isDigit)) onCambio(nuevo) },
        etiqueta = etiqueta,
        modifier = modifier,
        error = error,
        teclado = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
    )
}

/** Botón flotante de alta: verde de marca (tono oscuro) con icono y texto en blanco para que se lean bien. */
@Composable
fun BotonAgregar(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
        text = { Text(texto, fontWeight = FontWeight.SemiBold) },
        containerColor = Paleta.VerdeFinancieroOscuro,
        contentColor = Paleta.Blanco,
        shape = MaterialTheme.shapes.large,
        modifier = modifier,
    )
}

/** Pestañas con el indicador verde de marca. */
@Composable
fun PestanasLControl(titulos: List<String>, seleccion: Int, onSeleccion: (Int) -> Unit, modifier: Modifier = Modifier) {
    PrimaryTabRow(
        selectedTabIndex = seleccion,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        indicator = {
            TabRowDefaults.PrimaryIndicator(Modifier.tabIndicatorOffset(seleccion, matchContentSize = true), color = LControlTheme.colores.marca)
        },
    ) {
        titulos.forEachIndexed { i, titulo ->
            Tab(
                selected = seleccion == i,
                onClick = { onSeleccion(i) },
                text = { Text(titulo) },
                selectedContentColor = MaterialTheme.colorScheme.onSurface,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Contenedor desplazable estándar de un formulario con botón de guardar al pie. */
@Composable
fun CuerpoFormulario(
    modifier: Modifier = Modifier,
    pie: @Composable ColumnScope.() -> Unit,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().imePadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Espaciado.pantalla, vertical = Espaciado.s),
            verticalArrangement = Arrangement.spacedBy(Espaciado.m),
            content = contenido,
        )
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Espaciado.pantalla, vertical = Espaciado.m),
            verticalArrangement = Arrangement.spacedBy(Espaciado.s),
            content = pie,
        )
    }
}
