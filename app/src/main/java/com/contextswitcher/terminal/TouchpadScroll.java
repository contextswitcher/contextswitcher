package com.contextswitcher.terminal;

/// Keeps a touchpad swipe over the terminal as fast on a strongly enlarged
/// screen as it is at 125 %.
///
/// JediTermFX reports every scroll event to the program as one wheel step,
/// however small its delta, and tmux scrolls five lines per step. A touchpad
/// sends a stream of small events, so a swipe covers a fixed number of lines —
/// and lines are 1.8 times as tall at 225 % as at 125 %. Making up for the line
/// height alone still scrolled almost twice as fast at 225 % (tried on a real
/// touchpad, 2026-12-24), so above 125 % the share of events passed on is the
/// square of that ratio.
///
/// A mouse wheel notch is one deliberate step and always passes.
// [impl->dsn~terminal-touchpad-scroll-scale~1]
public final class TouchpadScroll {

    /// The screen scale up to which every event passes.
    private static final double REFERENCE_SCALE = 1.25;

    /// JavaFX's `deltaY` of one mouse wheel notch.
    private static final double NOTCH = 40;

    private static final double EPSILON = 1e-6;

    private double credit;
    private double direction;

    /// Whether a scroll event of `deltaY` on a screen of `scale` (2.25 for
    /// 225 %) is reported to the program.
    public boolean passes(double deltaY, double scale) {
        if (scale <= REFERENCE_SCALE || isWheelNotch(deltaY)) {
            return true;
        }
        if (Math.signum(deltaY) != direction) {
            // The first event of a new direction acts at once.
            direction = Math.signum(deltaY);
            credit = 1;
        } else {
            double ratio = REFERENCE_SCALE / scale;
            credit += ratio * ratio;
        }
        if (credit < 1 - EPSILON) {
            return false;
        }
        credit -= 1;
        return true;
    }

    private static boolean isWheelNotch(double deltaY) {
        return Math.abs(Math.IEEEremainder(deltaY, NOTCH)) < EPSILON;
    }
}
