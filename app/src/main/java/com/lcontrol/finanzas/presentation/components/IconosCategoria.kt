package com.lcontrol.finanzas.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector

/** Iconos disponibles para categorías. La clave es lo que se guarda en Room (`categoria.icono`). */
object IconosCategoria {
    val disponibles: List<Pair<String, ImageVector>> = listOf(
        "casa" to Icons.Rounded.Home,
        "luz" to Icons.Rounded.Lightbulb,
        "internet" to Icons.Rounded.Wifi,
        "agua" to Icons.Rounded.WaterDrop,
        "telefono" to Icons.Rounded.PhoneAndroid,
        "comida" to Icons.Rounded.Restaurant,
        "ninos" to Icons.Rounded.ChildCare,
        "gimnasio" to Icons.Rounded.FitnessCenter,
        "transporte" to Icons.Rounded.DirectionsBus,
        "combustible" to Icons.Rounded.LocalGasStation,
        "prestamo" to Icons.Rounded.Handshake,
        "tarjeta" to Icons.Rounded.CreditCard,
        "ahorro" to Icons.Rounded.Savings,
        "salud" to Icons.Rounded.LocalHospital,
        "educacion" to Icons.Rounded.School,
        "seguro" to Icons.Rounded.Shield,
        "suscripcion" to Icons.Rounded.Subscriptions,
        "ropa" to Icons.Rounded.Checkroom,
        "entretenimiento" to Icons.Rounded.Movie,
        "mascota" to Icons.Rounded.Pets,
        "sueldo" to Icons.Rounded.Work,
        "freelance" to Icons.Rounded.Laptop,
        "extra" to Icons.Rounded.AddCard,
        "inversion" to Icons.AutoMirrored.Rounded.TrendingUp,
        "regalo" to Icons.Rounded.CardGiftcard,
        "otros" to Icons.Rounded.Category,
    )

    private val porClave = disponibles.toMap()

    fun de(clave: String?): ImageVector = clave?.let(porClave::get) ?: Icons.Rounded.Category
}
