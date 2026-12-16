package dev.pfotenhain.obst;

import dev.pfotenhain.sprache.T;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Die Obstbäume einer Stadt: die Obstwiese, mit der sie beginnt, und alles, was dort später gepflanzt
 * wurde. Gespeichert in staedte.yml unter {@code obst}; die Blöcke speichert die Welt, die Früchte
 * entstehen beim Laden der Chunks neu.
 */
public final class Obstgarten {

    /** So viele Obstbäume darf eine Stadt haben (die Früchte sind Wesen in der Welt). */
    public static final int HOECHSTENS = 48;

    /**
     * Ein Obstbaum.
     *
     * @param x         Fuß des Stamms in der Welt (erster Block über dem Boden)
     * @param gepflanzt an diesem Spieltag gepflanzt (danach richtet sich, wie groß er sein soll)
     * @param stufe     so groß steht er gerade in der Welt (siehe {@link Obstplan})
     * @param reif      je Frucht der Spieltag, ab dem sie (wieder) am Baum hängt
     */
    public record Baum(int x, int y, int z, Sorte sorte, LocalDate gepflanzt, int stufe, List<LocalDate> reif) {
        public Baum {
            stufe = Math.max(0, Math.min(Obstplan.STUFEN - 1, stufe));
            List<LocalDate> r = new ArrayList<>(reif == null ? List.of() : reif);
            while (r.size() < Obstplan.FRUECHTE) r.add(gepflanzt);
            reif = List.copyOf(r.subList(0, Obstplan.FRUECHTE));
        }

        /** Ein frisch gepflanzter Setzling. */
        public static Baum setzling(int x, int y, int z, Sorte sorte, LocalDate heute) {
            return new Baum(x, y, z, sorte, heute, 0, List.of());
        }

        /** Ein ausgewachsener Baum voller Früchte (für die Obstwiese bei der Gründung). */
        public static Baum ausgewachsen(int x, int y, int z, Sorte sorte, LocalDate heute) {
            LocalDate frueher = heute.minusDays(Obstplan.TAGE[Obstplan.OBSTBAUM]);
            return new Baum(x, y, z, sorte, frueher, Obstplan.OBSTBAUM, List.of(heute, heute, heute));
        }

        public boolean bei(int bx, int by, int bz) {
            return x == bx && y == by && z == bz;
        }

        /** So groß sollte er heute sein. */
        public int soll(LocalDate heute) {
            return Obstplan.stufe(gepflanzt, heute);
        }

        public boolean traegt() {
            return stufe >= Obstplan.OBSTBAUM;
        }

        /** Hängt Frucht {@code i} heute am Baum? */
        public boolean reif(int i, LocalDate heute) {
            return traegt() && i >= 0 && i < reif.size() && !heute.isBefore(reif.get(i));
        }

        /** Wie viele Früchte heute am Baum hängen. */
        public int reife(LocalDate heute) {
            int n = 0;
            for (int i = 0; i < reif.size(); i++) {
                if (reif(i, heute)) n++;
            }
            return n;
        }

        /** Tage bis zur nächsten Frucht (0 = es hängt schon eine; bei jungen Bäumen: bis sie tragen). */
        public int tageBisFrucht(LocalDate heute) {
            if (!traegt()) return Math.max(1, Obstplan.tageBisObst(gepflanzt, heute));
            long best = Long.MAX_VALUE;
            for (LocalDate d : reif) best = Math.min(best, Math.max(0, d.toEpochDay() - heute.toEpochDay()));
            return (int) best;
        }

        /** Frucht {@code i} ist gepflückt: Sie wächst in {@link Obstplan#NACHWACHSEN} Tagen nach. */
        public Baum gepflueckt(int i, LocalDate heute) {
            List<LocalDate> r = new ArrayList<>(reif);
            r.set(i, heute.plusDays(Obstplan.NACHWACHSEN));
            return new Baum(x, y, z, sorte, gepflanzt, stufe, r);
        }

        /** Der Baum steht jetzt in Stufe {@code neu}; wird er zum Obstbaum, hängen gleich alle Früchte dran. */
        public Baum gewachsen(int neu, LocalDate heute) {
            List<LocalDate> r = neu >= Obstplan.OBSTBAUM && stufe < Obstplan.OBSTBAUM ? List.of(heute, heute, heute) : reif;
            return new Baum(x, y, z, sorte, gepflanzt, neu, r);
        }

        /** Für Wuchs und Früchte: aus dem Platz, also für jeden Baum fest. */
        public long variante() {
            return Obstplan.variante(x, y, z);
        }

        Map<String, Object> alsMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("x", x);
            m.put("y", y);
            m.put("z", z);
            m.put("sorte", sorte.id());
            m.put("gepflanzt", gepflanzt.toString());
            m.put("stufe", stufe);
            m.put("reif", reif.stream().map(LocalDate::toString).toList());
            return m;
        }

