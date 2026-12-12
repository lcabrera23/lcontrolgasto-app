package com.lcontrol.finanzas.features.asistente

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lcontrol.finanzas.core.dinero.formatear
import com.lcontrol.finanzas.domain.asistente.Clasificacion
import com.lcontrol.finanzas.domain.asistente.Conversacion
import com.lcontrol.finanzas.domain.asistente.MensajeAsistente
import com.lcontrol.finanzas.domain.asistente.OrigenRespuesta
import com.lcontrol.finanzas.domain.asistente.Recomendacion
import com.lcontrol.finanzas.domain.asistente.RolMensaje
import com.lcontrol.finanzas.domain.usecase.AnalisisActual
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.DialogoConfirmacion
import com.lcontrol.finanzas.presentation.components.FichaFiltro
import com.lcontrol.finanzas.presentation.components.IconoCircular
import com.lcontrol.finanzas.presentation.components.TarjetaLControl
import com.lcontrol.finanzas.presentation.theme.ColorSemantico
import com.lcontrol.finanzas.presentation.theme.EstilosImporte
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme

@Composable
fun AsistenteScreen(
    onAtras: () -> Unit,
    onAbrirAjustes: () -> Unit,
    onVerMovimientos: () -> Unit,
    viewModel: AsistenteViewModel = hiltViewModel(),
) {
    val actual by viewModel.actual.collectAsStateWithLifecycle()
    val mensajes by viewModel.mensajes.collectAsStateWithLifecycle()
    val pensando by viewModel.pensando.collectAsStateWithLifecycle()
    val borrador by viewModel.borrador.collectAsStateWithLifecycle()
    val historial by viewModel.historial.collectAsStateWithLifecycle()
    var texto by rememberSaveable { mutableStateOf("") }
    var verHistorial by remember { mutableStateOf(false) }
    val lista = rememberLazyListState()
    // El borrador se oculta en cuanto el mensaje guardado ya está en la lista.
    val enCurso = borrador?.takeIf { it.isNotEmpty() && mensajes.lastOrNull()?.texto != it }

    LaunchedEffect(mensajes.size, pensando) {
        if (mensajes.isNotEmpty()) lista.animateScrollToItem(lista.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
    }
    // Mientras Claude escribe, se sigue el final del texto (el desplazamiento se limita al final de la lista).
    LaunchedEffect(enCurso?.length) {
        if (enCurso != null) lista.scrollToItem(lista.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1, Int.MAX_VALUE)
    }

    fun enviar(t: String) {
        viewModel.enviar(t)
        texto = ""
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        BarraSuperior("LControl AI", onAtras = onAtras) {
            IconButton(onClick = viewModel::nuevaConversacion) { Icon(Icons.Rounded.AddComment, contentDescription = "Nueva conversación") }
            IconButton(onClick = { verHistorial = true }) { Icon(Icons.Rounded.History, contentDescription = "Historial") }
            IconButton(onClick = onAbrirAjustes) { Icon(Icons.Rounded.Settings, contentDescription = "Ajustes de LControl AI") }
        }
        LazyColumn(
            state = lista,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(Espaciado.pantalla),
            verticalArrangement = Arrangement.spacedBy(Espaciado.m),
        ) {
            item { EtiquetaPrivacidad(onAbrirAjustes) }
            actual?.let { a ->
                item { CuadriculaIndicadoresIA(a) }
                item { TarjetaEvaluacion(a) }
                if (mensajes.isEmpty()) item { Burbuja(RolMensaje.ASISTENTE, viewModel.bienvenida(a), OrigenRespuesta.LOCAL) }
            } ?: item { Box(Modifier.fillMaxWidth().padding(Espaciado.xl), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            items(mensajes, key = { it.id }) { m -> MensajeChat(m, onVerMovimientos) }
            when {
                enCurso != null -> item(key = "borrador") { Burbuja(RolMensaje.ASISTENTE, enCurso, origen = null) }
                pensando -> item(key = "escribiendo") { Escribiendo() }
            }
        }
        Sugerencias(habilitado = !pensando, onElegir = ::enviar)
        Entrada(texto, { texto = it.take(1000) }, habilitado = !pensando, onEnviar = { enviar(texto) })
    }

    if (verHistorial) {
        HojaHistorial(
            conversaciones = historial,
            onAbrir = { viewModel.abrir(it); verHistorial = false },
            onEliminar = viewModel::eliminar,
            onEliminarTodo = { viewModel.eliminarTodo(); verHistorial = false },
            onCerrar = { verHistorial = false },
        )
    }
}

@Composable
private fun EtiquetaPrivacidad(onAbrirAjustes: () -> Unit) {
    val color = LControlTheme.colores.ingreso
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(color.contenedor).clickable(onClick = onAbrirAjustes)
            .padding(horizontal = Espaciado.m, vertical = Espaciado.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Shield, contentDescription = null, tint = color.contenido, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(Espaciado.s))
        Text(
            "Cálculos en tu dispositivo · respuestas con Claude Haiku (se envía un resumen, sin nombres)",
            style = MaterialTheme.typography.labelMedium,
            color = color.contenido,
        )
    }
}

@Composable
private fun CuadriculaIndicadoresIA(a: AnalisisActual) {
    val m = a.analisis.metricas
    val c = LControlTheme.colores
    Column(verticalArrangement = Arrangement.spacedBy(Espaciado.s)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Espaciado.s)) {
            Indicador("Comprometido", m.porcentajeComprometido?.let { "$it %" } ?: "—", "de tus ingresos del mes", Icons.Rounded.PieChart,
                if ((m.porcentajeComprometido ?: 0) > 50) c.pendiente else c.informacion, Modifier.weight(1f))
            Indicador("Gasto / ingreso", m.porcentajeGastoIngreso?.let { "$it %" } ?: "—", "sobre lo recibido", Icons.AutoMirrored.Rounded.TrendingUp,
                if ((m.porcentajeGastoIngreso ?: 0) > 100) c.vencido else c.gasto, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Espaciado.s)) {
            Indicador("Margen estimado", m.margenEstimado.formatear(), "proyección del mes", Icons.Rounded.Savings,
                if (m.margenEstimado.esNegativo) c.vencido else c.ingreso, Modifier.weight(1f))
            Indicador("Deuda pendiente", a.analisis.prestamos.saldoConocido.formatear(),
                if (a.analisis.prestamos.sinMontoInicial > 0) "${a.analisis.prestamos.sinMontoInicial} sin monto inicial" else "saldo de préstamos",
                Icons.Rounded.Handshake, c.prestamo, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Indicador(titulo: String, valor: String, detalle: String, icono: ImageVector, color: ColorSemantico, modifier: Modifier) {
    TarjetaLControl(modifier, relleno = Espaciado.m) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconoCircular(icono, color, tamano = 32.dp)
            Spacer(Modifier.size(Espaciado.s))
            Text(titulo, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(Espaciado.xs))
        Text(valor, style = EstilosImporte.tarjeta, maxLines = 1)
        Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TarjetaEvaluacion(a: AnalisisActual) {
    val e = a.evaluacion
    var abierto by rememberSaveable { mutableStateOf(false) }
    val c = LControlTheme.colores
    val color = when (e.clasificacion) {
        Clasificacion.SALUDABLE -> c.ingreso
        Clasificacion.ESTABLE -> c.informacion
        Clasificacion.NECESITA_MEJORAR -> c.pendiente
        Clasificacion.DELICADA -> c.vencido
        null -> c.informacion
    }
    TarjetaLControl(Modifier.fillMaxWidth().animateContentSize(), onClick = { abierto = !abierto }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconoCircular(Icons.Rounded.AutoAwesome, color)
            Spacer(Modifier.size(Espaciado.m))
            Column(Modifier.weight(1f)) {
                Text("Indicador orientativo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    e.clasificacion?.let { "${it.etiqueta} · ${e.indice}/100" } ?: "Sin datos suficientes",
                    style = MaterialTheme.typography.titleMedium,
                    color = color.contenido,
                )
            }
            Icon(if (abierto) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = if (abierto) "Ocultar cálculo" else "¿Cómo se calcula?")
        }
        if (abierto) {
            Spacer(Modifier.height(Espaciado.m))
            Text(
                "Herramienta orientativa, no una evaluación profesional. Suma puntos por indicador y se escala a 100:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            e.indicadores.forEach {
                Spacer(Modifier.height(Espaciado.xs))
                Text("• ${it.nombre}: ${it.valor} → ${it.puntos}/${it.maximo}", style = MaterialTheme.typography.bodyMedium)
                Text(it.criterio, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (e.limitaciones.isNotEmpty()) {
                Spacer(Modifier.height(Espaciado.s))
                Text("Limitaciones", style = MaterialTheme.typography.labelLarge)
                e.limitaciones.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun MensajeChat(m: MensajeAsistente, onVerMovimientos: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Espaciado.s)) {
        Burbuja(m.rol, m.texto, m.origen)
        m.aviso?.let { Aviso(it) }
        m.recomendaciones.forEach { TarjetaRecomendacion(it, onVerMovimientos) }
    }
}

@Composable
private fun Burbuja(rol: RolMensaje, texto: String, origen: OrigenRespuesta?) {
    val esUsuario = rol == RolMensaje.USUARIO
    val c = LControlTheme.colores
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (esUsuario) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier
                .widthIn(max = 340.dp)
                .clip(MaterialTheme.shapes.large)
                .background(if (esUsuario) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                .padding(Espaciado.m),
        ) {
            Text(
                TextoFinanciero.formatear(texto, colorImporte = c.ingreso.contenido, colorNegativo = c.vencido.contenido),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!esUsuario && origen != null) {
                Spacer(Modifier.height(Espaciado.xs))
                Text(origen.etiqueta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Aviso(texto: String) {
    val color = LControlTheme.colores.pendiente
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(color.contenedor).padding(Espaciado.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = color.contenido, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(Espaciado.s))
        Text(texto, style = MaterialTheme.typography.bodySmall, color = color.contenido)
    }
}

@Composable
private fun TarjetaRecomendacion(r: Recomendacion, onVerMovimientos: () -> Unit) {
    val c = LControlTheme.colores
    TarjetaLControl(Modifier.fillMaxWidth(), relleno = Espaciado.m) {
        Row(verticalAlignment = Alignment.Top) {
            IconoCircular(Icons.Rounded.Lightbulb, c.pendiente, tamano = 32.dp)
            Spacer(Modifier.size(Espaciado.m))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Espaciado.xxs)) {
                Text(r.titulo, style = MaterialTheme.typography.titleSmall)
                Text(
                    TextoFinanciero.formatear(r.accion, c.ingreso.contenido, c.vencido.contenido),
                    style = MaterialTheme.typography.bodyMedium,
                )
                r.resultadoEstimado?.let {
                    Text(
                        TextoFinanciero.formatear("Proyección: $it", c.ingreso.contenido, c.vencido.contenido),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onVerMovimientos, contentPadding = PaddingValues(0.dp)) {
                    Text("Revisar en Movimientos", color = c.marcaOscura)
                }
            }
        }
    }
}

/** Burbuja con tres puntos que suben y bajan en cadena, como en un chat cuando el otro está escribiendo. */
@Composable
private fun Escribiendo() {
    val transicion = rememberInfiniteTransition(label = "escribiendo")
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = Espaciado.l, vertical = Espaciado.m)
            .semantics { contentDescription = "LControl AI está escribiendo" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { i ->
            val fase by transicion.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 1_200
                        0f at 0
                        1f at 300 using FastOutSlowInEasing
                        0f at 600
                    },
                    initialStartOffset = StartOffset(i * 150),
                ),
                label = "punto$i",
            )
            Box(
                Modifier
                    .graphicsLayer {
                        translationY = -4.dp.toPx() * fase
                        alpha = 0.35f + 0.65f * fase
                    }
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun Sugerencias(habilitado: Boolean, onElegir: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = Espaciado.pantalla),
        horizontalArrangement = Arrangement.spacedBy(Espaciado.s),
    ) {
        items(PREGUNTAS_SUGERIDAS) { p -> FichaFiltro(p, seleccionada = false, onClick = { if (habilitado) onElegir(p) }) }
    }
}

@Composable
private fun Entrada(texto: String, onCambio: (String) -> Unit, habilitado: Boolean, onEnviar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Espaciado.pantalla, vertical = Espaciado.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = texto,
            onValueChange = onCambio,
            modifier = Modifier.weight(1f),
            placeholder = { Text("Pregunta sobre tus finanzas…") },
            maxLines = 4,
            shape = MaterialTheme.shapes.large,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = LControlTheme.colores.marcaOscura,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
        )
        Spacer(Modifier.size(Espaciado.s))
        IconButton(onClick = onEnviar, enabled = habilitado && texto.isNotBlank()) {
            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Enviar", tint = if (habilitado && texto.isNotBlank()) LControlTheme.colores.marcaOscura else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HojaHistorial(
    conversaciones: List<Conversacion>,
    onAbrir: (Long) -> Unit,
    onEliminar: (Long) -> Unit,
    onEliminarTodo: () -> Unit,
    onCerrar: () -> Unit,
) {
    var confirmarTodo by remember { mutableStateOf(false) }
    var confirmarUna by remember { mutableStateOf<Long?>(null) }
    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = Espaciado.pantalla).padding(bottom = Espaciado.xl)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Conversaciones", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (conversaciones.isNotEmpty()) TextButton(onClick = { confirmarTodo = true }) { Text("Borrar todo", color = MaterialTheme.colorScheme.error) }
            }
            Text("Guardadas solo en este teléfono, cifradas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Espaciado.s))
            if (conversaciones.isEmpty()) {
                Text("Aún no hay conversaciones.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = Espaciado.l))
            }
            LazyColumn {
                items(conversaciones, key = { it.id }) { conv ->
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onAbrir(conv.id) }.padding(vertical = Espaciado.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(conv.titulo, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { confirmarUna = conv.id }) { Icon(Icons.Rounded.Delete, contentDescription = "Borrar conversación") }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
    if (confirmarTodo) {
        DialogoConfirmacion(
            titulo = "Borrar historial",
            mensaje = "Se borrarán todas las conversaciones de LControl AI. Tus ingresos, gastos y pagos no se modifican.",
            textoConfirmar = "Borrar todo",
            onConfirmar = { confirmarTodo = false; onEliminarTodo() },
            onCancelar = { confirmarTodo = false },
            destructivo = true,
        )
    }
    confirmarUna?.let { id ->
        DialogoConfirmacion(
            titulo = "Borrar conversación",
            mensaje = "La conversación se borrará de este teléfono.",
            textoConfirmar = "Borrar",
            onConfirmar = { confirmarUna = null; onEliminar(id) },
            onCancelar = { confirmarUna = null },
            destructivo = true,
        )
    }
}
