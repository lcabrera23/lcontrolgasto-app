# LControl

App Android nativa y **100 % offline** para administrar finanzas personales (ingresos, gastos, gastos recurrentes, pagos parciales, préstamos, reportes). Los datos viven solo en el teléfono (Room + SQLite cifrado con SQLCipher). Sin cuentas, servidores ni nube.

- Arquitectura y reglas de negocio: [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md)
- Distribución: APK por link + `version.json` en servidor propio (ver `update/`).

## Compilar

Requisitos: Android Studio (JBR 21) y Android SDK 36.

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```
