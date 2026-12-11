package dev.pfotenhain.gemeinde;

import dev.pfotenhain.sprache.T;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Ein Stadtprojekt in einer Stadt: erst Baustelle (es wird gespendet), dann bezahlt (Bruno baut über
 * Nacht), dann fertig. Lage relativ zur Stadtmitte: (x, z) ist die Nordwest-Ecke des gedrehten
 * Plans, y die Bodenhöhe (unterste Schicht). Unveränderlich; Änderungen ergeben ein neues Bauwerk.
 *
 * @param nr      fortlaufende Nummer in der Stadt
 * @param projekt ID aus projekte.yml
 * @param drehung Vierteldrehungen im Uhrzeigersinn (0 = vorne nach Süden)
 * @param preis   der Preis beim Abstecken (mit Charta-Rabatt)
 */
public record Bauwerk(int nr, String projekt, int x, int y, int z, int drehung, long preis, List<Spende> spenden,
                      LocalDate begonnen, LocalDate bezahlt, LocalDate fertig) {

    /** Wer wie viel gespendet hat (Name vom Zeitpunkt der letzten Spende, für die Stiftertafel). */
    public record Spende(UUID wer, String name, long betrag) {
    }

    public enum Status {
        BAUSTELLE, BEZAHLT, FERTIG
    }

    public Bauwerk {
        spenden = List.copyOf(spenden);
        drehung = Math.floorMod(drehung, 4);
    }

    /** Eine frisch abgesteckte Baustelle. */
    public static Bauwerk baustelle(int nr, String projekt, int x, int y, int z, int drehung, long preis, LocalDate heute) {
        return new Bauwerk(nr, projekt, x, y, z, drehung, preis, List.of(), heute, null, null);
    }

    public Status status() {
        if (fertig != null) return Status.FERTIG;
        return bezahlt != null ? Status.BEZAHLT : Status.BAUSTELLE;
    }

    public long gespendet() {
        long s = 0;
        for (Spende sp : spenden) s += sp.betrag();
        return s;
    }

    public long fehlt() {
        return Math.max(0, preis - gespendet());
    }

    /**
     * Nimmt eine Spende an (höchstens, was noch fehlt). Ist danach alles bezahlt, baut Bruno in der
     * nächsten Nacht. Spendet jemand mehrmals, wird zusammengezählt.
     */
    public Bauwerk mitSpende(UUID wer, String name, long betrag, LocalDate heute) {
        if (status() != Status.BAUSTELLE || betrag <= 0) return this;
        long echt = Math.min(betrag, fehlt());
        List<Spende> neu = new ArrayList<>();
        boolean dabei = false;
        for (Spende s : spenden) {
            if (s.wer().equals(wer)) {
                neu.add(new Spende(wer, name, s.betrag() + echt));
                dabei = true;
            } else {
                neu.add(s);
            }
        }
        if (!dabei) neu.add(new Spende(wer, name, echt));
        Bauwerk b = new Bauwerk(nr, projekt, x, y, z, drehung, preis, neu, begonnen, null, null);
        return b.fehlt() == 0 ? new Bauwerk(nr, projekt, x, y, z, drehung, preis, neu, begonnen, heute, null) : b;
    }

    /** Bezahlt an einem früheren Spieltag: Heute steht es. */
    public boolean faellig(LocalDate heute) {
        return status() == Status.BEZAHLT && heute.isAfter(bezahlt);
    }

    public Bauwerk gebaut(LocalDate heute) {
        return new Bauwerk(nr, projekt, x, y, z, drehung, preis, spenden, begonnen, bezahlt == null ? heute : bezahlt, heute);
    }

    /** Die Spender, die am meisten gegeben haben, zuerst (bei Gleichstand: wer zuerst gespendet hat). */
    public List<Spende> spenderNachBetrag() {
        List<Spende> s = new ArrayList<>(spenden);
        s.sort((a, b) -> Long.compare(b.betrag(), a.betrag()));
        return s;
    }

    // ---- Speichern ----------------------------------------------------------------------------------

    public Map<String, Object> alsMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nr", nr);
        m.put("projekt", projekt);
        m.put("lage", List.of(x, y, z));
        m.put("drehung", drehung);
        m.put("preis", preis);
        m.put("begonnen", begonnen.toString());
        if (bezahlt != null) m.put("bezahlt", bezahlt.toString());
        if (fertig != null) m.put("fertig", fertig.toString());
        List<Map<String, Object>> sp = new ArrayList<>();
        for (Spende s : spenden) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("wer", s.wer().toString());
            e.put("name", s.name());
            e.put("betrag", s.betrag());
            sp.add(e);
        }
        if (!sp.isEmpty()) m.put("spenden", sp);
        return m;
    }

    /** Liest ein Bauwerk aus staedte.yml; wirft IllegalArgumentException, wenn etwas Wichtiges fehlt. */
    public static Bauwerk ausMap(Map<?, ?> m) {
        if (!(m.get("nr") instanceof Number nr) || !(m.get("projekt") instanceof String projekt)
                || !(m.get("lage") instanceof List<?> lage) || lage.size() != 3) {
            throw new IllegalArgumentException(T.t("nr, projekt oder lage fehlt"));
        }
        int[] l = new int[3];
        for (int i = 0; i < 3; i++) {
            if (!(lage.get(i) instanceof Number n)) throw new IllegalArgumentException(T.t("lage: drei Zahlen"));
            l[i] = n.intValue();
        }
        LocalDate begonnen = datum(m.get("begonnen"));
        if (begonnen == null) throw new IllegalArgumentException(T.t("begonnen fehlt"));
        List<Spende> spenden = new ArrayList<>();
        if (m.get("spenden") instanceof List<?> liste) {
            for (Object o : liste) {
                if (!(o instanceof Map<?, ?> e) || !(e.get("betrag") instanceof Number betrag)) continue;
                try {
                    UUID wer = UUID.fromString(String.valueOf(e.get("wer")));
                    spenden.add(new Spende(wer, String.valueOf(e.get("name") == null ? "?" : e.get("name")), betrag.longValue()));
                } catch (IllegalArgumentException kaputt) {
                    // eine kaputte Spende überspringen, das Bauwerk bleibt
                }
            }
        }
        long preis = m.get("preis") instanceof Number p ? p.longValue() : 0;
        int drehung = m.get("drehung") instanceof Number d ? d.intValue() : 0;
        return new Bauwerk(nr.intValue(), projekt, l[0], l[1], l[2], drehung, Math.max(1, preis), spenden, begonnen,
                datum(m.get("bezahlt")), datum(m.get("fertig")));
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
