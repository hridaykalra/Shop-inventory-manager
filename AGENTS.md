# Shop Catalogue Android project

## Product and architecture
- Native Android app in Kotlin, Jetpack Compose and Material 3.
- Offline-first. Room is the source of truth; repositories are the boundary between Room and domain/presentation code.
- Stable UUID strings identify products and categories. A category's nullable `parentId` supports arbitrary depth.
- Edit Mode starts read-only after every process start. Enforce write access in domain operations as well as the UI.
- Store money as integer minor units (INR paise); never use floating-point currency arithmetic.
- Product and category image files live in app-managed storage. Persist relative managed paths, never picker URIs.
- Restore must validate and stage the archive before replacing the existing catalogue; replacement must be recoverable.
- Keep sample data out of production catalogue storage and release builds.

## Code organization
Keep code under `app/src/main/java/com/dukandost/catalogue/`, separated into `core`, `data`, `domain`, `navigation`, `presentation`, and `backup`. Prefer small repository/use-case interfaces and avoid abstractions without a concrete need.

## Development
- Android Studio or a compatible JDK, Android SDK, and Gradle are required.
- Build: `./gradlew assembleDebug`
- Unit tests: `./gradlew testDebugUnitTest`
- Instrumented tests: `./gradlew connectedDebugAndroidTest`
- Do not use destructive Room migrations in release builds.
- Keep database/backup format changes versioned and add migration/compatibility tests.
- Format Kotlin consistently; do not log catalogue contents or secrets.

## Delivery status
This repository began empty. Before claiming any phase complete, build and run its tests in an Android-capable environment. See `IMPLEMENTATION_PLAN.md` for current phase status and constraints.
