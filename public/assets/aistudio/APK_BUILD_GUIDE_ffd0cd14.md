# Smart Family Finance — AI-Ready Android APK Build & Rebuild Specification

> **How to use this file:** Give this entire file to any AI coding assistant (along with the project folder if wrapping via Capacitor, or standalone if rebuilding natively in Kotlin/Android Studio) so it can build, test, and sign the exact same **Smart Family Finance** Android `.apk` with zero missing features or math errors.
>
> **Environment Note:** Cloud web sandboxes without JDK 17+, Gradle, and the Android SDK cannot directly output a signed binary `.apk`. Build the final `.apk` on a local machine (or GitHub Actions / CI runner) with Android SDK installed, or use **Option C (PWABuilder)** from a published HTTPS URL.

---

## 0. Copy-Paste Master Prompt for Any AI Builder

```text
Build and package the complete "Smart Family Finance" Android application (package ID: com.smartfamilyfinance.app, market: India, currency: INR ₹, offline-first, no cloud account, no background polling loops).
Follow every specification, accounting invariant, data schema, tax rule, API contract, and QA check inside APK_BUILD_GUIDE.md.
Choose Path A (Capacitor wrapping the existing React/Vite dist/) if the web source repo is attached, or Path B (Native Kotlin + Jetpack Compose + Room SQLite + ML Kit OCR) if building a pure native Android project.
Verify all monetary math uses integer paise (1 INR = 100 paise), internal transfers never inflate income/expenses, live market rates sync strictly once on app open (or manual tap) with offline caching, and produce both a debug APK for device testing and a release-signed APK.
```

---

## 1. Exact Product Blueprint (Parity Specification)

### Core Architecture Rules (Do Not Violate)
1. **100% Offline-First, Zero Login/Cloud**: All user data lives locally on-device (`IndexedDB` + `localStorage` fallback for Capacitor/PWA; `Room` SQLite for native Kotlin). No mandatory signup, no ads, no bank passwords.
2. **No Background Processes**: Live market prices sync **at most once on app open** (only when `syncOnOpen` is enabled and the device is online) or when the user taps **Refresh Rates Now**. Never schedule background `setInterval` / `WorkManager` / `AlarmManager` polling loops.
3. **Integer-Paise Exact Arithmetic**: Store every monetary amount as `Long` / integer **paise** (`1 INR = 100 paise`). Never store floating-point rupees in state/database.
4. **Global Amount Privacy Mask**: Provide a header Eye/EyeOff toggle (`hideAmounts`) that masks every `₹` balance across all screens (`₹••••••`).
5. **Internal Transfer Isolation**: Transfers between family members (`type === 'transfer'`) must NEVER be counted inside household Income, Expenses, or Savings totals.
6. **Verified-Before-Save Imports**: Receipt OCR and Bank CSV / UPI SMS imports must always open a review screen where the user can edit/deselect rows before saving.
7. **Language & Theme**: Full Light & Dark mode support + English (`en`) and Hindi (`hi`) interface localization.

### Canonical Equations
- **Monthly Cash Flow Equation**:
  `closingBalancePaise = openingBalancePaise + incomePaise - expensePaise - savingsPaise - debtPaymentPaise`
- **Household Net Worth**:
  `netWorthPaise = liquidCashPaise + totalSavingsPaise + totalInvestmentsValuePaise - totalDebtPaise`
- **Safe-to-Spend Today**:
  `remainingPaise = max(0, (planningIncomeOverride || actualIncome || expectedIncome) - (expensePaise + savingsPaise + debtPaymentPaise))`
  `safeToSpendPerDayPaise = round(remainingPaise / daysLeftInMonth)`

### Navigation: 6 Primary Tabs
1. **Home**: Combined Family vs Individual toggle, Month switcher, Net Worth hero banner, **Safe-to-Spend Today** daily budget meter, **Upcoming Bills & Deadlines** (next 3 items), 6 KPI cards, Monthly Cash Flow Formula strip with **Sync Recurring**, 5-month Income/Expense/Savings bar chart, Expense category donut chart, Active Strategy progress, Family Contributions, Investment Mix, Top 3 Insights, Recent Activity.
2. **Transactions**: Search + Period (`day | week | month | year | all`) + Type/Category/Payment/Member filters, duplicate warning indicator, **Add Entry** (Income, Expense, Saving, Debt/EMI, Internal Transfer), **Offline Receipt Scanner** (camera/gallery + client-side JPEG compression maxWidth 1024 / quality 0.68 + on-device OCR), **Offline SMS / CSV Importer** (auto debit/credit, category guess, payment method guess, duplicate detection).
3. **Budget (24-Strategy Saving Engine)**: Editable **Monthly In-Hand Salary / Planning Budget** input card + all **24 strategies**:
   - *Budget Allocation (1–10)*: 50/30/20, 70/20/10, 60/20/20, 80/20, Zero-Based, Pay Yourself First, Envelope, Reverse Budgeting, Values-Based, Custom Percentage.
   - *Savings (11–20)*: 52-Week Challenge, 30-Day Challenge, No-Spend Challenge, Round-Up Savings, Automatic Monthly Savings, Emergency Fund (6× essential + EMI), Sinking Funds, Incremental Savings, Goal-Based Savings, Expense Reduction.
   - *Debt (21–24)*: Debt Snowball, Debt Avalanche, Extra EMI Repayment, Debt Consolidation Comparison.
