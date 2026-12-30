# Smart Family Finance — AI Handoff Specification

Paste this file into any AI coding assistant (alongside the repository) whenever requesting bug fixes, upgrades, security audits, or native Android/Kotlin porting.

---

## 1. Architecture & Runtime Overview
- **Stack**: React 19 + TypeScript + Vite 8 + Tailwind CSS v4 (`@import "tailwindcss";` with `@custom-variant dark (&:where(.dark, .dark *));`) + Express (`server.ts`).
- **PWA**: `vite-plugin-pwa` with `public/pwa-192x192.png`, `public/pwa-512x512.png`, `public/pwa-maskable-512x512.png`, `public/apple-touch-icon.png`, `public/icon.svg`.
- **Entry & Scripts** (`package.json`):
  - Dev: `tsx server.ts` (Express serving API routes + Vite middleware on port **3000**).
  - Build: `npm run build` (`vite build` outputs `dist/`).
  - Production: `node server.ts`.
- **CRITICAL HMR Patch (`server.ts`)**: Keep the `/@vite/client` middleware patch in `server.ts` when `ENABLE_HMR !== 'true'`. It neutralizes Vite 8's hardcoded `transport.connect(createHMRHandler(handleMessage))` targeting port `24678` in proxied Cloud Run environments while keeping CSS updates intact. Do not remove it.

---

## 2. Non-Negotiable Product & Engineering Constraints
1. **100% Offline-First, Zero Cloud Accounts**: All user financial records live strictly on-device (`IndexedDB` primary + `localStorage` fast fallback). Do NOT add mandatory login, Firebase, or server databases unless explicitly requested.
2. **No Background Polling Loops**: Live market rates/prices sync **at most once on app open** (`hasSyncedOnOpenRef` inside `FinanceContext.tsx` when `settings.syncOnOpen !== false && navigator.onLine`) or on explicit manual button tap. Do NOT introduce background `setInterval` fetch loops.
3. **Exact Integer-Paise Accounting**: Store ALL monetary values as integer paise (`1 INR = 100 paise`) using `src/lib/money.ts` (`toPaise`, `fromPaise`, `addPaise`, `pctOfPaise`). Never store floating-point rupees inside `FinanceState`.
4. **Amount Privacy Masking**: Format all displayed currency values via `formatINR` / `formatINRCompact` so toggling `settings.hideAmounts` masks every balance globally (`₹••••••`).
5. **Internal Transfer Isolation**: Transactions with `type === 'transfer'` move funds between family members and MUST NEVER be counted in household income, expenses, or savings totals.
6. **Verified-Before-Save Imports**: Both Receipt OCR (`ReceiptScanModal.tsx`) and SMS/CSV import (`StatementImportModal.tsx`) require explicit user review before committing transactions to state.
7. **Design Hygiene**: Support both light and dark modes (`dark:*` classes). Avoid static pill badges and thick `border-l-4` accent stripes. Use `tabular-nums` for aligned monetary columns and 44px+ mobile touch targets.

---

