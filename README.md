# YouExplore

Modern pure **black-and-white monochrome** Android media explorer, photo editor, automatic perfect-fit collage maker, music player, and multi-trim audio/video studio — built for **one-hand bottom ergonomics** with Kotlin, Jetpack Compose, Material 3, Coil 3, and Media3 Transformer.

## Download APK (v6.0.0)

**[Download YouExplore-v6.0.apk](https://github.com/zeroisinf-web/LuminaStudio/raw/downloads/YouExplore-v6.0.apk)** — signed release APK (v2-signed, Android 8.0–15 / API 26–35).

Enable *Install unknown apps* if prompted and open the downloaded APK (upgrades seamlessly over v1–v5).

## What's New in v6.0.0

- **Real GPU Liquid Glass UI (ColorOS 17 / iOS Style)**:
  - Powered by **`dev.chrisbanes.haze:haze:1.1.1`** real-time hardware `RenderEffect` backdrop blur (`blurRadius = 26–30dp`) + frosted micro-grain (`noiseFactor = 0.055f`) on Android 12+ (with graceful frosted fallback on Android 8–11).
  - Converted **Photos**, **Files**, **Music**, and **Studio** to **edge-to-edge full-bleed scrolling** underneath the floating frosted docks and floating bottom navigation capsule, so actual photos, videos, albums, and cards visibly blur and glow behind the glass in real time!
  - Added delicate ambient monochrome silver mist depth on the OLED background, curved inner-top specular caustic highlights, diagonal Fresnel glass rims, and a **bouncy spring-animated sliding active pill** inside `FloatingBottomNav`.
- **Export as Copy (Next to Original) OR Overwrite Original**:
  - **Video & Audio (`MediaEditorScreen`)** and **Photo (`PhotoEditorScreen`)** now show an Export/Save sheet displaying the exact original folder (`DCIM/Camera`, `Movies/...`, `Download/...`, `Music/...`) with:
    - **Save as Copy (Near Original)** — writes `<name>_edit.<ext>` right beside the source clip/photo via `RELATIVE_PATH` / sibling file write.
    - **Overwrite Original** — atomic temp-and-rename swap when writable, or native Android 11+ `MediaStore.createWriteRequest` confirmation before overwriting safely in place.
  - **Collages (`CollageEditorScreen`)** also save right beside the first source photo (with `Pictures/YouExplore` fallback).

## Previous Highlights (v5.0.0)

- **CapCut-Style B&W Video & Audio Clip Editor**: Fixed center vertical white playhead, two-finger pinch zoom, split, delete, duplicate, move left/right, drag-edge resize, per-clip speed (`0.25×–4×`), and true frame-by-frame video + audio reverse.
- **Whole-Storage Search in Files**: Instant `MediaStore.Files` + BFS scan across all internal storage with scope toggle and file-type filters.
- **Move & Copy Selected Photos to Album**: Existing albums + `+ New Album` with Scoped-Storage safety.
- **Share-to-YouExplore Routing**: `ACTION_SEND` / `ACTION_SEND_MULTIPLE` action sheet targeting the right YouExplore feature.
