package com.xenoorigin.xenion.client;

/**
 * The lyrics line the launcher sends ("lyric <text>", "song <title>") for the Lyrics HUD block.
 * The launcher reads the song playing on the phone and gets the timed lyrics; this only shows them.
 */
public final class Lyrics {
    private static volatile String line = "", song = "";
    private static volatile long at;

    private Lyrics() {}

    static String clean(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        s.codePoints().filter(c -> c >= 0x20 && c != 0x7F && c != 0xA7).limit(120).forEach(b::appendCodePoint);
        return b.toString().trim();
    }

    public static void line(String s) { line = "-".equals(s) ? "" : clean(s); at = System.currentTimeMillis(); }
    public static void song(String s) { song = "-".equals(s) ? "" : clean(s); at = System.currentTimeMillis(); }

    /** Nothing new for 20 seconds (music stopped, launcher gone): hide. */
    static boolean showing() { return System.currentTimeMillis() - at < 20_000 && (!line.isEmpty() || !song.isEmpty()); }
    static String line() { return line; }
    static String song() { return song; }
}
