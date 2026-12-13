# Haier TV Remote (Android phone app)

A phone remote for Haier TVs, written in Kotlin and Jetpack Compose (Material 3). It controls the TV in three ways:

| Mode | Works with | How |
|---|---|---|
| **IR** (default when available) | Any Haier TV | The phone's IR blaster (`ConsumerIrManager`), NEC at 38 kHz |
| **Wi-Fi** | Haier Android TV / Google TV | Android TV Remote protocol v2 (TLS ports 6467 for pairing, 6466 for commands) |
| **ADB** | Older Haier Android smart TVs with developer mode on | ADB over the network, port 5555 |

## Install
Copy `HaierTVRemote.apk` to the **phone** (this app runs on the phone, not on the TV) and open it. Allow "Install unknown apps" when Android asks.

## Using it
* **IR:** Home → *Set up IR remote*. Point the phone at the TV and tap Power. Tap *TV responded* or *Didn't respond* to step through the code sets, then confirm with Volume +.
* **Wi-Fi:** Home → *Add TV* → *Wi-Fi scan*. Pick your TV, or type its IP address. Then type the 6-character code the TV shows.
* **ADB:** On the TV, enable Developer options → ADB/network debugging. Then Home → *Add TV* → *ADB*, type the IP, and accept the prompt on the TV.
* **Custom codes:** Settings → Custom codes. Paste `NEC 0x04 0x08`, `NECext 0x1010 0xD02F`, raw microseconds, or Pronto hex for any button.

## Epson projector remote

The app also controls Epson projectors that use the remote shown on the back label as
"REMOTE CONTROLLER 219863500" (EB-5xx/6xx/7xx and most EB-X/W/U models). Tap **Add device → Epson projector**.

- **IR mode:** works on phones with an IR blaster. It uses the Epson NECext codes (address 0x5583),
  taken from real-remote captures in Flipper-IRDB. Every key on the physical remote is included.
- **LAN mode (no pointing, no IR needed):** the projector must be on the same network as the phone (LAN cable or
  wireless LAN). The app speaks ESC/VP.net on TCP 3629: Power, sources (HDMI, Computer, USB, LAN, Source Search),
  Menu, Esc, arrows, Enter, Volume, A/V Mute and Freeze. Other keys fall back to IR if the phone has a blaster.
  "Find projector on Wi-Fi" scans the local /24 for port 3629, or you can type the IP address
  (Menu → Network → Network Settings on the projector). If a projector password is set, enter it.
  To switch the projector on over the network, set **Standby Mode → Communication On**.

## Project layout
```
app/src/main/assets/irCodes/haier.json   4 Haier IR code sets (from Flipper-IRDB)
app/src/main/java/com/remote/haiertv/
  core/   RemoteKey (all buttons + Android keycodes), RemoteController (routes IR/Wi-Fi/ADB), Haptics
  ir/     NecEncoder (NEC frames + repeat frames), IrCode/IrCodeParser (NEC/raw/Pronto), IrTransmitter, IrCodeRepository
  wifi/   PairingClient (pairing protocol), AndroidTvRemoteClient (commands, ping, auto-reconnect),
          CertManager (Android Keystore cert), Proto (protobuf wire format), TvDiscovery (NsdManager), AdbClient
  data/   Room (saved TVs), DataStore (settings, custom codes)
  ui/     Compose screens: Home, Remote, Touchpad, Apps, Settings, IR wizard, Custom codes, Wi-Fi setup
```
Architecture: MVVM + Hilt, Coroutines/Flow, Room, DataStore.

## Build
```
gradlew assembleRelease     # app/build/outputs/apk/release/app-release.apk
```
JDK 17 and Android SDK 36 are required. The release APK is signed with the debug key so it installs directly. Sign it with your own keystore before publishing.

## Notes
* IR codes come from Flipper-IRDB (`TVs/Haier`, `_Converted_/IR_Plus/H/HAIER`). IRDB (probonopd) has no Haier folder.
  The D-pad keys in those files are unnamed, so they are mapped by their position around OK. Set 4's arrow and colour codes were wrong in the source and are replaced with the standard NEC address-0x04 codes.
* `gradlew testDebugUnitTest` checks the IR buttons against raw captures from the real remotes (`IrCodesTest`).
* Newer Haier Google TV remotes (the type with YouTube/Netflix keys) may use codes that are not in the database. For those TVs, use Wi-Fi mode, or add the codes in Custom codes.
* Protobuf messages are encoded by hand (`Proto.kt`) instead of protobuf-lite codegen. The client certificate is made by the Android Keystore (no BouncyCastle needed).
* "Haier" is a trademark of Haier Group. If you publish this app, use a name like "Remote for Haier TV" and do not use Haier's logo.
