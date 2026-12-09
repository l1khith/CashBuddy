# STE-100: Multi-Bank & Account Balance Tracking Specification (SDD)

> **Spec ID**: `STE-100`
> **Status**: Draft — Ready for Product & Design Review
> **Platform**: Kotlin Multiplatform + Compose Multiplatform (Android & iOS)
> **Design System**: Material Design 3 aligned with Apple Human Interface Guidelines (`/apple-design`)
> **Privacy & Architecture Non-Negotiables**:
> - **100% Offline (`NO NETWORK PERMISSION`)** — Zero external bank APIs or Account Aggregator calls.
> - **No SMS Permission** — Exclusive use of `BIND_NOTIFICATION_LISTENER_SERVICE` + offline screenshot OCR + manual entry.
> - **Zero Hardcoded Package/Sender Allowlists** — Bank hints come strictly from statistical/structural message content and user configuration.
> - **Encrypted Local Storage** — All account names, last-4 digits, opening balances, and balances persist inside SQLCipher (AES-256 GCM).

---

## 1. Executive Summary & Problem Statement

Users frequently receive payments and spend across multiple bank accounts, credit cards, wallets, and cash (or prefer tracking everything under one renamed **Primary Account**). Today, CashBuddy has partial backend infrastructure (`accounts` table and balance triggers) but fails to deliver bank-level visibility or accurate balances:

### 1.1 Ground-Truth Codebase Gaps
1. **Home Balance Ignores Account Balances**:
   - [`CalculateBalanceUseCase`](../shared/src/commonMain/kotlin/com/cashbuddy/domain/usecase/DashboardUseCases.kt) calls `transactions.sq:getBalance` (`SUM(CREDIT) - SUM(DEBIT)`), ignoring `accounts.balance` and any user starting/opening balance.
   - Because `accounts.balance` defaults to `0.0`, spending ₹2,000 produces `-₹2,000` on both `accounts.balance` and `HomeScreen`.
2. **Zero UI to View or Manage Banks**:
   - Users cannot see how much money is in each bank, rename `"Primary Account"` or `"Account ••1234"`, enter their actual bank balance, mark a Primary account, or merge `"Unlinked"` transactions into a real bank.
   - Only [`AddTransactionScreen.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/addtransaction/AddTransactionScreen.kt) exposes account chips; [`SettingsViewModel.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/settings/SettingsViewModel.kt) only counts active accounts without an entry screen.
3. **Rigid/Generic Auto-Detection**:
   - [`ProbabilisticClassifier.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/core/prob/ProbabilisticClassifier.kt) passes `bankHint = if (evidence.senderLooksBank) "Bank" else null`, so [`AccountRegistry.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/core/prob/AccountRegistry.kt) generates generic names like `"Bank ••1234"` or `"Account ••1234"`.
   - Messages without last-4 digits (e.g., GPay/PhonePe/merchant notifications) fall into an `"Unlinked"` bucket with no UI path to reassign or route to Primary Account.
