# Plate

**Track calories and macros by portion — no account, no weighing, everything stays on your phone.**

Built for Canadian foods and restaurants, plus the home food that actually gets eaten: dal, sabzi, roti meals, chai, shakes, and leftovers.

<p align="center">
  <a href="https://raw.githubusercontent.com/mrboora04/ICE3/main/release/Plate.apk"><img src="https://img.shields.io/badge/Download_Plate_for_Android-brightgreen?logo=android&style=for-the-badge" width="720" alt="Download Plate for Android"></a>
</p>

<p align="center">
  Android 8.0+ · Works offline · Light and dark themes · <a href="https://mrboora04.github.io/ICE3/">Share page</a>
</p>

<p>
  <img src="docs/screenshots/today.png" width="24%" alt="Today screen">
  <img src="docs/screenshots/add_food.png" width="24%" alt="Add food screen">
  <img src="docs/screenshots/progress.png" width="24%" alt="Progress screen">
  <img src="docs/screenshots/profile.png" width="24%" alt="Profile screen">
</p>

## What you can do

### Log food fast

- Daily calorie and macro target, set to your goal
- Food diary with a portion helper — spoons, cups, glasses, or your hand
- Search 6,000+ Canadian foods, or scan a barcode
- Browse 14 Canadian restaurant menus (2,100+ items)

### Build what you made

- Make-it-yourself builders: shake, pizza, chai & coffee, roti meal, sandwich, eggs, and rice bowl
- Type what went in — for example, "party size cheese pizza with paneer and onion" or "1 banana, 30 g berries, a spoon of peanut butter, 400 ml milk" — or pick it, and see the math
- Builders save as one item, so logging it again is one tap

### Track the rest of the day

- Water by your own bottle, glass, or cup — one tap each, also from the home-screen widget
- Weight, with a progress chart
- A step-by-step weight forecast on Profile from today's real meals, water, and logged workouts
- Selfie of the day (camera only): blurred until you tap it, before/after compare, optional screen lock

## Install

1. Tap the download button above to get `Plate.apk`.
2. Open it and allow install from unknown sources. Android 8.0+.

Plate checks for new versions itself: when one is out, the Today screen shows what's new and an **Update** button. The installer file is deleted automatically after the update; older Plate installers in Downloads can be removed from Profile → Clean up old Plate installers.

## Privacy

- No account. Your diary, weight, water, and workouts stay on your phone.
- Selfie-of-the-day photos never leave your phone and are left out of backups.
- Plate works offline. The network is used for things you ask for, like checking for an update or sending a food request.

## Request a food or restaurant

Can't find a food or a restaurant? Use **Request it** in the app, or email [booraparth@muse.ai](mailto:booraparth@muse.ai?subject=Plate%20food%20request) with the name and, if you have it, a photo of the label or menu. Restaurant requests get the whole menu added, not just one item.

## Data and licences

- Contains information licensed under the [Open Government Licence – Canada](https://open.canada.ca/en/open-government-licence-canada): Health Canada, *Canadian Nutrient File, 2026*.
- Restaurant menus come from each chain's official Canadian nutrition info, with sources in `canada_restaurants.csv`. Restaurants that publish none (e.g. Amaya) are marked as estimates and shown with ≈. Plate isn't affiliated with any restaurant.
- Also uses USDA [FoodData Central](https://fdc.nal.usda.gov) (public domain) and [Open Food Facts](https://world.openfoodfacts.org) (Open Database License).

Calorie targets are estimates, not medical advice.

## For developers

```bash
./gradlew assembleRelease     # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest   # tests, and renders docs/screenshots/*.png
```

**Releasing an update:** bump `versionCode` and `versionName` in `app/build.gradle.kts`, write two or three lines in `release/next-notes.md` (each starting with `- `), and push to `main`. GitHub Actions then tests, builds and signs Plate with the release key (kept only in the repo's encrypted secrets), checks the signature against `release/signing-cert-sha256.txt`, and publishes `release/Plate.apk` and `release/latest.json`. Installed copies then show the Update badge. Pushes that don't raise the version only run the tests.

## Licence

Plate's code is licensed under the [Apache License 2.0](LICENSE). Food data keeps the licences listed above.
