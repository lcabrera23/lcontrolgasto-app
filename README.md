# LControl

App Android nativa para administrar las finanzas personales: ingresos, gastos, compromisos de pago, pagos parciales, préstamos, reportes y un asesor financiero con IA (**LControl AI**). Los datos viven solo en el teléfono, en una base cifrada. No hay cuentas ni nube.

El sistema tiene dos piezas:

| Pieza | Repositorio | Qué es |
|---|---|---|
| **App LControl** | este repo (`lcontrolgasto-app`) | App Android (Kotlin, Jetpack Compose). Toda la contabilidad corre en el teléfono. |
| **LControlAI.Api** | `C:\Users\ce_19\source\repos\LControlAI.Api` | API propia (.NET 10, IIS) en `https://apicontrol.alltotalit.com`. Hace de intermediaria con Claude Haiku para LControl AI y sirve las actualizaciones del APK. |

Documentación detallada: [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md) (diseño y reglas de negocio), [docs/LCONTROL_AI.md](docs/LCONTROL_AI.md) (asistente, fórmulas y contrato de la API) y [docs/DISENO.md](docs/DISENO.md) (identidad visual).

---

## Qué hace la app

### Inicio (dashboard)
- Selector de mes y año.
- Tarjetas del mes: ingresos recibidos, gastos del mes, gastos fijos, pagados, pendientes, parciales, vencidos, balance real, disponible acumulado y compromisos pendientes.
- Barra de "pagado frente a comprometido" y listas de próximos vencimientos (7 días) y pagos atrasados.
- Botón **Registrar** para anotar un gasto o un ingreso al momento, y acceso directo a LControl AI en la cabecera.

### Movimientos
- Pestañas **Gastos** e **Ingresos** del mes, con filtros por estado, categoría y beneficiario.
- **Gastos (compromisos)**: cada gasto es un monto a pagar con vencimiento. Si ya está pagado, se marca "Pagado ahora" y se registra el pago en el mismo paso.
- Estado calculado automáticamente: **Pendiente**, **Parcial**, **Pagado** o **Vencido**.
- **Pagos parciales**: varios abonos por compromiso, con historial. No se permite pagar más que el saldo. En gastos variables (p. ej. la luz) se puede ajustar el monto de ese mes antes de pagar.
- **Ingresos**: recurrentes (generan ingresos *esperados* que se confirman como *recibidos*, con monto y fecha ajustables) y extraordinarios. Solo los recibidos cuentan en los balances.
- Eliminar: un gasto con pagos o generado por una plantilla se **anula** (no se borra el historial); un ingreso generado que no llegó queda como "No recibido".

### Gastos e ingresos fijos (recurrentes)
- Plantillas semanales, quincenales, mensuales o anuales, con día de cobro o pago (el 31 se ajusta a fin de mes, también en febrero y años bisiestos).
- Generan los compromisos e ingresos esperados de cada período sin duplicados, aunque la app se abra muchas veces.
- Pausar, reactivar, finalizar o editar se aplica desde hoy: el pasado y lo que ya tiene abonos no se tocan.

### Préstamos
- Deuda con un beneficiario: monto inicial, cuota, frecuencia y primer vencimiento.
- Genera las cuotas como compromisos (la última se recorta al saldo). Muestra abonado, saldo y progreso.
- **Abono extraordinario** que replanifica las cuotas futuras sin pagos.
- El dashboard cuenta solo las cuotas del mes, nunca la deuda total (sin doble conteo).

### Reportes
- Filtros por mes, año, categoría, beneficiario, tipo y estado.
- Gráficos propios: dona por categoría, barras de ingresos frente a gastos de 12 meses y gastos por beneficiario, con tabla de detalle.

### LControl AI (asesor financiero)
- Chat en **Inicio › LControl AI** y **Más › LControl AI**.
- Responde preguntas sobre las finanzas del usuario: análisis del mes, qué pagar primero, **planes de pago**, planes de ahorro, gastos más altos, deudas y cómo mejorar.
- Las métricas, la evaluación orientativa (0–100) y las recomendaciones se calculan **siempre en el teléfono**. Claude Haiku redacta la respuesta con un **resumen** de esas cifras.
- La respuesta llega **en streaming**: primero aparecen tres puntos animados ("escribiendo…") y luego el texto mientras se escribe.
- Conversa de verdad: responde solo lo preguntado y no repite el resumen en los mensajes de seguimiento.
- Si una cifra de la respuesta no sale de los registros, la app muestra un aviso.
- Sin conexión, o si el servicio falla, responde el motor local por reglas.
- **Nunca modifica datos**: si se le pide registrar algo, indica usar el botón Registrar.
- Historial de conversaciones guardado solo en el teléfono (base aparte, cifrada), con opción de borrar una o todas.

