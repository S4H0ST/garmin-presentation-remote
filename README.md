# Garmin Presentation Remote

**Turn a Garmin watch into a wireless presentation clicker.**
Press a button on your wrist and the slide changes on your PC: PowerPoint, Google Slides, Canva, PDF viewers and anything else that reacts to the arrow keys.

![Watch controls](docs/images/controls.png)

---

## Contents

- [Status](#status)
- [How it works](#how-it-works)
- [Controls](#controls)
- [Compatibility](#compatibility)
- [Target device](#target-device)
- [Requirements](#requirements)
- [Setup](#setup)
- [Message protocol](#message-protocol)
- [Troubleshooting](#troubleshooting)
- [Limitations](#limitations)
- [Project layout](#project-layout)

## Status

This project is a work in progress.

| Component | State |
|---|---|
| PC relay | **Verified** against a real PowerPoint slide show: all five commands moved the slides as expected |
| Watch app | **Verified** in the Connect IQ simulator and on a real Forerunner 165 |
| Android companion | Written, **not yet verified** on a phone |
| Full chain (watch, phone, PC) | **Not yet verified** end to end |

## How it works

A Connect IQ watch app cannot talk to a PC directly, and it cannot scan or enumerate other Bluetooth devices. The only supported channel is the message link to the phone it is paired with, through Garmin Connect Mobile. The phone therefore sits in the middle: the Android companion receives the watch messages with Garmin's Mobile SDK and forwards them to the PC over plain HTTP on your local network.

```mermaid
flowchart LR
    W["<b>Garmin watch</b><br/>Monkey C app<br/>(Connect IQ)"]
    P["<b>Android phone</b><br/>Companion app<br/>(Kotlin)"]
    R["<b>Windows PC</b><br/>Relay<br/>(Python, Flask)"]
    S["<b>Presentation</b><br/>PowerPoint, Slides,<br/>Canva, ..."]

    W -- "Connect IQ message<br/>Bluetooth via Garmin Connect" --> P
    P -- "HTTP POST /command<br/>Wi-Fi" --> R
    R -- "Key press<br/>Right, Left, Home, End, Esc" --> S
```

| Part | Folder | Technology |
|---|---|---|
| Watch app | [`watch-app/`](watch-app) | Monkey C, Connect IQ SDK 8.4.0 |
| Phone companion | [`phone-companion/`](phone-companion) | Kotlin, Garmin Connect IQ Mobile SDK 2.4.0 |
| PC relay | [`pc-relay/`](pc-relay) | Python, Flask, pyautogui |

## Controls

| Input | Action | Key sent to the PC |
|---|---|---|
| **UP** button | Previous slide | `Left` |
| **DOWN** button | Next slide | `Right` |
| **START / STOP** button | First slide | `Home` |
| **BACK** button, short press | Last slide | `End` |
| **BACK** button, hold about 0.7 s | Exit the watch app (also sends `exit`) | `Esc` |
| Tap the red / green arrow | Previous / next slide | `Left` / `Right` |
| Tap the orange square | Leave the slide show | `Esc` |
| Tap the small top icons | First / last slide | `Home` / `End` |
| Swipe left / right | Next / previous slide | `Right` / `Left` |

Every press vibrates the watch briefly and flashes the pressed element white.

> [!NOTE]
> The **LIGHT** button is reserved by the watch firmware and is never delivered to apps, so it cannot be used.

## Compatibility

The relay does not talk to any presentation program. It presses keys in whichever window has keyboard focus, so any program that reacts to those keys will work.

| Program | Next / previous | First / last | Exit | Tested |
|---|---|---|---|---|
| Microsoft PowerPoint (Slide Show) | Yes | Yes | Yes | **Yes** |
| Google Slides, Canva, Keynote for web | Expected | Varies | Expected | No |
| PDF viewers, LibreOffice Impress | Expected | Varies | Expected | No |

> [!TIP]
> Click the slide show window before you start, so it has keyboard focus.

## Target device

Values read from the Forerunner 165 device definition that ships with the Connect IQ SDK.

| Property | Value |
|---|---|
| Connect IQ device id | `fr165` |
| Display | Round, **390 x 390 px**, AMOLED, 16 bits per pixel, touchscreen |
| Physical buttons | 5: LIGHT, UP, DOWN, START / STOP, BACK |
| Connect IQ API level | 5.2 |
| Watch-app memory limit | 768 KB (786,432 bytes) |
| Launcher icon size | 54 x 54 px |
| SDK used here | Connect IQ SDK 8.4.0 |

The interface is drawn entirely with vector primitives on a pure black background, so the unlit OLED pixels are really off. The Forerunner 165 Music (`fr165m`) is untested; to target it, install its device in the SDK Manager and add `<iq:product id="fr165m"/>` to the manifest.

## Requirements

| What | Details |
|---|---|
| Watch | Garmin Forerunner 165, paired with the phone |
| Phone | **Android** 8.0 or newer with **Garmin Connect** installed |
| PC | Windows, on the **same Wi-Fi network** as the phone (guest and campus networks often block device-to-device traffic) |
| To build | Connect IQ SDK and SDK Manager, JDK 17 or newer, Android Studio, Python 3 |

## Setup

### 1. Watch app

1. Install the [Connect IQ SDK Manager](https://developer.garmin.com/connect-iq/sdk/), download an SDK (this project was built with 8.4.0) and, under **Devices**, download **Forerunner 165** (listed under API level 5.2).
2. Create a developer signing key once and keep it **outside** the repository:

   ```powershell
   openssl genrsa -out key.pem 4096
   openssl pkcs8 -topk8 -inform PEM -outform DER -in key.pem -out developer_key.der -nocrypt
   ```

3. Build, adjusting the paths:

   ```powershell
   monkeyc -f watch-app/monkey.jungle -o watch-app/bin/SlideRemote.prg -y path/to/developer_key.der -d fr165 -w
   ```

   Or open `watch-app/` in VS Code with the *Monkey C* extension and use **Build Current Project** or **Run** to try it in the simulator first.

4. Install it on the watch: connect the watch over USB and copy `SlideRemote.prg` into `GARMIN\Apps` (the watch shows up in File Explorer as *Forerunner 165*). Disconnect it and open **SlideRemote** from the app list.

> [!IMPORTANT]
> The app id in [`watch-app/manifest.xml`](watch-app/manifest.xml) (32 hex characters) must match `WATCH_APP_ID` in [`MainActivity.kt`](phone-companion/app/src/main/java/com/example/slideremote/MainActivity.kt). If you fork this, generate your own with `openssl rand -hex 16`.

### 2. Android companion

1. Open [`phone-companion/`](phone-companion) in Android Studio and let Gradle sync. The Garmin SDK comes from Maven Central.
2. On the phone, enable **Developer options, USB debugging**, connect it and press **Run**.

More detail in [`phone-companion/README.md`](phone-companion/README.md).

### 3. PC relay

```powershell
pip install -r pc-relay/requirements.txt
python pc-relay/relay.py
```

Allow the Windows firewall prompt for **private networks**, and find the PC's Wi-Fi IPv4 address with `ipconfig`.

### 4. Use it

1. Start your presentation and make sure its window has keyboard focus.
2. Open the phone app, type the PC's IP address, tap **Save IP** and leave the app open (the screen stays on).
3. Open **SlideRemote** on the watch and use the controls above.

The phone app has **Previous** and **Next** test buttons, so you can check the phone to PC leg without the watch.

## Message protocol

The watch sends a Connect IQ dictionary `{"action" => "<name>", "ts" => <ms>}`. The phone app forwards it as `POST http://<pc-ip>:8765/command` with the body `{"action": "<name>"}`.

| `action` | Key |
|---|---|
| `next` | `Right` |
| `prev` | `Left` |
| `first` | `Home` |
| `last` | `End` |
| `exit` | `Esc` |

## Troubleshooting

<details>
<summary>The watch does not show up in File Explorer, only "Garmin USB GPS" in Device Manager</summary>

Uninstall that device (tick *delete the driver software* if offered), then unplug and replug the watch.
</details>

<details>
<summary><code>monkeyc</code> complains about an invalid permission or device id</summary>

Check the SDK version and that the *Forerunner 165* device is downloaded in the SDK Manager.
</details>

<details>
<summary>The keys go to the wrong window</summary>

Click the slide show window so it has focus before using the remote.
</details>

<details>
<summary>The phone cannot reach the PC</summary>

Check the IP address, that both devices are on the same network, and that the firewall allows Python on private networks.
</details>

<details>
<summary>A small grey line of text shows on the watch</summary>

It is a diagnostics overlay showing the last input event. Set `SHOW_DEBUG = false` in [`SlideRemoteView.mc`](watch-app/source/SlideRemoteView.mc) to hide it.
</details>

## Limitations

- The relay has **no authentication**: anyone on the same network can send key presses to the PC. Use it only on a trusted private network.
- The phone app must stay open in the foreground while presenting.
- Connect IQ apps cannot scan for or talk to arbitrary Bluetooth devices, so the watch cannot act as a direct Bluetooth clicker.
- Tested on Windows with PowerPoint only.

## Project layout

```text
watch-app/        Monkey C watch app (manifest, source, resources)
phone-companion/  Android Studio project (Kotlin)
pc-relay/         Python relay (Flask + pyautogui)
docs/images/      README images
```

## Disclaimer

This is an independent hobby project, not affiliated with or endorsed by Garmin. Garmin, Forerunner and Connect IQ are trademarks of Garmin Ltd. or its subsidiaries. The README image uses a screenshot of the app running in Garmin's Connect IQ simulator.
