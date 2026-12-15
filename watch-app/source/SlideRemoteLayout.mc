import Toybox.Lang;

// Shared geometry so the drawing in SlideRemoteView and the touch
// hit-testing in SlideRemoteDelegate always agree on where the
// first/last mini-buttons sit.
//
// The Forerunner 165 panel is a ROUND 390x390 AMOLED display -- a
// hardcoded "26px from the corner" position gets clipped by the bezel,
// because the corners of the square canvas are outside the visible
// circle. Instead we place those buttons along the diagonal, at a
// fraction of the screen radius, so they stay inside the circle with
// margin to spare regardless of exact device size.
module SlideRemoteLayout {

    // 0.56 is tuned so that, on a 390x390 round panel (radius 195), the
    // button center ends up ~109px from the middle on each axis
    // (distance from center ~154px), leaving about 40px of clearance
    // before the 195px bezel edge -- comfortably clear even with the
    // button's own ~8px half-size added on top.
    const CORNER_RATIO = 0.56;

    function cornerOffset(screenWidth as Number, screenHeight as Number) as Number {
        var radius = (screenWidth < screenHeight ? screenWidth : screenHeight) / 2;
        return (radius * CORNER_RATIO).toNumber();
    }
}
