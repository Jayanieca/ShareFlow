# Attribution

## Linkora

Linkora by Saketh Pathike and contributors was the product reference. The review used commit `1e3890b232d5cbd6c446380ffc297e7656812a4b` on `master`, including the README, license, development notes, Android manifest and share activity, and Room links DAO. [Pinned source tree](https://github.com/LinkoraApp/Linkora/tree/1e3890b232d5cbd6c446380ffc297e7656812a4b)

- The README and development notes describe a Kotlin Multiplatform project with Room and separate Android, desktop, and web entry points. [Development guide](https://github.com/LinkoraApp/Linkora/blob/1e3890b232d5cbd6c446380ffc297e7656812a4b/DEVELOPMENT.md)
- The Android manifest registers a plain-text share entry point. Its implementation reads shared extras and can use a foreground service when auto-save is enabled. [Android manifest](https://github.com/LinkoraApp/Linkora/blob/1e3890b232d5cbd6c446380ffc297e7656812a4b/androidApp/src/main/AndroidManifest.xml) · [Share activity](https://github.com/LinkoraApp/Linkora/blob/1e3890b232d5cbd6c446380ffc297e7656812a4b/androidApp/src/main/kotlin/com/sakethh/linkora/ShareToSaveActivity.kt)
- The Room DAO includes title and note updates, searches, and URL lookups scoped to link type or folder. [Links DAO](https://github.com/LinkoraApp/Linkora/blob/1e3890b232d5cbd6c446380ffc297e7656812a4b/shared/src/commonMain/kotlin/com/sakethh/linkora/data/local/dao/LinksDao.kt)

Linkora is MIT-licensed, with copyright © 2023 Saketh Pathike. ShareFlow credits Linkora as inspiration. This repository contains original app code and art and includes zero Linkora source files, assets, or screenshots. If you later copy or adapt Linkora material covered by its MIT license, retain the upstream copyright and full permission notice with the copied or substantial portions you distribute. [Upstream MIT license](https://github.com/LinkoraApp/Linkora/blob/1e3890b232d5cbd6c446380ffc297e7656812a4b/LICENSE)

## Gradle Wrapper

The launcher scripts and wrapper JAR come from Gradle 8.13. Their original notices and the upstream license are included. The wrapper properties pin the Gradle distribution SHA-256. [Gradle source](https://github.com/gradle/gradle/tree/v8.13.0) · [Gradle license and notices](../licenses/gradle-LICENSE.txt) · [Gradle checksums](https://gradle.org/release-checksums/#8.13)
