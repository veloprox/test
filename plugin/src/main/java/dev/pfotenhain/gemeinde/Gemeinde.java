package dev.pfotenhain.gemeinde;

import dev.pfotenhain.sprache.T;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Was eine Stadt als Gemeinde ausmacht (seit 0.6): Bauwerke und Baustelle, die Charta, Miras
 * letzter Stadtbericht, das Treibgut und wo Stadttafel und Rathaus stehen. Threadsicher.
 */
public final class Gemeinde {

    /** Ergebnis, wenn die Gründer:in eine Regel wählt. */
    public enum Wahl {
        OK, SCHON_HEUTE, GILT_SCHON
    }

    private final List<Bauwerk> bauwerke = new ArrayList<>();
    private int naechsteNr = 1;
    private Charta regel;
    private Charta neueRegel;
    private LocalDate regelTag;
    private Stadtbericht bericht;
    private int bestePfoten;
    private final List<Treibgut> treibgut = new ArrayList<>();
    private LocalDate treibgutTag;
    private int[] tafel;
    private int[] rathaus;
    private LocalDate blumenTag;
    private int neuigkeit;

    // ---- Bauwerke -----------------------------------------------------------------------------------

    public synchronized List<Bauwerk> bauwerke() {
        return List.copyOf(bauwerke);
    }

    public synchronized Optional<Bauwerk> bauwerk(int nr) {
        return bauwerke.stream().filter(b -> b.nr() == nr).findFirst();
    }

    /** Die offene Baustelle (es wird gespendet oder Bruno baut heute Nacht); höchstens eine. */
    public synchronized Optional<Bauwerk> baustelle() {
        return bauwerke.stream().filter(b -> b.status() != Bauwerk.Status.FERTIG).findFirst();
    }

    public synchronized List<Bauwerk> fertige() {
        return bauwerke.stream().filter(b -> b.status() == Bauwerk.Status.FERTIG).toList();
    }

    public synchronized int naechsteNr() {
        return naechsteNr++;
    }

    /** Neu oder geändert (gleiche Nummer ersetzt). */
    public synchronized void setzen(Bauwerk b) {
        for (int i = 0; i < bauwerke.size(); i++) {
            if (bauwerke.get(i).nr() == b.nr()) {
                bauwerke.set(i, b);
                return;
            }
        }
        bauwerke.add(b);
        naechsteNr = Math.max(naechsteNr, b.nr() + 1);
    }

    public synchronized boolean entfernen(int nr) {
        return bauwerke.removeIf(b -> b.nr() == nr);
    }

    /** Nummer eines Bauwerks, das fertig wurde, während die Gründer:in nicht da war (0 = keins). */
    public synchronized int neuigkeit() {
        return neuigkeit;
    }

    public synchronized void neuigkeit(int nr) {
        neuigkeit = Math.max(0, nr);
    }

    // ---- Charta -------------------------------------------------------------------------------------

    /**
     * Die Regel, die heute gilt (null = noch keine). Eine neu gewählte Regel gilt ab dem Spieltag
     * nach der Wahl, dann hat Mira die Akte gestempelt.
     */
    public synchronized Charta regel(LocalDate heute) {
        if (neueRegel != null && regelTag != null && heute.isAfter(regelTag)) {
            regel = neueRegel;
            neueRegel = null;
        }
        return regel;
    }

    /** Die gewählte Regel, die ab morgen gilt (null = keine). */
    public synchronized Charta beantragt(LocalDate heute) {
        regel(heute);
        return neueRegel;
    }

    /** Wählt eine Regel; einmal am Tag. */
    public synchronized Wahl waehlen(Charta c, LocalDate heute) {
        Charta jetzt = regel(heute);
        if (heute.equals(regelTag)) return Wahl.SCHON_HEUTE;
        if (c == jetzt) return Wahl.GILT_SCHON;
        neueRegel = c;
        regelTag = heute;
        return Wahl.OK;
    }

    /** Für Admins und Tests: Regel sofort setzen. */
    public synchronized void regelSofort(Charta c) {
        regel = c;
        neueRegel = null;
    }

    // ---- Bericht ------------------------------------------------------------------------------------

    public synchronized Stadtbericht bericht() {
        return bericht;
    }

    /** Ist der Bericht von heute? */
    public synchronized boolean berichtVon(LocalDate heute) {
        return bericht != null && bericht.tag().equals(heute);
    }

    /**
     * Speichert den neuen Bericht. @return true, wenn die Stadt so gut ist wie nie zuvor (und
     * mindestens 4 Pfoten hat): Dann schreibt Mira einen Brief.
     */
    public synchronized boolean bericht(Stadtbericht b) {
        bericht = b;
        int p = b.pfoten();
        if (p <= bestePfoten) return false;
        bestePfoten = p;
        return p >= 4;
    }

    public synchronized int bestePfoten() {
        return bestePfoten;
    }

    // ---- Treibgut -----------------------------------------------------------------------------------

    public synchronized List<Treibgut> treibgut() {
        return List.copyOf(treibgut);
    }

    /** An welchem Spieltag zuletzt etwas angespült wurde. */
    public synchronized LocalDate treibgutTag() {
        return treibgutTag;
    }

    public synchronized void anspuelen(LocalDate tag, List<Treibgut> neu) {
        treibgutTag = tag;
        treibgut.addAll(neu);
    }

    public synchronized Optional<Treibgut> aufsammeln(int x, int z) {
        for (int i = 0; i < treibgut.size(); i++) {
            Treibgut t = treibgut.get(i);
            if (t.x() == x && t.z() == z) return Optional.of(treibgut.remove(i));
        }
        return Optional.empty();
    }

