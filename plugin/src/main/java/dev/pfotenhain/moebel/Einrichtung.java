package dev.pfotenhain.moebel;

import dev.pfotenhain.sprache.T;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Die aufgestellten Möbel einer Stadt (drinnen und draußen). Gespeichert in staedte.yml unter
 * {@code einrichtung}; die Blöcke (Barrieren, Licht) speichert die Welt selbst, die Modelle entstehen
 * beim Laden der Chunks neu. Dazu gehören auch die Lieblingsmöbel in den Häuschen der Nachbarn: Die
 * gehören dem Nachbarn, nicht der Stadt.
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
     * @param nachbar wem es gehört: ID eines Nachbarn (Lieblingsmöbel im Häuschen) oder {@code null} (der Stadt)
     */
    public record Stueck(int nr, String moebel, int x, int y, int z, int drehung, boolean an, String nachbar) {
        public Stueck {
            drehung = Math.floorMod(drehung, 4);
            if (nachbar != null && nachbar.isBlank()) nachbar = null;
        }

        /** Ein Stück der Stadt. */
        public Stueck(int nr, String moebel, int x, int y, int z, int drehung, boolean an) {
            this(nr, moebel, x, y, z, drehung, an, null);
        }

        public Raster.Pos anker() {
            return new Raster.Pos(x, y, z);
        }

        /** Die Weltposition einer Zelle dieses Stücks. */
        public Raster.Pos welt(Raster.Pos zelle) {
            return anker().plus(Raster.zelle(zelle, drehung));
        }

        public Stueck gedreht(int neu) {
            return new Stueck(nr, moebel, x, y, z, neu, an, nachbar);
        }

        public Stueck geschaltet(boolean neu) {
            return new Stueck(nr, moebel, x, y, z, drehung, neu, nachbar);
        }

        /** Gehört es einem Nachbarn? (Dann packt es niemand ein und niemand dreht es.) */
        public boolean vonNachbar() {
            return nachbar != null;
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

    /** Wie viele Stücke der Stadt gehören (ohne die Lieblingsmöbel der Nachbarn). */
    public synchronized int anzahlOhneNachbarn() {
        return (int) stuecke.values().stream().filter(s -> !s.vonNachbar()).count();
    }

    /** Die Stücke, die diesem Nachbarn gehören (Lieblingsmöbel und Sockel). */
    public synchronized List<Stueck> vonNachbar(String nachbar) {
        return stuecke.values().stream().filter(s -> nachbar.equals(s.nachbar())).toList();
    }

    public synchronized Optional<Stueck> stueck(int nr) {
        return Optional.ofNullable(stuecke.get(nr));
    }

    /** Stellt etwas für die Stadt auf und vergibt die Nummer. */
    public synchronized Stueck aufstellen(String moebel, int x, int y, int z, int drehung, boolean an) {
        return aufstellen(moebel, x, y, z, drehung, an, null);
    }

    /** Stellt etwas auf und vergibt die Nummer. @param nachbar wem es gehört (null = der Stadt) */
    public synchronized Stueck aufstellen(String moebel, int x, int y, int z, int drehung, boolean an, String nachbar) {
        Stueck s = new Stueck(naechste++, moebel, x, y, z, drehung, an, nachbar);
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

    /** Für staedte.yml: [{nr, id, pos: [x, y, z], d, an, nachbar}, …] (an und nachbar nur, wenn nötig). */
    public synchronized List<Map<String, Object>> alsListe() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Stueck s : stuecke.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("nr", s.nr());
            m.put("id", s.moebel());
            m.put("pos", List.of(s.x(), s.y(), s.z()));
            m.put("d", s.drehung());
            if (!s.an()) m.put("an", false);
            if (s.vonNachbar()) m.put("nachbar", s.nachbar());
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
                probleme.add(T.t("Möbel-Eintrag kaputt: {0}", m));
                continue;
            }
            int d = m.get("d") instanceof Number dn ? dn.intValue() : 0;
            Object nb = m.get("nachbar");
            Stueck s = new Stueck(n.intValue(), id.toString(), ((Number) p.get(0)).intValue(),
                    ((Number) p.get(1)).intValue(), ((Number) p.get(2)).intValue(), d, !Boolean.FALSE.equals(m.get("an")),
                    nb == null ? null : nb.toString().trim());
            if (stuecke.putIfAbsent(s.nr(), s) != null) {
                probleme.add(T.t("Möbel-Nummer {0} doppelt", s.nr()));
                continue;
            }
            naechste = Math.max(naechste, s.nr() + 1);
        }
    }
}
