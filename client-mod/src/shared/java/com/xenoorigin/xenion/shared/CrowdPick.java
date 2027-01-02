package com.xenoorigin.xenion.shared;

import java.util.HashSet;
import java.util.Set;

/**
 * Many players in one place: the nearest stay as they are, the ones further off are drawn plain (without armour, items, capes
 * and names), and past a number that can be set the furthest aren't drawn. Nobody close is ever left out.
 */
public final class CrowdPick {
    /** A crowd starts at this many players, and is over below the other number. */
    public static final int STARTS = 14, ENDS = 10;
    /** This many always keep everything, and so does everyone within this many blocks. */
    public static final int WHOLE = 8;
    public static final double CLOSE = 12;
    public static final int EVERYONE = Integer.MAX_VALUE;

    private boolean crowd;
    private Set<Integer> plain = new HashSet<>(), left = new HashSet<>();

    public boolean crowd() { return crowd; }
    public boolean plain(int id) { return crowd && plain.contains(id); }
    public boolean left(int id) { return crowd && left.contains(id); }

    public void clear() { crowd = false; plain.clear(); left.clear(); }

    /** @param ids the first {@code n} are players other than you, {@code dist} how far each is in blocks; {@code most} how many to draw */
    public void pick(int[] ids, double[] dist, int n, int most) {
        crowd = n >= (crowd ? ENDS : STARTS);
        Set<Integer> p = new HashSet<>(), l = new HashSet<>();
        if (crowd) {
            Integer[] order = new Integer[n]; double[] d = new double[n];
            for (int i = 0; i < n; i++) {
                order[i] = i;
                // who was nearer stays nearer until someone is clearly closer, so nobody flickers
                d[i] = dist[i] * (left.contains(ids[i]) ? 1.15 : plain.contains(ids[i]) ? 1.0 : 0.87);
            }
            java.util.Arrays.sort(order, (a, b) -> Double.compare(d[a], d[b]));
            for (int k = 0; k < n; k++) {
                int i = order[k];
                if (k < WHOLE || d[i] <= CLOSE) continue;
                if (k >= most) l.add(ids[i]); else p.add(ids[i]);
            }
        }
        plain = p; left = l;
    }
}
