# YouExplore

Modern pure **black-and-white monochrome** Android media explorer, photo editor, automatic perfect-fit collage maker, music player, and multi-trim audio/video studio — built for **one-hand bottom ergonomics** with Kotlin, Jetpack Compose, Material 3, Coil 3, and Media3 Transformer.

## Download APK (v4.0.0)

**[Download YouExplore-v4.0.apk](https://github.com/zeroisinf-web/LuminaStudio/raw/downloads/YouExplore-v4.0.apk)** — signed release APK (v2-signed, Android 8.0–15 / API 26–35).

Enable *Install unknown apps* if prompted and open the downloaded APK (upgrades seamlessly over v1/v2/v3).

## What's New in v4.0.0

- **Files Multi-Select Fixed (List & Grid)**: Added a prominent **`Select`** pill button in the bottom dock inside folders, circular checkboxes on every file/folder, image thumbnails in List/Grid rows, and conflict-free long-press slide-finger selection with edge auto-scroll.
- **Multi-Rename (Batch Rename) in Files**: Live **Before → After** preview dialog supporting **Pattern** (`{n}` numbering, start 0/1, zero-pad), **Add Text** (prefix/suffix), **Replace** (case-sensitive toggle), and **Case** (`lowercase` / `UPPERCASE` / `Title Case`), with extension preservation and two-phase cycle-safe execution.
- **Collage Double-Tap Fit ↔ Fill**: Double-tap any collage photo to snap between **Fit full photo** (auto-resets zoom/pan) and **Fill crop**, with haptic feedback and a transient status pill.
- **Collage Draggable Internal Boundaries**: Hold and drag crisp monochrome pill handles along any shared vertical or horizontal seam to resize neighboring photos live with zero gaps, live Fit Score updates, and Undo support.
- **Fonts & Font Sizes in Settings**: Choose **Google Sans**, **Mukta** (Latin + Devanagari), **OnePlus Sans** (Manrope), **Nothing OS** (Doto + Space Grotesk), or **System**, plus **Compact / Default / Large / XL** sizing with a live preview card and cache size readout.
- **Zero-Overlap Bottom Dock Polish**: Split the inside-folder Files dock into a dedicated context action row above the full-width `Local | Library | Clean` switcher so narrow 320–360dp phones stay clean and legible.

## Previous Highlights (v3.0.0)

- **Strict B&W OLED Contrast**: Bound `LocalContentColor` across `LuminaTheme`, `GlassCard`, root `Surface`, and all dark editor screens.
- **Zoomable Multi-Trim Timeline (`1×–8×`)**: Hold & slide edge handles with live video scrubbing, diagonal-hatched omit zones, Undo/Redo, and Skip-Cuts preview.
- **Original-Quality Collage & Long Stitch**: Dynamic heap-safe scaling up to 48 MP (`JPG 98%` / `PNG Lossless`) preserving full native lengths in Vertical & Horizontal Stitch.
- **View & Sort Persistence + Back Navigation**: Persisted Grid/List & Sort By sheets everywhere plus `BackHandler` and Android 11+ `MediaStore.createDeleteRequest`.
