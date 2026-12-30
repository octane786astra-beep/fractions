<p align="center"><img src="docs/icon.png" width="112" alt="Fractions icon"></p>
<h1 align="center">Fractions</h1>
<p align="center">A calm home screen for Android. Three pages, no ads, no tracking.</p>

<p align="center">
  <img src="docs/screens/tiles.png" width="32%" alt="Tiles: apps in drawers">
  <img src="docs/screens/root.png" width="32%" alt="Root: widgets and cards">
  <img src="docs/screens/search.png" width="32%" alt="Search">
</p>
<p align="center"><img src="docs/screens/themes.png" width="98%" alt="The four themes side by side"></p>

## What it does

**Tiles**, the middle page
- Apps sort themselves into drawers. Rename, reorder, fold or hide them as you like, and keep favourites in a dock.
- Each tile can show how long you used the app today.
- Drawer and app names have their own text size.

**Root**, the page on the left
- Widgets of any app, in their own shape and size. Small ones stand side by side. Pull an edge to resize.
- Every widget folds into a slim bar and opens again with a tap.
- Built-in cards: notes, weather, media player, calculator and unit converter.

**Conversations**, the page on the right
- Messages from your notifications in one list, with replies, filters and tags. *Early version.*

**Everywhere**
- Usage goals: a daily limit per app, with a reminder when time is up.
- One search for apps, contacts and settings.
- Four themes, icon packs, wallpapers, backup and restore.

## Privacy

- No account, no analytics, no ads, no crash reports.
- The app talks to one service only: [Open-Meteo](https://open-meteo.com), for the weather. It receives the city you typed or your approximate location, and nothing else. Requests to any other address are refused [in the code](app/src/main/kotlin/com/fractions/launcher/core/data/DataModule.kt) and in the [network configuration](app/src/main/res/xml/network_security_config.xml).
- Without a weather card, the app makes no connection at all.
- A web search opens in your browser, after you tap it.
- Usage times, notes and messages stay on the phone.
- Messages are read only after you finish the setup of Conversations, and only from the chat apps you leave switched on there. Until then, notification access serves the media player and the dots on tiles.

## Battery

- No scheduled background jobs and no wake locks.
- Hidden pages stop: clocks, progress bars and media updates run only while you can see them.
- Usage goals look at the app in front only while the screen is on, and less often while no limit is near.

## Install

**[Download the latest APK](https://github.com/octane786astra-beep/fractions/releases/latest)** (Android 8.1 or newer)

1. Open the downloaded file on your phone and allow your browser or file manager to install apps when Android asks.
2. Open Fractions and choose it as home app.
3. Android 13 and newer hold back some permissions of apps from outside a store. If a switch is grey or says "Restricted setting", open Settings > Apps > Fractions, tap the menu with three dots and choose "Allow restricted settings". Then switch the permission on.

Samsung's Auto Blocker and Google Play Protect can stop or question the installation. In Brazil, Indonesia, Singapore and Thailand Android also asks for a [one-time setup](https://developer.android.com/developer-verification) before it installs apps of developers who are not registered with Google. Fractions is not registered.

To go back, choose your old home app in Settings > Apps > Default apps, or uninstall Fractions.

### Build it yourself

1. Install JDK 17 or newer and the Android SDK with platform 37.
2. Write the SDK's path into `local.properties`: `sdk.dir=/path/to/sdk`
3. Connect a phone with USB debugging and run:

```
./gradlew :app:assembleSmooth
adb install -r app/build/outputs/apk/smooth/app-smooth.apk
```

`smooth` is made for daily use, `:app:assembleDebug` is for development and slower. In both, Conversations reads only the test app `:fakechat` until you turn on "Real apps" under Settings > Conversations.
Your own build and the download are signed with different keys. To change from one to the other, uninstall first. That deletes the app's data.

## Permissions

Every permission is optional. Without one, only its feature is missing.

| Permission | Used for |
|---|---|
| Usage access | Time per app, usage goals |
| Display over other apps | The reminder when a limit is reached |
| Notification access | Conversations, media player, dots on tiles |
| Accessibility service | Reminders without a permanent notification, double tap to lock |
| Contacts | Contacts in the search |
| Approximate location | Weather where you are. You can type a city instead |
| Internet | Weather |

The accessibility service only learns which app is open. It cannot read the screen.

## Development

Kotlin, Jetpack Compose, Coroutines, Hilt, Room and DataStore. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) describes the structure.

```
./gradlew :app:testDebugUnitTest
```

Changes are listed in [CHANGELOG.md](CHANGELOG.md).

## Credits

Weather data by [Open-Meteo.com](https://open-meteo.com), licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The typeface is [Inter](https://rsms.me/inter/). See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
