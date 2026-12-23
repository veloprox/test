package dev.pfotenhain.gasse;

import dev.pfotenhain.ort.Place;
import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.Halt;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prüft die Lindengasse ohne Server: Lageplan, Bauplätze und die Häuser aus lindengasse.yml. Weil die
 * Häuser ohne Blockphysik gebaut werden, prüft der Test selbst, was Minecraft sonst täte: Schilder,
 * Laternen und Pflanzen brauchen Halt, Laub muss dauerhaft sein, und jede Figur muss man von der
 * Gasse aus erreichen können.
 */
class LindengasseTest {

    private static final Gassenplan PLAENE = LindengasseVorschauTest.plaene();
    private static final Welt WELT = new Welt();

    @Test
    void everyPlotHasItsHouse() {
        assertEquals(LindengasseLayout.PLAETZE.size(), PLAENE.groesse());
        for (LindengasseLayout.Bauplatz p : LindengasseLayout.PLAETZE) {
            assertTrue(PLAENE.haus(p.id()).isPresent(), "Haus für Bauplatz " + p.id());
        }
        assertEquals("ballon", LindengasseLayout.PLAETZE.getLast().id(), "der Ballon steht zuletzt (Wiese)");
    }

    @Test
    void plotsLieInsideTheBorderAndApart() {
        List<LindengasseLayout.Bauplatz> alle = LindengasseLayout.PLAETZE;
        for (LindengasseLayout.Bauplatz p : alle) {
            int[] f = p.flaeche();
            assertTrue(LindengasseLayout.drinnen(f[0], f[1]) && LindengasseLayout.drinnen(f[2], f[3]), p.id() + " in der Grenze");
            if (p.keller()) {
                // tief unter der Erde: Über der Decke bleiben überall mindestens vier Blöcke Stein, auch unter dem Bach
                int decke = p.y() + PLAENE.haus(p.id()).orElseThrow().plan().hoehe();
                for (int x = f[0]; x <= f[2]; x++) {
                    for (int z = f[1]; z <= f[3]; z++) {
                        int boden = LindengasseLayout.get().hoehe(x, z);
                        assertTrue(decke + 4 <= boden, p.id() + " zu nah unter der Oberfläche bei " + x + ", " + z);
                    }
                }
            }
            for (int x = f[0]; x <= f[2] && !p.keller(); x++) {
                for (int z = f[1]; z <= f[3]; z++) {
                    assertFalse(LindengasseLayout.gasse(x, z), p.id() + " liegt auf dem Pflaster bei " + x + ", " + z);
                    assertFalse(LindengasseLayout.platz(x, z), p.id() + " liegt auf dem Lindenplatz bei " + x + ", " + z);
                    assertEquals(0, LindengasseLayout.get().wasser(x, z), p.id() + " liegt im Bach bei " + x + ", " + z);
                    assertEquals(LindengasseLayout.BODEN, LindengasseLayout.get().hoehe(x, z), p.id() + " eben bei " + x + ", " + z);
                }
            }
            for (LindengasseLayout.Bauplatz q : alle) {
                if (q == p || q.keller() != p.keller()) continue;
                int[] g = q.flaeche();
                boolean getrennt = f[2] < g[0] || g[2] < f[0] || f[3] < g[1] || g[3] < f[1];
                assertTrue(getrennt, p.id() + " und " + q.id() + " überschneiden sich");
            }
        }
    }

    @Test
    void whatStoodInTheWayInOlderWorldsIsNoLongerInThePlan() {
        LindengasseLayout l = LindengasseLayout.get();
        LindengasseLayout.Bauplatz museum = LindengasseLayout.platz("museum").orElseThrow();
        for (int[] b : LindengasseLayout.FRUEHERE_BAEUME) {
            assertTrue(museum.enthaelt(b[0], b[1], 3), "am oder im Museum: " + Arrays.toString(b));
            assertTrue(l.baeume().stream().noneMatch(n -> n.x() == b[0] && n.z() == b[1]), "steht noch im Plan: " + Arrays.toString(b));
        }
        int[] f = LindengasseLayout.FRUEHERE_LINDE;
        for (int x = f[0]; x <= f[2]; x++) {
            for (int z = f[1]; z <= f[3]; z++) {
                int px = x;
                int pz = z;
                assertTrue(LindengasseLayout.PLAETZE.stream().noneMatch(p -> !p.keller() && p.enthaelt(px, pz, 0)),
                        "dort steht ein Haus: " + x + ", " + z);
                assertTrue(l.stuecke(x, z).stream().noneMatch(s -> s.block().contains("_log") || s.block().contains("leaves")),
                        "dort steht noch ein Baum: " + x + ", " + z);
            }
        }
    }

    @Test
    void housesFitTheirPlotsAndFaceTheStreet() {
        for (Gassenplan.Haus h : PLAENE.alle()) {
            int[] f = Gassenplan.flaeche(h);
            int[] p = Gassenplan.platz(h).flaeche();
            assertTrue(f[0] >= p[0] && f[1] >= p[1] && f[2] <= p[2] && f[3] <= p[3], h.id() + " passt auf den Platz");
            // die Mitte der vorderen Reihe liegt auf der Vorderkante des Platzes
            Gassenplan.Stelle vorn = Gassenplan.inWelt(h, new int[]{h.plan().breite() / 2, 0, h.plan().tiefe() - 1});
            assertEquals(Gassenplan.platz(h).x(), vorn.x(), h.id());
            assertEquals(Gassenplan.platz(h).z(), vorn.z(), h.id());
        }
    }

    @Test
    void everyBlockAndStateExists() {
        List<String> fehler = new ArrayList<>();
        for (String id : PLAENE.alleBloecke()) Zustaende.pruefen(id, fehler);
        for (String id : LindengasseLayout.get().alleBloecke()) Zustaende.pruefen(id, fehler);
        assertEquals(List.of(), fehler);
    }

