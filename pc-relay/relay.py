"""
SlideRemote relay.

Receives `POST /command {"action": "next" | "prev" | "first" | "last" | "exit"}`
from the Android companion app and simulates the matching key press, so a
PowerPoint presentation that is running in Slide Show mode (and has keyboard
focus) is controlled from the watch.

Mapping:
    next  -> Right arrow   (next slide)
    prev  -> Left arrow    (previous slide)
    first -> Home          (first slide)
    last  -> End           (last slide)
    exit  -> Esc           (leave Slide Show mode)

Requirements:
    pip install flask pyautogui

Run:
    python relay.py
    (listens on 0.0.0.0:8765; type this PC's LAN IP into the phone app)

Security: there is NO authentication. Anyone on the same network can send
key presses to this PC. Use it only on a trusted home/private network and
never expose the port to the internet.
"""

from flask import Flask, request, jsonify
import pyautogui

app = Flask(__name__)

# Do not abort when the mouse touches a screen corner; we never move the mouse.
pyautogui.FAILSAFE = False

KEY_MAP = {
    "next": "right",
    "prev": "left",
    "first": "home",
    "last": "end",
    "exit": "esc",
}


@app.route("/command", methods=["POST"])
def command():
    data = request.get_json(silent=True) or {}
    action = data.get("action")

    key = KEY_MAP.get(action)
    if key is None:
        return jsonify({"ok": False, "error": f"unknown action: {action}"}), 400

    pyautogui.press(key)
    return jsonify({"ok": True, "action": action, "key": key})


@app.route("/", methods=["GET"])
def health():
    return jsonify({"status": "relay running", "endpoints": ["POST /command"]})


if __name__ == "__main__":
    print("SlideRemote relay listening on http://0.0.0.0:8765")
    print("Enter this PC's LAN IP address in the phone app (see phone-companion/README.md)")
    app.run(host="0.0.0.0", port=8765)
