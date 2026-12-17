package dev.pfotenhain.wettbewerb;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.zeit.GameClock;

import java.time.LocalDate;
import java.util.List;

/**
 * Die Texte der Siegertafel am Lindenplatz (Haus {@value #HAUS} in lindengasse.yml). Schild 1 sagt, welcher
 * Naturtag heute ist oder als Nächstes kommt, Schild 2 zeigt die Plätze 4 und 5 (sonst den letzten
 * Naturtag), die Schilder 3 bis 5 stehen am Treppchen: erster, zweiter und dritter Platz. Je Zeile höchstens
 * 15 Zeichen; längere Namen werden gekürzt.
 */
public final class Siegertafel {

    public static final String HAUS = "tafel";
    public static final char KOPF = '1';
    public static final char WEITERE = '2';
    /** Die Schilder am Treppchen: erster, zweiter, dritter Platz. */
    public static final char[] TREPPCHEN = {'3', '4', '5'};
    static final int BREITE = 15;

    private Siegertafel() {
    }

    /** Schild 1, während der Naturtag läuft. */
    public static List<String> heute(Naturtag.Art art, int dabei) {
        return List.of(T.t("Heute ist"), art.anzeige(), T.t("bis {0} Uhr früh", Formate.stunde(GameClock.DAY_START_HOUR)),
                dabei == 0 ? "" : T.t("{0} dabei", dabei));
    }

    /** Schild 1 an den anderen Tagen: der nächste Naturtag. */
    public static List<String> naechster(Naturtag.Art art, LocalDate tag) {
        return List.of(T.t("Nächster:"), art.anzeige(), Formate.wochentag(tag.getDayOfWeek()) + ",", Formate.tagMonat(tag));
    }

    /** Schild 2, während der Naturtag läuft: die Plätze 4 und 5, solange es sie nicht gibt, wie man mitmacht. */
    public static List<String> weitere(List<Naturtag.Platz> liste) {
        if (liste.size() < 4) return List.of(T.t("Mitmachen?"), T.t("Einfach heute"), T.t("fangen! Alles"), T.t("zählt."));
        String vier = zeile(4, liste.get(3));
        String fuenf = liste.size() > 4 ? zeile(5, liste.get(4)) : "";
        return List.of(vier, "  " + punkte(liste.get(3).punkte()), fuenf, liste.size() > 4 ? "  " + punkte(liste.get(4).punkte()) : "");
    }

    /** Schild 2 an den anderen Tagen: der letzte Naturtag (oder, falls es noch keinen gab, worum es geht). */
    public static List<String> zuletzt(Naturtag.Art art, LocalDate tag, int dabei) {
        if (art == null || tag == null) return List.of(T.t("Jede Woche"), T.t("ein Naturtag:"), T.t("Angeln oder"), T.t("Krabbeln!"));
        return List.of(T.t("Zuletzt:"), art.anzeige(), Formate.tagMonat(tag), T.t("{0} dabei", dabei));
    }

    /**
     * Ein Schild am Treppchen.
     *
     * @param platz 1 bis 3
     * @param p     wer dort steht (null: noch frei)
     * @param extra die letzte Zeile, etwa der beste Fisch oder "7 Arten"
     */
    public static List<String> treppchen(int platz, Naturtag.Platz p, String extra) {
        if (p == null) return List.of(T.t("{0}. Platz", platz), "", T.t("noch frei"), "");
        return List.of(T.t("{0}. Platz", platz), kurz(p.name(), BREITE), punkte(p.punkte()), kurz(extra == null ? "" : extra, BREITE));
    }

    static String punkte(int n) {
        return n == 1 ? T.t("1 Punkt") : T.t("{0} Punkte", Formate.zahl(n));
    }

    private static String zeile(int platz, Naturtag.Platz p) {
        String vorn = platz + ". ";
        return vorn + kurz(p.name(), BREITE - vorn.length());
    }

    /** Kürzt auf höchstens {@code n} Zeichen (mit "…" am Ende). */
    static String kurz(String s, int n) {
        if (s.length() <= n) return s;
        return s.substring(0, Math.max(0, n - 1)) + "…";
    }
}
