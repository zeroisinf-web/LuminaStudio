# YouExplore

Modern pure **black-and-white monochrome** Android media explorer, photo editor, automatic perfect-fit collage maker, music player, and multi-trim audio/video studio — built for **one-hand bottom ergonomics** with Kotlin, Jetpack Compose, Material 3, Coil 3, and Media3 Transformer.

## Download APK (v3.0.0)

**[Download YouExplore-v3.0.apk (15 MB)](https://github.com/zeroisinf-web/LuminaStudio/raw/downloads/YouExplore-v3.0.apk)** — signed release APK (v2-signed, Android 8.0–15 / API 26–35).

Enable *Install unknown apps* if prompted and open the downloaded APK (upgrades seamlessly over v1/v2).

## What's New in v3.0.0

- **Fixed Black-Font-on-Black Bug**: Bound `LocalContentColor` directly in `LuminaTheme`, `GlassCard`, root `Surface`, and all dark editor screens so every label and icon has crisp high contrast.
- **Zero Overlapping Buttons**: Replaced magic floating bottom offsets with strict vertical `Column` + `weight(1f)` layouts, moved the background export progress banner to the top, split crowded tool rows into scrollable strips, and balanced equal-weight viewer slots.
- **Slide-Finger Multi-Select**: Long-press any photo, video, or file and **slide your finger** across rows/columns with automatic edge scrolling to select or deselect dozens of items in one gesture.
- **Zoomable Hold-and-Slide-Edge Trim Timeline**: Zoom **`1×` / `2×` / `4×` / `8×`** (plus double-tap zoom and auto-scroll to playhead), **hold & slide** thick white left/right edge handles with live video scrubbing and floating `IN`/`OUT` timecode badge, diagonal-hatched omit zones, Undo/Redo, and Skip-Cuts preview.
- **Change View & Sort By Everywhere**: Persisted View Mode (`Grid` / `List`, `2×–5×` columns) and Sort By sheets for **Photos**, **Files**, and **Music**.
- **System Back Gesture + Native Delete Confirmation**: Proper `BackHandler` on every overlay screen/folder and native Android 11+ `MediaStore.createDeleteRequest` delete dialogs.
- **Original-Quality Collage & Long Stitch (Beyond 2K/4K)**: Defaults to **`Original`** resolution with **`JPG 98%`** or **`PNG Lossless`**, live predicted `W × H px` badge, dynamic heap-safe scaling up to 48 MP, and scrollable full-proportion **Vertical / Horizontal Stitch** preserving exact native lengths (e.g., 5 × `1080×2400` → `1080×12000 px`).
