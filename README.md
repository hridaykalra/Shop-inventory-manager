# Dukaan Saathi

Dukaan Saathi is an offline-first Android catalogue for small shops. The app is written in Kotlin and Jetpack Compose, uses Room for local catalogue storage, and uses app-managed files for product photos.

## Current features

- Product add/edit/delete, price, details, brand, SKU, barcode, unit, pack size, aliases and photos.
- Arbitrarily nested categories with rename, hide, reorder, move, and explicit deletion choices.
- Local search over product names, brands, aliases, SKU, barcode and category descendants.
- Room-backed product paging so the grid loads in small batches.
- Read-only by default; Edit Mode resets to read-only whenever the process starts.
- Versioned ZIP export and absolute-replacement restore through Android's Storage Access Framework.
- Light/dark appearance, app icon and splash screen.

## Build status

The debug app and minified release APK build successfully with JDK 17, Gradle 8.13, and Android SDK 36. Four instrumented repository/backup tests passed on an Android 36 emulator. The `testDebugUnitTest` task succeeds but reports `NO-SOURCE`; this project currently has no local JVM unit tests. The app was also installed and launched on the emulator without an app crash. Physical-device workflows and broader release verification remain outstanding. See [BUILD_INSTRUCTIONS.md](BUILD_INSTRUCTIONS.md) and [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md).

## Architecture

See [ARCHITECTURE.md](ARCHITECTURE.md) and [AGENTS.md](AGENTS.md). The package layout separates presentation, domain, database/repository, image storage and backup code.
