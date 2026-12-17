package dev.pfotenhain.musik;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pfotenhain.klang.Klang;
import dev.pfotenhain.klang.SoundCatalog;
import dev.pfotenhain.musik.Ambienteablauf.Schritt;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.pfotenhain.musik.Ambienteablauf.Schritt.spiele;
import static dev.pfotenhain.musik.Ambienteablauf.Schritt.stoppe;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Weiches Ambiente: Ein- und Ausblenden, Schleifen, Wasser erkennen und orten. */
class AmbienteTest {

    static final Path ASSETS = Path.of("..", "resourcepack", "assets");

    static Ambienteablauf ablauf() {
        Map<String, Long> dauer = new HashMap<>();
        for (String s : List.of("regen", "voegel_tag")) {
            dauer.put("ambiente." + s, 20_000L);
            dauer.put("ambiente." + s + "_ein", 3_500L);
            dauer.put("ambiente." + s + "_aus", 3_000L);
        }
        dauer.put("ambiente.kamin", 10_000L); // ohne Ein- und Ausblenden
        return new Ambienteablauf(new Ambienteablauf.Katalog() {
            @Override
            public long dauerMs(String klang) {
                return dauer.getOrDefault(klang, 0L);
            }

            @Override
            public boolean gibt(String klang) {
                return dauer.containsKey(klang);
            }
        }, AmbienceDirector::klang);
    }

    static Map<String, Float> soll(Object... paare) {
        Map<String, Float> m = new LinkedHashMap<>();
        for (int i = 0; i < paare.length; i += 2) m.put((String) paare[i], (Float) paare[i + 1]);
        return m;
    }

    @Test
    void schichtBlendetSichEinUndLaeuftDannAlsSchleife() {
        Ambienteablauf a = ablauf();
        assertEquals(List.of(spiele("ambiente.regen_ein", 0.6f)), a.weiter(0, soll("regen", 0.6f)));
        assertEquals(List.of(), a.weiter(3_000, soll("regen", 0.6f)));
        // die Schleife setzt kurz vor dem Ende des Einblendens an
        assertEquals(List.of(spiele("ambiente.regen", 0.6f)), a.weiter(3_350, soll("regen", 0.6f)));
        assertEquals(List.of(), a.weiter(23_000, soll("regen", 0.6f)));
        assertEquals(List.of(spiele("ambiente.regen", 0.6f)), a.weiter(23_200, soll("regen", 0.6f)));
        assertEquals(Set.of("regen"), a.aktiv());
    }

    @Test
    void schichtBlendetSichAus() {
        Ambienteablauf a = ablauf();
        a.weiter(0, soll("regen", 0.6f));
        a.weiter(3_350, soll("regen", 0.6f));
        assertEquals(List.of(stoppe("ambiente.regen"), spiele("ambiente.regen_aus", 0.6f)), a.weiter(10_000, soll()));
        assertTrue(a.aktiv().isEmpty());
        assertEquals(List.of(), a.weiter(30_000, soll()));
    }

    @Test
    void wasGeradeErstEinblendetVerschwindetOhneAusblenden() {
        Ambienteablauf a = ablauf();
        a.weiter(0, soll("regen", 0.6f));
        assertEquals(List.of(stoppe("ambiente.regen"), stoppe("ambiente.regen_ein")), a.weiter(1_000, soll()));
        Ambienteablauf b = ablauf();
        b.weiter(0, soll("regen", 0.6f));
        assertEquals(List.of(stoppe("ambiente.regen"), stoppe("ambiente.regen_ein"), spiele("ambiente.regen_aus", 0.6f)),
                b.weiter(2_500, soll()));
    }

    @Test
    void drinnenWirdDerRegenLeise() {
        Ambienteablauf a = ablauf();
        a.weiter(0, soll("regen", 0.6f));
        a.weiter(3_350, soll("regen", 0.6f));
        // ins Haus: draußen blendet aus, drinnen leise ein (derselbe Klang)
        assertEquals(List.of(stoppe("ambiente.regen"), spiele("ambiente.regen_aus", 0.6f),
                        spiele("ambiente.regen_ein", 0.2f)),
                a.weiter(8_000, soll("regen_drinnen", 0.2f)));
        assertEquals(List.of(spiele("ambiente.regen", 0.2f)), a.weiter(11_350, soll("regen_drinnen", 0.2f)));
    }

    @Test
    void ohneEinblendenGleichDieSchleife() {
        Ambienteablauf a = ablauf();
        assertEquals(List.of(spiele("ambiente.kamin", 0.7f)), a.weiter(0, soll("kamin", 0.7f)));
        assertEquals(List.of(stoppe("ambiente.kamin")), a.weiter(5_000, soll()));
    }

