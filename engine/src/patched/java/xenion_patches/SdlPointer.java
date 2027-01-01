package org.lwjgl.glfw;

/**
 * Where a mouse button is pressed or let go, as SDL is told (Minecraft 26.3 and later).
 *
 * SDL gives the event to the window the pointer is in. While you play, our pointer only adds up how far you have
 * looked round, so it is soon far outside the window: SDL then sent "let go" to no window at all, the game threw it
 * away and went on breaking or placing by itself. So while the game holds the pointer a button doesn't move it, and
 * in a menu the place is kept inside the window.
 */
public final class SdlPointer {
    public final float x, y;
    public final boolean relative;

    private SdlPointer(float x, float y, boolean relative) { this.x = x; this.y = y; this.relative = relative; }

    public static SdlPointer forButton(boolean grabbed, float x, float y, int width, int height) {
        return grabbed ? new SdlPointer(0, 0, true) : new SdlPointer(inside(x, width), inside(y, height), false);
    }

    /** A window without a size yet leaves the place as it is. */
    private static float inside(float v, int size) { return size < 1 ? v : Math.max(0, Math.min(size - 1, v)); }
}
