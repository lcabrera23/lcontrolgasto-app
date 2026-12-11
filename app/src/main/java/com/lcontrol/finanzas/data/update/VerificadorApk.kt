package com.lcontrol.finanzas.data.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import com.lcontrol.finanzas.domain.model.ErrorNegocio
import java.io.File
import java.security.MessageDigest

/**
 * Antes de instalar: el APK debe ser de esta misma app (mismo paquete), de una versión mayor
 * y firmado con el mismo certificado que la app instalada. Así un APK alterado o ajeno nunca se instala.
 */
class VerificadorApk(private val context: Context) {

    fun verificar(apk: File, versionEsperada: Int) {
        val pm = context.packageManager
        val nuevo = infoArchivo(pm, apk) ?: throw ErrorNegocio("El archivo descargado no es un APK válido")
        if (nuevo.packageName != context.packageName) throw ErrorNegocio("La actualización es de otra aplicación")
        val codigoNuevo = codigo(nuevo)
        if (codigoNuevo != versionEsperada.toLong()) throw ErrorNegocio("La versión del APK no coincide con la publicada")
        if (codigoNuevo <= codigo(pm.getPackageInfo(context.packageName, 0))) throw ErrorNegocio("El APK no es más nuevo que la versión instalada")
        val instalada = huellas(firmas(instalada(pm)))
        val delApk = huellas(firmas(nuevo))
        if (instalada.isEmpty() || delApk.isEmpty() || instalada.intersect(delApk).isEmpty()) {
            throw ErrorNegocio("La firma de la actualización no coincide con la de la app. No se instalará.")
        }
    }

    @Suppress("DEPRECATION")
    private fun infoArchivo(pm: PackageManager, apk: File): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val info = pm.getPackageArchiveInfo(apk.absolutePath, flags) ?: return null
        // Algunas versiones no rellenan signingInfo para archivos: se reintenta con las firmas clásicas.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && info.signingInfo == null) {
            return pm.getPackageArchiveInfo(apk.absolutePath, PackageManager.GET_SIGNATURES)
        }
        return info
    }

    @Suppress("DEPRECATION")
    private fun instalada(pm: PackageManager): PackageInfo =
        pm.getPackageInfo(
            context.packageName,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES,
        )

    @Suppress("DEPRECATION")
    private fun firmas(info: PackageInfo): List<Signature> {
        val si = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.signingInfo else null
        return when {
            si == null -> info.signatures?.toList().orEmpty()
            si.hasMultipleSigners() -> si.apkContentsSigners.toList()
            // Incluye el historial por si la clave de firma se rotó.
            else -> si.signingCertificateHistory.toList()
        }
    }

    @Suppress("DEPRECATION")
    private fun codigo(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()

    private fun huellas(firmas: List<Signature>): Set<String> =
        firmas.map { s -> MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) } }.toSet()
}
