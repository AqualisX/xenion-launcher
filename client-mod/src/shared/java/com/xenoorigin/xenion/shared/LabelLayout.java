package com.xenoorigin.xenion.shared;

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps waypoint labels off each other. Each label is a wide one (name and distance) or, when there is no room
 * for that, only its icon; icons that still meet step aside. The most important label goes first and never moves.
 */
public final class LabelLayout {
    private LabelLayout() {}

    public static final class Label {
        /** The wide and the small shape: left and right edge. Both have the same top and height. */
        public final float wide0, wide1, small0, small1, top, height;
        /** It was wide the last time (it then stays wide a little longer, so it doesn't flicker). */
        public final boolean was;
        /** The answer: wide or not, and how far it moves up (minus) or down. */
        public boolean wide;
        public float dy;

        public Label(float wide0, float wide1, float small0, float small1, float top, float height, boolean was) {
            this.wide0 = wide0; this.wide1 = wide1; this.small0 = small0; this.small1 = small1;
            this.top = top; this.height = height; this.was = was;
        }
    }

    private static final float GAP = 2, KEEP = 3;
    private static final int STEPS = 20;

    /** {@code labels}: the most important first. They stay between {@code min} and {@code max} from the top. */
    public static void place(List<Label> labels, float min, float max) {
        List<Label> done = new ArrayList<>();
        for (Label l : labels) {
            float more = l.was ? 0 : KEEP;
            if (free(done, l.wide0 - more, l.wide1 + more, l.top - more, l.height + 2 * more)) { l.wide = true; l.dy = 0; done.add(l); continue; }
            l.wide = false; l.dy = 0;
            if (!free(done, l.small0, l.small1, l.top, l.height)) {
                float step = l.height / 2; // as little as it takes
                for (int i = 1; i <= STEPS * 2; i++) {
                    float dy = (i % 2 == 1 ? -1 : 1) * ((i + 1) / 2) * step;
                    if (l.top + dy < min || l.top + dy + l.height > max) continue;
                    if (free(done, l.small0, l.small1, l.top + dy, l.height)) { l.dy = dy; break; }
                }
            }
            done.add(l);
        }
    }

    private static boolean free(List<Label> done, float x0, float x1, float top, float height) {
        for (Label o : done) {
            float a = o.wide ? o.wide0 : o.small0, b = o.wide ? o.wide1 : o.small1, t = o.top + o.dy;
            if (x0 < b + GAP && x1 > a - GAP && top < t + o.height + GAP && top + height > t - GAP) return false;
        }
        return true;
    }
}
