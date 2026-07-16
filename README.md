# NFC Tagger for Wear OS

A proof of concept that allows a Wear OS watch to emulate a read-only NFC Forum
Type 4 tag containing a URL selected in the app.

## Behavior

- The NDEF AID is registered only while the main screen is open.
- NFC Tagger is set as the preferred HCE service during that time to prevent
  Wear OS from displaying the app picker.
- When the app is closed, a proprietary inactive AID is restored. Normal NDEF
  readers will not select this AID.
- The screen remains on during the test.
- The selected link is stored in preferences, and the service reads it before
  responding to an NFC transaction.
- NFC is activated after the user selects a link. The selection interface is
  then replaced by a completely black screen while the HCE session remains
  active.

Android recommends calling `setPreferredService()` in `onResume()` and removing
the preference in `onPause()`. This project also changes the AID dynamically so
that NFC Tagger does not compete for the NDEF AID while the app is closed.

## Adding More Links

Edit:

`app/src/main/java/com/app/nfctagger/NfcLinkCatalog.kt`

Add entries to `NfcLinkCatalog.options`:

```kotlin
val options = listOf(
    NfcLink(
        id = "youtube",
        name = "YouTube",
        url = "https://www.youtube.com/"
    ),
    NfcLink(
        id = "my_website",
        name = "My website",
        url = "https://example.com/"
    )
)
```

The interface automatically creates one button for each entry. The user opens
the app, selects an option, and that link is sent to the phone through NDEF.

## Building

On Windows:

```powershell
.\gradlew.bat clean testDebugUnitTest assembleDebug lintDebug
```

The debug APK is generated at:

`app/build/outputs/apk/debug/app-debug.apk`

## Installing on a Galaxy Watch

Enable developer options and wireless debugging on the watch. Then connect
through ADB and run:

```powershell
adb connect WATCH_IP_ADDRESS:PORT
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Physical Test

1. Enable NFC on both the watch and the reader phone.
2. Open NFC Tagger on the watch.
3. Select YouTube. The watch screen will turn completely black while NFC
   sharing remains active.
4. Unlock the phone.
5. Bring the phone's NFC area close to the watch screen or case.
6. The phone should open the YouTube link without the watch asking which HCE
   service it should use.

This test requires real hardware. The Wear OS emulator cannot reproduce an NFC
transaction between devices.

## Technical Scope

The app emulates an NDEF Type 4 tag through HCE. It cannot emulate the UID or
behavior of Type 2 chips such as NTAG or MIFARE Ultralight. The operating system
or device manufacturer may also apply additional card-emulation restrictions.