    @Test
    void anhaltenIstSofortStill() {
        Ambienteablauf a = ablauf();
        a.weiter(0, soll("regen", 0.6f, "voegel_tag", 0.5f));
        assertEquals(List.of(stoppe("ambiente.regen"), stoppe("ambiente.regen_ein"),
                stoppe("ambiente.voegel_tag"), stoppe("ambiente.voegel_tag_ein")), a.anhalten());
        assertTrue(a.aktiv().isEmpty());
        // danach wieder von vorn mit Einblenden
        assertEquals(List.of(spiele("ambiente.regen_ein", 0.6f)), a.weiter(1_000, soll("regen", 0.6f)));
    }

    // ---- Wasser ------------------------------------------------------------------------------

    /** Meer östlich von x = 8 auf Höhe 62, sonst trocken. */
    static final Wasserlage.Probe KUESTE = (x, z) -> x >= 8 ? 62 : null;
    /** Ein Bach, zwei Blöcke breit, bei z = 6 und 7. */
    static final Wasserlage.Probe BACH = (x, z) -> (z == 6 || z == 7) ? 63 : null;

    @Test
    void amMeerIstEsDasMeer() {
        Wasserlage.Messung m = Wasserlage.messen(0.5, 64, 0.5, KUESTE);
        assertTrue(m.anteilWeit() > Wasserlage.MEER_EIN, "Anteil " + m.anteilWeit());
        assertEquals("meer", Wasserlage.art(m, null));
        assertEquals(8.5, m.naechste()[0], 1e-9);
        assertEquals(63, m.naechste()[1], 1e-9);
        assertEquals(8, m.abstand(), 1e-9);
        assertArrayEquals(new double[]{1, 0}, m.richtung(), 0.05);
    }

    @Test
    void meerMitHysterese() {
        // 15 Blöcke landeinwärts: zu wenig zum Einschalten, genug zum Weiterspielen
        Wasserlage.Messung m = Wasserlage.messen(-6.5, 64, 0.5, KUESTE);
        assertTrue(m.anteilWeit() < Wasserlage.MEER_EIN && m.anteilWeit() >= Wasserlage.MEER_AUS, "Anteil " + m.anteilWeit());
        assertNotNull(m.naechste());
        assertEquals("meer", Wasserlage.art(m, "meer"));
        assertFalse("meer".equals(Wasserlage.art(m, null)));
        // weit weg: aus
        Wasserlage.Messung fern = Wasserlage.messen(-40.5, 64, 0.5, KUESTE);
        assertNull(Wasserlage.art(fern, "meer"));
    }

    @Test
    void amBachIstEsDerFluss() {
        Wasserlage.Messung m = Wasserlage.messen(0.5, 64, 0.5, BACH);
        assertEquals("fluss", Wasserlage.art(m, null));
        assertEquals(6.5, m.naechste()[2], 1e-9);
        assertTrue(m.anteilWeit() < Wasserlage.MEER_AUS);
        // in 20 Blöcken Abstand nichts mehr
        assertNull(Wasserlage.art(Wasserlage.messen(0.5, 64, -20.5, BACH), "fluss"));
    }

    @Test
    void wasserTiefUntenOderHochObenZaehltNicht() {
        Wasserlage.Messung keller = Wasserlage.messen(0.5, 30, 0.5, KUESTE); // 32 Blöcke unter dem Meer
        assertTrue(keller.trocken());
        Wasserlage.Messung klippe = Wasserlage.messen(0.5, 80, 0.5, KUESTE); // 18 Blöcke darüber: zählt
        assertEquals("meer", Wasserlage.art(klippe, null));
    }

    @Test
    void ankerLiegenLinksUndRechtsDerNaechstenStelle() {
        Wasserlage.Messung m = Wasserlage.messen(0.5, 64, 0.5, KUESTE);
        double[][] z = Wasserlage.ankerZiele(new double[]{0.5, 65.6, 0.5}, m, 5, 2.5);
        assertNotNull(z);
        assertEquals(8.5, z[0][0], 1e-9);
        assertEquals(8.5, z[1][0], 1e-9);
        assertEquals(10, Math.abs(z[0][2] - z[1][2]), 1e-9); // quer zur Richtung, zusammen 10 Blöcke breit
        assertEquals(63, z[0][1], 1e-9);
    }

    @Test
    void imWasserLiegenDieAnkerEtwasEntfernt() {
        Wasserlage.Messung m = Wasserlage.messen(20.5, 63, 0.5, KUESTE); // mitten im Meer
        assertEquals(0, m.abstand(), 1e-9);
        double[][] z = Wasserlage.ankerZiele(new double[]{20.5, 64.6, 0.5}, m, 5, 2.5);
        double mitteX = (z[0][0] + z[1][0]) / 2, mitteZ = (z[0][2] + z[1][2]) / 2;
        assertEquals(2.5, Math.hypot(mitteX - 20.5, mitteZ - 0.5), 1e-9);
        assertTrue(mitteX > 20.5, "Richtung zum meisten Wasser");
    }

