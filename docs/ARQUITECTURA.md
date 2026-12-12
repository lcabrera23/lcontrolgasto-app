> Documento de arquitectura aprobado el 2026-12-11. Fuente de verdad del diseño de LControl.

# LControl – Arquitectura (Android nativa, offline)

## Contexto
El usuario tiene una web (Next.js en Vercel, https://lcontrolgasto.vercel.app/) muy básica para controlar gastos y quiere sustituirla por una app Android nativa **100 % offline**, privada, sin cuentas ni backend, distribuida **solo por APK vía link**, con un **version.json** en un servidor propio para que la app detecte e instale actualizaciones. El repo `lcontrolgasto-app` está vacío (solo README); el SDK Android (API 36, build-tools 35–37) y Android Studio (JBR) ya están instalados en la máquina.

Decisiones confirmadas por el usuario:
- Actualización **dentro de la app** (lee version.json, descarga, verifica e instala). Se acepta el permiso INTERNET **solo** para este módulo.
- version.json + APK alojados en **servidor propio** (URL configurable en build).
- **SQLCipher desde el inicio** (clave protegida con Android Keystore).
- Los elementos de la web (madelin, Luis, Casa, Luz, préstamo…) son en realidad **compromisos/pagos que hace**, no categorías puras → se migran como gastos recurrentes con categoría + beneficiario.

---

## 1. Análisis de la app web actual
| Pantalla | Qué hace hoy | Problemas detectados |
|---|---|---|
| Inicio `/` | Vacía (solo navbar y logo) | Sin dashboard ni indicadores |
| Gastos `/gastos` | Form: Categoría (select) + Monto → "Crear Gasto". Tabla Gasto/Monto/Acción (editar/eliminar). Total ($8,500.00) | Sin fecha, sin vencimiento, sin estado, sin pagos parciales, sin mes; moneda `$` en vez de RD$; total global sin período |
| Categoría `/categoria` | CRUD de nombres (`/categoria/create`, `/categoria/{id}`) | Mezcla personas (madelin, Luis, Carmen, Matthew, Maite, Tobia) con conceptos (Casa, Luz, Internet, Gym, Comida, Niños, pasaje, ahorros, targeta, Credicefi, INT IA, prestamo); "Luz" duplicada (ids 46 y 62) |

Lógica aprovechable: el concepto "gasto = categoría + monto" y la lista real de compromisos del usuario. No hay ingresos, préstamos, recurrencia ni historial: todo eso es nuevo. No se elimina ninguna función: Inicio → Dashboard, Gastos → Gastos/Compromisos, Categoría → Categorías (+ Beneficiarios separados).

**Migración de datos**: en el primer inicio, un asistente opcional "Tus compromisos de la web" lista esos 18 nombres; por cada uno el usuario confirma categoría (p. ej. Luis → Préstamos + beneficiario Luis; Luz → Servicios/Luz), monto y día de vencimiento, y se crean como gastos recurrentes. "Luz" duplicada se fusiona. Se pueden omitir.

## 2. Análisis funcional (Android)
- **Dashboard**: selector mes/año; tarjetas de ingresos, gastos, fijos, pagados, pendientes, parciales, vencidos, disponible, comprometido; lista "Próximos vencimientos".
- **Ingresos**: CRUD; recurrentes (plantillas) que generan ingresos **esperados** que el usuario confirma como **recibidos**.
- **Gastos / Compromisos**: todo gasto es un *compromiso* (monto a pagar con vencimiento). Un gasto ya pagado = compromiso + pago en la misma transacción (switch "Pagado ahora").
- **Gastos recurrentes**: plantillas que generan compromisos por período, idempotente.
- **Pagos parciales**: N pagos por compromiso, historial inmutable; estado calculado.
- **Préstamos**: deuda global con beneficiario; genera cuotas (compromisos). El dashboard solo cuenta cuotas → no hay doble conteo.
- **Reportes**: filtros por mes, año, categoría, beneficiario, tipo, estado; gráficos.
- **Notificaciones locales** (WorkManager), **PIN/biometría**, **respaldo cifrado**, **CSV**, **actualizador por version.json**.

## 3. Arquitectura técnica
- Kotlin, Jetpack Compose + Material 3 (claro/oscuro + dynamic color opcional), Navigation Compose (rutas tipadas), Hilt, Coroutines + Flow/StateFlow, Room + **SQLCipher** (`net.zetetic:sqlcipher-android` vía `SupportOpenHelperFactory`), DataStore Preferences, WorkManager, androidx.biometric, gráficos propios con Canvas de Compose (sin librería extra), kotlinx-serialization (respaldo y version.json).
- Un solo módulo Gradle `:app` organizado por capas/paquetes (suficiente para app personal; evita sobreingeniería). Version catalog `gradle/libs.versions.toml`, KSP para Room/Hilt.
- minSdk 26 (java.time nativo), target/compileSdk 36. applicationId `com.lcontrol.finanzas` (**fijo para siempre**: cambia = no actualiza).
- MVVM + UDF: `Screen (Compose) → ViewModel (StateFlow<UiState>) → UseCase (domain) → Repository (interfaz domain / impl data) → DAO (Room)`.
- Dinero: `Long` en **centavos** + value class `Dinero(centavos: Long)` con suma/resta/formato `RD$ 1,234.56` (`NumberFormat` es-DO). Nunca Float/Double; parseo de texto con `BigDecimal` → centavos.
- Fechas: `LocalDate` guardado como `epochDay: Long` (TypeConverter). Inyectable `Reloj` (Clock) para tests.

**Privacidad/manifest**: `allowBackup="false"`, `dataExtractionRules` y `fullBackupContent` excluyendo todo, `network_security_config` sin cleartext, sin Firebase/analytics. Permisos: `INTERNET` (solo actualizador), `REQUEST_INSTALL_PACKAGES`, `POST_NOTIFICATIONS`, `USE_BIOMETRIC`. `FLAG_SECURE` opcional (ajuste).

## 4–5. Modelo entidad-relación (Room)
Todas las tablas: `id INTEGER PK autoincrement`, `uuid TEXT UNIQUE` (para respaldo/restauración sin duplicados), `creadoEn`, `actualizadoEn`.

```
categoria(id, uuid, nombre, tipo[INGRESO|GASTO], icono, colorArgb, activa)        UNIQUE(nombre COLLATE NOCASE, tipo)
beneficiario(id, uuid, nombre, telefono?, notas?, activo)                         UNIQUE(nombre COLLATE NOCASE)

ingreso_recurrente(id, uuid, descripcion, categoriaId→categoria, origen?, montoCentavos,
                   frecuencia, dia1, dia2?, mesAnual?, fechaInicio, fechaFin?, estado[ACTIVO|PAUSADO|FINALIZADO])
ingreso(id, uuid, descripcion, categoriaId→categoria, origen?, montoCentavos, fechaRecepcion,
        tipo[RECURRENTE|EXTRAORDINARIO], estado[ESPERADO|RECIBIDO], observaciones?,
        ingresoRecurrenteId?→ingreso_recurrente)                                   claveGeneracion? UNIQUE

gasto_recurrente(id, uuid, nombre, categoriaId, beneficiarioId?, montoEsperadoCentavos, tipoMonto[FIJO|VARIABLE],
                 frecuencia[SEMANAL|QUINCENAL|MENSUAL|ANUAL], dia1, dia2?, mesAnual?, fechaInicio, fechaFin?,
                 estado[ACTIVO|PAUSADO|FINALIZADO], observaciones?)
prestamo(id, uuid, beneficiarioId, categoriaId, descripcion, montoInicialCentavos?, fechaPrestamo,
         cuotaCentavos, frecuencia, dia1, dia2?, fechaPrimerVencimiento, fechaFin?, estado[ACTIVO|PAUSADO|SALDADO], observaciones?)

compromiso(id, uuid, descripcion, categoriaId, beneficiarioId?, montoCentavos, fechaRegistro, fechaVencimiento,
           origen[UNICO|RECURRENTE|CUOTA_PRESTAMO|ABONO_PRESTAMO], tipoGasto[FIJO|VARIABLE|EVENTUAL],
           gastoRecurrenteId?→gasto_recurrente, prestamoId?→prestamo, observaciones?, anulado)
           claveGeneracion? UNIQUE
pago(id, uuid, compromisoId→compromiso, fecha, montoCentavos, metodo?[EFECTIVO|TRANSFERENCIA|TARJETA|OTRO], observaciones?)
```
- FKs con `onDelete = RESTRICT` para compromiso/pago (el historial nunca se borra en cascada); categorías/beneficiarios con uso solo se **desactivan**.
- Índices en `fechaVencimiento`, `fechaRecepcion`, `pago.fecha`, `categoriaId`, `beneficiarioId`.
- Vista Room `v_compromiso_saldo` (compromiso + `SUM(pago)` = pagado, saldo) base de todas las consultas de estado.
- Preferencias (DataStore, no Room): anticipación de recordatorios, hora, PIN hash/salt, biometría, tema, último respaldo, última verificación de actualización.
- Esquema exportado (`room.schemaLocation`) y migraciones explícitas desde v1.

## 6. Estructura de paquetes
```
com.lcontrol.finanzas
├─ core/        dinero/ (Dinero, formato RD$), fecha/ (Periodo, Reloj, reglas de calendario), seguridad/ (Keystore, PIN), util/
├─ database/    LControlDatabase, entities/, dao/, views/, converters/, migrations/, DatabaseModule (SQLCipher)
├─ data/        repository/ (impl), backup/ (export/import cifrado, CSV), update/ (UpdateClient, descarga, verificación), preferences/
├─ domain/      model/, repository/ (interfaces), usecase/ (RegistrarPago, GenerarCompromisos, CalcularResumen…), calculo/ (EstadoCompromiso, Balance, GeneradorFechas)
├─ features/    dashboard/ ingresos/ gastos/ recurrentes/ pagos/ prestamos/ reportes/ categorias/ beneficiarios/ ajustes/ respaldo/ seguridad/ actualizacion/ onboarding/
│               (cada uno: XScreen.kt, XViewModel.kt, XUiState.kt, componentes/)
├─ presentation/ theme/ (colores semánticos ingreso/gasto/pagado/pendiente/vencido), components/ (TarjetaIndicador, CampoMonto, SelectorMes, ChipEstado…)
├─ navigation/  Rutas tipadas, LControlNavHost, BottomBar
└─ work/        GeneradorWorker, RecordatoriosWorker, notificaciones/
```

## 7. Navegación
Bottom bar (5): **Inicio** · **Movimientos** (tabs Gastos | Ingresos) · **Préstamos** · **Reportes** · **Más** (Gastos fijos, Categorías, Beneficiarios, Apariencia, Seguridad, Notificaciones, Respaldo, Actualizaciones, Acerca de). Registro rápido con FAB "+" en las listas. (Ajustado a la identidad visual, ver docs/DISENO.md.)
Gate de bloqueo (PIN/biometría) antes del NavHost cuando está activo. Detalles por ruta: `compromiso/{id}`, `prestamo/{id}`, `recurrente/{id}`, `ingreso/{id}`.

## 8. Pantallas
1. Onboarding (bienvenida, asistente de compromisos de la web, permiso notificaciones).
2. Dashboard: SelectorMes, tarjetas, barra "Pagado vs comprometido", próximos 7 días, atrasados.
3. Lista de gastos del mes (filtros estado/categoría/beneficiario, chips de estado, swipe → pagar).
4. Form gasto (monto grande primero, categoría, beneficiario, vencimiento, tipo, "Pagado ahora").
5. Detalle compromiso: monto, pagado, saldo, estado, historial de abonos, "Registrar pago".
6. Sheet registrar pago (monto sugerido = saldo, fecha, método, nota).
7. Ingresos: lista por mes, form, confirmar "Recibido".
8. Recurrentes (gastos e ingresos): lista con estado, form, pausar/reactivar/finalizar.
9. Préstamos: lista con barra de progreso; detalle con cuotas, abonos, saldo; abono extraordinario.
10. Reportes: filtros + gráficos (dona por categoría, barras ingresos vs egresos 12 meses, por beneficiario) y tabla.
11. Categorías / Beneficiarios (CRUD, desactivar).
12. Ajustes: tema, seguridad (PIN/biometría/FLAG_SECURE), notificaciones (anticipación 0–7 días, hora), respaldo/restauración/CSV, actualizaciones.

## 9. Reglas de negocio y cálculos
**Estado de compromiso** (puro, sin input manual), con `pagado = Σ pagos`, `saldo = monto − pagado`, `hoy` inyectado:
- `saldo ≤ 0` → PAGADO
- `hoy > fechaVencimiento` → VENCIDO (marca `conAbonos` si pagado > 0)
- `pagado > 0` → PARCIAL
- otro → PENDIENTE

**Pagos**: monto > 0; fecha ≤ hoy; **no se permite pago > saldo**. Si es gasto VARIABLE (p. ej. Luz) la UI ofrece explícitamente "Actualizar el monto de este compromiso a X" (solo ese período) y luego registra el pago, todo en una `@Transaction`. No se puede reducir el monto de un compromiso por debajo de lo pagado. Pagos se editan/anulan, nunca se borran al editar el compromiso.

**Eliminar**: un compromiso sin pagos y no generado se borra; si tiene pagos o lo generó una plantilla/préstamo se **anula** (`anulado = 1`): sale de listados y balances, sus pagos quedan en el historial pero tampoco cuentan en "pagos realizados", y no se vuelve a generar. Un ingreso generado que se elimina queda como `OMITIDO` ("No recibido") por la misma razón. Categorías y beneficiarios en uso solo se desactivan.

**Generación recurrente** (`GenerarCompromisosUseCase`, idempotente): para cada plantilla ACTIVA, calcula fechas de vencimiento desde `max(fechaInicio, última generada)` hasta `fin del mes siguiente` (o `fechaFin`), e inserta con `INSERT OR IGNORE` contra `claveGeneracion` (`R:{plantillaId}:{fecha}`, `P:{prestamoId}:{fecha}`, `I:{plantillaId}:{fecha}`; NULL en registros manuales) → sin duplicados aunque se abra la app N veces. Se ejecuta al abrir la app, al guardar una plantilla y en el worker diario. Fechas:
- MENSUAL: día `dia1`, recortado al último día del mes (31 → 28/29 feb, bisiestos vía `YearMonth.lengthOfMonth()`).
- QUINCENAL: `dia1` y `dia2` del mes (por defecto 15 y último día).
- SEMANAL: cada 7 días desde `fechaInicio`.
- ANUAL: `mesAnual`/`dia1`, recortado (29-feb → 28-feb en no bisiesto).
- **Editar plantilla** se aplica desde hoy: los compromisos con vencimiento ≥ hoy, sin abonos y no anulados se borran y se vuelven a generar con la configuración nueva. Períodos pasados o con abonos nunca se tocan. Pausar y finalizar quitan esos mismos compromisos futuros sin abonos; reactivar genera desde hoy (no retroactivo); finalizar = `fechaFin = hoy`. El generador siempre revisa desde hoy (o desde el último generado, si es anterior) para no dejar huecos entre hoy y una cuota futura ya abonada; la clave única evita duplicados.

**Préstamos**: `abonado = Σ pagos de compromisos con prestamoId`; `saldo = montoInicial − abonado` (si no hay monto inicial, solo se muestra abonado). Las cuotas se generan como compromisos; la última cuota se recorta al saldo restante; SALDADO no se guarda: se muestra cuando lo abonado cubre el monto inicial, y no se generan más cuotas porque ya está todo programado. Abono extraordinario = compromiso `ABONO_PRESTAMO` + pago en una transacción; nunca supera el saldo y después se replanifican las cuotas futuras sin pagos (la siguiente queda recortada). Editar o pausar un préstamo también replanifica desde hoy solo las cuotas sin pagos. Frecuencias admitidas: semanal, quincenal y mensual. El dashboard **nunca** suma la deuda global, solo las cuotas del período.

**Ingresos**: los recurrentes generan ingresos ESPERADO; solo los RECIBIDO cuentan en balances. Confirmar recibido permite ajustar monto/fecha.

**Indicadores del período P (mes seleccionado)**:
- Ingresos del mes = Σ ingresos RECIBIDO con `fechaRecepcion ∈ P`.
- Gastos del mes = Σ monto de compromisos (no anulados) con vencimiento ∈ P.
- Gastos fijos = mismo, solo origen RECURRENTE/CUOTA_PRESTAMO.
- Pagados / Pendientes / Parciales / Vencidos = Σ por estado (pagados: monto; resto: saldo y pagado mostrados).
- Pagos realizados en P = Σ pagos con `fecha ∈ P` (base caja).
- **Balance real** = ingresos recibidos en P − pagos realizados en P. Tarjeta adicional "Disponible acumulado" = Σ ingresos recibidos − Σ pagos hasta fin de P (u hoy si P es el mes actual).
- **Compromisos pendientes** = Σ saldo de compromisos con vencimiento ∈ P + atrasados de meses anteriores con saldo > 0.
- **Balance después de compromisos** = Balance real − Compromisos pendientes.
- Todo se expone como `Flow` desde Room → se recalcula solo al cambiar cualquier fila. Meses pasados se leen de los registros históricos (nunca se regeneran).

**Validación**: montos > 0 y ≤ 999,999,999.99; fechaFin ≥ fechaInicio; días 1–31; nombres no vacíos ni duplicados (NOCASE).

## 10. Respaldo, CSV y seguridad
- **Respaldo** `.lcbak`: cabecera `LCBAK` + versión + iteraciones + sal (16 B) + IV (12 B), seguida de un JSON comprimido (gzip) con metadatos (formato, esquema, versión de la app, fecha) y todas las tablas. Se cifra con **AES-256-GCM**, con la clave derivada de la contraseña mediante PBKDF2-HMAC-SHA256 (210 000 iteraciones, sal aleatoria). La cabecera va como dato autenticado, así que la etiqueta GCM detecta tanto una contraseña incorrecta como cualquier alteración: por eso no hacen falta hashes aparte. Se guarda vía `ACTION_CREATE_DOCUMENT` (SAF) y se restaura vía `ACTION_OPEN_DOCUMENT`.
- **Restaurar**: descifrar → validar formato, esquema y referencias en memoria → vista previa con conteos → confirmación → borrar e insertar todas las tablas en una única transacción. Se conservan los ids originales, así que no hay duplicados, y si algo falla no se cambia nada.
- **CSV**: movimientos (ingresos, compromisos, pagos) UTF-8 con BOM, compatible con Excel; sin xlsx (evita Apache POI, ~10 MB).
- Último respaldo mostrado en Ajustes y recordatorio si > 30 días.
- **SQLCipher**: passphrase aleatoria de 32 bytes, envuelta con clave AES del Android Keystore y guardada cifrada en almacenamiento privado. (Se documenta que Room por sí solo no cifra.)
- **PIN** (4–6 dígitos, hash PBKDF2 + salt en DataStore) + **biometría** opcional (BiometricPrompt, BIOMETRIC_STRONG|DEVICE_CREDENTIAL); bloqueo al volver de segundo plano tras N minutos.

## 11. Actualizaciones por version.json (servidor propio)
- Servidor: la API propia `LControlAI.Api` (`https://apicontrol.alltotalit.com`), endpoints `GET /v1/actualizacion/version.json` y `GET /v1/actualizacion/<archivo>.apk`, que sirven una carpeta del servidor.
- URL en `gradle.properties`/`local.properties` → `BuildConfig.UPDATE_MANIFEST_URL` (solo HTTPS).
- **Formato** (`update/version.json` de ejemplo en el repo):
```json
{
  "versionCode": 3,
  "versionName": "1.2.0",
  "minSupportedVersionCode": 1,
  "apkUrl": "https://apicontrol.alltotalit.com/v1/actualizacion/LControlGasto-1.2.0.apk",
  "apkSha256": "…",
  "apkSizeBytes": 12345678,
  "publishedAt": "2026-12-11",
  "releaseNotes": ["Nuevo módulo de préstamos", "Correcciones"]
}
```
- Flujo: chequeo al abrir (máx. 1 vez/24 h, en background, silencioso si no hay red) + botón "Buscar actualización". Si `versionCode` remoto > `BuildConfig.VERSION_CODE` → diálogo con notas; obligatorio si el actual < `minSupportedVersionCode`.
- Descarga con `HttpURLConnection` (sin OkHttp) a `cacheDir/updates` con progreso → verifica **SHA-256** y que el **certificado de firma del APK** == al de la app instalada (`getPackageArchiveInfo` + `GET_SIGNING_CERTIFICATES`) → instala con `PackageInstaller` session; si falta permiso, abre `ACTION_MANAGE_UNKNOWN_APP_SOURCES`.
- No envía ningún dato del usuario (GET sin parámetros, sin user-id).
- Implementado en `data/update/` (`ClienteActualizacion`, `VerificadorApk`, `InstaladorApk`, `GestorActualizacion`) y la pantalla Más › Actualizaciones. Al volver del ajuste "instalar apps desconocidas" la instalación continúa sola. Sigue redirecciones (Android nunca baja de HTTPS a HTTP). Si el APK no pasa la verificación se borra y no se instala.
- Solo en **debug**: la URL es `http://localhost:8765/version.json` (servidor local vía `adb reverse tcp:8765 tcp:8765`) y `src/debug/res/xml/network_security_config.xml` permite HTTP solo a localhost. Release exige HTTPS siempre.
- `scripts/publicar-version.ps1`: tras `assembleRelease`, calcula SHA-256/tamaño, lee versionCode/Name y genera `version.json` (con `apkUrl` en la API) listo para copiar junto al APK a la carpeta de actualizaciones del servidor.
- **Firma**: keystore de release único (fuera del repo, en `.gitignore`), configurado vía `keystore.properties`. Perderlo = no se puede actualizar; se documenta respaldarlo.

## 12. Notificaciones locales
- `RecordatoriosWorker` (PeriodicWorkRequest 24 h, hora preferida aproximada, sin red requerida): "Mañana vence Internet (RD$2,000)", "Tienes un pago pendiente con Juan", "Tienes 5 compromisos pendientes (RD$x)", vencidos. Anticipación configurable (0–7 días). Canales: Vencimientos, Resumen, Actualizaciones.
- `GeneradorWorker` diario para compromisos/ingresos esperados. WorkManager sobrevive reinicios; sin alarmas exactas (respeta Doze).

## 13. Plan de desarrollo por etapas (cada una compila, con pruebas, y un commit)
0. **Documentación**: `docs/ARQUITECTURA.md` con este análisis (secciones 1–12) + `.gitignore` Android.
1. **Proyecto**: Gradle (version catalog, KSP, Hilt, Compose, M3), tema claro/oscuro, colores semánticos, manifest con reglas de privacidad, BottomBar + NavHost vacío.
2. **Room + SQLCipher**: `LControlDatabase`, keystore wrapper, converters, export de esquema.
3. **Entidades, DAOs, vista saldo** + tests DAO (Robolectric/in-memory).
4. **core/dinero y core/fecha** + tests (centavos, formato RD$, fin de mes, bisiestos).
5. **Categorías y Beneficiarios** (CRUD, semilla por defecto).
6. **Ingresos** (+ recurrentes de ingreso, esperado/recibido).
7. **Gastos/compromisos** (form, lista mensual, "Pagado ahora").
8. **Gastos recurrentes** + `GenerarCompromisosUseCase` + tests de idempotencia y edición sin alterar historia.
9. **Pagos parciales** (registro, historial, estado calculado, regla de sobrepago) + tests.
10. **Préstamos** (cuotas, abono extraordinario, saldo) + tests de no doble conteo.
11. **Dashboard** (`CalcularResumenUseCase`) + tests de balances.
12. **Reportes** (mes/año, dona por categoría, barras 12 meses, por beneficiario; Canvas).
13. **Notificaciones** (workers, canales, ajustes).
14. **Respaldo/restauración cifrado + CSV** + tests de round-trip y validación.
15. **Seguridad** (PIN, biometría, bloqueo) y **Onboarding** (asistente de compromisos de la web).
16. **Actualizador** (version.json, descarga, verificación, instalación) + script de publicación + firma release.

## Verificación
- `JAVA_HOME` = JBR de Android Studio (`C:\Program Files\Android\Android Studio\jbr`); `ANDROID_HOME` = `%LOCALAPPDATA%\Android\Sdk`.
- Por etapa: `./gradlew assembleDebug` y `./gradlew testDebugUnitTest` (dominio puro + DAO con Robolectric).
- Pruebas unitarias obligatorias: Dinero, generador de fechas (31→feb, 29-feb, quincenal, semanal), idempotencia de generación, estado de compromiso, pagos parciales/sobrepago, préstamo (saldo, última cuota, no doble conteo), resumen y balances, round-trip de respaldo, parseo de version.json y comparación de versiones.
- Manual en emulador/teléfono (adb): registrar ingreso/gasto/pago parcial y ver dashboard actualizarse; cerrar/reabrir y confirmar persistencia; modo avión; respaldo → borrar datos → restaurar; actualización con un version.json de prueba (versionCode +1) servido por HTTPS; verificar `adb shell bmgr` sin backup de la BD.

## 14. LControl AI (asistente financiero)
Excepción acotada al "100 % offline": el análisis sigue siendo local; la **redacción** con Claude Haiku (siempre activa desde la 0.5.0, en streaming) usa red, y sin conexión responde el motor local.
- `domain/asistente`: motor determinista (métricas, evaluación 0–100, recomendaciones, respuestas por reglas, verificador de cifras). Sin dependencias de Android.
- `data/asistente`: lectura de solo lectura sobre los DAO existentes (sin cambios en `LControlDatabase`), historial en BD aparte `lcontrol_ai.db` (SQLCipher), cliente HTTP del servicio propio y token de instalación cifrado con Keystore.
- `features/asistente`: chat (Inicio › LControl AI, Más › LControl AI) y ajustes (qué se envía e historial).
- Al servicio solo sale un resumen agregado + top 10 gastos (concepto y categoría). Nunca beneficiarios, teléfonos, observaciones ni la base de datos. La clave de Anthropic vive solo en el servidor.
- Fórmulas, umbrales, limitaciones y contrato del API: [LCONTROL_AI.md](LCONTROL_AI.md).
