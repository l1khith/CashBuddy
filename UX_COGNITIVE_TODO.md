# CashBuddy — UX Cognitive Audit → Action TODO

Derived from [UX_COGNITIVE_AUDIT.md](file:///c:/Users/ailik/AndroidStudioProjects/CashBuddy/UX_COGNITIVE_AUDIT.md) (Pass I + Pass II).

Each row = **what screen** · **what changes** · **what value it brings**. The last column holds an open **decision** (with choices) or is left empty when no choice is needed.

Legend: `[ ]` pending · `[x]` done

---

## Onboarding Wizard (optional & fully skippable) — "Know what CashBuddy can do"

**Non-negotiable:** onboarding is **NOT mandatory**. The app is fully usable without it. Every step shows a persistent **"Skip"** (and a **"Skip tour → Home"** escape), a **visible progress bar** ("Step X of N"), and nothing is gated behind completion. Skipping at any point is safe and resumable later from Settings ("Finish setup / Replay tour"). The wizard exists to teach **all features**, establish the value peak, and feed every cognitive principle in the audit,as the feature of share screenshot to the app must all be there.

All 16 principles (Pass I: Cross-Modal, Habituation, Predictive, Occupied Time, Hick, Peak-End · Pass II: Miller, Serial Position, Von Restorff, Zeigarnik/Endowed, Goal-Gradient, Labor Illusion, Fitts, Jakob, Loss Aversion, IKEA) are assigned per step below.

| # | Step / surface | What it contains | Feature taught & value it brings | Principles applied | Decision / open question |
|---|---|---|---|---|---|
| [x] O1 | Welcome | One-line promise "Your money logs itself — on this phone." + Skip | Sets a positive first anchor & explains the product before any ask | Peak-End (positive first), Loss Aversion, Predictive | |
| [x] O2 | Privacy proof | Plain-language pipeline diagram ("Notification → on-device parser → categorised → nothing uploaded") + "computed on your phone" | Makes invisible labour visible = trust; frames security as protection | Labor Illusion, Loss Aversion | |
| [x] O3 | Feature map / tour hub | Cards for **every feature**: Auto-capture · Review Inbox · Manual Add · Budgets · Stats · Accounts & Categories · Backup/Export · Biometric lock. Each tappable to preview | Users learn the full feature set (the explicit request); chunked so it's scannable, not a wall | Miller (chunking), Serial Position (important first), Predictive, Hick (progressive) | **Decided: A) single overview screen** |
| [x] O4 | Auto-capture demo | Simulated notification → staged parse ("Found ₹240 at Swiggy → matched HDFC → Food & Dining") → row appears with check + haptic | Shows the hero magic = the product Peak | Labor Illusion, Cross-Modal (haptic), Peak-End | |
| [x] O5 | Review Inbox preview | Triaged card ("one tap to confirm" + "3 of 8" progress) | Teaches the core loop; reduces inbox-anxiety later | Zeigarnik/Endowed, Goal-Gradient, Hick | |
| [x] O6 | Manual Add preview | Numpad + "or add by hand anytime" | Removes fear that access is required; shows fallback | Predictive, Jakob | |
| [x] O7 | Budgets & Stats preview | Pace line ("On pace — 5 days left") + donut | Shows value users get *after* capture | Goal-Gradient, Miller | |
| [x] O8 | Personalise (co-creation) | "Name your workspace" (pre-filled) + "Pick categories you care about" (defaults pre-selected) + "You're set up with 14 categories & 1 account" | IKEA ownership + endowed progress in one step | IKEA, Zeigarnik/Endowed, Serial Position | |
| [x] O9 | Notification permission (contextual) | Material 3 dialog; protective loss framing ("Without access you'd add expenses manually and might miss some") + **Enable now / I'll add manually / Later** | Permission asked at moment of demonstrated value; never a dead-end | Loss Aversion, Predictive, Jakob, Von Restorff (single primary) | |
| [x] O10 | First win / finish | Confirm the sample transaction with haptic + check; "You're all set." → Home | Ends onboarding on a success peak | Peak-End (end), Cross-Modal, Endowed Progress | |
| [x] O11 | Settings entry | Persistent "Finish setup / Replay tour" row so skipping is always recoverable | No one is locked out of what they skipped | Predictive, Loss Aversion | |

> Absorbs/coordinates existing first-run tasks **T33, T34, T64** and the nav-reorder tip **T75** — implement those *inside* these steps rather than as separate screens.

---

## Never-Stuck & Visible-Progress — Global Rules (apply to every screen)

**Non-negotiable:** at no point may the user be stranded. Every wait, permission, empty state, and error must show **visible progress** and offer an **exit / skip / retry** path. A bare blocking `CircularProgressIndicator` with no context is disallowed.

| # | Area / screen | What changes | Value it brings | Decision / open question |
|---|---|---|---|---|
| G1 | All screens (loading) | Every wait shows visible progress: top `LinearProgressIndicator`, screen-shaped skeleton, or inline staged progress — never a bare blocking spinner and if possible the percentage cognition as well with the visible info for user. | "Never stuck" + kills latency theatre | |
| G2 | All multi-step flows (onboarding, add, budget, OCR) | Persistent **Skip / Not now / Close** + back on every step; no dead-ends | User is never trapped in a flow | |
| G3 | Permissions | Always offer Skip/Later; denial recoverable via persistent Home prompt (see T26/T61/T62) | No permission dead-end | |
| G4 | Long operations (OCR, parse, train) | Determinate/staged progress with phase copy + retry on failure (see T9/T65/T66) | Users see it working and can recover | |
| G5 | Empty states (all) | Always a primary CTA + secondary "Add manually / Skip / Dismiss" | No blank screen with no path | |
| G6 | Errors | Retry + dismiss/back; never silent or toast-only | Recoverable, never stuck | |
| G7 | Destructive actions | Archive/Undo + confirm (see T59/T60/T74) | No irreversible trap | |
| G8 | Onboarding completion | Never gate the app on onboarding; resumable from Settings (O11) | Fully optional onboarding | |

---

## P0 — Do first (high impact)

| # | Screen | What changes | Value it brings | Decision / open question |
|---|---|---|---|---|
| [x] T1 | Home | Replace full-screen spinner with content skeleton (balance card + 3 rows) + keep previous content (stale-while-revalidate) | Perceived instant load; removes "calling a server" feel | |
| [x] T2 | Transactions | Skeleton: search bar + 3 filter chips + 5 rows instead of centred spinner | Same as T1; no layout shift on open | |
| [x] T3 | Review Inbox | 2 skeleton review cards instead of centred spinner | Sets expectation of the card structure before data | |
| [x] T4 | Stats | Skeleton donut + summary rows instead of centred spinner | Perceived speed on charts | |
| [x] T5 | Budgets, Budget drilldown, Detail, Accounts, Settings, Add, DataView | Replace bare spinners with screen-shaped skeletons (or previous content) | Consistent "instant local" feel across the app | |
| [x] T6 | Global (all loaders) | Add 150–200 ms delay before showing any loader; overlay a slim top `LinearProgressIndicator` instead of blocking | Kills "latency theatre" flash/jank on fast local reads | |
| [x] T7 | Launch / Biometric | Render branded splash ("Unlocking locally…") instead of empty `Box` while `authState == LOADING` | Cold start no longer looks like a crash | |
| [x] T8 | Add → Home | Optimistic save: insert row into Home flow + animate it in + show success before DB round-trip; roll back on failure | Removes double-wait and blank Home reload | |
| [x] T9 | OCR / Share flow | Navigate to Review immediately with persistent inline "Reading screenshot 1 of 2…" row; replace Toast with in-context status + retry card on fail | No silent multi-second wait; recoverable failure | |
| [x] T10 | Global feedback | Add `FeedbackController` (expect/actual) with tap / success (`CONFIRM`) / destructive (`REJECT`) haptics | Gives touch channel to confirm actions | |
| [x] T11 | Add Transaction (Save) | `CONFIRM` haptic + 250 ms checkmark scale-in on Save + snackbar "Saved — ₹X at Merchant" with Undo, then pop | "Did my tap register?" solved; trust on money entry | |
| [x] T12 | Review Inbox (Confirm) | `CONFIRM` haptic + card exit animation (fade + shrink) + tiny check overlay; snackbar only for errors/undo | Most-executed action finally has feedback | |
| [x] T13 | Review Inbox (Discard) | `REJECT` haptic + undo snackbar (see T59 archive/undo) | Safety on destructive action | |
| [x] T14 | CustomNumpad | Replace `TextHandleMove` with `HapticFeedbackType.CONFIRM` / longer tick | Digits feel mechanical, matches keypad model | |
| [x] T15 | Global amounts | Make DEBIT consistently danger/neutral-with-minus; never render debit white while negative balance is red | Removes cross-channel colour confusion | |
| [x] T16 | Review Inbox (card) | Triage layout: one dominant Confirm (60–70% width), Discard + Edit as icons; collapse Category/Account/Payment/Loan into one summary chip row that expands | Cuts ~100 taps/inbox to core decision | |
| [x] T17 | Review Inbox (card) | Auto-hide account/payment pickers when only one account or confidence ≥ 0.85 | Removes wasted labour on high-confidence items | |
| [x] T18 | Review Inbox | Sticky, high-contrast "Confirm all high-confidence" bar pinned to bottom (above nav/FAB) | Thumb-reachable accelerator always in reach | |
| [x] T19 | Add Transaction | Category & Account as compact summary rows with chevrons opening sheets; limit frequent-amount chips to 3 and recent merchants to 3 | Reduces 5 decision groups / 35+ tappables | |
| [x] T20 | Transactions | Collapse period + type into a single "Filters: This Month · All" chip that opens the existing sheet; show only active filters; remove/merge duplicate summary banner | Four redundant "narrow list" jobs → one | |
| [x] T21 | Home | Remove duplicate "Manage" affordances (strip chip + header action); keep one in balance card | Less noise, fewer same-destination targets | |
| [x] T22 | Settings | Expandable "Advanced" section; move Reset into its own danger zone separated by whitespace + confirm | Destructive no longer habituated with benign actions | |
| [x] T23 | Bottom Nav | Expand active item in the 3-item pill to show `Icon + Label` (selected pill style), keep unselected as icons + detached FAB; reconcile Play Store screenshots | Matches desired pill UI & kills prediction-error vs store listing | **Decided: Active-item expanded `Icon + Label` pill + FAB (re-capture screenshots in Phase 4)** |
| [x] T24 | Transaction list | Add visible Edit affordance (trailing overflow `⋮` menu); keep long-press as shortcut | Hidden gesture currently undiscoverable; one edit model | **Decided: A) trailing overflow menu** |
| [x] T25 | Add Transaction (Save) | Helper text under disabled Save ("Enter an amount to save" / "Add an account to save") | User no longer reverse-engineers disabled state | |
| [x] T26 | Launch permission | Explain notification-access reason before OS jump; cap to one-time; make "Later" recoverable with persistent Home card | No dead-end; permission at moment of understanding | |
| [x] T27 | Home | Make Budgets promo conditional (show only when no budget AND `unreviewedCount == 0`); otherwise compact "spent vs budget" metric row | Stops promo reading as wallpaper competing with review | |
| [x] T28 | Home / Budget cards | Reserve amber for "needs action"; introduce separate `DueAmber` token for credit-card due vs `AlertAmber`; add count badge to review banner | Restores amber urgency meaning | |
| [x] T29 | Review Inbox | One aggregated snackbar per batch ("5 confirmed, 1 discarded — Undo") + inline row check/cross during transition instead of per-row toasts | Stops toast spam / swipe-blindness | |
| [x] T30 | Bottom Nav | Persistent review-count badge (dot + number) on Review destination | Open loop stays visible off-Home | |
| [x] T31 | Settings | Visually separate "Reset Training Data" (spacing, weight, distinct container) from benign controls | Prevents accidental destructive taps | |
| [x] T32 | Home (auto-capture) | One-line non-blocking banner "Swiggy ₹240 logged to Food & Dining" + subtle success haptic + "Wrong? Fix" | Turns invisible background magic into the product Peak | |

