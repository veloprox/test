package dev.pfotenhain.tagebuch;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Das Tagebuch einer Gründer:in, rein rechnerisch: Einträge, Kapitel und die Seiten des Buchs. Eine
 * Seite hat höchstens {@value #SEITE_ZEICHEN} Zeichen in {@value #SEITE_ZEILEN} Zeilen zu etwa
 * {@value #ZEILE_ZEICHEN} Zeichen (so passt sie in ein Buch auf Java und auf Bedrock), das ganze Buch
 * höchstens {@value #SEITEN_HOECHSTENS} Seiten. Werden es mehr Einträge, stehen die neuesten drin.
 */
public final class Tagebuch {

    public static final int SEITE_ZEICHEN = 230;
    public static final int SEITE_ZEILEN = 13;
    public static final int ZEILE_ZEICHEN = 19;
    public static final int SEITEN_HOECHSTENS = 50;
    /** So viele Einträge merkt sich der Spielstand (ältere fallen weg). */
    public static final int EINTRAEGE_HOECHSTENS = 250;

    private Tagebuch() {
    }

    /**
     * Was eine Gründer:in schon erlebt hat (für die Kapitel).
     *
     * @param groessterFisch der größte Fisch in cm
     * @param freunde        Nachbarn ab „Freunde“
     * @param besteFreunde   Nachbarn bei „beste Freunde“
     * @param hausPfoten     beste Bewertung bei einem Hausbesuch
     * @param besuche        Hausbesuche
     * @param moebel         Möbel im eigenen Möbelkatalog
     */
    public record Stand(int fische, int insekten, int groessterFisch, int freunde, int besteFreunde, int hausPfoten,
                        int besuche, int ballon, int feste, int briefe, int moebel) {
        public static final Stand LEER = new Stand(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /** Ein Eintrag: ein Satz an einem Spieltag. */
    public record Eintrag(LocalDate tag, String text) {
        /** Wie er im Spielstand steht: "2026-12-10|Zum ersten Mal einen Hecht gefangen." */
        public String zeile() {
            return tag + "|" + text.replace('\n', ' ');
        }

        public static Optional<Eintrag> von(String zeile) {
            int i = zeile == null ? -1 : zeile.indexOf('|');
            if (i <= 0 || i == zeile.length() - 1) return Optional.empty();
            try {
                return Optional.of(new Eintrag(LocalDate.parse(zeile.substring(0, i)), zeile.substring(i + 1).trim()));
            } catch (DateTimeParseException e) {
                return Optional.empty();
            }
        }
    }

    /** "10. Dezember 2026" */
    public static String datum(LocalDate tag) {
        return Formate.datum(tag);
    }

    /** Kapitel, die jetzt dazukommen (erfüllt, aber noch nicht aufgeschlagen), in Buchreihenfolge. */
    public static List<Kapitel> neueKapitel(Stand s, Map<Kapitel, LocalDate> frei) {
        List<Kapitel> neu = new ArrayList<>();
        for (Kapitel k : Kapitel.values()) {
            if (!frei.containsKey(k) && k.erfuellt(s)) neu.add(k);
        }
        return neu;
    }

    /**
     * Die Seiten des Buchs: Titel, Inhalt, die aufgeschlagenen Kapitel, was noch verschlossen ist, und
     * zuletzt die Einträge nach Tagen (so viele der neuesten, wie noch hineinpassen).
     */
    public static List<String> seiten(String name, String stadt, Stand s, Map<Kapitel, LocalDate> frei,
                                      List<Eintrag> eintraege) {
        return seiten(name, stadt, s, frei, eintraege, List.of());
    }

    /**
     * Wie oben, nach der Titelseite aber noch die Liste „Erste Schritte“ (solange sie läuft).
     *
     * @param schritte Absätze der Liste ("✔ Gründungsbaum gießen", "", "Als Nächstes: …"); leer = keine Seite
     */
    public static List<String> seiten(String name, String stadt, Stand s, Map<Kapitel, LocalDate> frei,
                                      List<Eintrag> eintraege, List<String> schritte) {
        Seiten vorne = new Seiten();
        List<String> titel = new ArrayList<>(List.of(T.t("Tagebuch"), ""));
        titel.addAll(umbrechen(T.t("von {0}", name)));
        titel.addAll(umbrechen(T.t("Gründer:in von {0}", stadt)));
        titel.add("");
        titel.add(T.t("{0} von {1} Kapiteln", frei.size(), Kapitel.values().length));
        titel.add(eintraege.size() + (eintraege.size() == 1 ? T.t(" Eintrag") : T.t(" Einträge")));
        vorne.block(titel, true, false);
        // Erste Schritte
        if (!schritte.isEmpty()) {
            vorne.block(List.of(T.t("Erste Schritte"), ""), false, false);
            for (String z : schritte) vorne.block(umbrechen(z), false, false);
            vorne.neueSeite();
        }
        // Inhalt
        vorne.neueSeite();
        vorne.block(List.of(T.t("Kapitel"), ""), false, false);
        for (Kapitel k : Kapitel.values()) {
            String f = frei.containsKey(k) ? "" : k.fortschritt(s);
            vorne.block(umbrechen((frei.containsKey(k) ? "✔ " : "○ ") + k.titel() + (f.isEmpty() ? "" : " " + f)), false, false);
        }
        // Aufgeschlagene Kapitel, je eins auf einer Seite
        Map<Kapitel, LocalDate> sortiert = new LinkedHashMap<>();
        for (Kapitel k : Kapitel.values()) {
            if (frei.containsKey(k)) sortiert.put(k, frei.get(k));
        }
        sortiert.forEach((k, tag) -> {
            vorne.neueSeite();
            List<String> z = new ArrayList<>(umbrechen("✿ " + k.titel()));
            z.add(datum(tag));
            z.add("");
            z.addAll(umbrechen(k.text().replace("{stadt}", stadt)));
            vorne.block(z, true, false);
        });
        // Was noch fehlt
        List<Kapitel> zu = new ArrayList<>();
        for (Kapitel k : Kapitel.values()) {
            if (!frei.containsKey(k)) zu.add(k);
        }
        if (!zu.isEmpty()) {
            vorne.neueSeite();
            vorne.block(List.of(T.t("Noch verschlossen"), ""), false, false);
            for (Kapitel k : zu) {
                List<String> z = new ArrayList<>(umbrechen("○ " + k.titel()));
                z.addAll(umbrechen(k.bedingung()));
                vorne.block(z, false, true);
            }
        }
        // Einträge nach Tagen, die neuesten zuletzt (das Datum bleibt beim ersten Eintrag des Tages)
        Seiten hinten = new Seiten();
        LocalDate tag = null;
        for (Eintrag e : eintraege) {
            List<String> z = new ArrayList<>();
            boolean neuerTag = !e.tag().equals(tag);
            if (neuerTag) z.add(datum(e.tag()));
            tag = e.tag();
            z.addAll(umbrechen("· " + e.text()));
            hinten.block(z, false, neuerTag);
        }
        List<String> out = new ArrayList<>(vorne.fertig());
        List<String> rest = hinten.fertig();
        int platz = Math.max(0, SEITEN_HOECHSTENS - out.size());
        out.addAll(rest.subList(Math.max(0, rest.size() - platz), rest.size()));
        if (out.size() > SEITEN_HOECHSTENS) return out.subList(0, SEITEN_HOECHSTENS);
        return out;
    }

    /** Bricht einen Text in Zeilen zu höchstens {@value #ZEILE_ZEICHEN} Zeichen um (an Leerzeichen). */
    static List<String> umbrechen(String text) {
        List<String> zeilen = new ArrayList<>();
        StringBuilder z = new StringBuilder();
        for (String wort : text.trim().split("\\s+")) {
            if (wort.isEmpty()) continue;
            while (wort.length() > ZEILE_ZEICHEN) {
                if (!z.isEmpty()) {
                    zeilen.add(z.toString());
                    z.setLength(0);
                }
                zeilen.add(wort.substring(0, ZEILE_ZEICHEN));
                wort = wort.substring(ZEILE_ZEICHEN);
            }
            if (z.isEmpty()) {
                z.append(wort);
            } else if (z.length() + 1 + wort.length() <= ZEILE_ZEICHEN) {
                z.append(' ').append(wort);
            } else {
                zeilen.add(z.toString());
                z.setLength(0);
                z.append(wort);
            }
        }
        if (!z.isEmpty()) zeilen.add(z.toString());
        if (zeilen.isEmpty()) zeilen.add("");
        return zeilen;
    }

    /** Packt Blöcke aus Zeilen auf Seiten, ohne einen Block zu zerreißen, wenn er auf eine Seite passt. */
    private static final class Seiten {
        private final List<String> seiten = new ArrayList<>();
        private final List<String> jetzt = new ArrayList<>();

        void neueSeite() {
            if (!jetzt.isEmpty()) {
                seiten.add(String.join("\n", jetzt));
                jetzt.clear();
            }
        }

        /**
         * @param ganz    der Block steht allein (danach beginnt eine neue Seite)
         * @param abstand eine Leerzeile davor, wenn schon etwas auf der Seite steht
         */
        void block(List<String> zeilen, boolean ganz, boolean abstand) {
            List<String> mitAbstand = new ArrayList<>();
            if (abstand && !jetzt.isEmpty() && !jetzt.getLast().isEmpty()) mitAbstand.add("");
            mitAbstand.addAll(zeilen);
            if (!passt(mitAbstand)) {
                neueSeite();
                mitAbstand = new ArrayList<>(zeilen);
            }
            for (String z : mitAbstand) {
                if (!passt(List.of(z))) neueSeite();
                if (!(jetzt.isEmpty() && z.isEmpty())) jetzt.add(z);
            }
            if (ganz) neueSeite();
        }

        private boolean passt(List<String> dazu) {
            List<String> probe = new ArrayList<>(jetzt);
            probe.addAll(dazu);
            return probe.size() <= SEITE_ZEILEN && String.join("\n", probe).length() <= SEITE_ZEICHEN;
        }

        List<String> fertig() {
            neueSeite();
            return List.copyOf(seiten);
        }
    }
}
