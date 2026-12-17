# Magnifier Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Burp Suite (Montoya API) extension named "Magnifier" that extracts
sensitive info (URLs, endpoints, API keys, secrets/passwords, PII, user regex)
from the requests/responses the analyst marks, shows them in a per-category
panel, persists them inside the Burp project, and exports to Excel/CSV.

**Architecture:** A Montoya-free core (`engine`, `export`, JSON state) that is
unit-tested with JUnit, plus a thin Burp-facing layer (`persist.Store`, `ui`,
context menu, passive handler) wired together in `MagnifierExtension`. Analysis
runs on a background executor; the Swing table updates on the EDT. State
(patterns + findings) serializes to JSON (Gson) and is stored in the project via
`persistence().extensionData().setString(...)`.

**Tech Stack:** Java 21, Gradle 8.14 + `com.gradleup.shadow` (fat-JAR),
Montoya API (`compileOnly`), Gson, Apache POI (`poi-ooxml`), JUnit 5, Mockito.

**Spec:** `docs/superpowers/specs/2026-12-16-magnifier-design.md`

## Global Constraints

- Extension name shown in Burp: exactly `Magnifier`.
- Montoya API is `compileOnly` — never bundle it in the JAR.
- Single deliverable JAR: `build/libs/magnifier-all.jar` (fat-JAR via shadow).
- Core packages (`com.magnifier.engine`, `com.magnifier.export`,
  `com.magnifier.persist.StateJson`) must not import `burp.api.montoya.*`.
- Categories (fixed order, these are the panel sections): `URL`, `ENDPOINT`,
  `API_KEY`, `SECRET`, `PII`, `CUSTOM`.
- Confidence levels: `HIGH`, `MEDIUM`, `LOW`.
- Recall first: keep broad (LOW/MEDIUM) patterns alongside strict (HIGH) ones;
  the UI filters by confidence so breadth does not mean noise.

## Review Focus

- **Large responses (big JS/HTML):** scanning must not hang or OOM — Scanner
  enforces a configurable max input size and truncates beyond it. → Task 3.
- **Binary / non-text bodies (images, gzip):** must be skipped, not crash. →
  Task 3.
- **Invalid or catastrophic user regex:** adding a bad regex must be rejected
  with a clear error, never crash the extension; per-scan time guard. → Tasks 3, 5.
- **Fresh project / corrupted or absent persisted JSON:** load returns an empty
  but valid state, never throws. → Task 6.
- **Duplicate findings across many marked requests:** deduplicated by
  (category,value,source), with an occurrence count, not repeated rows. → Task 3.

---

### Task 1: Gradle project + fat-JAR build + extension entry point

**Files:**
- Create: `settings.gradle`, `build.gradle`, `.gitignore`
- Create: `gradle/wrapper/gradle-wrapper.properties` (via `gradle wrapper`)
- Create: `src/main/java/com/magnifier/MagnifierExtension.java`

**Interfaces:**
- Produces: `com.magnifier.MagnifierExtension implements burp.api.montoya.BurpExtension`
  with `void initialize(MontoyaApi api)`.

- [ ] **Step 1:** Create `settings.gradle` (`rootProject.name = 'magnifier'`),
  `build.gradle` with plugins `java` + `com.gradleup.shadow`, repos
  `mavenCentral()` and `google()`, deps: `compileOnly montoya-api`,
  `implementation gson`, `implementation poi-ooxml`, `testImplementation`
  junit-jupiter + mockito-core; set `shadowJar { archiveFileName = 'magnifier-all.jar' }`
  and `test { useJUnitPlatform() }`. `.gitignore` for `.gradle/`, `build/`.
- [ ] **Step 2:** Run `gradle wrapper --gradle-version 8.14.3` to generate the wrapper.
- [ ] **Step 3:** Implement `MagnifierExtension.initialize` to call
  `api.extension().setName("Magnifier")` and log "Magnifier loaded".
- [ ] **Step 4:** Run `./gradlew shadowJar`. Expected: BUILD SUCCESSFUL and
  `build/libs/magnifier-all.jar` exists and does NOT contain `burp/api/montoya`
  classes (`unzip -l` check).
- [ ] **Step 5:** Commit.

### Task 2: Domain model (Category, Confidence, DetectionPattern, Finding)

**Files:**
- Create: `src/main/java/com/magnifier/engine/{Category,Confidence,DetectionPattern,Finding}.java`
- Test: `src/test/java/com/magnifier/engine/FindingTest.java`