## 3. Key File Map
```
/server.ts                               # Express API proxy + Vite middleware + HMR patch
/src/App.tsx                             # 6-tab shell (home, transactions, budget, savings, markets, more) + AppLockScreen + modals
/src/types/finance.ts                    # Canonical TypeScript interfaces for FinanceState, BillDeadline, CachedMarketOverview, etc.
/src/context/FinanceContext.tsx          # Central state provider, CRUD actions, IndexedDB sync, on-open market sync, PIN lock/auto-lock
/src/lib/
  money.ts                               # Integer-paise math, INR formatters, global privacy mask, simpleHashPin
  accounting.ts                          # Monthly cashflow equation, Net Worth, duplicate detector, member contributions
  calculators.ts                         # FY 2025-26/2026-27 Old/New Tax, HRA, EMI, Prepayment, SIP, Lumpsum, FD, RD, PPF, CAGR, GST
  strategies.ts                          # 24 budgeting/savings strategies + planningIncomeOverridePaise support
  intelligence.ts                        # Deterministic offline rule-based insight engine
  sync.ts                                # Conflict-free multi-device mergeFinanceStates (fingerprint + timestamp dedupe)
  storage.ts                             # localStorage read/write + AES-256-GCM encrypted backup export/import
  indexedDb.ts                           # Async IndexedDB wrapper (smart_family_finance_db / kv / household_state_v1)
  imageCompress.ts                       # Client-side Canvas JPEG compressor for receipt photos
  ocr.ts                                 # Offline Tesseract.js receipt OCR + Indian merchant/date/total/GST parser
  statementParser.ts                     # Offline Indian bank CSV & UPI/Card/Bank SMS parser
  marketPrices.ts                        # Client wrappers for /api/market-prices, /api/live-overview, /api/mf-search
  exporters.ts                           # 12-sheet ExcelJS (.xlsx), jsPDF (.pdf), and CSV exporters
  i18n.ts                                # English ('en') & Hindi ('hi') dictionary
  seedData.ts                            # Realistic Indian sample household (Sharma Family) + 8 billDeadlines
/src/components/
  common/UI.tsx                          # Card, SectionHeading, SheetModal, InputField, MemberAvatar, button tokens
  common/AppLockScreen.tsx               # 4-digit PIN gate overlay
  common/PWAInstallButton.tsx            # A2HS install prompt
  modals/TransactionModal.tsx            # Add/edit income, expense, saving, debt payment, internal transfer
  modals/ReceiptScanModal.tsx            # Camera/gallery + compressReceiptImage + offline OCR + review form
  modals/StatementImportModal.tsx        # Paste SMS / Upload CSV + duplicate flags + bulk import
  views/HomeView.tsx                     # Net Worth, Safe-to-Spend Today, Upcoming Deadlines, KPIs, equation strip, charts
  views/TransactionsView.tsx             # Ledger with filters, receipt preview, duplicate indicator, Scan & Import buttons
  views/BudgetView.tsx                   # Custom in-hand salary input + 24-strategy selector
  views/SavingsView.tsx                  # Shared/individual goals & multi-member contributions
  views/MarketsView.tsx                  # Live Gold 24K / Silver 999 / Platinum INR, Nifty/Sensex/USD-INR, invested-only holdings
  views/MoreView.tsx                     # Hub routing to Family, Debt, Investments, Calculators, Calendar, Tax Tracker, Freedom, Insights, Reports, Export, Settings
  views/CalendarView.tsx                 # Bill, renewal & Indian tax deadlines with Mark Paid rolling dates forward
  views/TaxTrackerView.tsx               # Live 80C / 80D / 80CCD(1B) NPS caps + instant Old vs New Regime comparison
  views/FamilyView.tsx                   # Member CRUD, member PIN locks, share link, multi-device sync bundle merge
  views/DebtView.tsx                     # Loans, EMIs, Snowball vs Avalanche, amortization schedule
  views/InvestmentsView.tsx              # Portfolio CRUD, AMFI MF search, live symbol binding
  views/CalculatorsView.tsx              # Full Indian calculator suite + saved calculations
  views/FreedomView.tsx                  # FIRE number & 5/10/15/20-year projections
  views/IntelligenceView.tsx             # Rule-based insights with accept/dismiss persistence
  views/ExportReportsView.tsx            # Consolidated reports + .xlsx / .pdf / .csv download buttons
  views/SettingsView.tsx                 # Theme, Hindi, privacy mask, evening reminder, App PIN lock, auto-lock, Sync-on-Open, IndexedDB usage, encrypted backup, reset
```

---

## 4. Backend API Contracts (`server.ts`)
- `GET /api/health` → `{ status: 'ok' }`
- `GET /api/live-overview` → Fetches Yahoo Finance spot metals (`GC=F`, `SI=F`, `PL=F`), FX (`INR=X`), and Indian indices (`^NSEI`, `^BSESN`). Converts troy oz (`31.1034768` g) × `INR=X` into per-gram INR spot prices. Returns `{ ok, fetchedAt, usdInr, metals: { gold24k, silver, platinum }, indices: { nifty50, sensex } }`.
- `POST /api/market-prices` → Body `{ items: [{ symbol, assetType }] }`. Resolves AMFI scheme codes (`api.mfapi.in`), NSE/BSE Yahoo tickers (`*.NS`, `*.BO`), and `GOLD_INR_GRAM`. Returns `{ ok, results: LiveMarketQuote[] }`.
- `GET /api/mf-search?q=<query>` → Proxies `api.mfapi.in/mf/search` returning `{ results: [{ schemeCode, schemeName }] }`.

---

## 5. Core Accounting Invariants (Do Not Break)
- **Monthly Cash Flow Equation**: `closingBalancePaise = openingBalancePaise + incomePaise - expensePaise - savingsPaise - debtPaymentPaise`
- **Household Net Worth**: `liquidCashPaise + totalSavingsPaise + totalInvestmentsValuePaise - totalDebtPaise`
- **Indian Tax Rule Version (`src/lib/calculators.ts`)**: FY 2025-26 / 2026-27 (New Regime standard deduction ₹75,000, Section 87A rebate making taxable income ≤ ₹12,00,000 pay ₹0 tax; Old Regime standard deduction ₹50,000, 80C ₹1.5L, 80D up to ₹1L, 80CCD(1B) NPS ₹50k, HRA). Keep future budget updates parameterized inside `TAX_RULE_VERSION`.
- **Multi-Device Merge (`src/lib/sync.ts`)**: Compares content fingerprint before timestamps so identical records are counted under `skippedDuplicates` instead of overwritten.

---

## 6. Verification Checklist for Future Changes
1. Type-check & lint: `npm run lint` (`tsc --noEmit`).
2. Production build: `npm run build` (`vite build`).
3. Verify live server endpoints: `curl http://localhost:3000/api/health` and `curl http://localhost:3000/api/live-overview`.
4. Verify math invariants via `npx tsx -e` whenever editing `accounting.ts`, `calculators.ts`, `strategies.ts`, or `sync.ts`.
5. When compiling a standalone Capacitor APK, remember to point `src/lib/marketPrices.ts` at a deployed HTTPS instance via `VITE_API_BASE` if live rates are desired inside `capacitor://localhost`.
