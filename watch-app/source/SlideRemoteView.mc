import Toybox.Graphics;
import Toybox.Lang;
import Toybox.WatchUi;
import Toybox.Communications;
import Toybox.Timer;

// Full-screen status view for the OLED panel: true COLOR_BLACK background
// (pixels physically off), everything else drawn as vectors (no PNG
// assets). Layout (kept in sync with SlideRemoteDelegate's tap zones):
//
//   [first]                                   [last]
//              <red tri> | <green tri>
//                    [orange exit]
//
// The separator line is short and capped with tiny circles so it reads
// as "rounded" instead of a hard-edged bar. On a press the pressed
// element's own fill flashes white for ~180ms (the "image changes"
// feedback) in addition to the vibration fired from the delegate.
class SlideRemoteView extends WatchUi.View {

    private const PREV_COLOR = Graphics.COLOR_RED;
    private const NEXT_COLOR = Graphics.COLOR_GREEN;
    private const EXIT_COLOR = Graphics.COLOR_ORANGE;
    private const FIRST_LAST_COLOR = 0x777777; // dim gray, deliberately subtle
    private const LINE_COLOR = Graphics.COLOR_WHITE;
    private const FLASH_COLOR = Graphics.COLOR_WHITE;

    private var _lastAction as String = "";
    // Set to false to hide the small grey diagnostics line (it shows which
    // input handler fired, e.g. "onKey 13" or "onTap 200,150").
    private const SHOW_DEBUG = false;

    private var _debug as String = "";

    // Diagnostics: which input event the watch just received.
    function setDebug(text as String) as Void {
        _debug = text;
        WatchUi.requestUpdate();
    }
    private var _clearTimer as Timer.Timer?;

    function initialize() {
        View.initialize();
    }

    function onLayout(dc as Graphics.Dc) as Void {
    }

    function onShow() as Void {
    }

    function onUpdate(dc as Graphics.Dc) as Void {
        dc.setColor(Graphics.COLOR_BLACK, Graphics.COLOR_BLACK);
        dc.clear(); // pure black -- pixels physically off on OLED

        var w = dc.getWidth();
        var h = dc.getHeight();
        var midX = w / 2;
        var midY = h / 2;

        drawSeparatorLine(dc, midX, midY);

        drawPrevArrow(dc, w / 4, midY, colorFor("prev", PREV_COLOR));
        drawNextArrow(dc, w - w / 4, midY, colorFor("next", NEXT_COLOR));

        // Optional diagnostics line showing the last input event received.
        if (SHOW_DEBUG) {
            dc.setColor(0xAAAAAA, Graphics.COLOR_TRANSPARENT);
            dc.drawText(midX, midY + 75, Graphics.FONT_XTINY, _debug,
                Graphics.TEXT_JUSTIFY_CENTER | Graphics.TEXT_JUSTIFY_VCENTER);
        }

        // Exit button sits well below the arrows/line, clearly outside it.
        drawExitButton(dc, midX, h - 44, colorFor("exit", EXIT_COLOR));

        // Tiny "skip to first/last slide" buttons, placed along the
        // diagonal so they stay inside the FR165's round bezel (see
        // SlideRemoteLayout) instead of getting clipped at a hardcoded
        // screen corner.
        var cornerOffset = SlideRemoteLayout.cornerOffset(w, h);
        drawFirstButton(dc, midX - cornerOffset, midY - cornerOffset, colorFor("first", FIRST_LAST_COLOR));
        drawLastButton(dc, midX + cornerOffset, midY - cornerOffset, colorFor("last", FIRST_LAST_COLOR));
    }

    private function colorFor(action as String, normalColor as Number) as Number {
        return _lastAction.equals(action) ? FLASH_COLOR : normalColor;
    }

    // Short vertical line with small round caps -- not a full-height bar.
    private function drawSeparatorLine(dc as Graphics.Dc, cx as Number, cy as Number) as Void {
        var halfLen = 46;
        dc.setColor(LINE_COLOR, Graphics.COLOR_TRANSPARENT);
        dc.setPenWidth(4);
        dc.drawLine(cx, cy - halfLen, cx, cy + halfLen);
        dc.fillCircle(cx, cy - halfLen, 2);
        dc.fillCircle(cx, cy + halfLen, 2);
    }

    // Filled left-pointing triangle (prev / back) -- bigger than before.
    private function drawPrevArrow(dc as Graphics.Dc, cx as Number, cy as Number, color as Number) as Void {
        dc.setColor(color, Graphics.COLOR_TRANSPARENT);
        dc.fillPolygon([
            [cx + 28, cy - 34],
            [cx - 28, cy],
            [cx + 28, cy + 34]
        ]);
    }

    // Filled right-pointing triangle (next) -- bigger than before.
    private function drawNextArrow(dc as Graphics.Dc, cx as Number, cy as Number, color as Number) as Void {
        dc.setColor(color, Graphics.COLOR_TRANSPARENT);
        dc.fillPolygon([
            [cx - 28, cy - 34],
            [cx + 28, cy],
            [cx - 28, cy + 34]
        ]);
    }

    // Small rounded-corner square = exit ("esc"). Deliberately smaller
    // than the arrows, and placed outside/below the separator line.
    private function drawExitButton(dc as Graphics.Dc, cx as Number, cy as Number, color as Number) as Void {
        dc.setColor(color, Graphics.COLOR_TRANSPARENT);
        dc.fillRoundedRectangle(cx - 8, cy - 8, 16, 16, 3);
    }

    // "Skip to first slide": a short bar + small left-pointing triangle.
    private function drawFirstButton(dc as Graphics.Dc, cx as Number, cy as Number, color as Number) as Void {
        dc.setColor(color, Graphics.COLOR_TRANSPARENT);
        dc.fillRectangle(cx - 7, cy - 6, 2, 12);
        dc.fillPolygon([
            [cx + 6, cy - 6],
            [cx - 3, cy],
            [cx + 6, cy + 6]
        ]);
    }

    // "Skip to last slide": mirror of the above.
    private function drawLastButton(dc as Graphics.Dc, cx as Number, cy as Number, color as Number) as Void {
        dc.setColor(color, Graphics.COLOR_TRANSPARENT);
        dc.fillRectangle(cx + 5, cy - 6, 2, 12);
        dc.fillPolygon([
            [cx - 6, cy - 6],
            [cx + 3, cy],
            [cx - 6, cy + 6]
        ]);
    }

    // Called by the delegate right after a command is sent/tapped, so
    // the matching element flashes white for a moment.
    function showFeedback(action as String) as Void {
        _lastAction = action;
        WatchUi.requestUpdate();

        if (_clearTimer != null) {
            _clearTimer.stop();
        }
        _clearTimer = new Timer.Timer();
        _clearTimer.start(method(:clearFeedback), 180, false);
    }

    function clearFeedback() as Void {
        _lastAction = "";
        WatchUi.requestUpdate();
    }
}