        static Baum ausMap(Map<?, ?> m) {
            if (!(m.get("x") instanceof Number x) || !(m.get("y") instanceof Number y) || !(m.get("z") instanceof Number z)) {
                throw new IllegalArgumentException(T.t("Obstbaum ohne x, y, z"));
            }
            Sorte s = Sorte.von(text(m.get("sorte")))
                    .orElseThrow(() -> new IllegalArgumentException(T.t("unbekannte Obstsorte {0}", m.get("sorte"))));
            LocalDate gepflanzt = datum(m.get("gepflanzt"));
            if (gepflanzt == null) throw new IllegalArgumentException(T.t("Obstbaum ohne Pflanztag"));
            List<LocalDate> reif = new ArrayList<>();
            if (m.get("reif") instanceof List<?> l) {
                for (Object o : l) {
                    LocalDate d = datum(o);
                    reif.add(d == null ? gepflanzt : d);
                }
            }
            int stufe = m.get("stufe") instanceof Number n ? n.intValue() : 0;
            return new Baum(x.intValue(), y.intValue(), z.intValue(), s, gepflanzt, stufe, reif);
        }
    }

    private final List<Baum> baeume = new ArrayList<>();
    /** Ob die Obstwiese der Gründung schon gepflanzt ist (oder es keinen Platz gab). */
    private boolean angelegt;
    /** So viele Früchte wurden hier schon gepflückt. */
    private int geerntet;

    public synchronized List<Baum> alle() {
        return List.copyOf(baeume);
    }

    public synchronized int anzahl() {
        return baeume.size();
    }

    public synchronized Optional<Baum> baum(int x, int y, int z) {
        return baeume.stream().filter(b -> b.bei(x, y, z)).findFirst();
    }

    /** Fügt einen Baum hinzu; false, wenn dort schon einer steht oder die Stadt voll ist. */
    public synchronized boolean pflanzen(Baum b) {
        if (baeume.size() >= HOECHSTENS || baeume.stream().anyMatch(a -> a.bei(b.x(), b.y(), b.z()))) return false;
        baeume.add(b);
        return true;
    }

    public synchronized boolean entfernen(int x, int y, int z) {
        return baeume.removeIf(b -> b.bei(x, y, z));
    }

    /** Ändert einen Baum; false, wenn es ihn nicht gibt. */
    public synchronized boolean aendern(int x, int y, int z, UnaryOperator<Baum> f) {
        for (int i = 0; i < baeume.size(); i++) {
            if (baeume.get(i).bei(x, y, z)) {
                baeume.set(i, f.apply(baeume.get(i)));
                return true;
            }
        }
        return false;
    }

    public synchronized boolean angelegt() {
        return angelegt;
    }

    public synchronized void angelegt(boolean a) {
        angelegt = a;
    }

    public synchronized int geerntet() {
        return geerntet;
    }

    public synchronized void geerntet(int mehr) {
        geerntet += Math.max(0, mehr);
    }

    /** Welche Sorten hier wachsen (in der Reihenfolge von {@link Sorte}). */
    public synchronized List<Sorte> sorten() {
        return Arrays.stream(Sorte.values()).filter(s -> baeume.stream().anyMatch(b -> b.sorte() == s)).toList();
    }

    /** Für staedte.yml: angelegt, geerntet, baeume. Leer, wenn es nichts gibt. */
    public synchronized Map<String, Object> alsMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        if (angelegt) m.put("angelegt", true);
        if (geerntet > 0) m.put("geerntet", geerntet);
        if (!baeume.isEmpty()) m.put("baeume", baeume.stream().map(Baum::alsMap).toList());
        return m;
    }

    /** Liest den Abschnitt "obst" (null = Stadt aus einer Version vor 1.1). Kaputtes landet in {@code probleme}. */
    public synchronized void laden(Map<?, ?> m, List<String> probleme) {
        baeume.clear();
        angelegt = false;
        geerntet = 0;
        if (m == null) return;
        angelegt = Boolean.TRUE.equals(m.get("angelegt"));
        geerntet = m.get("geerntet") instanceof Number n ? Math.max(0, n.intValue()) : 0;
        if (m.get("baeume") instanceof List<?> liste) {
            for (Object o : liste) {
                if (!(o instanceof Map<?, ?> b)) continue;
                try {
                    Baum baum = Baum.ausMap(b);
                    if (baeume.stream().noneMatch(a -> a.bei(baum.x(), baum.y(), baum.z()))) baeume.add(baum);
                } catch (IllegalArgumentException e) {
                    probleme.add(T.t("Obstbaum: {0}", e.getMessage()));
                }
            }
        }
    }

    private static String text(Object o) {
        return o == null ? null : o.toString();
    }

    private static LocalDate datum(Object o) {
        if (o == null) return null;
        try {
            return LocalDate.parse(o.toString().trim());
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }
}
