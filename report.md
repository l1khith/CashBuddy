# CashBuddy — State Machine & UI Code Audit

> Strictly read-only audit of the Android / Kotlin Multiplatform Jetpack Compose repository.
> No source files were modified, created, deleted, or formatted. Only read/search tools were used.
>
> Scope: implicit state machines & race conditions, responsive layout / edge-to-edge, Compose performance & lifecycle, runtime crash risks.

## Repository Map

| Module | Role |
|---|---|
| `shared` | KMP core: `commonMain` (172 `.kt`), `androidMain`, `iosMain`, `commonTest`, `androidHostTest`. UI lives in `commonMain/.../presentation`. |
| `androidApp` | Android host: `MainActivity`, notification listener, workers, widget, clipboard, screenshot, biometric lock. |
| `benchmark` | Macrobenchmark/baseline profile. |

State holders audited: `HomeViewModel`, `ReviewViewModel` (+`ReviewReducer`), `BudgetViewModel`, `AddTransactionViewModel`, `TransactionListViewModel`, `TransactionDetailViewModel`, `StatsViewModel`, `SettingsViewModel`, `ManageCategoriesViewModel`, `PersonalizationViewModel`, `DebugLogViewModel`, `BudgetDrilldownViewModel`, plus the `MainActivity` auth state machine.

**Positive baseline:** all screens use `collectAsStateWithLifecycle`; all `LazyColumn`/`LazyRow` `items(...)` inspected declare stable `key`; the three bottom-bar destinations correctly apply `floatingBottomBarBottomPadding()`.

**Critical: none found.** Highest-impact issues are High.

---

## HIGH

### [High] Category A — Duplicate infinite collectors from `loadData()` re-entry
**Location:** `shared/.../presentation/personalization/PersonalizationViewModel.kt:67-111` and `:193-206` (`loadData()` called again at `:203`)

**Failure Mode:** `init` calls `loadData()`, which launches a coroutine that runs `combine(...).collect()` forever. `resetLearningData()` calls `loadData()` again, creating a **second** never-completing collector on the same `rawPager`/`correctionsPager`. Both write `_uiState`; pagers are reset/mutated concurrently with the first collector -> duplicated rows, lost state, and an unbounded coroutine leak per reset.

**Minimal Fix:**
```kotlin
private var dataJob: Job? = null
fun loadData() {
    dataJob?.cancel()
    dataJob = viewModelScope.launch(ioDispatcher) { /* existing body */ }
}
// in resetLearningData(): call loadData() as before (now cancels prior job)
```

---

### [High] Category B — Fixed 72.dp card height clips dynamic text / status badge
**Location:** `shared/.../presentation/components/TransactionItemCard.kt:100-103`

**Failure Mode:** `Card(... .height(72.dp))` wraps a `Column` containing a `titleLarge` merchant (up to 1 line), a `bodySmall` meta line, **and** an optional `StatusBadge` when pending (`:196-199`). At `fontScale` > 1.0 (or 2-line content) the content exceeds 72.dp -> vertical clipping/overlap of amount and badge. This card is used on Home, TransactionList, and BudgetDrilldown, so it breaks everywhere.

**Minimal Fix:**
```kotlin
Card(
    modifier = modifier
        .fillMaxWidth()
        .then(borderModifier)
        .clip(RadiusLarge)
        .let { /* clickable */ },
    // remove .height(72.dp); let content define height
)
```

---

### [High] Category D — `saveTransaction` has no `catch`: DB failure crashes the app
**Location:** `shared/.../presentation/addtransaction/AddTransactionViewModel.kt:229-292`

**Failure Mode:** The body is `try { ... manualAddTransactionUseCase(tx); _savedEffect.emit(Unit) } finally { ... }`. There is no `catch`. An exception from the insert/`learnRule` propagates out of `viewModelScope.launch`, hits the default handler and **terminates the process**. The same pattern (no `catch`) exists in `SettingsViewModel.scanDuplicates/mergeDuplicates/undoLastMerge` (`:383-432`) and `clearAllData` (`:357-381`), and `TransactionDetailViewModel` mutations (`:89-178`).

**Minimal Fix:**
```kotlin
viewModelScope.launch {
    try {
        // existing work
        _savedEffect.emit(Unit)
    } catch (t: Throwable) {
        _uiState.update { it.copy(isSaving = false) }
        _errorEffect.emit("Could not save transaction: ${t.message}")
    }
}
```

---

## MEDIUM

### [Medium] Category A — TOCTOU double-append in manual pagination
**Location:** `PersonalizationViewModel.kt:113-151`; `DebugLogViewModel.kt:166-189`

