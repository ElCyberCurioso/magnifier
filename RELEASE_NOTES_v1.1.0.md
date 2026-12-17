# Magnifier v1.1.0

Esta versión añade tres mejoras de uso sobre la v1.0.0, manteniendo toda la
funcionalidad de extracción de información sensible (URLs, endpoints, API keys,
secretos/contraseñas, PII y patrones propios) en un panel por categorías, con
persistencia en el proyecto de Burp y exportación a Excel/CSV.

## ✨ Novedades en 1.1.0

- **Búsqueda por patrones (glob) + casilla Regex** en la barra de búsqueda:
  - *Glob* (por defecto): `*.ejemplo.com` casa con todo lo que termine en
    `ejemplo.com`, `api.*` con lo que empiece por `api.`, `?` para un carácter.
    Sin comodines, se comporta como "contiene" (insensible a mayúsculas).
  - *Regex*: marca la casilla **Regex** para buscar con expresiones regulares
    completas; una regex inválida se señala y no filtra.
- **Barra de progreso**: al enviar peticiones a analizar (y en modo pasivo) una
  barra indica el trabajo pendiente, de modo que la revisión ya no parece
  "congelada" mientras se procesa.
- **Filtro por scope**: un desplegable **Scope** permite mostrar solo hallazgos
  **dentro del scope**, **fuera del scope** o **todos**, según el scope definido
  en Burp (por host/URL).

## 📦 Instalación

1. Descarga `magnifier-all.jar` desde los *assets* de esta release.
2. En Burp Suite: **Extensions → Installed → Add**.
3. *Extension type*: **Java** → selecciona el JAR descargado → **Next**.
4. Aparecerá la pestaña **Magnifier** y el ítem del menú contextual
   (**Extensions > Magnifier > Analyze with Magnifier**).

> Requisitos: Burp Suite (Community o Professional) con soporte de Montoya API y
> Java 17+ (Burp reciente ya lo incluye).

## 🔐 Verificación de integridad

**SHA-256 de `magnifier-all.jar`:**

```
bd7adcd680a5d11fce2647d7305018514e57467a69c4cafc5467b6e15b1c1ae2
```

```bash
sha256sum magnifier-all.jar   # debe coincidir con el hash de arriba
```

## 🛠️ Compilar desde el código

```bash
./gradlew shadowJar
# -> build/libs/magnifier-all.jar
```

El fat-JAR incluye Apache POI y Gson; la Montoya API no se empaqueta (la aporta
Burp). El binario **no se versiona** en el repositorio: se publica como asset de
esta release. Si recompilas, el hash puede variar por las marcas de tiempo del
empaquetado.
