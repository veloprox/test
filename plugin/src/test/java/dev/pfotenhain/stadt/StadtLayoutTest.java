package dev.pfotenhain.stadt;

import dev.pfotenhain.haus.Fassade;
import dev.pfotenhain.haus.Hausstufe;
import dev.pfotenhain.natur.Kreatur;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StadtLayoutTest {

    private static final long[] SEEDS = {1L, 42L, 20261207L, -7L, 123456789L, 99L, 7777L, 31337L};

    @Test
    void sameSeedSameTown() {
        StadtLayout a = StadtLayout.erzeugen(42);
        StadtLayout b = StadtLayout.erzeugen(42);
        for (int z = -StadtLayout.R; z < StadtLayout.R; z += 3) {
            for (int x = -StadtLayout.R; x < StadtLayout.R; x += 3) {
                assertEquals(a.feld(x, z), b.feld(x, z));
                assertEquals(a.hoehe(x, z), b.hoehe(x, z));
                assertEquals(a.stuecke(x, z), b.stuecke(x, z));
            }
        }
        assertEquals(a.baeume(), b.baeume());
        assertEquals(a.haus(), b.haus());
        assertEquals(a.grabstellen(LocalDate.of(2026, 12, 7), 4), b.grabstellen(LocalDate.of(2026, 12, 7), 4));
    }

    @Test
    void differentSeedsDifferentTowns() {
        StadtLayout a = StadtLayout.erzeugen(1);
        StadtLayout b = StadtLayout.erzeugen(2);
        assertNotEquals(a.baeume(), b.baeume());
    }

    @Test
    void everyTownHasItsFeatures() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            String s = "Seed " + seed;
            assertEquals(2, l.bruecken().size(), s + ": Brücken");
            assertEquals(4, l.rampen().size(), s + ": Rampen");
            assertTrue(l.teiche().size() >= 2, s + ": Teiche");
            assertTrue(l.baeume().size() > 60, s + ": Bäume " + l.baeume().size());
            assertTrue(l.blumen() > 30, s + ": Blumen");
            // Haus: ebenes Grundstück ohne Wasser
            StadtLayout.Punkt h = l.haus();
            for (int dz = -StadtLayout.HAUS_RAND; dz <= StadtLayout.HAUS_RAND; dz++) {
                for (int dx = -StadtLayout.HAUS_RAND; dx <= StadtLayout.HAUS_RAND; dx++) {
                    assertEquals(StadtLayout.Feld.GRAS, l.feld(h.x() + dx, h.z() + dz), s + ": Hausgrundstück");
                    assertEquals(StadtLayout.BODEN, l.hoehe(h.x() + dx, h.z() + dz), s + ": Hausgrundstück eben");
                }
            }
            // Platz, Ankunft und Haustür liegen trocken in der Stadt
            for (StadtLayout.Punkt p : List.of(l.platz(), l.ankunft(), l.hausTuer())) {
                assertFalse(l.feld(p.x(), p.z()).nass(), s + ": trocken " + p);
                assertTrue(StadtLayout.inStadt(p.x(), p.z()), s + ": in der Stadt " + p);
            }
            // Zwei Wasserfälle mit fallendem Wasser
            assertTrue(hatFallendesWasser(l, l.wasserfallZ()), s + ": Wasserfall an der Anhöhe");
            assertTrue(hatFallendesWasser(l, l.muendung().z()), s + ": Wasserfall am Strand");
            // Gewässerarten für die Angel
            assertEquals(Kreatur.Ort.TEICH, l.gewaesser(l.quelle().x(), l.quelle().z()).orElseThrow(), s);
            assertEquals(Kreatur.Ort.MEER, l.gewaesser(0, 80).orElseThrow(), s);
            StadtLayout.Punkt t = l.teiche().getFirst();
            assertEquals(Kreatur.Ort.TEICH, l.gewaesser(t.x(), t.z()).orElseThrow(), s);
        }
    }

    @Test
    void riverRunsFromSpringToTheSea() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            // Breitensuche über Wasserfelder von der Quelle aus: das Meer muss erreichbar sein
            ArrayDeque<StadtLayout.Punkt> offen = new ArrayDeque<>();
            Set<StadtLayout.Punkt> gesehen = new HashSet<>();
            offen.add(l.quelle());
            boolean meer = false;
            while (!offen.isEmpty() && !meer) {
                StadtLayout.Punkt p = offen.poll();
                if (!gesehen.add(p)) continue;
                if (l.feld(p.x(), p.z()) == StadtLayout.Feld.MEER) meer = true;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int x = p.x() + d[0];
                    int z = p.z() + d[1];
                    if (StadtLayout.imBereich(x, z) && l.feld(x, z).nass()) offen.add(new StadtLayout.Punkt(x, z));
                }
            }
            assertTrue(meer, "Seed " + seed + ": Fluss erreicht das Meer nicht");
        }
    }

    @Test
    void walkableFromStationToHouseAndBeach() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            Set<StadtLayout.Punkt> erreicht = laufen(l, l.ankunft());
            assertTrue(erreicht.contains(l.hausTuer()), "Seed " + seed + ": Haus nicht zu Fuß erreichbar");
            // Auch vor der Tür des größten Hauses (sie rückt mit jedem Ausbau nach vorn)
            StadtLayout.Punkt gross = new StadtLayout.Punkt(l.haus().x(),
                    l.haus().z() + Fassade.tuerZ(Hausstufe.KELLER) + 2);
            assertTrue(erreicht.contains(gross), "Seed " + seed + ": Tür des großen Hauses nicht erreichbar");
            assertTrue(erreicht.contains(l.platz()) || erreicht.contains(new StadtLayout.Punkt(0, l.platz().z() + 4)),
                    "Seed " + seed + ": Platz nicht erreichbar");
            boolean strand = erreicht.stream().anyMatch(p -> l.feld(p.x(), p.z()) == StadtLayout.Feld.SAND);
            assertTrue(strand, "Seed " + seed + ": Strand nicht erreichbar");
        }
    }

    @Test
    void digSpotsChangeDailyAndStayOnGrass() {
        StadtLayout l = StadtLayout.erzeugen(20261207L);
        List<StadtLayout.Punkt> heute = l.grabstellen(LocalDate.of(2026, 12, 7), 4);
        List<StadtLayout.Punkt> morgen = l.grabstellen(LocalDate.of(2026, 12, 8), 4);
        assertEquals(4, heute.size());
        assertNotEquals(heute, morgen);
        for (StadtLayout.Punkt p : heute) {
            assertEquals(StadtLayout.Feld.GRAS, l.feld(p.x(), p.z()));
            assertFalse(l.reserviert(p.x(), p.z()));
        }
    }

    @Test
    void everyBlockIsKnownInAdvance() {
        Set<String> bekannt = new HashSet<>(StadtLayout.alleBloecke());
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            for (int z = -StadtLayout.R; z < StadtLayout.R; z++) {
                for (int x = -StadtLayout.R; x < StadtLayout.R; x++) {
                    for (StadtLayout.Stueck s : l.stuecke(x, z)) {
                        assertTrue(bekannt.contains(s.block()), "unbekannter Block " + s.block());
                    }
                }
            }
        }
    }

    @Test
    void writesPreviewMaps() throws IOException {
        File dir = new File("build/stadt");
        dir.mkdirs();
        for (long seed : SEEDS) {
            ImageIO.write(karte(StadtLayout.erzeugen(seed), 3), "png", new File(dir, "stadt-" + seed + ".png"));
        }
    }

    // ---- Hilfen -------------------------------------------------------------------------------------

    private static boolean hatFallendesWasser(StadtLayout l, int z) {
        for (int x = -StadtLayout.HALB; x <= StadtLayout.HALB; x++) {
            for (StadtLayout.Stueck s : l.stuecke(x, z)) {
                if (s.block().equals("minecraft:water[level=8]")) return true;
            }
        }
        return false;
    }

    /** Flutfüllung über begehbare Felder: Schritte bis 1 Block, Rampen und Brücken eingeschlossen. */
    private static Set<StadtLayout.Punkt> laufen(StadtLayout l, StadtLayout.Punkt start) {
        Set<StadtLayout.Punkt> gesehen = new HashSet<>();
        ArrayDeque<StadtLayout.Punkt> offen = new ArrayDeque<>();
        offen.add(start);
        while (!offen.isEmpty()) {
            StadtLayout.Punkt p = offen.poll();
            if (!gesehen.add(p)) continue;
            int h = stand(l, p.x(), p.z());
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = p.x() + d[0];
                int z = p.z() + d[1];
                if (!StadtLayout.inStadt(x, z) || Math.abs(x) > StadtLayout.HALB) continue;
                int h2 = stand(l, x, z);
                if (h2 == Integer.MIN_VALUE || Math.abs(h2 - h) > 1) continue;
                offen.add(new StadtLayout.Punkt(x, z));
            }
        }
        return gesehen;
    }

    /** Standhöhe in halben Blöcken mal zwei gerechnet als ganze Blöcke; MIN_VALUE = nicht begehbar. */
    private static int stand(StadtLayout l, int x, int z) {
        int top = l.hoehe(x, z);
        boolean treppe = false;
        for (StadtLayout.Stueck s : l.stuecke(x, z)) {
            if (s.block().contains("planks")) top = Math.max(top, s.y());
            if (s.block().contains("stairs") && l.feld(x, z) == StadtLayout.Feld.RAMPE) {
                top = s.y();
                treppe = true;
            }
            if (s.block().contains("fence") || s.block().contains("lantern")) return Integer.MIN_VALUE;
        }
        if (!treppe && l.feld(x, z).nass() && top == l.hoehe(x, z)) return Integer.MIN_VALUE;
        return top;
    }

    static BufferedImage karte(StadtLayout l, int px) {
        int n = 2 * StadtLayout.R;
        BufferedImage img = new BufferedImage(n * px, n * px, BufferedImage.TYPE_INT_RGB);
        for (int z = -StadtLayout.R; z < StadtLayout.R; z++) {
            for (int x = -StadtLayout.R; x < StadtLayout.R; x++) {
                int rgb = farbe(l, x, z);
                for (int dy = 0; dy < px; dy++) {
                    for (int dx = 0; dx < px; dx++) {
                        img.setRGB((x + StadtLayout.R) * px + dx, (z + StadtLayout.R) * px + dy, rgb);
                    }
                }
            }
        }
        for (StadtLayout.Baum b : l.baeume()) {
            int r = b.art() == StadtLayout.Baumart.GROSSE_EICHE ? 3 : 1;
            int c = switch (b.art()) {
                case BIRKE -> 0xC8D8A0;
                case KIRSCHE -> 0xF0A0C8;
                case AZALEE -> 0x9AC060;
                case FICHTE, HOHE_FICHTE -> 0x2E5A38;
                case DUNKELEICHE -> 0x2A4A20;
                default -> 0x3E7A2E;
            };
            punkt(img, b.x(), b.z(), r, c, px);
        }
        StadtLayout.Punkt h = l.haus();
        for (int dz = -3; dz <= 3; dz++) {
            for (int dx = -3; dx <= 3; dx++) punkt(img, h.x() + dx, h.z() + dz, 0, 0xC0503A, px);
        }
        for (StadtLayout.Punkt g : l.grundstuecke()) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dx = -2; dx <= 2; dx++) punkt(img, g.x() + dx, g.z() + dz, 0, 0xE0A040, px);
            }
        }
        for (StadtLayout.Punkt g : l.grabstellen(LocalDate.of(2026, 12, 7), 4)) punkt(img, g.x(), g.z(), 1, 0x6A4020, px);
        int gr = StadtLayout.GRENZE;
        for (int k = -gr; k <= gr; k++) {
            punkt(img, k, -gr, 0, 0xFFFFFF, px);
            punkt(img, k, gr, 0, 0xFFFFFF, px);
            punkt(img, -gr, k, 0, 0xFFFFFF, px);
            punkt(img, gr, k, 0, 0xFFFFFF, px);
        }
        return img;
    }

    private static void punkt(BufferedImage img, int x, int z, int r, int rgb, int px) {
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                if (dx * dx + dz * dz > r * r + r) continue;
                int ix = x + dx + StadtLayout.R;
                int iz = z + dz + StadtLayout.R;
                if (ix < 0 || iz < 0 || ix >= 2 * StadtLayout.R || iz >= 2 * StadtLayout.R) continue;
                for (int a = 0; a < px; a++) {
                    for (int b = 0; b < px; b++) img.setRGB(ix * px + a, iz * px + b, rgb);
                }
            }
        }
    }

    private static int farbe(StadtLayout l, int x, int z) {
        List<StadtLayout.Stueck> st = l.stuecke(x, z);
        for (StadtLayout.Stueck s : st) {
            if (s.block().contains("water[level=8]")) return 0xD8F0FF;
            if (s.block().contains("planks")) return 0x8A6038;
            if (s.block().contains("stairs") && l.feld(x, z) == StadtLayout.Feld.RAMPE) return 0x9A9488;
            if (s.block().contains("rail")) return 0x6A5A4A;
            if (s.block().contains("lantern") || s.block().contains("fence")) return 0x4A3018;
        }
        int base = switch (l.feld(x, z)) {
            case GRAS -> l.hoehe(x, z) >= StadtLayout.OBEN ? 0x7CB84E : 0x8CC85A;
            case WALD -> 0x5E9A44;
            case SAND -> 0xE8D8A0;
            case PLATZ -> switch (l.oben(x, z)) {
                case ZIEGEL -> 0xA05040;
                case PFAD -> 0xB89A60;
                default -> 0x8A6A50;
            };
            case BAHNSTEIG -> 0xB0B0A8;
            case GLEIS -> 0x8A8070;
            case RAMPE -> 0x9A9488;
            case FLUSS -> 0x4AA0D8;
            case TEICH -> 0x3A88C8;
            case MEER -> 0x2A70B8;
        };
        boolean st0 = !st.isEmpty() && st.stream().anyMatch(s -> s.y() == l.hoehe(x, z) + 1 && s.block().startsWith("minecraft:")
                && !s.block().contains("water") && !s.block().contains("stairs") && !s.block().contains("fence"));
        if (st0 && l.feld(x, z) == StadtLayout.Feld.GRAS) base = 0xF0D040;
        // Schattierung nach Höhe und Kanten
        int h = l.oberflaeche(x, z);
        double licht = 1 + (h - StadtLayout.BODEN) * 0.012;
        if (StadtLayout.imBereich(x - 1, z - 1)) {
            int hn = l.oberflaeche(x - 1, z - 1);
            if (hn > h) licht -= 0.18;
            if (hn < h) licht += 0.10;
        }
        int r = clamp((int) (((base >> 16) & 255) * licht));
        int g = clamp((int) (((base >> 8) & 255) * licht));
        int b = clamp((int) ((base & 255) * licht));
        return (r << 16) | (g << 8) | b;
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    /**
     * Städte von vor 1.1 (Fassung 1) müssen für immer genau so entstehen wie damals, sonst passen
     * neue Chunks nicht mehr zu den alten. Die Fingerabdrücke stammen aus dem Generator von 1.0.
     */
    @Test
    void version1TownsNeverChange() {
        long[] seeds = {1L, 42L, -7L, 20261207L};
        long[] damals = {1827987943806776016L, -7457070004656766973L, 2700994696439901429L, 995296159340427170L};
        long[] heute = new long[seeds.length];
        for (int i = 0; i < seeds.length; i++) heute[i] = fingerabdruck(StadtLayout.erzeugen(seeds[i], StadtLayout.ALTE_FASSUNG));
        assertEquals(java.util.Arrays.toString(damals), java.util.Arrays.toString(heute));
    }

    @Test
    void newTownsLeaveThePlazaCentreForTheFoundingTree() {
        for (long seed : SEEDS) {
            StadtLayout alt = StadtLayout.erzeugen(seed, StadtLayout.ALTE_FASSUNG);
            StadtLayout neu = StadtLayout.erzeugen(seed);
            assertEquals(StadtLayout.FASSUNG, neu.fassung());
            assertNull(alt.gruendungsbaum());
            assertEquals(neu.platz(), neu.gruendungsbaum());
            int pz = alt.platz().z();
            assertTrue(alt.baeume().contains(new StadtLayout.Baum(0, pz, StadtLayout.Baumart.GROSSE_EICHE)), "alte Eiche");
            assertFalse(neu.baeume().stream().anyMatch(b -> Math.abs(b.x()) <= 3 && Math.abs(b.z() - pz) <= 3),
                    "kein Baum aus dem Generator, wo der Gründungsbaum wächst");
            // Bewohner laufen um den Gründungsbaum herum wie früher um die Eiche
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) assertFalse(neu.begehbar(dx, pz + dz), "Stamm " + dx + "," + dz);
            }
        }
    }

    /** Alles, was der Generator baut, als eine Zahl. */
    static long fingerabdruck(StadtLayout l) {
        long h = 1469598103934665603L;
        for (int z = -StadtLayout.R; z < StadtLayout.R; z++) {
            for (int x = -StadtLayout.R; x < StadtLayout.R; x++) {
                h = misch(h, l.feld(x, z).ordinal());
                h = misch(h, l.hoehe(x, z));
                h = misch(h, l.wasser(x, z));
                h = misch(h, l.oben(x, z).ordinal());
                h = misch(h, l.unter(x, z).ordinal());
                h = misch(h, l.stuecke(x, z).hashCode());
                h = misch(h, l.begehbar(x, z) ? 1 : 0);
            }
        }
        for (StadtLayout.Baum b : l.baeume()) {
            h = misch(h, b.x());
            h = misch(h, b.z());
            h = misch(h, b.art().ordinal()); // nicht hashCode: der ist bei Enums in jedem Lauf anders
        }
        h = misch(h, l.bruecken().hashCode());
        h = misch(h, l.rampen().hashCode());
        h = misch(h, l.teiche().hashCode());
        h = misch(h, l.grundstuecke().hashCode());
        h = misch(h, l.haus().hashCode());
        h = misch(h, l.platz().hashCode());
        h = misch(h, l.quelle().hashCode());
        h = misch(h, l.schatzstellen().hashCode());
        return h;
    }

    private static long misch(long h, long v) {
        h ^= v;
        h *= 1099511628211L;
        return h ^ (h >>> 29);
    }
}
