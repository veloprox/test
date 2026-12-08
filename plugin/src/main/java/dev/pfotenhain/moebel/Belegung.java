package dev.pfotenhain.moebel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Welche Blöcke der Stadtwelt Möbel belegen und welche Blöcke Möbel tragen. Teppiche liegen in einer
 * eigenen Ebene, damit andere Möbel auf ihnen stehen können. Nur im Hauptthread benutzen.
 */
public final class Belegung {

    /** Teppiche liegen unter allem anderen. */
    public enum Ebene {
        RAUM, TEPPICH;

        public static Ebene von(Moebel m) {
            return m.typ() == Moebel.Typ.TEPPICH ? TEPPICH : RAUM;
        }
    }

    /**
     * Ein belegter Block.
     *
     * @param stadt  Besitzer der Stadt
     * @param nr     Nummer des Stücks in der Einrichtung
     * @param moebel das Möbel
     * @param zelle  welche Zelle des Möbels (ungedreht)
     */
    public record Platz(UUID stadt, int nr, Moebel moebel, Raster.Pos zelle) {
        /** Liegt auf dieser Zelle eine Ablage (Tischplatte, Regalbrett)? */
        public boolean ablage() {
            return moebel.istAblage(zelle);
        }
    }

    private final Map<Long, Platz> raum = new HashMap<>();
    private final Map<Long, Platz> teppich = new HashMap<>();
    private final Map<Long, List<Platz>> stuetzen = new HashMap<>();

    public Optional<Platz> platz(Ebene e, Raster.Pos welt) {
        return Optional.ofNullable((e == Ebene.RAUM ? raum : teppich).get(welt.schluessel()));
    }

    /** Erst Möbel, dann Teppich. */
    public Optional<Platz> platz(Raster.Pos welt) {
        Platz p = raum.get(welt.schluessel());
        return Optional.ofNullable(p != null ? p : teppich.get(welt.schluessel()));
    }

    public boolean belegt(Raster.Pos welt) {
        return raum.containsKey(welt.schluessel()) || teppich.containsKey(welt.schluessel());
    }

    /** Trägt dieser Block ein Möbel (Boden darunter, Wand dahinter, Decke darüber)? */
    public List<Platz> traegt(Raster.Pos welt) {
        return stuetzen.getOrDefault(welt.schluessel(), List.of());
    }

    /** Die Blöcke, die ein Stück tragen. */
    public static List<Raster.Pos> stuetzen(Moebel m, Einrichtung.Stueck s) {
        List<Raster.Pos> out = new ArrayList<>();
        int[] v = Raster.vorne(s.drehung());
        for (Moebel.Zelle z : m.zellen()) {
            Raster.Pos w = s.welt(z.pos());
            switch (m.typ()) {
                case BODEN -> {
                    if (z.pos().y() == 0) out.add(w.unten());
                }
                case TEPPICH, KLEIN -> out.add(w.unten());
                case WAND -> out.add(w.plus(-v[0], 0, -v[1]));
                case DECKE -> out.add(w.oben());
            }
        }
        return out;
    }

    public void eintragen(UUID stadt, Moebel m, Einrichtung.Stueck s) {
        Map<Long, Platz> ebene = Ebene.von(m) == Ebene.RAUM ? raum : teppich;
        for (Moebel.Zelle z : m.zellen()) ebene.put(s.welt(z.pos()).schluessel(), new Platz(stadt, s.nr(), m, z.pos()));
        Platz traeger = new Platz(stadt, s.nr(), m, new Raster.Pos(0, 0, 0));
        for (Raster.Pos st : stuetzen(m, s)) stuetzen.computeIfAbsent(st.schluessel(), k -> new ArrayList<>()).add(traeger);
    }

    public void austragen(UUID stadt, Moebel m, Einrichtung.Stueck s) {
        Map<Long, Platz> ebene = Ebene.von(m) == Ebene.RAUM ? raum : teppich;
        for (Moebel.Zelle z : m.zellen()) {
            long k = s.welt(z.pos()).schluessel();
            Platz p = ebene.get(k);
            if (p != null && p.stadt().equals(stadt) && p.nr() == s.nr()) ebene.remove(k);
        }
        for (Raster.Pos st : stuetzen(m, s)) {
            List<Platz> l = stuetzen.get(st.schluessel());
            if (l == null) continue;
            l.removeIf(p -> p.stadt().equals(stadt) && p.nr() == s.nr());
            if (l.isEmpty()) stuetzen.remove(st.schluessel());
        }
    }

    /** Alles aus einer Stadt austragen (Stadt neu geladen). */
    public void stadtAustragen(UUID stadt) {
        raum.values().removeIf(p -> p.stadt().equals(stadt));
        teppich.values().removeIf(p -> p.stadt().equals(stadt));
        stuetzen.values().forEach(l -> l.removeIf(p -> p.stadt().equals(stadt)));
        stuetzen.values().removeIf(List::isEmpty);
    }

    public void leeren() {
        raum.clear();
        teppich.clear();
        stuetzen.clear();
    }

    public int groesse() {
        return raum.size() + teppich.size();
    }
}
