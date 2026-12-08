package dev.pfotenhain.post;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.TreeSet;

/**
 * Wann Otto die Post bringt: in festen Runden (z. B. 9, 13 und 18 Uhr), sonntags nur in einer.
 * Rein rechnerisch.
 */
public final class Zustellung {

    private final List<Integer> runden;
    private final List<Integer> sonntags;

    /**
     * @param runden   Stunden der Runden an Werktagen und Samstagen (0 bis 23); leer = sofort
     * @param sonntags Stunden der Runden am Sonntag; leer = sonntags keine Post
     */
    public Zustellung(List<Integer> runden, List<Integer> sonntags) {
        this.runden = sauber(runden);
        this.sonntags = sauber(sonntags);
    }

    private static List<Integer> sauber(List<Integer> stunden) {
        TreeSet<Integer> s = new TreeSet<>();
        if (stunden != null) {
            for (Integer h : stunden) {
                if (h != null && h >= 0 && h <= 23) s.add(h);
            }
        }
        return List.copyOf(s);
    }

    public List<Integer> runden() {
        return runden;
    }

    public List<Integer> sonntags() {
        return sonntags;
    }

    /** Die nächste Runde nach {@code jetzt} (echt danach). Ohne Runden kommt die Post sofort. */
    public ZonedDateTime naechste(ZonedDateTime jetzt) {
        if (runden.isEmpty() && sonntags.isEmpty()) return jetzt;
        for (int tag = 0; tag <= 8; tag++) {
            LocalDate d = jetzt.toLocalDate().plusDays(tag);
            for (int stunde : d.getDayOfWeek() == DayOfWeek.SUNDAY ? sonntags : runden) {
                ZonedDateTime t = d.atTime(stunde, 0).atZone(jetzt.getZone());
                if (t.isAfter(jetzt)) return t;
            }
        }
        return jetzt;
    }

    /**
     * Wann ein jetzt abgeschickter Brief ankommt: mit der nächsten Runde, bei Verspätung mit der
     * Runde danach.
     */
    public ZonedDateTime ankunft(ZonedDateTime jetzt, boolean spaet) {
        ZonedDateTime n = naechste(jetzt);
        return spaet ? naechste(n) : n;
    }
}
