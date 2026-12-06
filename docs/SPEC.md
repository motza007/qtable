# QTable — Architecture Specification (`docs/SPEC.md`)

- **App Name:** `QTable` (`QTable: แปลงตารางภาพเป็น Excel`)
- **Package ID / Namespace:** `com.pmdeveloper.qtable` (`QTensorOcrNative` stays in `com.qtensor.ocr`)
- **Target Markets:** Thailand + Global (Thai + English UI & OCR)
- **Target SDK / ABI:** `targetSdk 36`, `minSdk 26`, `arm64-v8a`, 16 KB page-aligned (`useLegacyPackaging = false`)

## 1. Bundled Offline AI Models (~27.5 MB Total)
1. `assets/models/openthai22_text.qocr` (8.25 MB) — Thai/EN high-accuracy OCR
2. `assets/models/pp_doclayout_m.qlayout` (11.64 MB) — Document & Table region detector
3. `assets/models/slanet_plus.qtable` (7.62 MB) — Table row/col/span structure AI
- **Execution Mode:** `QTensorOcrNative.nativeRunHybridStream(handle, imgPath, 0, 2048, cb)` (`layoutMaxSide = 0` = Turbo Zero-VLM Table Pipeline, 100% offline, zero cloud APIs).

## 2. Monetization (Free vs Pro — Play Billing `8.0.0+`)
- **SKU:** `qtable_pro_lifetime` (`฿149` Launch Promo / `฿299` Regular, one-time lifetime unlock, offline `is_pro` SharedPreferences cache + Restore Purchase).
- **Free Tier:** 3 table scans/day, Page 1 PDF, 2D cell editor, Save `.xlsx` & `.csv` (UTF-8 BOM) + Copy TSV, up to 10 saved tables in history.
- **Pro Tier:** Unlimited daily scans, multi-page PDF (up to 10 pages), Share `.xlsx`/`.csv` via Android Share Sheet (`OcrShareProvider`), unlimited history, ad-free.

## 3. Core File Map (`src/com/pmdeveloper/qtable/`)
- `QTableModelManager.java` — Unpacks 3 `.q*` models from APK assets atomically.
- `TableGrid.java` — Parses HTML `<table>`, Markdown pipe tables, or columnar lines into normalized 2D grid + auto numeric column summary + CSV/TSV/JSON.
- `OcrExcelExporter.java` — Pure Java OOXML `.xlsx` generator (adds `writeXlsxFromGrid` with styled headers & numeric `<v>` cells).
- `TableHistoryStore.java` — Offline JSON history (`filesDir/qtable_history.json`).
- `DailyQuotaManager.java` — Offline daily Free scan quota (`yyyy-MM-dd`).
- `ProEntitlementManager.java` — Play Billing `8.0.0+` + QTable Pro bottom sheet.
- `MainActivity.java` — LiquidGlass Ceramic/Carbon UI, SAF + Camera + `ACTION_SEND`, 2D interactive TableLayout editor, MediaStore `.xlsx`/`.csv` export.

## 4. Acceptance Criteria (QA Gate)
- Zero `P0-CRASH` / `P1-FUNCTIONAL` / `P2-VISUAL-THEME` defects on Samsung S10 Lite (`RF8N30L7JBE`).
- Real table image (`recruit_p1.png`) extracts structured rows offline and exports valid `.xlsx`.
- Zero emojis on buttons/cards, 48dp touch targets, Thai tone-mark safe typography, `targetSdk 36` insets.
