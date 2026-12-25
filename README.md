# GroceryBrain (ShoppingList) — Android

Local-first native Android shopping lists. Android 8+; target API 36. No account, cloud database, or personal shopping data in this repository. New installs start with an empty shopping trip and a small generic reusable foods catalog. Existing installs retain their locally saved trips.

## Shopping

- Select a store, type or dictate items, or tap **Import / Scan**.
- **Scan paper with camera** takes a full-resolution photo; **Choose a photo** opens the photo picker. Bundled Google ML Kit Latin text recognition runs on-device. Review or correct recognized text before importing. Printed text generally works better than cursive handwriting. The captured temporary photo is deleted after processing.
- **Choose CSV or text file** imports a UTF-8 list from Android Files. CSV or TSV with the headings `Item,Quantity,Store,Purchased,Notes` preserves those fields, and can add previously unknown stores. Plain text uses one item per line, optional quantities, and a known store suffix such as `2 eggs from Costco`. The Android Share menu also accepts text, CSV and photos.
- **Paste or type a list** is convenient for transferring a chat list. Review the editable text, preview, choose the current trip or a new one, then import. Exact duplicates are skipped; existing items are never removed or overwritten by an import.
- Shopping Mode shows large checkboxes, a remaining count, and hides purchased items. Screen stays awake until exiting the mode.
- Reusable foods remember category, preferred brand/type/store, aliases and notes. Customize stores and manage independent trips.
- The microphone uses Android's on-device SpeechRecognizer (Android 12+ with compatible local language model). If unavailable, use typing or a keyboard configured for local dictation.

## Privacy

There is no backend, account or cloud sync. Application data is stored in an Android AtomicFile JSON document. Android cloud backup is disabled. The app has no INTERNET or ACCESS_NETWORK_STATE permission; text recognition uses the bundled model, no OCR upload is needed. Photos chosen from other apps and third-party camera/keyboard apps follow their own privacy settings. Uninstalling or clearing app data deletes saved trips.

## Build

Requires JDK 17+, Gradle 8.13, Android SDK Platform 36 and Build Tools 36.0.0. The build uses AGP 8.13.2 and Google ML Kit bundled Text Recognition 16.0.1.

```sh
export ANDROID_HOME=/path/to/android-sdk
./build.sh
```

The APK is locally test-signed in `dist/`. The test signing key is generated if missing; keep the original test key for in-place updates. Never commit the key. For Play distribution, use a separate production signing workflow. No private shopping data or signing keys are included.

## Verification

Host-side parser tests cover voice entry, plain-text/CSV/TSV import, check marks, exact duplicate handling, and persistent model state. Verify camera, photo picker, OCR and voice with a real Android handset, including airplane mode and local list persistence.
