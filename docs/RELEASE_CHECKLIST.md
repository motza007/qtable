# QTable Production Release Checklist (`com.pmdeveloper.qtable`)

- **Developer:** `PM.Developer` (`4674917186032183887`) | **GitHub:** `https://github.com/motza007/qtable`
- **Website:** `https://motza007.github.io` | **Privacy Policy:** `https://gist.github.com/motza007/7559ac83e3f5cc1a063e5fa5731513e3`

## 1. Verified Green (Release Build & Compliance)
- [x] **SDK & ABI:** `targetSdk 36`, `minSdk 26`, `compileSdk 34`, AGP `8.7.2`, NDK `27.3.13750724`, `arm64-v8a` (`versionCode 1`, `versionName 1.0.0`).
- [x] **Release AAB:** `QTable-release.aab` (`28,136,582` bytes / `26.83 MB`, SHA-256 `6BC9B711E72748D17F14ADE73A4A78E4EF6888891A37C30B633F321C8423B5C3`), `jarsigner -verify` passed.
- [x] **Release APK:** `QTable-release.apk` (`28,362,764` bytes / `27.05 MB`, SHA-256 `E40E6E1C59C87BF670C96127591880E43CD3052E6B084C06B0411AD97D75691A`).
- [x] **Upload Signing Cert:** `release-keystore/qtable-release-upload.jks` (`CN=PM.Developer, OU=QTable, O=PM.Developer, L=Bangkok, ST=Bangkok, C=TH`), `apksigner verify` SHA-256 `a60b1642979e2cf750f98a42dfc6a8e0e7c74dc0c3802126a2914d75ae5d0583`.
- [x] **16 KB ELF Page Alignment:** `useLegacyPackaging = false`; `zipalign.exe -c -P 16 -v 4 QTable-release.apk` exited `0` (`Verification successful`).
- [x] **Play Billing `8.0.0` & Clean Perms:** `billing:8.0.0`, `PendingPurchasesParams.enableOneTimeProducts()`, localized `getFormattedPrice()`, SKU `qtable_pro_lifetime`, zero `READ_MEDIA_IMAGES`.
- [x] **R8 & Native Symbols:** `minifyEnabled true`, `shrinkResources true`, `ndk.debugSymbolLevel 'SYMBOL_TABLE'`.
- [x] **Live `app-ads.txt` & Privacy Gist:** `https://motza007.github.io/app-ads.txt` (`HTTP 200`, `pub-9345246520898076`) & Gist (`HTTP 200`).
- [x] **Play Store Graphics (`playstore_assets/`):** `icon_512.png`, `feature_graphic_1024x500_en.png`, `feature_graphic_1024x500_th.png`, `en/01..04.png`, `th/01..04.png`.
- [x] **Bilingual QA:** `docs/QA_REPORT.md` PASS (`0 P0/P1/P2/P3`; v2 live PASS on `RF8N30L7JBE` + v4 static/localization/icon PASS).

## 2. Pending Physical Device & Console Steps
- [ ] **On-Device R8 Smoke Test:** R8 APK built, signed & 16KB verified; on-device R8 smoke test pending USB reconnect (`adb -s RF8N30L7JBE uninstall com.pmdeveloper.qtable; adb -s RF8N30L7JBE install -r QTable-release.apk`).
- [ ] **Play Console Publish (`4674917186032183887`):** Create `com.pmdeveloper.qtable`, set Privacy Policy Gist + Website `https://motza007.github.io`, paste `docs/STORE_LISTING.md` (`en-US` + `th`), upload `playstore_assets/*` & `QTable-release.aab`, activate `qtable_pro_lifetime`.
