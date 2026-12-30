# Lumina Studio

Modern minimalist Android media explorer, photo editor, automatic perfect-fit collage maker, music player, and multi-segment audio/video editor — built with Kotlin, Jetpack Compose, Material 3, Coil 3, and Media3 Transformer.

## Download APK

**[Download LuminaStudio-v1.0.apk (15 MB)](https://github.com/zeroisinf-web/LuminaStudio/raw/downloads/LuminaStudio-v1.0.apk)** — signed release APK (v2-signed, Android 8.0–15 / API 26–35).

Enable *Install unknown apps* if prompted on your Android device and open the downloaded APK. Also linked from **[Releases](../../releases/latest)**.

## Key Features

- **Automatic Perfect-Fit Collage Maker**: DP justified rows/columns + Guillotine BSP packing that minimizes aspect-ratio crop distortion with zero gaps, live Fit Score, Shuffle variants, 2–20 mixed-ratio photos, tap-to-swap, zoom/pan/rotate/flip/fit-vs-fill, adaptive palette backgrounds, captions, and 2K export.
- **Multi-Segment Audio & Video Timeline Editor**: Visual filmstrip & audio waveform timeline with unlimited **Split**, **Keep ↔ Omit**, and **Export Separate Files** support.
- **STFT Spectral Noise Removal**: Pure-Kotlin Radix-2 FFT overlap-add Wiener noise suppressor with Butterworth rumble HPF, 4 presets, peak normalization, and live A/B ExoPlayer preview before export.
- **2-Pass Video Stabilization**: Integral-projection motion estimation, bidirectional Gaussian trajectory smoothing, automatic zero-black-edge zoom, and Media3 `MatrixTransformation` rendering.
- **Full Audio & Video Toolset**: Video→Audio, Mute, Join/Merge, Split, Speed (0.25×–4×), Volume Boost & Fade, Audio Reverse, Convert (M4A/WAV, H.264/HEVC), Resize (4K–480p), Rotate/Mirror, Color Grade, Watermark, Extract Frame (PNG), and pure-Kotlin animated GIF89a export.
- **Photos Gallery & Photo Editor**: Fast date-grouped timeline, Albums, Favorites, multi-select→Collage, pinch-zoom EXIF viewer, 11 film filters, sliders, crop/straighten, live markup brush, text, and compare.
- **Files Explorer, Smart Cleaner & Music Player**: Animated Storage Ring, Local directory manager (copy/move/rename/ZIP/Recycle Bin), SHA-256 + 64-bit dHash perceptual duplicate finder, folder size analyzer, and minimalist Music player with Bass Boost, EQ presets, speed, and sleep timer.

## Build from Source

Requires JDK 17+, Android SDK 35, and Gradle 8.8+:

```bash
gradle testDebugUnitTest assembleDebug
```