    @Test
    void attachedBlocksHaveSomethingToHoldOn() {
        List<String> fehler = new ArrayList<>();
        Map<String, Integer> geprueft = new HashMap<>();
        for (Map.Entry<Long, String> e : WELT.haeuser.entrySet()) {
            int[] p = Welt.pos(e.getKey());
            String b = e.getValue();
            String n = Zustaende.name(b);
            String art = n.endsWith("_sign") ? "Schild" : n.endsWith("lantern") ? "Laterne" : n.endsWith("_door") ? "Tür"
                    : n.endsWith("_bed") ? "Bett" : Zustaende.pflanze(n) ? "Pflanze" : n.endsWith("_carpet") ? "Teppich" : "";
            if (!art.isEmpty()) geprueft.merge(art, 1, Integer::sum);
            Map<String, String> z = Zustaende.zustand(b);
            String wo = WELT.haus(e.getKey()) + " " + n + " bei " + p[0] + ", " + p[1] + ", " + p[2];
            if (n.endsWith("_wall_sign") && !n.endsWith("_wall_hanging_sign")) {
                int[] d = Zustaende.richtung(z.get("facing"));
                if (!WELT.traegt(p[0] - d[0], p[1], p[2] - d[1])) fehler.add(wo + ": Wandschild ohne Wand");
            } else if (n.endsWith("_hanging_sign") && !n.endsWith("_wall_hanging_sign")) {
                if (!WELT.haeltVonOben(p[0], p[1] + 1, p[2])) fehler.add(wo + ": Hängeschild ohne Halt oben");
            } else if (n.endsWith("_sign")) {
                if (!WELT.traegt(p[0], p[1] - 1, p[2])) fehler.add(wo + ": Schild ohne Boden");
            } else if (n.equals("lantern") || n.equals("soul_lantern")) {
                boolean haengt = "true".equals(z.get("hanging"));
                if (haengt ? !WELT.haeltVonOben(p[0], p[1] + 1, p[2]) : !WELT.traegt(p[0], p[1] - 1, p[2])) {
                    fehler.add(wo + ": Laterne ohne Halt");
                }
            } else if (n.equals("bell") && "ceiling".equals(z.get("attachment"))) {
                if (!WELT.haeltVonOben(p[0], p[1] + 1, p[2])) fehler.add(wo + ": Glocke ohne Halt oben");
            } else if (n.endsWith("_carpet") || n.endsWith("_pressure_plate") || n.equals("rail")) {
                if (!WELT.traegt(p[0], p[1] - 1, p[2])) fehler.add(wo + ": schwebt");
            } else if (n.endsWith("_door") && "lower".equals(z.get("half"))) {
                if (!WELT.traegt(p[0], p[1] - 1, p[2])) fehler.add(wo + ": Tür ohne Boden");
                String oben = WELT.block(p[0], p[1] + 1, p[2]);
                if (!Zustaende.name(oben).equals(n) || !"upper".equals(Zustaende.zustand(oben).get("half"))) {
                    fehler.add(wo + ": Tür ohne obere Hälfte");
                }
            } else if (n.endsWith("_bed") && "foot".equals(z.get("part"))) {
                int[] d = Zustaende.richtung(z.get("facing"));
                String kopf = WELT.block(p[0] + d[0], p[1], p[2] + d[1]);
                if (!Zustaende.name(kopf).equals(n) || !"head".equals(Zustaende.zustand(kopf).get("part"))) {
                    fehler.add(wo + ": Bett ohne Kopfende");
                }
            } else if (Zustaende.pflanze(n)) {
                if (z.containsKey("half")) {
                    boolean unten = "lower".equals(z.get("half"));
                    String partner = WELT.block(p[0], p[1] + (unten ? 1 : -1), p[2]);
                    if (!Zustaende.name(partner).equals(n)) fehler.add(wo + ": hohe Blume nur halb");
                    if (unten && !Zustaende.erde(Zustaende.name(WELT.block(p[0], p[1] - 1, p[2])))) fehler.add(wo + ": ohne Erde");
                } else if (!Zustaende.erde(Zustaende.name(WELT.block(p[0], p[1] - 1, p[2])))) {
                    fehler.add(wo + ": Pflanze ohne Erde");
                }
            } else if (n.equals("amethyst_cluster") || n.endsWith("_amethyst_bud")) {
                // Amethyst wächst aus dem Block hinter sich (facing zeigt von ihm weg)
                int[] d = Zustaende.richtung6(z.getOrDefault("facing", "up"));
                if (!WELT.traegt(p[0] - d[0], p[1] - d[1], p[2] - d[2])) fehler.add(wo + ": Amethyst ohne Halt");
            } else if (n.equals("lily_pad")) {
                if (!Zustaende.name(WELT.block(p[0], p[1] - 1, p[2])).equals("water")) fehler.add(wo + ": Seerose ohne Wasser");
            }
            if (n.endsWith("_leaves") && !"true".equals(z.get("persistent"))) fehler.add(wo + ": Laub welkt (persistent=true fehlt)");
        }
        assertEquals(List.of(), fehler);
        // der Test sieht wirklich etwas: so viel davon steht in der Gasse mindestens
        for (Map.Entry<String, Integer> m : Map.of("Schild", 20, "Laterne", 15, "Tür", 20, "Bett", 6, "Pflanze", 20,
                "Teppich", 10).entrySet()) {
            assertTrue(geprueft.getOrDefault(m.getKey(), 0) >= m.getValue(), m.getKey() + ": " + geprueft);
        }
    }

