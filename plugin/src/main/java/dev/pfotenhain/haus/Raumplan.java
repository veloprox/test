package dev.pfotenhain.haus;

import dev.pfotenhain.sprache.T;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Die Innenräume eines Hauses, rein rechnerisch. Sie liegen tief unter dem Haus im Stein; die Haustür
 * bringt einen hinein. Alle Koordinaten sind relativ zum Anker: Mitte des Hauptzimmers, Höhe seines
 * Bodens. Das Hauptzimmer wächst mit den Stufen nach allen Seiten (7 → 9 → 11), was drinnen steht,
 * bleibt stehen. Später kommen Dachboden (darüber), Hinterzimmer (Norden), Westzimmer, Ostzimmer und
 * Keller (darunter) dazu.
 *
 * <p>Die Hülle (Boden, Wände, Decke, Fenster mit Ausblick, Tür, Lagerfässer, Leitern, Luken) gehört zum
 * Haus und ist geschützt. Alles dazwischen ist frei zum Einrichten.
 */
public final class Raumplan {

    /** Höhe des Hauptzimmer-Bodens in der Welt: tief im Stein unter der Stadt, über y = -10. */
    public static final int Y = 24;
    /** Innenhöhe jedes Zimmers in Blöcken. */
    public static final int HOEHE = 4;
    /** Alles, was ein Haus innen je belegen kann (inklusive Ausblick hinter den Fenstern). */
    public static final Box BEREICH = new Box(-16, -7, -16, 16, 12, 8);

    public enum Raum {
        HAUPT("haupt", T.k("großes Zimmer"), T.k("im großen Zimmer"), T.k("das große Zimmer")),
        OBEN("oben", T.k("Dachboden"), T.k("auf dem Dachboden"), T.k("der Dachboden")),
        HINTEN("hinten", T.k("Hinterzimmer"), T.k("im Hinterzimmer"), T.k("das Hinterzimmer")),
        LINKS("links", T.k("Westzimmer"), T.k("im Westzimmer"), T.k("das Westzimmer")),
        RECHTS("rechts", T.k("Ostzimmer"), T.k("im Ostzimmer"), T.k("das Ostzimmer")),
        KELLER("keller", T.k("Keller"), T.k("im Keller"), T.k("der Keller"));

        private final String id;
        private final String anzeigename;
        private final String wo;
        private final String mitArtikel;

        Raum(String id, String anzeigename, String wo, String mitArtikel) {
            this.id = id;
            this.anzeigename = anzeigename;
            this.wo = wo;
            this.mitArtikel = mitArtikel;
        }

        /** "das große Zimmer", "der Keller" … (Nominativ) */
        public String mitArtikel() {
            return T.t(mitArtikel);
        }

        public String id() {
            return id;
        }

        public String anzeigename() {
            return T.t(anzeigename);
        }

        /** "im großen Zimmer", "auf dem Dachboden" … */
        public String wo() {
            return T.t(wo);
        }

        public static Optional<Raum> von(String id) {
            for (Raum r : values()) {
                if (r.id.equalsIgnoreCase(id)) return Optional.of(r);
            }
            return Optional.empty();
        }
    }

    /** Teile der Hülle. Boden, Wand und Decke kann man umgestalten (Tapete, Bodenbelag, Decke). */
    public enum Teil {
        BODEN, WAND, DECKE, RAHMEN, FENSTER, AUSSICHT, TUER, LAGER, LEITER, LUKE;

        /** Darf man diesen Teil mit einem Block umgestalten? */
        public boolean gestaltbar() {
            return this == BODEN || this == WAND || this == DECKE;
        }
    }

    public record Pos(int x, int y, int z) {
        public Pos plus(int dx, int dy, int dz) {
            return new Pos(x + dx, y + dy, z + dz);
        }
    }

