# Forerunner 165 PowerPoint Remote

Use a **Garmin Forerunner 165** as a wireless slide clicker. A small Connect IQ watch app sends *next / previous / first / last / exit* commands to your phone, the phone forwards them over Wi-Fi to your Windows PC, and a tiny Python relay presses the matching keys in a running PowerPoint slide show.

![Watch controls](docs/images/controls.png)

> **Status: work in progress.**
> - ✅ PC relay: tested against a real PowerPoint slide show (all five commands moved the slides as expected).
> - ✅ Watch app: builds with Connect IQ SDK 8.4.0 and runs in the simulator and on a real Forerunner 165.
> - ⏳ Android companion and the full chain (watch → phone → PC): written, **not yet verified end to end**.

## How it works

![Architecture](docs/images/architecture.svg)

A Connect IQ watch app cannot talk to a PC directly, and it cannot scan or enumerate other Bluetooth devices. The only supported channel is the message link to the phone it is paired with (through Garmin Connect Mobile). That is why the phone sits in the middle: the Android companion app receives the watch messages with Garmin's Mobile SDK and forwards them to the PC over plain HTTP on your local network.

| Part | Folder | Tech |
|---|---|---|
| Watch app | [`watch-app/`](watch-app) | Monkey C, Connect IQ SDK 8.4.0 |
| Phone companion | [`phone-companion/`](phone-companion) | Kotlin, Garmin Connect IQ Mobile SDK 2.4.0 |
| PC relay | [`pc-relay/`](pc-relay) | Python, Flask, pyautogui |

## Controls

| Input | Action | Key sent to PowerPoint |
|---|---|---|
| **UP** button | Previous slide | Left arrow |
| **DOWN** button | Next slide | Right arrow |
| **START / STOP** button | First slide | Home |
| **BACK** button, short press | Last slide | End |
| **BACK** button, hold ~0.7 s | Exit the watch app (also sends `exit`) | Esc |
| Tap red / green arrow | Previous / next slide | Left / Right |
| Tap orange square | Leave the slide show | Esc |
| Tap small top icons | First / last slide | Home / End |
| Swipe left / right | Next / previous slide | Right / Left |

Every press vibrates the watch briefly and flashes the pressed element white. The **LIGHT** button is reserved by the watch firmware and is not delivered to apps, so it cannot be used.

## Target device

Values read from the Forerunner 165 device definition that ships with the Connect IQ SDK.

| Property | Value |
|---|---|
| Connect IQ device id | `fr165` |
| Display | Round, **390 × 390 px**, AMOLED, 16 bits per pixel, touchscreen |
| Physical buttons | 5: LIGHT, UP, DOWN, START / STOP, BACK |
| Connect IQ API level | 5.2 |
| Watch-app memory limit | 768 KB (786,432 bytes) |
| Launcher icon size | 54 × 54 px |
| SDK used here | Connect IQ SDK 8.4.0 |

The UI is drawn entirely with vector primitives on a pure black background, so the unlit OLED pixels are really off. The Forerunner 165 Music (`fr165m`) is untested; to target it, install its device in the SDK Manager and add `<iq:product id="fr165m"/>` to the manifest.

## Requirements

- Garmin Forerunner 165, paired with an **Android** phone (8.0+) that has **Garmin Connect** installed.
- A Windows PC on the **same Wi-Fi network** as the phone (the network must allow device-to-device traffic; guest and campus networks often do not).
- To build: Garmin Connect IQ SDK + SDK Manager, a JDK (17+), Android Studio, Python 3.

## Setup

### 1. Watch app

