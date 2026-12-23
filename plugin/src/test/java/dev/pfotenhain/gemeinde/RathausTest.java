package dev.pfotenhain.gemeinde;

import dev.pfotenhain.gasse.Iso;
import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.StadtLayout;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Das Rathaus: Plan, Mira, Schilder, Tür und ob es in (fast) jeder Stadt Platz findet. */
class RathausTest {

    private static final Map<String, int[]> RICHTUNG = Map.of("north", new int[]{0, -1}, "south", new int[]{0, 1},
            "east", new int[]{1, 0}, "west", new int[]{-1, 0});

    @Test
    void miraStandsFreeBehindTheCounterAndLooksAtTheDoor() {
        for (int v = 0; v < 4; v++) {
            Bauplan p = Rathaus.plan(v);
            int[] m = Rathaus.stelle(v, Rathaus.FIGUR);
            assertEquals(1, p.finde(Rathaus.FIGUR).size(), "genau ein Platz für Mira");
            assertEquals('.', p.zeichen(m[0], m[1] + 1, m[2]), "über Mira ist Luft");
            assertTrue(fest(p, m[0], m[1] - 1, m[2]), "Mira steht auf festem Boden");
            int[] r = Bauplatz.richtung(v);
            double[] f = Rathaus.figur(new int[]{0, 0, v});
            double blick = Math.toRadians(f[3]);
            assertEquals(r[0], -Math.sin(blick), 1e-9, "Mira schaut zur Vorderseite (Drehung " + v + ")");
            assertEquals(r[1], Math.cos(blick), 1e-9, "Mira schaut zur Vorderseite (Drehung " + v + ")");
        }
    }

    @Test
    void theDoorLeadsFromTheSquareToMira() {
        for (int v = 0; v < 4; v++) {
            Bauplan p = Rathaus.plan(v);
            int[] t = Rathaus.tuer(v);
            int[] r = Bauplatz.richtung(v);
            // vor der Tür die Stufe (ein fester Block auf Bodenhöhe, darüber frei)
            assertTrue(fest(p, t[0] + r[0], 0, t[2] + r[1]), "Stufe vor der Tür");
            assertFalse(fest(p, t[0] + r[0], 1, t[2] + r[1]), "vor der Tür ist frei");
            // hinter der Tür zwei Felder frei (Teppich zählt als frei)
            assertTrue(begehbar(p, t[0] - r[0], 1, t[2] - r[1]), "hinter der Tür frei");
            assertEquals('.', p.zeichen(t[0] - r[0], 2, t[2] - r[1]), "hinter der Tür frei");
            // zu Mira führt ein freier Gang (Teppich oder Luft) in Laufrichtung
            int[] m = Rathaus.stelle(v, Rathaus.FIGUR);
            assertEquals(t[0] * Math.abs(r[1]) + t[2] * Math.abs(r[0]), m[0] * Math.abs(r[1]) + m[2] * Math.abs(r[0]),
                    "Mira steht der Tür gegenüber");
        }
    }

    @Test
    void theSignsHangWhereThePluginWritesThem() {
        for (int v = 0; v < 4; v++) {
            Bauplan p = Rathaus.plan(v);
            for (char c : Rathaus.SCHILDER) {
                assertEquals(1, p.finde(c).size(), "Schild " + c);
                String id = p.palette().get(c);
                assertTrue(id.contains("_wall_sign["), id);
            }
            // das Schild über der Tür zeigt nach draußen, die Aushänge drinnen zur Tür
            int[] r = Bauplatz.richtung(v);
            for (char c : Rathaus.SCHILDER) {
                String richtung = p.palette().get(c).replaceAll(".*facing=([a-z]+).*", "$1");
                assertTrue(Arrays.equals(r, RICHTUNG.get(richtung)), "Schild " + c + " schaut nach " + richtung);
            }
        }
    }

    /** Wer beim Bau auf dem Platz steht, landet mitten vor der Tür (RathausService). */
    @Test
    void theMiddleOfTheForecourtIsRightInFrontOfTheDoor() {
        for (int v = 0; v < 4; v++) {
            int[] k = {5, -7, v};
            int[] t = Rathaus.tuer(v);
            int[] r = Bauplatz.richtung(v);
            int[] vor = Rathaus.vorplatz(k).get(2);
            assertEquals(k[0] + t[0] + 2 * r[0], vor[0], "Drehung " + v);
            assertEquals(k[1] + t[2] + 2 * r[1], vor[1], "Drehung " + v);
            int[] f = Rathaus.flaeche(k);
            assertFalse(vor[0] >= f[0] && vor[0] <= f[2] && vor[1] >= f[1] && vor[1] <= f[3], "vor dem Haus, nicht darin");
        }
    }

