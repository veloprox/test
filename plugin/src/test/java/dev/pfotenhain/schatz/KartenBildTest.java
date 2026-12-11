package dev.pfotenhain.schatz;

import dev.pfotenhain.stadt.Parzellen;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.Stadtnamen;
import dev.pfotenhain.stadt.StadtLayout.Punkt;
import org.bukkit.map.MapPalette;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Zaras Skizze: Kreuz, Haus und Rand liegen richtig. Schreibt außerdem eine Vorschau nach
 * {@code build/schatz/} (in den Farben der Minecraft-Kartenpalette, vierfach vergrößert).
 */
class KartenBildTest {

    private static final File ORDNER = new File("build/schatz");

    private static int[] bild(StadtLayout l, Punkt kreuz, boolean gefunden, String titel) {
        return KartenBild.malen(new KartenBild.Eingabe(l, Set.of(0, 2, 3), titel, kreuz.x(), kreuz.z(), gefunden));
    }

    @Test
    void kreuzRandUndHaus() {
        StadtLayout l = StadtLayout.erzeugen(4711L);
        Punkt k = Schatz.stelle(l.schatzstellen(), 99L).orElseThrow();
        int[] img = bild(l, k, false, "Fuchsbau");
        assertEquals(KartenBild.N * KartenBild.N, img.length);
        int kx = KartenBild.mitte(k.x());
        int kz = KartenBild.mitte(k.z());
        assertEquals(KartenBild.KREUZ, img[kz * KartenBild.N + kx], "Kreuzmitte");
        assertEquals(KartenBild.KREUZ, img[(kz - 3) * KartenBild.N + kx - 3], "Kreuzarm");
        // Ecken sind eingerissen (durchsichtig), die Mitte nie
        assertEquals(0, img[0] >>> 24);
        assertEquals(0, img[KartenBild.N * KartenBild.N - 1] >>> 24);
        int mitte = (KartenBild.N / 2) * KartenBild.N + KartenBild.N / 2;
        assertEquals(0xFF, img[mitte] >>> 24);
        // das eigene Haus hat ein rotes Dach
        Punkt h = l.haus();
        int hx = KartenBild.mitte(h.x());
        int hz = KartenBild.mitte(h.z());
        boolean dach = false;
        for (int y = hz - 6; y <= hz; y++) {
            if (img[y * KartenBild.N + hx] == KartenBild.DACH) dach = true;
        }
        assertTrue(dach, "Dach des Hauses");
    }

    @Test
    void ausgegrabenIstBlass() {
        StadtLayout l = StadtLayout.erzeugen(4711L);
        Punkt k = Schatz.stelle(l.schatzstellen(), 99L).orElseThrow();
        int[] img = bild(l, k, true, "Fuchsbau");
        int kx = KartenBild.mitte(k.x());
        int kz = KartenBild.mitte(k.z());
        assertEquals(KartenBild.KREUZ_BLASS, img[kz * KartenBild.N + kx]);
        for (int v : img) assertFalse(v == KartenBild.KREUZ, "kein kräftiges Rot mehr");
    }

    @Test
    void schriftOhneUnbekannteZeichen() {
        assertEquals("Grosse Wiese", KartenBild.lesbar("Große Wiese"));
        assertEquals("Mondsee", KartenBild.lesbar("Mond☾see"));
        // ein sehr langer Name wird gekürzt statt über den Rand zu laufen
        int[] img = bild(StadtLayout.erzeugen(1L), Schatz.stelle(StadtLayout.erzeugen(1L).schatzstellen(), 3L).orElseThrow(),
                false, "Sehr sehr sehr lange Stadt mit Namen");
        assertEquals(0, img[(KartenBild.N - 10) * KartenBild.N] >>> 24, "Rand bleibt eingerissen");
    }

    @Test
    void wellen() {
        int n = 0;
        for (int y = 0; y < 14; y++) {
            for (int x = 0; x < 20; x++) if (KartenBild.welle(x, y)) n++;
        }
        assertTrue(n > 10 && n < 60, "Wellen: " + n);
    }

