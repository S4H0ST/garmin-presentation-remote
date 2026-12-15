# Garmin Presentation Remote

**Use your Garmin watch as a wireless presentation clicker.**
Press a button on your wrist and the slide changes on your PC. It works with PowerPoint, Google Slides, Canva, PDF viewers and anything else that reacts to the arrow keys.

![Watch controls](docs/images/controls.png)

> **Work in progress.** The PC relay and the watch app are tested. The Android app and the full chain (watch, phone, PC) are written but not tested yet.

## How it works

The watch cannot talk to a PC directly, so the phone sits in the middle.

```mermaid
flowchart LR
    W["Garmin watch"] -- "Bluetooth" --> P["Android phone"]
    P -- "Wi-Fi" --> R["PC relay"]
    R -- "Key press" --> S["Your presentation"]
```

| Part | Folder | Built with |
|---|---|---|
| Watch app | `watch-app/` | Monkey C (Connect IQ) |
| Phone app | `phone-companion/` | Kotlin |
| PC relay | `pc-relay/` | Python (Flask, pyautogui) |

## Controls

| Input | Action |
|---|---|
| **UP** button | Previous slide |
| **DOWN** button | Next slide |
| **START** button | First slide |
| **BACK** button, short press | Last slide |
| **BACK** button, hold 0.7 s | Exit the watch app |
| Tap red / green arrow | Previous / next slide |
| Tap orange square | Exit the slide show (`Esc`) |
| Swipe left / right | Next / previous slide |

The **LIGHT** button is reserved by the watch and cannot be used by apps.

## Compatibility

The relay presses keys (`Left`, `Right`, `Home`, `End`, `Esc`) in whichever window has focus, so click your presentation window first.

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

**You need:** a Garmin Forerunner 165, an Android phone with Garmin Connect, and a Windows PC on the same Wi-Fi as the phone.

**1. Watch app.** Install the [Connect IQ SDK](https://developer.garmin.com/connect-iq/sdk/) and the Forerunner 165 device, then build and copy the result to the watch's `GARMIN\Apps` folder over USB:

```powershell
monkeyc -f watch-app/monkey.jungle -o SlideRemote.prg -y developer_key.der -d fr165
```

**2. Phone app.** Open `phone-companion/` in Android Studio and run it on your phone.

**3. PC relay.**

```powershell
pip install -r pc-relay/requirements.txt
python pc-relay/relay.py
```

**4. Connect.** Open the phone app, type your PC's IP address (find it with `ipconfig`), tap **Save IP**, then open **SlideRemote** on the watch.

The watch app id in `watch-app/manifest.xml` must match `WATCH_APP_ID` in the phone app's `MainActivity.kt`.

## Limitations

- The relay has **no password**: use it only on a network you trust.
- Keep the phone app open while presenting.
- The watch cannot act as a plain Bluetooth clicker, because Connect IQ apps cannot scan or connect to other Bluetooth devices.

## Disclaimer

Independent hobby project, not affiliated with Garmin. Garmin, Forerunner and Connect IQ are trademarks of Garmin Ltd.
