# Magnifier Search / Progress / Scope Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add glob+regex pattern search, an analysis progress indicator, and an in-scope/out-of-scope filter to the Magnifier panel.

**Architecture:** Two new Montoya-free, unit-tested core classes — `SearchMatcher` (query → predicate) and `FindingFilter` (pure search/scope filtering) — consumed by `MagnifierTab`'s `applyFilters()`. The tab gains a Regex checkbox, a Scope combo, and an indeterminate `JProgressBar`; the extension injects a scope predicate and drives a pending-work counter.

**Tech Stack:** Java 17, Swing, JUnit 5 (existing). No new dependencies.

**Spec:** `docs/superpowers/specs/2026-12-17-magnifier-search-progress-scope-design.md`

## Global Constraints

- Core packages (`com.magnifier.engine.*`) must not import `burp.api.montoya.*` or `javax.swing.*`.
- Scope reaches the panel only as `java.util.function.Predicate<String>`; progress only as an `int`.
- Search is case-insensitive; a row matches if the query matches any of value/URL/host/pattern.
- Confidence threshold still persists (ScanConfig); search text, Regex mode, and Scope mode are transient view state (not persisted).
- No change to the detection engine or export formats.

## Review Focus

- **Invalid regex in Regex mode:** must not throw or empty the panel silently — `SearchMatcher.isValid()==false`, matches nothing, UI tints the search box. → Task 1 (logic), Task 4 (UI cue).
- **Glob metacharacters that are also regex metacharacters** (`.`, `+`, `(` in `*.ejemplo.com`): the `.` must be literal, only `*`/`?` are wildcards. → Task 1.
- **Empty / whitespace query:** matches everything (no accidental "match nothing"). → Task 1.
- **Finding with blank URL** (request-sourced hits): scope filter falls back to host, does not crash or wrongly exclude. → Task 2.
- **Progress counter under concurrent manual + passive analysis:** never goes negative, always returns to 0 (bar hides). → Task 3 (counter test), Task 5 (wiring).

---

### Task 1: SearchMatcher (glob + regex query matching)

**Files:**
- Create: `src/main/java/com/magnifier/engine/SearchMatcher.java`
- Test: `src/test/java/com/magnifier/engine/SearchMatcherTest.java`

**Interfaces:**
- Produces: `SearchMatcher.compile(String query, boolean regexMode) -> SearchMatcher`;
  instance methods `boolean isValid()`, `boolean matches(String field)`.

Semantics: empty/blank query → valid, matches everything. `regexMode==false`:
if query contains `*` or `?`, build an anchored, case-insensitive regex (translate
`*`→`.*`, `?`→`.`, `Pattern.quote` the literal runs between wildcards, wrap `^…$`);
otherwise substring contains, case-insensitive. `regexMode==true`:
`Pattern.compile(query, CASE_INSENSITIVE)` and match with `find`; on
`PatternSyntaxException`, `isValid()==false` and `matches` always false. `matches(null)` → false.

- [ ] **Step 1: Write the failing test** — `SearchMatcherTest` with:
  - `globEndsWith`: `compile("*.ejemplo.com", false)` matches `"a.ejemplo.com"` and `"x.y.ejemplo.com"`, not `"ejemplo.com.evil.net"`.
  - `globStartsWith`: `compile("ejemplo*", false)` matches `"ejemplo.com"`, not `"www.ejemplo.com"`.
  - `globContainsWhenNoWildcard`: `compile("ejemplo", false)` matches `"www.ejemplo.com"` (substring).
  - `globDotIsLiteral`: `compile("*.ejemplo.com", false)` does NOT match `"aXejemploYcom"`.
  - `caseInsensitive`: `compile("EJEMPLO", false)` matches `"ejemplo.com"`.
  - `regexAnchors`: `compile("^ejemplo\\.com", true)` matches `"ejemplo.com/x"`, not `"www.ejemplo.com"`.
  - `regexContains`: `compile("ejemplo\\.com", true)` matches `"www.ejemplo.com"`.
  - `invalidRegex`: `compile("(", true)` → `isValid()==false`, `matches("anything")==false`.
  - `emptyMatchesEverything`: `compile("  ", false)` → `isValid()==true`, `matches("whatever")==true`.
- [ ] **Step 2: Run** `./gradlew test --tests 'com.magnifier.engine.SearchMatcherTest'` → FAIL (class missing).
- [ ] **Step 3: Implement** `SearchMatcher` per the semantics above.
- [ ] **Step 4: Run** the same command → PASS.
- [ ] **Step 5: Commit** (`git add` the two files).

### Task 2: FindingFilter (search + scope filtering)

**Files:**
- Create: `src/main/java/com/magnifier/engine/FindingFilter.java`
- Test: `src/test/java/com/magnifier/engine/FindingFilterTest.java`

**Interfaces:**
- Consumes: `Finding`, `SearchMatcher` (Task 1).
- Produces:
  - `enum FindingFilter.ScopeMode { ALL, IN_SCOPE, OUT_OF_SCOPE }`.
  - `static boolean FindingFilter.matchesSearch(Finding f, SearchMatcher m)` — true if `m.matches` any of value/URL/host/pattern.
  - `static boolean FindingFilter.matchesScope(Finding f, ScopeMode mode, java.util.function.Predicate<String> inScope)` — `ALL` → true; otherwise evaluate scope on `f.getUrl()`, or if blank/null on `"https://" + f.getHost() + "/"`; `IN_SCOPE` keeps in-scope, `OUT_OF_SCOPE` keeps the rest.