4. **No Account Editing or Filtering Across Core Flows**:
   - [`EditTransactionDialog.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/components/EditTransactionDialog.kt) edits amount, type, merchant, and category — **not** `accountId`.
   - [`ReviewScreen.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/review/ReviewScreen.kt), [`TransactionDetailScreen.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/transactions/TransactionDetailScreen.kt), [`TransactionListScreen.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/transactions/TransactionListScreen.kt), and [`StatsScreen.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/stats/StatsScreen.kt) lack per-bank visibility, assignment, and filtering.

---

## 2. Product Requirements (PRD)

### PR-1: Single Primary Account Mode & Multi-Bank Mode
- **PR-1.1 (Zero-Setup Default)**: New installs keep the seeded `"Primary Account"` (`type = BANK`, `is_primary = true`, `include_in_total = true`). The user can immediately log transactions without mandatory onboarding.
- **PR-1.2 (User-Custom Bank Naming)**: Users can rename `"Primary Account"` (or any auto-created `"Account ••1234"`) to a custom bank/label (e.g., `"HDFC Savings"`, `"SBI Salary"`, `"ICICI Amazon Pay"`), set its `AccountType` (`BANK`, `CREDIT_CARD`, `WALLET`, `CASH`, `INVESTMENT`), and optionally attach `last4` digits (`"4321"`).
- **PR-1.3 (Primary Account Designation)**: Exactly **one** active account can hold `is_primary = true`. Setting another account as primary atomically clears `is_primary` on the previous primary account.
- **PR-1.4 (Unlinked Routing Preference)**:
  - Default (`routeUnlinkedToPrimary = false`): Notifications without `last4` route to `"Unlinked"` so multi-bank users aren't misled about which bank was debited, and can assign/merge them cleanly.
  - Optional Toggle (`routeUnlinkedToPrimary = true`): Single-bank users can toggle *"Route unlinked alerts to Primary Account"* in Settings/Accounts so every GPay/UPI/OCR transaction automatically updates their Primary Account balance.

### PR-2: Balance Calculation, Opening Balance & Triggers
- **PR-2.1 (Mathematical Balance Invariant)**:
  For every account $a$:
  $$\text{balance}(a) = \text{opening\_balance}(a) + \sum_{\substack{t \in \text{Confirmed/Modified}\\t.\text{account\_id} = a.\text{id}\\t.\text{is\_merged} = 0}} \text{signedAmount}(t)$$
  where $\text{signedAmount}(t) = +t.\text{amount}$ for `CREDIT` and $-t.\text{amount}$ for `DEBIT`.
- **PR-2.2 ("Set Current Balance" / Reconcile)**:
  - Users never need to calculate their starting balance from weeks ago. They enter **what their bank actually holds right now** (e.g., `₹54,200.00`).
  - System computes:
    $$\Delta = \text{targetBalance} - \text{currentComputedBalance}$$
    $$\text{opening\_balance}_{\text{new}} = \text{opening\_balance}_{\text{old}} + \Delta$$
    $$\text{balance}_{\text{new}} = \text{targetBalance}$$
  - All past transactions remain untouched, and all future `INSERT` / `UPDATE` / `DELETE` SQLite triggers in `transactions.sq` automatically shift `balance` relative to that accurate anchor.
- **PR-2.3 (Total Active Balance Definition)**:
  - Home's hero **Total Active Balance** equals:
    $$\sum_{\substack{a \in \text{accounts}\\a.\text{is\_active} = 1\\a.\text{include\_in\_total} = 1}} a.\text{balance}$$
  - **Credit Card Default**: Newly created `CREDIT_CARD` accounts default to `include_in_total = false` (or user can opt in via toggle) so credit card spending appears separately as **Card Due** rather than distorting liquid bank cash; users who want net-worth view can toggle `include_in_total = true` per card.
- **PR-2.4 (Deterministic Recalculation Utility)**:
  - A repository method `recalculateAllBalances()` recomputes `accounts.balance` from `opening_balance + confirmed/modified non-merged transactions` to recover cleanly from any CSV import, duplicate merge, or batch edit.

### PR-3: Auto-Matching, Name Preservation & Merging
- **PR-3.1 (Last-4 Matching)**: `AccountRegistry.findOrCreate(last4, bankHint)` matches existing active accounts where `number?.takeLast(4) == last4` (including user-added banks where the user typed their last 4 digits!).
- **PR-3.2 (Preserve User Names)**: Auto-detection MUST NEVER overwrite `account.name` or `account.bank` on an existing account.
- **PR-3.3 (One-Tap Account Merge)**:
  - From `AccountsScreen`, a user can merge any source account (e.g. `"Unlinked"` or duplicate `"Account ••4321"`) into any target bank (`"HDFC Savings"`):
    1. Inside a single SQLite transaction, update `transactions.account_id = targetId` for all rows currently on `sourceId`.
    2. Copy/preserve `last4` onto `target` if `target.number == null` and `source.number != null`.
    3. Transfer `source.opening_balance` (optional prompt, default `0` if merging `"Unlinked"` into an already-reconciled bank) and delete/deactivate `sourceId`.
    4. Recompute `target.balance` via PR-2.1.
- **PR-3.4 (Non-Hardcoded Bank Hinting)**:
  - Keep zero hardcoded package allowlists (`AGENTS.md` #8). `EvidenceExtractor` may extract generic capitalized bank phrases directly adjacent to account phrases (e.g., `"HDFC Bank A/c XX1234"`) as an editable initial suggestion only.

### PR-4: Apple HIG + Material 3 Design Guidelines
Applied from `/apple-design` (`design-principles.md`, `layout.md`, `typography.md`, `color.md`, `accessibility.md`, `lists-and-tables.md`, `sheets.md`, `entering-data.md`, `charts.md`, `settings.md`, `cross-platform.md`):
1. **Simplicity & Visual Hierarchy (`layout.md`)**: Order content by importance — Total Active Balance at top, scannable Bank Strip right beneath, recent activity below. Avoid dense multi-column tables on mobile.
2. **Progressive Disclosure (`layout.md`, `lists-and-tables.md`)**: Keep bank cards and list rows succinct (Icon + Name/`••last4` + Tabular Balance); tap to drill into filtered transactions or open edit sheet.
3. **Single Sheet Modality (`sheets.md`)**: Present at most **one** `ModalBottomSheet` at a time with grabber handle, leading `Cancel`, and trailing `Save`/`Done` actions. Never stack a sheet on top of a sheet (use an inline `AlertDialog` for destructive confirm/merge prompts).
4. **Offer Choices Before Typing (`entering-data.md`)**: Provide quick bank-name suggestion chips (`HDFC`, `SBI`, `ICICI`, `Axis`, `Kotak`, `Paytm`, `Cash`) and `AccountType` filter chips alongside free-text entry.
5. **Inclusive Color & Contrast (`color.md`, `accessibility.md`)**: Never convey Debit/Credit, Primary status, or Card Due by color alone — pair with explicit labels (`Primary`, `Due`, `••4321`), icons (`AccountType`), and `-`/`+` signs. Maintain $\ge 4.5:1$ text contrast and $\ge 48.\text{dp}$ touch targets (`cross-platform.md`).
6. **Dynamic Type / Font Scaling (`typography.md`, `layout.md`)**: Support `fontScale` up to `1.30f` (and graceful wrapping/stacking up to `2.0f`) — avoid fixed `height(72.dp)` clipping on multi-line/scaled transaction & account cards; use `minHeight` + `maxLines = 1, TextOverflow.Ellipsis` on buttons/chips.

---

## 3. Data Model & SQLDelight Migration Spec

### 3.1 Domain Model (`Account.kt`)
```kotlin
@Immutable
data class Account(
    val id: Long = 0,
    val name: String,
    val type: AccountType,
    val number: String? = null,           // e.g., "XX4321"
    val bank: String? = null,             // e.g., "HDFC Bank"
    val balance: Double = 0.0,            // Current live balance
    val openingBalance: Double = 0.0,     // Baseline anchor for PR-2.1
    val currency: String = "INR",
    val isActive: Boolean = true,
    val isPrimary: Boolean = false,
    val includeInTotal: Boolean = true,
    val colorHex: String? = null,
    val sortOrder: Long = 0,
    val createdAt: Long,
    val updatedAt: Long
)
```

### 3.2 SQLite Migration (`shared/src/commonMain/sqldelight/com/cashbuddy/db/5.sqm`)
```sql
ALTER TABLE accounts ADD COLUMN opening_balance REAL NOT NULL DEFAULT 0.0;
ALTER TABLE accounts ADD COLUMN is_primary INTEGER AS Boolean NOT NULL DEFAULT 0;
ALTER TABLE accounts ADD COLUMN include_in_total INTEGER AS Boolean NOT NULL DEFAULT 1;
ALTER TABLE accounts ADD COLUMN color_hex TEXT;

-- Mark the oldest/first BANK account as primary if none is set yet
UPDATE accounts
SET is_primary = 1
WHERE id = (
    SELECT id FROM accounts
    WHERE is_active = 1 AND LOWER(name) != 'unlinked'
    ORDER BY sort_order ASC, id ASC
    LIMIT 1
);

-- Exclude existing CREDIT_CARD accounts from liquid Total Balance by default
UPDATE accounts
SET include_in_total = 0
WHERE type = 'CREDIT_CARD';
```
*(Note: Update [`AppDatabase`](../shared/build.gradle.kts) / `accounts.sq` schema in sync with `5.sqm`, and add a migration verification test from v4 -> v5.)*

### 3.3 New `accounts.sq` Queries
- `getTotalActiveBalance`:
  ```sql
  SELECT COALESCE(SUM(balance), 0.0)
  FROM accounts
  WHERE is_active = 1 AND include_in_total = 1;
  ```
- `getPrimaryAccount`:
  ```sql
  SELECT * FROM accounts WHERE is_active = 1 AND is_primary = 1 LIMIT 1;
  ```
- `clearPrimaryFlags`:
  ```sql
  UPDATE accounts SET is_primary = 0, updated_at = ?;
  ```
- `setPrimaryAccount`:
  ```sql
  UPDATE accounts SET is_primary = 1, is_active = 1, updated_at = ? WHERE id = ?;
  ```
- `updateOpeningAndCurrentBalance`:
  ```sql
  UPDATE accounts
  SET opening_balance = ?, balance = ?, updated_at = ?
  WHERE id = ?;
  ```
- `recalculateAccountBalance` (in `transactions.sq` or `AccountRepositoryImpl`):
  ```sql
  UPDATE accounts
  SET balance = opening_balance + COALESCE((
      SELECT SUM(CASE WHEN type = 'CREDIT' THEN amount ELSE -amount END)
      FROM transactions
      WHERE account_id = accounts.id
        AND status IN ('CONFIRMED', 'MODIFIED')
        AND is_merged = 0
  ), 0.0),
  updated_at = :now
  WHERE id = :id;
  ```

### 3.4 Settings Keys (`settings.sq`)
- `route_unlinked_to_primary` (`"true"` / `"false"`, default `"false"`).

---

## 4. Screen-by-Screen UI/UX Specification

### 4.1 `HomeScreen` ([`HomeScreen.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/home/HomeScreen.kt), [`BalanceHeaderCard.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/components/BalanceHeaderCard.kt))
- **Balance Header**:
  - `totalBalance` now pulls from `CalculateBalanceUseCase()` -> `AccountRepository.getTotalActiveBalance()`.
  - Add a compact tappable account summary pill in the header row next to or below `"Total Active Balance"`: e.g. `"3 Banks · Manage ›"` (or `"Primary: HDFC ••4321 ›"`), min height `48.dp` touch target, opening `AccountsScreen`.
  - When `"Hide"` is toggled on `BalanceHeaderCard`, propagate `isBalanceVisible` down to the **Bank Strip** so bank balances also mask as `₹ ••••` (privacy consistency).
- **New "Your Banks" Horizontal Strip** (placed directly below `BalanceHeaderCard`, above Budgets Quick Entry):
  - `LazyRow` (`horizontalArrangement = Arrangement.spacedBy(10.dp)`):
    - Each `BankSummaryCard` (`widthIn(min = 148.dp, max = 210.dp)`, flexible height):
      - Row 1: `AccountType` icon badge + Primary/Last-4 tag (`••4321` or `Primary` or `Unlinked`).
      - Row 2: Account/Bank Name (`titleSmall`, bold, `maxLines = 1`, `Ellipsis`).
      - Row 3: Live balance (`titleMedium`, bold, tabular numbers). For `CREDIT_CARD`, show `"Due ₹X"` / `"+₹X"` clearly.
    - Trailing compact `+ Add / Manage` card at end of `LazyRow` (or prominently shown if user only has 1 `"Primary Account"` with ₹0 balance: `"Name your bank & set balance"` CTA).
  - **Tap Action**: Tapping a bank card navigates to `ScreenRoute.Transactions(initialAccountId = account.id)`.

### 4.2 New `AccountsScreen` (Bank & Wallet Hub)
- **Route**: `ScreenRoute.Accounts` (added to [`ScreenRoute.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/navigation/ScreenRoute.kt) and registered in `CashBuddyApp.kt`).
- **Top Bar**: Back arrow + Title `"Banks & Accounts"` + `+ Add` icon button (`48.dp` target).
- **Summary Header Card**:
  - **Total Balance** (sum of `include_in_total = 1`) + breakdown pills: `Banks Total`, `Wallets & Cash`, `Credit Card Due` (shown only if > 0).