    @Test
    void trockenOhneAnker() {
        Wasserlage.Messung m = Wasserlage.messen(0.5, 64, 0.5, (x, z) -> null);
        assertTrue(m.trocken());
        assertNull(Wasserlage.art(m, null));
        assertNull(Wasserlage.ankerZiele(new double[]{0.5, 65.6, 0.5}, m, 5, 2.5));
    }

    @Test
    void gleitenUndRand() {
        assertArrayEquals(new double[]{1.2, 0, 0}, Wasserlage.gleite(new double[]{0, 0, 0}, new double[]{10, 0, 0}, 1.2), 1e-9);
        assertArrayEquals(new double[]{0.5, 0, 0}, Wasserlage.gleite(new double[]{0, 0, 0}, new double[]{0.5, 0, 0}, 1.2), 1e-9);
        assertArrayEquals(new double[]{0, 0, 41}, Wasserlage.rand(new double[]{0, 0, 0}, new double[]{0, 0, 3}, 41), 1e-9);
    }

    // ---- Paket -------------------------------------------------------------------------------

    static SoundCatalog katalog() throws Exception {
        try (InputStream in = AmbienteTest.class.getResourceAsStream("/klang-manifest.json")) {
            return SoundCatalog.load(in);
        }
    }

    /** Jede Ambiente-Schleife hat ihr Ein- und Ausblenden, Meer und Fluss ihre beiden Kanäle zum Orten. */
    @Test
    void jedeSchichtKannWeichEinUndAus() throws Exception {
        SoundCatalog c = katalog();
        int schleifen = 0;
        for (String id : c.all().keySet()) {
            if (!id.startsWith("ambiente.") || id.endsWith("_ein") || id.endsWith("_aus") || id.endsWith("_l")
                    || id.endsWith("_r")) continue;
            schleifen++;
            for (String teil : List.of("_ein", "_aus")) {
                assertTrue(c.has(id + teil), id + teil + " fehlt (python3 -m tools.music.build --only ambiente)");
                Klang k = c.get(id + teil);
                assertTrue(k.durationMs() >= 2_000 && k.durationMs() <= 5_000, id + teil);
                assertTrue(Files.isRegularFile(ASSETS.resolve("pfotenhain/sounds/" + k.file() + ".ogg")), k.file());
            }
        }
        assertTrue(schleifen >= 9);
        for (String art : Klanganker.REICHWEITE.keySet()) {
            for (int kanal = 0; kanal < 2; kanal++) {
                String id = Klanganker.klang(art, kanal);
                assertTrue(c.has(id), id);
                assertEquals(c.get("ambiente." + art).durationMs(), c.get(id).durationMs(), id);
            }
        }
    }

    /** Die Hörweite im Paket passt zu der, mit der die Anker rechnen. */
    @Test
    void reichweiteImPaketPasstZuDenAnkern() throws Exception {
        JsonObject manifest;
        try (InputStream in = AmbienteTest.class.getResourceAsStream("/klang-manifest.json")) {
            manifest = JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonObject("sounds");
        }
        JsonObject sounds = JsonParser.parseString(Files.readString(ASSETS.resolve("pfotenhain/sounds.json"))).getAsJsonObject();
        for (Map.Entry<String, Double> e : Klanganker.REICHWEITE.entrySet()) {
            for (int kanal = 0; kanal < 2; kanal++) {
                String id = Klanganker.klang(e.getKey(), kanal);
                assertEquals(e.getValue(), manifest.getAsJsonObject(id).get("attenuation").getAsDouble(), id);
                var eintrag = sounds.getAsJsonObject(id).getAsJsonArray("sounds").get(0).getAsJsonObject();
                assertEquals(e.getValue(), eintrag.get("attenuation_distance").getAsDouble(), id + " in sounds.json");
            }
        }
    }

    /** Unter Wasser klingen eigene, leise Klänge statt der lauten aus dem Spiel. */
    @Test
    void unterwasserIstLeiseUndEigen() throws Exception {
        JsonObject mc = JsonParser.parseString(Files.readString(ASSETS.resolve("minecraft/sounds.json"))).getAsJsonObject();
        for (String ev : List.of("ambient.underwater.enter", "ambient.underwater.exit", "ambient.underwater.loop",
                "ambient.underwater.loop.additions", "ambient.underwater.loop.additions.rare",
                "ambient.underwater.loop.additions.ultra_rare")) {
            assertTrue(mc.has(ev), ev);
            JsonObject e = mc.getAsJsonObject(ev);
            assertTrue(e.get("replace").getAsBoolean(), ev);
            for (var s : e.getAsJsonArray("sounds")) {
                String name = s.getAsJsonObject().get("name").getAsString();
                assertTrue(name.startsWith("pfotenhain:"), ev + ": " + name);
                assertTrue(Files.isRegularFile(ASSETS.resolve("pfotenhain/sounds/" + name.substring(11) + ".ogg")), name);
            }
        }
    }
}