1. Install the [Connect IQ SDK Manager](https://developer.garmin.com/connect-iq/sdk/), download an SDK (this project was built with 8.4.0), and under *Devices* download **Forerunner 165** (it is listed under API level 5.2).
2. Create a developer signing key once (the VS Code *Monkey C* extension can do it, or use OpenSSL) and keep it **outside** the repository:

   ```powershell
   openssl genrsa -out key.pem 4096
   openssl pkcs8 -topk8 -inform PEM -outform DER -in key.pem -out developer_key.der -nocrypt
   ```

3. Build (adjust the SDK path):

   ```powershell
   monkeyc -f watch-app/monkey.jungle -o watch-app/bin/SlideRemote.prg -y path/to/developer_key.der -d fr165 -w
   ```

   Or open `watch-app/` in VS Code with the *Monkey C* extension and use *Build Current Project* / *Run* to try it in the simulator first.

4. Install it on the watch: connect the watch over USB, and copy `SlideRemote.prg` into `GARMIN\Apps` (the watch shows up in File Explorer as *Forerunner 165*). Disconnect it and open **SlideRemote** from the watch's app list.

The watch app id in [`watch-app/manifest.xml`](watch-app/manifest.xml) (32 hex characters) must match `WATCH_APP_ID` in [`MainActivity.kt`](phone-companion/app/src/main/java/com/example/slideremote/MainActivity.kt). Generate your own with `openssl rand -hex 16` if you fork this.

### 2. Android companion

1. Open [`phone-companion/`](phone-companion) in Android Studio and let Gradle sync (the Garmin SDK comes from Maven Central).
2. On the phone enable *Developer options → USB debugging*, connect it and press **Run**.

Details in [`phone-companion/README.md`](phone-companion/README.md).

### 3. PC relay

```powershell
pip install -r pc-relay/requirements.txt
python pc-relay/relay.py
```

Allow the Windows firewall prompt for **private networks**. Find the PC's Wi-Fi IPv4 address with `ipconfig`.

### 4. Use it

1. Start your presentation (`F5`) and make sure the slide show window has keyboard focus: the relay sends key presses to whatever window is focused.
2. Open the phone app, type the PC's IP address, tap **Save IP**, and leave the app open (the screen stays on).
3. Open **SlideRemote** on the watch and use the controls above.

The phone app has *Previous / Next* test buttons, so you can check the phone → PC leg without the watch.

## Message protocol

The watch sends a Connect IQ dictionary `{"action" => "<name>", "ts" => <ms>}`. The phone app forwards `POST http://<pc-ip>:8765/command` with body `{"action": "<name>"}`.

| `action` | Key |
|---|---|
| `next` | Right |
| `prev` | Left |
| `first` | Home |
| `last` | End |
| `exit` | Esc |

## Troubleshooting

- **The watch does not show up in File Explorer, only "Garmin USB GPS" in Device Manager.** Uninstall that device (tick *delete the driver software* if offered), unplug and replug the watch.
- **`monkeyc` complains about an invalid permission or device id.** Check the SDK version and that the *Forerunner 165* device is downloaded in the SDK Manager.
- **Keys go to the wrong window.** Click the slide show window so it has focus before using the remote.
- **The phone cannot reach the PC.** Check the IP, that both are on the same network, and that the firewall allows Python on private networks.
- **A small grey line of text shows on the watch.** It is a diagnostics overlay showing the last input event; set `SHOW_DEBUG = false` in [`SlideRemoteView.mc`](watch-app/source/SlideRemoteView.mc) to hide it.

## Limitations

- The relay has **no authentication**: anyone on the same network can send key presses to the PC. Use it only on a trusted private network.
- The phone app must stay open in the foreground while presenting.
- Connect IQ apps cannot scan for or talk to arbitrary Bluetooth devices, so the watch cannot act as a direct Bluetooth clicker.
- Tested on Windows with PowerPoint only.

## Project layout

```
watch-app/        Monkey C watch app (manifest, source, resources)
phone-companion/  Android Studio project (Kotlin)
pc-relay/         Python relay (Flask + pyautogui)
docs/images/      README images
```

## Disclaimer

This is an independent hobby project, not affiliated with or endorsed by Garmin. Garmin, Forerunner and Connect IQ are trademarks of Garmin Ltd. or its subsidiaries. The README image uses a screenshot of the app running in Garmin's Connect IQ simulator.
