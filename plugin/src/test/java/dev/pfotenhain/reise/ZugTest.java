package dev.pfotenhain.reise;

import dev.pfotenhain.AnzeigeImClient;
import dev.pfotenhain.gasse.LindengasseLayout;
import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.StadtLayout;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Der Dampfzug: Fahrplan (sanft bremsen und anfahren), Modelle im Ressourcenpaket und die Gleise an den
 * Bahnhöfen. Der Zug muss auf seinen Schienen bleiben, am Bahnsteig halten und darf beim Fahren nirgends
 * durch Bäume oder das Bahnhofsdach.
 */
class ZugTest {

    static final Path RES = Path.of("src", "main", "resources");
    static final Path PACK = Path.of("..", "resourcepack");
    private static final long[] SEEDS = {1, 42, 777, 2024, 123456789, -5, 31337, 9001};

    static Zugmodell modell() throws IOException {
        try (Reader r = Files.newBufferedReader(RES.resolve("zug-modelle.json"), StandardCharsets.UTF_8)) {
            return Zugmodell.laden(r);
        }
    }

    @Test
    void modelFileDescribesTheWholeTrain() throws IOException {
        Zugmodell m = modell();
        assertEquals(3, m.teile().size(), "Wagen und zwei Hälften der Lok");
        assertEquals(5, m.achsen().size(), "drei Achsen an der Lok, zwei am Wagen");
        assertEquals(2, m.zylinder().size());
        assertTrue(m.sitz() > 0.9 && m.sitz() < 1.3, "Sitz über der Schiene: " + m.sitz());
        assertTrue(m.vorn() > 4 && m.hinten() < -1, "die Lok fährt vorn");
        assertTrue(m.schornstein().vorn() > 3 && m.schornstein().oben() > 0.5, "Schornstein oben auf der Lok");
        for (Zugmodell.Achse a : m.achsen()) {
            assertTrue(a.radius() > 0.2 && a.radius() < 0.5, a.modell());
            // die Räder stehen auf der Schiene: Mitte so hoch über ihr wie der Radius
            assertEquals(a.radius(), m.sitz() + a.mitte().oben(), 0.04, a.modell() + " steht auf der Schiene");
        }
    }

    @Test
    void everyTrainModelIsInTheResourcePack() throws IOException {
        Zugmodell m = modell();
        assertEquals(5, m.modelle().size());
        for (String id : m.modelle()) {
            Path item = PACK.resolve(Zugmodell.paketPfad(id));
            assertTrue(Files.isRegularFile(item), "Item-Definition fehlt: " + item);
            String pfad = id.substring(id.indexOf(':') + 1);
            assertTrue(Files.readString(item).contains("\"pfotenhain:" + pfad + "\""), item + " zeigt auf das Modell");
            assertTrue(Files.isRegularFile(PACK.resolve("assets/pfotenhain/models/" + pfad + ".json")), "Modell fehlt: " + pfad);
        }
        assertEquals("assets/pfotenhain/items/zug/wagen.json", Zugmodell.paketPfad("pfotenhain:zug/wagen"));
        assertEquals("assets/minecraft/items/stick.json", Zugmodell.paketPfad("stick"));
    }

    @Test
    void brokenModelFilesAreRejectedWithAReason() {
        assertThrows(IllegalArgumentException.class, () -> Zugmodell.laden(new StringReader("{}")));
        assertThrows(IllegalArgumentException.class, () -> Zugmodell.laden(new StringReader("[1, 2]")));
        assertThrows(IllegalArgumentException.class, () -> Zugmodell.laden(new StringReader("{\"teile\": [")));
    }

    // ---- Fahrplan ---------------------------------------------------------------------------------

