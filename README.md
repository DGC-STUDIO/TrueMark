# TrueMark

**100% Offline AI-Generated Image Checker & Owner Certificate App for Android.**

## Features
- **Offline AI-Generated Image Check:** Analyzes metadata/C2PA/PNG prompt chunks, camera EXIF signals, common AI diffusion resolutions, Laplacian noise residuals, and block texture variance — completely on-device with **no `INTERNET` permission**.
- **Corner Verification Badge:** Stamps a **TrueMark** shield badge onto either the **Top-Left** or **Top-Right** corner **only** when the image passes the check. Images flagged as likely AI-generated have marking controls **locked**.
- **Owner Certificate:** Dual-embeds the owner name, certificate ID, timestamp, corner position, AI score, and image fingerprint directly inside the lossless PNG via:
  1. Invisible bottom-up LSB pixel steganography (CRC32-verified)
  2. PNG `TrueMarkCert` `tEXt` chunk
  3. Local on-device certificate registry (`History`)
- **Rescan Popup:** Selecting any previously certified TrueMark PNG immediately pops up the **Owner Certificate** dialog with the registered owner's name.
- **Gallery Output:** Saves to `Pictures/TrueMark/TrueMark_<OwnerName>_<CertId>.png`.

## Download & Install
1. Open the [Releases](../../releases) page on your Android phone.
2. Download **`TrueMark-v1.0.0.apk`**.
3. Tap the downloaded APK to install (allow **"Install unknown apps"** for your browser or Files app if prompted).

## Build Locally (Offline)
```bash
bash build_apk.sh
```
Requires Android SDK (`build-tools 35.0.0`, `platforms/android-35`) and Java 17+.
