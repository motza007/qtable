# QTable — Locked UI Theme Specification (`docs/UI_SPEC.md`)

- **Curated Theme Name:** **Swiss Minimal Productivity + Single Emerald Accent**
- **Design References:** Dribbble Mobile Productivity (`dribbble.com/tags/mobile-ui-design`), Pinterest Minimal Mobile UI (`pinterest.com/chisu26/ui-mobile/`), `ui-ux-pro-max` Soft Minimalism / Linear Neutral system.

## 1. Locked Color & Surface Tokens (Zero Theme Drift)
- **Canvas:** Ceramic Light `#F5F5F7` / Carbon Dark `#09090B`
- **Card Surface:** Pure `#FFFFFF` (Light) / `#14151C` (Dark) with **quiet 1px neutral hairline border (`accentTint = 0`)** — NO multi-colored card borders.
- **Text Hierarchy:** Primary `#0F172A` / `#F8FAFC`, Secondary `#475569` / `#94A3B8`
- **Single Brand Accent:** Emerald `#059669` — reserved strictly for **1 primary CTA per screen** (`เลือกภาพ หรือ PDF ตาราง` on Scan tab, `บันทึก Excel` on Preview tab) and subtle active brand badges.
- **Secondary Buttons / Surfaces:** Neutral Slate `#E2E8F0` (Light) / `#1E293B` (Dark) with primary text & monochrome vector icon.

## 2. Ergonomics, Icons & Layout Rules (`KAIZEN-008` + `KAIZEN-009`)
- **Vector Icons Only (Zero Emojis):** All buttons, tabs, headers, and cards use crisp `24dp` monochrome `VectorDrawable` icons (`ic_menu`, `ic_scan`, `ic_lg_excel`, `ic_lg_history`, `ic_zoom_fit`, `ic_plus`, `ic_save`, `ic_share`, `ic_lg_file`, `ic_lg_camera`, `ic_crown`).
- **Effortless Thumb Targets:** Primary CTAs `52dp` height, icon buttons `44dp–48dp`, segmented tabs `44dp`.
- **Single-Viewport Discipline:**
  - **Top Bar:** Brand icon + title + quota pill + top-right **3-line menu (`ic_menu`)** holding all secondary tools (Theme switch, Offline Engine status, Pro Upgrade, Restore Purchase).
  - **3 Segmented Vector Tabs:** `สแกน` | `พรีวิว` | `ประวัติ`
  - **Zoomed-Out Preview Default:** `พรีวิว` opens fit-to-screen showing ALL extracted columns at once, with `ic_zoom_fit` toggling 100% zoom and `ic_plus` opening grid tools.