- **Unlinked Alert Banner** (conditional: shown if `"Unlinked"` account has transactions or non-zero activity):
  - `"X transactions aren't linked to a bank yet"` with `Merge / Assign` action button.
- **Grouped Account Rows** (`LazyColumn`, `key = { it.id }`):
  - **Row Layout**:
    - Leading: `44.dp` circle icon by `AccountType` (`BANK`, `CREDIT_CARD`, `WALLET`, `CASH`, `INVESTMENT`).
    - Center: Bank/Account Name (`maxLines = 1, Ellipsis`) + inline `"Primary"` badge (if `isPrimary`) + subtitle (`••4321 · Included` or `••8910 · Excluded from total`).
    - Trailing: Current Balance (`₹54,200`) + compact `Edit` / `Reconcile` icon button (`48.dp` touch target).
  - **Row Tap**: Opens `Transactions(initialAccountId = account.id)`.
  - **Edit Button / Long Press**: Opens the **Account Editor ModalBottomSheet**.

#### 4.2.1 Account Editor & Balance Sheet (`ModalBottomSheet`)
- Follow `sheets.md`: Grabber bar, single sheet only, `imePadding()`, leading `Cancel`, trailing `Save`, scroll-safe inside `verticalScroll`.
- **Fields**:
  1. **Bank / Account Name** (`OutlinedTextField`, required) + horizontal quick-pick chips (`HDFC`, `SBI`, `ICICI`, `Axis`, `Kotak`, `PNB`, `Paytm`, `Cash`).
  2. **Account Type** (`FilterChip` row: `Bank`, `Credit Card`, `Wallet`, `Cash`, `Investment`).
  3. **Last 4 Digits (Optional)** (`OutlinedTextField`, max 4 digits, `KeyboardType.Number`) — helper note: *"Used to auto-match SMS & UPI alerts."*
  4. **Current Balance (₹)** (`OutlinedTextField`, `KeyboardType.Decimal`, signed/unsigned validation) — live preview caption: *"Opening balance will be set to ₹X based on ₹Y recorded transactions."*
  5. **Primary Account Switch** (`Switch`: *"Use as default Primary Account"*).
  6. **Include in Total Balance Switch** (`Switch`: *"Count in Home Total Balance"*).