    @Test
    void arrivalRollsInAndBrakesWithoutAJolt() throws IOException {
        Fahrplan f = modell().fahrplan();
        int ende = f.einfahrt();
        assertEquals(140, ende, "sieben Sekunden bis zum Halt");
        assertEquals(0, f.weg(0), 1e-9);
        assertEquals(f.strecke(), f.weg(ende), 1e-9, "hält genau am Bahnsteig");
        assertEquals(f.strecke(), f.weg(ende + 20), 1e-9, "und bleibt dort stehen");
        double vorher = f.tempo();
        for (int t = 1; t <= ende; t++) {
            double schritt = f.weg(t) - f.weg(t - 1);
            assertTrue(schritt >= 0, "rollt nie zurück (Tick " + t + ")");
            assertTrue(schritt <= f.tempo() + 1e-9, "nie schneller als das Reisetempo (Tick " + t + ")");
            assertTrue(Math.abs(schritt - vorher) < 0.03, "kein Ruck bei Tick " + t + ": " + vorher + " → " + schritt);
            vorher = schritt;
        }
        assertTrue(vorher < 0.01, "steht am Ende fast still: " + vorher);
        // bis zum Bremsen gleichmäßig
        assertEquals(f.tempo() * f.gleichmaessig(), f.weg(f.gleichmaessig()), 1e-9);
    }

    @Test
    void departureSpeedsUpToTravellingSpeed() throws IOException {
        Fahrplan f = modell().fahrplan();
        double weit = 70;
        int dauer = f.abfahrt(weit);
        assertEquals(0, f.abfahrtWeg(0, weit), 1e-9);
        assertEquals(weit, f.abfahrtWeg(dauer, weit), 1e-9);
        double vorher = 0;
        for (int t = 1; t <= dauer; t++) {
            double schritt = f.abfahrtWeg(t, weit) - f.abfahrtWeg(t - 1, weit);
            assertTrue(schritt >= vorher - 1e-9, "wird nie langsamer (Tick " + t + ")");
            vorher = schritt;
        }
        assertEquals(f.tempo(), vorher, 0.03, "am Ende wieder im Reisetempo");
        assertEquals(1, f.abfahrt(0), "ohne Gleis voraus ist die Abfahrt sofort vorbei");
    }

