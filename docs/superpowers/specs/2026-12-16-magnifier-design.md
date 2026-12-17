# Magnifier — Diseño

Fecha: 2026-12-16

## Intención y porqué

Magnifier es una extensión de Burp Suite para pentesting / bug bounty. El
problema que resuelve: revisar a mano scripts de JS largos y respuestas HTTP
voluminosas para encontrar información sensible es lento y propenso a saltarse
hallazgos. Magnifier automatiza esa extracción: el analista marca peticiones y
la extensión saca, en listados por categoría, toda la información sensible
(URLs, endpoints, API keys, contraseñas, datos sensibles/PII y patrones regex
propios), con el mínimo margen de error (prioriza recall, controlando falsos
positivos con niveles de confianza).

## Objetivos

- Analizar la *request* y la *response* de las peticiones que el analista marque
  desde el menú contextual **Extensions > Magnifier > Analizar**.
- Extraer por categorías: URLs, Endpoints/rutas, API Keys/Tokens,
  Secrets/Contraseñas, PII (datos sensibles), y coincidencias de regex definidas
  por el usuario.
- Panel propio con pestañas por categoría y tabla de hallazgos (valor, categoría,
  confianza, origen request/response, host, método, URL de la petición, nombre
  del patrón, posición).
- Editor de patrones: regex curados de serie (activables/desactivables) + regex
  propios del usuario, con nivel de confianza por patrón.
- Persistencia **dentro del proyecto** de Burp vía Montoya
  `persistence().extensionData()`: los resultados y la configuración se guardan
  con el proyecto y se recargan al abrirlo.
- Exportar resultados a Excel (.xlsx) y a CSV.
- Máxima eficiencia: deduplicación de hallazgos, límites de tamaño configurables,
  análisis en hilo aparte para no bloquear la UI.
- Modo manual por defecto; opción de **escaneo pasivo** de todo el tráfico del
  Proxy (desactivada por defecto).

## No objetivos

- No es un escáner de vulnerabilidades activo (no envía peticiones).
- No modifica tráfico.
- No sustituye a herramientas de explotación; solo extrae/clasifica información.

## Anti-objetivos (qué sería un fracaso aunque "funcione")

- Saltarse secretos reales por ser demasiado conservador (recall bajo).
- Ahogar al analista en falsos positivos sin forma de filtrarlos.
- Bloquear/colgar la UI de Burp al analizar respuestas grandes.
- Perder los resultados al cerrar y reabrir el proyecto.

## Restricciones

- Burp Suite (Community o Professional) con Montoya API. Java 17+.
- La extensión se entrega como un JAR único (fat-JAR) que incluye Apache POI
  (para Excel), ya que Burp carga un solo JAR por extensión.
- El entorno de construcción dispone de JDK 21 y Gradle 8.14.3.
- Red: Maven Central / Google Maven / Gradle plugins están permitidos.

## Enfoques considerados

1. **Jython (Python) sobre la API legacy de Burp.** Cómodo para regex, pero API
   antigua, sin persistencia limpia por proyecto y empaquetar POI para Excel es
   engorroso. Descartado: choca con "guardar junto al proyecto" y con el JAR
   único.
2. **Java + API Extender legacy.** Funciona, pero sin `PersistedObject`; habría
   que inventar la persistencia por proyecto a mano. Descartado por la API
   moderna disponible.
3. **Java + Montoya API (elegido).** API actual y soportada. `persistence()
   .extensionData()` da persistencia por proyecto nativa (resuelve el requisito
   clave), menú contextual (`ContextMenuItemsProvider`), pestaña de UI
   (`userInterface().registerSuiteTab`), y registro HTTP para el modo pasivo
   (`ProxyResponseHandler`). Fat-JAR con el plugin Shadow de Gradle para incluir
   POI. **Decisión del usuario: aceptado.**

## Decisiones de construcción (tomadas)

- Lenguaje/API: **Java + Montoya API** (`net.portswigger.burp.extensions:montoya-api`).
- Build: **Gradle** con el plugin **com.gradleup.shadow** (fat-JAR). Artefacto:
  `magnifier-all.jar`.
- Excel: **Apache POI (ooxml)**, empaquetado en el fat-JAR.
- Persistencia: Montoya `persistence().extensionData()`. Los hallazgos y la
  config se serializan a JSON (serializador propio mínimo, sin dependencias de
  red extra) y se guardan en una clave del `PersistedObject`. Se recargan en
  `initialize()`.
- Concurrencia: el análisis corre en un `ExecutorService`; la UI se actualiza en
  el EDT (`SwingUtilities.invokeLater`).
- Deduplicación: por clave (categoría + valor normalizado + origen). Se cuenta el
  nº de apariciones en vez de duplicar filas.

## Arquitectura / componentes

- `MagnifierExtension` (implementa `BurpExtension`): punto de entrada, registra
  todo, carga/guarda estado.
- **Motor de detección** (`engine/`): `Pattern` (regex compilada + metadatos:
  nombre, categoría, confianza, activo), `PatternRegistry` (patrones de serie +
  de usuario), `Scanner` (recorre texto, aplica patrones, deduplica, emite
  `Finding`s), `Finding` (hallazgo).
- **Patrones de serie** (`patterns/default-patterns.json` embebido): set curado
  por categoría (API keys de proveedores conocidos, tokens JWT, claves privadas,
  URLs, endpoints, correos, etc.) con confianza asignada.
- **Persistencia** (`persist/`): `Store` que serializa/deserializa estado a/desde
  el `PersistedObject` del proyecto.
- **Exportación** (`export/`): `ExcelExporter` (POI) y `CsvExporter`.
- **UI** (`ui/`): `MagnifierTab` (pestaña suite) con sub-pestañas por categoría,
  tabla filtrable, panel de configuración de patrones, botones de export y de
  limpiar; `ContextMenu` (`ContextMenuItemsProvider`) con "Analizar con
  Magnifier"; integración opcional del modo pasivo.

## Categorías de hallazgos (secciones del panel)

- **URLs** — URLs absolutas/relativas.
- **Endpoints** — rutas de API, fetch/XHR, paths en JS.
- **API Keys / Tokens** — claves de proveedores (AWS, Google, Stripe, GitHub,
  Slack, etc.), JWT, Bearer tokens, claves privadas.
- **Secrets / Contraseñas** — asignaciones password=, secret=, credenciales en
  URLs, strings de conexión.
- **PII** — correos, posibles tarjetas/DNI/teléfonos (configurable).
- **Custom (Regex propios)** — lo que el usuario añada.

## Confianza y margen de error

Cada patrón lleva un nivel de confianza (ALTO/MEDIO/BAJO). Para maximizar recall:
se incluyen patrones amplios (BAJO/MEDIO) además de los estrictos (ALTO). El
panel permite filtrar por confianza, de modo que el recall alto no se traduce en
ruido inmanejable: por defecto se muestran todos, y el analista puede subir el
umbral.

## Qué queda a criterio del constructor

- Forma exacta del serializador JSON (mínimo propio o librería ya incluida).
- Detalles de layout Swing de la tabla y los filtros.
- Conjunto concreto inicial de regex de serie (se parte de sets públicos tipo
  SecretFinder/gf/trufflehog, con confianza por patrón).
- Nombres de columnas exactos del Excel.
