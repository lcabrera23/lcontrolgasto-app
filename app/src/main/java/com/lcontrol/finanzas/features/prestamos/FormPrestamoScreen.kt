package com.lcontrol.finanzas.features.prestamos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.lcontrol.finanzas.core.dinero.FormatoMoneda
import com.lcontrol.finanzas.core.fecha.Reloj
import com.lcontrol.finanzas.domain.model.Beneficiario
import com.lcontrol.finanzas.domain.model.BorradorPrestamo
import com.lcontrol.finanzas.domain.model.Categoria
import com.lcontrol.finanzas.domain.model.Frecuencia
import com.lcontrol.finanzas.domain.model.TipoCategoria
import com.lcontrol.finanzas.domain.repository.BeneficiarioRepositorio
import com.lcontrol.finanzas.domain.repository.CategoriaRepositorio
import com.lcontrol.finanzas.domain.repository.PrestamoRepositorio
import com.lcontrol.finanzas.navigation.RutaFormPrestamo
import com.lcontrol.finanzas.presentation.components.BarraSuperior
import com.lcontrol.finanzas.presentation.components.BotonPrincipal
import com.lcontrol.finanzas.presentation.components.CampoFecha
import com.lcontrol.finanzas.presentation.components.CampoMonto
import com.lcontrol.finanzas.presentation.components.CampoSeleccion
import com.lcontrol.finanzas.presentation.components.CampoTexto
import com.lcontrol.finanzas.presentation.components.CuerpoFormulario
import com.lcontrol.finanzas.presentation.components.EditorRecurrencia
import com.lcontrol.finanzas.presentation.components.EstadoRecurrencia
import com.lcontrol.finanzas.presentation.components.HojaNombreRapido
import com.lcontrol.finanzas.presentation.components.IconosCategoria
import com.lcontrol.finanzas.presentation.components.OpcionSeleccion
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class FormPrestamoUi(
    val cargando: Boolean = true,
    val id: Long = 0,
    val beneficiarioId: Long? = null,
    val descripcion: String = "",
    val montoTotal: String = "",
    val cuota: String = "",
    val fechaPrestamo: LocalDate = LocalDate.now(),
    val categoriaId: Long? = null,
    val recurrencia: EstadoRecurrencia = EstadoRecurrencia(),
    val observaciones: String = "",
    val errorBeneficiario: String? = null,
    val errorTotal: String? = null,
    val errorCuota: String? = null,
    val error: String? = null,
    val guardando: Boolean = false,
    val terminado: String? = null,
) {
    val esNuevo get() = id == 0L
}

@HiltViewModel
class FormPrestamoViewModel @Inject constructor(
    estadoGuardado: SavedStateHandle,
    private val repositorio: PrestamoRepositorio,
    categoriasRepo: CategoriaRepositorio,
    private val beneficiariosRepo: BeneficiarioRepositorio,
    reloj: Reloj,
) : ViewModel() {

    private val ruta = estadoGuardado.toRoute<RutaFormPrestamo>()
    val ui = MutableStateFlow(
        FormPrestamoUi(
            id = ruta.id,
            fechaPrestamo = reloj.hoy(),
            recurrencia = EstadoRecurrencia(fechaInicio = reloj.hoy().plusMonths(1), dia1 = reloj.hoy().dayOfMonth.toString()),
        ),
    )
    val categorias: StateFlow<List<Categoria>> = categoriasRepo.observar(TipoCategoria.GASTO, incluirInactivas = true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val beneficiarios: StateFlow<List<Beneficiario>> = beneficiariosRepo.observar(incluirInactivos = true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val altaBeneficiario = MutableStateFlow(false)
    val errorAlta = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            val p = if (ruta.id != 0L) repositorio.obtener(ruta.id) else null
            // Por defecto, la categoría "Préstamos" de la semilla.
            val categoriaPorDefecto = categoriasRepo.observar(TipoCategoria.GASTO).first().firstOrNull { it.icono == "prestamo" }?.id
            ui.update {
                if (p == null) {
                    it.copy(cargando = false, categoriaId = categoriaPorDefecto)
                } else {
                    it.copy(
                        cargando = false, beneficiarioId = p.beneficiarioId, descripcion = p.descripcion,
                        montoTotal = p.montoInicial?.let(FormatoMoneda::aTextoEditable).orEmpty(), cuota = FormatoMoneda.aTextoEditable(p.cuota),
                        fechaPrestamo = p.fechaPrestamo, categoriaId = p.categoriaId, recurrencia = EstadoRecurrencia.desde(p.recurrencia),
                        observaciones = p.observaciones.orEmpty(),
                    )
                }
            }
        }
    }

    fun cambiar(t: (FormPrestamoUi) -> FormPrestamoUi) = ui.update { t(it).copy(error = null) }

    fun guardar() {
        val s = ui.value
        val cuota = FormatoMoneda.leer(s.cuota)?.takeIf { it.esPositivo }
        val total = if (s.montoTotal.isBlank()) null else FormatoMoneda.leer(s.montoTotal)?.takeIf { it.esPositivo }
        val errorTotal = if (s.montoTotal.isNotBlank() && total == null) "Monto no válido" else null
        if (cuota == null || s.beneficiarioId == null || errorTotal != null || s.categoriaId == null) {
            ui.value = s.copy(
                errorCuota = if (cuota == null) "Indica la cuota" else null,
                errorBeneficiario = if (s.beneficiarioId == null) "Indica a quién le debes" else null,
                errorTotal = errorTotal,
                error = if (s.categoriaId == null) "Selecciona una categoría" else null,
            )
            return
        }
        val recurrencia = s.recurrencia.validar().getOrElse {
            ui.value = s.copy(error = it.message)
            return
        }
        val descripcion = s.descripcion.ifBlank { "Préstamo ${beneficiarios.value.firstOrNull { it.id == s.beneficiarioId }?.nombre.orEmpty()}".trim() }
        ui.value = s.copy(guardando = true, errorCuota = null, errorBeneficiario = null, errorTotal = null)
        viewModelScope.launch {
            runCatching {
                repositorio.guardar(
                    BorradorPrestamo(s.id, descripcion, s.beneficiarioId, s.categoriaId, total, s.fechaPrestamo, cuota, recurrencia, s.observaciones),
                )
            }.onSuccess { ui.update { it.copy(guardando = false, terminado = if (s.esNuevo) "Préstamo registrado" else "Cambios aplicados desde hoy") } }
                .onFailure { e -> ui.update { it.copy(guardando = false, error = e.message) } }
        }
    }

    fun crearBeneficiario(nombre: String) {
        viewModelScope.launch {
            runCatching { beneficiariosRepo.guardar(0, nombre, null, null, true) }
                .onSuccess { id ->
                    ui.update { it.copy(beneficiarioId = id, errorBeneficiario = null) }
                    altaBeneficiario.value = false
                    errorAlta.value = null
                }
                .onFailure { errorAlta.value = it.message }
        }
    }
}