    @Test
    void insideIsTheFloorAroundMira() {
        int[] k = {0, 0, 0};
        int[] innen = Rathaus.innen(k);
        int[] m = Rathaus.stelle(0, Rathaus.FIGUR);
        assertTrue(innen[0] <= m[0] && m[0] <= innen[2] && innen[1] <= m[2] && m[2] <= innen[3], "Mira steht drinnen");
        int[] t = Rathaus.tuer(0);
        assertFalse(innen[1] <= t[2] && t[2] <= innen[3] && innen[0] <= t[0] && t[0] <= innen[2], "Tür ist in der Wand");
        assertTrue(Rathaus.decke() >= 4, "Decke hoch genug");
    }

    @Test
    void almostEveryTownHasRoomForATownHall() {
        int gefunden = 0;
        int ohneFaellen = 0;
        int gefaellt = 0;
        double weg = 0;
        int[] seiten = new int[4];
        int n = 400;
        for (long seed = 1; seed <= n; seed++) {
            StadtLayout l = StadtLayout.erzeugen(seed * 7919);
            List<int[]> tafel = new ArrayList<>();
            for (int[] k : Tafel.kandidaten(l)) {
                if (Tafel.passt(l, k, List.of())) {
                    tafel.add(Tafel.flaeche(k));
                    break;
                }
            }
            int[] r = Rathaus.suchen(l, tafel);
            if (r == null) continue;
            gefunden++;
            seiten[r[2]]++;
            int baeume = Rathaus.baeumeImWeg(l, r).size();
            if (baeume == 0) ohneFaellen++;
            gefaellt += baeume;
            assertTrue(Rathaus.passt(l, r, tafel, -1));
            assertFalse(Rathaus.passt(l, r, Rathaus.belegung(r), -1), "besetzt ist besetzt");
            assertTrue(baeume <= 3, "Seed " + seed * 7919 + ": " + baeume + " Bäume müssten weichen");
            // die Vorderseite zeigt zum Platz
            int[] d = Bauplatz.richtung(r[2]);
            double[] f = Rathaus.vorDerTuer(r);
            int zurMitte = (int) Math.signum((l.platz().x() - f[0]) * d[0] + (l.platz().z() - f[2]) * d[1]);
            assertEquals(1, zurMitte, "Seed " + seed * 7919 + ": Tür zeigt vom Platz weg");
            weg += Math.hypot(f[0] - l.platz().x(), f[2] - l.platz().z());
        }
        System.out.println("Rathaus: " + gefunden + " von " + n + " Städten, davon ohne Fällen " + ohneFaellen
                + ", gefällt insgesamt " + gefaellt + ", Seiten N/W/S/O " + Arrays.toString(seiten)
                + String.format(", vor der Tür im Schnitt %.1f Blöcke von der Platzmitte", weg / Math.max(1, gefunden)));
        assertTrue(gefunden >= n * 99 / 100, "nur " + gefunden + " von " + n + " Städten haben Platz");
    }

    @Test
    void theBoardKeepsAwayFromTheTownHall() {
        for (long seed = 1; seed <= 60; seed++) {
            StadtLayout l = StadtLayout.erzeugen(seed * 104729);
            int[] r = Rathaus.suchen(l, List.of());
            if (r == null) continue;
            for (int[] k : Tafel.kandidaten(l)) {
                if (!Tafel.passt(l, k, Rathaus.belegung(r))) continue;
                int[] f = Tafel.flaeche(k);
                for (int[] b : Rathaus.belegung(r)) assertFalse(Rathaus.ueberlappt(f, b), "Tafel im Rathaus");
            }
        }
    }