- **Secondary Actions** (when editing an existing account):
  - **Merge Into Another Account** -> opens an inline `AlertDialog` picker (per `sheets.md`, never stack two sheets) to select destination account and confirm merge.
  - **Archive / Delete Account** (blocked if transactions exist unless user merges or reassigns first, with clear message).

### 4.3 `TransactionListScreen` & `TransactionAdvancedFilterSheet`
- **Route Update**: [`ScreenRoute.Transactions`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/navigation/ScreenRoute.kt) adds `val initialAccountId: Long? = null`.
- **ViewModel ([`TransactionListViewModel.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/transactions/TransactionListViewModel.kt))**:
  - Add `_selectedAccountId: MutableStateFlow<Long?>` + `accounts: List<Account>` to `TransactionListUiState` & `FilterCriteria` / `ResolvedQueryArgs`.
  - Pass `accountId` into `TransactionPager` / `transactions.sq` filtered queries and `HistorySummary` so Total In / Total Out / Count reflect the filtered bank!
- **UI**:
  - [`TransactionAdvancedFilterSheet.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/transactions/components/TransactionAdvancedFilterSheet.kt): Add `"Bank / Account"` horizontal `FilterChip` selector (`All Accounts`, `HDFC ••4321`, `SBI ••8910`, ...).
  - Active filter indicator chip on `TransactionListScreen` header when `selectedAccountId != null` (with 1-tap `×` clear).
  - [`TransactionItemCard.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/components/TransactionItemCard.kt): Display `transaction.accountName` in the subtitle metadata (e.g., `"UPI · HDFC ••4321 · 2h ago"`), and replace fixed `height(72.dp)` with `defaultMinSize(minHeight = 72.dp)` so large Dynamic Type / `fontScale` text never clips (`layout.md`).

### 4.4 `TransactionDetailScreen` & `EditTransactionDialog`
- **[`TransactionDetailScreen.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/transactions/TransactionDetailScreen.kt)**:
  - Add an `"Account / Bank"` detail card row displaying the resolved `Account` name + `••last4` (or `"Unlinked"`), with a `Change` action opening `EditTransactionDialog` (or inline picker).
- **[`EditTransactionDialog.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/components/EditTransactionDialog.kt)**:
  - Extend signature with `accounts: List<Account> = emptyList()`, `initialAccountId: Long? = null`, and pass `accountId: Long?` back in `onConfirm` / `onAction`.
  - Add a scrollable `"Bank / Account"` `FilterChip` section inside the dialog.
  - Because [`TransactionRepositoryImpl.update`](../shared/src/commonMain/kotlin/com/cashbuddy/data/repository/TransactionRepositoryImpl.kt#L170-L181) already handles cross-account balance delta reversal/application (`oldTx.accountId != transaction.accountId`), changing a transaction's bank atomically updates both banks' balances!

### 4.5 `ReviewScreen` ([`ReviewScreen.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/review/ReviewScreen.kt))
- **Pending Card Account Badge**:
  - Show `Account: HDFC ••4321` (or `Account: Unlinked` in amber tint) on each pending item card.
  - Tapping the account chip opens either a quick account picker menu (`DropdownMenu`) or `EditTransactionDialog` (with account selection) so the user can verify/change the bank **before** tapping `Confirm`.
