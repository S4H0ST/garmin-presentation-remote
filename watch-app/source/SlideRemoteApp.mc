import Toybox.Application;
import Toybox.Lang;
import Toybox.WatchUi;

// Entry point. Keeps a single RemoteView alive; the watch screen stays on
// (or the user re-wakes it with wrist-raise) and every button/gesture just
// sends one command to the phone, it never navigates away from this view.
class SlideRemoteApp extends Application.AppBase {

    function initialize() {
        AppBase.initialize();
    }

    function onStart(state as Dictionary?) as Void {
    }

    function onStop(state as Dictionary?) as Void {
    }

    function getInitialView() as [Views] or [Views, InputDelegates] {
        var view = new SlideRemoteView();
        var delegate = new SlideRemoteDelegate(view);
        return [view, delegate];
    }
}
