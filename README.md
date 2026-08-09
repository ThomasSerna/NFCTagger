# NFC Tagger for Android and Wear OS

NFC Tagger lets you manage links and text on an Android phone, expose a chosen
item from that phone as a read-only NFC Forum Type 4 tag, and synchronize the
same catalog with a Wear OS watch for emission from either device.

## Project Structure

- `mobile`: Android app used to create, edit, delete, reorder, and temporarily
  emit items from the catalog.
- `wear`: Wear OS app that keeps a local copy, lets the user select an item,
  and shares it through HCE.
- `shared`: data contract, encoding, and validation used by both APKs.

`mobile` and `wear` use the same application ID (`com.app.nfctagger`). They
must also be signed with the same key so Google Play Services allows them to
communicate through the Wearable Data Layer. When both modules are built on
the same machine, the debug APKs automatically use the same debug key.

## Behavior

1. The mobile app starts with an empty catalog.
2. Each item has a display name, a type (`Link` or `Text`), and a value.
3. Saving writes the catalog to DataStore first and then publishes it as an
   urgent `DataItem` at `/nfc/catalog`.
4. If the devices are disconnected, Data Layer buffers the change and
   delivers it when they reconnect.
5. The watch validates and stores a local copy. The latest copy continues to
   work when the phone is unavailable.
6. Selecting `Emit` on the phone temporarily activates the NDEF AID while the
   dedicated emission screen remains visible. Stopping, leaving, or locking
   the phone ends the session.
7. Selecting an item on the watch temporarily activates the same NDEF AID and
   replaces the interface with a black screen during the NFC session.

Links are encoded as NDEF URI records and must include a scheme such as
`https://`, `tel:`, or `mailto:`. Plain text is encoded as an NDEF Text record.
Each message must fit within the 1,022 bytes available in the emulated tag,
and the complete catalog cannot exceed 100 KB.

## Build and Test

On Windows:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

Generated APKs:

```text
mobile/build/outputs/apk/debug/mobile-debug.apk
wear/build/outputs/apk/debug/wear-debug.apk
```

## Install with ADB

List connected devices first:

```powershell
adb devices
```

Install each APK on its intended device:

```powershell
adb -s PHONE_SERIAL install -r mobile\build\outputs\apk\debug\mobile-debug.apk
adb -s WATCH_SERIAL install -r wear\build\outputs\apk\debug\wear-debug.apk
```

For a Galaxy Watch using wireless debugging, pair or connect ADB using the IP
address and port shown on the watch before running the second command.

## Physical Test

1. Open NFC Tagger on the phone and create one link and one text item.
2. Select `Emit` for each phone item and verify from another NFC phone or reader
   that the emitted link and text match the catalog.
3. Stop emission, press Back, switch apps, and lock the phone; verify that each
   action makes the phone stop responding as the selected NDEF tag.
4. Open NFC Tagger on the watch and confirm that both items appear in the same
   order.
5. Select an item; the watch screen turns black.
6. Bring an NFC phone or reader close to the watch and verify the content.
7. Edit the same item on the phone and read it again. It must return the new
   value even though its ID did not change.
8. Temporarily disconnect the phone and confirm that the last synchronized
   catalog still works on the watch.
9. Delete the selected item. The watch must end the NFC session and return to
   the catalog or its empty state.

The NFC transaction requires physical hardware. A Wear OS emulator can test
the interface and Data Layer, but it cannot fully reproduce an NFC transaction
between devices.

## Sync Troubleshooting

- Confirm that the phone runs Android and that the watch is paired through the
  official Wear OS or Galaxy Wearable app.
- Confirm that both APKs use the same application ID and signing certificate.
- Keep Google Play Services updated on both devices.
- If the mobile app reports that synchronization is pending, the local change
  remains saved. Reopen the app or make another edit to retry.
- Open the watch app to force a query for the latest `DataItem`.

## NFC Technical Scope

Both apps emulate the ISO-DEP/NDEF portion of an NFC Forum Type 4 tag. They
cannot emulate the UID or behavior of Type 2 chips such as NTAG or MIFARE
Ultralight. NFC and HCE are optional on the phone so catalog management and
watch synchronization remain available on unsupported devices. Phone and
watch manufacturers can impose additional HCE restrictions.
