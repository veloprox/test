package dev.pfotenhain.club;

import dev.pfotenhain.ort.PlaceRegistry;
import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.sprache.T;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Wann der Sternenkeller offen hat: an bestimmten Wochentagen abends von {@code von} bis {@code bis} Uhr.
 * Ist {@code bis} kleiner oder gleich {@code von}, geht der Abend über Mitternacht (20 bis 2 Uhr am
 * Freitag heißt: bis Samstag früh um 2). Ohne Server, damit es sich testen lässt.
 *
 * @param tage an diesen Tagen beginnt ein Clubabend
 * @param von  volle Stunde, zu der er beginnt (0 bis 23)
 * @param bis  volle Stunde, zu der er endet (0 bis 23)
 */
public record Clubzeiten(Set<DayOfWeek> tage, int von, int bis) {

    /** Minuten eines Tages */
    private static final int TAG = 24 * 60;

    public static final Clubzeiten STANDARD = new Clubzeiten(EnumSet.of(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY), 20, 2);

    public Clubzeiten {
        if (von < 0 || von > 23 || bis < 0 || bis > 23) throw new IllegalArgumentException("Stunde " + von + "/" + bis);
        tage = Collections.unmodifiableSet(tage.isEmpty() ? EnumSet.noneOf(DayOfWeek.class) : EnumSet.copyOf(tage));
    }

    /**
     * Aus config.yml: Wochentage (deutsch oder englisch), Anfang und Ende. Was nicht passt, landet in
     * probleme und wird durch den Standard ersetzt.
     */
    public static Clubzeiten aus(List<String> tage, int von, int bis, List<String> probleme) {
        Set<DayOfWeek> t = EnumSet.noneOf(DayOfWeek.class);
        for (String s : tage) {
            DayOfWeek d = PlaceRegistry.parseDay(s);
            if (d == null) probleme.add(T.t("club.tage: \"{0}\" ist kein Wochentag", s));
            else t.add(d);
        }
        if (t.isEmpty()) t.addAll(STANDARD.tage());
        if (von < 0 || von > 23) {
            probleme.add(T.t("club.von: {0} ist keine Stunde (0 bis 23)", von));
            von = STANDARD.von();
        }
        if (bis < 0 || bis > 24) {
            probleme.add(T.t("club.bis: {0} ist keine Stunde (0 bis 24)", bis));
            bis = STANDARD.bis();
        }
        return new Clubzeiten(t, von, bis % 24);
    }

    private LocalDateTime anfang(LocalDate d) {
        return d.atTime(von, 0);
    }

    private LocalDateTime ende(LocalDate d) {
        return bis <= von ? d.plusDays(1).atTime(bis, 0) : d.atTime(bis, 0);
    }

    /** Der Clubabend, der zur Zeit t läuft (der Tag, an dem er begann); leer, wenn gerade zu ist. */
    public Optional<LocalDate> abend(LocalDateTime t) {
        for (LocalDate d : List.of(t.toLocalDate(), t.toLocalDate().minusDays(1))) {
            if (tage.contains(d.getDayOfWeek()) && !t.isBefore(anfang(d)) && t.isBefore(ende(d))) return Optional.of(d);
        }
        return Optional.empty();
    }

    public boolean offen(LocalDateTime t) {
        return abend(t).isPresent();
    }

    /** Wann der laufende Abend endet; leer, wenn gerade zu ist. */
    public Optional<LocalDateTime> schluss(LocalDateTime t) {
        return abend(t).map(this::ende);
    }

    /** Wann der Club nach t das nächste Mal aufmacht; leer ohne Tage. */
    public Optional<LocalDateTime> naechsteOeffnung(LocalDateTime t) {
        for (int i = 0; i <= 7; i++) {
            LocalDate d = t.toLocalDate().plusDays(i);
            if (tage.contains(d.getDayOfWeek()) && anfang(d).isAfter(t)) return Optional.of(anfang(d));
        }
        return Optional.empty();
    }

    // ---- Texte ------------------------------------------------------------------------------------

    /**
     * "freitags und samstags von 20 bis 2 Uhr" / "Fridays and Saturdays from 8 PM to 2 AM"
     *
     * @param versatz um so viele Minuten geht die Uhr, nach der gefragt ist, der des Servers voraus
     */
    public String text(int versatz) {
        if (tage.isEmpty()) return T.t("gerade gar nicht");
        int ab = von * 60 + versatz;
        int ende = bis * 60 + versatz;
        String wann = tage.size() < 7 ? tageText(Math.floorDiv(ab, TAG)) : versatz == 0 ? T.t("jeden Abend") : T.t("jeden Tag");
        return T.t("{0} von {1} bis {2} Uhr", wann, stunde(ab), stunde(ende));
    }