    /**
     * Keine Prüfung, sondern eine Vorschau nach build/stadt/: das Rathaus allein und am Platz von drei
     * Städten (ohne die Bäume, die Bruno dafür fällt).
     */
    @Test
    void writesPreview() throws IOException {
        File ordner = new File("build/stadt");
        assertTrue(ordner.isDirectory() || ordner.mkdirs());
        Bauplan p = Rathaus.bauplan();
        Iso iso = new Iso(10);
        for (int z = -1; z <= p.tiefe() + 2; z++) {
            for (int x = -1; x <= p.breite(); x++) iso.add(x, 0, z, "minecraft:grass_block");
        }
        for (int[] pos : p.zellen()) iso.add(pos[0], pos[1], pos[2], p.block(p.zeichen(pos), Map.of()));
        int[] m = Rathaus.stelle(0, Rathaus.FIGUR);
        iso.add(m[0], m[1], m[2], "minecraft:orange_wool");
        iso.add(m[0], m[1] + 1, m[2], "minecraft:orange_wool");
        ImageIO.write(Iso.nebeneinander(iso.bild(0), iso.bild(3), iso.bild(2), iso.bild(0, 3)), "png", new File(ordner, "rathaus.png"));
        List<java.awt.image.BufferedImage> staedte = new ArrayList<>();
        for (long seed : new long[]{7919, 2 * 7919, 3 * 7919, 4 * 7919}) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            Iso stadt = new Iso(4);
            int pz = l.platz().z();
            for (int z = pz - 36; z <= pz + 36; z++) {
                for (int x = -36; x <= 36; x++) {
                    int h = l.hoehe(x, z);
                    stadt.add(x, h - 1, z, l.unter(x, z).id);
                    stadt.add(x, h, z, l.oben(x, z).id);
                    for (int y = h + 1; y <= l.wasser(x, z); y++) stadt.add(x, y, z, "minecraft:water");
                    for (StadtLayout.Stueck st : l.stuecke(x, z)) stadt.add(x, st.y(), z, st.block());
                }
            }
            int[] r = Rathaus.suchen(l, List.of());
            assertNotNull(r, "Seed " + seed);
            List<StadtLayout.Baum> gefaellt = Rathaus.baeumeImWeg(l, r);
            for (StadtLayout.Baum b : l.baeume()) {
                if (Math.abs(b.x()) > 36 || Math.abs(b.z() - pz) > 36 || gefaellt.contains(b)) continue;
                int h = l.hoehe(b.x(), b.z());
                for (int y = 1; y <= 4; y++) stadt.add(b.x(), h + y, b.z(), "minecraft:oak_log");
                for (int dz = -2; dz <= 2; dz++) {
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int y = 4; y <= 6; y++) {
                            if (dx * dx + dz * dz + (y - 5) * (y - 5) <= 5 && (dx != 0 || dz != 0 || y > 4)) {
                                stadt.add(b.x() + dx, h + y, b.z() + dz, "minecraft:oak_leaves");
                            }
                        }
                    }
                }
            }
            Bauplan rp = Rathaus.plan(r[2]);
            for (int[] pos : rp.zellen()) stadt.add(r[0] + pos[0], StadtLayout.BODEN + pos[1], r[1] + pos[2], rp.block(rp.zeichen(pos), Map.of()));
            for (int[] k : Tafel.kandidaten(l)) {
                if (!Tafel.passt(l, k, Rathaus.belegung(r))) continue;
                Bauplan tp = Tafel.plan(k[2]);
                for (int[] pos : tp.zellen()) stadt.add(k[0] + pos[0], StadtLayout.BODEN + pos[1], k[1] + pos[2], tp.block(tp.zeichen(pos), Map.of()));
                break;
            }
            staedte.add(stadt.bild(0));
        }
        ImageIO.write(Iso.nebeneinander(staedte.toArray(java.awt.image.BufferedImage[]::new)), "png", new File(ordner, "rathaus-am-platz.png"));
    }

    private static boolean begehbar(Bauplan p, int x, int y, int z) {
        char c = p.zeichen(x, y, z);
        return c == '.' || c == Rathaus.FIGUR || (c != ' ' && p.palette().get(c).contains("carpet"));
    }

    private static boolean fest(Bauplan p, int x, int y, int z) {
        char c = p.zeichen(x, y, z);
        if (c == ' ' && y == 0) return true; // Boden der Welt
        if (c == ' ' || c == '.' || c == Rathaus.FIGUR) return false;
        String id = p.palette().get(c);
        assertNotNull(id);
        return !id.contains("carpet") && !id.contains("_sign") && !id.contains("door") && !id.contains("trapdoor")
                && !id.contains("lantern") && !id.contains("banner") && !id.contains("potted");
    }
}
