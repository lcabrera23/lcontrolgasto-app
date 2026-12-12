<#
.SYNOPSIS
  Compila el APK de release firmado y genera version.json listo para subir a tu servidor.

.EXAMPLE
  .\scripts\publicar-version.ps1 -Notas "Préstamos", "Correcciones"

  Antes: sube lcontrol.versionCode (y versionName) en gradle.properties.
  Resultado en dist\: LControlGasto-<versionName>.apk y version.json. Cópialos a la carpeta de
  actualizaciones de LControlAI.Api en el servidor (primero el APK, luego version.json).
  -UrlBase solo cambia si el APK se sirve desde otro sitio.
  -MinSupportedVersionCode: por defecto es el versionCode publicado, así que la actualización es
  OBLIGATORIA (la app la pide al abrirse y no deja seguir hasta actualizar). Pasa 0 para que sea opcional.
#>
param(
    [string]$UrlBase = 'https://apicontrol.alltotalit.com/v1/actualizacion',
    [string[]]$Notas = @(),
    [int]$MinSupportedVersionCode = -1
)
$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
Set-Location $raiz

if (-not $UrlBase.StartsWith('https://')) { throw 'UrlBase debe empezar por https://' }
if (-not (Test-Path 'keystore.properties')) {
    throw 'Falta keystore.properties (storeFile, storePassword, keyAlias, keyPassword). Sin la firma de release no se puede publicar.'
}

$props = @{}
Get-Content 'gradle.properties' | Where-Object { $_ -match '^\s*lcontrol\.' } | ForEach-Object {
    $k, $v = $_ -split '=', 2; $props[$k.Trim()] = $v.Trim()
}
$versionCode = [int]$props['lcontrol.versionCode']
$versionName = $props['lcontrol.versionName']
if ($MinSupportedVersionCode -lt 0) { $MinSupportedVersionCode = $versionCode }

if (-not $env:JAVA_HOME) { $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr' }
# Gradle escribe avisos en stderr; con 'Stop' PowerShell 5.1 los trataría como error.
$ErrorActionPreference = 'Continue'
& .\gradlew.bat assembleRelease -q
$codigo = $LASTEXITCODE
$ErrorActionPreference = 'Stop'
if ($codigo -ne 0) { throw 'Falló assembleRelease' }

$apk = 'app\build\outputs\apk\release\app-release.apk'
if (-not (Test-Path $apk)) { throw "No se encontró $apk (¿la firma de release está configurada?)" }

New-Item -ItemType Directory -Force 'dist' | Out-Null
$nombre = "LControlGasto-$versionName.apk"
$destino = Join-Path 'dist' $nombre
Copy-Item $apk $destino -Force

$manifiesto = [ordered]@{
    versionCode             = $versionCode
    versionName             = $versionName
    minSupportedVersionCode = $MinSupportedVersionCode
    apkUrl                  = "$($UrlBase.TrimEnd('/'))/$nombre"
    apkSha256               = (Get-FileHash $destino -Algorithm SHA256).Hash.ToLower()
    apkSizeBytes            = (Get-Item $destino).Length
    publishedAt             = (Get-Date -Format 'yyyy-MM-dd')
    releaseNotes            = @($Notas)
}
$json = $manifiesto | ConvertTo-Json -Depth 3
[System.IO.File]::WriteAllText((Join-Path $raiz 'dist\version.json'), $json, (New-Object System.Text.UTF8Encoding($false)))

Write-Host "Listo: dist\$nombre y dist\version.json (versionCode $versionCode)."
Write-Host "Copia ambos archivos a la carpeta de actualizaciones del servidor; se servirán en $UrlBase/"
