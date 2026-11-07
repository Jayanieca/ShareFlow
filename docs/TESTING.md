# Test ShareFlow

## Automated checks

From the ShareFlow project root on Windows:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

The first command runs JVM tests for URL validation, normalization, text extraction, and search. It also checks Android lint and builds both APKs. The second command needs an emulator or a USB-connected device. Android tests verify Room insert/edit/delete, global duplicates, concurrent saves, incoming intent handling, independent drafts, and confirmation before a share is written. The save UI test uses a unique test address and cleans up that entry.

Look for reports at app/build/reports/tests/testDebugUnitTest/index.html, app/build/reports/lint-results-debug.html, and app/build/reports/androidTests/connected/debug/index.html.

## Connect your Android phone

1. On the phone, go to **Settings → About phone** and tap **Build number** seven times. The location can vary by manufacturer. In **Developer options**, turn on **USB debugging**.
2. Connect with a USB data cable, unlock the phone, and accept the computer’s debugging prompt. If Windows needs a USB driver, follow the Android device guide for the manufacturer. [Android device setup](https://developer.android.com/studio/run/device)
3. In Android Studio, select the phone in the device list and click **Run**. For PowerShell, confirm the device appears as device below. If it shows unauthorized, unlock it and accept the prompt again. For this checklist, keep one device attached.

```powershell
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
& $adb devices -l
.\gradlew.bat :app:installDebug
```

## Physical-device checklist

Use sample URLs and notes so you can share your test screenshots safely. Record your device model, Android version, sender app, and the result of each case.

| Case | Steps | Expected result |
| --- | --- | --- |
| Fresh library | Launch ShareFlow from the home screen. | The empty library explains how to share or add a link. Android shows no permission prompt at launch. |
| Real Sharesheet capture | Open https://example.com/ in your browser, tap **Share → ShareFlow**, and add title **Example article**, note **Ideas for weekend reading**, category **Read**. Save and tap **Done**. | The review shows the URL before saving. The success screen names **Read**. **Done** returns to the sender, and the entry appears in the library. |
| Cancel and rotate | Share a different URL. Enter a draft note, rotate the phone, then cancel. | The note survives rotation. The library gains no entry. |
| More than one URL | Select and share a note containing https://example.com/one and https://example.org/two. Choose the second link on the review screen and save it. | The URL field updates to the second address and the library gains only that entry. |
| Duplicate | Use **Add link** to enter HTTPS://EXAMPLE.COM:443, choose **Watch**, and save. | The app reports that it is already saved in **Read** as **Example article**. The existing note and category are preserved. |
| Query and fragment | Add https://example.com/?mode=demo#top and check the saved address. | The app keeps the query and fragment and creates a separate entry. |
| Invalid URLs | Try javascript:alert(1), file:///sdcard/notes, and https://trusted.example@other.example in **Add link**. | Each shows a validation error and creates no entry. |
| Text without a link | Share a plain-text sentence with no URL. | Review explains the missing link. You can paste an address or cancel. |
| Search and edit | Search for **WEEKEND**, filter by **Read**, then edit the matching title, note, and category. Clear the search and check the new category. | Search is case insensitive, the filter narrows matches, and the edit survives reopening. |
| Edit collision | Edit another entry and change its URL to https://example.com/. | The duplicate message appears, and both saved entries keep their previous values. |
| Open | Tap **Open** on https://example.com/. | Android opens the external handler, typically your browser. Back returns to ShareFlow. |
| Offline and persistence | Enable airplane mode and confirm Wi-Fi is off. Force-stop ShareFlow, reopen it, and add, search, or edit a sample link. | Existing data remains and local operations succeed offline. |
| Delete | Tap **Delete → Keep link**, then **Delete → Delete**. Restart ShareFlow. | The first action keeps the entry. The second removes it after confirmation, including after restart. |
| Accessibility | Increase font size, turn on dark mode, and try one save with TalkBack if available. | Labels and actions remain readable and the editor scrolls to its save button. |
| Upgrade | Save a link in version 0.1.0, then install the update over it with the same signing key. | The old link and note are present, with the link unfiled and no reminder set. |
| Folders and search | Create **College Projects**, assign an existing link to it, and search for **college** and then part of the link title. Open the folder and search inside it. | Folder and link matches appear on the main page. An open folder limits search to its own links. |
| Folder deletion | Rename the folder, then delete it. | The link stays in the library and can be assigned to a different folder. |
| Reminder | Set a reminder a few minutes ahead. Allow notifications and, if offered, precise reminders. Save and leave the app. Tap the notification when it arrives. | Android posts the notification and tapping it opens that link in ShareFlow. Its one-time reminder is cleared. |
| Cancel or reschedule | Change a future reminder to a later time, then remove it or delete the link before it is due. | The old alarm is canceled. |

The exact-alarm integration test runs on a test device with ShareFlow notifications and precise reminders enabled. The rest of the tests run without those permissions.

If your notes app does not provide a plain-text Share action, this PowerShell command can simulate one for repeatable checks. Run it with the app installed. Use the real browser flow above to verify that ShareFlow appears in the Sharesheet.

```powershell
& $adb shell am start -n dev.shareflow.app/.ShareActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT '"https://example.com/one https://example.org/two"'
```

## Take your own screenshots

Use Android Studio’s **Screen Capture** action for the device, or use ADB below. Capture the populated library and the review screen with sample data. Copy the files you want to publish to docs/screenshots/ and reference them from the README.

```powershell
& $adb shell screencap -p /sdcard/shareflow-library.png
& $adb pull /sdcard/shareflow-library.png .\shareflow-library.png
& $adb shell rm /sdcard/shareflow-library.png
```