    /** Quader von (x1, y1, z1) bis (x2, y2, z2), beide Ecken eingeschlossen. */
    public record Box(int x1, int y1, int z1, int x2, int y2, int z2) {
        public boolean enthaelt(int x, int y, int z) {
            return x >= x1 && x <= x2 && y >= y1 && y <= y2 && z >= z1 && z <= z2;
        }

        public boolean enthaeltXZ(int x, int z) {
            return x >= x1 && x <= x2 && z >= z1 && z <= z2;
        }

        public int mitteX() {
            return (x1 + x2) / 2;
        }

        public int mitteZ() {
            return (z1 + z2) / 2;
        }
    }

    /**
     * Ein Block der Hülle. {@code block} ist ein fester Block-Text; bei Boden, Wand, Decke und Rahmen
     * ist er leer, dort entscheidet die Ausstattung des Zimmers.
     */
    public record Stein(Pos pos, Raum raum, Teil teil, String block) {
    }

    /** Wände eines Zimmers. */
    private enum Seite {
        NORD, SUED, WEST, OST
    }

    private static final String SCHEIBE_OW = "minecraft:glass_pane[east=true,west=true]";
    private static final String SCHEIBE_NS = "minecraft:glass_pane[north=true,south=true]";
    private static final String HIMMEL = "minecraft:light_blue_concrete";
    private static final String HECKE = "minecraft:moss_block";
    private static final String TUER_UNTEN = "minecraft:spruce_door[facing=north,half=lower,hinge=left,open=false]";
    private static final String TUER_OBEN = "minecraft:spruce_door[facing=north,half=upper,hinge=left,open=false]";
    private static final String HINTER_TUER = "minecraft:spruce_planks";
    private static final String FASS = "minecraft:barrel[facing=north,open=false]";
    private static final String LEITER = "minecraft:ladder[facing=south]";
    private static final String LUKE = "minecraft:spruce_trapdoor[facing=south,half=top,open=false]";
    public static final String LICHT = "minecraft:light[level=15]";

    private final Hausstufe stufe;
    private final Map<Raum, Box> raeume = new LinkedHashMap<>();
    private final Map<Pos, Stein> huelle = new LinkedHashMap<>();
    private final List<Pos> durchgaenge = new ArrayList<>();
    private final List<Pos> lichter = new ArrayList<>();
    private final List<Pos> lager = new ArrayList<>();

    private Raumplan(Hausstufe stufe) {
        this.stufe = stufe;
        int h = stufe.haupt();
        for (Raum r : stufe.raeume()) raeume.put(r, innen(r, h));
        for (Map.Entry<Raum, Box> e : raeume.entrySet()) schale(e.getKey(), e.getValue());
        // Durchgänge in den gemeinsamen Wänden (1 breit, 2 hoch)
        if (raeume.containsKey(Raum.HINTEN)) durchgang(new Pos(0, 1, -h - 1));
        if (raeume.containsKey(Raum.LINKS)) durchgang(new Pos(-h - 1, 1, 0));
        if (raeume.containsKey(Raum.RECHTS)) durchgang(new Pos(h + 1, 1, 0));
        for (Map.Entry<Raum, Box> e : raeume.entrySet()) fenster(e.getKey(), e.getValue());
        // Haustür (innen), dahinter Holz, links und rechts davon die Lagerfässer
        setzen(new Pos(0, 1, h + 1), Raum.HAUPT, Teil.TUER, TUER_UNTEN);
        setzen(new Pos(0, 2, h + 1), Raum.HAUPT, Teil.TUER, TUER_OBEN);
        setzen(new Pos(0, 1, h + 2), Raum.HAUPT, Teil.AUSSICHT, HINTER_TUER);
        setzen(new Pos(0, 2, h + 2), Raum.HAUPT, Teil.AUSSICHT, HINTER_TUER);
        for (int x : new int[]{-2, 2}) {
            Pos p = new Pos(x, 1, h + 1);
            setzen(p, Raum.HAUPT, Teil.LAGER, FASS);
            lager.add(p);
        }
        // Leiter und Luke zum Dachboden (Nordostecke)
        if (raeume.containsKey(Raum.OBEN)) {
            for (int y = 1; y <= 5; y++) setzen(new Pos(h, y, -h), Raum.HAUPT, Teil.LEITER, LEITER);
            setzen(new Pos(h, 6, -h), Raum.OBEN, Teil.LUKE, LUKE);
        }
        // Luke und Leiter in den Keller (Nordwestecke)
        if (raeume.containsKey(Raum.KELLER)) {
            setzen(new Pos(-h, 0, -h), Raum.HAUPT, Teil.LUKE, LUKE);
            for (int y = -5; y <= -1; y++) setzen(new Pos(-h, y, -h), Raum.KELLER, Teil.LEITER, LEITER);
        }
        for (Map.Entry<Raum, Box> e : raeume.entrySet()) licht(e.getValue());
    }

