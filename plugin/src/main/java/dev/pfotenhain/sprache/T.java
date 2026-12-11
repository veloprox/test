package dev.pfotenhain.sprache;

import java.util.Locale;
import java.util.Set;

/**
 * Übersetzt Texte aus dem Code: {@code T.t("Hier wohnt {0}.", name)}. Der deutsche Text ist der
 * Schlüssel für sprache/en.yml; {0}, {1} … werden durch die Werte ersetzt (in beiden Sprachen).
 * Ein Test prüft, dass es zu jedem T.t-Text im Code eine englische Fassung gibt.
 */
public final class T {

    private T() {
    }

    /** Der Text in der eingestellten Sprache, mit eingesetzten Werten. */
    public static String t(String deutsch, Object... werte) {
        return einsetzen(Sprache.text(deutsch), werte);
    }

    /**
     * Markiert einen Text, der erst beim Anzeigen übersetzt wird (Felder, Aufzählungen, Konstanten):
     * gibt ihn unverändert zurück. Wo er gezeigt wird, steht {@code T.t(feld)}. Der Test findet so
     * auch diese Texte und verlangt eine englische Fassung.
     */
    public static String k(String deutsch) {
        return deutsch;
    }

    /** Wählt zwischen zwei Fassungen, die schon im Code stehen (für kurze Wörter ohne Tabelle). */
    public static String de(String deutsch, String english) {
        return Sprache.englisch() ? english : deutsch;
    }

    /** Ersetzt {0}, {1} … im Text; alles andere (auch {spieler}) bleibt stehen. */
    static String einsetzen(String text, Object... werte) {
        if (werte == null || werte.length == 0 || text.indexOf('{') < 0) return text;
        StringBuilder sb = new StringBuilder(text.length() + 16);
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '{') {
                int ende = text.indexOf('}', i);
                if (ende > i + 1 && ende - i <= 3) {
                    String zahl = text.substring(i + 1, ende);
                    if (zahl.chars().allMatch(Character::isDigit)) {
                        int n = Integer.parseInt(zahl);
                        if (n < werte.length) {
                            sb.append(werte[n]);
                            i = ende + 1;
                            continue;
                        }
                    }
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    private static final Set<String> AN_AUSNAHMEN = Set.of("uni", "use", "usu", "eur", "one", "once");
    private static final Set<String> AN_STUMM = Set.of("hour", "honest", "honor", "heir");

    /** Englischer unbestimmter Artikel: "a pike", "an eel". */
    public static String a(String wort) {
        if (wort == null || wort.isBlank()) return "a";
        String w = wort.strip().toLowerCase(Locale.ROOT);
        for (String s : AN_STUMM) if (w.startsWith(s)) return "an";
        for (String s : AN_AUSNAHMEN) if (w.startsWith(s)) return "a";
        return "aeiou".indexOf(w.charAt(0)) >= 0 ? "an" : "a";
    }

    /** "a pike" / "an eel". */
    public static String mitA(String wort) {
        return a(wort) + " " + wort;
    }

    /** Großer Anfangsbuchstabe ("die Laterne" → "Die Laterne", "the lantern" → "The lantern"). */
    public static String gross(String s) {
        if (s == null || s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }
}