- **ViewModel (`ReviewViewModel`)**: Observe `AccountRepository.getAll()` into `ReviewUiState.accounts` and support `updateTransactionAccount(txId, accountId)` and full `editAndConfirm(..., accountId)`.

### 4.6 `StatsScreen` ([`StatsScreen.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/stats/StatsScreen.kt) & [`StatsViewModel.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/stats/StatsViewModel.kt))
- **Bank Filter Scope**:
  - Add an optional account filter strip (`All Banks`, `HDFC ••4321`, `SBI ••8910`) below the time period selector. Selecting a bank filters `totalSpent`, `totalIncome`, `categoryBreakdowns`, and insights to that bank.
- **New "Balances & Cashflow by Bank" Card** (when `All Banks` is selected):
  - Lists each active account with:
    - Bank Name + `••last4`
    - Current Balance (`₹54,200`)
    - Period Out / In sub-labels (`Out ₹12,400 · In ₹45,000`) + proportional spend bar (`charts.md`: clean alignment, explicit numeric labels, not color alone).
  - Tapping a bank row filters Stats or drills into `Transactions(initialAccountId = ...)`.

### 4.7 `AddTransactionScreen` ([`AddTransactionScreen.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/addtransaction/AddTransactionScreen.kt))
- **Default Selection**: Default `selectedAccountId` to the account with `isPrimary == true` (falling back to `state.accounts.firstOrNull()`).
- **Chip Enhancement**: Show `acc.name` and live `formatCurrency(acc.balance)` in a subtle caption below the account strip for the currently selected bank, plus a `"+ Add Bank"` chip routing to `AccountsScreen`.

