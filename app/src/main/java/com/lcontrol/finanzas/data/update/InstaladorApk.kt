package com.lcontrol.finanzas.data.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import javax.inject.Inject

/** Instala con PackageInstaller (Android pide confirmación al usuario). */
class InstaladorApk(private val context: Context) {

    fun puedeInstalar(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun instalar(apk: File) {
        val instalador = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
        }
        val id = instalador.createSession(params)
        instalador.openSession(id).use { sesion ->
            apk.inputStream().use { entrada ->
                sesion.openWrite("base.apk", 0, apk.length()).use { salida ->
                    entrada.copyTo(salida)
                    sesion.fsync(salida)
                }
            }
            val intent = Intent(context, ReceptorInstalacion::class.java).setPackage(context.packageName)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            sesion.commit(PendingIntent.getBroadcast(context, id, intent, flags).intentSender)
        }
    }
}

/** Recibe el resultado de la instalación. Si Android necesita confirmación, abre su pantalla. */
@AndroidEntryPoint
class ReceptorInstalacion : BroadcastReceiver() {

    @Inject lateinit var gestor: GestorActualizacion

    override fun onReceive(context: Context, intent: Intent) {
        when (val estado = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirmar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirmar?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // La app se reemplaza y se reinicia.
            else -> {
                val mensaje = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Log.w("LControl", "Instalación fallida ($estado): $mensaje")
                gestor.instalacionFallida(
                    if (estado == PackageInstaller.STATUS_FAILURE_ABORTED) "Instalación cancelada" else "No se pudo instalar la actualización",
                )
            }
        }
    }
}
