package com.lcontrol.finanzas.features.seguridad

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.lcontrol.finanzas.presentation.components.LogoLControl
import com.lcontrol.finanzas.presentation.theme.Espaciado
import com.lcontrol.finanzas.presentation.theme.LControlTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val LARGO_MAXIMO = 6

/** Pantalla que tapa la app hasta que se introduce el PIN o la huella. */
@Composable
fun PantallaBloqueo(gestor: GestorBloqueo, biometria: Boolean) {
    val alcance = rememberCoroutineScope()
    val actividad = LocalContext.current as? FragmentActivity
    var pin by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var esperando by remember { mutableStateOf(0L) }
    var verificando by remember { mutableStateOf(false) }
    val puedeHuella = biometria && actividad != null && biometriaDisponible(actividad)

    fun pedirHuella() {
        actividad?.let { pedirBiometria(it, onExito = gestor::desbloquearConBiometria) }
    }

    LaunchedEffect(puedeHuella) { if (puedeHuella) pedirHuella() }
    LaunchedEffect(esperando) {
        if (esperando > 0) {
            delay(1_000)
            esperando -= 1
            if (esperando == 0L) mensaje = null
        }
    }

    fun intentar(valor: String) {
        verificando = true
        alcance.launch {
            when (val r = gestor.verificar(valor)) {
                ResultadoPin.Correcto -> Unit
                is ResultadoPin.Incorrecto -> mensaje = "PIN incorrecto" + if (r.intentosAntesDeEsperar <= 2) " · quedan ${r.intentosAntesDeEsperar} intentos" else ""
                is ResultadoPin.Esperar -> {
                    esperando = r.segundos
                    mensaje = "Demasiados intentos"
                }
            }
            pin = ""
            verificando = false
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.systemBarsPadding().padding(Espaciado.pantalla),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.6f))
            LogoLControl(conLema = false)
            Spacer(Modifier.height(Espaciado.xl))
            Text("Ingresa tu PIN", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(Espaciado.m))
            Row(
                horizontalArrangement = Arrangement.spacedBy(Espaciado.m),
                modifier = Modifier.semantics { contentDescription = "${pin.length} dígitos ingresados" },
            ) {
                repeat(maxOf(4, pin.length)) { i ->
                    val lleno = i < pin.length
                    Box(
                        Modifier.size(14.dp).background(if (lleno) LControlTheme.colores.marca else MaterialTheme.colorScheme.surface, CircleShape)
                            .border(1.5.dp, LControlTheme.colores.marca, CircleShape),
                    )
                }
            }
            Spacer(Modifier.height(Espaciado.m))
            Text(
                when {
                    esperando > 0 -> "Espera $esperando s para intentar de nuevo"
                    else -> mensaje ?: " "
                },
                style = MaterialTheme.typography.bodyMedium,
                color = LControlTheme.colores.vencido.contenido,
            )
            Spacer(Modifier.weight(0.4f))
            TecladoPin(
                habilitado = esperando == 0L && !verificando,
                onDigito = { d ->
                    if (pin.length < LARGO_MAXIMO) {
                        pin += d
                        mensaje = null
                    }
                },
                onBorrar = { pin = pin.dropLast(1) },
                onAceptar = { if (pin.length >= 4) intentar(pin) },
                onHuella = if (puedeHuella) ::pedirHuella else null,
            )
            Spacer(Modifier.height(Espaciado.l))
        }
    }
}

@Composable
private fun TecladoPin(habilitado: Boolean, onDigito: (Char) -> Unit, onBorrar: () -> Unit, onAceptar: () -> Unit, onHuella: (() -> Unit)?) {
    val filas = listOf("123", "456", "789")
    Column(verticalArrangement = Arrangement.spacedBy(Espaciado.s)) {
        filas.forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(Espaciado.l)) {
                fila.forEach { d -> Tecla(d.toString(), habilitado) { onDigito(d) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Espaciado.l)) {
            TeclaIcono(habilitado, "Borrar", onBorrar) { Icon(Icons.AutoMirrored.Rounded.Backspace, null) }
            Tecla("0", habilitado) { onDigito('0') }
            Tecla("OK", habilitado, onAceptar)
        }
        if (onHuella != null) {
            Row(Modifier.align(Alignment.CenterHorizontally).padding(top = Espaciado.s)) {
                TeclaIcono(true, "Usar huella", onHuella) { Icon(Icons.Rounded.Fingerprint, null, Modifier.size(32.dp)) }
            }
        }
    }
}

@Composable
private fun Tecla(texto: String, habilitado: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = habilitado,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(76.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { Text(texto, style = MaterialTheme.typography.headlineSmall) }
    }
}

@Composable
private fun TeclaIcono(habilitado: Boolean, descripcion: String, onClick: () -> Unit, icono: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = habilitado,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(76.dp).semantics { contentDescription = descripcion },
    ) {
        Box(contentAlignment = Alignment.Center) { icono() }
    }
}

fun biometriaDisponible(actividad: FragmentActivity): Boolean =
    BiometricManager.from(actividad).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

fun pedirBiometria(actividad: FragmentActivity, titulo: String = "Desbloquear LControlGasto", onExito: () -> Unit) {
    val prompt = BiometricPrompt(
        actividad,
        ContextCompat.getMainExecutor(actividad),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onExito()
        },
    )
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(titulo)
            .setNegativeButtonText("Usar PIN")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build(),
    )
}