    private static final Map<Hausstufe, Raumplan> PLAENE = new java.util.concurrent.ConcurrentHashMap<>();

    /** Der Plan einer Stufe (unveränderlich, deshalb zwischengespeichert). */
    public static Raumplan fuer(Hausstufe stufe) {
        return PLAENE.computeIfAbsent(stufe, Raumplan::new);
    }

    /** Luftraum eines Zimmers, wenn das Hauptzimmer die halbe Breite h hat. */
    static Box innen(Raum r, int h) {
        int oben = HOEHE;
        return switch (r) {
            case HAUPT -> new Box(-h, 1, -h, h, oben, h);
            case OBEN -> new Box(-h, oben + 3, -h, h, 2 * oben + 2, h);
            case KELLER -> new Box(-h, -oben - 1, -h, h, -2, h);
            case HINTEN -> new Box(-3, 1, -h - 2 - 6, 3, oben, -h - 2);
            case LINKS -> new Box(-h - 2 - 6, 1, -3, -h - 2, oben, 3);
            case RECHTS -> new Box(h + 2, 1, -3, h + 2 + 6, oben, 3);
        };
    }

    private void schale(Raum r, Box b) {
        for (int y = b.y1() - 1; y <= b.y2() + 1; y++) {
            for (int z = b.z1() - 1; z <= b.z2() + 1; z++) {
                for (int x = b.x1() - 1; x <= b.x2() + 1; x++) {
                    if (b.enthaelt(x, y, z)) continue;
                    Pos p = new Pos(x, y, z);
                    if (huelle.containsKey(p)) continue;
                    boolean innenXZ = b.enthaeltXZ(x, z);
                    Teil t;
                    if (y == b.y1() - 1) t = innenXZ ? Teil.BODEN : Teil.RAHMEN;
                    else if (y == b.y2() + 1) t = innenXZ ? Teil.DECKE : Teil.RAHMEN;
                    else t = Teil.WAND;
                    huelle.put(p, new Stein(p, r, t, ""));
                }
            }
        }
    }

    private void durchgang(Pos unten) {
        for (int dy = 0; dy < 2; dy++) {
            Pos p = unten.plus(0, dy, 0);
            huelle.remove(p);
            durchgaenge.add(p);
        }
    }

