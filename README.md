# Sortbox — Offline Smart SMS Organizer for Android

A lightweight, **100% offline**, zero-sign-in replacement for Microsoft SMS Organizer built with **Kotlin + Jetpack Compose + Material 3 + Room**.

## Privacy Guarantee
- **Zero internet access:** `android.permission.INTERNET` is **not declared** in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml) and is absent from the compiled APK (verified via `aapt2 dump permissions`). Android OS blocks all outbound network calls. Note that `androidx.work` transitively merges `ACCESS_NETWORK_STATE` for job scheduling, which grants no internet access.
- **No sign-in, no cloud, no analytics:** All SMS messages, AI classifications, financial insights, and backups live strictly on-device.
- **Local Backup & Restore:** Export/import JSON backups via Android Storage Access Framework (SAF).

## Tech Stack (Lightweight Native)
- **Language & UI:** Kotlin 2.0.21 + Jetpack Compose (Material 3) with Light, Dark, **AMOLED Black**, and optional Material You dynamic color themes.
- **Storage:** Room (SQLite) + Jetpack DataStore Preferences.
- **Background Jobs:** WorkManager (`AutoCleanupWorker`) for scheduled cleanup of expired OTPs, promotions, and spam.
- **Android SMS Role:** Full `ROLE_SMS` eligibility (`SmsReceiver`, `MmsReceiver`, `HeadlessSmsSendService`, `OtpCopyReceiver` for one-tap Copy OTP in notification shade).

## 3-Tier Local AI Engine
Runs in **< 2 ms per SMS** with a **~5 KB** shipped model footprint (no heavy LLM download required):

1. **Tier 1 — Deterministic Extractor (`EntityExtractor.kt`)**
   - Indian TRAI/DLT sender header parser (`VM-HDFCBK-S`, `AD-MYNTRA-P`, etc.) + international heuristics
   - Context-aware **OTP extraction** (avoids false positives on promo codes & amounts)
   - **Transaction parser:** INR/USD/EUR/GBP amounts, Debit/Credit/Refund/Bill-Due/Failed intent, account/card last 4 digits, UPI Ref/UTR, merchant normalization, spend bucket tagging, available balance
   - **Reminder extractor:** Flight/Train PNRs, delivery tracking IDs, due dates
2. **Tier 2 — Self-Learning Naive Bayes Classifier (`NaiveBayesClassifier.kt`)**
   - Pre-calibrated log-linear weights in `assets/sms_model.json` across 6 categories: `PERSONAL`, `TRANSACTION`, `OTP`, `REMINDER`, `PROMOTION`, `SPAM`
   - **Continual On-Device Learning:** Moving a thread to a different category updates local sender overrides + token feedback weights stored in Room immediately
   - **Explainability:** Every message exposes a **"Why?"** button showing confidence score and matched features
3. **Tier 3 — Scam Guard, Spend Insights & Offline Q&A**
   - `ScamDetector.kt`: Phishing risk scorer (0–100) catching KYC expiry lures, fake lotteries, shortened URLs, suspicious TLDs, and unknown mobile impersonation
   - `LocalQueryEngine.kt`: Instant natural-language **"Ask Your Inbox"** answers (*"How much did I spend on food?"*, *"HDFC debits"*, *"Bills due"*, *"Latest OTP"*, *"Suspicious SMS"*)
   - `LocalModelProvider.kt`: Pluggable interface ready for optional **LiteRT / Gemma 3 1B** or **Gemini Nano** on supported devices without bloating the base APK

## Key Screens
- **Inbox:** Editorial header with `100% Offline` badge, Active OTP hero card with one-tap copy, filter pills with unread counts, search, and live **Test AI** SMS simulator.
- **Thread View:** Inline smart cards (Transaction, Reminder, Scam Warning), one-tap OTP copy, **On-Device Summary**, **"Why?"** AI explanation card, and **"Move Category (Teach AI)"** menu.
- **Finance:** Total spent/credits/refunds hero card, category spending bars, top merchants, and recent transaction ledger.
- **Reminders:** Upcoming bills, flights, trains, and deliveries with completion checkboxes.
- **Spam & Cleanup:** Scam Guard quarantine, one-tap cleanup buckets, and scheduled auto-cleanup rules.
- **Settings & Privacy:** Theme picker (System / Light / Dark / AMOLED), Material You toggle, Default SMS App (`ROLE_SMS`) setup, device SMS sync, local JSON backup/restore, and AI memory reset.

## Build & Test
```bash
# Run JVM unit tests for the offline AI engine & NL query parser
gradle testDebugUnitTest

# Build debug APK
gradle assembleDebug

# Build minified release APK (R8 + resource shrinking)
gradle assembleRelease
```

APK output path: `app/build/outputs/apk/debug/app-debug.apk`
