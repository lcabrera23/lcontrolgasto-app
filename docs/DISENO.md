# LControl – Sistema de diseño

Identidad fintech: **azul marino `#0B1F3A`** + **verde financiero `#16C76B`**. Todo se centraliza en
`app/src/main/java/com/lcontrol/finanzas/presentation/theme/`; ningún componente usa HEX directos.

| Archivo | Contenido |
|---|---|
| `Paleta.kt` | Único lugar con valores HEX (identidad, estados, tema claro/oscuro). |
| `ColoresFinancieros.kt` | Colores semánticos `base` / `contenido` / `contenedor` por estado (ingreso, gasto, pagado, pendiente, parcial, vencido, préstamo, información). Acceso: `LControlTheme.colores`. |
| `Theme.kt` | `ColorScheme` claro y oscuro de Material 3, formas (10–12 dp controles, 16 dp tarjetas), `LControlTheme(modoTema)`. |
| `Tipografia.kt` | Roboto/M3: títulos SemiBold, subtítulos Medium, texto Regular; `EstilosImporte` (destacado/tarjeta/lista, dígitos tabulares). |
| `Espaciado.kt` | Escala de 4 dp. |

## Reglas
- **Base** (tono oficial) para iconos, gráficos e indicadores. **Contenido** para texto: en claro usa una variante más oscura cuando el tono oficial no alcanza contraste AA sobre blanco (p. ej. `#16A34A` → `#15803D`); en oscuro usa variantes claras del mismo tono.
- Botón principal: fondo verde con texto azul marino (el blanco sobre `#16C76B` no alcanza AA).
- Modo oscuro sin negro absoluto: fondo `#081426`, superficie `#12243B`, elevada `#1A2E49`.
- Tema: “Según el sistema” (por defecto), “Claro” u “Oscuro” en Más › Apariencia; atajo luna/sol en Inicio. Se guarda en DataStore.
- Iconografía: solo `Icons.Rounded` (o `Icons.AutoMirrored.Rounded`).

## Componentes (`presentation/components/`)
`TarjetaLControl`, `TarjetaIndicador`, `TarjetaBalance`, `IconoCircular`, `ChipEstado`, `EtiquetaColor`, `SelectorMes`,
`EncabezadoSeccion`, `FilaMovimiento`, `BarraProgreso`, `EstadoVacio`, `LogoLControl`, `BotonPrincipal`, `BotonSecundario`,
`CampoTexto`, `CampoMonto`, `DialogoConfirmacion`, `BarraSuperior`. Las pantallas nuevas deben construirse con ellos.

## Navegación inferior
Inicio · Movimientos · Préstamos · Reportes · Más (ajustada a los mockups de identidad; el registro rápido “+” irá como FAB en las pantallas de listas).