### 4.8 `SettingsScreen` ([`SettingsScreen.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/settings/SettingsScreen.kt) & [`SettingsViewModel.kt`](../shared/src/commonMain/kotlin/com/cashbuddy/presentation/settings/SettingsViewModel.kt))
- **New `"Banks & Accounts"` Row** (inside a dedicated `"Accounts & Banking"` section or top of `"App Customization"`):
  - Shows active count + Primary bank name (e.g., `"3 accounts · Primary: HDFC ••4321"`), tapping navigates to `AccountsScreen`.
- **Toggle**: `"Auto-assign unlinked alerts to Primary Account"` (persists `route_unlinked_to_primary` in `settings.sq`).

---

## 5. Phased Implementation Plan & Verification

| Phase | Deliverables | Key Files |
|---|---|---|
| **Phase 1: Schema, Math & Registry** | `5.sqm` migration, `accounts.sq` + `transactions.sq` queries, `Account` model, `AccountRepositoryImpl`, `CalculateBalanceUseCase`, `AccountManagementUseCases`, `AccountRegistry` primary routing | `5.sqm`, `accounts.sq`, `transactions.sq`, `Account.kt`, `AccountRepositoryImpl.kt`, `DashboardUseCases.kt`, `AccountRegistry.kt` |
| **Phase 2: `AccountsScreen` & Sheet** | `ScreenRoute.Accounts`, `AccountsViewModel`, `AccountsScreen`, Add/Edit/Reconcile `ModalBottomSheet`, Merge `AlertDialog`, Koin DI wiring | `ScreenRoute.kt`, `AccountsViewModel.kt`, `AccountsScreen.kt`, `AppModule.kt`, `CashBuddyApp.kt` |
| **Phase 3: Home, Review, Detail & Edit** | `HomeScreen` bank strip + `BalanceHeaderCard` pill, `EditTransactionDialog` account chips, `TransactionDetailScreen`, `ReviewScreen` account badge/picker, `AddTransactionScreen` primary default | `HomeScreen.kt`, `BalanceHeaderCard.kt`, `EditTransactionDialog.kt`, `TransactionDetailScreen.kt`, `ReviewScreen.kt`, `AddTransactionScreen.kt` |
| **Phase 4: List Filters, Stats & Settings** | `TransactionListScreen` + `TransactionAdvancedFilterSheet` `accountId` filter, `TransactionItemCard` bank subtitle & dynamic height, `StatsScreen` per-bank breakdown, `SettingsScreen` entry + toggle | `TransactionListScreen.kt`, `TransactionAdvancedFilterSheet.kt`, `TransactionItemCard.kt`, `StatsScreen.kt`, `SettingsScreen.kt` |

