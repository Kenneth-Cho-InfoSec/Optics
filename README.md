# Arcturus Optics

[![Android CI](https://github.com/Kenneth-Cho-InfoSec/Open100x/actions/workflows/android-ci.yml/badge.svg)](https://github.com/Kenneth-Cho-InfoSec/Open100x/actions/workflows/android-ci.yml)
![Platform](https://img.shields.io/badge/platform-Android-green)
![Language](https://img.shields.io/badge/language-Kotlin-blue)
![License](https://img.shields.io/badge/license-MIT-informational)

<p align="center">
  <img src="docs/arcturus-optics-icon.png" alt="Arcturus Optics app icon" width="220">
</p>

Arcturus Optics (formerly Open100x) is an Android camera app for extreme
long-range zoom (up to a unified **100x**) with on-device AI upscaling,
pro controls, and a privacy-first pipeline: **no internet permission, no
cloud, everything runs on the phone.**

> Note: the GitHub repository is still named `Open100x`; the app itself has
> been renamed to Arcturus Optics. Links below keep working under the old
> repository name until it is renamed on GitHub.

## Features

- **Unified zoom scale (1x-100x)**: zoom labels always mean the same
  framing on every lens and device: 1x is the main/default camera, 100x is
  the maximum. Internally the absolute zoom is converted per lens with
  CameraX's `intrinsicZoomRatio` (telephoto ~5x, ultrawide ~0.5x).
- **Hybrid zoom pipeline**: native lens zoom, then digital crop, then:
  1. classical (non-AI) thresholded unsharp pre-sharpening of the crop,
  2. on-device AI super-resolution (Real-ESRGAN x4 via LiteRT, GPU/NPU with
     CPU fallback; a second pass when the needed enlargement exceeds 4x),
  3. optional local enhancement (contrast/detail, from 5x),
  4. optional watermark on the upscaled copy.
- **Save both versions (default on)**: every digital-zoom capture writes
  two files to `Pictures/ArcturusOptics`: the AI-upscaled full-size photo,
  and the plain native-resolution crop (`_digital` suffix, untouched by
  AI, sharpening, or watermark).
- **Watermark (default on)**: "Upscaled by Arcturus Optics" is stamped on
  the AI copy only; both behaviours are toggles in Pro settings.
- **From 5x up**: AI upscaling and local enhancement engage from 5x
  absolute zoom, not only at extreme zoom.
- **AI progress popup**: a determinate progress dialog (by tile count)
  shows while the model runs.
- **Relaxed stability gates**: shorter settle delays, a wider gyro
  tolerance, and an 80 ms stability window, so captures don't stall.
- Pro controls: manual ISO/shutter, white balance, histogram, grid modes,
  focus peaking toggle, anti-shake gate, flashlight, crop nudging,
  JPEG/WebP output, GPS stripping, night UI.

## Honest limitations

AI upscaling **invents plausible detail: it does not recover information
that was never captured.** Labels are unified, physics is not: at 100x on
phones whose native zoom caps low, the real crop may be only a few hundred
pixels across before enlargement. That's why the untouched native-resolution
copy is saved alongside by default.

## Privacy

- Permissions: `CAMERA`, plus `WRITE_EXTERNAL_STORAGE` on Android 9 only
  for saving photos. No `INTERNET` permission.
- No cloud processing, no external APIs, no analytics.
- Backup and device transfer are disabled in the manifest.

## Requirements

- Android 9 / API 28 or later
- JDK 17+
- Android SDK platform 37 + build-tools 37
- NDK `29.0.14206865` (pinned in `app/build.gradle.kts` so the native
  strip tool is found)

```bash
sdkmanager "platforms;android-37.0" "build-tools;37.0.0" "ndk;29.0.14206865"
```

## Build

```bash
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease     # signed only if keystore.properties exists (see below)
./gradlew connectedDebugAndroidTest   # AiUpscalerTest (needs a device/emulator)
```

Release signing is opt-in via a gitignored `keystore.properties` in the
repo root:

```properties
storeFile=/path/to/release.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

Without it, `assembleRelease` produces an **unsigned** APK. Do not
publish that. Never commit `keystore.properties`, keystores,
`local.properties`, or build output (all covered by `.gitignore`).

## Current status

- Version **2.0.0** (versionCode 3), package `com.arctutus.optics`
- Current release APK:
  [Download Arcturus Optics 2.0.0](https://github.com/Kenneth-Cho-InfoSec/Optics/releases/download/v2.0.0/ArcturusOptics-v2.0.0.apk)
- Portrait and landscape supported; device behavior varies by camera stack.

## Project layout

- `app/src/main/java/com/arctutus/optics/MainActivity.kt`: camera binding,
  unified zoom pipeline, capture save flow
- `.../imaging/AiUpscaler.kt`: LiteRT Real-ESRGAN tiling (128px tiles,
  two-pass when needed), non-AI unsharp pre-sharpen
- `.../imaging/ExtremeZoomPostProcessor.kt`: optional local enhancement
- `.../imaging/ExifUtils.kt`: EXIF orientation/metadata helpers
- `.../model/ProSettings.kt`: persisted settings (save-both and watermark
  default on)
- `.../ui/ProSettingsSheet.kt`: Pro settings bottom sheet

## Credits

- AI upscaling model: [`litert-community/real-esrgan-x4v3-litert`](https://huggingface.co/litert-community/real-esrgan-x4v3-litert)
  (Real-ESRGAN `realesr-general-x4v3`, BSD-3-Clause), bundled as
  `app/src/main/assets/realesr_general_x4v3.tflite`.

## License

MIT. See [LICENSE](LICENSE).
