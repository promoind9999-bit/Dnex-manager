# NexVault (`com.nexvault.files`)

Executive-grade Android File Manager built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Clean Architecture**, and **Coroutines/StateFlow**.

## Highlights

- **Executive Design System**: Refined neutral surfaces with deep navy/slate (`#0F172A`) and electric blue (`#2563EB`) accents, crisp hairline dividers, adaptive typography, and **Light / True AMOLED Dark / System** theme toggle.
- **Custom Vector File Icons & LRU Thumbnails**: Custom badges for PDF, DOCX, XLSX, PPTX, APK, ZIP/TAR, Image, Video, Audio, Code, and Vault items with memory-bounded `LruCache` thumbnails (images, videos, APKs, PDF page 0).
- **Android 8–15 Storage Support**: `MANAGE_EXTERNAL_STORAGE` (All Files Access) onboarding bottom sheet, legacy storage fallback (API 26–29), and persisted `SAF` tree picker fallback.
- **Home Dashboard**: Animated interactive storage donut chart & segmented breakdown bar, Quick Access pinned folders, Recent Files carousel, and Smart Cleanup card.
- **Files Explorer (Multi-Tab & Dual-Pane)**: Tabbed browsing, split dual-pane toggle, List/Grid/Compact view modes, advanced sorting (name, date, size, type, folders-first), breadcrumbs, and a haptic multi-select floating action bar.
- **Full CRUD & Recycle Bin**: Copy, Move, Rename, Delete (recoverable Recycle Bin / Trash or permanent), Create Folder/File, and Pin to Home.
- **Background Operation Queue**: Coroutine-powered queue with live progress notification, in-app bottom sheet (speed, ETA, cancellation).
- **Deep Search Engine**: Instant debounced search with filters for file type, extension, size range, and modified date.
- **Archives & Built-in Viewers**:
  - Real ZIP, TAR, and TAR.GZ compression/extraction (with Zip-Slip path traversal guard)
  - Pinch-to-zoom Image Viewer
  - Monospace Text / Code / Log Reader (line numbers, wrap toggle, copy)
  - Native `PdfRenderer` PDF Preview
  - APK Inspector (package name, version, min/target SDK, SHA-256 digest, permissions, install CTA)
- **Encrypted Vault**: Local `PBKDF2WithHmacSHA256` + `AES-256-GCM` authenticated file encryption with unique random IV per file.

## Build & CI

This repository builds automatically via GitHub Actions (`.github/workflows/android-build.yml`) on pushes to `main` and manual `workflow_dispatch`, running unit tests and uploading **`NexVault-debug.apk`**.

### Local Build

```bash
./gradlew testDebugUnitTest assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`
