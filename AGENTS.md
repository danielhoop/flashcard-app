# Card Learning Android App

## Overview

This is a Kotlin Android app built with Jetpack Compose. It helps users create foreign-language question/answer learning sets, practise them with text-to-speech, and export/import sets as `.cl` files or QR codes.

## Project layout

- `app/src/main/java/com/danielhoop/cardlearning/MainActivity.kt` — Compose screens, navigation, dialogs, icons, file pickers, and QR camera UI.
- `app/src/main/java/com/danielhoop/cardlearning/AppViewModel.kt` — app state, editor state, practice flow, timer, import/export, and navigation decisions.
- `app/src/main/java/com/danielhoop/cardlearning/LearningDatabase.kt` — SQLite schema and persistence.
- `app/src/main/java/com/danielhoop/cardlearning/PracticeEngine.kt` — answer normalization, Levenshtein comparison, random rounds, and review-round weighting.
- `app/src/main/java/com/danielhoop/cardlearning/TtsController.kt` — available TTS language discovery and speech.
- `app/src/main/java/com/danielhoop/cardlearning/Models.kt` — data models and screen/state types.
- `app/src/test` — JVM unit tests for practice logic.

## Build and verification

Run from the repository root in PowerShell:

```powershell
.\gradlew.bat lintDebug testDebugUnitTest assembleDebug --no-configuration-cache
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

For a quick compile-only check:

```powershell
.\gradlew.bat :app:compileDebugKotlin --no-configuration-cache
```

## Implementation conventions

- Keep UI state and navigation decisions in `AppViewModel`; keep composables focused on rendering and event forwarding.
- Use `apply_patch` for source changes. Do not edit generated files under `app/build`.
- Preserve the existing monochrome, custom-drawn icon style unless a requested Material icon is explicitly called for. The QR action uses `Icons.Default.QrCode2` from `material-icons-extended`.
- Set-editor modifications mark the editor dirty. Back navigation must ask for confirmation before discarding unsaved changes; saving, deleting, or explicitly discarding clears that state.
- TTS engines are device-specific. Do not serialize engine package names in learning-set exports; imports resolve languages to an available/default device engine.
- Trophies, scores, and practice history are derived/local state and must not be included in exported JSON.
- Keep export JSON compact because it may later be encoded as a QR payload. Current keys are `n`, `ql`, `al`, `t`, `i`, `s`, `x`, `r`, and `c`; cards are `[question, answer]` tuples. Backward compatibility is not required.
- When adding persisted settings, update both the fresh-install schema and `LearningDatabase.onUpgrade`, incrementing the database version and providing an explicit migration.
- The `showCorrectResult` setting displays a colored-star modal for tolerated but non-perfect answers; the compact export key is `r` and its database column is `show_correct_result`.
- Practice prompts and wrong-answer result dialogs use inline `Icons.AutoMirrored.Filled.VolumeUp` controls. The prompt and response speech callbacks must use their respective configured TTS engines/languages, and no “tap to listen” helper text is shown.
- The main practice prompt surface should use the surrounding feedback background rather than a white fill. Dismissing the retry-answer dialog opens the existing leave-practice confirmation.
- QR camera analysis must handle `ImageProxy` rotation without calling unsupported ZXing luminance-source rotation methods. Always close every `ImageProxy` in the analyzer.
- TTS initialization callbacks can arrive asynchronously; avoid `lateinit` state that is read before initialization.

## Testing notes

Practice behavior is covered by `PracticeEngineTest`. If changing normalization, tolerance, random-round construction, or review weighting, update/add unit tests there. Manual checks should cover editor save/back behavior, file and QR import/export, camera permission denial, portrait QR scanning, and TTS language selection.
