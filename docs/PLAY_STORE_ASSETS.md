# CashBuddy — Google Play Store Metadata & Compliance Assets

## 1. Store Listing Information

### 1.1 App Title & Tagline
- **Title (30 chars)**: `CashBuddy: Offline UPI Tracker`
- **Short Description (80 chars)**: `Offline UPI & bank expense tracker. Auto-log alerts, zero SMS, no internet.`

### 1.2 Full Description (up to 4000 chars)
```text
CashBuddy is a 100% offline UPI and bank expense tracker for Android. Automatically log debits, credits, and card spends from payment notifications with zero internet permission, zero SMS access, and AES-256 SQLCipher encryption on your device.

100% OFFLINE & ZERO INTERNET PERMISSION
Unlike cloud finance apps that upload your banking history, CashBuddy works completely offline. The app never requests the Android INTERNET permission—your financial records stay strictly on your phone.

ZERO SMS ACCESS
CashBuddy never reads your SMS inbox. It listens only to incoming payment and bank notifications via Android's Notification Access Service, leaving personal texts and OTPs untouched.

AUTOMATIC UPI & BANK EXPENSE TRACKING
• Supports Indian UPI apps and bank/card alerts (Google Pay, PhonePe, Paytm, CRED, BHIM, HDFC, SBI, ICICI, Axis, Kotak, and more)
• Extracts amounts, merchants, account digits, and transaction references locally
• Flags low-confidence or high-value alerts in a Smart Review Inbox before posting
• Includes offline screenshot OCR (Tesseract4Android) and fast manual entry

HARDWARE-BACKED SECURITY & BIOMETRIC LOCK
• Local SQLDelight database encrypted at rest with AES-256 GCM via SQLCipher
• Encryption keys protected by Android Keystore (TEE/StrongBox)
• Biometric lock (fingerprint/face) on launch and idle timeout

BUDGETS, ANALYTICS & LOCAL EXPORT
• Monthly spending trends, category breakdowns, and recurring bill tracking
• Multi-account and wallet balance management
• Export your ledger anytime to CSV or Excel with zero cloud lock-in

Ad-free, subscription-free, and built for complete financial privacy.
```

---

## 2. Google Play Policy Disclosures

### 2.1 Permissions Declaration Justification
- **`android.permission.BIND_NOTIFICATION_LISTENER_SERVICE`**:
  - *Core Functionality*: Required to capture real-time payment notifications (UPI debits, card swipes, net-banking credits) to automatically record financial transactions without manual entry.
  - *Data Safety Declaration*: All notification data processed locally in volatile memory; only extracted transaction metrics stored encrypted on-device. Zero data shared or transmitted off-device.

---

## 3. Visual Asset Specifications

- **App Icon**: 512x512 px 32-bit PNG (Dark navy background with bold emerald green and electric teal overlapping rupee glyph).
- **Feature Graphic**: 1024x500 px JPG/PNG (Headline: "Auto-Track Expenses Privately. 100% Offline. Zero SMS Access.").
- **Screenshots (Phone)**:
  1. *Home Dashboard*: Balance header, active monthly delta, review prompt banner, recent feed.
  2. *Review Inbox*: Swipe-to-confirm cards with confidence badges.
  3. *Analytics & Charts*: Category donut chart and monthly trend bar graph.
  4. *Multi-Account Hub*: Bank accounts, credit cards, and wallets at a glance.
  5. *Budgets & Goals*: Progress bars and threshold warnings.
  6. *Security & Privacy*: Keystore encryption and biometric unlock indicator.

---

## 4. App-Level Trader Status & Legal Declarations

### 4.1 Trader Status (EU/UK DSA Regulation)
- **Status Selection**: `Yes, my trader status applies to this app`
- **Justification**: Trader status declared in accordance with EU/UK Digital Services Act (DSA) requirements. Verified trader contact details are displayed on the Google Play Store listing for users in the EEA and UK.

### 4.2 Legal URLs & Links
- **Terms of Service URL**: `https://l1khith.github.io/CashBuddy/#terms`
- **Privacy Policy URL**: `https://l1khith.github.io/CashBuddy/#privacy`
- **Official App Website**: `https://l1khith.github.io/CashBuddy/`
- **Support & Developer Contact**: `likid2d21@gmail.com`

### 4.3 Production Release Details
- **Release Name**: `1.0.6 (7) - Production Launch`
- **Release Notes (`en-GB`)**:
```text
<en-GB>
• Offline-First Smart Tracking: Seamlessly logs incoming and outgoing UPI transactions with 100% on-device privacy.
• Zero Network & Zero SMS: Complete protection for your financial data—no internet access or SMS read permissions required.
• Instant Notification Intake: Lightweight background detection for bank and payment alerts.
• Biometric Security: Hardware-backed keystore encryption and biometric lock protection.
• Performance & Speed: Single-DEX architecture and baseline profile optimisations for ultra-fast startup and smooth scrolling.
</en-GB>
```