    /** Fenster in den Außenwänden: zwei Blöcke hoch, dahinter Himmel und Hecke. */
    private void fenster(Raum r, Box b) {
        if (r == Raum.KELLER) return;
        int unten = r == Raum.OBEN ? b.y1() + 1 : 2;
        for (Seite s : Seite.values()) {
            if (!aussen(r, s)) continue;
            for (int o : versatz(r, s, (b.x2() - b.x1()) / 2)) {
                for (int dy = 0; dy < 2; dy++) {
                    int y = unten + dy;
                    String ausblick = dy == 0 ? HECKE : HIMMEL;
                    switch (s) {
                        case NORD -> {
                            setzen(new Pos(b.mitteX() + o, y, b.z1() - 1), r, Teil.FENSTER, SCHEIBE_OW);
                            setzen(new Pos(b.mitteX() + o, y, b.z1() - 2), r, Teil.AUSSICHT, ausblick);
                        }
                        case SUED -> {
                            setzen(new Pos(b.mitteX() + o, y, b.z2() + 1), r, Teil.FENSTER, SCHEIBE_OW);
                            setzen(new Pos(b.mitteX() + o, y, b.z2() + 2), r, Teil.AUSSICHT, ausblick);
                        }
                        case WEST -> {
                            setzen(new Pos(b.x1() - 1, y, b.mitteZ() + o), r, Teil.FENSTER, SCHEIBE_NS);
                            setzen(new Pos(b.x1() - 2, y, b.mitteZ() + o), r, Teil.AUSSICHT, ausblick);
                        }
                        case OST -> {
                            setzen(new Pos(b.x2() + 1, y, b.mitteZ() + o), r, Teil.FENSTER, SCHEIBE_NS);
                            setzen(new Pos(b.x2() + 2, y, b.mitteZ() + o), r, Teil.AUSSICHT, ausblick);
                        }
                    }
                }
            }
        }
    }

    /** Liegt diese Wand eines Zimmers außen (nicht an einem anderen Zimmer)? */
    private boolean aussen(Raum r, Seite s) {
        return switch (r) {
            case HAUPT -> switch (s) {
                case NORD -> !raeume.containsKey(Raum.HINTEN);
                case WEST -> !raeume.containsKey(Raum.LINKS);
                case OST -> !raeume.containsKey(Raum.RECHTS);
                case SUED -> true;
            };
            case HINTEN -> s != Seite.SUED;
            case LINKS -> s != Seite.OST;
            case RECHTS -> s != Seite.WEST;
            case OBEN -> true;
            case KELLER -> false;
        };
    }

    /** Wo in einer Wand die Fenster sitzen (Versatz von der Wandmitte); h = halbe Innenbreite. */
    private static int[] versatz(Raum r, Seite s, int h) {
        if (r == Raum.HAUPT && s == Seite.SUED) {
            // Mitte: Tür, ±2: Lagerfässer
            return h <= 3 ? new int[0] : new int[]{-(h - 1), h - 1};
        }
        if (h <= 3) return new int[]{0};
        if (h == 4) return new int[]{-2, 2};
        return new int[]{-3, 3};
    }

    private void licht(Box b) {
        int h = (b.x2() - b.x1()) / 2;
        int y = b.y2();
        if (h <= 3) {
            lichter.add(new Pos(b.mitteX(), y, b.mitteZ()));
            return;
        }
        int d = h == 4 ? 2 : 3;
        for (int dx : new int[]{-d, d}) {
            for (int dz : new int[]{-d, d}) lichter.add(new Pos(b.mitteX() + dx, y, b.mitteZ() + dz));
        }
    }

    private void setzen(Pos p, Raum r, Teil t, String block) {
        huelle.put(p, new Stein(p, r, t, block));
    }

    // ---- Abfragen ----------------------------------------------------------------------------------

    public Hausstufe stufe() {
        return stufe;
    }

    /** Die Zimmer dieser Stufe mit ihrem Luftraum. */
    public Map<Raum, Box> raeume() {
        return Collections.unmodifiableMap(raeume);
    }

    /** Alle Blöcke der Hülle. */
    public Map<Pos, Stein> huelle() {
        return Collections.unmodifiableMap(huelle);
    }

    public Optional<Stein> stein(int x, int y, int z) {
        return Optional.ofNullable(huelle.get(new Pos(x, y, z)));
    }