---

## P1 — Next sprint (1–2 weeks)

| # | Screen | What changes | Value it brings | Decision / open question |
|---|---|---|---|---|
| [x] T33 | First run | Replace permission-wall launch with value-first onboarding (see wizard **O1–O10**) — skippable, not mandatory | Fixes negative first-run anchor; demonstrates value before ask | **Superseded by O1–O10 (see Onboarding section)** |
| [x] T34 | First run | Pre-complete seeded data step ("We loaded 14 categories + 1 account — edit anytime") (inside **O8**) | Converts seeded defaults into endowed progress | **Folded into O8** |
| [x] T35 | Add Transaction (end) | End on success state card ("Added ₹240 — Food & Dining") with balance delta + Undo, not silent pop to Home | Rewarding ending; confirms data landed | |
| [x] T36 | Review Inbox (end) | Session summary card ("5 logged this session — ₹2,140 tracked — all on-device") after last item | Turns empty state into an achievement | |
| [x] T37 | Launch / Biometric | Reassurance copy ("Locked to protect your data — nothing has ever left this phone") + "Unlock" + "Why biometrics?" link | Security framed as protection, not punishment | |
| [x] T38 | Settings | Regroup into 3 sticky top-level groups: Essentials (Notification, Security, Automation) · Personalisation (Customisation, Categories, Learning) · Data & About (Data, Developer, About, Legal) | ~35-control flat scroll → scannable hierarchy | |
| [x] T39 | Settings | Reorder: Security → Automation → Diagnostics → App customisation → Learning → Data → Developer → About | Trust-critical control no longer buried 4th | |
| [x] T40 | Home | Move Review banner above Budgets promo (or replace promo when `unreviewed > 0`) | Time-sensitive task gets primacy slot | |
| [x] T41 | Review header | Replace raw count with "3 of 8 reviewed — 5 left" + thin progress bar filling as cards handled + completion card at end | Goal-gradient proximity; makes clear it's ~30 s not 10 min | |
| [x] T42 | Review Inbox | Deliberate, labelled sort order (high confidence first) + "Priority" chip explaining order | Risk-based ordering instead of arbitrary insertion | **Decided: High confidence first** |
| [x] T43 | Budget cards | Add pace line via `BudgetPacer`: "On pace — 5 days left" / "Ahead by ₹800" / "₹300 over pace, 9 days left", colour emerald/amber/red | Positive progress feedback, not only failure alerts | |
| [x] T44 | Budget cards | Goal-gradient caption by percent (<50% steady · 50–80% ₹X left · 80–99% ₹X left for N days · 100%+ over by ₹X) + finish-line flag at 100%; add days-left to category budgets | Users know if 60% is good on day 3 vs 28 | |
| [x] T45 | Review Inbox (last items) | Show "5 left — almost there" when remaining ≤ 3; keep batch bar visible during final items | Accelerating end-of-task momentum | |
| [x] T46 | Budget creation | Pre-select top-spend category + suggested amount ("Suggested: ₹6,000 — based on last 30 days"); on success show "Budget set — starting ₹6,000 under last month's spend" | Removes blank-page effect; immediate goal frame | |
| [x] T47 | Automation threshold slider | Live consequence copy ("Above 85% → auto-logged; below → review") + count preview ("~12 of your last 20 alerts would auto-log at 90%") | Makes an abstract slider concrete | |
| [x] T48 | Review Inbox (card) | Split card into two zones: "What was captured" (amount/merchant/source/raw/confidence) and "Check the details" (collapsible summary); cap category chips at 5 + "More", account at 3 | Working-memory relief via chunk boundaries | |
| [x] T49 | Review Inbox (card) | Tag loan/payment as "Optional"/"Advanced" | Users know they can confirm without touching them | |
| [x] T50 | Review Inbox | Two co-equal greens fix: one filled emerald per viewport (filled batch → tonal per-card; else per-card filled) | Single, obvious primary action | **Decided: A) filled batch + tonal card** |
| [x] T51 | Chips (Review / Add / account) | Selected state = check icon + 2 dp border (not tint only) | Low-contrast selection → clear current choice; fewer mis-taps | |
| [x] T52 | Budget edit sheet | Move Delete to separate danger row below Save (≥24 dp gap, trash icon, confirm sheet) | Destructive no longer same-size/same-rank as Save | |
| [x] T53 | Data Management | Export = only filled primary ("Export backup"); Import/Clean/Undo as text rows or 2×2 compact grid; Delete All isolated at bottom | Useful actions stop blending into identical outlined rows | |
| [x] T54 | Manage Categories | Reveal delete via swipe / overflow instead of always-visible red icon beside edit | Destructive loses over-frequency, prevents one-tap loss | |
| [x] T55 | Chips (global) | Enforce 48 dp min touch target (`minimumInteractiveComponentSize`) + 8 dp inter-target spacing + edge fade on horizontal rows | Sub-48 dp motor error becomes money error — fix at source | |
| [x] T56 | Review Inbox (actions) | Discard as far-edge icon/overflow ≥24 dp from Confirm; Confirm 60–70% width, 52–56 dp height (with T18/T50) | Separates opposite-consequence targets (Fitts) | |
| [x] T57 | Detail / Manage Categories | Bump icon buttons to 48 dp; separate delete from edit by ≥8 dp gutter + differing colour/position | Removes 36 dp adjacent destructive/edit risk | |
| [x] T58 | Transaction list & Budget cards | Replace hidden long-press-only edit with visible affordance; standardise one edit model (tap row → Detail → Edit) | Users can actually discover editing | **Decided: A) trailing overflow menu (+ keep long-press shortcut)** |
| [x] T59 | Review Inbox (Discard) | Soft-delete to "Archived/Ignored" bucket (30 days) + 5 s Undo snackbar; make "Ignore this app" restorable in Settings | No permanent loss from a mis-tap | **Decided: A) 30-day archive + 5 s Undo** |
| [x] T60 | Destructive dialogs (Clear All / Reset Everything) | Add primary "Export backup (CSV)" secondary next to Cancel; two-step hold-to-confirm or typed confirmation; frame as "Export your 428 transactions before deleting" | Safety net beyond reading warnings | |
| [x] T61 | Launch permission (copy) | Protective loss framing ("Without access, CashBuddy can't see bank/UPI alerts — you'd add manually and might miss some") + "Enable now" / "I'll add manually" + persistent Home card | Loss-aversion lever used at highest-intent moment | |
| [x] T62 | Launch permission | Rebuild as Material 3 dialog (or onboarding screen), not `android.app.AlertDialog` | Visual coherence at trust-sensitive moment | |
| [x] T63 | OCR / Share | Replace Android `Toast` with in-app snackbar/card with "View" + "Retry" actions | Persistent, actionable, matches in-app convention | |
| [x] T64 | First run | Add one co-creation act: "Name your workspace" (pre-filled) + "Pick categories you care about" (pre-selected defaults) + "You're set up with 14 categories…" (inside **O8**) | IKEA + endowed progress in one step | **Folded into O8** |
| T65 | First captures | 400–600 ms staged parse sequence ("Reading notification → Found ₹240 at Swiggy → Matched HDFC → Categorised Food & Dining → Done on-device"), expandable, once per source | Makes invisible labour visible = trust/competence | |
| [x] T66 | Personalization | Show three training phases with counts + completion summary ("760 analysed, 9 rules learned, 14 corrections reinforced") | Wait communicates competence, not just duration | |
| [x] T67 | Stats / Budget alerts | Small "on-device provenance" line ("Calculated locally from 128 transactions") | Proves privacy value at moment of delivery | |
| T68 | Review / Log | Subtle collapsed inline "Duplicate detected — skipped" entry | Shows duplicate-check labour; users know app is working | **Removed per user request** |
| [x] T69 | Settings → Security | Promote "Processing & privacy" pipeline explainer (plain-language) from Debug Log; keep raw logs under Developer | Turns buried diagnostics into a trust feature | |

