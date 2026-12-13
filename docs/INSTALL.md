# Installing the app on Mama's phone

The app is not in the Play Store. You copy the APK file to the phone once and
install it. Updates work the same way and keep her list.

## 1. Build the APK (on the PC)

```powershell
cd android
.\gradlew.bat assembleRelease
```

The signed APK is `android/app/build/outputs/apk/release/app-release.apk`.
Signing needs `~/aktionen-app-signing/keystore.properties` and the keystore
next to it (see "The signing key" below).

## 2. Put it on her phone

Any of these works:

- **USB cable:** connect the phone, choose "Dateiübertragung" on the phone,
  copy the APK into the `Download` folder.
- **Message to herself:** send the APK by e-mail, WhatsApp or Google Drive and
  open it on the phone.
- **adb** (USB debugging on): `adb install app-release.apk`

## 3. Install (on the phone, in German)

1. Open **Eigene Dateien** (Samsung) or **Dateien**, then **Downloads**, and tap
   the APK.
2. Android says installing from this source is not allowed: tap
   **Einstellungen**, switch on **Diese Quelle zulassen**, go back.
3. Tap **Installieren**. If Play Protect warns about an unknown app, tap
   **Trotzdem installieren** (the warning appears because the app isn't in the
   Play Store).
4. Open the app and tap **Ja, gerne** when it asks about notifications.
5. Afterwards you can switch **Diese Quelle zulassen** off again.

## 4. Set it up for her

- Under **Meine Liste** → **Produkt hinzufügen**, search for what she buys and
  tick exactly those products.
- **Einstellungen**: choose when the daily message comes (default 08:00).
- Samsung puts apps it thinks are unused to sleep, which can stop the daily
  message: **Einstellungen → Akku → Hintergrundnutzungslimits → Nie
  schlafende Apps**, add **Aktionen**.

## Updates

Build a new APK (raise `versionCode` in `android/app/build.gradle.kts`),
install it over the old one the same way. Her list stays.

## The signing key

`~/aktionen-app-signing/` holds the release key (`aktionen-release.jks`) and
its passwords (`keystore.properties`). **Back that folder up** (e.g. USB
stick, password manager). Without it, updates can't be installed over the
existing app: she'd have to uninstall it and lose her list. Never commit it.

A phone that already has a debug build (from Android Studio / `assembleDebug`)
must uninstall it first, because the signatures differ.