    /** Gelände und Häuser zusammen: Nichts bräche beim nächsten Blockupdate ab, fiele herunter oder welkte. */
    @Test
    void nothingBreaksAtTheNextBlockUpdate() {
        List<String> fehler = new ArrayList<>();
        int schilf = 0;
        LindengasseLayout l = LindengasseLayout.get();
        for (int x = -LindengasseLayout.R; x < LindengasseLayout.R; x++) {
            for (int z = -LindengasseLayout.R; z < LindengasseLayout.R; z++) {
                Set<Integer> hoehen = new TreeSet<>(List.of(l.hoehe(x, z)));
                for (LindengasseLayout.Stueck s : l.stuecke(x, z)) hoehen.add(s.y());
                for (int y : hoehen) {
                    String b = WELT.block(x, y, z);
                    if (b.equals("minecraft:sugar_cane")) schilf++;
                    if (!Halt.haelt(WELT::block, x, y, z)) fehler.add(b + " bei " + x + ", " + y + ", " + z);
                }
            }
        }
        for (Map.Entry<Long, String> e : WELT.haeuser.entrySet()) {
            int[] p = Welt.pos(e.getKey());
            if (!Halt.haelt(WELT::block, p[0], p[1], p[2])) {
                fehler.add(WELT.haus(e.getKey()) + ": " + e.getValue() + " bei " + p[0] + ", " + p[1] + ", " + p[2]);
            }
        }
        assertEquals(List.of(), fehler);
        assertTrue(schilf >= 30, "nur " + schilf + " Blöcke Schilf am Bach");
    }

    /** Der Wiesenzaun und das Geländer der Brücke sind verbunden, nicht lauter einzelne Pfosten. */
    @Test
    void fencesAndRailingsAreConnected() {
        LindengasseLayout l = LindengasseLayout.get();
        Map<String, Integer> art = new HashMap<>();
        for (int x = -LindengasseLayout.R; x < LindengasseLayout.R; x++) {
            for (int z = -LindengasseLayout.R; z < LindengasseLayout.R; z++) {
                for (LindengasseLayout.Stueck s : l.stuecke(x, z)) {
                    String n = Zustaende.name(s.block());
                    if (!n.equals("oak_fence") && !n.equals("stone_brick_wall")) continue;
                    Map<String, String> z1 = Zustaende.zustand(s.block());
                    for (String seite : List.of("north", "east", "south", "west")) {
                        int[] d = Zustaende.richtung(seite);
                        boolean daneben = Zustaende.name(l.block(x + d[0], s.y(), z + d[1])).equals(n);
                        boolean verbunden = !List.of("false", "none").contains(z1.getOrDefault(seite, "false"));
                        assertEquals(daneben, verbunden, s.block() + " bei " + x + ", " + s.y() + ", " + z + " nach " + seite);
                    }
                    art.merge(n, 1, Integer::sum);
                }
            }
        }
        assertEquals(16, art.get("oak_fence"));
        assertTrue(art.get("stone_brick_wall") >= 16, art.toString());
    }

    @Test
    void figuresExistStandFreeAndCanBeReachedFromTheStreet() throws Exception {
        YamlConfiguration npcs = YamlConfiguration.loadConfiguration(new File("src/main/resources/npcs.yml"));
        Set<String> figuren = new TreeSet<>();
        for (Gassenplan.Haus h : PLAENE.alle()) {
            assertEquals(h.figur().isEmpty(), !h.figuren().containsKey(Gassenplan.FIGUR), h.id() + ": figur steht auf @");
            for (Map.Entry<Character, String> f : h.figuren().entrySet()) {
                String id = f.getValue();
                assertTrue(figuren.add(id), id + " steht nur an einem Platz");
                assertTrue(npcs.isConfigurationSection(id), id + " fehlt in npcs.yml");
                assertFalse(npcs.isConfigurationSection(id + ".position"), id + " braucht keine Position in npcs.yml");
                List<Gassenplan.Stelle> stellen = Gassenplan.finde(h, f.getKey());
                assertEquals(1, stellen.size(), h.id() + " " + f.getKey());
                Gassenplan.Stelle s = stellen.getFirst();
                assertTrue(WELT.frei(s.x(), s.y(), s.z()) && WELT.frei(s.x(), s.y() + 1, s.z()), id + " hat keinen Platz zum Stehen");
                assertTrue(WELT.traegt(s.x(), s.y() - 1, s.z()), id + " schwebt");
                assertTrue(WELT.erreichbar(h, s), id + " ist von der Gasse aus nicht zu erreichen");
            }
        }
        // Alle Figuren aus npcs.yml haben ihren Platz in der Lindengasse (das alte Dorf gibt es nicht mehr)
        assertEquals(new TreeSet<>(npcs.getKeys(false)), figuren);
    }

    @Test
    void newcomersStandFreeInFrontOfMiraAndGreta() {
        // Neue Spieler beginnen vor Mira, nach dem Ausflug geht es vor Gretas Ballon weiter
        for (String npc : List.of("mira", "greta")) {
            NpcStelle f = figur(npc);
            Gassenplan.Haus h = PLAENE.alle().stream().filter(x -> x.figuren().containsValue(npc)).findFirst().orElseThrow();
            double[] v = LindengasseService.vor(new dev.pfotenhain.npc.NpcDefinition.NpcPosition(LindengasseService.WELT,
                    f.x() + 0.5, f.y(), f.z() + 0.5, Gassenplan.blick(h)), 2.5);
            int x = (int) Math.floor(v[0]), y = (int) Math.floor(v[1]), z = (int) Math.floor(v[2]);
            assertTrue(WELT.frei(x, y, z) && WELT.frei(x, y + 1, z), npc + ": vor der Figur ist kein Platz");
            assertTrue(WELT.traegt(x, y - 1, z), npc + ": vor der Figur geht es hinunter");
            assertTrue(LindengasseLayout.drinnen(v[0], v[2]));
            // der Blick geht zur Figur
            double r = Math.toRadians(v[3]);
            assertEquals(f.x() + 0.5, v[0] - Math.sin(r) * 2.5, 1e-6);
            assertEquals(f.z() + 0.5, v[2] + Math.cos(r) * 2.5, 1e-6);
        }
    }

