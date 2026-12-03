# Spotword

**Find words on any page with your camera.** Type what you're looking for, point the phone at
printed text, and Spotword highlights every match on the live camera image. All text
recognition happens on the device.

Spotword is an Android app built with Kotlin Multiplatform and Compose Multiplatform. Typical
uses: checking an ingredients label for allergens, finding a name in a printed list, or spotting
a reference number on a document.

<p align="center">
  <img src="docs/images/allergen-matches.png" width="260" alt="An ingredients label with milk, wheat, soy, peanuts, egg and sesame each outlined in its own colour; the status reads Imported image, 9 matches">
  &nbsp;
  <img src="docs/images/match-stepping.png" width="260" alt="The view zoomed to 4x on the match 'wheat', with a dashed focus frame and '2 of 9' in the stepper">
  &nbsp;
  <img src="docs/images/search-results.png" width="260" alt="Search results dialog: 9 matches across 6 terms, with a coloured dot and count for each term">
</p>

## Features

### Searching

- **Live highlighting.** Matches are outlined directly on the camera preview as you scan,
  with outlines stabilised against OCR jitter rather than redrawn every frame.
- **Manual search or saved lists.** Type a single word or phrase, or switch to a saved list
  and look for up to 32 terms at once. Each term in a list gets its own stable, labelled colour.
- **Whole words.** The `ab` toggle in the search field switches between substring matching
  (the default) and whole-word matching.
- **Scan area.** Limit live matching to an adjustable rectangle of the camera view.
- **Camera controls.** Zoom and flash, where the camera supports them.

### Inspecting results

- **Freeze** keeps the current frame and its recognised text, so you can inspect it without
  holding the phone steady.
- **Import** recognises a JPEG, PNG or WebP image from the system photo picker. It works even
  without camera permission.
- On a frozen or imported image, **pinch, drag and zoom**, then **step through matches** one
  by one. The view follows the selected match.
- **Search results**: tap the status pill to see the count for each term.
- **Copy** the text of the selected match, or **Share** the image with the highlights drawn on.

### Lists and settings

- **Search lists**: create, edit, select and delete named lists, with up to 50 lists of up to
  32 terms each. Lists can be imported from and exported to plain text, one term per line.
- **Settings**: manual highlight colour (Yellow, Cyan, Magenta, White or a custom RGB colour),
  light, dark or system appearance, and help.
- **First run**: an intro on the camera permission screen, and three one-time hints shown over
  the live camera.

<p align="center">
  <img src="docs/images/intro.png" width="200" alt="First-run intro: the Spotword mark, 'Find words on any page', a short explanation and an Allow camera button">
  &nbsp;
  <img src="docs/images/live-scanning.png" width="200" alt="Live camera with floating controls and the one-time hint 'Type a word below, then point your camera at printed text'">
  &nbsp;
  <img src="docs/images/list-editor.png" width="200" alt="New list editor with the name Allergens and six terms, one per line, with a parsed preview">
  &nbsp;
  <img src="docs/images/settings.png" width="200" alt="Settings sheet with Highlight color, Appearance, Reset view and Help rows">
</p>

The screenshots come from the release build running on the Android emulator. The ingredients
label is a generated sample image, imported through the photo picker.

## Privacy

- Text recognition uses the **bundled** ML Kit Latin model and runs entirely on the device.
- The only runtime permission is the **camera**. The merged manifest also contains `INTERNET`
  and `ACCESS_NETWORK_STATE`, added by libraries rather than the app: ML Kit's Google
  `datatransport` component, which can send ML Kit usage and diagnostic data to Google, and
  CameraX's `camera-view` (through Media3). The app itself makes no network calls, and no
  images or recognised text leave the device.
- Camera frames, recognised text and imported images are kept in memory only and are never
  saved.
- Saved on the device: the manual query, search lists, highlight colour, match mode,
  appearance and which hints have been seen.
- **Share** writes a temporary annotated PNG to the app's private cache, readable only by the
  app you share it with. These files are cleaned up after 24 hours.

## Platform support

| Platform | Status |
|---|---|
| Android 7.0+ (API 24, targets API 37) | Full app |
| iOS | Builds and runs the shared UI with a placeholder where the camera would be; the status reports that camera OCR is Android-only. No iOS camera, OCR, list transfer or sharing yet, and saved searches are kept in memory. |

Recognition targets **printed Latin-script text**. Handwriting and other scripts are out of
scope for the bundled model.

## Tech stack

