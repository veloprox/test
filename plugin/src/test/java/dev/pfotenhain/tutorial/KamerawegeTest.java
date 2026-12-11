package dev.pfotenhain.tutorial;

import dev.pfotenhain.gasse.Gassenplan;
import dev.pfotenhain.gasse.LindengasseLayout;
import dev.pfotenhain.gemeinde.Rathaus;
import dev.pfotenhain.stadt.StadtLayout;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Die Kamera fliegt nirgends durch Bäume, Dächer oder Hügel, bleibt in der Stadt und landet vor der
 * eigenen Haustür. Zeichnet die Fahrten außerdem nach {@code build/tutorial/} (Karte und Höhenprofil).
 */
class KamerawegeTest {

    private static final File ORDNER = new File("build/tutorial");
    private static final double AUGE = 1.62;

    static Kamerawege.Ziel tuer(StadtLayout l) {
        StadtLayout.Punkt t = l.hausTuer();
        double x = t.x() + 0.5;
        double y = StadtLayout.BODEN + 1 + AUGE;
        double z = t.z() + 0.5;
        return new Kamerawege.Ziel(x, y, z, x, y, z - 10);
    }

    static Kamerawege.Hoehen hoehen(StadtLayout l) {
        Kamerawege.Hoehen h = Kamerawege.hoehen(l);
        int[] k = Rathaus.suchen(l, List.of());
        if (k != null) Kamerawege.rathaus(h, Rathaus.flaeche(k), Rathaus.plan(k[2]).hoehe());
        return h;
    }

    static Gassenplan plaene() {
        List<String> probleme = new ArrayList<>();
        Gassenplan g = Gassenplan.laden(YamlConfiguration.loadConfiguration(new File("src/main/resources/lindengasse.yml")),
                probleme);
        assertEquals(List.of(), probleme);
        return g;
    }

    /**
     * Wo Neue in der Lindengasse ankommen: 2,5 Blöcke vor Mira am Bahnhof, mit Blick zu ihr (wie
     * LindengasseService.vorFigur), als Ziel in Augenhöhe.
     */
    static Kamerawege.Ziel ankunft() {
        Gassenplan.Haus bahnhof = plaene().haus("bahnhof").orElseThrow();
        Gassenplan.Stelle mira = Gassenplan.finde(bahnhof, Gassenplan.FIGUR).getFirst();
        double r = Math.toRadians(Gassenplan.blick(bahnhof));
        double x = mira.x() + 0.5 - Math.sin(r) * 2.5;
        double z = mira.z() + 0.5 + Math.cos(r) * 2.5;
        double y = mira.y() + AUGE;
        return new Kamerawege.Ziel(x, y, z, mira.x() + 0.5, y, mira.z() + 0.5);
    }

    /**
     * Prüft eine Fahrt: Abstand überall (bei einer Landung bis auf den letzten Abschnitt), Grenze,
     * Höhe, Länge, Untertitel und wo sie endet.
     */
    private static void pruefen(String name, List<Bahn.Wegpunkt> w, Kamerawege.Hoehen h, int grenze, Kamerawege.Ziel ziel,
                                boolean landet) {
        Bahn b = new Bahn(w);
        for (int i = 0; i < w.size() - (landet ? 2 : 1); i++) {
            double fehlt = Kamerawege.fehlt(b, h, i);
            assertTrue(fehlt <= 0.02, name + ": Abschnitt " + i + " kommt " + fehlt + " Blöcke zu nah an etwas heran");
        }
        for (int k = 0; k <= 600; k++) {
            Bahn.Stand s = b.stand(k / 600.0);
            assertTrue(Math.abs(s.x()) <= grenze && Math.abs(s.z()) <= grenze, name + ": außerhalb der Grenze bei " + s);
            assertTrue(s.y() <= StadtLayout.BODEN + Kamerawege.HOECHSTENS + 4, name + ": zu hoch bei " + s);
        }
        assertTrue(b.laenge() > 100 && b.laenge() < 450, name + ": Länge " + b.laenge());
        if (landet) {
            Bahn.Stand e = b.stand(1);
            assertEquals(ziel.x(), e.x(), 1e-6);
            assertEquals(ziel.y(), e.y(), 1e-6);
            assertEquals(ziel.z(), e.z(), 1e-6);
        }
        // jeder Wegpunkt außer Start und Landung zeigt einen Untertitel
        for (int i = 1; i < w.size() - (landet ? 1 : 0); i++) assertTrue(w.get(i).text() != null, name + ": Wegpunkt " + i + " ohne Text");
    }

    private static boolean landet(List<Bahn.Wegpunkt> w, Kamerawege.Ziel ziel) {
        Bahn.Wegpunkt e = w.getLast();
        return e.x() == ziel.x() && e.y() == ziel.y() && e.z() == ziel.z();
    }

