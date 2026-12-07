package dev.pfotenhain.dialog;

import java.util.Locale;

/**
 * Brabbelstimmen: jede Figur plappert in ihrer eigenen Stimmlage. Buchstaben werden auf passende
 * Silben abgebildet (Vokale klingen nach ihrem Vokal), damit Sätze "sprechend" wirken.
 */
public final class Babble {

    /** Muss zu SYLLABLES in tools/music/sfx.py passen. */
    static final String[] SYLLABLES = {"ba", "be", "bi", "bo", "mu", "na", "ne", "po", "ta", "ki", "so", "la", "wu", "hi", "da", "mi"};

    private Babble() {
    }

    /** Silbe (0–15) für einen Buchstaben an Position {@code index}; -1 = kein Laut. */
    public static int syllable(int codePoint, int index) {
        if (!Character.isLetterOrDigit(codePoint)) return -1;
        String c = new String(Character.toChars(codePoint)).toLowerCase(Locale.GERMAN);
        c = switch (c) {
            case "ä" -> "e";
            case "ö" -> "o";
            case "ü" -> "u";
            case "ß" -> "s";
            default -> c;
        };
        char ch = c.charAt(0);
        if ("aeiou".indexOf(ch) >= 0) {
            int n = 0;
            for (int i = 0; i < SYLLABLES.length; i++) {
                if (SYLLABLES[i].charAt(1) == ch) n++;
            }
            int pick = Math.floorMod(index * 7 + ch, n);
            for (int i = 0; i < SYLLABLES.length; i++) {
                if (SYLLABLES[i].charAt(1) == ch && pick-- == 0) return i;
            }
        }
        for (int i = 0; i < SYLLABLES.length; i++) {
            if (SYLLABLES[i].charAt(0) == ch) return i;
        }
        return Math.floorMod(ch * 31 + index * 5, SYLLABLES.length);
    }

    /** Leichte Sprachmelodie: Fragen gehen am Ende nach oben. */
    public static float pitch(float base, int index, boolean question, boolean nearEnd) {
        float wobble = 1f + 0.055f * (float) Math.sin(index * 1.73) + 0.025f * (float) Math.sin(index * 0.61);
        float p = base * wobble * (question && nearEnd ? 1.12f : 1f);
        return Math.max(0.5f, Math.min(2.0f, p));
    }
}
