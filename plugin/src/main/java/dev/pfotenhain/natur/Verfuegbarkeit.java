package dev.pfotenhain.natur;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.WeatherForecast;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.random.RandomGenerator;

/** Wann und wo ist eine Kreatur unterwegs? Reine Rechnungen, ohne Server. */
public final class Verfuegbarkeit {

    private static final String[] MONATE = {"", T.k("Jan"), T.k("Feb"), T.k("Mär"), T.k("Apr"), T.k("Mai"), T.k("Jun"), T.k("Jul"), T.k("Aug"), T.k("Sep"), T.k("Okt"),
            T.k("Nov"), T.k("Dez")};

    private Verfuegbarkeit() {
    }

    /** Monat 1..12 des Spielers; auf der Südhalbkugel zählt der um sechs Monate verschobene Nordmonat. */
    public static int nordMonat(int monat, boolean sued) {
        return sued ? ((monat + 5) % 12) + 1 : monat;
    }

    public static boolean imMonat(Kreatur k, int monat, boolean sued) {
        return (k.monate() & (1 << nordMonat(monat, sued))) != 0;
    }

    public static boolean zurStunde(Kreatur k, int stunde) {
        if (k.ganztags()) return true;
        for (int[] f : k.zeiten()) {
            if (inFenster(f[0], f[1], stunde)) return true;
        }
        return false;
    }

    /** [von, bis) mit Übergang über Mitternacht; von == bis heißt ganztags. */
    public static boolean inFenster(int von, int bis, int stunde) {
        if (von == bis) return true;
        return von < bis ? stunde >= von && stunde < bis : stunde >= von || stunde < bis;
    }

    public static boolean beiWetter(Kreatur k, WeatherForecast.Weather w) {
        return switch (k.wetter()) {
            case ALLE -> true;
            case REGEN -> w != WeatherForecast.Weather.KLAR;
            case TROCKEN -> w == WeatherForecast.Weather.KLAR;
        };
    }

    public static boolean jetzt(Kreatur k, Moment m, boolean sued) {
        return imMonat(k, m.time().getMonthValue(), sued) && zurStunde(k, m.hour()) && beiWetter(k, m.weather());
    }

    /** Alle Kreaturen, die jetzt an diesem Ort in Pfotenhain zu finden sind (ohne die der Wolkeninsel). */
    public static List<Kreatur> verfuegbar(Collection<Kreatur> alle, Kreatur.Ort ort, Moment m, boolean sued) {
        return verfuegbar(alle, ort, m, sued, false);
    }

    /** Alle Kreaturen, die jetzt an diesem Ort zu finden sind: auf der Wolkeninsel nur deren eigene. */
    public static List<Kreatur> verfuegbar(Collection<Kreatur> alle, Kreatur.Ort ort, Moment m, boolean sued, boolean insel) {
        List<Kreatur> out = new ArrayList<>();
        for (Kreatur k : alle) {
            if (k.ort() == ort && k.insel() == insel && jetzt(k, m, sued)) out.add(k);
        }
        return out;
    }

    /** Gewichtete Auswahl; null bei leerer Liste. */
    public static <T> T gewichtet(List<T> liste, ToIntFunction<T> gewicht, RandomGenerator r) {
        int summe = 0;
        for (T t : liste) summe += Math.max(0, gewicht.applyAsInt(t));
        if (summe <= 0) return liste.isEmpty() ? null : liste.get(r.nextInt(liste.size()));
        int x = r.nextInt(summe);
        for (T t : liste) {
            x -= Math.max(0, gewicht.applyAsInt(t));
            if (x < 0) return t;
        }
        return liste.getLast();
    }

    /** Größe in cm: meist mittel, selten riesig (Dreiecksverteilung mit leichtem Hang zu kleineren Fischen). */
    public static int groesse(Kreatur k, RandomGenerator r) {
        if (k.maxCm() <= k.minCm()) return k.minCm();
        double u = (r.nextDouble() + r.nextDouble()) / 2;
        if (r.nextDouble() < 0.08) u = 0.85 + r.nextDouble() * 0.15; // ab und zu ein Prachtexemplar
        return k.minCm() + (int) Math.round(u * (k.maxCm() - k.minCm()));
    }

    /** "ganzjährig", "Sep–Dez", "Nov–Mär" oder "Mär–Jun, Sep–Nov" (Monate der Halbkugel des Spielers). */
    public static String monate(Kreatur k, boolean sued) {
        boolean[] an = new boolean[13];
        int anzahl = 0;
        for (int m = 1; m <= 12; m++) {
            an[m] = imMonat(k, m, sued);
            if (an[m]) anzahl++;
        }
        if (anzahl == 12) return T.t("ganzjährig");
        if (anzahl == 0) return "nie";
        // Start: ein Monat, der an ist und dessen Vormonat aus ist
        List<String> teile = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            int vor = m == 1 ? 12 : m - 1;
            if (an[m] && !an[vor]) {
                int ende = m;
                while (an[ende % 12 + 1] && ende % 12 + 1 != m) ende = ende % 12 + 1;
                teile.add(ende == m ? T.t(MONATE[m]) : T.t(MONATE[m]) + "–" + T.t(MONATE[ende]));
            }
        }
        return String.join(", ", teile);
    }

    /** "ganztags" oder "16–9 Uhr" (mehrere Fenster mit Komma). */
    public static String zeiten(Kreatur k) {
        if (k.ganztags()) return "ganztags";
        List<String> teile = new ArrayList<>();
        for (int[] f : k.zeiten()) teile.add(T.t("{0}–{1} Uhr", Formate.stunde(f[0]), Formate.stunde(f[1])));
        return String.join(", ", teile);
    }
}
