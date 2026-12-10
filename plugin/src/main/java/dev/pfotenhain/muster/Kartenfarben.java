package dev.pfotenhain.muster;

import java.awt.Color;

/**
 * Die Farben, die eine Minecraft-Karte zeigen kann. Ein Kartenpunkt ist ein Byte: Grundfarbe × 4 +
 * Helligkeit (0 = 180/255, 1 = 220/255, 2 = volle Farbe, 3 = 135/255). Die Grundfarbe 0 ist
 * durchsichtig; im Muster steht dafür immer die 0.
 *
 * <p>Die Grundfarben stehen hier fest (so wie das Spiel sie kennt, siehe Test gegen
 * {@code MapPalette}), damit das Plugin nicht an Bukkit-Methoden hängt, die bald wegfallen.</p>
 */
public final class Kartenfarben {

    /** Grundfarben 1–61 als RGB (Index 0 = durchsichtig). */
    static final int[] GRUND = {
            -1,
            0x7FB238, 0xF7E9A3, 0xC7C7C7, 0xFF0000, 0xA0A0FF, 0xA7A7A7, 0x007C00, 0xFFFFFF, 0xA4A8B8, 0x976D4D,
            0x707070, 0x4040FF, 0x8F7748, 0xFFFCF5, 0xD87F33, 0xB24CD8, 0x6699D8, 0xE5E533, 0x7FCC19, 0xF27FA5,
            0x4C4C4C, 0x999999, 0x4C7F99, 0x7F3FB2, 0x334CB2, 0x664C33, 0x667F33, 0x993333, 0x191919, 0xFAEE4D,
            0x5CDBD5, 0x4A80FF, 0x00D93A, 0x815631, 0x700200, 0xD1B1A1, 0x9F5224, 0x95576C, 0x706C8A, 0xBA8524,
            0x677535, 0xA04D4E, 0x392923, 0x876B62, 0x575C5C, 0x7A4958, 0x4C3E5C, 0x4C3223, 0x4C522A, 0x8E3C2E,
            0x251610, 0xBD3031, 0x943F61, 0x5C191D, 0x167E86, 0x3A8E8C, 0x562C3E, 0x14B485, 0x646464, 0xD8AF93,
            0x7FA796};
    /** Helligkeit 0–3 als Faktor von 255. */
    static final int[] HELLIGKEIT = {180, 220, 255, 135};

    /** RGB je Kartenbyte (0–255), -1 = keine deckende Farbe. */
    private static final int[] RGB = new int[256];
    private static final Color[] FARBE = new Color[256];

    static {
        java.util.Arrays.fill(RGB, -1);
        for (int g = 1; g < GRUND.length; g++) {
            for (int h = 0; h < 4; h++) {
                int c = GRUND[g];
                int m = HELLIGKEIT[h];
                int rgb = ((c >> 16 & 0xFF) * m / 255) << 16 | ((c >> 8 & 0xFF) * m / 255) << 8 | (c & 0xFF) * m / 255;
                RGB[g * 4 + h] = rgb;
                FARBE[g * 4 + h] = new Color(rgb);
            }
        }
    }

    private Kartenfarben() {
    }

    /** Darf dieser Punkt in einem Muster stehen? (0 = durchsichtig oder eine deckende Kartenfarbe) */
    public static boolean erlaubt(int b) {
        return b == 0 || (b > 0 && b < RGB.length && RGB[b] >= 0);
    }

    /** RGB einer deckenden Kartenfarbe, sonst -1. */
    public static int rgb(byte b) {
        return RGB[b & 0xFF];
    }

    /** Die Farbe zum Zeichnen auf der Karte; null = durchsichtig. */
    public static Color farbe(byte b) {
        return FARBE[b & 0xFF];
    }

    /** Wie viele deckende Farben es gibt. */
    public static int anzahl() {
        int n = 0;
        for (int c : RGB) if (c >= 0) n++;
        return n;
    }
}
