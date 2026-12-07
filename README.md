# UsbToolkit — Native Android Studio Project (Kotlin + Jetpack Compose)

- **Tool Name**: UsbToolkit
- **Developer**: Lefreid Khalil
- **Architecture**: 100% Native Kotlin + Jetpack Compose + Material 3 (No WebView / No PWA)
- **Core Reference**: Rufus 4.17 (GPLv3)

## Modules Included
- `RufusUsbEngine.kt`: Android `UsbManager` host enumeration, loop-safe single-shot permission handling, and SCSI Bulk-Only Transport (`INQUIRY`, `READ CAPACITY(10)`, `WRITE(10)`).
- `IsoParser.kt`: Parses ISO-9660 Primary Volume Descriptor, El Torito boot records, MBR `0x55AA`, and GPT `EFI PART` directly from SAF `Uri`.
- `ChecksumEngine.kt`: Streaming 4 MB `MessageDigest` calculation (`MD5`, `SHA-1`, `SHA-256`, `SHA-512`) with coroutine cancellation.
- `WueXmlBuilder.kt`: Generates Rufus-compatible `autounattend.xml` for Windows 11 OOBE customization.
- `UsbToolkitApp.kt`: Native Jetpack Compose 4-tab UI (`Home`, `Bootable`, `Devices`, `Settings`).

## Build APK
1. Open the `android` folder in **Android Studio** and click **Build > Build APK(s)**.
2. Or push the `android` folder contents to GitHub and run the **Build UsbToolkit Native APK** GitHub Actions workflow.
