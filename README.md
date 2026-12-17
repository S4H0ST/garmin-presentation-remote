<p align="center">
  <img src="docs/images/logo.png" alt="Garmin Presentation Remote logo" width="120">
</p>

# Garmin Presentation Remote

**Use your Garmin watch as a wireless presentation clicker.**
Press a button on your wrist and the slide changes on your PC. It works with PowerPoint, Google Slides, Canva, PDF viewers and anything else that reacts to the arrow keys.

![Watch controls](docs/images/controls.png)

## How it works

The watch cannot talk to a PC directly, so the phone sits in the middle.

![Architecture](docs/images/architecture.svg)

| Part | Folder | Built with |
|---|---|---|
| Watch app | `watch-app/` | Monkey C (Connect IQ) |
| Phone app | `phone-companion/` | Kotlin |
| PC relay | `pc-relay/` | Python (Flask, pyautogui) |

The whole chain (watch, phone, PC) has been tested end to end with PowerPoint on a Forerunner 165 and an Android phone.

## Controls

| Input | Action |
|---|---|
| **UP** button | Next slide |
| **DOWN** button | Previous slide |
| **START** button | PC volume up |
| **BACK** button, short press | PC volume down |
| **BACK** button, hold 0.7 s | Exit the watch app |
| Tap red / green arrow | Previous / next slide |
| Tap **−** / **+** icons (top of the screen) | PC volume down / up |
| Tap orange square | Exit the slide show (`Esc`) |
| Swipe left / right | Next / previous slide |

Each volume press changes the PC volume by about 10 %. The relay also understands `first` and `last` (jump to the first or last slide) if you want to map them to other buttons.

The **LIGHT** button is reserved by the watch and cannot be used by apps.

Want the buttons the other way round? Swap the two commands in `onKey()` in [`SlideRemoteDelegate.mc`](watch-app/source/SlideRemoteDelegate.mc).

## Compatibility

The relay presses keys (`Left`, `Right`, `Esc` and the Windows volume keys) in whichever window has focus, so click your presentation window first.

| Program | Status |
|---|---|
| PowerPoint | Tested |
| Google Slides, Canva, PDF viewers | Should work, not tested |

## Watch specifications (Forerunner 165)

| | |
|---|---|
| Display | Round, 390 x 390 px, AMOLED, touchscreen |
| Buttons | 5 (LIGHT, UP, DOWN, START / STOP, BACK) |
| Connect IQ | API level 5.2, device id `fr165` |
| App memory | 768 KB |

The screen is drawn on pure black, so unused OLED pixels stay off.

## Setup

**You need:** a Garmin Forerunner 165, an Android phone (8.0 or newer) with Garmin Connect, and a Windows PC on the same Wi-Fi as the phone.

**1. Watch app.** Install the [Connect IQ SDK](https://developer.garmin.com/connect-iq/sdk/) and the Forerunner 165 device, then build and copy the result to the watch's `GARMIN\Apps` folder over USB:

```powershell
monkeyc -f watch-app/monkey.jungle -o SlideRemote.prg -y developer_key.der -d fr165
```

`developer_key.der` is your own Connect IQ developer key. Keep it outside the repository.

**2. Phone app.** Open `phone-companion/` in Android Studio and run it on your phone. The labels in the app are in Spanish for now.

**3. PC relay.**

```powershell
pip install -r pc-relay/requirements.txt
python pc-relay/relay.py
```

**4. Connect.** Open the phone app, type your PC's IP address (find it with `ipconfig`), tap **Guardar IP** (save), then open **SlideRemote** on the watch. Use the app's *Anterior / Siguiente* buttons to test the phone-to-PC link without the watch.

The watch app id in `watch-app/manifest.xml` must match `WATCH_APP_ID` in the phone app's `MainActivity.kt`.

## Troubleshooting

| Problem | What to check |
|---|---|
| Phone says it cannot reach the PC (`SocketTimeoutException`) | Phone and PC must be on the same Wi-Fi. Allow Python through the Windows firewall for **private networks**. Some routers block devices from talking to each other ("AP isolation"); turn it off or use your phone's hotspot. |
| Phone app cannot find the watch | The watch must be paired in Garmin Connect, with Bluetooth on. Tap **Buscar el reloj de nuevo**. |
| Watch buttons do nothing | Keep the phone app open in the foreground, and make sure the relay is running. |
| The slide does not change | Click your presentation window so it has focus before pressing a button. |
| IP address changed | The router can hand out a new IP. Check it again with `ipconfig` and save it in the phone app. |
| Samsung phone: USB debugging is greyed out | Turn off **Auto Blocker** (Settings, Security and privacy) while you install the app. |

## Limitations

- The relay has **no password**: use it only on a network you trust.
- Keep the phone app open while presenting.
- The watch cannot act as a plain Bluetooth clicker, because Connect IQ apps cannot scan or connect to other Bluetooth devices.