**Failure Mode:** `val state = _uiState.value; if (state.isLoadingMore...) return` runs on the caller thread, but `isLoadingMore = true` is set **inside** the launched coroutine. Two rapid triggers (fast scroll / repeated `LaunchedEffect`) both pass the guard before either sets the flag -> the same page is appended twice (duplicate rows). Contrast with `TransactionListViewModel.loadNextPage`, which correctly re-checks inside a `Mutex` (`:230-256`).

**Minimal Fix:** set the flag synchronously before `launch`, or guard inside a `Mutex`:
```kotlin
fun loadMoreRaw() {
    if (_uiState.value.isLoadingMoreRaw || _uiState.value.isEndReachedRaw) return
    _uiState.update { it.copy(isLoadingMoreRaw = true) }
    viewModelScope.launch(ioDispatcher) {
        try { /* load */ } finally { _uiState.update { it.copy(isLoadingMoreRaw = false) } }
    }
}
```

---

### [Medium] Category A — Unbounded concurrent reloads in Budget
**Location:** `shared/.../presentation/budget/BudgetViewModel.kt:61-69`, `:72-100`

**Failure Mode:** Every `transactionUpdates` emission calls `loadBudgets()`, which does `scope.launch { ... }` with no mutex/cancel. Rapid inserts spawn overlapping loads; because each computes `now`, reads `getActive()`, then writes `_uiState` at the end, a slower older load can finish last and **overwrite newer state** (stale budgets/spent). `createBudget`/`deleteBudget` also `loadBudgets().join()` concurrently.

**Minimal Fix:** serialize with a `Mutex` or `collectLatest`:
```kotlin
scope.launch {
    transactionRepository.transactionUpdates
        .collectLatest { loadBudgetsInternal() } // or wrap loadBudgets body in a Mutex.withLock
}
```

---

### [Medium] Category A — Expansion state keyed by index vs. list keyed by id
**Location:** `shared/.../presentation/settings/components/DuplicateReconciliationDialog.kt:174-186`

**Failure Mode:** `itemsIndexed(..., key = { _, g -> g.survivor.id })` but `expandedState[index]` uses the **positional** index. After `mergeDuplicates` removes groups, remaining groups shift indices -> the expanded flag now points at a different card (wrong group appears expanded/collapsed).

**Minimal Fix:**
```kotlin
val isExpanded = expandedState[group.survivor.id] == true
onToggleExpand = { expandedState[group.survivor.id] = !isExpanded }
// and declare expandedState as mutableStateMapOf<Long, Boolean>()
```

---

### [Medium] Category A/D — `combine` vararg with `Array<Any?>` + unchecked `as` casts
**Location:** `TransactionListViewModel.kt:137-146` & `:308-324`; `SettingsViewModel.kt:132-143` (about 30 `args[n] as T` sites)

**Failure Mode:** With >5 heterogeneous flows Kotlin resolves the vararg `combine` to `Flow<Any?>`, forcing positional casts. If a flow is ever added/removed/reordered, `args[n] as String` etc. throws `ClassCastException` at runtime. Latent, but a crash-on-refactor hazard in core screens.

**Minimal Fix:** use the typed tuple overloads (up to 5) or group into typed intermediate `data class` flows instead of `Array<Any?>`.

---

### [Medium] Category B — Summary amounts / budget rows overflow
**Location:** `StatsScreen.kt:400-405`, `:435-440` (amount `Text` in `weight(1f)` card, no `maxLines`); `:518-543` and `:487-506` (two unbounded `Text`s in `SpaceBetween` Row)

**Failure Mode:** Large values like `Rs 1,23,45,678.90` at `titleLarge`, or long localized budget strings, exceed the half-width card / row -> clipped or overlapping text on small screens and at large font scale.

**Minimal Fix:**
```kotlin
Text(
    text = "Rs ${formatCurrency(state.totalSpent)}",
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier.fillMaxWidth()
)
```

---

### [Medium] Category B — Budget card header row overflow
**Location:** `shared/.../presentation/budget/BudgetCard.kt:146-175`

**Failure Mode:** Left title `Text` and right `"spent / amount"` `Text` share a `SpaceBetween` Row with no `weight`/`maxLines`. A long category name plus a large amount overflows and overlaps.

**Minimal Fix:**
```kotlin
Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis,
         modifier = Modifier.weight(1f, fill = false))
    Text("${...} / ${...}", maxLines = 1, overflow = TextOverflow.Ellipsis,
         modifier = Modifier.padding(start = 8.dp))
}
```

---

### [Medium] Category B — Edit dialog content not scrollable under IME
**Location:** `shared/.../presentation/components/EditTransactionDialog.kt:95-238`