    /** Wie viel schon seit einem früheren Tag herumliegt. */
    public synchronized int liegtSeitGestern(LocalDate heute) {
        return (int) treibgut.stream().filter(t -> t.tag().isBefore(heute)).count();
    }

    // ---- Tafel, Rathaus und Blumen ------------------------------------------------------------------

    /** Wo die Stadttafel steht: {x, z, drehung} (Nordwest-Ecke relativ zur Stadtmitte), sonst null. */
    public synchronized int[] tafel() {
        return tafel == null ? null : tafel.clone();
    }

    public synchronized void tafel(int x, int z, int drehung) {
        tafel = new int[]{x, z, Math.floorMod(drehung, 4)};
    }

    /** Wo das Rathaus steht: {x, z, drehung} (Nordwest-Ecke relativ zur Stadtmitte), sonst null. */
    public synchronized int[] rathaus() {
        return rathaus == null ? null : rathaus.clone();
    }

    public synchronized void rathaus(int x, int z, int drehung) {
        rathaus = new int[]{x, z, Math.floorMod(drehung, 4)};
    }

    /** Wann sich die Wildblumen zuletzt ausgesät haben. */
    public synchronized LocalDate blumenTag() {
        return blumenTag;
    }

    public synchronized void blumenTag(LocalDate tag) {
        blumenTag = tag;
    }

    // ---- Speichern ----------------------------------------------------------------------------------

    /** Für staedte.yml (Abschnitt "gemeinde"); leer, solange es nichts zu merken gibt. */
    public synchronized Map<String, Object> alsMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        if (naechsteNr > 1) m.put("nr", naechsteNr);
        if (!bauwerke.isEmpty()) m.put("bauwerke", bauwerke.stream().map(Bauwerk::alsMap).toList());
        if (regel != null || neueRegel != null) {
            Map<String, Object> c = new LinkedHashMap<>();
            if (regel != null) c.put("regel", regel.id());
            if (neueRegel != null) c.put("neu", neueRegel.id());
            if (regelTag != null) c.put("tag", regelTag.toString());
            m.put("charta", c);
        }
        if (bericht != null) m.put("bericht", bericht.alsMap());
        if (bestePfoten > 0) m.put("beste", bestePfoten);
        if (treibgutTag != null || !treibgut.isEmpty()) {
            Map<String, Object> t = new LinkedHashMap<>();
            if (treibgutTag != null) t.put("tag", treibgutTag.toString());
            t.put("stuecke", treibgut.stream().map(Treibgut::alsMap).toList());
            m.put("treibgut", t);
        }
        if (tafel != null) m.put("tafel", List.of(tafel[0], tafel[1], tafel[2]));
        if (rathaus != null) m.put("rathaus", List.of(rathaus[0], rathaus[1], rathaus[2]));
        if (blumenTag != null) m.put("blumen", blumenTag.toString());
        if (neuigkeit > 0) m.put("neu", neuigkeit);
        return m;
    }

    /** Liest den Abschnitt "gemeinde" (null = Stadt aus einer Version vor 0.6). Kaputtes landet in {@code probleme}. */
    public synchronized void laden(Map<?, ?> m, List<String> probleme) {
        bauwerke.clear();
        treibgut.clear();
        if (m == null) return;
        if (m.get("bauwerke") instanceof List<?> liste) {
            for (Object o : liste) {
                if (!(o instanceof Map<?, ?> b)) continue;
                try {
                    bauwerke.add(Bauwerk.ausMap(b));
                } catch (IllegalArgumentException e) {
                    probleme.add(T.t("Bauwerk: {0}", e.getMessage()));
                }
            }
        }
        int hoechste = bauwerke.stream().mapToInt(Bauwerk::nr).max().orElse(0);
        naechsteNr = Math.max(hoechste + 1, m.get("nr") instanceof Number n ? n.intValue() : 1);
        if (m.get("charta") instanceof Map<?, ?> c) {
            regel = Charta.von(text(c.get("regel"))).orElse(null);
            neueRegel = Charta.von(text(c.get("neu"))).orElse(null);
            regelTag = datum(c.get("tag"));
            if (regelTag == null) neueRegel = null;
        }
        bericht = m.get("bericht") instanceof Map<?, ?> b ? Stadtbericht.ausMap(b) : null;
        bestePfoten = m.get("beste") instanceof Number n ? Math.max(0, Math.min(Stadtbericht.MAX_PFOTEN, n.intValue())) : 0;
        if (m.get("treibgut") instanceof Map<?, ?> t) {
            treibgutTag = datum(t.get("tag"));
            if (t.get("stuecke") instanceof List<?> stuecke) {
                for (Object o : stuecke) {
                    Treibgut tg = o instanceof Map<?, ?> s ? Treibgut.ausMap(s) : null;
                    if (tg != null) treibgut.add(tg);
                }
            }
        }
        if (m.get("tafel") instanceof List<?> t && t.size() == 3 && t.stream().allMatch(o -> o instanceof Number)) {
            tafel = new int[]{((Number) t.get(0)).intValue(), ((Number) t.get(1)).intValue(), Math.floorMod(((Number) t.get(2)).intValue(), 4)};
        }
        if (m.get("rathaus") instanceof List<?> r && r.size() == 3 && r.stream().allMatch(o -> o instanceof Number)) {
            rathaus = new int[]{((Number) r.get(0)).intValue(), ((Number) r.get(1)).intValue(), Math.floorMod(((Number) r.get(2)).intValue(), 4)};
        }
        blumenTag = datum(m.get("blumen"));
        neuigkeit = m.get("neu") instanceof Number n ? Math.max(0, n.intValue()) : 0;
    }

    private static String text(Object o) {
        return o == null ? null : o.toString();
    }

    private static LocalDate datum(Object o) {
        if (o == null) return null;
        try {
            return LocalDate.parse(o.toString());
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }
}
