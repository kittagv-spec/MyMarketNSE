# MyMarketScene — NSE India Market, Portfolio & F&O Terminal (Android)

[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%E2%80%9336)-3DDC84?logo=android&logoColor=white)](#apk-installation)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)](#tech-stack)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](#tech-stack)
[![APK Included](https://img.shields.io/badge/APK-MyMarketScene.apk%20(~27%20MB)-00C896)](#apk-installation)

**MyMarketScene** is a native Android market intelligence application for **NSE India** built with Kotlin and Jetpack Compose. It combines live All-NSE market movers, interactive candlestick & technical analysis charts, a cloud-synced portfolio valuation dashboard, price/RSI alerts, and a dedicated NSE F&O derivatives desk in a responsive Dark & Light terminal UI.

---

## APK Details & Download

A prebuilt Android APK is included directly in the root of this repository for quick sideloading on mobile devices:

| Property | Value |
| :--- | :--- |
| **APK File** | [`MyMarketScene.apk`](./MyMarketScene.apk) |
| **Approximate Size** | ~27 MB |
| **Package / Application ID** | `com.aistudio.nsemarket.kxprmw` |
| **Version** | `1.0` (`versionCode = 1`) |
| **Minimum Android Version** | Android 7.0 Nougat (API 24) |
| **Target / Compile SDK** | Android 16 (API 36) |
| **Build Variant** | Debug-signed (`assembleDebug`) |

---

## APK Installation

1. Download [`MyMarketScene.apk`](./MyMarketScene.apk) onto your Android phone (or tap **Raw** in GitHub to download directly).
2. Open the downloaded `.apk` file from your **Files** app or browser downloads.
3. If prompted, enable **Install unknown apps** for your browser or file manager in Android Settings.
4. Tap **Install**, launch **MyMarketScene**, and sign in with your **Google Account** to sync your portfolio, watchlist, and alerts across devices.

> **Note on Permissions:** The app requests only `INTERNET`, `ACCESS_NETWORK_STATE`, and optional `POST_NOTIFICATIONS` (on Android 13+) for triggered price/RSI alerts. No storage, camera, contacts, or location permissions are requested.

---

## Key Features

### 1. All-NSE Market Trends (`Market` Tab)
- **Live NSE Indices Carousel:** Real-time cards with intraday sparklines for **NIFTY 50**, **BANK NIFTY**, **INDIA VIX**, and **NIFTY IT**.
- **All-NSE Market Movers:** Filter across **All NSE**, **Top Gainers**, **Top Losers**, and **Most Active** securities—ingesting NSE's live `allSec` market variations, `NIFTY 500` constituents, and Yahoo Finance's NSE-wide equity screener with a 135+ multi-cap fallback universe.
- **IST Market Session & Breadth:** Live IST session status badge (`NSE PRE-OPEN`, `NSE LIVE IST`, `NSE AFTER-HRS`, `NSE WEEKEND`), Advance/Decline ratio, India VIX readout, and sector momentum heat chips.
- **On-Device NSE Trend Intelligence:** Quantitative market pulse summarizing regime, breadth sentiment score, leading sectors, risk watch, and actionable themes—computed locally on-device with no external API key required.
- **Instant NSE Search:** Search any NSE-listed stock symbol, company name, or sector to jump directly to its chart.

### 2. Portfolio Valuation Dashboard (`Portfolio` Tab)
- **Up to 25 Held Stocks:** Add, edit, or delete held NSE stocks with share quantities and optional average buy prices.
- **Live Valuation Hero Box:** Aligned summary displaying total **Portfolio Value**, **Invested** cost basis, **Total P&L (₹ & %)**, and **Today's P&L (₹ & %)**.
- **Allocation & Sorting:** Visual color-coded allocation mix bar and sorting by **Market Value**, **Total P&L %**, **Today %**, or **A–Z**.
- **Cloud Sync:** Stored securely per user in Firebase Firestore.

### 3. Dedicated NSE F&O Terminal (`F&O` Tab)
- **Index Benchmarks:** Switch between **NIFTY** (Lot 75) and **BANKNIFTY** (Lot 30) derivatives desks.
- **Option Chain & Volatility Telemetry:** Displays live Spot, **India VIX**, **PCR (OI)**, **Max Pain**, **1-Day (1σ)** and **5-Day (1σ)** expected move cones, plus **Call/Put OI Walls** or **VIX Move Cone** visualizations.
- **2×2 Positioning Matrix:** Interactive filters for **Long Momentum**, **Short Pressure**, **Short Covering**, and **Long Unwinding** with contract notional values, lot sizes, and turnover.
- **Toggleable Tab:** Show or hide the 5th F&O tab anytime via the **Terminal Settings (`⋮`)** menu or quick switch on the Market tab.

### 4. Interactive Technical Charts (`ChartAnalysisScreen`)
- **Chart Styles & Timeframes:** Switch between **Candlestick** and **Line/Area** views across `1D`, `1W`, `1M`, `3M`, `6M`, `1Y`, and `2Y`.
- **Technical Overlays & Oscillators:** Toggle **EMA(9)**, **EMA(21)**, **Bollinger Bands(20, 2)**, **RSI(14)**, and **MACD(12, 26, 9)**.
- **Quantitative Stock Forecast & Fundamentals:** On-device multi-indicator trend scoring, projected target range, key technical drivers, and company fundamentals (Market Cap, P/E, P/B, ROE, Dividend Yield, 52W range).

### 5. Cloud Watchlist & Smart Alerts (`Watchlist` & `Alerts` Tabs)
- **Watchlist:** Bookmark NSE stocks, view live quotes/sparklines, and attach personal entry notes (up to 500 characters).
- **Price & RSI Alerts:** Configure custom rules for **Price Above/Below**, **Day Gain/Drop %**, and **RSI(14) Overbought/Oversold** with one-tap live scanning, pause/resume controls, and local Android notifications.

### 6. Dark / Light Terminal Themes & Adaptive Layout
- **Terminal Settings (`⋮`):** Switch between **Auto (System)**, **Dark** (*Obsidian Quant*), and **Light** (*Dalal Daylight*) themes with persistent preferences.
- **Responsive UI:** Automatically adapts from a bottom `NavigationBar` on phones to a side `NavigationRail` on tablets and foldables (`>= 600dp`), with edge-to-edge system bar handling.

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Language & Build** | Kotlin `2.2.10`, Android Gradle Plugin `9.1.1`, Gradle Kotlin DSL, Java 17 |
| **UI & Design** | Jetpack Compose (BOM `2024.09.00`), Material Design 3, Navigation Compose `2.8.9`, Custom Canvas Charts, Local Fonts (`Space Grotesk`, `Inter`, `JetBrains Mono`) |
| **Architecture** | MVVM with `ViewModel`, Kotlin Coroutines & `StateFlow`, `collectAsStateWithLifecycle` |
| **Networking & Data** | Retrofit `2.12.0`, OkHttp `4.12.0` (with cookie session jar), Moshi `1.15.2`, NSE India & Yahoo Finance live market endpoints |
| **Auth & Cloud Persistence** | Firebase Authentication (Google Sign-In via Jetpack `CredentialManager` `1.5.0`), Cloud Firestore with strict user-scoped `firestore.rules` |
| **Testing** | JUnit 4, Kotlin Coroutines Test, Robolectric `4.16.1`, AndroidX Test Core |

---

## Project Structure

```text
.
├── MyMarketScene.apk                  # Prebuilt Android APK ready to install
├── app/
│   ├── build.gradle.kts               # App build config, SDK versions & dependencies
│   ├── src/main/
│   │   ├── AndroidManifest.xml
│   │   ├── java/com/example/
│   │   │   ├── MainActivity.kt        # Edge-to-edge host, theme & system bar sync
│   │   │   ├── data/
│   │   │   │   ├── ai/                # On-device quantitative trend & forecast engine
│   │   │   │   ├── indicators/        # EMA, Bollinger Bands, RSI(14), MACD math
│   │   │   │   ├── model/             # Market, Portfolio, F&O, Watchlist & Alert models
│   │   │   │   ├── preferences/       # Persistent Theme & F&O UI preferences
│   │   │   │   ├── remote/            # Retrofit API client, Yahoo/NSE models & universe
│   │   │   │   └── repository/        # All-NSE Market, F&O & Firestore repositories
│   │   │   ├── notifications/         # Triggered price/RSI alert notification helper
│   │   │   └── ui/
│   │   │       ├── auth/              # Google Sign-In screen & CredentialManager flow
│   │   │       ├── components/        # Charts, sparklines, sheets, overflow menu
│   │   │       ├── navigation/        # Adaptive 5-tab NavigationBar / NavigationRail
│   │   │       ├── screens/           # Market, Watchlist, Portfolio, Alerts, F&O, Chart
│   │   │       ├── theme/             # Obsidian Dark & Dalal Daylight Material 3 themes
│   │   │       └── viewmodel/         # Market, Portfolio & ChartAnalysis ViewModels
│   │   └── res/                       # Adaptive launcher icons, fonts, banners, strings
│   └── src/test/java/com/example/     # Unit & Robolectric test suites
├── firestore.rules                    # Zero-trust per-user Firestore security rules
├── gradle/libs.versions.toml          # Version catalog
└── settings.gradle.kts
```

---

## Building & Testing From Source

### Prerequisites
- **Android Studio** (Ladybug or newer) or **JDK 17** with Android SDK Platform 36 installed.
- A Firebase project configured with **Google Sign-In** (Authentication) and **Cloud Firestore** (place your `google-services.json` inside `app/` and deploy `firestore.rules` if using your own Firebase backend).

### Build & Test Commands

```bash
# Run all local JVM & Robolectric unit tests
gradle :app:testDebugUnitTest

# Build the debug APK
gradle :app:assembleDebug
```

The generated APK is output to:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Verified Test Suites
- `FnoAndPreferencesTest` — NSE option chain JSON parsing (PCR, Call/Put walls, Max Pain), VIX move cones, All-NSE `allSec` variations parsing, strict top gainer/loser filtering, quote merging, and theme/F&O preference persistence.
- `PortfolioValuationTest` — Portfolio market value, invested cost basis, total/day P&L %, allocation weights, and 25-stock cap behavior.
- `QuantitativeTrendEngineTest` — Bullish/bearish market pulse and stock trend scoring consistency.
- `TechnicalIndicatorsTest` — EMA, Bollinger Bands, RSI(14), and MACD indicator accuracy.

---

## Disclaimer

MyMarketScene is intended strictly for **informational and educational market tracking**. Live quotes, derivatives telemetry, and quantitative technical insights are sourced from public market feeds and on-device mathematical models and do **not** constitute financial or SEBI-registered investment advice. Always verify prices and orders with your broker before trading.
