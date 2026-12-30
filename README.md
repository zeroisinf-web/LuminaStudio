# YouExplore

Modern pure **black-and-white monochrome** Android media explorer, photo editor, automatic perfect-fit collage maker, music player, and multi-trim audio/video studio — built for **one-hand bottom ergonomics** with Kotlin, Jetpack Compose, Material 3, Coil 3, and Media3 Transformer.

## Download APK (v5.0.0)

**[Download YouExplore-v5.0.apk](https://github.com/zeroisinf-web/LuminaStudio/raw/downloads/YouExplore-v5.0.apk)** — signed release APK (v2-signed, Android 8.0–15 / API 26–35).

Enable *Install unknown apps* if prompted and open the downloaded APK (upgrades seamlessly over v1/v2/v3/v4).

## What's New in v5.0.0

- **CapCut-Style B&W Video & Audio Clip Editor**:
  - Large preview stage with expand toggle, transport row (`Play/Pause`, `Split`, `Reverse`, `Undo`, `Redo`), and **fixed center vertical white playhead** over a **two-finger pinch-to-zoom** (plus `−`/`+`) sequential clip timeline.
  - **Break & Rearrange Anywhere**: Split clips at the center playhead, **Delete**, **Duplicate**, **Move Left/Right**, and **hold & drag thick white clip edges** to resize start/end with live scrubbing and `IN`/`OUT` tooltip.
  - **Per-Clip Speed (`0.25×–4×`) & True Reverse**: Speed up/slow down individual clips (or apply to all), plus real **frame-by-frame reversed video + reversed audio** rendering (pure Android `MediaCodec`/`MediaMuxer`, zero FFmpeg).
  - **Zero Bloat**: Focused tool strip (`Split`, `Delete`, `Left`, `Right`, `Dup`, `Speed`, `Reverse`, `Audio`, `Denoise`, `Stab`, `More`) with collapsible monochrome drawers.
- **Whole-Storage Search in Files**: Search across **all internal storage** right from Explore root or inside any folder — instant `MediaStore.Files` results + cancellable BFS scan, `All Storage` / `This Folder` toggle, type filters (`All`, `Photos`, `Videos`, `Audio`, `Docs`, `APK`, `Folders`), and parent path display on every hit.
- **Move & Copy Selected Photos to Album**: New **`Move`** and **`Copy`** buttons in the Photos selection bar opening a Liquid Glass **Album Picker Sheet** with existing albums + **`+ New Album`** (zero-copy rename when permitted, Scoped-Storage `MediaStore` safe otherwise).
- **Smart Share-to-YouExplore Routing**: Registered `ACTION_SEND` & `ACTION_SEND_MULTIPLE` (plus `onNewIntent`) for images, videos, and audio — sharing into YouExplore opens a relevant action sheet (Collage / Stitch V / Stitch H / Photo Editor / Video Edit / Denoise / Stabilize / Join Videos / Join Audio / Play Now).
- **Monochrome Liquid Glass UI (ColorOS 17 / iOS Style)**: Frosted translucent vertical sheen fills and crisp diagonal specular rim borders across `GlassCard`, `SegmentedPillBar`, `FilterChipPill`, `ThumbIconButton`, and `FloatingBottomNav` while preserving pure B&W OLED contrast.

## Previous Highlights (v4.0.0)

- **Files Select Pill & Multi-Rename**: Explicit `Select` button, circular checkboxes, image thumbnails, conflict-free slide-finger multi-select, and live Before → After batch rename.
- **Collage Double-Tap Fit & Draggable Seams**: Double-tap any photo to snap Fit ↔ Fill and drag internal seam pill handles live.
- **Fonts & Sizes in Settings**: Offline bundled **Google Sans**, **Mukta**, **OnePlus Sans** (Manrope), **Nothing OS** (Doto + Space Grotesk), and **System**, plus 4 scale presets.