**Interfaces:**
- Produces:
  - `enum Category { URL, ENDPOINT, API_KEY, SECRET, PII, CUSTOM }`
  - `enum Confidence { HIGH, MEDIUM, LOW }`
  - `DetectionPattern(String name, Category category, String regex, Confidence confidence, boolean enabled, boolean builtIn)` with getters and a lazily-compiled `java.util.regex.Pattern pattern()`.
  - `Finding(Category category, String value, String patternName, Confidence confidence, Source source, String host, String method, String url)` where `enum Source { REQUEST, RESPONSE }`; plus a mutable `int count` (default 1) and `String dedupKey()` returning `category + "|" + value + "|" + source`.

- [ ] **Step 1:** Write `FindingTest`: two Findings with same category/value/source
  have equal `dedupKey()`; different value → different key.
- [ ] **Step 2:** Run tests, expect FAIL (classes missing).
- [ ] **Step 3:** Implement the enums and the two classes with the signatures above.
- [ ] **Step 4:** Run tests, expect PASS.
- [ ] **Step 5:** Commit.

### Task 3: Scanner + PatternRegistry

**Files:**
- Create: `src/main/java/com/magnifier/engine/{PatternRegistry,Scanner}.java`
- Test: `src/test/java/com/magnifier/engine/{PatternRegistryTest,ScannerTest}.java`

**Interfaces:**
- Consumes: Task 2 types.
- Produces:
  - `PatternRegistry`: `void add(DetectionPattern)`, `void remove(String name)`,
    `void setEnabled(String name, boolean)`, `List<DetectionPattern> all()`,
    `List<DetectionPattern> enabled()`, and static `Optional<String> validateRegex(String)`
    returning an error message if the regex does not compile.
  - `Scanner(PatternRegistry registry, int maxInputChars)` with
    `List<Finding> scan(String text, Finding.Source source, String host, String method, String url)`.
    Returns deduplicated findings (by `dedupKey()`, incrementing `count`), skips
    disabled patterns, truncates input beyond `maxInputChars`, and returns empty
    list for null/empty/non-text input.

- [ ] **Step 1:** Write `PatternRegistryTest`: add/remove/enable round-trips;
  `validateRegex("(")` returns a non-empty error; `validateRegex("\\d+")` returns empty.
- [ ] **Step 2:** Write `ScannerTest`: (a) a text with an email + an `https://` URL
  yields findings in PII and URL; (b) the same value twice yields one finding with
  `count==2`; (c) a disabled pattern produces no finding; (d) input longer than
  `maxInputChars` still returns within the limit (no exception) — build a 5MB string;
  (e) a string of non-printable bytes returns empty.
- [ ] **Step 3:** Run tests, expect FAIL.
- [ ] **Step 4:** Implement `PatternRegistry` and `Scanner`. For "non-text":
  treat as non-text when the ratio of printable chars is below a threshold.
- [ ] **Step 5:** Run tests, expect PASS.
- [ ] **Step 6:** Commit.

### Task 4: Default curated patterns (resource + loader)

**Files:**
- Create: `src/main/resources/default-patterns.json`
- Create: `src/main/java/com/magnifier/engine/DefaultPatterns.java`
- Test: `src/test/java/com/magnifier/engine/DefaultPatternsTest.java`

**Interfaces:**
- Consumes: Task 2 types, Gson.
- Produces: `DefaultPatterns.load()` → `List<DetectionPattern>` read from the
  bundled JSON (array of `{name, category, regex, confidence, enabled}`, builtIn=true).

**Curated set (minimum):** AWS access key `AKIA[0-9A-Z]{16}`; AWS secret
(contextual); Google API key `AIza[0-9A-Za-z\-_]{35}`; GitHub token
` gh[pousr]_[0-9A-Za-z]{36}`; Slack `xox[baprs]-...`; Stripe `sk_live_[0-9a-zA-Z]{24}`;
JWT `eyJ[A-Za-z0-9_-]+\.eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+`; private key header
`-----BEGIN (RSA |EC |DSA |OPENSSH )?PRIVATE KEY-----`; generic
`(?i)(api[_-]?key|secret|token|passwd|password)\s*[:=]\s*['"][^'"]{6,}['"]`;
bearer `(?i)bearer\s+[a-z0-9._\-]+`; URL `https?://[^\s"'<>]+`; endpoint
`["'\(]\/[a-zA-Z0-9_\-./]{2,}["'\)]` and `(?i)(fetch|axios|XMLHttpRequest|\.open)\s*\(`;
email `[a-zA-Z0-9._%+\-]+@[a-zA-Z0-9.\-]+\.[a-zA-Z]{2,}`. Assign confidence:
provider-specific = HIGH, generic assignment/URL/endpoint/email = MEDIUM/LOW.