@Composable
fun FormPrestamoScreen(onTerminar: (String?) -> Unit, viewModel: FormPrestamoViewModel = hiltViewModel()) {
    val s by viewModel.ui.collectAsStateWithLifecycle()
    val categorias by viewModel.categorias.collectAsStateWithLifecycle()
    val beneficiarios by viewModel.beneficiarios.collectAsStateWithLifecycle()
    val alta by viewModel.altaBeneficiario.collectAsStateWithLifecycle()
    val errorAlta by viewModel.errorAlta.collectAsStateWithLifecycle()
    LaunchedEffect(s.terminado) { s.terminado?.let(onTerminar) }

    Column(Modifier.fillMaxSize()) {
        BarraSuperior(if (s.esNuevo) "Nuevo préstamo" else "Editar préstamo", onAtras = { onTerminar(null) })
        if (s.cargando) return@Column
        CuerpoFormulario(
            Modifier.weight(1f),
            pie = { BotonPrincipal(if (s.esNuevo) "Registrar préstamo" else "Guardar cambios", viewModel::guardar, habilitado = !s.guardando) },
        ) {
            if (!s.esNuevo) {
                Text(
                    "Los cambios se aplican desde hoy a las cuotas sin pagos. Las cuotas pagadas o pasadas no se modifican.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CampoSeleccion(
                etiqueta = "¿A quién le debes?",
                seleccion = s.beneficiarioId,
                opciones = beneficiarios.filter { it.activo || it.id == s.beneficiarioId }.map { OpcionSeleccion(it.id, it.nombre, Icons.Rounded.Person) },
                onSeleccion = { id -> viewModel.cambiar { it.copy(beneficiarioId = id, errorBeneficiario = null) } },
                accionNueva = "Nuevo beneficiario",
                onAccionNueva = { viewModel.altaBeneficiario.value = true },
                color = LControlTheme.colores.prestamo,
                error = s.errorBeneficiario,
            )
            CampoMonto(s.cuota, { v -> viewModel.cambiar { it.copy(cuota = v, errorCuota = null) } }, etiqueta = "Cuota", error = s.errorCuota)
            CampoMonto(s.montoTotal, { v -> viewModel.cambiar { it.copy(montoTotal = v, errorTotal = null) } }, etiqueta = "Monto total (opcional)", error = s.errorTotal)
            Text(
                "Con monto total la app calcula cuánto falta y recorta la última cuota. Sin él, la cuota se repite hasta que lo pauses.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CampoTexto(s.descripcion, { v -> viewModel.cambiar { it.copy(descripcion = v) } }, "Descripción (opcional)")
            CampoFecha("Fecha del préstamo", s.fechaPrestamo, { f -> f?.let { viewModel.cambiar { it.copy(fechaPrestamo = f) } } })
            EditorRecurrencia(
                s.recurrencia,
                { r -> viewModel.cambiar { it.copy(recurrencia = r) } },
                etiquetaDia = if (s.recurrencia.frecuencia == Frecuencia.MENSUAL) "Día de pago" else "Día",
                etiquetaInicio = "Primera cuota",
                frecuencias = listOf(Frecuencia.SEMANAL, Frecuencia.QUINCENAL, Frecuencia.MENSUAL),
            )
            CampoSeleccion(
                etiqueta = "Categoría",
                seleccion = s.categoriaId,
                opciones = categorias.filter { it.activa || it.id == s.categoriaId }.map { OpcionSeleccion(it.id, it.nombre, IconosCategoria.de(it.icono)) },
                onSeleccion = { id -> viewModel.cambiar { it.copy(categoriaId = id) } },
            )
            CampoTexto(s.observaciones, { v -> viewModel.cambiar { it.copy(observaciones = v) } }, "Observaciones (opcional)", unaLinea = false)
            if (s.error != null) Text(s.error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }

    if (alta) {
        HojaNombreRapido(
            titulo = "Nuevo beneficiario",
            etiqueta = "Nombre",
            error = errorAlta,
            onCerrar = { viewModel.altaBeneficiario.value = false; viewModel.errorAlta.value = null },
            onCrear = viewModel::crearBeneficiario,
        )
    }
}