---

## P2 — Polish

| # | Screen | What changes | Value it brings | Decision / open question |
|---|---|---|---|---|
| T70 | Home / Stats | Continuity frame ("23 days captured", "This week: 0 missed") — no streak-loss threats | Leverages ownership/completeness without dark patterns | |
| T71 | Personalization | Journey framing ("14 corrections taught CashBuddy 9 merchant rules") + next milestone ("4 more to unlock Swiggy auto-categorization") | Zeigarnik applied to learning, not just review | |
| T72 | Review Inbox (category change) | Inline chip "Learned for future Swiggy payments" with Undo | Makes user authorship visible at moment of action | |
| T73 | Budget sheet | Add "New category" as first dropdown item | Extend workspace inline without leaving to Settings | |
| T74 | Settings | Move "Reset customization" out of App Customization header into Danger zone (typed confirm / hold) + "Export my settings" first | Stops top-slot destructive wiping of user-authored state | |
| [x] T75 | First-week / Onboarding | Surface nav reordering as a tip ("Make CashBuddy yours — reorder the tabs") (surface via **O3** feature map + **O11** replay) | Surfaces strongest ownership feature earlier | **Decided: B) first-week tooltip** |
| T76 | Budget alerts | Add rescue action ("Adjust limit", "Pause this budget") beside negative alert | Loss message comes with agency | |
| T77 | Data View / Personalization | Add section headers ("Learned rules", "Raw alerts", "Recent corrections"); only "Train now" filled, others text | Removes "what should I do here?" ambiguity | |
| T78 | Review Inbox | Deliberate list sorting with labelled "Priority" chip (ties to T42) | First/last cards chosen by risk, not arbitrary | **Choice: see T42** |
| [x] T79 | Top Bar (`CashBuddyTopBar`) | Make top bar scroll-aware/collapsible (or translucent scrim + hairline divider on scroll) instead of hard-slicing scrolled content at `innerPadding` | Removes abrupt top-edge clipping on Stats/Home/History while keeping status bar safe | |
| [x] T80 | Bottom Nav (`CashBuddyBottomBar`) | Boost active expanded pill contrast (`primary.copy(alpha = 0.22f)` / distinct fill) against outer capsule | Clear "pill-inside-pill" figure-ground separation in dark mode | |

---

## Cross-cutting note

- **Store assets vs shipping code:** screenshots show a 5-tab labelled bottom bar; code renders a 3-item pill + FAB. **Decided:** Keep the 3-item floating pill + FAB with active-item expanded `Icon + Label` pill, and re-capture Play Store screenshots to match.
