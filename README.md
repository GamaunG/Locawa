# Locawa

Locawa is a free, open-source wallet for loyalty cards. Keep the card photos and
their barcodes on your device and present them at the checkout.

## Features

- Cards with any number of barcodes (QR, Data Matrix, Aztec, PDF417, EAN, UPC,
  Code 39/93/128, ITF, Codabar) — scanned from photos or entered manually.
- Built-in photo editor: perspective correction, crop with card-ratio snapping,
  solid or blurred backgrounds, adjustable image quality.
- List, grid and stack views, drag-and-drop ordering, folders.
- Full-screen code presentation with optional brightness boost.
- Home screen shortcuts for individual cards.
- Material 3 with Material You, custom seed colors, palette styles and color
  specifications; light, dark and black themes.
- English and Russian, per-app language support.
- Zip backup and restore with selective export of settings and cards.

## Privacy

Locawa works fully offline and declares no permissions. All data stays on the
device in the app's private storage.

## Building

Requirements: JDK 21 and an Android SDK with `platforms;android-37.1` and
`build-tools;37.0.0`.

```
./gradlew :app:assembleDebug
```

Debug builds are signed with the public keystore committed in `app/`.
Release signing is configured through Gradle properties kept outside the
project; see [docs/RELEASING.md](docs/RELEASING.md).

## License

GNU General Public License, version 3. See [LICENSE](LICENSE).
