# CashBuddy (PaisaPal KMP) — Cognitive & Behavioral UX Audit

**Auditor role:** Senior Product Designer / Cognitive UX Researcher  
**Date:** 2026-12-08  
**Input audited:** Compose UI source (`shared/src/commonMain/.../presentation`), `MainActivity` intent/OCR feedback, and `play_store_assets` screenshots (`a.jpeg`–`d.jpeg`). Source code is treated as source of truth; where screenshots disagree with code, it is flagged as a risk.

> **App purpose:** 100% offline, biometric-locked expense tracker that passively captures bank/UPI transactions from notifications, categorises them on-device, and asks the user to review low-confidence entries.  
> **Target user:** Privacy-conscious Indian banking/UPI users (GPay, PhonePe, Paytm, notification-heavy) who want zero-touch expense logging.

---

# Part I — First-Pass Audit

## 1. Executive Summary

**Overall cognitive fluency: 6.5 / 10 — "competent core, uncelebrated magic."**

The app's navigation skeleton is unusually predictable: a floating three-item pill plus a detached add FAB, standard back arrows, modal filter sheets, snackbars with actions, and a deliberate amber "pending review" banner. Visual hierarchy on Home is strong (balance first, then budgets, then review, then activity). However, the experience is pulled down by three systemic issues that repeat on every screen:

1. **Every data screen** uses a bare, centred `CircularProgressIndicator` on an empty background (Home, Transactions, Review, Stats, Budgets, Detail, Accounts, Settings, Add, DataView) — textbook "unoccupied time."
2. **The Review Inbox** — the emotional heart of the product — is the most cognitively overloaded screen in the app, and confirming a transaction gives only a disappearing toast/snackbar with no haptic, no motion, and no reward.
3. **The product's core promise** ("your money logs itself") has no designed Peak and no onboarding moment. First run drops the user into a ₹0.00 dashboard with a permission dialog.

The fixes are mostly cheap (skeletons, haptics, success affordances, progressive disclosure), which makes this a high-ROI audit.

## 2. Summary Scorecard

| Principle | Current Impact | Severity | Quick Fix |
|---|---|---|---|
| 1. Cross-Modal Perception | Negative | High | Haptics on save/confirm/discard + success motion |
| 2. Sensory Habituation | Negative | High | De-duplicate manage links, kill toast spam, add Review badge |
| 3. Predictive Processing | Mixed | High | One-tap review decision, visible edit affordance, labelled nav, explain disabled Save |
| 4. Occupied vs. Unoccupied Time | Negative | Critical | Skeletons on all 10 screens, optimistic save, biometric splash, OCR progress |
| 5. Hick's Law | Negative | Critical | Progressive disclosure on Review + Add; collapse filters |
| 6. Peak-End Rule | Missing | High | Design a "captured for you" peak + a summary end-state |

## 3. Detailed Findings

### 1. Cross-Modal Perception

**Current state**

- The app is almost entirely silent and, outside the numpad and settings reordering, static to the touch. Haptics exist in exactly two places: `CustomNumpad.kt:62` (`HapticFeedbackType.TextHandleMove` on each digit) and `ReorderableNavOrderList.kt:78,94` (`LongPress` on drag start, `TextHandleMove` on move). The numpad uses a "text cursor move" tick, not a keypad-specific `CONFIRM`/`CLOCK_TICK`, so pressing "9" feels like scrubbing text.
- Motion exists but is decorative, not confirmatory:
  - Balance count-up (`BalanceHeaderCard.kt:289-292`, tween 600 ms)
  - Pie-chart sweep (`CategoryPieChart.kt:48`)
  - Budget progress (`BudgetCard.kt:70`)
  - 200 ms nav tint/background (`CashBuddyBottomBar.kt:160-176`)
  - Top/bottom bar fade + slide (`CashBuddyApp.kt:173-177`, `438-443`)
- No sound anywhere. For a finance app this is defensible, but it leaves touch as the only redundant channel — and that channel is underused.
- Save has **no cross-modal confirmation at all**: `AddTransactionViewModel` emits a bare `Unit` (`AddTransactionViewModel.kt:286`) and `AddTransactionScreen.kt:169-173` immediately pops the screen. No haptic, no success checkmark, no snackbar, no animation.
- Review decisions are snackbar-only ("Transaction confirmed", "Transaction discarded", "Confirmed N high-confidence transactions" — `ReviewViewModel.kt:151-198`), and the card simply vanishes from the `LazyColumn` with no exit animation. Toast feedback for share/OCR flows (`MainActivity.kt:280-313`) is the only "success" language in the app.
- Colour semantics are inconsistent across channels: a DEBIT amount is plain `onSurface` in Review (`ReviewScreen.kt:411`) and white in the add screen, while the same "money leaving" concept is `DangerRed` in the balance header.

**Friction / blind spots**

- The single most executed action in a review-based app (Confirm) produces the least sensory feedback. Users cannot tell "did my tap register?" — especially because the card disappears and the next card jumps up.
- Using `TextHandleMove` for keypad presses creates a subtle sensory mismatch: it reads as text editing, not numeric entry, undermining the "solid keypad" mental model the oversized custom numpad is trying to build.
- Silent save is a trust killer in a finance app: the user has entered money data and the app's response is to navigate away as if nothing happened.
- No auditory/visual redundancy for destructive actions (Discard) beyond a red button and a dialog.

**Actionable fix**

- Add a centralised `FeedbackController` (expect/actual) with three events: tap (light), success (`CONFIRM`), destructive (`REJECT`). Wire:
  - **Save success:** `CONFIRM` haptic + a 250 ms checkmark scale-in overlay on the Save button + snackbar "Saved — ₹X at Merchant" with Undo, *then* pop.
  - **Review Confirm:** `CONFIRM` haptic + card exit animation (fade + shrink) and a tiny check overlay; keep snackbar only for errors/undo.
  - **Discard:** `REJECT` haptic + undo snackbar.
- Replace `TextHandleMove` in `CustomNumpad` with `HapticFeedbackType.CONFIRM` (or a longer tick) so digits feel mechanical.
- Align colour semantics: DEBIT = danger/neutral-with-minus consistently; never render a debit amount as white while the balance card renders negative balances in red.
- Keep sound off by default but add a settings toggle later if retention data justifies it.

---

### 2. Sensory Habituation

**Current state**

- Home leans on stacked identical full-width cards (`HomeScreen.kt:203-263` Budgets promo, `265-328` Review banner). The Budgets promo is **always** present, even for users who never create a budget, so it reads as an ad and becomes wallpaper.
- "Review pending" uses `WarningAmber` at 12% tint (`HomeScreen.kt:273-275`) with the warning icon — good — but amber is also used for credit-card "Due" amounts (`HomeScreen.kt:461`) and budget warnings, so the colour's urgency is diluted by reuse.
- Review flow spams a snackbar for **every** row: confirm, discard, batch-confirm, edit-confirm (`ReviewViewModel.kt:151-198`). On a 10-item inbox that is up to 10 toasts covering the bottom bar.
- Navigation entry points are duplicated: the balance card says "Manage ›" (`HomeScreen.kt:175-177`), the bank strip header has a "Manage" action (`374-379`), and the strip itself ends with a "Manage" chip (`470-505`).
- Settings (`c.jpeg`) is a wall of same-weight full-width buttons (Personalization, Export, Reset) — three purple/outlined CTAs stacked, so the destructive Reset is visually habituated alongside benign actions.
- Zero badges/dots on the nav pill (`CashBuddyBottomBar.kt`) even though a pending-review count exists; the only signal is a Home banner that scrolls away and a top-bar health shield (`CashBuddyApp.kt:182-184`).

**Friction / blind spots**

- The Budgets card competes with the review banner for the same "second slot" and steals attention from the only action that needs the user (reviewing).
- Snackbar-per-row trains users to swipe toasts away without reading, exactly when the toast might say "duplicate skipped" or "confirmed."
- Three "Manage" affordances on one screen create noise without adding paths.
- Because there is no badge on the Review entry, users who scroll past the banner have no persistent cue that money is waiting for them.

**Actionable fix**

