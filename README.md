# Arcturus Optics

[![Android CI](https://github.com/Kenneth-Cho-InfoSec/Open100x/actions/workflows/android-ci.yml/badge.svg)](https://github.com/Kenneth-Cho-InfoSec/Open100x/actions/workflows/android-ci.yml)
![Platform](https://img.shields.io/badge/platform-Android-green)
![Language](https://img.shields.io/badge/language-Kotlin-blue)
![License](https://img.shields.io/badge/license-MIT-informational)

<p align="center">
  <img src="docs/arcturus-optics-icon.png" alt="Arcturus Optics app icon" width="220">
</p>

Arcturus Optics is an Android camera app built to give more phones access to extreme 100x zoom-style shooting, even when the stock camera app does not expose that kind of range.

The goal is not just to add a bigger zoom slider. Arcturus Optics is meant to be an open extreme-zoom tool with local image enhancement, pro-style controls, stability feedback, and local image processing designed specifically for the messy reality of long-range mobile zoom.

## Case Study

**Problem:** Many Android devices hide or limit extreme zoom controls in their stock camera apps, and cloud-enhanced photo tools create avoidable privacy tradeoffs.

**Approach:** Arcturus Optics combines native camera zoom, digital crop, stability feedback, capture controls, and local post-processing into a dedicated Android camera workflow.

**Result:** The project shows Kotlin Android camera engineering with a privacy-first media pipeline that keeps image capture and enhancement on device.

## What It Does

- Unlocks up to 100x zoom through native camera zoom plus digital crop.
- Adds controls and feedback designed for high zoom, including stability status, histogram tools, grid modes, zoom presets, flashlight support, and crop nudging.
- Includes local post-processing for extreme zoom captures.
- Uses local image processing only, including an on-device AI super-resolution model (Real-ESRGAN x4 via LiteRT) for crops beyond the native zoom cap.
- Runs fully on-device with no cloud processing and no external APIs.

## Local Upscaling And Denoising

Arcturus Optics includes a local post-processing path for zoomed images. The purpose is to push open image-processing techniques that can make extreme phone zoom more usable.

The enhancement pipeline may include:

- Denoising
- Smoothing
- Sharpening
- Contrast and detail recovery
- Local upscaling suitable for high-zoom crops

These algorithms are implemented locally in the app and are designed to improve noisy, soft, high-magnification phone images. Digital-zoom crops beyond the native cap are upscaled on-device with the Real-ESRGAN x4 model (litert-community/real-esrgan-x4v3-litert, BSD-3) instead of plain bitmap stretching, falling back to bitmap scaling when a GPU/NPU is unavailable.

## Architecture Snapshot

- Camera capture and preview are built around Android camera APIs and a Kotlin app shell.
- Zoom presets, crop nudging, stability feedback, and histogram-style controls support long-range framing.
- Enhancement work stays local to the device; there are no cloud APIs or external processing services.

## Status and Roadmap

Current status: beta Android camera app.

Near-term roadmap:

- Improve device-specific zoom behavior across Pixel, Samsung, and other Android camera stacks.
- Add more sample captures and UI screenshots to document real-world zoom quality.
- Continue refining local denoise, sharpening, contrast, and crop-upscale behavior.

## Beta Release

The current beta APK is available from the GitHub release page:

[Download Arcturus Optics Beta APK](https://github.com/Kenneth-Cho-InfoSec/Open100x/releases/download/v0.1.0-beta/Open100x-beta.apk)

## Current Beta Notes

- Android app package: `com.arctutus.optics`
- Release asset: `Open100x-beta.apk`
- Portrait and landscape orientation are supported on all devices (no orientation lock).
- Processing is local only; no cloud or external API is used.
- This is a beta build, so device behavior may vary.

## Build

```powershell
.\gradlew.bat assembleRelease
```

The generated APK is written to:

```text
app/build/outputs/apk/release/app-release.apk
```

Do not commit local signing keys, `keystore.properties`, `local.properties`, Gradle caches, or generated build output.
