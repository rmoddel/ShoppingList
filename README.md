# GroceryBrain — Android

A lightweight, local shopping checklist, designed like a categorized paper grocery list. Android 8+; target API 36. No account, cloud database, personal shopping data, OCR model, image scanner, or third-party runtime dependency. New installations start empty; existing local lists and catalog data are retained.

## Everyday use

- Type an item and tap **Add**, or tap **Paste list** to bring in a whole one-item-per-line list from a chat or another app. Tap **Add items** once. Parenthetical quantities such as `Flour (2)` are recognized. The list is grouped into color-coded grocery categories automatically.
- Tap the checkbox or item itself to mark it purchased. Purchased items move to the bottom; tap again to uncheck. Use the small row menu or long press to edit quantity, category, store, or remove an item.
- **Choose file** accepts CSV/TSV or UTF-8 plain text. CSV fields: Item, Quantity, Store, Purchased, Notes, optional Category. Exact duplicate imports are skipped; no existing items are removed.
- The Android Share menu accepts text and CSV. For handwritten paper, have your preferred OCR assistant read and clarify it, then share or paste the resulting text. GroceryBrain intentionally contains no OCR or camera handling.

## Optional extras

The top-right menu contains new list and list history, store filtering, sharing remaining items, reusable foods, settings, purchased-item visibility, and local Android dictation when supported by the phone. No store must be specified, and no catalog setup is needed.

## Privacy and build

Local AtomicFile JSON storage; backup disabled. No INTERNET or ACCESS_NETWORK_STATE permission. Uninstalling or clearing app data deletes saved lists; update in place to retain them.

Requires JDK 17+, Gradle 8.13, Android SDK Platform 36 and Build Tools 36.0.0. AGP 8.13.2. Run `./build.sh` or the GitHub Android build workflow. Preserve the existing signing key for upgrades; never commit it. No Play distribution automatically.

Host tests cover plain text/CSV/TSV import, parentheses quantities, local category rules, and voice parsing. Test native UI, in-place upgrade, and handset dictation on a real Android device.