### Más
- **Categorías** y **Beneficiarios** (alta, edición, desactivación si están en uso).
- **Gastos fijos** e **ingresos fijos**.
- **Apariencia**: tema claro, oscuro o según el sistema.
- **Seguridad**: PIN de 4 a 6 dígitos y huella o rostro; bloqueo al volver a la app tras unos minutos; opción de ocultar el contenido en capturas.
- **Notificaciones** locales: vencimientos (anticipación de 0 a 7 días y hora preferida), pagos pendientes y resumen.
- **Respaldo** cifrado `.lcbak` (AES-256-GCM con contraseña), restauración con vista previa y exportación **CSV** compatible con Excel.
- **Importar de la web**: asistente para pasar los compromisos de la antigua web como gastos fijos.
- **Actualizaciones**: cada vez que se abre la app (o vuelve a primer plano) busca una versión nueva. Si la hay, muestra un aviso que la descarga, verifica su SHA-256 y que esté firmada con el mismo certificado, y la instala. Si la versión es obligatoria, el aviso no se puede cerrar hasta actualizar.

---

## Privacidad y seguridad
- Base de datos Room cifrada con **SQLCipher**; la clave se protege con el Android Keystore.
- Sin cuentas, sin analítica, sin Firebase. Respaldo automático de Android desactivado.
- Red solo para dos cosas: **actualizaciones** (GET sin datos del usuario) y **LControl AI** (resumen agregado de cifras del mes y los 10 gastos más altos con concepto y categoría). Nunca se envían nombres de beneficiarios, teléfonos, observaciones ni la base de datos.
- La clave de Anthropic vive solo en el servidor. La app guarda un token de instalación cifrado.
- Release exige HTTPS.

## LControlAI.Api (servidor)

| Ruta | Uso |
|---|---|
| `POST /v1/registro` | Registra la instalación y devuelve su token. |
| `POST /v1/chat/stream` | Chat con Claude Haiku en streaming (Server-Sent Events). Es el que usa la app. |
| `POST /v1/chat` | Chat con respuesta completa en JSON (versiones anteriores de la app). |
| `GET /v1/actualizacion/version.json` | Manifiesto de la última versión de la app. |
| `GET /v1/actualizacion/<archivo>.apk` | Descarga del APK. |
| `GET /descargar` | Enlace fijo a la última versión, para compartir. |
| `GET /scalar` | Documentación interactiva de la API. |

Límites: cuota diaria de consultas por instalación, límites por IP y tamaño máximo de petición. Detalles y despliegue en el README del repo de la API.

---

## Tecnología
Kotlin, Jetpack Compose + Material 3, Navigation Compose (rutas tipadas), Hilt, Coroutines/Flow, Room + SQLCipher, DataStore, WorkManager, androidx.biometric y kotlinx-serialization. MVVM: `Screen → ViewModel → UseCase → Repository → DAO`. Dinero en centavos (`Long`), fechas `java.time`. minSdk 26, target 36.

## Compilar y probar

Requisitos: Android Studio (JBR 21) y Android SDK 36.

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

En debug, LControl AI apunta a `http://localhost:5080`. Con la API corriendo en el PC:

```powershell
adb reverse tcp:5080 tcp:5080
```

La URL de producción se toma de `lcontrol.aiBaseUrl` (`gradle.properties` o `local.properties`, solo HTTPS).

## Publicar una versión

1. Sube `lcontrol.versionCode` y `lcontrol.versionName` en `gradle.properties` (el `versionCode` debe ser mayor que el publicado o los teléfonos no verán la actualización).
2. Genera el APK firmado y el manifiesto (necesita `keystore.properties`, que no está en git):
   ```powershell
   .\scripts\publicar-version.ps1 -Notas "Novedad 1", "Novedad 2"
   ```
   Por defecto la versión es **obligatoria** (`minSupportedVersionCode` = el nuevo `versionCode`): al abrir la app se pide actualizar y no se puede seguir sin hacerlo. Para una versión opcional añade `-MinSupportedVersionCode 0`.
3. Copia `dist\LControlGasto-<versión>.apk` y después `dist\version.json` a la carpeta de actualizaciones del servidor. Las apps instaladas lo detectan al abrirse.

**Guarda una copia del keystore de release**: si se pierde, ya no se pueden publicar actualizaciones.