    @SuppressWarnings("deprecation") // getColor: zum Nachbilden der Kartenpalette in der Vorschau
    @Test
    void vorschau() throws IOException {
        ORDNER.mkdirs();
        long[] seeds = {4711L, 12L, 2026L, -5L};
        BufferedImage alle = new BufferedImage(4 * (KartenBild.N * 3 + 8), 2 * (KartenBild.N * 3 + 8), BufferedImage.TYPE_INT_ARGB);
        Map<Integer, Integer> palette = new HashMap<>();
        for (int i = 0; i < seeds.length * 2; i++) {
            StadtLayout l = StadtLayout.erzeugen(seeds[i % seeds.length]);
            Punkt k = Schatz.stelle(l.schatzstellen(), seeds[i % seeds.length] * 31 + i).orElseThrow();
            int[] img = bild(l, k, i >= seeds.length, i % 2 == 0 ? "Fuchsbau" : "Kleeblattweiler");
            int ox = (i % 4) * (KartenBild.N * 3 + 8);
            int oy = (i / 4) * (KartenBild.N * 3 + 8);
            for (int y = 0; y < KartenBild.N; y++) {
                for (int x = 0; x < KartenBild.N; x++) {
                    int c = img[y * KartenBild.N + x];
                    int argb;
                    if ((c >>> 24) == 0) {
                        argb = 0xFFD8C89A; // Kartenpapier von Minecraft (ungefähr)
                    } else {
                        argb = palette.computeIfAbsent(c, v -> MapPalette.getColor(MapPalette.matchColor(new Color(v))).getRGB());
                    }
                    for (int dy = 0; dy < 3; dy++) {
                        for (int dx = 0; dx < 3; dx++) alle.setRGB(ox + x * 3 + dx, oy + y * 3 + dy, argb);
                    }
                }
            }
        }
        ImageIO.write(alle, "png", new File(ORDNER, "karten.png"));
        assertTrue(new File(ORDNER, "karten.png").isFile());
    }

    @Test
    void stadtplanZeigtHausGrundstueckeUndSetzling() {
        StadtLayout l = StadtLayout.erzeugen(4711L);
        int[] img = KartenBild.stadtplan(l, "Kleebach");
        Punkt b = l.gruendungsbaum();
        assertEquals(KartenBild.STAMM, img[KartenBild.mitte(b.z()) * KartenBild.N + KartenBild.mitte(b.x())], "Setzling");
        Punkt h = l.haus();
        boolean dach = false;
        for (int y = KartenBild.mitte(h.z()) - 6; y <= KartenBild.mitte(h.z()); y++) {
            if (img[y * KartenBild.N + KartenBild.mitte(h.x())] == KartenBild.DACH) dach = true;
        }
        assertTrue(dach, "das künftige Haus");
        for (Punkt g : l.grundstuecke()) {
            int x = KartenBild.mitte(g.x());
            int y = KartenBild.mitte(g.z()) - 4;
            if (x > 12 && y > 12 && x < KartenBild.N - 12 && y < KartenBild.N - 20) {
                assertEquals(KartenBild.BRETT, img[y * KartenBild.N + x], "Zaun um Grundstück " + g);
            }
        }
        for (int v : img) assertFalse(v == KartenBild.KREUZ || v == KartenBild.KREUZ_RAND, "kein Kreuz");
    }

    /** Vier Gegenden einer Zelle, wie man sie bei der Stadtwahl durchblättert (für die Doku). */
    @Test
    void stadtwahlVorschau() throws IOException {
        File ordner = new File("build/stadt");
        ordner.mkdirs();
        Parzellen.Zelle z = Parzellen.spirale(3);
        int[][] bilder = new int[4][];
        for (int v = 0; v < 4; v++) {
            StadtLayout l = StadtLayout.erzeugen(Parzellen.seed(2026L, z, v));
            bilder[v] = KartenBild.stadtplan(l, Stadtnamen.vorschlag(l.seed(), List.of()));
        }
        File f = new File(ordner, "stadtwahl.png");
        ImageIO.write(nebeneinander(bilder), "png", f);
        assertTrue(f.isFile());
    }

    /** Karten in den Farben der Minecraft-Palette, dreifach vergrößert, nebeneinander. */
    @SuppressWarnings("deprecation") // getColor: zum Nachbilden der Kartenpalette
    private static BufferedImage nebeneinander(int[][] bilder) {
        int feld = KartenBild.N * 3 + 8;
        BufferedImage alle = new BufferedImage(bilder.length * feld, feld, BufferedImage.TYPE_INT_ARGB);
        Map<Integer, Integer> palette = new HashMap<>();
        for (int i = 0; i < bilder.length; i++) {
            for (int y = 0; y < KartenBild.N; y++) {
                for (int x = 0; x < KartenBild.N; x++) {
                    int c = bilder[i][y * KartenBild.N + x];
                    int argb = (c >>> 24) == 0 ? 0xFFD8C89A
                            : palette.computeIfAbsent(c, v -> MapPalette.getColor(MapPalette.matchColor(new Color(v))).getRGB());
                    for (int dy = 0; dy < 3; dy++) {
                        for (int dx = 0; dx < 3; dx++) alle.setRGB(i * feld + 4 + x * 3 + dx, 4 + y * 3 + dy, argb);
                    }
                }
            }
        }
        return alle;
    }
}