    /** Minuten seit Mitternacht (auch vor heute oder nach morgen) als "20" oder "20:30" / "8 PM". */
    private static String stunde(int minuten) {
        int m = Math.floorMod(minuten, TAG);
        return Formate.stunde(m / 60, m % 60);
    }

    /** "freitags und samstags" / "Fridays and Saturdays", um so viele Tage verschoben. */
    private String tageText(int verschoben) {
        Set<DayOfWeek> dort = EnumSet.noneOf(DayOfWeek.class);
        tage.forEach(d -> dort.add(d.plus(verschoben)));
        List<String> teile = new ArrayList<>();
        for (DayOfWeek d : dort) {
            String n = Formate.wochentag(d);
            teile.add(Sprache.englisch() ? n + "s" : n.toLowerCase(Locale.GERMAN) + "s");
        }
        return Formate.aufzaehlung(teile);
    }

    /** Kurz fürs Schild (höchstens 15 Zeichen): "Fr und Sa", "Mi bis Sa", "jeden Abend". */
    public String tageKurz() {
        if (tage.size() == 7) return T.t("jeden Abend");
        List<DayOfWeek> liste = new ArrayList<>(tage);
        if (liste.size() >= 3 && liste.getLast().getValue() - liste.getFirst().getValue() == liste.size() - 1) {
            return T.t("{0} bis {1}", Formate.wochentagKurz(liste.getFirst()), Formate.wochentagKurz(liste.getLast()));
        }
        String alle = Formate.aufzaehlung(liste.stream().map(Formate::wochentagKurz).toList());
        return alle.length() <= 15 ? alle : T.t("{0} Abende", liste.size());
    }

    /** "20 Uhr" / "8 PM", mit Minuten "21:30 Uhr" / "9:30 PM". */
    public static String uhr(LocalDateTime t) {
        return uhr(t.getHour(), t.getMinute());
    }

    /** "20 Uhr" / "8 PM", mit Minuten "21:30 Uhr" / "9:30 PM". */
    public static String uhr(int stunde, int minute) {
        return minute == 0 ? T.t("{0} Uhr", Formate.stunde(stunde)) : Formate.uhr(stunde, minute);
    }

    /** Wann es das nächste Mal aufgeht, von jetzt aus: "heute ab 20 Uhr", "morgen ab 20 Uhr", "am Freitag ab 20 Uhr". */
    public static String wann(LocalDateTime jetzt, LocalDateTime auf) {
        String ab = uhr(auf);
        long tage = auf.toLocalDate().toEpochDay() - jetzt.toLocalDate().toEpochDay();
        if (tage <= 0) return T.t("heute ab {0}", ab);
        if (tage == 1) return T.t("morgen ab {0}", ab);
        return T.t("am {0} ab {1}", Formate.wochentag(auf.getDayOfWeek()), ab);
    }

    /** Das Schild neben der Tür des Sternenkellers (vier Zeilen zu höchstens 15 Zeichen). */
    public List<String> schild(LocalDateTime jetzt, boolean offen, LocalDateTime schluss, boolean aktiv) {
        if (offen) return List.of(T.t("Offen!"), T.t("bis {0}", uhr(schluss)), T.t("Lux legt auf"), "");
        if (!aktiv || tage.isEmpty()) return List.of("", T.t("Geschlossen"), "", "");
        Optional<LocalDateTime> auf = naechsteOeffnung(jetzt);
        if (auf.isPresent() && auf.get().toLocalDate().equals(jetzt.toLocalDate())) {
            return List.of(T.t("Heute"), T.t("ab {0}", uhr(auf.get())), T.de("geöffnet", ""), "");
        }
        return List.of(T.t("Geöffnet"), tageKurz(), T.t("{0} bis {1}", Formate.stunde(von), uhr(bis, 0)), "");
    }

    /** Der Aushang am Schwarzen Brett. */
    public List<String> aushang(LocalDateTime jetzt, boolean offen, LocalDateTime schluss, boolean aktiv) {
        String name = T.t("Sternenkeller");
        if (offen) return List.of(name, T.t("hat geöffnet!"), T.t("bis {0}", uhr(schluss)), "");
        if (!aktiv || tage.isEmpty()) return List.of(name, T.t("macht gerade"), T.t("Pause."), "");
        Optional<LocalDateTime> auf = naechsteOeffnung(jetzt);
        if (auf.isPresent() && auf.get().toLocalDate().equals(jetzt.toLocalDate())) {
            return List.of(name, T.t("heute Abend"), T.t("ab {0}", uhr(auf.get())), "");
        }
        return List.of(name, tageKurz(), T.t("ab {0}", uhr(von, 0)), "");
    }
}