4. **Savings**: Shared family & individual goals (Emergency, House, Vehicle, Education, Marriage, Vacation, Retirement, Custom), multi-member contributions, progress %, target date tracking.
5. **Markets**: Live INR spot rates (**Gold 24K** per 1g & 10g, **Silver 999** per 1g & 1kg, **Platinum** per 1g & 10g), **NIFTY 50**, **SENSEX**, **USD/INR**, plus **only the stocks, mutual funds, SIPs, and gold holdings the user has invested in** (Units, Latest Price/NAV, Current Value, P&L). Displays cached `"Last synced"` timestamp offline + manual **Refresh Rates Now** button.
6. **More**:
   - **Family Management**: Member CRUD, member-level 4-digit PIN locks, app share link, **Multi-Device Conflict-Free Sync** (export/import JSON bundle merging new records and skipping exact duplicates via content fingerprint).
   - **Debt & Loan Manager**: Loans, EMIs, Snowball vs Avalanche comparison, extra monthly payment simulator, full amortization schedule to `₹0`.
   - **Investment Tracker**: FD, RD, PPF, EPF, NPS, Mutual Funds, SIP, Stocks, Gold, Real Estate, Other. Live symbol linking (AMFI scheme code search + NSE/BSE tickers + `GOLD_INR_GRAM`).
   - **Bill & Tax Calendar**: Track EMIs, Credit Cards, Insurance renewals, PPF/80C (Mar 31), Advance Tax, ITR (Jul 31), School Fees, Utilities. **Mark Paid** auto-advances recurring monthly/yearly due dates.
   - **Tax-Saving Tracker (FY 2025-26 / 2026-27)**: Auto-calculated progress bars for **Section 80C (₹1,50,000)**, **Section 80D (₹25,000 / ₹50,000 senior parents)**, **80CCD(1B) NPS (₹50,000)**, HRA input, and instant **Old vs New Regime** recommendation.
   - **Financial Calculators (13 tools)**: Tax (Old vs New), HRA, SIP & Step-Up SIP, Lumpsum, FD, RD, PPF, CAGR, EMI, Loan Prepayment, Inflation, GST (inclusive/exclusive), Term Insurance.
   - **Financial Freedom (FIRE)**: 5, 10, 15, 20-year wealth milestones.
   - **Financial Insights**: Deterministic offline rule-based money alerts with accept/dismiss persistence.
   - **Reports & Export Centre**: Genuine **12-sheet Excel `.xlsx`**, printable **PDF**, and **CSV** exports.
   - **Settings & Privacy**: Light/Dark mode, English/Hindi switch, `hideAmounts` toggle, **Daily Evening Reminder** (default `20:00` / 8:00 PM checked on open & app resume), **App-Wide 4-Digit PIN Lock** + Inactivity Auto-Lock (`Off / 2 / 5 / 15 min`), **Sync Live Prices on App Open** toggle, IndexedDB/local storage usage display, **AES-256-GCM Encrypted Backup & Restore**, local audit log, sample-data reset.

### Exact FY 2025-26 / 2026-27 Indian Tax Rules
- **New Regime**: Standard deduction `₹75,000`. Section 87A rebate makes taxable income `≤ ₹12,00,000` pay `₹0` tax. Add 4% health & education cess.
- **Old Regime**: Standard deduction `₹50,000`, 80C cap `₹1,50,000`, 80D cap `₹25,000` (up to `₹1,00,000` with senior parents), 80CCD(1B) NPS cap `₹50,000`, HRA exemption `min(HRA received, rent − 10% basic, 50% metro / 40% non-metro basic)`. Slabs: 0–2.5L (0%), 2.5–5L (5%), 5–10L (20%), >10L (30%), +4% cess.

