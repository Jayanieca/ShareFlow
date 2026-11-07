# ShareFlow

**Save a link from Android’s Sharesheet, give it a purpose, and find it later.**

ShareFlow is a local-first Android bookmark inbox. Pick **ShareFlow** in a browser’s Share menu, check the address, add an optional title and a “Why I saved it” note, choose a category, and tap **Save link**. You can also add a URL from the library. Search across titles, addresses, notes, and categories, or narrow the list with **Inbox**, **Read**, **Watch**, and **Reference**. Every entry can be opened, edited, or deleted.

The app requests zero runtime permissions and has no Internet permission. Links and notes live in an app-private Room database. Saving and browsing the library work offline. Tapping **Open** sends the validated address to Android’s web link handler. Clearing app data or uninstalling removes the library.

## Screenshots

<img src="docs/screenshots/share-review.png" alt="Share review with a URL, title, note, and selected category" width="280"> <img src="docs/screenshots/library.png" alt="ShareFlow library with search, category filters, and two saved links" width="280">

Captured on the Android 16 emulator with sample links.

## Run on Windows

1. Install [Android Studio](https://developer.android.com/studio/install) and extract the project to a folder you can write to, such as `C:\Projects\ShareFlow`.
2. Open the folder that contains `settings.gradle.kts`. In **Tools → SDK Manager**, install **Android 16 (API 36)** under SDK Platforms and **Android SDK Build-Tools 35.0.0** and **Android SDK Platform-Tools** under SDK Tools. Turn on **Show Package Details** to select Build-Tools 35.0.0. Accept the SDK licenses in Studio.
3. In **File → Settings → Build, Execution, Deployment → Build Tools → Gradle**, select JDK 17 for **Gradle JDK**. Use **Download JDK** in that menu if needed. A distribution such as [Eclipse Temurin 17](https://adoptium.net/temurin/releases/?version=17) works for both Studio and PowerShell.
4. Sync Gradle. Select the **app** run configuration. Connect a phone with USB debugging enabled or create an Android Virtual Device in **Tools → Device Manager**, then press **Run**. ShareFlow supports Android 8.0 (API 26) and later. [Run on a hardware device](https://developer.android.com/studio/run/device)

### PowerShell

Open PowerShell in the project root. If Java 17 is already on your PATH or in `JAVA_HOME`, use that installation. Otherwise, set `JAVA_HOME` to the path shown for your JDK 17 in Android Studio. If you open the project in Studio first, it writes the SDK location to your ignored `local.properties`. For a terminal-only setup, set `ANDROID_HOME` to your SDK path.

```powershell
# Change this example to your actual JDK 17 directory.
$env:JAVA_HOME = 'C:\Path\To\jdk-17'
# Use the SDK location shown in Android Studio's SDK Manager.
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

& "$env:JAVA_HOME\bin\java.exe" -version
.\gradlew.bat --version
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
```

The app APK is at `app/build/outputs/apk/debug/app-debug.apk`. To install the debug build on one connected device and run the Android tests, use the commands below. See the device checklist for USB setup, verification, and screenshots. [Testing guide](docs/TESTING.md)

```powershell
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices -l
.\gradlew.bat :app:installDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

| Component | Project version |
| --- | --- |
| JDK and JVM target | 17 |
| Gradle Wrapper | 8.13 |
| Android Gradle Plugin | 8.11.1 |
| Android SDK | Compile and target 36, minimum 26 |
| Kotlin and Compose compiler plugin | 2.1.21 |
| Compose BOM | 2025.06.01 |
| Room and KSP | Room 2.7.2, KSP 2.1.21-2.0.2 |

[AGP compatibility](https://developer.android.com/build/releases/agp-8-11-0-release-notes) · [Compose compiler setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler) · [KSP release](https://github.com/google/ksp/releases/tag/2.1.21-2.0.2)

## How the MVP works

1. `ShareActivity` receives an Android `ACTION_SEND` intent with MIME type `text/plain`. It reads shared text and an optional title and shows a review form. Each incoming share gets its own review, so a second share preserves the first draft. A share containing several supported links offers a choice. Saving always takes an explicit tap.
2. `LinkUrl` checks HTTP and HTTPS URLs with a dotted ASCII hostname or a standard dotted IPv4 address. It rejects credentials, malformed hosts, unsupported schemes, and invalid ports. It lowercases the scheme and host, removes the scheme’s default port, and supplies a root slash for an empty path. It preserves the path, query string, and fragment as written. Punycode hostnames and percent-encoded text are accepted.
3. `LinkStore` checks for an existing normalized address and writes inside a Room transaction. A unique index enforces one row per normalized URL across categories. A duplicate leaves the original entry intact. For example, `HTTPS://Example.com:443` and `https://example.com/` match. A different query, fragment, or scheme yields a separate entry.
4. `MainActivity` observes the Room library and renders it with Compose. Search matches literal substrings in memory and works together with the category filter. The editor can change all saved fields and deletion asks for confirmation.

The capture parser inspects the first 16,384 characters, offers up to 12 distinct choices, and caps individual addresses at 4,096 characters. For URLs embedded in prose, it trims likely sentence punctuation. Review the address field before saving if that punctuation belongs to the link. Addresses are validated for scheme and structure. The displayed destination is still worth checking before opening.

| Code | Where to start |
| --- | --- |
| Android entry points | `AndroidManifest.xml`, `ShareActivity.kt`, `MainActivity.kt` |
| Capture and validation | `LinkUrl.kt` |
| Persistence and search | `LinkStore.kt`, `ShareFlowModel.kt`, `app/schemas/` |
| UI | `LibraryScreen.kt`, `LinkEditor.kt`, `ShareFlowTheme.kt` |
| Tests | `app/src/test/`, `app/src/androidTest/`, `docs/TESTING.md` |

[Android’s sharing guide](https://developer.android.com/develop/ui/compose/sharing/receive) · [Room documentation](https://developer.android.com/training/data-storage/room)

## From Linkora to ShareFlow

Linkora is a local-first organizer for Android, desktop, and web. Its repository documents nested folders, tags, search, metadata, offline page capture, import and export, and optional self-hosted sync. Its Android source has a dedicated share activity with an optional auto-save service, and its Room DAO supports search, notes, and per-folder URL checks. [Linkora README](https://github.com/LinkoraApp/Linkora/blob/1e3890b232d5cbd6c446380ffc297e7656812a4b/README.md) · [Android share source](https://github.com/LinkoraApp/Linkora/blob/1e3890b232d5cbd6c446380ffc297e7656812a4b/androidApp/src/main/kotlin/com/sakethh/linkora/ShareToSaveActivity.kt) · [Room DAO](https://github.com/LinkoraApp/Linkora/blob/1e3890b232d5cbd6c446380ffc297e7656812a4b/shared/src/commonMain/kotlin/com/sakethh/linkora/data/local/dao/LinksDao.kt)

ShareFlow uses an independent Android codebase and original UI and icon. Its portfolio focus is the share review, a single copy per normalized address, and a prominent place to capture the reason you saved it. The reference and third-party tooling notices are recorded in [Attribution](docs/ATTRIBUTION.md).

## Publish and extend

Build and test locally, then follow the steps for an empty GitHub repository, the first push, and GitHub Actions verification. The included workflow builds the APK and Android test APK and runs lint and JVM tests. [GitHub publishing guide](docs/PUBLISHING.md)

The next milestones are optional page metadata, on-device category suggestions, and opt-in revisit reminders. [Roadmap](docs/ROADMAP.md)

ShareFlow source is available under the [MIT License](LICENSE). The bundled Gradle Wrapper has its own [license and notices](licenses/gradle-LICENSE.txt).
