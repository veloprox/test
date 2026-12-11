package dev.pfotenhain.gasse;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.time.temporal.IsoFields;
import java.util.List;
import java.util.Locale;

/**
 * Wann die Figuren der Lindengasse da sind. Reine Logik ohne Server, für alle Spieler gleich
 * (Zeitzone des Servers, der Spieltag beginnt um 5 Uhr).
 *
 * <ul>
 *   <li>Zara (Wagen) kommt an zwei Tagen pro Kalenderwoche, nie an zwei Tagen hintereinander.
 *       Welche Tage es sind, ergibt sich aus Jahr und Woche: jede Woche anders, aber für alle gleich.</li>
 *   <li>Elio (Café) hält jeden Tag von 13 bis halb drei Mittagsschlaf und döst dann hinter der Theke.</li>
 * </ul>
 */
public final class Anwesenheit {

    /** Das Haus der reisenden Händlerin und das Haus mit dem Mittagsschlaf. */
    public static final String WAGEN = "wagen";
    public static final String CAFE = "cafe";
    public static final LocalTime SCHLAF_VON = LocalTime.of(13, 0);
    public static final LocalTime SCHLAF_BIS = LocalTime.of(14, 30);

    private Anwesenheit() {
    }

    /** Zaras zwei Tage in der Kalenderwoche dieses Tages, sortiert (Montag zuerst). */
    public static List<DayOfWeek> zarasTage(LocalDate tag) {
        int jahr = tag.get(IsoFields.WEEK_BASED_YEAR);
        int woche = tag.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        long h = jahr * 0x9E3779B97F4A7C15L ^ woche * 0xC2B2AE3D27D4EB4FL ^ 0x5A617261L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        int r = (int) Math.floorMod(h, 7L * 4L);
        int erster = r % 7;
        int zweiter = (erster + 2 + r / 7) % 7; // Abstand 2 bis 5 Tage, also nie direkt hintereinander
        DayOfWeek a = DayOfWeek.of(erster + 1);
        DayOfWeek b = DayOfWeek.of(zweiter + 1);
        return a.compareTo(b) < 0 ? List.of(a, b) : List.of(b, a);
    }

    /** Ist Zara an diesem Spieltag in der Lindengasse? */
    public static boolean zaraDa(LocalDate spieltag) {
        return zarasTage(spieltag).contains(spieltag.getDayOfWeek());
    }

    /** Der nächste Spieltag mit Zara ab morgen. */
    public static LocalDate zaraKommt(LocalDate spieltag) {
        LocalDate d = spieltag.plusDays(1);
        while (!zaraDa(d)) d = d.plusDays(1);
        return d;
    }

    /** Döst Elio gerade (Uhrzeit des Servers)? */
    public static boolean elioDoest(LocalTime zeit) {
        return !zeit.isBefore(SCHLAF_VON) && zeit.isBefore(SCHLAF_BIS);
    }

    /** "Dienstag" */
    public static String tagName(DayOfWeek d) {
        return Formate.wochentag(d);
    }

    /** Das Schild an Zaras Wagen. */
    public static List<String> wagenSchild(LocalDate spieltag) {
        if (zaraDa(spieltag)) return List.of(T.t("Zaras"), T.t("Schätze"), T.t("heute da!"), "");
        LocalDate n = zaraKommt(spieltag);
        String wann = n.equals(spieltag.plusDays(1)) ? T.t("morgen") : T.t("am {0}", tagName(n.getDayOfWeek()));
        return List.of(T.t("Zara kommt"), wann, T.de("wieder", ""), "");
    }

    /** Der Aushang am Schwarzen Brett. */
    public static List<String> brettZara(LocalDate spieltag) {
        List<DayOfWeek> t = zarasTage(spieltag);
        return List.of(T.t("Zara kommt"), T.t("{0} und", tagName(t.get(0))), tagName(t.get(1)), "");
    }
}
