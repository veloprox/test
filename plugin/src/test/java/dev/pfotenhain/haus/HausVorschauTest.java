package dev.pfotenhain.haus;

import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.wirtschaft.Eicheln;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Zeichnet die acht Hausstufen nach {@code build/haus/haeuser.png}: oben das Haus von vorn (Süden),
 * darunter der Grundriss der Innenräume auf Höhe der Tür. Zum Anschauen ohne Server.
 */
class HausVorschauTest {

    private static final Map<String, String> WERTE = Map.of("dach", "mangrove", "wand", "birch");
    /** Pixel pro Block in der Ansicht von vorn und im Grundriss. */
    private static final int BLOCK = 9;
    private static final int FELD = 5;
    private static final int SPALTE = 172;
    private static final int RAND = 12;
    private static final int ANSICHT = 18 * BLOCK;
    private static final int SCHRIFT = 40;
    private static final Raumplan.Box GRUNDRISS = Raumplan.BEREICH;

    private static final int HINTERGRUND = 0xF6EEDF;
    private static final int GRAS = 0x7CB84E;
    private static final int ERDE = 0x8A6440;

    @Test
    void writesHousePreview() throws IOException {
        int stufen = Hausstufe.values().length;
        int breite = 2 * RAND + stufen * SPALTE;
        int planHoehe = (GRUNDRISS.z2() - GRUNDRISS.z1() + 1) * FELD;
        int hoehe = 2 * RAND + ANSICHT + SCHRIFT + planHoehe;
        BufferedImage img = new BufferedImage(breite, hoehe, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(HINTERGRUND));
        g.fillRect(0, 0, breite, hoehe);
        Optional<Font> schrift = schrift();
        for (Hausstufe s : Hausstufe.values()) {
            int x0 = RAND + s.nummer() * SPALTE;
            vonVorn(img, Fassade.plan(s), x0, RAND + ANSICHT);
            grundriss(img, Raumplan.fuer(s), x0 + (SPALTE - (GRUNDRISS.x2() - GRUNDRISS.x1() + 1) * FELD) / 2,
                    RAND + ANSICHT + SCHRIFT);
            if (schrift.isPresent()) {
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setColor(new Color(0x4A3424));
                g.setFont(schrift.get());
                mittig(g, (s.nummer() + 1) + " · " + s.anzeigename(), x0, RAND + ANSICHT + 16);
                g.setColor(new Color(0x8A7058));
                String preis = s.standardPreis() == 0 ? "zum Start" : Eicheln.format(s.standardPreis()) + " Eicheln";
                mittig(g, preis, x0, RAND + ANSICHT + 32);
            }
        }
        g.dispose();
        File dir = new File("build/haus");
        dir.mkdirs();
        File datei = new File(dir, "haeuser.png");
        ImageIO.write(img, "png", datei);
        assertTrue(datei.length() > 0);
    }

    private static void mittig(Graphics2D g, String text, int x0, int y) {
        int w = g.getFontMetrics().stringWidth(text);
        g.drawString(text, x0 + (SPALTE - w) / 2, y);
    }

    /** Die Schrift aus den Paket-Werkzeugen, falls vorhanden (ohne Schrift gibt es keine Beschriftung). */
    private static Optional<Font> schrift() {
        File f = new File("../tools/pack/vendor/VarelaRound-Regular.ttf");
        if (!f.isFile()) return Optional.empty();
        try {
            return Optional.of(Font.createFont(Font.TRUETYPE_FONT, f).deriveFont(12.5f));
        } catch (FontFormatException | IOException e) {
            return Optional.empty();
        }
    }

    // ---- Von vorn ----------------------------------------------------------------------------------

    /** Das Haus von Süden: je Spalte der vorderste Block, weiter hinten etwas dunkler. Boden bei {@code unten}. */
    private static void vonVorn(BufferedImage img, Bauplan p, int x0, int unten) {
        int links = x0 + (SPALTE - p.breite() * BLOCK) / 2;
        // Wiese und Erde unter dem Haus (Schicht 0 liegt auf Bodenhöhe)
        for (int px = x0; px < x0 + SPALTE; px++) {
            for (int py = unten - BLOCK; py < unten + BLOCK / 2; py++) {
                img.setRGB(px, py, py < unten - BLOCK / 2 ? GRAS : ERDE);
            }
        }
        for (int y = 0; y < p.hoehe(); y++) {
            for (int x = 0; x < p.breite(); x++) {
                for (int z = p.tiefe() - 1; z >= 0; z--) {
                    int[] pos = {x, y, z};
                    char c = p.zeichen(pos);
                    if (c == ' ' || c == '.') continue;
                    int rgb = farbe(p.block(c, WERTE));
                    double tiefe = Math.max(0.55, 1 - 0.07 * (p.tiefe() - 1 - z));
                    feld(img, links + x * BLOCK, unten - (y + 1) * BLOCK, BLOCK, dunkler(rgb, tiefe), true);
                    break;
                }
            }
        }
    }