    @Test
    void townFlightsStayAboveEverythingAndLandAtTheDoor() {
        int gelandet = 0;
        int staedte = 120;
        for (long seed = 1; seed <= staedte; seed++) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            Kamerawege.Hoehen h = hoehen(l);
            Kamerawege.Ziel ziel = tuer(l);
            List<Bahn.Wegpunkt> w = Kamerawege.stadt(l, h, ziel);
            boolean landet = landet(w, ziel);
            pruefen("Stadt " + seed, w, h, StadtLayout.GRENZE, ziel, landet);
            if (!landet) {
                assertEquals(4, w.size(), "Stadt " + seed + ": ohne Landung endet die Fahrt über dem Haus");
                continue;
            }
            gelandet++;
            // Landung von vorn oder von der Seite, nie von hinten durchs Haus
            StadtLayout.Punkt haus = l.haus();
            Bahn.Wegpunkt vor = w.get(w.size() - 2);
            assertTrue(vor.z() >= haus.z() + 5, "Stadt " + seed + ": Landung von vorn");
            double landung = Kamerawege.landungFehlt(new Bahn(w), h, w.size() - 2, Kamerawege.grundstueck(l));
            assertTrue(landung <= 0.02, "Stadt " + seed + ": Die Landung streift etwas (" + landung + ")");
        }
        assertTrue(gelandet >= staedte * 9 / 10, "nur " + gelandet + " von " + staedte + " Fahrten landen vor der Tür");
    }

    @Test
    void oldTownsGetTheirFlightToo() {
        for (long seed = 1; seed <= 20; seed++) {
            StadtLayout l = StadtLayout.erzeugen(seed, StadtLayout.ALTE_FASSUNG);
            Kamerawege.Hoehen h = hoehen(l);
            List<Bahn.Wegpunkt> w = Kamerawege.stadt(l, h, tuer(l));
            pruefen("alte Stadt " + seed, w, h, StadtLayout.GRENZE, tuer(l), landet(w, tuer(l)));
        }
    }

    @Test
    void gasseFlightStaysAboveRoofsAndLindens() {
        Kamerawege.Hoehen h = Kamerawege.hoehen(LindengasseLayout.get(), plaene());
        List<Bahn.Wegpunkt> w = Kamerawege.gasse(h, ankunft(), "Mira");
        pruefen("Lindengasse", w, h, LindengasseLayout.GRENZE, ankunft(), true);
        assertTrue(Kamerawege.landungFehlt(new Bahn(w), h, w.size() - 2, (x, z) -> false) <= 0.02, "Landung am Bahnhof");
        // Der Weg ist so geplant, dass kaum etwas angehoben werden muss: Er fliegt über die Gasse, nicht durch Dächer
        List<Bahn.Wegpunkt> roh = Kamerawege.gasseRoh(ankunft(), "Mira");
        for (int i = 0; i < w.size(); i++) {
            assertTrue(w.get(i).y() - roh.get(i).y() <= 6, "Wegpunkt " + i + " musste um " + (w.get(i).y() - roh.get(i).y()) + " angehoben werden");
        }
    }

    // ---- Bilder -----------------------------------------------------------------------------------

    @Test
    void zeichnen() throws IOException {
        ORDNER.mkdirs();
        List<BufferedImage> bilder = new ArrayList<>();
        for (long seed : new long[]{3, 42, 20261207}) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            Kamerawege.Hoehen h = hoehen(l);
            List<Bahn.Wegpunkt> w = Kamerawege.stadt(l, h, tuer(l));
            bilder.add(bild(StadtLayout.R, (x, z) -> stadtFarbe(l, h, x, z), w, h));
        }
        ImageIO.write(nebeneinander(bilder), "png", new File(ORDNER, "kamerafahrt-stadt.png"));
        LindengasseLayout g = LindengasseLayout.get();
        Kamerawege.Hoehen h = Kamerawege.hoehen(g, plaene());
        List<Bahn.Wegpunkt> w = Kamerawege.gasse(h, ankunft(), "Mira");
        ImageIO.write(bild(LindengasseLayout.R, (x, z) -> gassenFarbe(g, h, x, z), w, h), "png",
                new File(ORDNER, "kamerafahrt-lindengasse.png"));
        assertTrue(new File(ORDNER, "kamerafahrt-lindengasse.png").isFile());
    }

    private static int stadtFarbe(StadtLayout l, Kamerawege.Hoehen h, int x, int z) {
        int boden = l.oberflaeche(x, z);
        int farbe = switch (l.feld(x, z)) {
            case FLUSS, TEICH, MEER -> 0x3F76E4;
            case SAND -> 0xDBD3A0;
            case WALD -> 0x4E8A3A;
            case PLATZ, RAMPE -> 0xA8A29A;
            case BAHNSTEIG, GLEIS -> 0x7A7670;
            default -> 0x7CBD4B;
        };
        if (h.oben(x, z) - boden >= 4) farbe = l.feld(x, z) == StadtLayout.Feld.GRAS || l.feld(x, z) == StadtLayout.Feld.WALD
                ? 0x2F5F27 : 0x9B6B43;
        return schattieren(farbe, boden);
    }

    private static int gassenFarbe(LindengasseLayout l, Kamerawege.Hoehen h, int x, int z) {
        int boden = Math.max(l.hoehe(x, z), l.wasser(x, z));
        String oben = l.oben(x, z);
        int farbe;
        if (l.wasser(x, z) > 0) farbe = 0x3F76E4;
        else if (oben.contains("grass") || oben.contains("moss") || oben.contains("dirt")) farbe = 0x7CBD4B;
        else if (oben.contains("sand") || oben.contains("gravel")) farbe = 0xDBD3A0;
        else farbe = 0xA8A29A;
        if (h.oben(x, z) - boden >= 4) farbe = oben.contains("grass") || oben.contains("moss") || oben.contains("dirt") ? 0x2F5F27 : 0x9B6B43;
        return schattieren(farbe, boden);
    }

    private static int schattieren(int rgb, int hoehe) {
        double f = Math.max(0.6, Math.min(1.2, 0.85 + (hoehe - 64) * 0.03));
        int r = (int) Math.min(255, ((rgb >> 16) & 255) * f);
        int g = (int) Math.min(255, ((rgb >> 8) & 255) * f);
        int b = (int) Math.min(255, (rgb & 255) * f);
        return (r << 16) | (g << 8) | b;
    }

    /** Karte (2 Pixel je Block) mit der Fahrt in Rot und darunter das Höhenprofil: Kamera rot, Hindernisse grau. */
    private static BufferedImage bild(int r, IntBinaryOperator farbe, List<Bahn.Wegpunkt> w, Kamerawege.Hoehen h) {
        int s = 2;
        int karte = 2 * r * s;
        int profil = 220;
        BufferedImage bild = new BufferedImage(karte, karte + profil, BufferedImage.TYPE_INT_RGB);
        for (int z = -r; z < r; z++) {
            for (int x = -r; x < r; x++) {
                int c = farbe.applyAsInt(x, z);
                for (int dz = 0; dz < s; dz++) {
                    for (int dx = 0; dx < s; dx++) bild.setRGB((x + r) * s + dx, (z + r) * s + dz, c);
                }
            }
        }
        Graphics2D g = bild.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Bahn b = new Bahn(w);
        int n = 900;
        g.setStroke(new BasicStroke(2.2f));
        g.setColor(new Color(0xE0, 0x30, 0x30));
        Bahn.Stand vorher = b.stand(0);
        for (int i = 1; i <= n; i++) {
            Bahn.Stand st = b.stand(i / (double) n);
            g.drawLine((int) ((vorher.x() + r) * s), (int) ((vorher.z() + r) * s), (int) ((st.x() + r) * s), (int) ((st.z() + r) * s));
            vorher = st;
        }
        for (int i = 0; i < w.size(); i++) {
            Bahn.Wegpunkt p = w.get(i);
            int px = (int) ((p.x() + r) * s);
            int pz = (int) ((p.z() + r) * s);
            g.setColor(i == w.size() - 1 ? Color.WHITE : new Color(0xFF, 0xD0, 0x40));
            g.fillOval(px - 5, pz - 5, 10, 10);
            // Blickrichtung
            g.setColor(new Color(255, 255, 255, 160));
            g.drawLine(px, pz, (int) ((p.blickX() + r) * s), (int) ((p.blickZ() + r) * s));
        }
        // Höhenprofil
        g.setColor(new Color(0x20, 0x22, 0x28));
        g.fillRect(0, karte, karte, profil);
        int y0 = 56;
        double py = 2.0;
        for (int i = 0; i <= n; i++) {
            double f = i / (double) n;
            Bahn.Stand st = b.stand(f);
            int px = (int) (f * (karte - 1));
            int hinder = h.umkreis(st.x(), st.z(), Kamerawege.UMKREIS) + 1;
            g.setColor(new Color(0x80, 0x80, 0x80));
            g.drawLine(px, karte + profil - 1, px, karte + profil - 1 - (int) ((hinder - y0) * py));
            g.setColor(new Color(0xE0, 0x30, 0x30));
            g.fillRect(px, karte + profil - 1 - (int) ((st.y() - y0) * py), 2, 2);
        }
        g.dispose();
        return bild;
    }

    private static BufferedImage nebeneinander(List<BufferedImage> bilder) {
        int breite = 0;
        int hoehe = 0;
        for (BufferedImage b : bilder) {
            breite += b.getWidth() + 8;
            hoehe = Math.max(hoehe, b.getHeight());
        }
        BufferedImage alle = new BufferedImage(breite - 8, hoehe, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = alle.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, alle.getWidth(), hoehe);
        int x = 0;
        for (BufferedImage b : bilder) {
            g.drawImage(b, x, 0, null);
            x += b.getWidth() + 8;
        }
        g.dispose();
        return alle;
    }
}
