import Toybox.WatchUi;
import Toybox.Lang;
import Toybox.Communications;
import Toybox.System;
import Toybox.Attention;
import Toybox.Timer;

// Input mapping for the FR165. This is an InputDelegate (not a
// BehaviorDelegate) on purpose: a BehaviorDelegate turns every touch into
// onSelect(), which made any tap behave like "next" and hid the tap
// coordinates we need for the on-screen buttons.
//
//   UP                 -> "next"   (next slide)
//   DOWN               -> "prev"   (previous slide)
//   START              -> "first"  (jump to first slide)
//   BACK  short press  -> "last"   (jump to last slide)
//   BACK  held 700ms   -> exit this watch app (and send "exit")
//   swipe left/right   -> "next" / "prev"
//   tap                -> zone based, see hitTest (arrows, orange exit
//                         square = Esc, small first/last icons)
//
// The LIGHT button is reserved by the watch firmware (backlight) and is
// not delivered to apps, so it cannot be used here.
class SlideRemoteDelegate extends WatchUi.InputDelegate {

    private var _view as SlideRemoteView;
    private var _holdTimer as Timer.Timer?;

    function initialize(view as SlideRemoteView) {
        InputDelegate.initialize();
        _view = view;
    }

    function onKey(keyEvent as WatchUi.KeyEvent) as Boolean {
        var key = keyEvent.getKey();
        _view.setDebug("onKey " + key);

        if (key == WatchUi.KEY_UP) {
            sendCommand("next");
            return true;
        } else if (key == WatchUi.KEY_DOWN) {
            sendCommand("prev");
            return true;
        } else if (key == WatchUi.KEY_ENTER) {
            sendCommand("first");
            return true;
        } else if (key == WatchUi.KEY_ESC) {
            // Handled in onKeyPressed/onKeyReleased (short vs. held).
            // Returning true stops the system's default "BACK = leave app".
            return true;
        }
        return false;
    }

    // BACK: short press = last slide, held = exit. Connect IQ has no
    // long-press event, so we time it: pressing starts a 700ms timer,
    // releasing before it fires cancels it and counts as a short press.
    function onKeyPressed(keyEvent as WatchUi.KeyEvent) as Boolean {
        if (keyEvent.getKey() == WatchUi.KEY_ESC) {
            _holdTimer = new Timer.Timer();
            _holdTimer.start(method(:onBackHeld), 700, false);
            return true;
        }
        return false;
    }

    function onKeyReleased(keyEvent as WatchUi.KeyEvent) as Boolean {
        if (keyEvent.getKey() == WatchUi.KEY_ESC) {
            if (_holdTimer != null) {
                _holdTimer.stop();
                _holdTimer = null;
                _view.setDebug("BACK short");
                sendCommand("last");
            }
            return true;
        }
        return false;
    }

    function onBackHeld() as Void {
        _holdTimer = null;
        _view.setDebug("BACK held");
        sendCommand("exit");
        // Actually leave the watch app now.
        WatchUi.popView(WatchUi.SLIDE_IMMEDIATE);
    }

    function onSwipe(swipeEvent as WatchUi.SwipeEvent) as Boolean {
        _view.setDebug("onSwipe");
        var dir = swipeEvent.getDirection();
        if (dir == WatchUi.SWIPE_LEFT) {
            sendCommand("next");
            return true;
        } else if (dir == WatchUi.SWIPE_RIGHT) {
            sendCommand("prev");
            return true;
        }
        return false;
    }

    function onTap(tapEvent as WatchUi.ClickEvent) as Boolean {
        var coords = tapEvent.getCoordinates();
        _view.setDebug("onTap " + coords[0] + "," + coords[1]);
        var action = hitTest(coords[0], coords[1]);
        if (action != null) {
            sendCommand(action);
        }
        return true;
    }

    // Mirrors the layout drawn in SlideRemoteView.onUpdate: two big
    // arrows at mid-height, a small exit button below them, and two tiny
    // first/last buttons in the upper area (see SlideRemoteLayout).
    private function hitTest(x as Number, y as Number) as String? {
        var settings = System.getDeviceSettings();
        var w = settings.screenWidth;
        var h = settings.screenHeight;
        var midX = w / 2;
        var midY = h / 2;
        var cornerOffset = SlideRemoteLayout.cornerOffset(w, h);

        if (withinRadius(x, y, midX - cornerOffset, midY - cornerOffset, 18)) {
            return "first";
        }
        if (withinRadius(x, y, midX + cornerOffset, midY - cornerOffset, 18)) {
            return "last";
        }
        if (withinRadius(x, y, midX, h - 44, 16)) {
            return "exit";
        }
        if (withinRadius(x, y, w / 4, midY, 40)) {
            return "prev";
        }
        if (withinRadius(x, y, w - w / 4, midY, 40)) {
            return "next";
        }
        return null;
    }

    private function withinRadius(x as Number, y as Number, cx as Number, cy as Number, r as Number) as Boolean {
        var dx = x - cx;
        var dy = y - cy;
        return (dx * dx + dy * dy) <= (r * r);
    }

    private function sendCommand(action as String) as Void {
        // Flash the matching element right away and buzz once -- don't
        // wait on the transmit callback.
        _view.showFeedback(action);
        buzz();

        var payload = {
            "action" => action,
            "ts" => System.getTimer()
        };

        Communications.transmit(payload, null, new CommListener());
    }

    private function buzz() as Void {
        if (Attention has :vibrate) {
            var profile = [new Attention.VibeProfile(50, 60)];
            Attention.vibrate(profile);
        }
    }
}

// Transmit result is only used for debug logging; the UI feedback is
// already shown optimistically in sendCommand() above.
class CommListener extends Communications.ConnectionListener {
    function initialize() {
        ConnectionListener.initialize();
    }

    function onComplete() as Void {
    }

    function onError() as Void {
        System.println("SlideRemote: transmit error");
    }
}