    @Test
    void figuresAreReadFromTheirOwnCharacters() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("haeuser.post.name", "Post");
        y.set("haeuser.post.figur", "otto");
        y.set("haeuser.post.figuren.&", "momo");
        y.set("haeuser.post.zeichen.A", "minecraft:stone");
        y.set("haeuser.post.schichten", List.of(List.of("AAA"), List.of("@.&")));
        List<String> probleme = new ArrayList<>();
        Gassenplan g = Gassenplan.laden(y, probleme);
        assertEquals(List.of(), probleme);
        Gassenplan.Haus h = g.haus("post").orElseThrow();
        assertEquals(Map.of('@', "otto", '&', "momo"), h.figuren());
        assertEquals("minecraft:air", h.plan().block('&', Map.of()));
        // dieselbe Figur zweimal, ein Zeichen, das schon ein Block ist, oder ein fehlender Platz: Fehler
        for (String[] kaputt : new String[][]{{"&", "otto", "@.&"}, {"A", "momo", "@.A"}, {"&", "momo", "@.."}}) {
            YamlConfiguration k = new YamlConfiguration();
            k.set("haeuser.post.name", "Post");
            k.set("haeuser.post.figur", "otto");
            k.set("haeuser.post.figuren." + kaputt[0], kaputt[1]);
            k.set("haeuser.post.zeichen.A", "minecraft:stone");
            k.set("haeuser.post.schichten", List.of(List.of("AAA"), List.of(kaputt[2])));
            List<String> p = new ArrayList<>();
            Gassenplan.laden(k, p);
            assertEquals(1, p.size(), String.join("/", kaputt) + ": " + p);
        }
    }

    @Test
    void museumWallsHangInsideTheHallAndRotateWithTheHouse() {
        Gassenplan.Haus museum = PLAENE.haus("museum").orElseThrow();
        assertEquals(Set.copyOf(Gassenplan.WAENDE), museum.waende().keySet());
        Map<String, Integer> stuecke = Map.of("fische", 35, "insekten", 36, "fossilien", 10);
        List<double[]> alle = new ArrayList<>();
        for (Map.Entry<String, Gassenplan.Wand> e : museum.waende().entrySet()) {
            Gassenplan.WeltWand w = Gassenplan.inWelt(museum, e.getValue());
            double yaw = Math.toRadians(w.yaw());
            double rx = -Math.cos(yaw);
            double rz = -Math.sin(yaw);
            int n = stuecke.get(e.getKey());
            int pro = w.proReihe();
            int reihen = (n + pro - 1) / pro;
            for (int i = 0; i < n; i++) {
                double x = w.x() + rx * (i % pro) * 1.3;
                double z = w.z() + rz * (i % pro) * 1.3;
                double y = w.y() + (reihen - 1 - i / pro) * 1.45;
                String wo = e.getKey() + " Nr. " + i + " bei " + x + ", " + y + ", " + z;
                // das Stück (gut einen Block groß) schwebt frei in der Halle, die Wand ist direkt dahinter
                for (double[] d : new double[][]{{0, 0, 0}, {0.45, 0, 0}, {-0.45, 0, 0}, {0, 0, 0.45}, {0, 0, -0.45},
                        {0, 0.45, 0}, {0, -0.45, 0}}) {
                    int bx = (int) Math.floor(x + d[0]);
                    int by = (int) Math.floor(y + d[1]);
                    int bz = (int) Math.floor(z + d[2]);
                    assertTrue(WELT.frei(bx, by, bz), wo + ": steckt in " + WELT.block(bx, by, bz));
                }
                // einen Block weiter in Blickrichtung (Minecraft: vorn = (-sin yaw, cos yaw)) steht die Wand
                int hx = (int) Math.floor(x - Math.sin(yaw));
                int hz = (int) Math.floor(z + Math.cos(yaw));
                assertFalse(WELT.frei(hx, (int) Math.floor(y), hz), wo + ": keine Wand dahinter (" + hx + ", " + hz + ")");
                for (double[] a : alle) {
                    assertTrue(Math.abs(a[0] - x) >= 1.0 || Math.abs(a[1] - y) >= 1.0 || Math.abs(a[2] - z) >= 1.0, wo + ": zu nah an einem anderen Stück");
                }
                alle.add(new double[]{x, y, z});
            }
        }
        // stetige Drehung passt zur Drehung der Blöcke: die Mitte eines Blocks bleibt die Mitte desselben Blocks
        for (String id : List.of("museum", "bahnhof", "ballon", "imkerei")) {
            Gassenplan.Haus h = PLAENE.haus(id).orElseThrow();
            for (int[] pos : new int[][]{{0, 2, 0}, {3, 1, 2}, {h.plan().breite() - 1, 0, h.plan().tiefe() - 1}}) {
                Gassenplan.Stelle s = Gassenplan.inWelt(h, pos);
                Gassenplan.WeltWand w = Gassenplan.inWelt(h, new Gassenplan.Wand(pos[0] + 0.5, pos[1], pos[2] + 0.5, "north", 8));
                assertEquals(s.x() + 0.5, w.x(), 1e-9, id);
                assertEquals(s.y(), w.y(), 1e-9, id);
                assertEquals(s.z() + 0.5, w.z(), 1e-9, id);
            }
            // nach Norden blicken im Plan = zur Rückseite des Hauses, also weg von der Gasse
            float vorn = Gassenplan.blick(h);
            float wand = Gassenplan.inWelt(h, new Gassenplan.Wand(1, 1, 1, "north", 8)).yaw();
            assertEquals(180f, Math.abs(((wand - vorn) % 360 + 540) % 360 - 180), 1e-3, id);
        }
    }

    @Test
    void signsHaveTheirTextsAndTheBoardItsNotices() {
        for (Gassenplan.Haus h : PLAENE.alle()) {
            Bauplan p = h.plan();
            for (Map.Entry<Character, String> e : p.palette().entrySet()) {
                if (!Gassenplan.istSchild(e.getValue())) continue;
                assertTrue(h.schilder().containsKey(e.getKey()), h.id() + ": Schild " + e.getKey() + " ohne Text");
            }
            for (List<String> zeilen : h.schilder().values()) assertEquals(4, zeilen.size(), h.id() + ": vier Zeilen");
        }
        for (char c : "12345".toCharArray()) {
            assertEquals(1, PLAENE.haus("brett").orElseThrow().plan().finde(c).size(), "Aushang " + c + " am Brett");
        }
        assertEquals(1, PLAENE.haus("cafe").orElseThrow().plan().finde('1').size(), "Karte vor dem Café");
        assertEquals(1, PLAENE.haus("wagen").orElseThrow().plan().finde('1').size(), "Schild an Zaras Wagen");
        assertEquals(1, Gassenplan.bloecke(PLAENE.haus("bahnhof").orElseThrow(), "minecraft:bell").size(), "Glocke am Bahnhof");
    }

    @Test
    void theFountainHasRunningWaterInABasin() {
        Gassenplan.Haus b = PLAENE.haus("brunnen").orElseThrow();
        List<Gassenplan.Stelle> wasser = Gassenplan.bloecke(b, "minecraft:water");
        assertTrue(wasser.size() > 20);
        for (Gassenplan.Stelle s : wasser) {
            // Wasser läuft nur nach innen: rundum Wasser, Stein oder Luft über dem Becken
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                String n = WELT.block(s.x() + d[0], s.y(), s.z() + d[1]);
                if (!Zustaende.name(n).equals("air")) continue;
                int y = s.y() - 1;
                while (Zustaende.name(WELT.block(s.x() + d[0], y, s.z() + d[1])).equals("air")) y--;
                assertEquals("water", Zustaende.name(WELT.block(s.x() + d[0], y, s.z() + d[1])), "Wasser läuft aus bei " + s);
            }
        }
    }

    @Test
    void fingerprintChangesWithThePlanButNotWithTheSigns() {
        Gassenplan.Haus h = PLAENE.haus("haus_nw").orElseThrow();
        String a = LindengasseService.fingerabdruck(h);
        assertEquals(a, LindengasseService.fingerabdruck(h));
        Map<String, String> werte = new LinkedHashMap<>(h.werte());
        werte.put("wand", "blue_terracotta");
        Gassenplan.Haus anders = new Gassenplan.Haus(h.id(), h.name(), h.figur(), h.figuren(), h.plan(), werte, h.schilder(), h.waende());
        assertNotEquals(a, LindengasseService.fingerabdruck(anders));
        Gassenplan.Haus woanders = new Gassenplan.Haus("sternenkeller", h.name(), h.figur(), h.figuren(), h.plan(), h.werte(), h.schilder(), h.waende());
        assertNotEquals(a, LindengasseService.fingerabdruck(woanders), "gleicher Plan, anderer Platz");
        // andere Schilder (etwa nach dem Sprachwechsel): gleicher Bau, nur die Schilder werden neu beschriftet
        Map<Character, List<String>> englisch = new LinkedHashMap<>();
        h.schilder().forEach((k, v) -> englisch.put(k, List.of("House", "", "", "")));
        Gassenplan.Haus beschriftet = new Gassenplan.Haus(h.id(), "House", h.figur(), h.figuren(), h.plan(), h.werte(), englisch, h.waende());
        assertEquals(a, LindengasseService.fingerabdruck(beschriftet));
        assertNotEquals(LindengasseService.schilderAbdruck(h), LindengasseService.schilderAbdruck(beschriftet));
    }

    @Test
    void streetHasItsMusicAndTheCafeItsFireplace() throws Exception {
        String manifest = Files.readString(Path.of("src/main/resources/klang-manifest.json"));
        List<Place> orte = LindengasseService.orte();
        assertEquals(6, orte.size());
        Place gasse = orte.getFirst();
        assertEquals("lindengasse", gasse.music());
        assertTrue(manifest.contains("\"musik.lindengasse\""));
        double[] a = LindengasseLayout.ankunft();
        assertTrue(gasse.contains(LindengasseService.WELT, a[0], a[1], a[2]), "Musik schon am Bahnhof");
        Place cafe = orte.get(1);
        assertEquals("kamin", cafe.ambience());
        assertTrue(manifest.contains("\"ambiente.kamin\""));
        assertTrue(cafe.volume() < gasse.volume(), "das Café gewinnt gegen die Gasse");
        Gassenplan.Haus c = PLAENE.haus("cafe").orElseThrow();
        Gassenplan.Stelle elio = Gassenplan.finde(c, Gassenplan.FIGUR).getFirst();
        assertTrue(cafe.contains(LindengasseService.WELT, elio.x() + 0.5, elio.y(), elio.z() + 0.5), "Elio steht im Café");
        for (Gassenplan.Stelle s : Gassenplan.bloecke(c, "minecraft:campfire")) {
            if (s.y() <= LindengasseLayout.BODEN + 2) assertTrue(cafe.contains(LindengasseService.WELT, s.x(), s.y(), s.z()), "Kamin im Café");
        }
        // Museum, Laden und Rowans Laube haben ihre eigenen Stücke, das Lagerfeuer nur samstags abends
        Map<String, Place> nachId = new HashMap<>();
        for (Place o : orte) nachId.put(o.id(), o);
        for (String[] t : new String[][]{{"lindengasse_museum", "museum", "tamsin"}, {"lindengasse_laden", "laden", "kiko"},
                {"lindengasse_laden", "laden", "momo"}, {"lindengasse_lagerfeuer", "lagerfeuer", "rowan"}}) {
            Place o = nachId.get(t[0]);
            assertEquals(t[1], o.music(), t[0]);
            assertTrue(manifest.contains("\"musik." + t[1] + "\""), t[1]);
            assertTrue(o.volume() < gasse.volume(), t[0] + " gewinnt gegen die Gasse");
            NpcStelle f = figur(t[2]);
            assertTrue(o.contains(LindengasseService.WELT, f.x() + 0.5, f.y(), f.z() + 0.5), t[2] + " steht in " + t[0]);
        }
        // der Club spielt seine Disco-Reihe, ohne Ambiente, und liegt ganz unter der Gasse
        Place club = nachId.get("lindengasse_club");
        assertEquals("club", club.music());
        assertTrue(manifest.contains("\"musik.club_"));
        assertEquals(dev.pfotenhain.musik.AmbienceDirector.STILL, club.ambience());
        assertTrue(club.maxY() < gasse.minY(), "der Club liegt unter der Gasse");
        NpcStelle lux = figur("lux");
        assertTrue(club.contains(LindengasseService.WELT, lux.x() + 0.5, lux.y(), lux.z() + 0.5), "Lux steht im Club");
        Place feuer = nachId.get("lindengasse_lagerfeuer");
        assertEquals(java.time.DayOfWeek.SATURDAY, feuer.day());
        assertTrue(feuer.activeAt(java.time.DayOfWeek.SATURDAY, 20) && !feuer.activeAt(java.time.DayOfWeek.SATURDAY, 15)
                && !feuer.activeAt(java.time.DayOfWeek.FRIDAY, 20));
        Gassenplan.Haus laube = PLAENE.haus("laube").orElseThrow();
        for (Gassenplan.Stelle s : Gassenplan.bloecke(laube, "minecraft:campfire")) {
            assertTrue(feuer.contains(LindengasseService.WELT, s.x(), s.y(), s.z()), "Feuer in der Laube");
        }
    }

    private record NpcStelle(int x, int y, int z) {
    }

    private static NpcStelle figur(String npc) {
        for (Gassenplan.Haus h : PLAENE.alle()) {
            for (Map.Entry<Character, String> f : h.figuren().entrySet()) {
                if (!f.getValue().equals(npc)) continue;
                Gassenplan.Stelle s = Gassenplan.finde(h, f.getKey()).getFirst();
                return new NpcStelle(s.x(), s.y(), s.z());
            }
        }
        throw new AssertionError(npc + " hat keinen Platz");
    }

    /** Die gebaute Gasse als Blockkarte: Gelände aus dem Lageplan, darüber die Häuser. */
    static final class Welt {

        final Map<Long, String> haeuser = new HashMap<>();
        private final Map<Long, String> wem = new HashMap<>();
        private final LindengasseLayout l = LindengasseLayout.get();

        Welt() {
            for (Gassenplan.Haus h : PLAENE.alle()) {
                LindengasseVorschauTest.setzen(h, (x, y, z, b) -> {
                    haeuser.put(key(x, y, z), b);
                    wem.put(key(x, y, z), h.id());
                });
            }
        }

        static long key(int x, int y, int z) {
            return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
        }

        static int[] pos(long k) {
            int x = (int) (k >> 38);
            int z = (int) (k << 26 >> 38);
            int y = (int) (k << 52 >> 52);
            return new int[]{x, y, z};
        }

        String haus(long k) {
            return wem.getOrDefault(k, "?");
        }

        String block(int x, int y, int z) {
            String h = haeuser.get(key(x, y, z));
            if (h != null) return h;
            int boden = l.hoehe(x, z);
            if (y < boden) return "minecraft:dirt";
            if (y == boden) return l.oben(x, z);
            if (y <= l.wasser(x, z)) return "minecraft:water";
            for (LindengasseLayout.Stueck s : l.stuecke(x, z)) {
                if (s.y() == y) return s.block();
            }
            return "minecraft:air";
        }

        /** Kann man hier hindurchgehen (Füße oder Kopf)? */
        boolean frei(int x, int y, int z) {
            return Zustaende.durchlaessig(block(x, y, z));
        }

        /** Trägt der Block etwas, das darauf steht oder seitlich daran hängt? */
        boolean traegt(int x, int y, int z) {
            String b = block(x, y, z);
            String n = Zustaende.name(b);
            return !Zustaende.durchlaessig(b) && !n.equals("water") && !n.endsWith("lantern") && !n.equals("flower_pot")
                    && !n.startsWith("potted_") && !n.equals("lily_pad");
        }

        /** Hält der Block etwas, das von unten an ihm hängt (Laterne, Glocke, Hängeschild)? */
        boolean haeltVonOben(int x, int y, int z) {
            String n = Zustaende.name(block(x, y, z));
            return traegt(x, y, z) || n.endsWith("_chain") || n.equals("chain");
        }

        /**
         * Sucht von der Gasse vor dem Haus einen Weg bis auf drei Blöcke an die Figur heran (Schritte
         * auf gleicher Höhe, einen Block hinauf oder hinunter; Türen und Tore gehen auf). Im Keller
         * beginnt der Weg dort, wo man durch die Tür hereinkommt.
         */
        boolean erreichbar(Gassenplan.Haus h, Gassenplan.Stelle ziel) {
            Bauplan p = h.plan();
            Gassenplan.Stelle start = Gassenplan.inWelt(h, new int[]{p.breite() / 2, 1, p.tiefe() + 1});
            if (Gassenplan.platz(h).keller()) {
                Gassenplan.Stelle t = Gassenplan.tuer(h).orElseThrow();
                int[] v = Gassenplan.vorn(h);
                start = new Gassenplan.Stelle(t.x() - v[0], t.y(), t.z() - v[1]);
            }
            int[] f = Gassenplan.platz(h).flaeche();
            ArrayDeque<int[]> offen = new ArrayDeque<>();
            Set<Long> gesehen = new HashSet<>();
            offen.add(new int[]{start.x(), start.y(), start.z()});
            gesehen.add(key(start.x(), start.y(), start.z()));
            while (!offen.isEmpty()) {
                int[] c = offen.poll();
                double dx = c[0] - ziel.x();
                double dz = c[2] - ziel.z();
                if (Math.abs(c[1] - ziel.y()) <= 1 && dx * dx + dz * dz <= 9.0) return true;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int nx = c[0] + d[0];
                    int nz = c[2] + d[1];
                    if (nx < f[0] - 3 || nx > f[2] + 3 || nz < f[1] - 3 || nz > f[3] + 3) continue;
                    for (int dy = -1; dy <= 1; dy++) {
                        int ny = c[1] + dy;
                        if (!frei(nx, ny, nz) || !frei(nx, ny + 1, nz) || !traegt(nx, ny - 1, nz)) continue;
                        if (dy == 1 && !frei(c[0], c[1] + 2, c[2])) continue;
                        if (dy == -1 && !frei(nx, ny + 2, nz)) continue;
                        if (gesehen.add(key(nx, ny, nz))) offen.add(new int[]{nx, ny, nz});
                    }
                }
            }
            return false;
        }
    }

    /** Was Minecraft an Blockzuständen kennt, soweit die Gasse es benutzt (ohne Server). */
    static final class Zustaende {

        private static final Set<String> RICHTUNG = Set.of("north", "east", "south", "west");
        private static final Set<String> RICHTUNG6 = Set.of("north", "east", "south", "west", "up", "down");
        private static final Set<String> JA_NEIN = Set.of("true", "false");
        private static final Set<String> BLUMEN = Set.of("dandelion", "poppy", "blue_orchid", "allium", "azure_bluet",
                "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley",
                "short_grass", "fern", "sunflower", "lilac", "rose_bush", "peony", "tall_grass", "large_fern", "sweet_berry_bush",
                "pink_petals", "wildflowers", "torchflower", "closed_eyeblossom", "open_eyeblossom");
        private static final Set<String> ERDE = Set.of("grass_block", "dirt", "coarse_dirt", "podzol", "rooted_dirt",
                "moss_block", "mud", "muddy_mangrove_roots", "farmland", "pale_moss_block");

        static String name(String id) {
            String n = id.startsWith("minecraft:") ? id.substring(10) : id;
            return n.contains("[") ? n.substring(0, n.indexOf('[')) : n;
        }

        static Map<String, String> zustand(String id) {
            Map<String, String> out = new LinkedHashMap<>();
            int i = id.indexOf('[');
            if (i < 0) return out;
            for (String kv : id.substring(i + 1, id.length() - 1).split(",")) {
                String[] t = kv.split("=", 2);
                out.put(t[0], t.length > 1 ? t[1] : "");
            }
            return out;
        }

        static int[] richtung(String facing) {
            return switch (facing == null ? "" : facing) {
                case "north" -> new int[]{0, -1};
                case "south" -> new int[]{0, 1};
                case "east" -> new int[]{1, 0};
                case "west" -> new int[]{-1, 0};
                default -> new int[]{0, 0};
            };
        }

        /** Wie {@link #richtung}, aber mit oben und unten: {dx, dy, dz}. */
        static int[] richtung6(String facing) {
            return switch (facing) {
                case "up" -> new int[]{0, 1, 0};
                case "down" -> new int[]{0, -1, 0};
                default -> {
                    int[] d = richtung(facing);
                    yield new int[]{d[0], 0, d[1]};
                }
            };
        }

        static boolean pflanze(String n) {
            return BLUMEN.contains(n);
        }

        static boolean erde(String n) {
            return ERDE.contains(n);
        }

        /** Kein Hindernis für Füße und Kopf: Luft, Blumen, Teppich, Schilder, offene Türen und Tore … */
        static boolean durchlaessig(String id) {
            String n = name(id);
            Map<String, String> z = zustand(id);
            if (n.equals("air") || n.equals("cave_air") || BLUMEN.contains(n)) return true;
            if (n.endsWith("_carpet") || n.endsWith("_sign") || n.endsWith("_pressure_plate") || n.endsWith("_button")) return true;
            if (n.endsWith("_door") || n.endsWith("_fence_gate") || n.equals("rail") || n.equals("ladder") || n.equals("scaffolding")) {
                return true;
            }
            if (n.endsWith("_trapdoor")) return "true".equals(z.get("open"));
            return n.equals("sugar_cane") || n.equals("vine") || n.endsWith("_banner") || n.equals("torch") || n.equals("light");
        }

        static void pruefen(String id, List<String> fehler) {
            if (!id.matches("minecraft:[a-z0-9_]+(\\[[a-z0-9_]+=[a-z0-9_]+(,[a-z0-9_]+=[a-z0-9_]+)*])?")) {
                fehler.add(id + ": Schreibweise");
                return;
            }
            String n = name(id);
            Material m = Material.matchMaterial(n);
            if (m == null) {
                fehler.add(id + ": unbekannter Block");
                return;
            }
            for (Map.Entry<String, String> e : zustand(id).entrySet()) {
                Set<String> werte = erlaubt(n, e.getKey());
                if (werte == null) fehler.add(id + ": " + n + " hat kein " + e.getKey());
                else if (!werte.contains(e.getValue())) fehler.add(id + ": " + e.getKey() + "=" + e.getValue() + " gibt es nicht");
            }
        }

        private static Set<String> zahlen(int von, int bis) {
            Set<String> s = new HashSet<>();
            for (int i = von; i <= bis; i++) s.add(Integer.toString(i));
            return s;
        }

        /** Erlaubte Werte einer Eigenschaft, null = diese Eigenschaft hat der Block nicht. */
        private static Set<String> erlaubt(String n, String k) {
            if (k.equals("waterlogged") && !n.endsWith("_log") && !n.endsWith("_planks")) return JA_NEIN;
            if (n.endsWith("_stairs")) {
                return switch (k) {
                    case "facing" -> RICHTUNG;
                    case "half" -> Set.of("top", "bottom");
                    case "shape" -> Set.of("straight", "inner_left", "inner_right", "outer_left", "outer_right");
                    default -> null;
                };
            }
            if (n.endsWith("_slab")) return k.equals("type") ? Set.of("top", "bottom", "double") : null;
            if (n.endsWith("_log") || n.endsWith("_wood") || n.endsWith("_stem") || n.endsWith("_hyphae") || n.equals("hay_block")
                    || n.equals("bone_block") || n.endsWith("bamboo_block") || n.endsWith("_pillar") || n.endsWith("chain")
                    || n.equals("basalt") || n.equals("polished_basalt") || n.equals("deepslate") || n.equals("muddy_mangrove_roots")) {
                return k.equals("axis") ? Set.of("x", "y", "z") : null;
            }
            if (n.endsWith("_fence_gate")) {
                return switch (k) {
                    case "facing" -> RICHTUNG;
                    case "open", "powered", "in_wall" -> JA_NEIN;
                    default -> null;
                };
            }
            if (n.endsWith("_fence") || n.endsWith("_pane") || n.equals("iron_bars")) {
                return RICHTUNG.contains(k) ? JA_NEIN : null;
            }
            if (n.endsWith("_wall") && !n.endsWith("_sign")) {
                if (RICHTUNG.contains(k)) return Set.of("none", "low", "tall");
                return k.equals("up") ? JA_NEIN : null;
            }
            if (n.endsWith("_door")) {
                return switch (k) {
                    case "facing" -> RICHTUNG;
                    case "half" -> Set.of("upper", "lower");
                    case "hinge" -> Set.of("left", "right");
                    case "open", "powered" -> JA_NEIN;
                    default -> null;
                };
            }
            if (n.endsWith("_trapdoor")) {
                return switch (k) {
                    case "facing" -> RICHTUNG;
                    case "half" -> Set.of("top", "bottom");
                    case "open", "powered" -> JA_NEIN;
                    default -> null;
                };
            }
            if (n.endsWith("_wall_hanging_sign") || n.endsWith("_wall_sign")) return k.equals("facing") ? RICHTUNG : null;
            if (n.endsWith("_hanging_sign")) {
                return switch (k) {
                    case "rotation" -> zahlen(0, 15);
                    case "attached" -> JA_NEIN;
                    default -> null;
                };
            }
            if (n.endsWith("_sign")) return k.equals("rotation") ? zahlen(0, 15) : null;
            if (n.endsWith("_leaves")) {
                return switch (k) {
                    case "persistent" -> JA_NEIN;
                    case "distance" -> zahlen(1, 7);
                    default -> null;
                };
            }
            if (n.endsWith("_bed")) {
                return switch (k) {
                    case "facing" -> RICHTUNG;
                    case "part" -> Set.of("head", "foot");
                    case "occupied" -> JA_NEIN;
                    default -> null;
                };
            }
            if (Set.of("sunflower", "lilac", "rose_bush", "peony", "tall_grass", "large_fern").contains(n)) {
                return k.equals("half") ? Set.of("upper", "lower") : null;
            }
            return switch (n) {
                case "lantern", "soul_lantern" -> k.equals("hanging") ? JA_NEIN : null;
                case "campfire", "soul_campfire" -> switch (k) {
                    case "facing" -> RICHTUNG;
                    case "lit", "signal_fire" -> JA_NEIN;
                    default -> null;
                };
                case "bell" -> switch (k) {
                    case "facing" -> RICHTUNG;
                    case "attachment" -> Set.of("floor", "ceiling", "single_wall", "double_wall");
                    case "powered" -> JA_NEIN;
                    default -> null;
                };
                case "beehive", "bee_nest" -> switch (k) {
                    case "facing" -> RICHTUNG;
                    case "honey_level" -> zahlen(0, 5);
                    default -> null;
                };
                case "barrel" -> switch (k) {
                    case "facing" -> RICHTUNG6;
                    case "open" -> JA_NEIN;
                    default -> null;
                };
                case "chest", "trapped_chest" -> switch (k) {
                    case "facing" -> RICHTUNG;
                    case "type" -> Set.of("single", "left", "right");
                    default -> null;
                };
                case "furnace", "smoker", "blast_furnace" -> switch (k) {
                    case "facing" -> RICHTUNG;
                    case "lit" -> JA_NEIN;
                    default -> null;
                };
                case "loom", "stonecutter", "decorated_pot", "carved_pumpkin", "jack_o_lantern" ->
                        k.equals("facing") ? RICHTUNG : null;
                case "lectern" -> switch (k) {
                    case "facing" -> RICHTUNG;
                    case "has_book", "powered" -> JA_NEIN;
                    default -> null;
                };
                case "scaffolding" -> switch (k) {
                    case "bottom" -> JA_NEIN;
                    case "distance" -> zahlen(0, 7);
                    default -> null;
                };
                case "rail" -> k.equals("shape") ? Set.of("north_south", "east_west", "ascending_east", "ascending_west",
                        "ascending_north", "ascending_south", "south_east", "south_west", "north_west", "north_east") : null;
                case "brewing_stand" -> k.startsWith("has_bottle_") ? JA_NEIN : null;
                case "cake" -> k.equals("bites") ? zahlen(0, 6) : null;
                case "composter" -> k.equals("level") ? zahlen(0, 8) : null;
                case "sea_pickle" -> k.equals("pickles") ? zahlen(1, 4) : null;
                case "lightning_rod" -> switch (k) {
                    case "facing" -> RICHTUNG6;
                    case "powered" -> JA_NEIN;
                    default -> null;
                };
                case "chiseled_bookshelf" -> k.equals("facing") ? RICHTUNG : k.matches("slot_[0-5]_occupied") ? JA_NEIN : null;
                case "end_rod", "amethyst_cluster", "large_amethyst_bud", "medium_amethyst_bud", "small_amethyst_bud" -> switch (k) {
                    case "facing" -> RICHTUNG6;
                    case "waterlogged" -> JA_NEIN;
                    default -> null;
                };
                default -> n.equals("candle") || n.endsWith("_candle") ? switch (k) {
                    case "candles" -> zahlen(1, 4);
                    case "lit" -> JA_NEIN;
                    default -> null;
                } : null;
            };
        }
    }
}
