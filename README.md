# Nobitex Scanner Android Repository · v7.9.26

`web/pullback.js` passively observes rejected setups. Economic price estimates, readiness ranks, pattern groups and simulated returns cannot issue an alert, authorize entry or place an order. Both JSON reports include `pullback`.

The on-device event journal records the permission timestamp, notification request and outcome independently of live filter counts. Android report exports are staged in chunks and read back for size and SHA-256 verification. Android-only spot limit orders against USDT require a separate native confirmation; the scanner never trades automatically. An uncertain submission blocks another order until manual review. This is a source release, not a tested APK. See `START-FA.md` and `reports/REPORT-FA.md`.

This release restores only current, complete 1h/4h pairs, updates changed market rows, prioritizes independent symbol lookup, and separates four live filter counts from device history. `web/review.js` evaluates published permissions using subsequent Nobitex candles. Its cost-adjusted model is not an account P&L report. `npm run validate` includes the offline review tests. For the separate desktop/mobile Chromium regression and its limits, see `reports/REPORT-FA.md`.

Public Nobitex REST on Android uses the native HTTP bridge for market stats and candle history. Entry confirmation still requires fresh quotes at least six seconds apart. The active count, filtered count and Tehran daily history are distinct. Each installation evaluates its own data; alerts are not mirrored between devices.

Web and Android send only the final alert «تأیید موقعیت ورود دریافت شد». No early, test, cancellation or connectivity alerts. An uncertain delivery suppresses retries for that authorization. The mandatory Android foreground-service notice is separate and silent by default. Keep the entry channel and app notifications enabled.

Android monitor recovery: direct WebView replies, bounded plugin waits, overdue network timer handling and lifecycle checks. The OS can still suspend or terminate the app. See reports/REPORT-FA.md for test limits.

Adaptive candle timeout (12–30s), bounded retry priority, per-pair diagnostics and three source observations. CI uploads use SHA-pinned upload-artifact v7.0.2 on Node 24. See reports/REPORT-FA.md.

Failed Nobitex candle requests can trigger public, chart-only Wallex and OMPFinex history requests for the USDT symbol and time range. No exchange credentials are required. These charts carry a source label, not Nobitex price lines. The feeds never supply entry, price, risk or backtest data. Section 6 uses amber for entry, red for stop and green for target. Diagnostic exports include active frame alerts and a rolling per-page incident history.

Section 6 supports individual, ungrouped USDT prices and a labeled three-price copy. Missing targets disable target and group copy. Confirmed Android and web alerts route to the symbol’s current details, not to an authorization stored in an old notification. This applies to new alerts, not those already posted by older builds.

## v7.9.16
The strict near-entry board rejects missing/conflicting checks and is not authorization. The advisory six-indicator review does not report a valid target when the risk model cannot establish one.
Diagnostics (schema 26), watchlist CSV, entry filters and notifications distinguish the published per-symbol decision from the legacy trend and the technical trigger. Waiting is displayed in-app only. Confirmation requires fresh, distinct quote observations for the same trigger and candle under unchanged policy, at least six seconds apart. Missing targets and net R/R are not zero. See [source comparison](SOURCE-BOOK-NOTE-FA.md).
The cost banner opens a separate review of the three current values when unconfirmed. Explicit approval is checked against local storage after saving. Same-origin tabs synchronize status; stale reviews cannot overwrite a detected settings change.
One cost status appears below the header. Technical monitoring and final authorization have separate labels and per-symbol reasons. First-run maximum spread is 0.36%; saved values are preserved. Editing fee, slippage or minimum daily volume requires explicit reconfirmation. Neither account fees nor confirmation are obtained automatically.
The scanner preserves queue progress across market refreshes and resumes on visibility/network changes. Android uses the existing WebView, not a standalone trading engine. Background execution remains subject to browser and OS suspension.
Run `python3 start.py` (`py -3 start.py` on Windows) and open `http://127.0.0.1:8765/`. See [START-FA.md](START-FA.md) and [reports/REPORT-FA.md](reports/REPORT-FA.md).

The release repairs short WebSocket histories, separates technical triggers from authorized entries, adds selectable monitoring times and distinguishes an empty backtest from missing data. The Android project and build workflow are included as source, not a compiled APK.

## v7.9.9 — wider market discovery and separate entry authorization

- Removed the fixed 150-symbol ceiling from the active USDT market universe; the scanner rotates over the available active markets in dynamic 50-symbol tiers.
- Added observation-only forming opportunities that do not require a completed risk model and cannot authorize a trade.
- Separated strategy-context diagnostics from universal execution gates. Support proximity is no longer a blanket condition for every strategy; spread, valid data, quote freshness, volume, resistance room, net R/R, Snapshot integrity, confirmed cost assumptions, stop validity and position sizing remain required for entry.
- Prioritized WebSocket subscriptions within a 440-channel budget: up to 130 symbols for 1h/4h candles and 55 candidates for 5m/15m candles and order-book depth. Other symbols are refreshed through the shared REST queue.
- Recompute the opportunity and canonical Snapshot after live quote changes and newly closed WebSocket candles.
- Expanded scan diagnostics for market coverage, data quality, discovery stages, execution blockers, retries, errors and scan timing.
- The full audit and implementation limits are documented in `AUDIT-FA.md`.

## Important scope limits

The 5m/15m WebSocket stream is not subscribed for every market simultaneously. Order-book depth is limited to prioritized candidates, and the trade tape is subscribed for the opened detail symbol. The full BOS/CHOCH/MSS, Fair Value Gap, Order Block and Premium/Discount modules are not implemented as tested independent engines. Stop placement still uses the current 1h/4h ATR and recent-candle model; it has not been replaced by a 5m/15m structure model without a dedicated backtest. Live Nobitex connectivity, out-of-sample backtests and a physical Android installation were not tested in this build environment.

The supplied `منبع.rar` was unpacked: 11 PDFs were readable, while `7.pdf` was empty. See `SOURCE-BOOK-NOTE-FA.md` for the page-cited comparison and unimplemented patterns. The review does not claim full integration.

## Build Android APK

1. Extract the complete ZIP and upload all its contents to the root of a GitHub repository.
2. Keep `.github/workflows/build-android.yml` at this exact path.
3. Open **Actions** → **Build Nobitex Android APK**.
4. Run the workflow (or push to `main` / `master`).
5. After a successful run, download `nobitex-v7.9.26-android-debug-apk` from the workflow Artifacts.

The repository contains source and a GitHub Actions workflow, not a prebuilt APK. The workflow builds a debug APK and does not require signing secrets.

## Local checks

Requires Node.js 22:

```bash
npm run validate
```

To prepare and build locally after installing dependencies:

```bash
npm ci
npm run android:prepare
cd android
./gradlew assembleDebug
```

## Security and operation

- For balances and browser access use **READ only**. For optional manual spot limit orders on Android use a separate **READ + TRADE** key, never withdrawals. Confirm each real order in the Android dialog. Never repeat an uncertain request without checking the exchange.
- Never commit API keys, private keys, passwords, keystores or signing credentials.
- No automatic buy/sell order submission or withdrawal capability is included.
- Web background operation depends on the tab remaining open and the browser's scheduling policy. Native Android monitoring must be checked on the actual device, including Doze and vendor battery policies.
- Read `SECURITY.md` before publishing the repository.

## Prior capabilities retained

The project retains the Capacitor wrapper, local watchlist, detail charts, per-timeframe analysis, risk settings, local diagnostics, signal filters, backtest tools, smart 15/30/45/60-minute sessions, and existing notification and native bridge components. The execution engine remains a decision-support tool; surveillance and forming states are not buy authorizations.