### Live Market API Contracts (Optional Online-Only Layer)
When building an APK, host `server.ts` once on HTTPS (Cloud Run / Render / Fly.io) OR call these public endpoints directly from native OkHttp:
- **`GET /api/live-overview`**: Yahoo Finance `INR=X`, `GC=F`, `SI=F`, `PL=F`, `^NSEI`, `^BSESN` (`https://query1.finance.yahoo.com/v8/finance/chart/{ticker}?interval=1d&range=5d`). Convert troy oz to INR/gram using `(usdPrice * usdInr) / 31.1034768`.
- **`POST /api/market-prices`**: Body `{ items: [{ symbol, assetType }] }`.
  - Mutual funds (`5–7 digit AMFI code`): `https://api.mfapi.in/mf/{code}`
  - Stocks/ETFs: Yahoo chart API (`*.NS`, `*.BO`, or `*.US` × `INR=X`)
  - Gold: Yahoo `GC=F` × `INR=X` / `31.1034768`
- **`GET /api/mf-search?q=<query>`**: `https://api.mfapi.in/mf/search?q={query}`

### Encryption & Sync File Formats
- **Encrypted Backup (`.json`)**: Web Crypto `PBKDF2` (SHA-256, 100,000 iterations, random 16-byte salt) → `AES-256-GCM` (random 12-byte IV). JSON fields: `{ encrypted: true, algorithm: 'AES-256-GCM', exportedAt, salt, iv, ciphertext }`.
- **Conflict-Free Multi-Device Merge**: Compare content fingerprint (`date|type|amountPaise|category|description|memberId`) before timestamps so identical records are counted as `skippedDuplicates` instead of overwriting or duplicating.

---

## 2. Path A (Recommended): Wrap Existing React/Vite Repo into an Offline APK via Capacitor

### Prerequisites
- Node.js 20+, JDK 17+, Android Studio (with Android SDK API 34/35).

### Step 1: Point Live API Calls to Your Hosted Backend (Only If You Want Live Rates Inside APK)
In `src/lib/marketPrices.ts`, prepend an optional env base URL:
```ts
const API_BASE = (import.meta.env.VITE_API_BASE || '').replace(/\/$/, '');
// Replace fetch('/api/...') with fetch(`${API_BASE}/api/...`)
```
Create `.env.production` before building:
```env
VITE_API_BASE=https://your-deployed-server.example.com
```
*(Leave empty if you only need 100% offline features — all offline features work with zero server.)*

### Step 2: Build Web Bundle
```bash
npm install
npm run lint
npm run build
```
Confirm `dist/index.html`, `dist/sw.js`, and `dist/pwa-512x512.png` exist.

### Step 3: Initialize Capacitor & Add Android
```bash
npm install @capacitor/core @capacitor/cli @capacitor/android
npx cap init "Smart Family Finance" "com.smartfamilyfinance.app" --web-dir dist
npx cap add android
npx cap sync android
```

### Step 4: Android Permissions (`android/app/src/main/AndroidManifest.xml`)
Include only these minimal permissions (do NOT request `READ_SMS` or `READ_CONTACTS`):
```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
```
Enable camera file chooser & clear icon assets:
- In Android Studio: **Right-click `app` → New → Image Asset** → select `public/pwa-512x512.png` as foreground layer with background `#059669`.
- Set `android:usesCleartextTraffic="false"` in `<application>` for production security.

### Step 5: Build Debug APK (Quick Install)
```bash
cd android
./gradlew assembleDebug
```
Output: `android/app/build/outputs/apk/debug/app-debug.apk`

### Step 6: Sign & Build Release APK
```bash
keytool -genkey -v -keystore sff-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias sff
```
In `android/app/build.gradle`, configure `signingConfigs.release` (never commit the keystore or password to git!), or in Android Studio choose **Build → Generate Signed Bundle / APK → APK → V2 Signature → release**.
Output: `android/app/release/app-release.apk`

### Step 7: Optional GitHub Actions Automated APK Build
Add `.github/workflows/build-apk.yml` so any push builds `app-debug.apk` automatically in the cloud:
```yaml
name: Build Android APK
on: [workflow_dispatch]
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-node@v4
        with: { node-version: 20 }
      - uses: actions/setup-java@v4
        with: { distribution: 'temurin', java-version: 17 }
      - run: npm ci && npm run build
      - run: npx cap sync android
      - run: cd android && chmod +x gradlew && ./gradlew assembleDebug
      - uses: actions/upload-artifact@v4
        with:
          name: SmartFamilyFinance-debug-apk
          path: android/app/build/outputs/apk/debug/app-debug.apk
```

---