- [ ] **Step 1: Write the failing test** — `FindingFilterTest`:
  - `searchMatchesByHost`: a Finding with host `api.ejemplo.com` matches `compile("*.ejemplo.com", false)`.
  - `scopeAllKeepsEverything`: `matchesScope(f, ALL, s -> false)` is true.
  - `scopeInKeepsInScope`: url `https://a.ejemplo.com/x`, predicate true only for that url → `IN_SCOPE` true, `OUT_OF_SCOPE` false.
  - `scopeOutKeepsOutOfScope`: predicate false for the url → `IN_SCOPE` false, `OUT_OF_SCOPE` true.
  - `scopeFallsBackToHostWhenUrlBlank`: url `""`, host `a.ejemplo.com`, predicate true for `https://a.ejemplo.com/` → `IN_SCOPE` true.
- [ ] **Step 2: Run** `./gradlew test --tests 'com.magnifier.engine.FindingFilterTest'` → FAIL.
- [ ] **Step 3: Implement** `FindingFilter`.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit.**

### Task 3: Progress counter (pending-work tracking)

**Files:**
- Create: `src/main/java/com/magnifier/ProgressCounter.java`
- Test: `src/test/java/com/magnifier/ProgressCounterTest.java`

**Interfaces:**
- Produces: `ProgressCounter(java.util.function.IntConsumer onChange)`; methods
  `void add(int n)`, `void done()` (decrement by 1, clamped at 0), `int pending()`.
  Each mutation calls `onChange` with the new pending value. Thread-safe (synchronized or atomic).

- [ ] **Step 1: Write the failing test** — `ProgressCounterTest`:
  - `addThenDoneReturnsToZero`: `add(3)`, `done()`×3 → `pending()==0`; last `onChange` value seen is 0.
  - `doneNeverGoesNegative`: `done()` on a fresh counter → `pending()==0`.
  - `onChangeReceivesEachUpdate`: capture values; `add(2)` then `done()` → sequence ends at 1 after the done.
- [ ] **Step 2: Run** `./gradlew test --tests 'com.magnifier.ProgressCounterTest'` → FAIL.
- [ ] **Step 3: Implement** `ProgressCounter` (clamp `done()` at 0).
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit.**

### Task 4: MagnifierTab — Regex checkbox, Scope combo, progress bar, filter wiring

**Files:**
- Modify: `src/main/java/com/magnifier/ui/MagnifierTab.java`

**Interfaces:**
- Consumes: `SearchMatcher`, `FindingFilter`, `FindingFilter.ScopeMode` (Tasks 1–2).
- Produces (new public methods used by Task 5):
  - `void setScopeChecker(java.util.function.Predicate<String> inScope)` (default: always true).
  - `void setPending(int pending)` (EDT-safe): `>0` shows the indeterminate `JProgressBar` + label `"Analizando " + pending + "…"`; `0` hides both.

- [ ] **Step 1:** Add toolbar controls: a `JCheckBox` "Regex" (re-applies filters on toggle), a `JComboBox<ScopeMode>` "Scope" (re-applies on change), and a hidden-by-default indeterminate `JProgressBar` with its label. Add the `scopeChecker` field (default `s -> true`) and `setScopeChecker`.
- [ ] **Step 2:** Rewrite `applyFilters()` to build one `SearchMatcher` from `searchField` text + Regex checkbox, then keep a finding when confidence ≥ min AND `FindingFilter.matchesScope(f, selectedScopeMode, scopeChecker)` AND (query blank OR `FindingFilter.matchesSearch(f, matcher)`). When the matcher `isValid()==false`, tint the search field background (e.g. a pale red) and show no rows; restore the normal background when valid.
- [ ] **Step 3:** Implement `setPending(int)` (wrap in `SwingUtilities.invokeLater` when off the EDT, mirroring `showFindings`).
- [ ] **Step 4: Run** `./gradlew test --tests 'com.magnifier.ui.FindingsTableModelTest' compileJava` → existing table-model tests PASS and the tab compiles.
- [ ] **Step 5: Commit.**

### Task 5: Extension wiring — inject scope checker, drive progress

**Files:**
- Modify: `src/main/java/com/magnifier/MagnifierExtension.java`

**Interfaces:**
- Consumes: `ProgressCounter` (Task 3), `MagnifierTab.setScopeChecker`/`setPending` (Task 4), Montoya `api.scope()`.

- [ ] **Step 1:** After building the tab, call `tab.setScopeChecker(api.scope()::isInScope)`. Create a `ProgressCounter` whose `onChange` calls `tab.setPending(...)`.
- [ ] **Step 2:** In `analyzeSelected`, `counter.add(selected.size())` before submitting; process each selected item in its own try/finally that calls `counter.done()`, so the count is correct even on error. In the passive handler, `counter.add(1)` before submitting and `counter.done()` in a finally.
- [ ] **Step 3: Run** `./gradlew test shadowJar` → full suite PASS and `build/libs/magnifier-all.jar` builds. (No new unit test here; the counter and filters are tested in Tasks 1–3, and the Montoya glue is compile-verified, consistent with the original plan's wiring task.)
- [ ] **Step 4: Commit.**

---

## Final verification (after Task 5)

- `./gradlew clean test shadowJar` is green; new tests (`SearchMatcherTest`, `FindingFilterTest`, `ProgressCounterTest`) run.
- Manual trace in the review: Regex box off + `*.ejemplo.com` filters by domain suffix; Regex box on + invalid regex tints the field and shows nothing; Scope combo switches between in/out/all; progress bar appears on analyze and clears when done.
- Rebuild `dist/magnifier-all.jar` and update the **SHA-256** in `README.md` (and note it for the next release); mention the new search/scope/progress features in README usage.
