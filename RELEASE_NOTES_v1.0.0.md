# Magnifier v1.0.0

Extensión de **Burp Suite** (Montoya API) que extrae información sensible de las
peticiones y respuestas que marques —URLs, endpoints, API keys, secretos/
contraseñas, PII y tus propios patrones regex— y la presenta en un panel por
categorías, la guarda dentro del proyecto de Burp y la exporta a Excel/CSV.
Pensada para pentesting y bug bounty: evita revisar a mano scripts de JS largos
y respuestas voluminosas, priorizando el *recall* (no saltarse hallazgos) con un
margen de error controlado mediante niveles de confianza.

## ✨ Funcionalidades

- **Análisis bajo demanda**: marca una o varias peticiones y lánzalas con clic
  derecho → **Extensions > Magnifier > Analyze with Magnifier**.
- **Modo pasivo opcional**: analiza automáticamente todas las respuestas del
  Proxy (desactivado por defecto).
- **17 patrones de serie** + **patrones propios**: AWS/Google/GitHub/Slack/
  Stripe keys, JWT, claves privadas, asignaciones de secreto/contraseña,
  basic-auth en URL, URLs, endpoints, email, IPv4. Cada patrón lleva nivel de
  confianza (ALTO/MEDIO/BAJO).
- **Panel por secciones**: sub-pestañas **All, URL, ENDPOINT, API_KEY, SECRET,
  PII, CUSTOM** con contador por categoría. Columnas: Value, Pattern,
  Confidence, Source (REQUEST/RESPONSE), Host, Method, URL, Count.
- **Filtros**: umbral de confianza y búsqueda en valor/URL/host/patrón.
- **Editor de patrones**: activa/desactiva reglas de serie y añade las tuyas
  (nombre, categoría, confianza, regex), con validación de la regex antes de
  guardarla.
- **Persistencia en el proyecto** vía `persistence().extensionData()`: patrones,
  hallazgos y configuración se guardan con el proyecto y se recargan al abrirlo.
- **Exportación** a **Excel** (.xlsx, hoja resumen + una por categoría) y **CSV**.
- **Eficiencia y robustez**: deduplicación con conteo, límite de tamaño de
  entrada y guardián de tiempo por patrón (evita cuelgues con JS enormes o regex
  con backtracking catastrófico); el análisis corre en segundo plano.

## 📦 Instalación

1. Descarga `magnifier-all.jar` desde los *assets* de esta release.
2. En Burp Suite: **Extensions → Installed → Add**.
3. *Extension type*: **Java** → selecciona el JAR descargado → **Next**.
4. Aparecerá la pestaña **Magnifier** y el ítem del menú contextual.

> Requisitos: Burp Suite (Community o Professional) con soporte de Montoya API y
> Java 17+ (Burp reciente ya lo incluye).

## 🚀 Uso rápido

1. En Proxy → HTTP history (o Target/Repeater…), selecciona peticiones → clic
   derecho → **Analyze with Magnifier**.
2. Abre la pestaña **Magnifier → Findings** y revisa los hallazgos por categoría.
3. Ajusta **Min confidence** y **Search** para filtrar.
4. **Export Excel** / **Export CSV** para volcar los resultados.
5. En **Patterns** añade tus regex o activa/desactiva las de serie.

> Nota: para conservar resultados entre sesiones, usa un proyecto de Burp
> guardado en disco (en un proyecto *temporary* Burp no persiste).

## 🔐 Verificación de integridad

**SHA-256 de `magnifier-all.jar`:**

```
a6ebfdc2291dce68e431e7f9f5f7ef683ae0e13f7c1a64880ec27bb1a3685052
```

```bash
sha256sum magnifier-all.jar   # debe coincidir con el hash de arriba
```

## 🛠️ Compilar desde el código

```bash
./gradlew shadowJar
# -> build/libs/magnifier-all.jar
```

El build usa Gradle (wrapper incluido) y compila con `--release 17`. El fat-JAR
incluye Apache POI y Gson; la Montoya API no se empaqueta (la aporta Burp). Si
recompilas, el hash puede variar por las marcas de tiempo del empaquetado.

## ⚠️ Limitaciones conocidas

- En **modo pasivo** se guarda estado y se refresca la UI en cada respuesta del
  Proxy; con mucho tráfico puede notarse (pendiente agrupar/debounce).
- La detección de contenido binario muestrea solo el inicio del mensaje: una
  respuesta con cabecera de texto y cuerpo binario podría escanearse igualmente
  (sin fallo, posible ruido).
- El guardado de estado se ejecuta en el hilo de UI al cambiar
  configuración/patrones; con muchísimos hallazgos podría bloquear brevemente la
  interfaz.