    /** Freier Platz zum Einrichten (Luft in einem Zimmer oder ein Durchgang, keine Hülle)? */
    public boolean frei(int x, int y, int z) {
        Pos p = new Pos(x, y, z);
        if (huelle.containsKey(p)) return false;
        if (durchgaenge.contains(p)) return true;
        for (Box b : raeume.values()) {
            if (b.enthaelt(x, y, z)) return true;
        }
        return false;
    }

    /** Gehört der Ort zum Haus (Hülle oder frei)? */
    public boolean imHaus(int x, int y, int z) {
        return huelle.containsKey(new Pos(x, y, z)) || frei(x, y, z);
    }

    /** In welchem Zimmer liegt dieser freie Platz? Durchgänge zählen zum Hauptzimmer. */
    public Optional<Raum> raumBei(int x, int y, int z) {
        for (Map.Entry<Raum, Box> e : raeume.entrySet()) {
            if (e.getValue().enthaelt(x, y, z)) return Optional.of(e.getKey());
        }
        return durchgaenge.contains(new Pos(x, y, z)) ? Optional.of(Raum.HAUPT) : Optional.empty();
    }

    /**
     * Zu welchem gestaltbaren Teil eines Zimmers gehört ein Hüllenblock? (Eine gemeinsame Wand gehört
     * zu beiden Zimmern.) Leer, wenn der Block nicht zu diesem Zimmer gehört oder fest ist.
     */
    public Optional<Teil> gestaltbarerTeil(Raum r, int x, int y, int z) {
        Box b = raeume.get(r);
        Stein s = huelle.get(new Pos(x, y, z));
        if (b == null || s == null || !s.teil().gestaltbar()) return Optional.empty();
        boolean innenXZ = b.enthaeltXZ(x, z);
        if (innenXZ && y == b.y1() - 1) return Optional.of(Teil.BODEN);
        if (innenXZ && y == b.y2() + 1) return Optional.of(Teil.DECKE);
        boolean ring = (x == b.x1() - 1 || x == b.x2() + 1) && z >= b.z1() - 1 && z <= b.z2() + 1
                || (z == b.z1() - 1 || z == b.z2() + 1) && x >= b.x1() - 1 && x <= b.x2() + 1;
        if (ring && y >= b.y1() && y <= b.y2()) return Optional.of(Teil.WAND);
        return Optional.empty();
    }

    /** Alle Hüllenblöcke eines gestaltbaren Teils eines Zimmers (für Tapete, Boden und Decke). */
    public List<Pos> teile(Raum r, Teil teil) {
        List<Pos> out = new ArrayList<>();
        for (Stein s : huelle.values()) {
            Pos p = s.pos();
            if (gestaltbarerTeil(r, p.x(), p.y(), p.z()).filter(t -> t == teil).isPresent()) out.add(p);
        }
        return out;
    }

    /** Unsichtbare Lichtblöcke unter der Decke (nur dort setzen, wo Luft ist). */
    public List<Pos> lichter() {
        return Collections.unmodifiableList(lichter);
    }

    /** Die Lagerfässer neben der Tür. */
    public List<Pos> lager() {
        return Collections.unmodifiableList(lager);
    }

    /** Durchgänge zwischen den Zimmern. */
    public List<Pos> durchgaenge() {
        return Collections.unmodifiableList(durchgaenge);
    }

    /** Wo man beim Hereinkommen steht: vor der Tür, Blick ins Zimmer (nach Norden). */
    public Pos eingang() {
        return new Pos(0, 1, stufe.haupt());
    }

    /** Die Tür nach draußen (unterer Teil). */
    public Pos tuer() {
        return new Pos(0, 1, stufe.haupt() + 1);
    }

    /** Welche Zimmer kommen von einer Stufe zur nächsten dazu? */
    public static Set<Raum> neueRaeume(Hausstufe von, Hausstufe nach) {
        Set<Raum> neu = EnumSet.noneOf(Raum.class);
        neu.addAll(nach.raeume());
        neu.removeAll(von.raeume());
        return neu;
    }
}