## 3. Path B: Pure Native Android Rebuild Spec (Kotlin + Jetpack Compose)

If instructing an AI to build a standalone native Android project from scratch instead of Capacitor, use this stack:
- **Language / UI**: Kotlin 2.x, Jetpack Compose + Material 3, dynamic Light/Dark theme (`#059669` emerald primary, tabular numerals `fontFeatureSettings = "tnum"`).
- **Persistence**: Room (SQLite) storing `FamilyMember`, `Transaction`, `Category`, `SavingsGoal`, `GoalContribution`, `Loan`, `Investment`, `BillDeadline`, `RecurringSchedule`, `SavedCalculation`, `AppSettings`, `CachedMarketOverview`, `AuditLogEntry` — all amounts as `Long` paise.
- **Offline Receipt OCR**: Google ML Kit Text Recognition (`com.google.mlkit:text-recognition` bundled on-device model) + Bitmap JPEG compression (max width `1024px`, quality `68`).
- **SMS / CSV Import**: Paste-based SMS alert parser + Android Storage Access Framework (`ActivityResultContracts.OpenDocument`) CSV reader (avoid `READ_SMS` Play Store restriction).
- **Networking (On-Open Only)**: OkHttp + kotlinx.serialization triggered once in `MainActivity`/`ViewModel` startup when `settings.syncOnOpen && isOnline`, caching results in Room. **Zero `WorkManager` periodic jobs.**
- **Exports**: Apache POI / `excel` writer (12-sheet `.xlsx`), Android `PdfDocument` (PDF), and UTF-8 CSV via `FileProvider` share sheet.
- **Security**: `EncryptedSharedPreferences` / Android Keystore for optional 4-digit PIN hash & AES-256-GCM encrypted `.json` backups. Optional `BiometricPrompt` unlock.
- **Evening Reminder**: Local one-shot check on app resume + optional user-enabled `AlarmManager` daily notification at `20:00` (user can disable).
- **Localization**: `res/values/strings.xml` (English) and `res/values-hi/strings.xml` (Hindi).

---

## 4. Path C (Fastest, 1 Minute, Zero Code): PWABuilder / Bubblewrap TWA APK

Best when you already have the app published to a live HTTPS URL:
1. Publish the app (e.g., AI Studio **Publish** → Cloud Run HTTPS URL).
2. Open **https://www.pwabuilder.com/** and paste the HTTPS URL.
3. Verify the PWA Manifest, Service Worker (`sw.js`), and icons pass.
4. Click **Package for Stores → Android → Generate Package**.
5. Download the ZIP containing the signed **`.apk`** and **`.aab`**.

---

## 5. Mandatory Real-Device QA Checklist (Before Sharing APK)

- [ ] **Offline First Launch**: Enable Airplane Mode, launch app — Home, sample Sharma Family records, charts, calculators, and 24 strategies load instantly with zero errors.
- [ ] **Paise Accounting Accuracy**: Add income, expense, saving, EMI, and internal transfer. Verify `Closing = Opening + Income − Expense − Saving − Debt` and internal transfers do NOT alter totals.
- [ ] **Privacy Toggle & PIN Lock**: Toggle header Eye icon (`₹••••••`). Set a 4-digit App Lock PIN in Settings, kill and reopen the app, confirm PIN screen blocks access until unlocked, and test auto-lock timer.
- [ ] **Receipt OCR + Compression**: Capture a real Indian bill via camera, confirm JPEG compression % saved, verify merchant/date/total/GST review screen before save.
- [ ] **SMS / CSV Import**: Paste multiple HDFC/ICICI/UPI SMS alerts (including `"Dear Customer, ... to DMart Retail"`). Confirm accurate merchant names, categories, dates, and duplicate skipping.
- [ ] **Live Markets (On-Open Only)**: Go online, reopen app (or tap **Refresh Rates Now**). Confirm Gold 24K (1g/10g), Silver 999 (1g/1kg), Platinum (1g/10g), NIFTY 50, SENSEX, USD/INR, and only invested holdings update. Go offline again and confirm cached values + timestamp remain visible.
- [ ] **Bill Calendar & Tax Tracker**: Mark a monthly EMI paid and confirm next due date advances by 1 month. Add a PPF/health-insurance entry and verify 80C/80D bars update accurately.
- [ ] **Family Multi-Device Sync**: Export Sync Bundle from Phone A → Import & Merge on Phone B → confirm new entries appear and identical records are skipped (no duplicates).
- [ ] **Backups & Exports**: Create AES-256-GCM password-protected backup, restore it with right/wrong password. Open exported `.xlsx` (12 sheets) and `.pdf` on device.
