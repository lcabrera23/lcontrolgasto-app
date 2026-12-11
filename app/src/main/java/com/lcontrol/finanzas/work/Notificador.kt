package com.lcontrol.finanzas.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.lcontrol.finanzas.MainActivity
import com.lcontrol.finanzas.R
import com.lcontrol.finanzas.domain.calculo.Recordatorio
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Publica las notificaciones locales. Nada sale del teléfono. */
@Singleton
class Notificador @Inject constructor(@param:ApplicationContext private val context: Context) {

    fun crearCanales() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val gestor = context.getSystemService(NotificationManager::class.java)
        gestor.createNotificationChannel(
            NotificationChannel(CANAL_VENCIMIENTOS, "Vencimientos", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Pagos que vencen pronto o ya vencieron"
            },
        )
    }

    fun permitido(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun mostrar(avisos: List<Recordatorio>) {
        if (!permitido()) return
        val gestor = NotificationManagerCompat.from(context)
        val abrir = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // En pantalla bloqueada no se muestran montos ni nombres.
        val publica = NotificationCompat.Builder(context, CANAL_VENCIMIENTOS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("Tienes pagos que revisar")
            .build()
        avisos.forEach { a ->
            val n = NotificationCompat.Builder(context, CANAL_VENCIMIENTOS)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(a.titulo)
                .setContentText(a.texto)
                .setStyle(
                    if (a.detalle.isEmpty()) {
                        NotificationCompat.BigTextStyle().bigText(a.texto)
                    } else {
                        NotificationCompat.InboxStyle().also { s -> a.detalle.take(6).forEach(s::addLine) }.setSummaryText(a.texto)
                    },
                )
                .setContentIntent(abrir)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publica)
                .build()
            try {
                gestor.notify(a.clave.hashCode(), n)
            } catch (_: SecurityException) {
                // El usuario retiró el permiso entre la verificación y el aviso.
            }
        }
    }

    companion object {
        const val CANAL_VENCIMIENTOS = "vencimientos"
    }
}