- Make the Budgets promo conditional and single-purpose: show it only when (a) no budget exists **and** (b) `unreviewedCount == 0`; otherwise replace it with a compact "Spent this period vs budget" metric row.
- Reserve amber exclusively for "needs action" (review) and switch credit-card due to a separate semantic token (e.g., `DueAmber` vs `AlertAmber` with distinct chroma/value). Use a count badge on the Review banner and a dot badge on Home nav.
- Collapse review feedback: one aggregated snackbar at the end of a batch ("5 confirmed, 1 discarded — Undo") instead of per-row toasts; show inline row state (check/cross) during the transition.
- Remove the duplicate "Manage" chip inside the bank strip or the header action; keep one.
- Visually separate destructive settings (Reset Training Data) with spacing, label weight, and a different container, not just red text.
- Add a persistent review-count badge in nav so the entry doesn't rely on an easily tuned-out banner.

---

### 3. Predictive Processing

**Current state**

- Strong convention adherence: FAB for the primary create action, bottom-sheet filters, back-arrow + Esc/back handling, snackbar with action for detected UPI refs (`CashBuddyApp.kt:134-150` — "Log it" action), modal biometric prompt, and a well-formed empty state with a single CTA (`HomeScreen.kt:340-349`).
- The review banner is an effective, deliberate pattern break: amber, warning icon, "Review" CTA — it interrupts the neutral surface hierarchy at the right moment.
- Add transaction's Expense/Income segmented toggle (`AddTransactionScreen.kt:216-260`) and the oversized hero amount (`263-294`) are familiar fintech patterns and read instantly.
- **But** the bottom nav in code is a non-standard floating pill with three **icon-only** items (`CashBuddyBottomBar.kt:106-149`), while the Play Store screenshots show a conventional five-tab **labelled** bar (Home/History/+/Stats/Settings). This is a prediction-error bomb: the installed app won't match the expectation the store listings set, and icon-only nav without labels increases recall cost.
- **Hidden gesture:** editing a transaction in the list requires a **long press** (`TransactionListScreen.kt:86-88`, `onLongClick`) with no visible affordance.
- **Silent disabled state:** Save is disabled until `amount > 0` AND an account resolves (`AddTransactionScreen.kt:548,578`) with no inline explanation.
- Review card packs Reject/Edit/Confirm + category chips + account chips + payment chips + a loan checkbox into one surface (`ReviewScreen.kt:477-713`); the confirm action gets one-third of the bottom row and competes with 15+ other tappables.

**Friction / blind spots**

- Marketing screenshots do not match in-app navigation. First-session users who saw the store page will look for "Settings" in the nav and instead find a three-item pill plus a top-bar gear.
- Long-press-to-edit is invisible; most users will tap into Detail, then hunt for edit (which exists there as an icon button — `TransactionDetailScreen.kt:152` — inconsistently).
- Icon-only nav with 48 dp circular targets inside a 64 dp pill is visually clean but semantically thin; Home/History/Stats glyphs are not self-evident without labels, and the detachable FAB reads as a fourth nav item.
- A disabled Save with no reason violates predictive processing: the user must reverse-engineer the dependency (amount? account? both?).

**Actionable fix**

- Either restore the labelled five-tab bar from the screenshots, or explicitly add labels to the three-item pill. Match store assets to shipping code before release — this is a trust/comprehension issue, not just aesthetics.
- Add an overflow/menu affordance or a visible "Edit" swipe action on list rows; keep long-press as a shortcut, not the only path.
- Add helper text under the disabled Save ("Enter an amount to save" vs "Add an account to save") and keep the button visibly enabled-but-validated when it can guide the user.
- Give Review ONE dominant primary (Confirm) with Edit/Discard in an overflow or as secondary icon buttons; put category/account/payment behind an expandable "Details" row. Re-establish a predictable "confirm = big green button" model.
- Add a one-time cap on the permission dialog: explain why notification access is requested **before** the OS jump (currently an `AlertDialog` on launch, `MainActivity.kt:493-506`), and treat "Later" as a recoverable state with a persistent Home prompt rather than a dead end.

---

### 4. Occupied vs. Unoccupied Time

**Current state**

Dead-wait inventory (all centred spinner on blank background):

| Screen | Location |
|---|---|
| Home | `HomeScreen.kt:149-157` |
| Transactions | `TransactionListScreen.kt:96-104` |
| Review Inbox | `ReviewScreen.kt:138-146` |
| Add Transaction | `AddTransactionScreen.kt:176-184` |
| Stats | `StatsScreen.kt:210` |
| Budgets | `BudgetListScreen.kt:213` |
| Budget drilldown | `BudgetDrilldownScreen.kt:186` |
| Detail | `TransactionDetailScreen.kt:117` |
| Accounts | `AccountsScreen.kt:152` |
| Settings | `SettingsScreen.kt:99` |
| DataView | `DataViewScreen.kt:136` |
| DebugLog | `DebugLogScreen.kt:276` (acceptable, dev-only) |

- Because the database is local (SQLDelight + SQLCipher), most of these waits are tens of milliseconds. The spinner therefore flashes on screen — "latency theatre" that reads as jank rather than loading.
- Save is a two-stage wait: button spinner (`AddTransactionScreen.kt:588-593`) then pop to Home, whose ViewModel reloads into the **same** full-screen spinner (`HomeScreen.kt:149`). The user pays the wait twice and sees the previous screen's content disappear.
- Screenshot/OCR share flow sets `currentNavigationRoute = "review_inbox"` and runs OCR on `Dispatchers.IO` (`MainActivity.kt:355-385`) with **no progress UI** — only a Toast when finished. OCR can take seconds; during that time the user sees the Review screen's spinner with no "reading your screenshot…" copy.
- Biometric unlock: while `authState == LOADING` the app renders an **empty Box** (`MainActivity.kt:155-161`). On cold start this is a blank black screen before the lock UI or dashboard appears.
- Pagination is the one place with good progressive feedback: a small inline spinner at the list bottom (`TransactionListScreen.kt:193-208`).

**Friction / blind spots**

