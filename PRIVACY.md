# Plate privacy

Plate has no account and no analytics. Your food diary, weight, water, workouts, goals, and profile stay on your phone.

## What never leaves your phone

- Your diary, weight, water, workouts, and goals
- Selfie-of-the-day photos — they are also excluded from Android cloud backups and device-transfer copies
- Your food requests list (the request itself is only sent if you choose to email it, below)

Android's own backup may copy other app data to your Google account if you have device backup turned on; that is between you and Google, and selfies are excluded from it.

## When Plate uses the network

Plate works offline. It connects only for these things:

1. **Online food search** — when you search beyond the foods already on your phone, your search words are sent to [Open Food Facts](https://world.openfoodfacts.org) and [USDA FoodData Central](https://fdc.nal.usda.gov) to find matching products.
2. **Barcode lookup** — when you scan a barcode, the barcode number is sent to Open Food Facts to fetch that product. The scan itself uses Google's on-device barcode scanner.
3. **Menu updates** — about once a day (hourly while a food request of yours is waiting), Plate checks this GitHub repository for an updated restaurant-menu file and downloads it if it changed. No personal data is sent; GitHub sees the request like any file download.
4. **App updates** — Plate checks this repository for a newer version. If you tap Update, it downloads the installer from here, verifies its SHA-256, and Android asks you to confirm the install.
5. **Food requests** — if you tap to send a request, your email app opens with the food or restaurant name and details you typed, addressed to booraparth@muse.ai. Nothing is sent until you send that email yourself, and it comes from your own email address.

As with any internet connection, the services above can see your IP address when your phone contacts them. Plate sends no advertising ID, no device fingerprint, and no usage tracking.

## Permissions

- **Internet** — the connections listed above.
- **Notifications** — to tell you when a food you requested has been added, or an update is ready. You can decline; Plate still works.
- **Install packages** — only to install Plate's own updates from inside the app. Android asks you to confirm every install.

Plate does not ask for location, contacts, microphone, or camera permission (selfies and barcode scans use your camera app / Google's scanner UI).

## Questions

Email [booraparth@muse.ai](mailto:booraparth@muse.ai?subject=Plate%20privacy) or open an issue in this repository.

Calorie targets in Plate are estimates, not medical advice.