**Failure Mode:** `AlertDialog(modifier = Modifier.imePadding())` with a tall non-scrolling `Column` (type chips + amount + merchant + category row + two buttons). On a small phone with the keyboard open, the dialog is height-constrained and content is clipped with no way to scroll to the category/confirm area.

**Minimal Fix:**
```kotlin
Column(
    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(14.dp)
) { /* fields */ }
```

---

### [Medium] Category B — `DetailRow` unbounded value text
**Location:** `shared/.../presentation/transactions/TransactionDetailScreen.kt:391-408` (used at `:215`, `:237`)

**Failure Mode:** `SpaceBetween` row with label and value `Text`s, neither weighted nor ellipsized. A long merchant name (`:215`) or app label pushes the label off-screen / overlaps.

**Minimal Fix:**
```kotlin
Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(label, modifier = Modifier.weight(1f), color = ...)
    Text(value, maxLines = 2, overflow = TextOverflow.Ellipsis,
         modifier = Modifier.weight(1f), textAlign = TextAlign.End)
}
```

---

### [Medium] Category C — Heavy CPU grouping runs on Main thread
**Location:** `SettingsViewModel.kt:383-413` -> `core/DuplicateReconciler.kt:57-86`

**Failure Mode:** `findDuplicateGroups()` calls `findDuplicateCandidates()` (DB, dispatched to `Dispatchers.Default`) but then runs `groupDuplicates()` — regex fingerprinting over **all** transactions — on the caller's dispatcher. Called from `viewModelScope.launch {}` (Main), so this CPU work janks the UI / risks ANR on large ledgers.

**Minimal Fix:**
```kotlin
fun scanDuplicates(...) = viewModelScope.launch(ioDispatcher) {
    val groups = withContext(Dispatchers.Default) { reconciler.findDuplicateGroups() }
    ...
}
```

---

### [Medium] Category C — Diagnostics computed during composition / on every emission
**Location:** `CashBuddyApp.kt:95-97` and `:433`; `SettingsViewModel.kt:171`

**Failure Mode:** `diagnosticsProvider.checkDiagnostics(...)` (system-service / listener lookups) is invoked inside `remember { }` during composition (and again directly at `:433` on each recomposition while the sheet is open), and inside the settings `combine` transform on Main. This adds main-thread work to composition and to every settings emission.

**Minimal Fix:** compute diagnostics off-main and expose via a `StateFlow` refreshed on lifecycle/resume; pass the value into composition instead of calling the provider inline.

---

### [Medium] Category C — Pagination `LaunchedEffect(shouldLoadMore)` can stall
**Location:** `TransactionListScreen.kt:77-81`, `DebugLogScreen.kt:126-130`, `DataViewScreen.kt:78-101`

**Failure Mode:** `shouldLoadMore` is a `derivedStateOf` boolean. `LaunchedEffect(shouldLoadMore)` only fires on `true -> false -> true` transitions. If a page fits entirely within the viewport (large tablet/foldable, or 20-item correction page), `shouldLoadMore` stays `true` after the append and never re-triggers -> remaining pages are unreachable (no scroll possible to flip it).

**Minimal Fix:** drive from the list state instead of a boolean edge:
```kotlin
LaunchedEffect(listState, state.isEndReached) {
    snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
        .collect { if (it != null && it >= listState.layoutInfo.totalItemsCount - 5) viewModel.loadNextPage() }
}
```

---

### [Medium] Category C — `StatsViewModel` per-category transaction scans
**Location:** `StatsViewModel.kt:191-219` (filter at `:203-209`)

**Failure Mode:** For each breakdown category it re-filters the full `debitTxs` list (`O(categories x transactions)`), recomputed on every transaction-update emission. Runs on `ioDispatcher` so it won't jank the UI directly, but it is a measurable CPU/alloc cost on large datasets and delays state updates.

**Minimal Fix:** pre-group once:
```kotlin
val debitByCategory = debitTxs.groupBy { it.categoryName ?: "Uncategorized" }
val catTxs = debitByCategory[cat.categoryName].orEmpty()
```

---

### [Medium] Category C/D — Float conversion for displayed balance
**Location:** `BalanceHeaderCard.kt:256-270`

**Failure Mode:** `animateFloatAsState(targetValue = balance.toFloat())` loses precision for large balances (Float ~7 significant digits). A balance of `1,234,567.89` can render as `1,234,567.9`, and the value animates through imprecise amounts.

**Minimal Fix:** animate a normalized progress and compute from the `Double`:
```kotlin
val progress by animateFloatAsState(if (balance != 0.0) 1f else 1f) // or animate a 0..1 fraction
val shown = balance * progress.toDouble()
```

