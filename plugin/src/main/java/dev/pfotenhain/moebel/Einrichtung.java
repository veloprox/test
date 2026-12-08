package dev.pfotenhain.moebel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Die aufgestellten Möbel einer Stadt (drinnen und draußen). Gespeichert in staedte.yml unter
 * {@code einrichtung}; die Blöcke (Barrieren, Licht) speichert die Welt selbst, die Modelle entstehen
 * beim Laden der Chunks neu.
 */
public final class Einrichtung {

    /**
     * Ein aufgestelltes Möbelstück.
     *
     * @param nr      laufende Nummer in dieser Stadt
     * @param moebel  ID aus moebel.yml
     * @param x       Ankerblock in der Welt
     * @param drehung 0 bis 3 (siehe {@link Raster})
     * @param an      Lampe eingeschaltet (bei anderen Möbeln immer true)
     */
    public record Stueck(int nr, String moebel, int x, int y, int z, int drehung, boolean an) {
        public Stueck {
            drehung = Math.floorMod(drehung, 4);
        }

        public Raster.Pos anker() {
            return new Raster.Pos(x, y, z);
        }

        /** Die Weltposition einer Zelle dieses Stücks. */
        public Raster.Pos welt(Raster.Pos zelle) {
            return anker().plus(Raster.zelle(zelle, drehung));
        }

        public Stueck gedreht(int neu) {
            return new Stueck(nr, moebel, x, y, z, neu, an);
        }

        public Stueck geschaltet(boolean neu) {
            return new Stueck(nr, moebel, x, y, z, drehung, neu);
        }
    }

    private final Map<Integer, Stueck> stuecke = new LinkedHashMap<>();
    private int naechste = 1;

    public synchronized List<Stueck> alle() {
        return List.copyOf(stuecke.values());
    }

    public synchronized int anzahl() {
        return stuecke.size();
    }

    public synchronized Optional<Stueck> stueck(int nr) {
        return Optional.ofNullable(stuecke.get(nr));
    }

    /** Stellt etwas auf und vergibt die Nummer. */
    public synchronized Stueck aufstellen(String moebel, int x, int y, int z, int drehung, boolean an) {
        Stueck s = new Stueck(naechste++, moebel, x, y, z, drehung, an);
        stuecke.put(s.nr(), s);
        return s;
    }

    /** Ersetzt ein Stück mit derselben Nummer (gedreht, geschaltet). */
    public synchronized void ersetzen(Stueck s) {
        if (stuecke.containsKey(s.nr())) stuecke.put(s.nr(), s);
    }

    public synchronized Optional<Stueck> wegnehmen(int nr) {
        return Optional.ofNullable(stuecke.remove(nr));
    }

    /** Wie viele Stücke von diesem Möbel hier stehen. */
    public synchronized long anzahl(String moebel) {
        return stuecke.values().stream().filter(s -> s.moebel().equals(moebel)).count();
    }

    /** Für staedte.yml: [{nr, id, pos: [x, y, z], d, an}, …]. */
    public synchronized List<Map<String, Object>> alsListe() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Stueck s : stuecke.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("nr", s.nr());
            m.put("id", s.moebel());
            m.put("pos", List.of(s.x(), s.y(), s.z()));
            m.put("d", s.drehung());
            if (!s.an()) m.put("an", false);
            out.add(m);
        }
        return out;
    }

    /** Liest die Einrichtung aus staedte.yml. Kaputte Einträge werden übersprungen und gemeldet. */
    public synchronized void laden(List<Map<?, ?>> liste, List<String> probleme) {
        stuecke.clear();
        naechste = 1;
        for (Map<?, ?> m : liste) {
            Object nr = m.get("nr");
            Object id = m.get("id");
            Object pos = m.get("pos");
            if (!(nr instanceof Number n) || n.intValue() <= 0 || id == null || id.toString().isBlank()
                    || !(pos instanceof List<?> p) || p.size() != 3 || !p.stream().allMatch(Number.class::isInstance)) {
                probleme.add("Möbel-Eintrag kaputt: " + m);
                continue;
            }
            int d = m.get("d") instanceof Number dn ? dn.intValue() : 0;
            Stueck s = new Stueck(n.intValue(), id.toString(), ((Number) p.get(0)).intValue(),
                    ((Number) p.get(1)).intValue(), ((Number) p.get(2)).intValue(), d, !Boolean.FALSE.equals(m.get("an")));
            if (stuecke.putIfAbsent(s.nr(), s) != null) {
                probleme.add("Möbel-Nummer " + s.nr() + " doppelt");
                continue;
            }
            naechste = Math.max(naechste, s.nr() + 1);
        }
    }
}