    @Test
    void impossibleTimetablesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Fahrplan(10, 1, 20, 2, 10, 2), "gleichmäßig schon weiter als die Strecke");
        assertThrows(IllegalArgumentException.class, () -> new Fahrplan(64, 0, 30, 2, 10, 2));
        assertThrows(IllegalArgumentException.class, () -> new Fahrplan(64, 0.8, 30, 1, 10, 2), "ohne Auslauf gäbe es einen Ruck");
        assertThrows(IllegalArgumentException.class, () -> new Fahrplan(64, 0.8, 30, 2, 10, 1));
    }

    // ---- Gleise -----------------------------------------------------------------------------------

    @Test
    void pointsInTheTrainFollowTheTrack() {
        Strecke ost = Strecke.stadt(0, 0);
        assertEquals(-90f, ost.blick(), 1e-6);
        double[] links = ost.punkt(0, 1, 1, 0, 0);
        assertEquals(ost.haltZ() - 1, links[2], 1e-9, "nach Osten fahrend liegt Norden links");
        double[] vorn = ost.punkt(-10, 1, 0, 0.5, 2);
        assertEquals(ost.haltX() - 8, vorn[0], 1e-9);
        assertEquals(ost.schiene() + 1.5, vorn[1], 1e-9);
        Strecke sued = Strecke.lindengasse();
        assertEquals(0f, sued.blick(), 1e-6);
        assertEquals(sued.haltX() + 1, sued.punkt(0, 1, 1, 0, 0)[0], 1e-9, "nach Süden fahrend liegt Osten links");
        assertThrows(IllegalArgumentException.class, () -> new Strecke(0, 0, 65, 1, 1, 10, 10, 0, 65, 0, 0, 0));
    }

    @Test
    void wheelsRollForwards() {
        Transformation t = Zugfahrt.lage(new Zugmodell.Punkt(0, -0.7, 4), Math.PI / 2);
        assertEquals(new Vector3f(0, -0.7f, 4), t.getTranslation());
        // nach einer Vierteldrehung zeigt der oberste Punkt des Rads nach vorn (in Fahrtrichtung)
        Vector3f oben = t.getLeftRotation().transform(new Vector3f(0, 1, 0));
        assertEquals(1, oben.z, 1e-6);
        assertEquals(0, oben.y, 1e-6);
    }

    @Test
    void theLocomotiveLooksAheadInTheClient() {
        // Der Client zeichnet Item-Displays um eine halbe Drehung gedreht; die Lage gleicht das aus
        Transformation t = Zugfahrt.lage(new Zugmodell.Punkt(0, 0, 0), 0);
        for (float blick : new float[]{0f, -90f, 90f, 180f}) {
            Vector3f vorn = AnzeigeImClient.punkt(t, blick, 0f, new Vector3f(0.5f, 0.5f, 1.5f));
            double rad = Math.toRadians(blick);
            assertEquals(-Math.sin(rad), vorn.x, 1e-5, "ein Block vor der Mitte liegt in Fahrtrichtung: " + blick);
            assertEquals(Math.cos(rad), vorn.z, 1e-5, "ein Block vor der Mitte liegt in Fahrtrichtung: " + blick);
        }
        // +x im Modell ist links in Fahrtrichtung: nach Süden fahrend also Osten
        Vector3f links = AnzeigeImClient.punkt(t, 0f, 0f, new Vector3f(1.5f, 0.5f, 0.5f));
        assertEquals(1, links.x, 1e-5);
        assertEquals(0, links.z, 1e-5);
    }

    @Test
    void townTrainRunsOnItsRailsAndStopsAtThePlatform() throws IOException {
        Zugmodell m = modell();
        Fahrplan f = m.fahrplan();
        Strecke st = Strecke.stadt(0, 0);
        assertEquals(StadtLayout.GLEIS + 0.5, st.haltZ(), 1e-9, "auf der Mitte des Gleises");
        assertEquals(StadtLayout.OBEN + 1 + Strecke.SCHIENE, st.schiene(), 1e-9);
        double weit = Zugfahrt.abfahrtsweg(st, m);
        assertTrue(weit > 50, "fährt ein gutes Stück davon: " + weit);
        // vom hintersten Puffer beim Einsteigen bis zur Lok am Ende der Abfahrt liegen überall Schienen
        int von = (int) Math.floor(st.haltX() - f.strecke() + m.hinten());
        int bis = (int) Math.ceil(st.haltX() + weit + m.vorn()) - 1;
        assertTrue(st.haltX() - f.strecke() + m.hinten() >= -StadtLayout.HALB, "beginnt auf dem Gleis");
        assertTrue(st.zurueck() >= f.strecke() - m.hinten());
        for (long seed : SEEDS) {
            for (int fassung : new int[]{StadtLayout.ALTE_FASSUNG, StadtLayout.FASSUNG}) {
                StadtLayout l = StadtLayout.erzeugen(seed, fassung);
                for (int x = von; x <= bis; x++) {
                    boolean schiene = l.stuecke(x, StadtLayout.GLEIS).stream()
                            .anyMatch(s -> s.y() == StadtLayout.OBEN + 1 && s.block().startsWith("minecraft:rail"));
                    assertTrue(schiene, "Schiene bei x = " + x + " (Seed " + seed + ")");
                }
                // Aussteigen auf den Bahnsteig, neben dem Bahnhofsdach
                int ax = (int) Math.floor(st.ausstiegX());
                int az = (int) Math.floor(st.ausstiegZ());
                assertEquals(StadtLayout.Feld.BAHNSTEIG, l.feld(ax, az), "Ausstieg auf dem Bahnsteig");
                assertEquals(StadtLayout.OBEN + 1, st.ausstiegY(), 1e-9);
                assertTrue(l.stuecke(ax, az).isEmpty(), "am Ausstieg steht nichts im Weg");
            }
        }
        Bauplan dach = Bauplan.bahnhof();
        int ax = (int) Math.floor(st.ausstiegX()) + 3;
        int az = (int) Math.floor(st.ausstiegZ()) - (StadtLayout.GLEIS + 1);
        for (int y = 1; y <= 2; y++) {
            char c = dach.zeichen(ax, y, az);
            assertTrue(c == ' ' || c == '.', "Bahnhofsdach am Ausstieg: " + c);
        }
        // der haltende Zug steht neben dem Dach (auf dem Gleis davor), der Wagen am Ausstieg
        assertTrue(st.ausstiegX() > st.haltX() + m.hinten() && st.ausstiegX() < st.haltX() + 1.2, "Ausstieg neben dem Wagen");
    }

    @Test
    void newTownsKeepTheirTreesAwayFromTheTrain() throws IOException {
        Zugmodell m = modell();
        Strecke st = Strecke.stadt(0, 0);
        double von = st.haltX() - m.fahrplan().strecke() + m.hinten() - 6;
        double bis = st.haltX() + Zugfahrt.abfahrtsweg(st, m) + m.vorn() + 6;
        List<String> zuNah = new ArrayList<>();
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed, StadtLayout.FASSUNG);
            for (StadtLayout.Baum b : l.baeume()) {
                if (b.x() < von || b.x() > bis) continue;
                int abstand = Math.abs(b.z() - StadtLayout.GLEIS);
                // so weit reichen die Kronen höchstens; nördlich des Gleises steigt der Hang ohnehin an
                if (abstand < 6) zuNah.add(seed + ": " + b);
            }
        }
        assertEquals(List.of(), zuNah, "Bäume zu nah am Gleis");
    }

    @Test
    void lindengasseTrainRunsAlongThePlatform() throws IOException {
        Zugmodell m = modell();
        Fahrplan f = m.fahrplan();
        Strecke st = Strecke.lindengasse();
        LindengasseLayout l = LindengasseLayout.get();
        assertEquals(LindengasseLayout.GLEIS + 0.5, st.haltX(), 1e-9);
        assertEquals(LindengasseLayout.BODEN + 1 + Strecke.SCHIENE, st.schiene(), 1e-9);
        double weit = Zugfahrt.abfahrtsweg(st, m);
        double start = st.haltZ() - f.strecke() + m.hinten();
        double ende = st.haltZ() + weit + m.vorn();
        assertTrue(start >= -LindengasseLayout.R && ende <= LindengasseLayout.GRENZE, start + " bis " + ende);
        for (int z = (int) Math.floor(start); z <= (int) Math.ceil(ende) - 1; z++) {
            boolean schiene = l.stuecke(LindengasseLayout.GLEIS, z).stream()
                    .anyMatch(s -> s.y() == LindengasseLayout.BODEN + 1 && s.block().startsWith("minecraft:rail"));
            assertTrue(schiene, "Schiene bei z = " + z);
        }
        // der haltende Zug steht ganz am Bahnsteig (z -16 bis 16)
        assertTrue(st.haltZ() + m.hinten() >= -16 && st.haltZ() + m.vorn() <= 17);
        int ax = (int) Math.floor(st.ausstiegX());
        int az = (int) Math.floor(st.ausstiegZ());
        assertEquals(LindengasseLayout.GLEIS + 3, ax, "Ausstieg auf der vorderen Bahnsteigkante");
        assertEquals("minecraft:polished_andesite", l.oben(ax, az));
        assertEquals(LindengasseLayout.BODEN, l.hoehe(ax, az));
        assertTrue(l.stuecke(ax, az).isEmpty(), "am Ausstieg steht nichts im Weg");
        assertEquals(-90f, st.ausstiegBlick(), 1e-6, "Blick zum Bahnhof");
        // keine Baumkrone über dem Gleis
        for (LindengasseLayout.Baum b : l.baeume()) {
            if (b.z() < start - 6 || b.z() > ende + 6) continue;
            assertTrue(Math.abs(b.x() - LindengasseLayout.GLEIS) >= 6, "Baum zu nah am Gleis: " + b);
        }
    }

    @Test
    void strandedRidersAreRecognisedOnTheTrack() {
        Strecke st = Strecke.stadt(1000, -2000);
        double y = st.schiene() + 1.0625 - Zugfahrt.MITFAHRER;
        assertTrue(Zugfahrt.aufDemGleis(st.haltX() - 30, y, st.haltZ(), st.haltX(), st.haltZ(), st.richtungX(),
                st.richtungZ(), st.schiene()), "mitten auf der Strecke");
        assertTrue(!Zugfahrt.aufDemGleis(st.haltX(), st.ausstiegY(), st.haltZ() + 12, st.haltX(), st.haltZ(),
                st.richtungX(), st.richtungZ(), st.schiene()), "in der Stadt ist nichts zu tun");
        Strecke gasse = Strecke.lindengasse();
        assertTrue(Zugfahrt.aufDemGleis(gasse.haltX(), gasse.schiene() + 0.5, -40, gasse.haltX(), gasse.haltZ(),
                gasse.richtungX(), gasse.richtungZ(), gasse.schiene()));
        assertTrue(!Zugfahrt.aufDemGleis(gasse.haltX() + 8, gasse.schiene(), 0, gasse.haltX(), gasse.haltZ(),
                gasse.richtungX(), gasse.richtungZ(), gasse.schiene()));
    }
}