- [ ] **Step 1:** Write `DefaultPatternsTest`: `load()` returns ≥ 12 patterns;
  every pattern's regex compiles; at least one pattern per Category except CUSTOM;
  a `Scanner` built from these patterns matches sample strings (an AWS key, a JWT,
  a Google key, a private-key header) — this pins recall for the headline secret types.
- [ ] **Step 2:** Run test, expect FAIL.
- [ ] **Step 3:** Create the JSON and implement the loader.
- [ ] **Step 4:** Run test, expect PASS.
- [ ] **Step 5:** Commit.

### Task 5: State model + JSON serialization

**Files:**
- Create: `src/main/java/com/magnifier/persist/{MagnifierState,StateJson}.java`
- Create: `src/main/java/com/magnifier/engine/ScanConfig.java` (maxInputChars, passiveEnabled, minConfidence)
- Test: `src/test/java/com/magnifier/persist/StateJsonTest.java`

**Interfaces:**
- Consumes: Task 2 types.
- Produces:
  - `MagnifierState` holding `List<DetectionPattern> patterns`, `List<Finding> findings`, `ScanConfig config`.
  - `StateJson.toJson(MagnifierState)` → String; `StateJson.fromJson(String)` →
    `MagnifierState` that returns a valid empty-but-initialized state for null,
    empty, or malformed JSON (merges in any missing built-in patterns on load).

- [ ] **Step 1:** Write `StateJsonTest`: round-trip a state with 1 pattern + 2
  findings → equal after `fromJson(toJson(..))`; `fromJson(null)` and
  `fromJson("{bad")` return a non-null state whose patterns include the built-ins.
- [ ] **Step 2:** Run test, expect FAIL.
- [ ] **Step 3:** Implement with Gson (register nothing exotic; enums as names).
- [ ] **Step 4:** Run test, expect PASS.
- [ ] **Step 5:** Commit.

### Task 6: Store (Montoya persistence bridge)

**Files:**
- Create: `src/main/java/com/magnifier/persist/Store.java`
- Test: `src/test/java/com/magnifier/persist/StoreTest.java`

**Interfaces:**
- Consumes: `StateJson`, `burp.api.montoya.persistence.PersistedObject`.
- Produces: `Store.save(PersistedObject po, MagnifierState)` → `po.setString("magnifier.state", json)`;
  `Store.load(PersistedObject po)` → `StateJson.fromJson(po.getString("magnifier.state"))`.

- [ ] **Step 1:** Write `StoreTest` with a Mockito mock of `PersistedObject`:
  `save` calls `setString("magnifier.state", <json>)`; `load` returns the state
  parsed from the stubbed `getString`; `getString` returning null → non-null empty state.
- [ ] **Step 2:** Run test, expect FAIL.
- [ ] **Step 3:** Implement `Store`.
- [ ] **Step 4:** Run test, expect PASS.
- [ ] **Step 5:** Commit.

### Task 7: CSV exporter

**Files:**
- Create: `src/main/java/com/magnifier/export/CsvExporter.java`
- Test: `src/test/java/com/magnifier/export/CsvExporterTest.java`

**Interfaces:**
- Consumes: `Finding`.
- Produces: `CsvExporter.export(List<Finding>, java.io.Writer)` writing a header
  row (Category,Value,Pattern,Confidence,Source,Host,Method,URL,Count) then one
  row per finding, RFC-4180 quoting (quotes doubled, fields with comma/quote/newline quoted).

- [ ] **Step 1:** Write `CsvExporterTest`: a finding whose value contains a comma
  and a quote is correctly quoted; header present; row count matches.
- [ ] **Step 2:** Run test, expect FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run test, expect PASS.
- [ ] **Step 5:** Commit.

### Task 8: Excel exporter (Apache POI)

**Files:**
- Create: `src/main/java/com/magnifier/export/ExcelExporter.java`
- Test: `src/test/java/com/magnifier/export/ExcelExporterTest.java`

**Interfaces:**
- Consumes: `Finding`, `Category`, POI.
- Produces: `ExcelExporter.export(List<Finding>, java.io.File)` writing an .xlsx
  with one summary sheet ("All", same columns as CSV) plus one sheet per Category
  that has findings; a bold header row.

- [ ] **Step 1:** Write `ExcelExporterTest`: export two findings (one URL, one
  API_KEY) to a temp file; reopen with `WorkbookFactory`; assert the "All" sheet
  has header + 2 data rows and that "URL" and "API_KEY" sheets exist.
