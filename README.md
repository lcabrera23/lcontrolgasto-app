# LControl

App Android nativa y **offline** para administrar finanzas personales (ingresos, gastos, gastos recurrentes, pagos parciales, préstamos, reportes). Los datos viven solo en el teléfono (Room + SQLite cifrado con SQLCipher). Sin cuentas ni nube.

- Arquitectura y reglas de negocio: [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md)
- Distribución: APK por link + `version.json` en servidor propio (ver `update/`).
- **LControl AI**: asistente financiero. El análisis se calcula siempre en el teléfono; la redacción con Claude Haiku es opcional (requiere consentimiento y conexión) y solo envía un resumen agregado a un servicio propio. Detalles: [docs/LCONTROL_AI.md](docs/LCONTROL_AI.md)

## Compilar

Requisitos: Android Studio (JBR 21) y Android SDK 36.

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

### LControl AI en desarrollo

La URL del servicio se toma de `lcontrol.aiBaseUrl` (`gradle.properties` o `local.properties`, solo HTTPS). En debug apunta a `http://localhost:5080`:

```powershell
adb reverse tcp:5080 tcp:5080
```

La clave de Anthropic **no** va en la app ni en el repo: vive solo en el servidor `LControlAI.Api`.
