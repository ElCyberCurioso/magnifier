# Magnifier — Búsqueda por patrones, progreso y filtro de scope (diseño)

Fecha: 2026-12-17
Extiende: `docs/superpowers/specs/2026-12-16-magnifier-design.md`

## Intención y porqué

Tres mejoras de flujo para triaje rápido en el panel de Magnifier:

1. **Búsqueda por patrones** en la barra de búsqueda (hoy solo "contiene"
   literal), para acotar por dominio/host con comodines (`*.ejemplo.com`) o con
   expresiones regulares.
2. **Indicador de progreso** tras lanzar peticiones a analizar: hoy el análisis
   corre en segundo plano sin que nada indique que está trabajando.
3. **Filtro por scope de Burp**: ver solo hallazgos **dentro** del scope, solo
   **fuera**, o **todos**.

## Objetivos

- Barra de búsqueda con **dos modos**: *glob* (por defecto) y *regex* (casilla
  "Regex" junto a la barra).
  - Glob: `*` = cualquier secuencia, `?` = un carácter. Si la consulta **lleva**
    `*`/`?`, se interpreta como patrón anclado a todo el campo (`*.ejemplo.com`
    → termina en `.ejemplo.com`; `ejemplo*` → empieza por; `*api*` → contiene).
    Si **no lleva** comodines, se comporta como "contiene" (como ahora).
  - Regex: la consulta se compila como expresión regular y se busca parcialmente
    (`find`), de modo que `^ejemplo\.com` ancla al inicio y `ejemplo\.com`
    coincide en cualquier posición. Regex inválida → no rompe: no coincide nada
    y la barra avisa visualmente (fondo rojizo).
  - En ambos modos, sin distinción de mayúsculas, y una fila coincide si el
    patrón casa con **alguno** de: Value, URL, Host, Pattern.
- **Barra de progreso** indeterminada + etiqueta "Analizando N…" visible mientras
  haya peticiones en cola/en curso; se oculta al terminar. Cuenta correcta con
  análisis manual y pasivo concurrentes.
- **Combo de scope** "Scope: Todos / En scope / Fuera de scope" que filtra por el
  scope real de Burp (`api.scope().isInScope(url)`), combinándose con el filtro
  de confianza y la búsqueda.

## No objetivos

- No editar el scope de Burp (solo leerlo).
- No persistir el texto de búsqueda, el modo Regex ni el modo de scope entre
  sesiones: son filtros de vista transitorios (el umbral de confianza sí sigue
  persistiendo como hasta ahora).
- No cambiar el motor de detección ni el formato de exportación.

## Anti-objetivos

- Que una regex inválida lance excepción o vacíe el panel sin explicación.
- Que la barra de progreso se quede "pegada" sin volver a ocultarse.
- Que el filtro de scope oculte todo por un desajuste URL/host.

## Restricciones

- El panel (`com.magnifier.ui.*`) sigue sin depender de tipos de Burp: el scope
  entra como `java.util.function.Predicate<String>` inyectado por la extensión;
  el progreso se alimenta con un contador que mantiene la extensión.
- Mantener la separación núcleo (testeable con JUnit) / Swing (verificado por
  compilación), como en el diseño original.

## Enfoques considerados (sintaxis de búsqueda)

1. **Solo regex.** Potente pero el `.` de los dominios obliga a escapar y
   `*.ejemplo.com` no significa lo intuitivo. Descartado como único modo.
2. **Solo comodines glob.** Intuitivo para dominios/paths, pero pierde potencia
   (clases, anclas, alternancia). Insuficiente por sí solo.
3. **Autodetección glob-vs-regex.** Ambiguo con dominios (el `.` es literal en
   glob y metacarácter en regex); frágil. Descartado.
4. **Glob por defecto + casilla "Regex" (elegido).** Cubre ambos ejemplos del
   usuario de forma predecible y explícita. **Decisión del usuario: aceptado.**

## Decisiones de construcción (tomadas)

- **`SearchMatcher`** (nuevo, en `engine/`, sin Swing ni Burp): compila una
  consulta a un predicado reutilizable.
  - API: `static SearchMatcher compile(String query, boolean regexMode)`;
    `boolean isValid()`; `boolean matches(String field)`.
  - Consulta vacía/espacios → `isValid()==true` y `matches(x)==true` para todo.
  - Glob con comodines → regex anclada `^…$` traduciendo `*`→`.*`, `?`→`.` y
    escapando el resto; sin comodines → "contiene" (substring). Siempre
    case-insensitive.
  - Regex → `Pattern.compile(CASE_INSENSITIVE)`; si falla, `isValid()==false` y
    `matches` siempre `false`.
- **`FindingFilter`** (nuevo, en `engine/`): filtrado puro y testeable.
  - `enum ScopeMode { ALL, IN_SCOPE, OUT_OF_SCOPE }`.
  - `static boolean matchesScope(Finding f, ScopeMode mode, Predicate<String> inScope)`:
    para `ALL` → true; usa `f.getUrl()` y, si está en blanco, `f.getHost()`
    (probando `isInScope` sobre `https://host/`); `IN_SCOPE` → dentro,
    `OUT_OF_SCOPE` → fuera.
  - `static boolean matchesSearch(Finding f, SearchMatcher m)`: true si `m` casa
    con value/url/host/pattern.
- **`MagnifierTab`**: la barra de herramientas añade la casilla **Regex**, el
  combo **Scope** y una **`JProgressBar`** indeterminada con etiqueta.
  `applyFilters()` compone confianza + búsqueda (`SearchMatcher` +
  `FindingFilter.matchesSearch`) + scope (`FindingFilter.matchesScope`). Nuevas
  entradas:
  - `void setScopeChecker(Predicate<String> inScope)` (inyectada por la extensión;
    por defecto, todo en scope si no se fija).
  - `void setPending(int pending)` (EDT-safe): `>0` muestra barra + "Analizando
    N…"; `0` la oculta.
- **`MagnifierExtension`**: mantiene un `AtomicInteger pending`. Al encolar
  análisis manual suma `selected.size()`; el pasivo suma 1 por respuesta; cada
  ítem procesado decrementa y llama `tab.setPending(pending)`. Inyecta
  `tab.setScopeChecker(api.scope()::isInScope)`.

## Qué queda a criterio del constructor

- Detalle visual exacto de la `JProgressBar`/etiqueta y del aviso de regex
  inválida (p. ej. color del fondo de la barra de búsqueda).
- Orden exacto de los controles en la barra de herramientas.
- Si el decremento de progreso se hace por ítem dentro del bucle de análisis o
  con un `try/finally` por tarea (ambos válidos; usar el que deje el contador
  siempre consistente).