| Area | Technology |
|---|---|
| Language | Kotlin 2.4 |
| Multiplatform | Kotlin Multiplatform, with the Android-KMP library plugin for `shared` |
| UI | Compose Multiplatform 1.12, Material 3, Compose Multiplatform resources (strings and vector drawables) |
| Camera | CameraX 1.6 (`camera2`, `lifecycle`, `view`, `mlkit-vision`) |
| Text recognition | ML Kit Text Recognition v2, bundled Latin model |
| Images | `androidx.exifinterface` for imported-image orientation |
| Storage | Versioned JSON with `AtomicFile` for search sessions, SharedPreferences for small preferences |
| Tests | `kotlin-test`, Robolectric, Roborazzi screenshot tests |
| Build | Gradle with a version catalog (`gradle/libs.versions.toml`), AGP 9, R8 for release |

There is no DI framework, navigation library, database or network layer. The app is a single
screen with sheets and dialogs, so none is needed.

## Architecture

```
androidApp/            Android host: Activity, manifest, launcher icon, release config
shared/
  commonMain/          All UI and platform-neutral logic
    screen/            FinderScreen: assembles the single screen, its regions and the highlight overlay
    search/            Matching, saved-search session state, highlight colours, palette, geometry
    ocr/               Immutable OCR snapshots and live-frame freshness tracking
    camera/            expect/actual camera API, freeze and import state, live capture controls
    inspection/        Retained-image selection, match stepping and copy
    lists/             Search list sheet state and import/export wiring
    scanarea/          Live scan-area state, editor and dialog
    status/            Status derivation and the status pill/messages
    onboarding/        Permission intro and one-time hints
    ui/                Theme, shared components, sheets and dialogs
  androidMain/         CameraX session, ML Kit analysis, bitmap ownership, storage, pickers, sharing
  iosMain/             Framework entry point and the unsupported-camera placeholder
iosApp/                Xcode host for the shared framework
docs/                  Requirements, architecture, validation and release notes
```

Key decisions:

- **A strict platform boundary.** Shared code owns the UI, matching and state. CameraX, ML
  Kit, permissions, lifecycle and image buffers stay in `androidMain`. ML Kit results are
  copied into immutable shared snapshots, so no Android or ML Kit objects leak into common
  code.
- **Exact geometry.** OCR coordinates are kept in upright full-buffer space. They are
  projected onto the preview with the actual CameraX sensor-to-view transform, so highlights
  stay aligned through crop, scale and rotation.
- **Explicit ownership and bounded work.** Camera analysis keeps only the latest frame.
  Freeze, import and share each run on a single-flight worker with cancellation. Images are
  capped at 4 MP, and recognition results expire if no fresh frame arrives.
- **Unidirectional state.** Composables render immutable state from small, focused state
  holders. Frame processing never runs inside composables.

Details: [architecture](docs/architecture.md), [search requirements](docs/search-requirements.md),
[dependencies](docs/dependencies.md).

## Building and running

Requirements: Android Studio (or the Android SDK with a `local.properties` pointing to it) and
JDK 21. Xcode is needed only for the iOS placeholder.

```bash
./gradlew :androidApp:installDebug
```

Then launch Spotword on the connected device or emulator, tap **Allow camera**, and point the
rear camera at printed text.

Release builds use R8 and an upload key kept outside the repository. See
[release builds](docs/release.md) for key setup and the pre-upload device check.

```bash
./gradlew :androidApp:bundleRelease
```

## Tests

```bash
./gradlew :shared:testAndroidHostTest
```

Run the iOS and app compile checks too:

```bash
./gradlew :shared:compileKotlinIosSimulatorArm64 :androidApp:compileDebugKotlin
```

- **Unit tests** (`commonTest`) cover matching, list validation and transfer, session state
  ordering, freeze and import state, geometry and hint selection.
- **Robolectric tests** (`androidHostTest`) cover camera ownership and lifecycle, ML Kit result
  conversion, bitmap rendering, storage, sharing and Compose UI behaviour.
- **Screenshot tests** (Roborazzi) compare elements, regions and full screens in light, dark
  and 130% font variants against baselines in `shared/src/androidHostTest/screenshots/`.
  To re-record baselines after an intended UI change:

  ```bash
  ./gradlew :shared:testAndroidHostTest --tests '*ScreenshotTest' -PltfRecordScreenshots=true
  ```

Host tests can't prove camera behaviour or OCR quality on real hardware. What has and hasn't
been checked on devices is recorded in [validation](docs/validation.md).

## Project conventions

- [AGENTS.md](AGENTS.md) holds the project constraints, the Kotlin style rules (based on the
  Android Kotlin style guide) and the Material 3 design guidance.
- User-facing text lives in `shared/src/commonMain/composeResources/values/strings.xml`.
- Coding-agent roles and the review workflow are described in
  [the workflow protocol](docs/agent-workflow/protocol.md) and
  [review workflow](docs/review-workflow.md).

## Status

Spotword is preparing for a Google Play closed test. The Android app is feature-complete for
its first release. Remaining work is the store listing, privacy policy and a full pass on a
physical device.
