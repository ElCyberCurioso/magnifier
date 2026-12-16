# Magnifier

Extensión de Burp Suite (Montoya API) para extraer información sensible de las
peticiones y respuestas que marques: URLs, endpoints, API keys, secretos/
contraseñas, PII y los patrones regex que definas. Los resultados se muestran en
un panel por categorías, se guardan **dentro del proyecto** de Burp (se recargan
al reabrirlo) y se exportan a Excel o CSV.

## Construir

```bash
./gradlew shadowJar
```

El artefacto queda en `build/libs/magnifier-all.jar` (fat-JAR con Apache POI y
Gson incluidos; la Montoya API no se empaqueta porque la aporta Burp).

Requisitos: JDK 17+ para ejecutar en Burp; el build usa el toolchain que tengas
(probado con JDK 21) compilando con `--release 17`.

## Binario precompilado

En el repositorio se incluye el JAR ya compilado en
[`dist/magnifier-all.jar`](dist/magnifier-all.jar).

- **SHA-256:** `a6ebfdc2291dce68e431e7f9f5f7ef683ae0e13f7c1a64880ec27bb1a3685052`

Verifica la integridad antes de cargarlo:

```bash
sha256sum dist/magnifier-all.jar
# debe coincidir con el hash de arriba
```

Si recompilas desde el código, el hash puede variar (el empaquetado incluye
marcas de tiempo); el hash anterior corresponde al binario versionado en `dist/`.

## Cargar en Burp

1. Burp Suite → pestaña **Extensions** → **Installed** → **Add**.
2. Extension type: **Java**.
3. Selecciona `build/libs/magnifier-all.jar` → **Next**.
4. Aparecerá la pestaña **Magnifier** y la extensión registrará el menú contextual.

## Uso

1. En cualquier sitio donde haya peticiones (Proxy → HTTP history, Target,
   Repeater…), selecciona una o varias, clic derecho → **Extensions > Magnifier
   > Analyze with Magnifier** (o directamente **Analyze with Magnifier** en el
   menú contextual).
2. Abre la pestaña **Magnifier**:
   - **Findings**: sub-pestañas por categoría (All, URL, ENDPOINT, API_KEY,
     SECRET, PII, CUSTOM) con el nº de hallazgos en cada título. Columnas:
     Value, Pattern, Confidence, Source (REQUEST/RESPONSE), Host, Method, URL,
     Count.
   - Filtros: **Min confidence** (LOW muestra todo; MEDIUM/HIGH suben el umbral)
     y **Search** (busca en valor/URL/host/patrón).
   - **Export Excel** / **Export CSV** vuelcan los hallazgos actuales.
   - **Clear** borra todos los hallazgos del proyecto.
   - **Passive scan**: si lo activas, Magnifier analiza automáticamente todas las
     respuestas del Proxy (desactivado por defecto).
   - **Patterns**: activa/desactiva patrones de serie y **añade los tuyos**
     (nombre, categoría, confianza, regex). La regex se valida antes de
     guardarse; una regex inválida se rechaza con el error.

## Persistencia

Todo (patrones, hallazgos y configuración) se guarda en el proyecto de Burp vía
`persistence().extensionData()`. Al reabrir el proyecto se recarga solo. Nota:
en un proyecto **temporary** (sin archivo), Burp no persiste entre sesiones; usa
un proyecto guardado en disco para conservar los resultados.

## Precisión / recall

El set de patrones de serie combina reglas estrictas (confianza ALTA, p.ej. AWS
Access Key, Google API Key, JWT, claves privadas) con reglas amplias
(MEDIA/BAJA, p.ej. URLs, endpoints, asignaciones genéricas de secreto). Para no
saltarse hallazgos se prioriza el recall; el ruido se controla con el filtro de
confianza del panel en vez de descartando patrones. El escaneo acota el tamaño
de entrada y tiene un guardián de tiempo por patrón para evitar cuelgues con JS
enormes o regex con backtracking catastrófico.
