package dev.pfotenhain.stadt;

import dev.pfotenhain.haus.Fassade;
import dev.pfotenhain.haus.Hausstufe;
import dev.pfotenhain.natur.Kreatur;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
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
    void newTownsGrowGrovesAndMeadowsInsteadOfScatteredTrees() {
        int alt = 0;
        int neu = 0;
        int inGruppen = 0;
        for (long seed : SEEDS) {
            StadtLayout a = StadtLayout.erzeugen(seed, StadtLayout.ALTE_FASSUNG);
            StadtLayout n = StadtLayout.erzeugen(seed);
            List<StadtLayout.Baum> imOrtAlt = imOrt(a);
            List<StadtLayout.Baum> imOrtNeu = imOrt(n);
            alt += imOrtAlt.size();
            neu += imOrtNeu.size();
            // im Hain: mindestens zwei andere Bäume in der Nähe
            for (StadtLayout.Baum b : imOrtNeu) {
                long nachbarn = imOrtNeu.stream().filter(c -> c != b && Math.hypot(c.x() - b.x(), c.z() - b.z()) < 8).count();
                if (nachbarn >= 2) inGruppen++;
            }
            int gras = 0;
            int bewachsen = 0;
            for (int z = StadtLayout.NORD + 4; z < 40; z++) {
                for (int x = -StadtLayout.HALB + 2; x <= StadtLayout.HALB - 2; x++) {
                    if (n.feld(x, z) != StadtLayout.Feld.GRAS || n.reserviert(x, z)) continue;
                    gras++;
                    if (!n.stuecke(x, z).isEmpty()) bewachsen++;
                }
            }
            assertTrue(bewachsen > gras / 8, "Seed " + seed + ": zu kahle Wiesen (" + bewachsen + " von " + gras + ")");
        }
        System.out.println("Bäume im Ort: Fassung 1 " + alt + ", Fassung 2 " + neu + ", davon in Gruppen " + inGruppen);
        assertTrue(neu < alt * 3 / 4, "neue Städte haben nicht weniger Bäume im Ort: " + neu + " gegen " + alt);
        assertTrue(inGruppen > neu * 7 / 10, "zu viele Bäume stehen einzeln: " + inGruppen + " von " + neu);
    }

    /** Der Stadtbericht gibt einer neuen Stadt so genau drei Pfoten, wie früher (siehe StadtberichtTest). */
    @Test
    void newTownsAlwaysHaveAboutTheSameNumberOfTreesAndFlowers() {
        for (long seed = 1; seed <= 150; seed++) {
            StadtLayout l = StadtLayout.erzeugen(seed * 104729);
            int baeume = imOrt(l).size();
            String s = "Seed " + seed * 104729;
            assertTrue(baeume >= StadtLayout.BAEUME_MIN && baeume <= StadtLayout.BAEUME_MAX, s + ": " + baeume + " Bäume im Ort");
            assertTrue(l.blumen() >= StadtLayout.BLUMEN_MIN, s + ": nur " + l.blumen() + " Blumen");
            for (StadtLayout.Baum b : l.baeume()) {
                boolean imKern = b.x() >= -StadtLayout.HALB && b.x() <= StadtLayout.HALB && b.z() >= StadtLayout.NORD && b.z() <= 60;
                assertEquals(l.feld(b.x(), b.z()) == StadtLayout.Feld.GRAS, imKern, s + ": Baum " + b);
            }
        }
    }

    @Test
    void trampledPathsLeadFromThePlazaToEverything() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            Set<StadtLayout.Punkt> netz = pfadnetz(l);
            String s = "Seed " + seed;
            assertTrue(netz.contains(new StadtLayout.Punkt(l.haus().x(), l.haus().z() + 4)), s + ": bis vor die Haustür");
            for (int i = 0; i < l.grundstuecke().size(); i++) {
                assertTrue(netz.contains(l.grundstueckTuer(i)), s + ": zum Grundstück " + i);
            }
            assertTrue(netz.contains(new StadtLayout.Punkt(0, StadtLayout.GLEIS + 6)), s + ": zum Bahnsteig");
            for (StadtLayout.Bruecke b : l.bruecken()) {
                assertTrue(netz.contains(new StadtLayout.Punkt(b.x1() - 1, b.z())), s + ": zur Brücke bei " + b);
                assertTrue(netz.contains(new StadtLayout.Punkt(b.x2() + 1, b.z())), s + ": über die Brücke bei " + b);
            }
            for (StadtLayout.Rampe r : l.rampen()) {
                assertTrue(netz.contains(new StadtLayout.Punkt(r.x(), r.z() - 1)), s + ": zur Rampe bei " + r);
            }
            // Pfade liegen auf Wiese, nie unter Steinen oder Stämmen
            for (StadtLayout.Punkt p : netz) {
                if (l.oben(p.x(), p.z()) != StadtLayout.Boden.PFAD || l.feld(p.x(), p.z()) != StadtLayout.Feld.GRAS) continue;
                assertTrue(l.stuecke(p.x(), p.z()).isEmpty(), s + ": auf dem Pfad steht etwas bei " + p);
            }
        }
        // alte Städte bekommen keine Pfade
        StadtLayout alt = StadtLayout.erzeugen(SEEDS[0], StadtLayout.ALTE_FASSUNG);
        for (int z = -StadtLayout.R; z < StadtLayout.R; z++) {
            for (int x = -StadtLayout.R; x < StadtLayout.R; x++) {
                if (alt.feld(x, z) == StadtLayout.Feld.GRAS) assertEquals(StadtLayout.Boden.GRAS, alt.oben(x, z));
            }
        }
    }

    @Test
    void stonesAndLogsBlockTheWayButKeepClearOfTheTown() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            int steine = 0;
            for (int z = -StadtLayout.R; z < StadtLayout.R; z++) {
                for (int x = -StadtLayout.R; x < StadtLayout.R; x++) {
                    int h = l.hoehe(x, z);
                    boolean fest = l.stuecke(x, z).stream().anyMatch(st -> st.y() == h + 1 && hindernis(st.block()));
                    if (!fest) continue;
                    steine++;
                    String s = "Seed " + seed + " bei " + x + "," + z;
                    assertFalse(l.begehbar(x, z), s + ": Bewohner liefen durch " + l.stuecke(x, z));
                    assertFalse(l.reserviert(x, z), s + ": auf reserviertem Grund");
                    assertTrue(l.platz().abstand(x, z) > 20, s + ": zu nah am Platz");
                    assertTrue(l.grundstueckBei(x, z) < 0, s + ": auf einem Grundstück");
                    assertTrue(l.haus().abstand(x, z) > 12, s + ": zu nah am Haus");
                }
            }
            assertTrue(steine > 20, "Seed " + seed + ": nur " + steine + " Felder mit Steinen, Stämmen und Sträuchern");
        }
    }

    @Test
    void tallPlantsHaveBothHalvesAndWaterPlantsSitInWater() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            int seerosen = 0;
            int seegras = 0;
            for (int z = -StadtLayout.R; z < StadtLayout.R; z++) {
                for (int x = -StadtLayout.R; x < StadtLayout.R; x++) {
                    List<StadtLayout.Stueck> st = l.stuecke(x, z);
                    String s = "Seed " + seed + " bei " + x + "," + z + ": " + st;
                    for (StadtLayout.Stueck t : st) {
                        String b = t.block();
                        if (b.endsWith("[half=lower]")) {
                            String oben = b.replace("lower", "upper");
                            assertTrue(st.contains(new StadtLayout.Stueck(t.y() + 1, oben)), s);
                        }
                        if (b.endsWith("[half=upper]")) {
                            assertTrue(st.contains(new StadtLayout.Stueck(t.y() - 1, b.replace("upper", "lower"))), s);
                        }
                        if (b.contains("seagrass")) {
                            seegras++;
                            assertTrue(l.feld(x, z).nass() && t.y() > l.hoehe(x, z) && t.y() <= l.wasser(x, z), s);
                        }
                        if (b.equals("minecraft:lily_pad")) {
                            seerosen++;
                            assertEquals(StadtLayout.Feld.TEICH, l.feld(x, z), s);
                            assertEquals(l.wasser(x, z) + 1, t.y(), s);
                        }
                        if (StadtLayout.istPflanze(b) && !b.contains("upper")) {
                            assertEquals(l.hoehe(x, z) + 1, t.y(), s + ": Pflanze schwebt");
                            assertFalse(l.feld(x, z).nass(), s + ": Pflanze im Wasser");
                        }
                    }
                }
            }
            assertTrue(seerosen > 0 && seegras > 100, "Seed " + seed + ": Seerosen " + seerosen + ", Seegras " + seegras);
        }
    }

    @Test
    void plantsMayBeBuiltOverButStonesNot() {
        for (String b : List.of("minecraft:poppy", "minecraft:short_grass", "minecraft:tall_grass[half=lower]",
                "minecraft:leaf_litter[facing=north,segment_amount=3]", "minecraft:pink_petals[facing=east,flower_amount=2]",
                "minecraft:wildflowers[facing=south,flower_amount=4]", "minecraft:fern", "minecraft:firefly_bush",
                "minecraft:brown_mushroom", "minecraft:lilac[half=upper]")) {
            assertTrue(StadtLayout.istPflanze(b), b);
        }
        for (String b : List.of("minecraft:mossy_cobblestone", "minecraft:oak_log[axis=x]", "minecraft:azalea",
                "minecraft:spruce_fence", "minecraft:lantern[hanging=false]", "minecraft:moss_carpet", "minecraft:lily_pad")) {
            assertFalse(StadtLayout.istPflanze(b), b);
        }
    }

    /** Jeder Block, den ein Plan setzen kann, existiert, und seine Zustände passen zu ihm. */
    @Test
    void everyBlockIsARealBlockWithRealStates() {
        List<String> fehler = new java.util.ArrayList<>();
        for (String id : StadtLayout.alleBloecke()) {
            if (!id.matches("minecraft:[a-z_]+(\\[[a-z_]+=[a-z0-9_]+(,[a-z_]+=[a-z0-9_]+)*])?")) {
                fehler.add(id + ": Schreibweise");
                continue;
            }
            String name = id.contains("[") ? id.substring(10, id.indexOf('[')) : id.substring(10);
            if (org.bukkit.Material.matchMaterial(name) == null) fehler.add(id + ": gibt es nicht");
            if (!id.contains("[")) continue;
            for (String kv : id.substring(id.indexOf('[') + 1, id.length() - 1).split(",")) {
                String[] t = kv.split("=");
                Set<String> werte = zustaende(name, t[0]);
                if (werte == null) fehler.add(id + ": " + name + " hat kein " + t[0]);
                else if (!werte.contains(t[1])) fehler.add(id + ": " + t[0] + "=" + t[1] + " gibt es nicht");
            }
        }
        assertEquals(List.of(), fehler);
    }

    private static Set<String> zustaende(String name, String k) {
        Set<String> richtung = Set.of("north", "east", "south", "west");
        Set<String> eins4 = Set.of("1", "2", "3", "4");
        return switch (name) {
            case "leaf_litter" -> k.equals("facing") ? richtung : k.equals("segment_amount") ? eins4 : null;
            case "pink_petals", "wildflowers" -> k.equals("facing") ? richtung : k.equals("flower_amount") ? eins4 : null;
            case "tall_grass", "large_fern", "tall_seagrass", "lilac", "peony", "rose_bush" ->
                    k.equals("half") ? Set.of("upper", "lower") : null;
            case "oak_log", "birch_log", "spruce_log", "dark_oak_log", "cherry_log" -> k.equals("axis") ? Set.of("x", "y", "z") : null;
            case "spruce_stairs", "sandstone_stairs", "mossy_cobblestone_stairs" -> k.equals("facing") ? richtung : null;
            case "spruce_fence" -> richtung.contains(k) ? Set.of("true", "false") : null;
            case "lantern" -> k.equals("hanging") ? Set.of("true", "false") : null;
            case "rail" -> k.equals("shape") ? Set.of("north_south", "east_west") : null;
            case "water" -> k.equals("level") ? Set.of("0", "1", "2", "3", "4", "5", "6", "7", "8") : null;
            default -> null;
        };
    }

    private static boolean hindernis(String block) {
        if (block.contains("_stairs")) return false;
        return block.contains("_log") || block.contains("cobblestone") || block.contains("andesite")
                || block.equals("minecraft:stone") || block.contains("tuff") || block.contains("azalea");
    }

    /** Bäume, deren Stamm im Ort steht (auf Wiese, nicht im Wald ringsum). */
    private static List<StadtLayout.Baum> imOrt(StadtLayout l) {
        return l.baeume().stream().filter(b -> l.feld(b.x(), b.z()) == StadtLayout.Feld.GRAS).toList();
    }

    /** Alle Felder, die man vom Dorfplatz aus über Pfade, Brücken und Rampen erreicht (auch schräg). */
    private static Set<StadtLayout.Punkt> pfadnetz(StadtLayout l) {
        Set<StadtLayout.Punkt> gesehen = new HashSet<>();
        ArrayDeque<StadtLayout.Punkt> offen = new ArrayDeque<>();
        offen.add(new StadtLayout.Punkt(0, l.platz().z() + 5));
        while (!offen.isEmpty()) {
            StadtLayout.Punkt p = offen.poll();
            if (!gesehen.add(p)) continue;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int x = p.x() + dx;
                    int z = p.z() + dz;
                    if (StadtLayout.imBereich(x, z) && verbindet(l, x, z)) offen.add(new StadtLayout.Punkt(x, z));
                }
            }
        }
        return gesehen;
    }

    private static boolean verbindet(StadtLayout l, int x, int z) {
        StadtLayout.Feld f = l.feld(x, z);
        if (f == StadtLayout.Feld.PLATZ || f == StadtLayout.Feld.RAMPE) return true;
        if (l.stuecke(x, z).stream().anyMatch(s -> s.block().equals("minecraft:spruce_planks") && s.y() == StadtLayout.BODEN)) {
            return true;
        }
        return f == StadtLayout.Feld.GRAS && l.oben(x, z) == StadtLayout.Boden.PFAD;
    }

    @Test
    void writesPreviewMaps() throws IOException {
        File dir = new File("build/stadt");
        dir.mkdirs();
        for (long seed : SEEDS) {
            ImageIO.write(karte(StadtLayout.erzeugen(seed), 3), "png", new File(dir, "stadt-" + seed + ".png"));
        }
    }

    @Test
    void writesNatureBeforeAndAfter() throws IOException {
        File dir = new File("build/stadt");
        dir.mkdirs();
        for (long seed : SEEDS) {
            ImageIO.write(vorherNachher(seed, 4), "png", new File(dir, "natur-" + seed + ".png"));
        }
    }

    /** Links die Gegend in Fassung 1, rechts dieselbe in der neuesten Fassung, jeweils nur die Stadt. */
    static BufferedImage vorherNachher(long seed, int px) {
        int rand = StadtLayout.GRENZE + 8;
        int von = (StadtLayout.R - rand) * px;
        int breite = 2 * rand * px;
        int luecke = 4 * px;
        BufferedImage bild = new BufferedImage(2 * breite + luecke, breite, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = bild.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, bild.getWidth(), bild.getHeight());
        BufferedImage vorher = karte(StadtLayout.erzeugen(seed, StadtLayout.ALTE_FASSUNG), px);
        BufferedImage nachher = karte(StadtLayout.erzeugen(seed, StadtLayout.FASSUNG), px);
        g.drawImage(vorher.getSubimage(von, von, breite, breite), 0, 0, null);
        g.drawImage(nachher.getSubimage(von, von, breite, breite), breite + luecke, 0, null);
        g.dispose();
        return bild;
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
        int pflanze = -1;
        for (StadtLayout.Stueck s : st) {
            String b = s.block();
            if (b.contains("water[level=8]")) return 0xD8F0FF;
            if (b.contains("planks")) return 0x8A6038;
            if (b.contains("stairs") && l.feld(x, z) == StadtLayout.Feld.RAMPE) return 0x9A9488;
            if (b.contains("rail")) return 0x6A5A4A;
            if (b.contains("lantern") || b.contains("fence")) return 0x4A3018;
            if (b.contains("_log")) return 0x7A5230;
            if (b.contains("cobblestone") || b.contains("andesite") || b.equals("minecraft:stone") || b.contains("tuff")) return 0x8A8A80;
            if (b.contains("azalea")) return 0x4E7E2E;
            if (b.contains("lily_pad")) return 0x3E8E3A;
            if (b.contains("seagrass")) pflanze = 0x2E6E7A;
            else if (b.contains("pink_petals")) pflanze = 0xF0A0C8;
            else if (StadtLayout.istBlume(b) || b.contains("wildflowers") || b.contains("lilac") || b.contains("peony")
                    || b.contains("rose_bush")) pflanze = 0xF0D040;
            else if (b.contains("leaf_litter")) pflanze = 0xB08A3A;
            else if (b.contains("mushroom")) pflanze = 0xB05030;
            else if (b.contains("firefly")) pflanze = 0xD8E870;
            else if (b.contains("dry_grass")) pflanze = 0xC8B070;
            else if (b.contains("grass") || b.contains("fern") || b.contains("bush")) pflanze = 0x6EA846;
        }
        int base = switch (l.feld(x, z)) {
            case GRAS, WALD -> switch (l.oben(x, z)) {
                case PFAD -> 0xC8A870;
                case GROBERDE -> 0x8E6E4A;
                case ERDE, WURZELERDE -> 0x86603A;
                case PODSOL -> 0x6E5230;
                case MOOS -> 0x5E8E34;
                case KIES -> 0x9A9890;
                case SAND -> 0xE0D29C;
                default -> l.feld(x, z) == StadtLayout.Feld.WALD ? 0x5E9A44
                        : l.hoehe(x, z) >= StadtLayout.OBEN ? 0x7CB84E : 0x8CC85A;
            };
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
        if (pflanze >= 0) base = pflanze;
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

    /** Nichts im Plan bräche beim nächsten Blockupdate ab: Pflanzen haben Erde, Schilf hat Wasser, Laternen haben Halt. */
    @Test
    void everythingInNewTownsHasSomethingToHoldOn() {
        List<String> fehler = new java.util.ArrayList<>();
        for (long seed = 1; seed <= 40; seed++) {
            StadtLayout l = StadtLayout.erzeugen(seed * 0x9E3779B97F4A7C15L);
            for (int z = -StadtLayout.R; z < StadtLayout.R; z++) {
                for (int x = -StadtLayout.R; x < StadtLayout.R; x++) {
                    if (!Halt.haelt(l::block, x, l.hoehe(x, z), z)) fehler.add(seed + ": " + l.oben(x, z) + " bei " + x + ", " + z);
                    for (StadtLayout.Stueck s : l.stuecke(x, z)) {
                        if (!Halt.haelt(l::block, x, s.y(), z)) fehler.add(seed + ": " + s.block() + " bei " + x + ", " + s.y() + ", " + z
                                + " auf " + l.block(x, s.y() - 1, z));
                    }
                }
            }
        }
        assertEquals(List.of(), fehler);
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

    /** Die Obstwiese (seit 1.1) ist nur ein Blick auf den Plan: Alte Städte bleiben, wie sie waren. */
    @Test
    void obstwieseAendertNichtsAmPlan() {
        for (long seed : new long[]{42L, -7L}) {
            StadtLayout l = StadtLayout.erzeugen(seed, StadtLayout.ALTE_FASSUNG);
            long vorher = fingerabdruck(l);
            assertTrue(l.obstwiese().size() >= StadtLayout.OBSTBAEUME);
            assertEquals(vorher, fingerabdruck(l));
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
