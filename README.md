# Locawa

Offline loyalty card wallet for Android. Store card photos and barcodes locally with zero permissions and no internet access.

## Features

- **Private & offline** — requires no Android permissions; all data stays on your device.
- **Smart photo editor** — automatically detects card boundaries, adjusts perspective with a magnifier, fills or blurs the background, and extracts barcodes from the photo.
- **Manual barcodes & custom cards** — generate common 1D and 2D barcodes (QR, EAN, UPC, Code 128, etc.) and customize photo-less cards with colors and styles.
- **Fast at checkout** — keep multiple photos and codes on one card, view codes full-screen with optional brightness boost, and pin cards to your home screen with custom-cropped icons.
- **Flexible organization** — switch between List, Grid (pinch to adjust columns), and Stack views, reorder with drag-and-drop, and group cards into folders.
- **Selective backups & storage control** — export and import ZIP backups picking specific cards, folders, and settings; optionally keep editable photo originals or clear them anytime to free up space.
- **Material You** — Auto, Light, Dark, and pure Black (AMOLED) themes with dynamic wallpaper colors (Android 12+) or a custom palette.

## Requirements

- Android 8.0 or higher (dynamic wallpaper colors require Android 12+).

## Building

Requirements: JDK 17 or newer and an Android SDK with `platforms;android-37.1` and `build-tools;37.0.0`.

```
./gradlew assemble
```

Debug builds are signed with the public keystore committed in `app/`.
Release signing is configured through Gradle properties kept outside the
project; see [docs/RELEASING.md](docs/RELEASING.md).

## License

GNU General Public License, version 3. See [LICENSE](LICENSE).
