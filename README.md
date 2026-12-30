<p align="center">
  <img src="docs/images/banner.png" alt="Sortbox — Private, on-device AI SMS Organizer for Android" width="100%" />
</p>

<p align="center">
  <a href="https://github.com/DeveKid/sortbox/releases/latest"><img src="https://img.shields.io/github/v/release/DeveKid/sortbox?style=flat-square&color=6366F1" alt="Latest Release" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-34D399?style=flat-square" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/INTERNET%20Permission-None-10B981?style=flat-square" alt="No INTERNET Permission" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache--2.0-818CF8?style=flat-square" alt="Apache-2.0 License" /></a>
</p>

A lightweight, zero-sign-in, on-device AI replacement for Microsoft SMS Organizer built with **Kotlin + Jetpack Compose + Material 3 + Room**.

> **Download latest build:** Grab `app-debug.apk` from [**Sortbox v1.1.0 Releases**](https://github.com/DeveKid/sortbox/releases/tag/v1.1.0).

## Feature Previews

| Smart Inbox & Active OTP | Orders & Deliveries | Deduplicated Finance | Ask Your Inbox |
| :---: | :---: | :---: | :---: |
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_inbox.png" alt="Sortbox Smart Inbox" width="210" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_orders.png" alt="Orders and Deliveries" width="210" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_finance.png" alt="Deduplicated Finance Dashboard" width="210" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_ask_ai.png" alt="Ask Your Inbox with Time Filters" width="210" /> |
| Active OTP hero card with one-tap copy, clean sender sorting, and instant search | Unified shipment timelines grouped by AWB/ID with copyable tracking & delivery OTPs | Balances, recurring bills, CSV export, and time/bank/type/category filters | Time-scoped Q&A with expandable full SMS matches and **Open in thread** |

| Bottom-Anchored Thread View | Reminders (Bills & Travel) | Spam & Auto-Cleanup | Settings, Privacy & AI Tester |
| :---: | :---: | :---: | :---: |
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5_thread.png" alt="Thread View with Highlighted AI Match" width="210" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6_reminders.png" alt="Reminders for Bills and Travel" width="210" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7_cleanup.png" alt="Spam Guard and Cleanup" width="210" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/8_settings.png" alt="Settings and Local AI Classifier" width="210" /> |
| Latest messages anchored at bottom, AI match highlight, smart cards & **Why?** | Bills, flight & train PNRs with offline **Notify me** alerts & **Add to Calendar** | Scam Guard phishing risk scores, two-way cleanup & scheduled rules | Themes (System/Light/Dark/AMOLED), Material You, Backup v2 & **Test Local AI Classifier** |

> *Note: Previews are generated from the Sortbox UI design system and sample messages; they double as F-Droid/IzzyOnDroid store assets under [`fastlane/metadata/android/en-US/images/`](fastlane/metadata/android/en-US/images/).*

## Privacy Guarantee
- **Zero internet access:** `android.permission.INTERNET` is **not declared** in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml) and is absent from the compiled APK (verified automatically in CI via `aapt2 dump permissions`). Android OS blocks all outbound network calls. Note that `androidx.work` transitively merges `ACCESS_NETWORK_STATE` for job scheduling, which grants no internet access.
- **No sign-in, no cloud, no analytics:** All SMS messages, AI classifications, financial insights, and backups stay strictly on-device.
- **Lockscreen privacy:** OTP and banking notifications use `VISIBILITY_PRIVATE` so sensitive codes and amounts stay hidden until unlocked.
- **Explicit SMS onboarding:** On first launch, Sortbox shows a guided permission card (*Allow SMS Access*, *Set Default App*, *App Settings*, or optional *Try sample inbox*) instead of silently filling your inbox with dummy data.
- **Local Backup v2 & Restore:** Export and import JSON backups (including learned AI rules, pins/mutes, and manual category overrides, with deduplication) directly via Android Storage Access Framework (SAF).

## Tech Stack (Lightweight Native)
- **Language & UI:** Kotlin 2.0.21 + Jetpack Compose (Material 3) with System, Light, Dark, **AMOLED Black**, and optional Material You dynamic color themes plus a custom Adaptive Icon.
- **Storage:** Room (SQLite) + Jetpack DataStore Preferences.
- **Background Jobs:** WorkManager (`AutoCleanupWorker` for two-way cleanup of expired OTPs, promotions, and spam; `ReminderNotificationWorker` for offline bill/travel alerts without `SCHEDULE_EXACT_ALARM`).
- **Android SMS Role:** Full `ROLE_SMS` support (`SmsReceiver` with contact lookup & `Telephony.Sms` persistence, `SmsNotificationActionReceiver` for **Mark Read** / **Inline Reply** / thread deep-links, `MmsReceiver`, `HeadlessSmsSendService`, `OtpCopyReceiver`).

## 3-Tier Local AI Engine
Runs on-device in **< 2 ms per SMS** with a **~5 KB** shipped model footprint (no heavy LLM download required):

1. **Tier 1 — Deterministic Extractor ([`EntityExtractor.kt`](app/src/main/java/com/sortbox/sms/ai/EntityExtractor.kt))**
   - Indian TRAI/DLT sender header parser (`VM-HDFCBK-S`, `AD-MYNTRA-P`, etc.) + international heuristics and safe phone normalization (prevents contact-name collisions)
   - Context-aware **OTP extraction** (avoids false positives on promo codes & amounts)
   - **Transaction parser:** INR/USD/EUR/GBP amounts, Debit/Credit/Refund/Bill-Due/Failed intent, account/card last 4 digits, UPI Ref/UTR, merchant normalization, spend bucket tagging, available balance, and loan/offer noise filtering
   - **Orders & logistics extractor:** Detects Delhivery, Porter, Dunzo, Borzo, WeFast, Ekart, BlueDart, Shadowfax, live tracking links, AWB/order IDs, delivery OTPs, and shipment statuses
   - **Reminder extractor:** Flight/Train PNRs and bill due dates (excluding scheduled maintenance notices from bills/reminders)