- [ ] **Step 2:** Run test, expect FAIL.
- [ ] **Step 3:** Implement with `XSSFWorkbook`.
- [ ] **Step 4:** Run test, expect PASS.
- [ ] **Step 5:** Commit.

### Task 9: UI — FindingsTableModel + MagnifierTab

**Files:**
- Create: `src/main/java/com/magnifier/ui/{FindingsTableModel,MagnifierTab}.java`
- Test: `src/test/java/com/magnifier/ui/FindingsTableModelTest.java`

**Interfaces:**
- Consumes: `Finding`, `Category`, `Confidence`, `PatternRegistry`, exporters.
- Produces:
  - `FindingsTableModel extends AbstractTableModel`: `void setRows(List<Finding>)`,
    `Finding at(int row)`, fixed columns (Value, Pattern, Confidence, Source, Host, Method, URL, Count).
  - `MagnifierTab`: builds a `JComponent component()` with a `JTabbedPane` (one tab
    per Category + "All"), a confidence filter combo, a text search box, an
    "Export Excel"/"Export CSV"/"Clear" button row, and a patterns panel
    (add/remove/enable user regex, with inline `validateRegex` error display).
    Exposes `void showFindings(List<Finding>)` and callbacks set by the extension
    (`Runnable onClear`, `Consumer<File> onExportExcel`, etc.) and `PatternRegistry` access.

- [ ] **Step 1:** Write `FindingsTableModelTest`: `setRows` with 3 findings →
  `getRowCount()==3`; `getValueAt(0, confidenceCol)` equals the finding's confidence;
  `at(1)` returns the second finding.
- [ ] **Step 2:** Run test, expect FAIL.
- [ ] **Step 3:** Implement `FindingsTableModel`, then `MagnifierTab` (Swing; no
  Montoya imports). Filtering by category/confidence/search derives the per-tab rows.
- [ ] **Step 4:** Run test, expect PASS; run `./gradlew compileJava` to confirm the tab compiles.
- [ ] **Step 5:** Commit.

### Task 10: Wiring — context menu, background analysis, passive mode, persistence

**Files:**
- Create: `src/main/java/com/magnifier/ui/MagnifierContextMenu.java`
- Modify: `src/main/java/com/magnifier/MagnifierExtension.java`
- Test: `src/test/java/com/magnifier/MagnifierServiceTest.java`

**Interfaces:**
- Consumes: everything above; Montoya `MontoyaApi`, `ContextMenuItemsProvider`,
  `ContextMenuEvent`, `HttpRequestResponse`, `ProxyResponseHandler`/`HttpHandler`.
- Produces:
  - A Montoya-free `AnalysisService` with
    `List<Finding> analyze(String reqText, String respText, String host, String method, String url)`
    that scans request then response, merges into the shared findings list (dedup),
    and returns the new/updated findings. (Unit-testable.)
  - `MagnifierContextMenu implements ContextMenuItemsProvider`: adds a
    "Analyze with Magnifier" item that, for each selected `HttpRequestResponse`,
    submits `analyze(...)` to a background `ExecutorService` and updates the tab on the EDT.
  - `MagnifierExtension.initialize`: load state via `Store`, build registry
    (built-ins + persisted user patterns), register tab + context menu, register a
    passive `ProxyResponseHandler` gated by `config.passiveEnabled`, and register an
    unload handler + save-on-change that calls `Store.save`.

- [ ] **Step 1:** Write `MagnifierServiceTest` (pure, no Montoya): `analyze` on a
  request containing `?token=AKIA....` and a response containing a JWT yields
  findings tagged REQUEST and RESPONSE respectively; calling `analyze` twice on the
  same content keeps counts deduplicated.
- [ ] **Step 2:** Run test, expect FAIL.
- [ ] **Step 3:** Implement `AnalysisService`, then `MagnifierContextMenu`, then
  wire `MagnifierExtension` (use `httpRequestResponse.request().toString()` and
  `.response().toString()`; host/method/url from the request; passive handler
  calls the same `AnalysisService`). Save state after each analysis and on
  `extension().registerUnloadingHandler`.
- [ ] **Step 4:** Run `MagnifierServiceTest` (PASS) and `./gradlew shadowJar`
  (BUILD SUCCESSFUL, `magnifier-all.jar` produced).
- [ ] **Step 5:** Commit.

---

## Final verification (after Task 10)

- `./gradlew clean test shadowJar` is green.
- `build/libs/magnifier-all.jar` exists and excludes `burp/api/montoya/*` but
  includes `org/apache/poi/*` and `com/google/gson/*`.
- Provide a short README with load instructions (Extender → Add → Java → select
  the JAR) and usage (right-click a request → Analyze with Magnifier → Magnifier tab).