---

## LOW

- **[Low] Category D — Guarded `!!` on delegated state.** `ReviewScreen.kt:317`, `TransactionDetailScreen.kt:120` & `:372`, `ManageCategoriesScreen.kt:246`, `SettingsDialogs.kt:355` & `:372`. Each is immediately preceded by a null check on a `by remember` property, so smart-cast is impossible and `!!` is used. Safe today (single-threaded snapshot) but fragile. Fix: hoist to a local `val` and use `?.let {}`.
- **[Low] Category B — Payment-method chips overflow.** `AddTransactionScreen.kt:440-462`: three `FilterChip`s in a plain `Row` (no scroll/weights). Add `horizontalScroll` or `Modifier.weight(1f)`.
- **[Low] Category B — Amount hero overflow.** `AddTransactionScreen.kt:287-292`: `42.sp` amount, no `maxLines`. Add `maxLines = 1, overflow = Ellipsis`.
- **[Low] Category B — Fixed-height preview list.** `SettingsDialogs.kt:261` & `:396`: `LazyColumn(... .height(160.dp))` clips at large font scale. Prefer `heightIn(max = ...)`.
- **[Low] Category C — Unstable UI state.** `DebugLogUiState` (`DebugLogViewModel.kt:48-61`) is not `@Immutable` and carries `List`/`Set` -> unstable lambda params and extra recompositions. Add `@Immutable` and use `immutableListOf`/persistent collections.
- **[Low] Category C — `@Immutable` around `List` fields.** `HomeUiState`, `ReviewState`, `BudgetUiState`, `TransactionListUiState`, etc. annotate `@Immutable` while holding `List<...>`. Correct only because lists are replaced (never mutated in place). Any future in-place mutation would silently break recomposition. Consider `kotlinx.collections.immutable`.
- **[Low] Category D — Uncaught `.first()` in `clearAllData`.** `SettingsViewModel.kt:374`: `accountRepository.getAll().first()` inside a `launch` with no `try/catch`; if the flow completes without emitting, `NoSuchElementException` crashes. Wrap in `catch` or use `firstOrNull()`.
- **[Low] Category A — `discardCounts` is a plain `MutableMap`.** `ReviewViewModel.kt:48-61`; mutated from UI callbacks. Safe only while callbacks stay on the main thread.
- **[Low] Category B — Edge-to-edge IME.** Only `AddTransactionScreen`, `BudgetEditSheet`, `EditTransactionDialog`, `TransactionAdvancedFilterSheet` apply `imePadding()`. `TransactionListScreen` search sits above a `LazyColumn` with no `imePadding`; acceptable because the list scrolls, but verify on small devices.

---

## Verification: files modified

**Zero files were modified, created, deleted, or formatted by this audit.** Only read/search commands were used (no `git commit`, `checkout`, or other state-mutating commands).

`git status --short` showed a **pre-existing** dirty working tree (present before this session, not caused by the audit):

```
 M androidApp/src/main/AndroidManifest.xml
 M androidApp/src/main/kotlin/com/cashbuddy/screenshot/ScreenshotHandler.kt
 M shared/src/commonMain/composeResources/values/strings.xml
 M shared/src/commonMain/kotlin/com/cashbuddy/core/CoreModels.kt
 M shared/src/commonMain/kotlin/com/cashbuddy/core/ScreenshotParserEngine.kt
 M shared/src/commonMain/kotlin/com/cashbuddy/presentation/review/ReviewScreen.kt
 M shared/src/commonMain/kotlin/com/cashbuddy/presentation/theme/CashBuddyTheme.kt
 M shared/src/commonTest/kotlin/com/cashbuddy/core/CoreEnginesTest.kt
?? .agents/skills/gravitas/
?? skills-lock.json
```

---

## Top 3 Highest-Impact Fixes (do first)

1. **`PersonalizationViewModel.loadData()` duplicate collectors** (`PersonalizationViewModel.kt:67,203`) — coroutine leak + duplicated/incorrect learning-data state. Cancel the previous job before relaunching.
2. **Uncaught DB exceptions in mutations** (`AddTransactionViewModel.saveTransaction:229-292`, `SettingsViewModel` scan/merge/clear, `TransactionDetailViewModel` mutations) — a single SQLite error currently crashes the process. Add `catch (t: Throwable)` + error effect.
3. **Fixed `72.dp` TransactionCard height** (`TransactionItemCard.kt:103`) — the most visible layout break across Home, TransactionList, and BudgetDrilldown at any font scale; remove the fixed height.