- Blank spinners destroy perceived performance and erase the "instant, local, private" value proposition — the app feels like it is calling a server.
- Flashing spinners also cause layout shift and make filters/navigation feel slower than they are.
- The post-save reload spinner is the worst offender: the user just committed data and receives a blank wait instead of confirmation (compounds Principle 1's missing success feedback).
- OCR processing has zero progress or reassurance; if it fails, the user only learns via a Toast that may be missed while the share sheet dismisses.
- Cold-start blank box before biometric prompt reads as a crash on slower devices.

**Actionable fix**

- Replace full-screen spinners with content-shaped skeletons:
  - Home: skeleton balance card + 3 transaction rows.
  - Transactions: skeleton search bar + 3 filter chips + 5 rows.
  - Review: 2 skeleton review cards.
  - Stats: skeleton donut + summary rows.
  - Use a 1200 ms shimmer; do not block layout.
- Add a 150–200 ms delay before showing any loader (so fast local reads never flash a spinner), or better, keep previous content visible ("stale-while-revalidate") and overlay a slim top progress line (`LinearProgressIndicator`), as `DebugLogScreen.kt:769` already demonstrates.
- Make save optimistic: insert the row into Home's flow immediately, animate it into the list, and show the success overlay **before** the DB round-trip completes; roll back on failure.
- OCR flow: navigate to Review immediately and show a persistent inline "Reading screenshot 1 of 2…" progress row at the top of the inbox; replace Toast with in-context status. If OCR fails, show a retry card, not a toast.
- Biometric: render a branded splash (logo + "Unlocking locally…") instead of a blank Box; keep it until auth resolves. Hide content with `FLAG_SECURE` as today (release builds, `MainActivity.kt:84-88`).

---

### 5. Hick's Law

**Current state**

- **Home above-the-fold:** top bar (logo, health shield, settings gear), balance card (visibility toggle + "Manage ›" + 2 metric cards), optional budget card, optional review banner, optional "Your Banks" strip (+ "Manage" chip), "Today's Activity" + "See All", transaction list, floating 3-nav pill, FAB. Roughly 10–12 competing targets before the first scroll, with at least 3 navigating to the same Accounts screen.
- **Review Inbox card** (`ReviewScreen.kt:396-715`): per card = 3 buttons, 5 generic + N custom category chips, N account chips (when >1), 3 payment-method chips, 1 loan checkbox, 1 raw-text block, 1 confidence indicator. Above the list: 3 confidence filter chips + a full-width "Confirm all high-confidence" button. A 6-item inbox presents ~100 tappable targets. This is the single worst decision bottleneck and it sits in the highest-anxiety moment (verifying money).
- **Add Transaction** (`AddTransactionScreen.kt`): Expense/Income toggle, hero amount, up to 6 frequent-amount chips, 12-key numpad, merchant field, up to ~6 recent-merchant chips, ~5–8 category chips, 3 payment chips, loan checkbox, N account chips, notes field, Save = 5 decision groups and 35+ tappables on one scroll.
- **Transaction list** (`TransactionListScreen.kt:118-151`): title, search field, filter button, 6 period chips + 3 type chips (`TransactionFiltersSection.kt:48,76-86`), summary banner, then rows with tap + hidden long-press.
- **Settings:** long single-scroll with Automation, Security, Learning, Data Management, Diagnostics sections + three stacked primary-weight buttons in the Learning block (`c.jpeg`).
- Good counter-examples: bottom bar = 3 nav + 1 FAB (4 targets); detail screen = Edit + Delete + back (3 targets).

**Friction / blind spots**

- The Review card asks the user to make six category/account/payment/loan decisions before they can accept ONE parsed transaction. For 85%+ confidence transactions this is wasted labour and the main cause of inbox abandonment.
- Add Transaction's category row and account row both scroll horizontally off-screen, so users cannot see how many hidden options exist and may not reach Save-relevant fields.
- Six period chips + three type chips + a filter sheet + a summary banner duplicate the same "narrow the list" job in four places.
- Repeated "Manage Accounts" entries inflate Home's choice count without adding capability.
- Batch-confirm exists (good) but is conditional on filter ≠ 0.85 and is visually equal to the filter chips, so it is easy to miss.

**Actionable fix**

- **Review:** default to a "triage" layout — large Confirm (primary, ~60% width), Discard (icon), Edit (icon); collapse Category/Account/Payment/Loan into a one-line summary chip row ("Food & Dining · HDFC · UPI") that expands into full pickers on tap. Auto-hide account/payment pickers when there is only one account or parser confidence ≥ 0.85.
- Make "Confirm all high-confidence" a sticky, high-contrast bar at the bottom of the inbox (thumb reach) rather than a button in the scroll.
- **Add Transaction:** show Category and Account as two compact summary rows with chevrons that open a sheet, instead of always-expanded horizontal chip rows. Limit visible frequent amounts to 3 and recent merchants to 3.
- **Transactions:** collapse period + type into a single "Filters: This Month · All" chip that opens the existing advanced sheet; keep only active filter chips visible. Remove the duplicate summary banner or merge it into the header.
- **Home:** delete the extra "Manage" affordances; keep one entry in the balance card.
- **Settings:** group into an expandable "Advanced" section and give Reset its own danger zone separated by whitespace and a confirm dialog.

---

### 6. Peak-End Rule (Peak and Low)

**Current state**

- **PEAK candidates:**
  - Home balance count-up + gradient header (`BalanceHeaderCard.kt:82-166`) — the most "premium" moment.
  - Stats donut sweep + category bars (`CategoryPieChart.kt:48`, `StatsScreen.kt:410,622`) — satisfying, but post-hoc.
  - Batch-confirm high-confidence transactions — efficient, but delivered as a mundane purple button + snackbar (`ReviewScreen.kt:264-287`).
  - None is the product's actual hero moment: "a bank notification just became a clean expense without you doing anything." That moment is invisible — it happens in a background listener, and on share/OCR it is announced only by a Toast (`MainActivity.kt:274-292`).
- **LOW / TROUGH candidates:**
  - First launch: ₹0.00 balance, empty state, and an OS-style permission `AlertDialog` (`MainActivity.kt:493-506`) before any onboarding or value demonstration — highest drop-off risk.
  - Review Inbox overload (see Hick's Law) — the most work where trust is lowest.
  - Black/blank loading box before biometric unlock (`MainActivity.kt:155-161`) — a cold, uncertain first impression.
  - Save → pop → blank Home spinner (`AddTransactionScreen.kt:169-173` + `HomeScreen.kt:149-157`) — silent, unrewarding ending to data entry.
  - Discard uses a destructive-red confirm and then a transient snackbar; no undo. Accidental loss is possible and irreversible.
- **END states:**
  - Review flow: confirming the last card reveals the "You're all caught up" empty state (`ReviewScreen.kt:290-297`) — the one well-designed ending (check icon, positive copy). It is reached only after the overloaded cards, so the end is strong but the peak before it is weak.
  - Add transaction: ends on Home with no confirmation — weak, ambiguous ending.
  - Session locked by biometric timeout: ends on a hard block screen with utilitarian copy (`MainActivity.kt:183-219`) — no reassurance about local privacy ("Your data never left this device").
  - Share/OCR: ends with a Toast over whatever screen the user came from — easy to miss, no emotional close.

**Friction / blind spots**

- The strongest emotional payoff (auto-capture) is delivered with the weakest feedback (background silence or a Toast). The experience peaks at a decorative balance animation rather than at the product's value.
- The most work-heavy screen (Review) is also where the app asks for trust without giving any reward or reassurance.
- Endings are anticlimactic: silent save, transient toast, hard lock.
- First-run "Peak" is negative (empty data + permission wall), which anchors the whole relationship.

**Actionable fix**

- Design an explicit capture Peak: when a notification is auto-logged, show a one-line non-blocking in-app banner ("Swiggy ₹240 logged to Food & Dining") with a subtle success haptic and a one-tap "Wrong? Fix". For share/OCR, replace the Toast with an in-inbox status card that resolves into the parsed row with a check animation.
- **First-run:** replace the launch permission dialog with a 3-step, value-first onboarding:
  1. "CashBuddy reads bank/UPI notifications on-device — never the internet."
  2. Permission request with context.
  3. A live sample of a parsed transaction they can confirm.
  Move the permission to the moment of demonstrated value; keep "Later" recoverable via a persistent Home card.
- End the manual-add flow on a success state, not on Home: a brief full-card confirmation ("Added ₹240 — Food & Dining") with the new balance delta and Undo, then return. If returning to Home, animate the new row in and flash the section header.
- End the review session with a summary card after the last item ("5 logged this session — ₹2,140 tracked — all on-device") instead of jumping to a generic empty state. Convert the empty state into an achievement.
- On biometric lock, add reassurance copy ("Locked for your privacy — your data has never left this phone") and show the brand mark while unlocking.
- Add Undo to discard (5 s snackbar action) to remove the trough of accidental data loss.

## 4. Priority Roadmap (Impact / Effort)

### P0 — do first (days, high impact)

1. Skeletons + stale-while-revalidate on Home, Transactions, Review, Stats; splash instead of blank Box during biometric load. *(Principle 4)*
2. Success feedback for save and review confirm: haptic + check overlay + aggregated snackbar with Undo; card exit animation. *(Principle 1)*
3. Progressive disclosure on Review card (collapse pickers) and one dominant Confirm; sticky batch-confirm bar. *(Principle 5)*
4. Align shipping nav with store screenshots (labels). *(Principle 3)*

### P1 — next (1–2 weeks)

5. Value-first onboarding + recoverable permission flow. *(Principles 3, 6)*
6. Conditional Budgets card; single Manage entry; review badge. *(Principle 2)*
7. Optimistic save + OCR in-context progress. *(Principles 4, 6)*
8. Collapse Transaction filters into one chip + sheet. *(Principle 5)*

### P2 — polish

9. Numpad haptic token fix; consistent debit/danger colour. *(Principle 1)*
10. Review session summary "end" card + biometric reassurance. *(Principle 6)*
11. Settings danger-zone separation. *(Principle 2)*

## 5. Reference Index

- `shared/.../presentation/CashBuddyApp.kt:134-150,173-177,438-443`
- `shared/.../presentation/home/HomeScreen.kt:149-157,175-177,203-263,265-328,340-349,374-379,461,470-505`
- `shared/.../presentation/components/BalanceHeaderCard.kt:82-166,289-292`
- `shared/.../presentation/components/CashBuddyBottomBar.kt:59-62,106-149,160-176`
- `shared/.../presentation/components/CustomNumpad.kt:62`
- `shared/.../presentation/review/ReviewScreen.kt:126-132,138-146,240-297,396-715`
- `shared/.../presentation/review/ReviewViewModel.kt:151-198`
- `shared/.../presentation/addtransaction/AddTransactionScreen.kt:169-184,216-260,296-345,347-394,397-604`
- `shared/.../presentation/addtransaction/AddTransactionViewModel.kt:284-290`
- `shared/.../presentation/transactions/TransactionListScreen.kt:86-88,96-104,118-151,193-208`
- `shared/.../presentation/transactions/components/TransactionFiltersSection.kt:48,76-86`
- `shared/.../presentation/settings/components/ReorderableNavOrderList.kt:78,94`
- `shared/.../presentation/debug/DebugLogScreen.kt:769`
- `androidApp/.../MainActivity.kt:84-88,155-161,183-219,280-313,355-385,471-506`

**Store assets:** `play_store_assets/a.jpeg` (Home — masked balance, empty state), `b.jpeg` (Stats — donut), `c.jpeg` (Settings — stacked CTAs), `d.jpeg` (Add Transaction — numpad + chips).

> **Note:** Store screenshots show a five-tab labelled bottom bar; code renders a three-item icon-only floating pill + FAB. Reconcile before release.

---

# Part II — Second-Pass Audit: Memory, Motivation, Motor Control, Ownership

> **Scope note:** This pass deliberately avoids restating Pass I's perception/latency findings (full-screen spinners, haptics, snackbar volume, review overload as a raw choice count, nav mismatch). Where a theme overlaps, only the **new** mechanism is analysed: chunk boundaries, positional priority, motivational framing, motor targets, and psychological ownership. Code is the source of truth.

## 1. Executive Summary

The app's micro-copy is already more behaviourally literate than most finance apps — budgets are framed as "Exceeded by / Projected over / Approaching limit" (`BudgetCard.kt:78-87`), anomalies say "higher than usual" with an "It's mine" action (`AndroidAnomalyNotifier.kt:80-110`), and the review queue exposes an open loop via "N Pending Review" (`strings.xml:86`).

The problem is that these strong ingredients are not wired into a coherent motivational system:

- The Review Inbox is an eight-group flat card with no chunk boundaries and sub-48 dp chips.
- The pending count never becomes a "3 of 8" goal gradient or a nav badge.
- The app's richest ownership surface (rename app, reorder nav, custom categories) is buried in Settings instead of being used during onboarding.
- The most consequential destructive actions — Discard, Delete All, Reset Learning — are permanent with no export-first nudge or Undo.
- The biometric screen frames security as a punishment rather than protection.

**Bottom line:** cognitive *fluency* is good; cognitive *momentum and ownership* are the next frontier.

## 2. Summary Scorecard

| Principle | Current Impact | Severity | Quick Fix |
|---|---|---|---|
| 1. Miller's Law (Chunking) | Negative | High | Sub-group Review card; split Settings into 3 top-level groups |
| 2. Serial Position | Negative | High | Put Review in nav (2nd slot) + badge; reorder Settings |
| 3. Von Restorff (Isolation) | Negative | High | De-duplicate greens; separate Delete from Save |
| 4. Zeigarnik / Endowed Progress | Positive | Medium | Add "x of y" + pre-completed onboarding steps |
| 5. Goal-Gradient | Missing | High | Surface existing pacing data; "3 left — almost there" |
| 6. Labor Illusion | Missing | Medium | Stepwise parse/OCR/train copy + on-device proof |
| 7. Fitts's Law | Negative | High | 48 dp chip targets; move destructive away from primary |
| 8. Jakob's Law | Negative | Medium | Kill hidden long-presses; theme the launch dialog |
| 9. Loss Aversion | Negative | High | Undo buffer + export-before-delete + protective lock copy |
| 10. IKEA Effect | Positive | Medium | Move customisation into first-run; show "learned" moments |

## 3. Detailed Breakdown

### 1. Miller's Law (Chunking)

**Current state**

- **Settings** is one flat `LazyColumn` of **eight** stacked sections with no higher-order grouping: App Customization, Diagnostics, Automation, Security, Learning, Data Management, Developer, About (`SettingsScreen.kt:132-222`). Each section is itself a card with 3–7 controls. `AppCustomizationSection` alone holds app name, subtitle, logo toggle, a three-row drag-reorder list, "Manage Categories", "Manage Accounts", and "Reset" (`AppCustomizationSection.kt:89-190,211-217,325`) — seven controls with no sub-headings.
- **Review card** (`ReviewScreen.kt:428-713`) is eight conceptual groups — amount + confidence, merchant/source, raw text, category, account, payment method, loan checkbox, actions — but they are separated only by 6–10 dp spacers. Category/Account/Payment each get a `labelMedium` caption, yet there is no card-within-card, divider, numbering, or "optional" affordance, so the card reads as one continuous wall rather than three scannable decisions.
- **DataView** (`DataViewScreen.kt:152-203`) and each `RawSampleCard` stack five metadata fields (merchant, amount, raw text, type, source) per row without prioritisation. **PersonalizationDashboard** (`PersonalizationDashboardScreen.kt:216-321`) co-locates raw-sample and correction counters, three CTAs, and a recent-corrections list.
- Positive chunking exemplars that should set the pattern:
  - `BudgetList` uses explicit `SectionHeader` items (global → category → unbudgeted, `BudgetListScreen.kt:238-279`).
  - `Stats` uses one hero donut, then a three-card summary, then a category section (`StatsScreen.kt`).
  - `TransactionDetail` is a clean field-by-field stack with Edit then Delete (`TransactionDetailScreen.kt:339-380`).
- Review's category row can exceed seven chips while the account row adds N more and payment adds three (`ReviewScreen.kt:490-586`); the flat horizontal scroll hides the count, so working memory cannot estimate "how many choices".

**Friction / blind spots**

- Eight settings sections × 3–7 controls ≈ 35 controls in one scroll with no "Essentials vs Advanced" boundary; users hunting for biometrics scroll past customisation and diagnostics first.
- The Review card's absence of chunk boundaries means the user must hold "which chip row is category vs account vs payment" in memory while scrolling a horizontally clipped row — classic working-memory failure.
- Long horizontal chip rows violate chunking twice: too many items and no visible inventory (off-screen items are invisible).
- Personalization mixes explanation, metrics, three actions, and history in one non-sectioned scroll, so "what should I do here?" is ambiguous.

**Actionable fix**

- **Settings:** introduce three top-level groups with sticky headers:
  - **Essentials:** Notification access, Security/Biometric, Automation.
  - **Personalisation:** App customisation, Categories, Learning.
  - **Data & About:** Data management, Developer, About, Legal.
  - Collapse Advanced (Developer) behind a disclosure row.
- **Review:** split the card into two visual zones with a divider:
  - "What was captured" (amount, merchant, source, raw text, confidence).
  - "Check the details" (category/account/payment/loan as a single collapsible summary row).
  - Cap visible category chips at 5 + "More" and account chips at 3.
- Add an "Optional" or "Advanced" tag to loan/payment so users know they can confirm without touching them.
- **DataView / Personalization:** add section headers ("Learned rules", "Raw alerts", "Recent corrections") and make the primary action ("Train now") the only filled button; demote export/reset to text actions.

---

### 2. Serial Position Effect (Primacy & Recency)

**Current state**

- Bottom nav default order is `"home,stats,history"` (`UserSettings.kt:23`). Home first is correct primacy; History last is defensible recency ("what did I just spend?"). But the highest-frequency recurring task — **Review Inbox** — has **no nav slot at all**. Its only in-app entry is a banner that sits third on Home, after the balance card and the always-on Budgets promo (`HomeScreen.kt:203-328`), or a remote notification tap.
- Home content order: Balance → Budgets promo → optional Review banner → "Recent Transactions" (`HomeScreen.kt:171-361`). Primacy is spent on a static promo; the time-sensitive task is in the middle.
- Settings order: App Customization first, Diagnostics second, then Automation, Security (biometric lock), Learning, Data Management, Developer, About (`SettingsScreen.kt:132-222`). The single most trust-critical control ("Require fingerprint / face unlock") is fourth; the least-frequently-used (rename the app) is first.
- Destructive `Clear All Data` is correctly the **last** control inside Data Management (`DataManagementSection.kt:132-146`) and Delete appears after Edit in `TransactionDetail` (339-380) — good recency for danger. But "Reset Everything" sits mid-scroll inside the Learning section (`LearningSection.kt:160-173`) and a "Reset" `TextButton` sits in the App Customization header at the very **top** (`AppCustomizationSection.kt:99-109`) — a destructive action in the primacy slot.
- Budget list gets this right: global budget first, category budgets next, unbudgeted spending last (`BudgetListScreen.kt:238-279`) — important first, edge-case last.

**Friction / blind spots**

- The product's core loop (capture → review) lacks positional priority in navigation. Users who never scroll the Home middle may never discover the inbox unless a notification interrupts them.
- Settings' first slot is spent on a vanity feature while security is buried; the first item also anchors the mental model ("this app is mostly about theming"), which is the wrong first impression for a privacy app.
- The top-of-settings "Reset" (customization) is easy to hit while scanning and wipes nav order/name without an export or confirm-hold pattern.
- Review list ordering is insertion-ordered; there is no "most recent / highest amount / lowest confidence" grouping at the ends, so the first and last cards are arbitrary from a risk standpoint.

**Actionable fix**

- Add Review to the nav as the **second** item with a count badge, or replace Stats in the middle if nav must stay at three. Primacy = Home, second = Review (when count > 0), recency = History.
- Reorder Settings to: Security → Automation → Diagnostics → App customization → Learning → Data → Developer → About; move "Reset customization" into a danger zone or behind a long-press/confirm.
- Sort the Review queue with a deliberate rule and label it: e.g., lowest confidence first (risk), highest amount last (recency of anxiety). Show a "Priority" chip explaining the order.
- Move the Review banner above the Budgets promo on Home (or replace the promo entirely when `unreviewed > 0`) so the first actionable card is the time-sensitive one.

---

### 3. Von Restorff Effect (Isolation)

**Current state**

- Strong isolation already exists in the core loop: Confirm is the only filled green button (`ReviewScreen.kt:689-711`), Discard is a red outline (`637-661`), the Add FAB is the only circular element (`CashBuddyBottomBar.kt:134-149`), and the Stats donut is the lone hero (`StatsScreen.kt`).
- But isolation breaks down when two "primary" greens appear together: the batch "Quick Confirm All (N)" button is the same emerald filled style as each card's Confirm (`ReviewScreen.kt:264-287` vs `689-711`). When high-confidence items exist, the screen shows a green "confirm all" plus green "confirm" buttons — neither reads as THE action.
- Selected chips rely on a 0.22–0.25 alpha tint with no border, checkmark, or elevation (`ReviewScreen.kt:493-507`; `AddTransactionScreen.kt:413-428`; account chips `501-516`) — on a dark surface this is a low-contrast state that does not isolate the current choice.
- `BudgetEditSheet` renders Delete and Save as equal-weight, equal-height buttons in one `Row` with a 12 dp gap (`BudgetEditSheet.kt` action row). A destructive action and the primary commit share identical visual rank.
- `DataManagementSection` stacks four full-width `OutlinedButton`s — Export, Import, Clean Duplicates, Undo — that are visually identical (`DataManagementSection.kt:69-129`) before a red filled Delete All. Repetition makes the useful actions blend; only danger is isolated.
- `ManageCategories` rows place a 36 dp red trash icon directly beside a 36 dp edit icon (`ManageCategoriesScreen.kt:379-401`); the destructive action is always visible in every row, so it loses warning salience through sheer frequency.
- Positive: "Inbox Zero" uses a lone check icon and is the most isolated success state in the app (`ReviewScreen.kt:290-297`).

**Friction / blind spots**

- Two co-equal green CTAs create a "which confirm?" moment precisely for the users who trust auto-categorization least.
- Subtle tint-only selection increases mis-taps in the Review card, which then get committed by the big green Confirm — an isolation failure that becomes a data-quality failure.
- Equal-weight Delete/Save in the budget sheet invites accidental deletion and dilutes the commit action.
- Repeated identical outlined rows train users to scan past all four data actions, including "Undo Merge", which is time-sensitive.

**Actionable fix**

- Reserve filled emerald for exactly one element per viewport:
  - If the batch bar is visible, make it filled and render per-card Confirm as a tonal button.
  - When the batch bar is absent, per-card Confirm is filled.
  - Alternatively keep both green but give the batch bar a distinct shape (full-width sticky bar) and an icon count.
- Add a check icon + 2 dp border to the selected chip state (not just tint).
- **Budget sheet:** Delete becomes a text button in a separate "Danger" row below the Save row, with a trash icon and a confirm sheet. Never same-row, same-size as Save.
- **Data Management:** group the four utility actions into a 2×2 grid of compact buttons or make Export the only filled/primary button ("Export backup"), with Import/Clean/Undo as text rows. Keep Delete All isolated at the bottom.
- **ManageCategories:** reveal delete via swipe or an overflow menu instead of an always-visible red icon beside edit; or require a confirm dialog with the category name (already present at 245-275, so just hide the icon).

---

### 4. Zeigarnik Effect & Endowed Progress

**Current state**

- **Positive open loop:** "N Pending Review" is shown in the Review header (`ReviewScreen.kt:217-230`), on the Home banner (`HomeScreen.kt:266-328`), and per-filter counts ("All (N)", "High (N)") (`ReviewScreen.kt:246-260`). The count decrements as items are handled — a real Zeigarnik pull.
- **Positive endowed progress:** the app auto-seeds default categories and accounts on launch (`MainActivity.kt:124-125`), so a new user already owns a populated workspace. This is a free head start that is never acknowledged in UI copy.
- **Positive learning assets:** "760 Raw Samples / 14 User Corrections" (`LearningSection.kt:91-120`; `PersonalizationDashboardScreen.kt:216-217`) give a sense of accumulating value, and "Inbox Zero" (`strings.xml:189-190`) is a clear completion state.
- **Missing:** the review count is a raw number, not a goal ("3 of 8", "3 left", "% reviewed this week"); there is no session progress indicator; the nav has no badge so the loop disappears when the user leaves Home; there is no onboarding sequence at all (first run is an empty dashboard plus a notification-access dialog).
- **Missing:** budget creation is a single bottom sheet (`BudgetEditSheet.kt`) with no sense of "step 1 of 2" or pre-filled suggestion, so the task has no momentum frame and no endowed start.

**Friction / blind spots**

- A static count does not communicate proximity to completion; users cannot tell if clearing the inbox is a 30-second or 10-minute job.
- Because the only persistent cue is a Home banner, the open loop is visually closed the moment the user navigates to Stats or History.
- The strongest endowed-progress asset (seeded 12+ categories, default account) is invisible; new users may create duplicates or assume the app is empty.
- First-run provides no completed step, so the user starts at 0% with a permission wall — the opposite of endowed progress.

**Actionable fix**

- Replace the raw count with goal framing in the header: "3 of 8 reviewed — 5 left" plus a thin progress bar that fills as cards are handled; show a completion card at the end ("8 of 8 — inbox zero").
- Add a nav badge (dot + number) on the Review destination so the open loop persists across screens.
- **Onboarding:** three steps with the first pre-completed ("We loaded 14 categories and 1 account for you — edit anytime"), the second granting notification access, the third showing a sample transaction they confirm. This converts seeded data into endowed progress.
- **Budget creation:** pre-select the top-spend category and show a suggested amount derived from last month ("Suggested: ₹6,000 — based on your last 30 days"), reducing the blank-page effect and giving a step-1 head start.
- **Personalization:** frame counts as a journey ("14 corrections taught CashBuddy 9 merchant rules") and show the next milestone ("4 more to unlock Swiggy auto-categorization") — Zeigarnik applied to learning, not just review.

---

### 5. Goal-Gradient Effect

**Current state**

- `BudgetCard` already computes the right raw ingredients — `percentUsed`, `remaining`, projected spend, and `daysRemaining` for global budgets (`BudgetCard.kt:68-122`) — and frames outcomes pessimistically: "Exceeded by ₹X", "Approaching limit (N% used)", "Projected over by ₹X" (`BudgetCard.kt:78-87`). Core logic even has a dedicated `BudgetPacer` (`core/budget/BudgetPacer.kt`), indicating pace math exists.
- But the UI only surfaces pace when it predicts failure ("Projected over"). There is no accelerating positive feedback near the goal ("₹400 left — you're 3 days from the finish line", "You're ₹1,200 under pace — best month yet"). Days remaining is shown only for the global budget (`BudgetCard.kt:100-122`), not category budgets, and there is no "x days left" micro-copy on the bar.
- Review flow has no goal-gradient: the list shrinks, but there is no "3 left — almost there", no progressively faster/easier affordance, and the batch-confirm button disappears at the 0.85 filter (`ReviewScreen.kt:265`), removing the accelerator exactly when the user is finishing.
- Transactions/Stats have no near-completion moment because they are open-ended lists; the only terminal states are empty states.
- The auto-log threshold slider (`AutomationSection.kt:161-181`) is a nice "how much do you want to automate" control but gives no feedback about what would change at the new threshold.

**Friction / blind spots**

- Users only hear from budgets when they are failing; successful progress is silent. This is the opposite of a goal gradient and undermines habit formation.
- Category budgets omit days-remaining, so "60% used" is ambiguous (is that good on day 3 or day 28?).
- Review completion accelerates nothing: the last two items are handled with the same UI weight as the first two, and the batch accelerator is hidden once filtered to high-confidence.
- No "almost done" copy anywhere in the app, so effort is not rewarded with proximity feedback.

**Actionable fix**

- Add a pace line to every budget card using `BudgetPacer`: "On pace — 5 days left" / "Ahead by ₹800" / "₹300 over pace, 9 days left". Use emerald for ahead, amber for at-risk, red for over.
- Change the progress caption to goal-gradient language as percent rises: <50% "steady", 50–80% "₹X left", 80–99% "₹X left for N days", 100%+ "Over by ₹X". Add a small finish-line flag at 100% on the bar.
- **Review:** show "5 left — almost there" once remaining ≤ 3, and keep the batch-confirm bar sticky/visible during the final items (do not hide it under a filter).
- **Budget creation success:** instead of closing the sheet, show "Budget set — you're starting ₹6,000 under last month's spend" to create an immediate goal frame.
- **Threshold slider:** show live consequence copy ("Above 85% confidence → auto-logged; below → review") and a count preview ("~12 of your last 20 alerts would auto-log at 90%").

---

### 6. Labor Illusion

**Current state**

- The notification pipeline is genuinely sophisticated (allowlist gating, Naive Bayes, regex extraction, confidence, dedup), but the user sees **none** of it. A notification becomes a row instantly, with no visible "work". In a privacy-first app that is a missed trust opportunity: invisible labour reads as "it must be simple/unreliable", not "it is thorough".
- OCR share flow shows only a Toast after completion ("N transaction(s) parsed", `MainActivity.kt:366-379`) and no stepwise status while OCR runs. The wait was flagged in Pass I; the **new** issue is that the result is opaque — no "Scanned image → extracted ₹340 at Swiggy → matched HDFC → categorised Food & Dining".
- Personalization "Train Now" shows a spinner inside the button (`PersonalizationDashboardScreen.kt:246-269`) and only a toast-style effect at the end ("Training batch…", `PersonalizationViewModel.kt:153-167`). No phases ("Analyzing 760 alerts → learning merchant rules → re-evaluating 14 corrections").
- `DebugLogScreen` exists as a power-user transparency surface (raw text, pipeline stages), but it is buried under Settings → Developer and is framed as diagnostics, not as a trust feature.
- Daily wrap-up opens a notification with today's total (`DailyWrapUpWorker.kt:47-67`) — a good, small artifact of background labour — but Weekly Digest and Budget alerts do not include any "computed on-device" provenance.
- Stats are instant and offer no "computed from N transactions in Xms" note, so users cannot distinguish a broken chart from a thorough local scan.

**Friction / blind spots**

- Instant yet opaque results lower perceived rigour: users may suspect the app guesses, especially when categorization is wrong once.
- OCR/train waits are silent in content terms; a spinner communicates duration but not competence.
- The strongest proof of privacy ("all of this happened on your phone") is never stated at the moment of value delivery.
- No visible "duplicate check" reassurance when a notification is skipped — the user sees nothing and cannot tell if the app is working.

**Actionable fix**

- Add a 400–600 ms staged parse sequence on first captures (not every time): "Reading notification → Found ₹240 at Swiggy → Matched HDFC card → Categorised Food & Dining" with a final "Done on-device" line. For power users, make this expandable; for everyone else, show it once per source.
- **OCR:** replace the Toast with a three-line in-inbox status card that resolves into the parsed row, and keep "Processed locally — nothing uploaded".
- **Personalization:** show three phases with counts and a completion summary ("760 alerts analysed, 9 merchant rules learned, 14 corrections reinforced").
- Add a small "on-device" provenance line under Stats totals and budget alerts ("Calculated locally from 128 transactions").
- **Duplicate-skip:** surface a subtle inline "Duplicate detected — skipped" entry (collapsed) in the inbox/log so the labour is visible and trustworthy.
- Promote a "Processing & privacy" explainer from Debug Log into Settings → Security with a plain-language pipeline diagram; keep raw logs behind Developer.

---

### 7. Fitts's Law

**Current state**

- **Strong motor work:** the custom numpad uses 72 dp circular keys with 14 dp vertical spacing (`CustomNumpad.kt:48-58`) — comfortably above the 48 dp minimum and thumb-friendly. Primary nav sits in the bottom third (`CashBuddyBottomBar.kt:82-150`) with a 64 dp FAB; Add and Edit on Detail are full-width 48–52 dp buttons (`TransactionDetailScreen.kt:339-380`; `AddTransactionScreen.kt:550-602`).
- **Weak targets:** chip-based selectors are ~28–32 dp tall because they use 6–8 dp vertical padding with no minimum height:
  - Review category chips (`ReviewScreen.kt:493-508`), account chips (`530-548`).
  - Add Transaction category chips (`413-428`), account chips (`501-516`).
  - Stats/Transactions period chips (`TransactionFiltersSection.kt:48`; filter chips are M3 32 dp).
  - These are the most-tapped controls in review/add, and they sit in dense horizontally scrolling rows, so error rate and overshoot are high.
- **Destructive-to-primary proximity** is the biggest Fitts risk:
  - Review Discard and Confirm are separated by only 6–8 dp at similar heights (`ReviewScreen.kt:633-711`).
  - `BudgetEditSheet` Delete and Save share a row (12 dp gap, equal weight).
  - `ManageCategories` trash icon sits 4 dp from the edit icon at 36 dp (`ManageCategoriesScreen.kt:379-401`).
- The batch-confirm button lives above the list inside the scroll (`ReviewScreen.kt:264-287`), not pinned to the thumb zone; after scrolling a long inbox it is out of reach.
- Category chips use `clickable` on a `Box` without `minimumInteractiveComponentSize` or indication, and account/category rows are horizontally scrollable with no edge affordance, so the target fades under the thumb.

**Friction / blind spots**

- Sub-48 dp chips in a horizontal scroller produce mis-taps that are then committed by the large Confirm — a motor error becomes a money error.
- Destructive adjacency (Discard/Confirm, Delete/Save, trash/edit) is the exact layout Fitts warns against: two frequent targets with opposite consequences, one slip apart.
- Batch confirm and Save (the two "commit" actions) are the only actions not anchored to the bottom thumb arc; on tall devices they require a reach.
- Icon-only 36 dp edit/delete buttons are below the 48 dp minimum and close together (also a Jakob consistency issue).

**Actionable fix**

- Enforce a 48 dp minimum touch target on all chips via `Modifier.minimumInteractiveComponentSize()` (or 12 dp vertical padding), and keep 8 dp minimum inter-target spacing. For horizontal chip rows, add a subtle edge fade so hidden options are discoverable.
- **Review actions:** place Discard in a trailing overflow or as an icon-only button at the far edge, with ≥24 dp separation from Confirm; Confirm should span 60–70% of the row width and 52–56 dp height.
- **Budget sheet:** move Delete to a separate danger row below Save with ≥24 dp spacing (and a confirmation sheet).
- Pin the batch-confirm bar to the bottom of the Review screen (sticky above nav/FAB clearance) instead of inside the scroll.
- **Detail / ManageCategories:** bump icon buttons to 48 dp and separate delete from edit by at least one 8 dp gutter plus different colour/position.

---

### 8. Jakob's Law (Conventions)

**Current state**

- Core conventions respected: FAB for create, modal bottom sheet for filters and budget edit, back arrow + system back with a discard guard (`AddTransactionScreen.kt:121-123`), Material switches, snackbars with actions, and standard Material date pickers (`CustomDateRangeDialog.kt`).
- Remaining non-standard patterns (new angles, beyond Pass I's nav/screenshot mismatch):
  - **Two hidden long-press affordances:** transaction rows long-press to edit (`TransactionListScreen.kt:86-88`) **and** budget cards long-press to edit (`BudgetListScreen.kt:120-147`, `BudgetCard.kt:128-131`). Neither has a visible affordance; the budget one is only documented in Settings copy ("Long-press and drag…", `strings.xml:252`, which applies to nav, not budgets).
  - **Edit affordance is inconsistent across three surfaces:** long-press in Transaction List, pencil icon in Transaction Detail (`TransactionDetailScreen.kt:152`), "Edit" button inside the Review card dialog (`ReviewScreen.kt:663-687`). Same object, three interaction models.
  - Launch permission uses `android.app.AlertDialog` (`MainActivity.kt:493-506`) instead of the Material 3 dialog used everywhere else — it renders in the platform theme and visually breaks app coherence at the most trust-sensitive moment.
  - OCR/share feedback uses Android `Toast` (`MainActivity.kt:280-313,367-379`), which on Android 12+ shows the app icon and is non-actionable/non-persistent; informational snackbars with actions are the in-app convention (`CashBuddyApp.kt:134-150`).
  - Custom floating pill nav + detached FAB (`CashBuddyBottomBar.kt`) is not a platform pattern; without labels it also diverges from the Play Store screenshots (five labelled tabs). The mismatch was flagged in Pass I; the new point is the interaction-model divergence, not the branding.
  - Category/budget deletion always-visible trash icons next to edit (`ManageCategoriesScreen.kt:379-401`) is the opposite of Android's standard swipe-to-delete / overflow pattern.
- Positive conventions: budget FAB bottom-right, standard Material 3 `FilterChip`, `combinedClickable` semantics on budget cards, `BiometricPrompt` with `BIOMETRIC_STRONG` or device credential (`MainActivity.kt:459-468`), and a proper `BackHandler` discard guard.

**Friction / blind spots**

- Users cannot discover editing; they will either fail or accidentally trigger it. Two different hidden gestures doubles the learning cost.
- The launch dialog's different design system signals "this screen is not really part of the app", weakening trust exactly when asking for notification access.
- Toasts for OCR are easy to miss after the share sheet closes, and provide no path to the created rows.
- Always-visible trash icons make accidental deletion a one-tap risk and break the platform's destructive-action conventions.

**Actionable fix**

- Replace long-press-only editing with a visible "Edit" affordance: on list rows use a trailing overflow menu (Edit/Delete) or a swipe action; keep long-press as an optional shortcut. Do the same for budget cards.
- Standardise on one edit model: tap row → Detail with Edit. Remove the long-press shortcut or mirror it everywhere.
- Rebuild the launch permission prompt as a Material 3 dialog (or a dedicated onboarding screen) with the same typography/colours as the app; do not mix `android.app.AlertDialog` into a Compose-first product.
- Replace OCR Toasts with an in-app snackbar/card with "View" and "Retry" actions.
- Move category deletion to swipe-to-delete with Undo, and keep only Edit visible in the row.
- Label the nav items (or restore the labelled five-tab bar) so primary navigation matches both platform expectations and store assets.

---

### 9. Loss Aversion

**Current state**

- **Strong, non-dark-pattern loss framing already present:**
  - Budget cards lead with deficits ("Exceeded by", "Projected over by", "Approaching limit").
  - Anomaly notifications use "higher than usual" plus an "It's mine" action (`AndroidAnomalyNotifier.kt:80-110`).
  - The auto-log threshold is explicit and reversible (`strings.xml:264-267`).
  - The ignore-app prompt fires only after three discards of the same source (`strings.xml:193-194`) — a smart fatigue guard, not a nag.
  - Duplicate detection + "Undo Merge" (`DataManagementSection.kt:117-129`) prevents silent data loss.
- **Weak or harmful loss framing:**
  - **Discard** in Review permanently deletes the parsed transaction (`ReviewViewModel.kt:157-164`, snackbar "Transaction discarded") with no Undo and no archive — a single mis-tap loses captured money data.
  - **Delete All** copy is blunt and terminal: "permanently remove… cannot be undone" (`strings.xml:300-301`) with no "Export a backup first" CTA in the same dialog (`SettingsDialogs.kt:152-171`); Reset Training and Reset Everything have the same shape (`strings.xml:303-304,394-396`).
  - The **permission prompt** sells capability ("Enable Automatic Expense Tracking") but never frames the loss the app prevents (missing/late entries, uncategorised spends) or the privacy loss of alternatives. Its "Later" path leads to an empty dashboard with no persistent reminder (`MainActivity.kt:493-506`).
  - The **biometric lock screen** is punitive: "Biometric authentication is required to access your financial records" and "CashBuddy is Locked" (`MainActivity.kt:202-215`) — it frames security as an obstacle, not as protection of something valuable.
  - No **streak/continuity mechanic** exists to make "completeness" feel worth protecting (e.g., "23 days tracked", "0 missed notifications this week"); "Inbox Zero" is the only completeness frame and it is lost after leaving the screen.
- **Onboarding (absent)** means no chance to establish "what you'd lose by not enabling access" — the loss-aversion lever is unused at the highest-intent moment.

**Friction / blind spots**

- Irreversible discard turns a low-confidence AI uncertainty into permanent user loss; users will learn to avoid the inbox.
- Destructive settings dialogs ask for confirmation but offer no safety net (export/undo), so the only defence is reading and remembering.
- Permission denial is framed as a user failure ("Later") rather than a deferred value trade-off, and there is no recovery surface.
- Lock copy makes the app feel hostile; in a privacy product, security should feel like the benefit being delivered.

**Actionable fix**

- **Discard:** soft-delete to an "Archived/Ignored" bucket (queryable, 30 days) with a 5 s Undo snackbar; do not hard-delete on first discard. Keep the ignore-source prompt (great) but make it "Ignore this app" with a one-tap restore in Settings.
- **Destructive dialogs:** add a primary "Export backup (CSV)" secondary action next to Cancel in Clear All, and a two-step hold-to-confirm or typed confirmation for Reset Everything. Frame copy as protecting what they have ("Export your 428 transactions before deleting") rather than only warning.
- **Permission/onboarding:** use protective loss framing — "Without access, CashBuddy can't see bank/UPI alerts — you'd have to add expenses manually and might miss some." Offer "Enable now" (primary) and "I'll add manually" (secondary) with a persistent Home card for later. Never dead-end at "Later".
- **Lock screen:** reframe as protection — "Locked to protect your data. Nothing has ever left this device." Primary button "Unlock", secondary "Why biometrics?" link.
- Add a non-dark-pattern continuity frame: "23 days captured", "This week: 0 missed" in the Home header or Stats, with no streak-loss threats — just accumulation and completeness. This leverages loss aversion on the value the user already owns without manipulating them.
- **Budget alerts:** keep the negative alert but add a rescue action ("Adjust limit", "Pause this budget") so the loss message comes with agency.

---

### 10. IKEA Effect (Ownership)

**Current state**

- **Ownership infrastructure already exists and is richer than most apps:**
  - Rename the app and subtitle + toggle logo (`AppCustomizationSection.kt:143-208`).
  - Reorder the bottom navigation with drag + haptics (`AppCustomizationSection.kt:211-217`; `ReorderableNavOrderList.kt`).
  - Create/edit categories with name, colour, and icon (`ManageCategoriesScreen.kt:409-606`).
  - Create accounts with names/types (`AccountsScreen`).
  - Set per-category and global budgets with period and amount (`BudgetEditSheet.kt`).
  - Tune the auto-log confidence threshold (`AutomationSection.kt:161-181`).
  - Correct categories in Review, which writes learned merchant rules (`ReviewViewModel.kt:168-170`; `PersonalizationViewModel`).
- The **learning loop** is the strongest IKEA asset: every correction becomes a rule, and the app even shows raw samples and corrections counts (`LearningSection.kt:91-120`). This is co-creation with real payoff.
- But all of it is **opt-in and late**: first run shows a seeded dashboard and a permission dialog, not a single customisation invitation. User-authored categories appear as "Custom" badges (`ManageCategoriesScreen.kt:369-375`), a nice ownership signal, but only after the user digs into Settings.
- **Reset risks:** a "Reset" `TextButton` at the top of App Customization (`AppCustomizationSection.kt:99-109`) can wipe the user's naming/nav order with no export/undo, and Reset Training appears mid-settings (`LearningSection.kt:160-173`). Destroying user-authored state is the fastest way to break the IKEA bond.
- The review flow never acknowledges authorship: correcting a category shows a snackbar and the learned-rule update happens silently; there is no "CashBuddy learned: Swiggy → Food & Dining" moment.
- Budget creation uses a dropdown of existing categories but offers no "create a category for this" path, so the user cannot extend their workspace at the moment of intent.

**Friction / blind spots**

- Ownership is hidden in Settings, so the average user never co-creates and never develops attachment; the app stays "an app", not "my app".
- The most meaningful personalisation (categories/rules) is invisible in its effect; users cannot see their own contribution compounding.
- Destructive resets are placed near the customisation surface, so the reward of ownership is one tap from being erased.
- No first-run naming/category/account step means the seeded defaults feel like the vendor's choices, not the user's.

**Actionable fix**

- **Onboarding (three steps)** should include one co-creation act: "Name your workspace" (defaults pre-filled) and "Pick the categories you care about" (pre-selected defaults; one tap to keep). Show "You're set up with 14 categories and 1 account — all editable later." This uses endowed progress + IKEA together.
- After the first three manual/review corrections, show a one-time card: "CashBuddy learned 3 rules from you — 2 more and Swiggy will auto-categorise." *(Zeigarnik + IKEA.)* Link to Personalization.
- In Review, when the user changes a category, show an inline chip "Learned for future Swiggy payments" with an Undo, making authorship visible at the moment of action.
- **Budget sheet:** add "New category" as the first item in the category dropdown so users can extend the workspace inline instead of leaving to Settings.
- Move "Reset customization" out of the App Customization header into a "Danger zone" that requires typing the app name or a hold-to-confirm, and offer "Export my settings" first.
- Surface nav reordering in onboarding or as a first-week tip ("Make CashBuddy yours — reorder the tabs"), not only in Settings copy (`strings.xml:252`).
- Consider lightweight profile artifacts: custom accent colour or dashboard pin order; avoid scope creep — the existing rename/reorder/category controls are enough if surfaced earlier.

## 4. Cross-Principle Priority (Second Pass)

### P0 — this sprint

1. Review chunk boundaries + 48 dp chips + destructive separation. *(1, 3, 7)*
2. Review in nav with count badge + "x of y" progress. *(2, 4)*
3. Discard → archive with Undo; export-first on destructive dialogs. *(9)*
4. One primary green per viewport; Delete separated from Save. *(3, 7)*

### P1 — next sprint

5. Settings regroup + reorder; move reset to danger zone. *(1, 2, 10)*
6. Budget pace copy using `BudgetPacer` + days-left on category budgets. *(5)*
7. Material launch dialog + kill long-press-only edit. *(8)*
8. Onboarding with endowed progress + one co-creation act. *(4, 9, 10)*

### P2 — polish

9. Stepwise parse/OCR/train status + on-device provenance. *(6)*
10. Learned-rule acknowledgement in review. *(10)*
11. Continuity frame ("23 days captured") without dark patterns. *(9)*

## 5. Reference Index (Second Pass)

- `shared/.../presentation/settings/SettingsScreen.kt:98-222`
- `shared/.../presentation/settings/sections/AppCustomizationSection.kt:89-217,325`
- `shared/.../presentation/settings/sections/AutomationSection.kt:65-198`
- `shared/.../presentation/settings/sections/DataManagementSection.kt:55-146`
- `shared/.../presentation/settings/sections/LearningSection.kt:57-173`
- `shared/.../presentation/settings/sections/SecuritySection.kt:34-63`
- `shared/.../presentation/settings/dialogs/SettingsDialogs.kt:152-187`
- `shared/.../presentation/review/ReviewScreen.kt:217-260,264-297,428-713`
- `shared/.../presentation/review/ReviewViewModel.kt:151-198`
- `shared/.../presentation/addtransaction/AddTransactionScreen.kt:397-527`
- `shared/.../presentation/budget/BudgetCard.kt:68-122`
- `shared/.../presentation/budget/BudgetListScreen.kt:120-147,238-279`
- `shared/.../presentation/budget/BudgetEditSheet.kt` (Delete/Save action row)
- `shared/.../presentation/categories/ManageCategoriesScreen.kt:245-275,340-401`
- `shared/.../presentation/transactions/TransactionListScreen.kt:86-88`
- `shared/.../presentation/transactions/TransactionDetailScreen.kt:152,339-380`
- `shared/.../presentation/personalization/PersonalizationDashboardScreen.kt:216-321`
- `shared/.../presentation/personalization/PersonalizationViewModel.kt:153-197`
- `shared/.../presentation/personalization/DataViewScreen.kt:152-203`
- `shared/.../presentation/stats/StatsScreen.kt` (TimeFilterSection / Summary / Insights / CategorySpendingRow)
- `shared/.../presentation/components/CustomNumpad.kt:48-58`
- `shared/.../presentation/components/CashBuddyBottomBar.kt:82-150,160-176`
- `shared/.../presentation/settings/components/ReorderableNavOrderList.kt`
- `shared/.../domain/model/UserSettings.kt:23`
- `shared/.../domain/model/DateRangeFilter.kt:16-23`
- `shared/.../core/budget/BudgetPacer.kt`
- `shared/.../composeResources/values/strings.xml:86-87,188-194,252,264-267,300-304,394-396`
- `androidApp/.../MainActivity.kt:124-125,202-215,280-313,366-379,459-506`
- `androidApp/.../notification/AndroidAnomalyNotifier.kt:80-110`
- `androidApp/.../notification/AndroidBudgetNotifier.kt:53-72`
- `androidApp/.../worker/DailyWrapUpWorker.kt:47-90`
- `androidApp/.../worker/WeeklyDigestWorker.kt:44-76`

---

## Pass III Addendum — Top-Bar Scroll Clipping & Bottom Pill Contrast (2026-12-11)

- **Top Bar hard-edge clipping (`CashBuddyApp.kt:177-206`, `CashBuddyTopBar.kt`):** Because `CashBuddyTopBar` is a fixed solid `topBar` inside `Scaffold` with `NavHost` padded by `innerPadding`, scrolling up slices cards/charts (e.g., `StatsScreen` donut) abruptly against a hard horizontal edge instead of collapsing or fading smoothly.
  - **Fix:** Keep the top bar full-width (not a floating pill, which would collide with the status bar/cutout), and make it **scroll-aware / collapsible** (`enterAlwaysScrollBehavior` or translucent scrim + hairline divider when scrolled) so content has maximum vertical breathing room and never looks harshly sliced.
- **Bottom Pill inner-pill contrast (`CashBuddyBottomBar.kt`):** In dark theme, `surfaceVariant` on the active expanded `Icon + Label` pill is nearly the same luminance as the outer `surfaceContainerHigh` capsule.
  - **Fix:** Increase contrast of the active pill fill (`primary.copy(alpha = 0.22f)` or distinct elevated surface + subtle border) so the active pill reads crisply inside the outer capsule.

---

*End of audit (Pass I + Pass II + Pass III).*