2. **Tier 2 — Self-Learning Naive Bayes Classifier ([`NaiveBayesClassifier.kt`](app/src/main/java/com/sortbox/sms/ai/NaiveBayesClassifier.kt))**
   - Pre-calibrated log-linear weights in [`assets/sms_model.json`](app/src/main/assets/sms_model.json) across `PERSONAL`, `SHOPPING` (Orders), `TRANSACTION` (Finance), `OTP`, `REMINDER`, `PROMOTION`, and `SPAM`
   - Includes Devanagari (Marathi/Hindi) promotional SMS rules
   - **Continual On-Device Learning:** Moving a thread to another category updates local sender overrides and token weights in Room immediately
   - **Explainability:** Every message exposes a **"Why?"** button showing confidence score and matched features
3. **Tier 3 — Deduplication, Analytics, Scam Guard & Offline Q&A**
   - [`TransactionDeduplicator.kt`](app/src/main/java/com/sortbox/sms/ai/TransactionDeduplicator.kt): Merges duplicate `systemSmsId` rows, exact `upiRef` repeats, identical normalized bodies within 72h (preserving distinct `upiRef`s), and dual-route bank alerts within 24h
   - [`FinanceAnalytics.kt`](app/src/main/java/com/sortbox/sms/ai/FinanceAnalytics.kt): Extracts latest account balances per bank/last-4, detects monthly recurring charges/SIPs/EMIs (flagging price changes ≥ 4.5%), and exports formula-safe RFC-4180 CSV
   - [`ShipmentGrouper.kt`](app/src/main/java/com/sortbox/sms/ai/ShipmentGrouper.kt): Groups multi-message delivery updates sharing the same AWB/order ID into one unified shipment timeline
   - [`ScamDetector.kt`](app/src/main/java/com/sortbox/sms/ai/ScamDetector.kt): Phishing risk scorer (0–100) catching KYC expiry lures, fake lotteries, shortened URLs, suspicious TLDs, and unknown mobile impersonation
   - [`LocalQueryEngine.kt`](app/src/main/java/com/sortbox/sms/ai/LocalQueryEngine.kt): Time-filtered **"Ask Your Inbox"** answers (*"Bills due"*, *"Total spent"*, *"Food spend"*, *"My deliveries"*, *"Latest OTP"*, *"Suspicious SMS"*) returning deduplicated totals and ranked actual message matches
   - [`LocalModelProvider.kt`](app/src/main/java/com/sortbox/sms/ai/LocalModelProvider.kt): Pluggable interface ready for optional **LiteRT / Gemma 3 1B** or **Gemini Nano** on supported devices without bloating the base APK

## Key Screens
- **Inbox:** Clean Sortbox header, Active OTP hero card with one-tap copy, filter pills with unread counts, search, and quick access to Ask AI and Settings.
- **Orders & Deliveries:** Dedicated bottom tab grouping multi-step delivery updates by AWB/order ID into expandable shipment timelines with copyable IDs, delivery OTP chips, and time-range filters.
- **Finance:** Deduplicated spend/credits/refunds hero card, latest parsed bank balances, detected monthly recurring charges, formula-safe CSV export, universal time/bank/type filters, and tappable category drill-down.
- **Ask Your Inbox:** Bottom-sheet NL search with time-range pills, strict deduplicated `Bills Due` matching, scrollable list of all matched messages with inline full-SMS expansion, and **Open in thread** navigation.
- **Thread View:** Bottom-anchored message list (`reverseLayout = true`) with floating jump-to-bottom button, `Matched from AI search` auto-scroll & highlight border, inline smart cards, **On-Device Summary**, **"Why?"** explanation card, and **"Move Category (Teach AI)"** menu.
- **Reminders:** Upcoming bills, flights, and trains with Active/Done/time filters, offline **Notify me** alerts (WorkManager), and zero-permission **Add to Calendar** button.
- **Spam & Cleanup:** Scam Guard quarantine, two-way one-tap cleanup buckets (expired OTPs, promos, spam), and scheduled auto-cleanup rules.
- **Settings & Privacy:** Theme picker (System / Light / Dark / AMOLED), Material You toggle, Default SMS App (`ROLE_SMS`) setup, device SMS sync, **Test Local AI Classifier** simulator, local JSON Backup v2/restore, and AI memory reset.

## Build & Test
```bash
# Run JVM unit tests (30 tests covering AI engine, NL query, dedupe, shipment timelines, finance analytics & reminders)
./gradlew testDebugUnitTest --no-daemon

# Build debug APK
./gradlew assembleDebug --no-daemon

# Build minified release APK (R8 + resource shrinking, ~1.7 MB)
./gradlew assembleRelease --no-daemon
```

APK output path: `app/build/outputs/apk/debug/app-debug.apk`

## Open-Source & F-Droid Publishing
Licensed under **Apache-2.0**. Fastlane metadata, icon, and phone screenshots are prepared under [`fastlane/metadata/android/en-US/`](fastlane/metadata/android/en-US/). See [`OPEN_SOURCE_PUBLISHING.md`](OPEN_SOURCE_PUBLISHING.md) for the F-Droid / IzzyOnDroid submission checklist once local testing is complete.
