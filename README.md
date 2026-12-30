# DNEX Manager (`com.dnex.manager`)

Flagship, universal **Android Phone + Tablet + Android TV** intelligent file manager built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room DB**, **Clean Architecture**, and **Coroutines/StateFlow**.

## Highlights

- **4 Curated Luxury Theme Presets** (live switcher, DataStore persisted):
  1. **Executive Slate & Electric Blue** (`#0F172A` / `#2563EB`)
  2. **Obsidian Gold** (`#0B0D12` / `#D4AF37` champagne gold)
  3. **Pearl Light** (bright iOS-grade minimal)
  4. **True AMOLED Midnight** (pure `#000000` power saver)
- **Instant Sinhala (සිංහල) + English Toggle**: Switch UI language in-app without changing system settings.
- **Universal Phone / Tablet / Android TV (Single APK)**:
  - `LEANBACK_LAUNCHER` + custom vector `tv_banner.xml`
  - Phone bottom bar, Tablet `NavigationRail` + dual-pane split view, TV 10-foot sidebar with glowing `tvFocusable()` D-Pad focus rings and numeric TV PIN pad
- **100% Offline Smart Intelligence Engine**:
  - Smart Auto-Classification (`Invoices & Receipts`, `Screenshots`, `Messaging Media`, `Downloads`, `Code & Projects`, `APKs`)
  - Natural-Language Smart Search (`"large videos > 100mb"`, `"pdf this week"`, `"apk downloads"`, `"old screenshots"`, `"invoice"`)
  - Exact Duplicate Finder (Size bucket → Partial hash → full SHA-256) with **Keep Newest / Keep Oldest**
  - Smart Batch Rename Assistant with live preview (Prefix/Suffix, Find & Replace, Sequential Numbering, Date Stamp, Clean Filename)
- **Business Power & Security Suite**:
  - **AES-256-GCM Encrypted Vault** with `BiometricPrompt`, PIN fallback, D-Pad numeric PIN pad, secure temp wipe, and auto-lock on backgrounding
  - **Built-in Wi-Fi Transfer Server** (responsive dark/gold HTTP web UI, QR code via ZXing, optional 4-digit PIN lock, Foreground Service)
  - **Smart Color Tags & Workspaces** persisted in **Room DB**
  - **Optional Shizuku Elevated Mode** detector for `Android/data` and `Android/obb`
- **Built-in Luxury Media Suite (Phone + Tablet + Android TV)**:
  - **Image Viewer (`ImageViewerScreen`)**: Coil Compose, `HorizontalPager`, pinch/double-tap zoom & pan (zero pager conflict), Rotate 90°, Slideshow (3s/5s), Info/EXIF sheet, Share, Rename, Delete to Recycle Bin, **Set as Wallpaper** (Home/Lock/Both), D-Pad navigation
  - **Video Player (`VideoPlayerScreen`)**: Media3 ExoPlayer, auto-hiding HUD, ±10s double-tap seek, vertical drag Brightness/Volume gestures, speed (`0.5x–2x`), aspect ratio (`Fit`/`Fill`/`Zoom`), rotation toggle, Room DB playback position memory, D-Pad remote support
  - **Audio Player (`AudioPlayerScreen` + `MiniAudioPlayerBar`)**: Media3 ExoPlayer with album art, seek bar, Next/Prev, Shuffle, Repeat (`OFF`/`ALL`/`ONE`), and collapsible mini-player while browsing
  - **Vault Media Security**: `FLAG_SECURE` + immediate temp decrypted file cleanup on close
- **External Picker & Wallpaper Support**: Full `ACTION_GET_CONTENT` / `ACTION_PICK` support (`*/*`, `image/*`, `video/*`, `audio/*`) returning safe `FileProvider` `content://` URIs (`FLAG_GRANT_READ_URI_PERMISSION`) for launchers like D Launcher, plus `WallpaperManager` (`SET_WALLPAPER`).
- **All Core File Engine Features**: Multi-tab + Dual-pane browsing, Grid/List/Compact view, sorting, CRUD, Recycle Bin, background operation queue (speed, ETA, cancel, notifications), LRU thumbnails, ZIP/TAR/TAR.GZ compression & extraction, and built-in Text/Code, PDF, and APK Inspector viewers.

## CI / Automated Builds

GitHub Actions (`.github/workflows/android-build.yml`) automatically runs `testDebugUnitTest` and `assembleDebug` on every push to `main` and manual dispatch, uploading **`DNEX-Manager-debug.apk`**.