### Acceptance Criteria (`STE-100`)
- **AC-1 (Opening Balance Math)**: Setting balance to `₹50,000` on an account with `₹3,000` existing debits sets `opening_balance = ₹53,000` and `balance = ₹50,000`. Logging a new `₹500` debit drops `balance` to `₹49,500`, and `recalculateAllBalances()` yields `₹49,500`.
- **AC-2 (Total Active Balance)**: Home `BalanceHeaderCard` matches the exact sum of active accounts where `include_in_total = true` (excluding `CREDIT_CARD` unless user enables `include_in_total`).
- **AC-3 (Migration Safety)**: Upgrading a SQLCipher DB from schema v4 to v5 preserves all existing `accounts` and `transactions`, promotes 1 account to `is_primary = true`, and passes migration tests.
- **AC-4 (Primary Routing Toggle)**: When `route_unlinked_to_primary = true`, a GPay/SmartQ alert without `last4` assigns to the Primary Account; when `false`, it assigns to `"Unlinked"`.
- **AC-5 (User Custom Name Preservation)**: Incoming notifications with `last4 = "4321"` match the user's `"HDFC Savings"` (`XX4321`) account without overwriting its name to `"Bank ••4321"`.
- **AC-6 (Cross-Account Reassignment & Merge)**: Moving a confirmed ₹1,200 debit from `"Unlinked"` to `"HDFC Savings"` increases `"Unlinked"` by ₹1,200 and decreases `"HDFC Savings"` by ₹1,200 atomically; merging deletes `"Unlinked"` with zero orphaned `account_id` foreign keys.
- **AC-7 (No Hardcoded Allowlists & Algo Guard)**: Zero package allowlists added; `.\gradlew.bat :shared:testAndroidHostTest --tests "com.cashbuddy.core.CsvEvaluationTest" --offline --console=plain` and full `:shared:testAndroidHostTest` pass.
- **AC-8 (Apple HIG & Dynamic Scaling)**: No clipped labels at `fontScale = 1.30f`, all interactive elements $\ge 48.\text{dp}$, no stacked sheets, and non-color indicators present on all balances/account badges.

---

## 6. Review Checklist for Sign-Off
Please review and confirm what to keep, adjust, or drop:
1. **Default for alerts without `••last4`** (e.g., GPay / SmartQ): Default to `"Unlinked"` (accurate) vs. default to `Primary Account` (simpler out of the box)?
2. **Credit Cards (`CREDIT_CARD`)**: Keep `include_in_total = false` by default (shown separately as `Card Due`), or subtract from Home Total Active Balance?
3. **Scope**: Keep all 4 phases together or ship Phases 1–3 first and Phase 4 (`StatsScreen` bank breakdown) as a follow-up?