    private static int farbe(String block) {
        String b = block.replace("minecraft:", "");
        if (b.startsWith("glass_pane")) return 0xCDE6EF;
        if (b.startsWith("white_wool")) return 0xF2F0EA;
        if (b.startsWith("mossy_stone")) return 0x7E8C68;
        if (b.startsWith("stone_bricks")) return 0x9A9894;
        if (b.startsWith("bricks")) return 0x9C5643;
        if (b.startsWith("campfire")) return 0xE8A040;
        if (b.startsWith("lantern")) return 0xF2C45C;
        if (b.startsWith("lightning_rod")) return 0xC8784E;
        if (b.startsWith("flowering_azalea")) return 0xB872A8;
        if (b.startsWith("azalea")) return 0x5E8A34;
        if (b.startsWith("spruce_door")) return 0x4E3520;
        if (b.startsWith("spruce_fence")) return 0x5A4027;
        if (b.startsWith("spruce_log")) return 0x3F2B18;
        if (b.startsWith("stripped_spruce")) return 0x8A6640;
        if (b.contains("trapdoor")) return dunkler(holz(b), 0.8);
        if (b.contains("stairs")) return dunkler(holz(b), 0.85);
        return holz(b);
    }

    private static int holz(String b) {
        if (b.startsWith("mangrove")) return 0x7A3A33;
        if (b.startsWith("cherry")) return 0xE2B0AA;
        if (b.startsWith("warped")) return 0x2E6E66;
        if (b.startsWith("dark_oak")) return 0x4A341D;
        if (b.startsWith("acacia")) return 0xAE5E34;
        if (b.startsWith("bamboo")) return 0xC8B45A;
        if (b.startsWith("crimson")) return 0x6C3650;
        if (b.startsWith("birch")) return 0xD8C890;
        if (b.startsWith("pale_oak")) return 0xE4DCD6;
        if (b.startsWith("oak")) return 0xB48C55;
        return 0x76563A; // Fichte
    }

    // ---- Grundriss ---------------------------------------------------------------------------------

    /** Die Innenräume von oben auf Höhe der Tür; Fenster aus der Reihe darüber, die Kellerluke aus dem Boden. */
    private static void grundriss(BufferedImage img, Raumplan r, int x0, int y0) {
        for (int z = GRUNDRISS.z1(); z <= GRUNDRISS.z2(); z++) {
            for (int x = GRUNDRISS.x1(); x <= GRUNDRISS.x2(); x++) {
                Integer rgb = planFarbe(r, x, z);
                if (rgb == null) continue;
                feld(img, x0 + (x - GRUNDRISS.x1()) * FELD, y0 + (z - GRUNDRISS.z1()) * FELD, FELD, rgb, false);
            }
        }
    }

    private static Integer planFarbe(Raumplan r, int x, int z) {
        Optional<Raumplan.Teil> fenster = r.stein(x, 2, z).map(Raumplan.Stein::teil).filter(t -> t == Raumplan.Teil.FENSTER);
        if (fenster.isPresent()) return 0x8CC8DE;
        if (r.stein(x, 0, z).map(Raumplan.Stein::teil).filter(t -> t == Raumplan.Teil.LUKE).isPresent()) return 0x5A3E24;
        Optional<Raumplan.Stein> stein = r.stein(x, 1, z);
        if (stein.isPresent()) {
            return switch (stein.get().teil()) {
                case WAND, RAHMEN -> 0x7A5A3C;
                case TUER -> 0x3A2716;
                case LAGER -> 0xA8692E;
                case LEITER -> 0xC9A066;
                case LUKE -> 0x5A3E24;
                default -> null; // Ausblick hinter den Fenstern und Holz hinter der Tür: nicht zeichnen
            };
        }
        return r.frei(x, 1, z) ? 0xE9D3A9 : null;
    }

    // ---- Hilfen ------------------------------------------------------------------------------------

    private static void feld(BufferedImage img, int px, int py, int n, int rgb, boolean kante) {
        int rand = dunkler(rgb, 0.88);
        for (int dy = 0; dy < n; dy++) {
            for (int dx = 0; dx < n; dx++) {
                int x = px + dx;
                int y = py + dy;
                if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) continue;
                boolean r = kante && (dx == n - 1 || dy == n - 1);
                img.setRGB(x, y, r ? rand : rgb);
            }
        }
    }

    private static int dunkler(int rgb, double f) {
        int r = (int) Math.round(((rgb >> 16) & 0xFF) * f);
        int g = (int) Math.round(((rgb >> 8) & 0xFF) * f);
        int b = (int) Math.round((rgb & 0xFF) * f);
        return (r << 16) | (g << 8) | b;
    }
}
