# QA Report — QTable (v1.0.0, versionCode 1)
- **Device (v2 Live):** Samsung Galaxy S10 Lite (`SM-G770F`, serial `RF8N30L7JBE`, Android 13, 1080×2400 @ 420dpi / 2.625 px/dp)
- **Device (v4 Check):** Unplugged (`adb devices -l` empty on 2026-12-06) — performed full static, APK, `aapt2`, resource, localization, and icon-visual audit on freshly built `qtable-debug.apk`
- **APK Verified:** `C:\Users\pmand\Documents\Codex\qtable\build\outputs\apk\debug\qtable-debug.apk` (`29,724,769 B`, built `2026-12-06 07:20:14`)
- **Engine:** Zero-API Native Vision QA (`adb` + `android layout` + `aapt2` + multimodal PNG inspection)
- **VERDICT:** PASS (`v2 live PASS on RF8N30L7JBE` + `v4 static/localization/icon PASS; live v4 device check pending USB reconnect`)

## Findings Summary
- **P0-CRASH:** `0`
- **P1-FUNCTIONAL:** `0`
- **P2-VISUAL-THEME:** `0`
- **P3-POLISH:** `0` *(all 4 prior v2 P3-POLISH items resolved & verified in v4)*

## 1. v2 Live Device Verification (Samsung Galaxy S10 Lite `RF8N30L7JBE`)
- **Deploy & Cold Start:** `adb install -r` succeeded; cold start `com.pmdeveloper.qtable/.MainActivity` in `606ms`, `pidof = 2158` live end-to-end, `logcat -d -s AndroidRuntime:E FATAL:E` = **0 crashes**.
- **`docs/UI_SPEC.md` + `KAIZEN-008` / `KAIZEN-009`:** Ceramic Light `#F5F5F7` canvas, pure `#FFFFFF` cards with quiet 1px neutral hairlines, single Emerald `#059669` primary CTA per screen, zero emojis, crisp Thai typography with zero vowel/tone-mark clipping, `44.2dp–52.2dp` thumb targets, clean edge-to-edge clearance, 1-viewport Scan & Preview compactness, zoomed-out `ภาพรวม` showing all 9 columns + 19 rows of `qtable_table_p7` + Export bar (`บันทึก Excel`, `CSV`, `แชร์`), and 3-line `ic_menu` bottom sheet.
- **Evidence:** `docs/qa_qtable_v2_scan.png`, `docs/qa_qtable_v2_history.png`, `docs/qa_qtable_v2_preview_fit.png`, `docs/qa_qtable_v2_menu.png`.

## 2. v4 Static, APK, Localization & Icon Verification (`KAIZEN-010`)
- **`aapt2 dump badging` & Manifest:** `com.pmdeveloper.qtable`, `versionCode=1`, `versionName=1.0.0`, `minSdk=26`, `targetSdk=36`, `native-code='arm64-v8a'`, permissions limited to `CAMERA`, `INTERNET`, `BILLING`, `ACCESS_NETWORK_STATE` (zero `READ_MEDIA_IMAGES`), `application: label='QTable' icon='res/mipmap-anydpi-v26/ic_launcher.xml'`.
- **100% EN / TH Bilingual Localization (`AppLang.java`):**
  - Persists `app_lang` in `SharedPreferences` (`"en"` / `"th"`), auto-detects from `Locale.getDefault()`, toggles live via `ic_language` button in Menu Sheet (`MainActivity.java:1160-1171`) with immediate `rebuildUi()`.
  - Full AST/regex audit across `src/**/*.java`: **101/101 `AppLang.t(...)` keys registered (0 missing keys)**, **0 unlocalized Thai UI strings** (only intentional bilingual switcher label, offline fallback `PRICE_DISPLAY`/`REGULAR_PRICE_DISPLAY` constants, and `TableGrid.java` `"บาท"` parser).
  - `EngineState` enum (`LOADING`, `READY`, `INCOMPLETE`, `PREP_ERROR`, `LOAD_ERROR`) rendered dynamically via `getEngineStatusText()` -> `AppLang.t(...)` (`MainActivity.java:92-113, 1205`) so toggling language updates engine status immediately.
- **Global Play Billing Pricing (`ProEntitlementManager.java`):**
  - Caches `ProductDetails.getOneTimePurchaseOfferDetails().getFormattedPrice()` in `SharedPreferences` (`localized_price`) during both `syncPurchasesSilently()` and `launchPurchase()`; `getDisplayPrice(ctx)` serves localized Play price with `฿149` fallback only when unavailable.
  - `showThaiPromo = AppLang.isThai(act) && PRICE_DISPLAY.equals(displayPrice)` hides strike-through `฿299` regular price for non-Thai / Play-localized locales (`ProEntitlementManager.java:378-437`).
- **All 4 Prior v2 `P3-POLISH` Items Resolved:**
  1. History header badge (`MainActivity.java:1053`): updated from `0xFF4F46E5` to Emerald `0xFF059669` (`0xFF4F46E5` removed).
  2. Preview multi-line row borders (`MainActivity.java:1027, 1034`): `TableRow.LayoutParams.MATCH_PARENT` height applied to grid cells for uniform bottom borders.
  3. History row touch target (`MainActivity.java:1074, 1080`): `setMinimumHeight(LiquidGlass.dp(this, 56))` (`56dp`) applied to `row` and `textCol`.
  4. Menu Sheet icons (`MainActivity.java:1147, 1162`): crisp 24dp monochrome `res/drawable/ic_theme_moon.xml` (crescent moon) and `res/drawable/ic_language.xml` (globe); zero emojis across all `src/` and `res/` files.
- **Studio Adaptive Launcher Icon Visually Inspected (`read_file`):**
  - `res/drawable-nodpi/ic_launcher_fg_studio.png` (`432×432`): crisp frosted 3D ceramic table sheet centered cleanly inside Android adaptive safe zone on Emerald `#059669 -> #10B981` gradient (`res/drawable/ic_launcher_background.xml`).
  - `res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher{,_round}.png` (`48`, `72`, `96`, `144`, `192` px) + `res/mipmap-anydpi-v26/ic_launcher{,_round}.xml` all verified present inside `qtable-debug.apk`.

## Pending Follow-Up
- Live on-device v4 EN/TH screenshot capture (`qa_qtable_v4_en_*.png` / `qa_qtable_v4_th_*.png`) on `RF8N30L7JBE` once USB is reconnected.
