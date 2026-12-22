# Orilux

**100% Offline Authenticity Atelier & Certificate of Provenance App for Android.**

## What's New in v2.0.0
- **Rebranded to Orilux** with the custom sculptural glass prism logo as the adaptive app icon, header seal, Certificate of Provenance emblem, and corner image badge.
- **Light, Artistic Frosted-Glass UI:** Ethereal watercolor ambient canvas, editorial serif typography, sea-glass & blush-rose verdict cards, and an animated circular **Authenticity Ring Gauge**.
- **Interactive Signature Studio:**
  - **Live Floating Corner Preview** — watch your badge slide smoothly between **Top-Left** and **Top-Right** with spring animation.
  - **3 Artistic Badge Styles:** **Glass Pill**, **Pure Logo**, and **Atelier Card**.
  - **Live Badge Size Slider** (`70%–135%`) & real-time Owner Name preview.
  - **Glacial Shimmer Scan Beam** & expandable **Forensic Notes**.
  - **One-Tap Share Artwork** right from the app or Certificate popup.
- **Backwards Compatible:** Rescanning still detects both new **Orilux** (`ORLX` / `OriluxCert`) and legacy **TrueMark** (`TMRK` / `TrueMarkCert`) seals.

## Features
- **Offline AI Check (Zero Internet Permission):** Combines metadata/C2PA/PNG prompt chunk scans, camera EXIF traces, resolution heuristics, Laplacian noise residuals, and block texture variance.
- **Locked Marking for AI Images:** Images flagged as likely AI synthesis lock all corner marking controls.
- **Certificate of Provenance:** Dual-embeds owner name, Certificate ID (`OX-XXXXXXXX`), timestamp, badge style, corner position, authenticity score, and fingerprint inside lossless PNGs saved to `Pictures/Orilux/Orilux_<Owner>_<CertId>.png`.
- **Automatic Rescan Popup:** Selecting a previously certified image pops up the gallery Certificate of Provenance with the owner's name immediately.

## Download & Install
1. **[Download Orilux-v2.0.0.apk](https://github.com/DGC-STUDIO/TrueMark/raw/main/releases/Orilux-v2.0.0.apk)** (220 KB, Android 7.0–15).
2. Tap the downloaded APK on your phone and allow **"Install unknown apps"** when prompted.

## Build Locally (Offline)
```bash
bash build_apk.sh
```
