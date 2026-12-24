package dev.pfotenhain.dialog.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pfotenhain.gui.Feldart;
import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.StadtnamenZugang;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static dev.pfotenhain.gui.Feldart.FELD;
import static dev.pfotenhain.gui.Feldart.SYMBOL;
import static dev.pfotenhain.gui.Feldart.WAHL;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Das Namensschild als Titel der Menüs: gleich gebaut wie in der Vorschau, und alle Titel passen darauf. */
class MenueTitelTest {

    private static final Path RES = Path.of("src/main/resources");

    @Test
    void gleichWieInDerVorschau() throws Exception {
        MenueTitel titel = new MenueTitel(FrameComposerGoldenTest.layout());
        JsonArray menues;
        try (InputStream in = getClass().getResourceAsStream("/hud-golden.json")) {
            menues = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonArray("menues");
        }
        assertFalse(menues.isEmpty());
        for (JsonElement e : menues) {
            JsonObject m = e.getAsJsonObject();
            String t = m.get("titel").getAsString();
            assertEquals(m.get("kurz").getAsString(), titel.kuerzen(t));
            Map<Integer, Feldart> felder = null;
            if (m.has("felder")) {
                felder = new HashMap<>();
                for (Map.Entry<String, JsonElement> f : m.getAsJsonObject("felder").entrySet()) {
                    felder.put(Integer.parseInt(f.getKey()), Feldart.valueOf(f.getValue().getAsString().toUpperCase(Locale.ROOT)));
                }
            }
            List<FrameComposer.Segment> segs = titel.setze(t, m.get("farbe").isJsonNull() ? null : m.get("farbe").getAsString(),
                    m.has("reihen") ? m.get("reihen").getAsInt() : 0, felder);
            List<FrameComposer.Segment> soll = new ArrayList<>();
            m.getAsJsonArray("segments").forEach(s -> soll.add(new FrameComposer.Segment(s.getAsJsonArray().get(0).getAsString(),
                    s.getAsJsonArray().get(1).getAsString(), s.getAsJsonArray().get(2).getAsString())));
            assertEquals(soll, segs, t);
        }
    }

    /** Kacheln gibt es nur, wo rundherum Platz ist; sonst bekommt die ganze Reihe Mulden. */
    @Test
    void kachelnBrauchenPlatz() throws Exception {
        MenueTitel t = new MenueTitel(FrameComposerGoldenTest.layout());
        assertEquals(Set.of(10, 12, 14, 16), kacheln(t, 3, Map.of(4, SYMBOL, 10, WAHL, 12, WAHL, 14, WAHL, 16, WAHL, 22, SYMBOL)),
                "mit Lücke, Symbole schräg daneben");
        assertEquals(Set.of(), kacheln(t, 3, Map.of(10, WAHL, 11, WAHL, 14, WAHL)), "nebeneinander: die ganze Reihe nicht");
        assertEquals(Set.of(), kacheln(t, 3, Map.of(4, SYMBOL, 13, WAHL)), "Symbol direkt darüber");
        assertEquals(Set.of(), kacheln(t, 3, Map.of(3, FELD, 13, WAHL)), "Mulde schräg daneben");
        assertEquals(Set.of(13), kacheln(t, 3, Map.of(11, FELD, 13, WAHL)), "Mulde mit Abstand");
        assertEquals(Set.of(), kacheln(t, 3, Map.of(20, WAHL)), "unten links steht „Inventar“");
        assertEquals(Set.of(21), kacheln(t, 3, Map.of(21, WAHL)));
        assertEquals(Set.of(3), kacheln(t, 3, Map.of(3, WAHL, 19, WAHL, 21, WAHL)), "eine enge Reihe stört die andere nicht");
    }

    private static Set<Integer> kacheln(MenueTitel t, int reihen, Map<Integer, Feldart> felder) {
        Set<Integer> out = new TreeSet<>();
        t.arten(reihen, felder).forEach((slot, art) -> {
            if (art == WAHL) out.add(slot);
        });
        return out;
    }

    @Test
    void hellereFarben() {
        assertEquals("#e07b39", MenueTitel.aufhellen("#e07b39", "#fffdf5", 0));
        assertEquals("#fffdf5", MenueTitel.aufhellen("#e07b39", "#fffdf5", 100));
        assertEquals("#808080", MenueTitel.aufhellen("#000000", "#ffffff", 50));
    }

    /** Die Titel mit allen Namen, die es von Haus aus gibt; nur lange selbst ausgedachte Namen kürzt das Schild. */
    @Test
    void alleTitelPassenAufDasSchild() throws Exception {
        MenueTitel titel = new MenueTitel(FrameComposerGoldenTest.layout());
        TreeSet<String> zuLang = new TreeSet<>();
        pruefe(titel, "", zuLang);
        try (Reader r = Files.newBufferedReader(RES.resolve("sprache/en.yml"), StandardCharsets.UTF_8)) {
            Sprache.setzen(Sprache.Code.EN, Sprache.tabelle(r));
        }
        try {
            pruefe(titel, "sprache/en/", zuLang);
        } finally {
            Sprache.setzen(Sprache.Code.DE, Map.of());
        }
        assertTrue(zuLang.isEmpty(), "Diese Titel kürzt das Schild:\n" + String.join("\n", zuLang));
    }

    private static void pruefe(MenueTitel titel, String ordner, TreeSet<String> zuLang) {
        for (String stadt : StadtnamenZugang.alle(!ordner.isEmpty())) {
            for (String t : List.of(T.t("Bauprojekte: {0}", stadt), T.t("Bauwerke in {0}", stadt), T.t("Rathaus von {0}", stadt),
                    T.t("Freunde von {0}", stadt), T.t("Nachbarn in {0}", stadt), T.t("Stadtmappe: {0}", stadt),
                    T.t("Stadtbericht: {0}", stadt), T.t("Stadt-Charta: {0}", stadt))) {
                passt(titel, t, zuLang);
            }
        }
        for (String projekt : namen(ordner, "projekte.yml", "projekte")) {
            passt(titel, T.t("{0} abstecken?", projekt), zuLang);
            passt(titel, T.t("Spendenkasse: {0}", projekt), zuLang);
            passt(titel, T.t("{0} abreißen?", projekt), zuLang);
        }
        for (String moebel : namen(ordner, "moebel.yml", "moebel")) passt(titel, T.t("{0} bestellen", moebel), zuLang);
        for (String wer : namen(ordner, "bewohner.yml", "bewohner")) {
            passt(titel, T.t("Porträt von {0}", wer), zuLang);
            passt(titel, T.t("Brief an {0}", wer), zuLang);
        }
        for (String laden : namen(ordner, "laden.yml", "laeden")) passt(titel, laden, zuLang);
        String spieler = "Wolkenwanderer16"; // 16 Zeichen, mehr erlaubt Minecraft nicht
        String seite = " (10/12)";
        for (String t : List.of(T.t("Porträt von {0}", spieler), T.t("Brief an {0}", spieler), T.t("Melden: {0}", spieler),
                T.t("Sashas Atelier: Porträts"), T.t("Café Gemächlich"), T.t("Baustelle abbrechen?"), T.t("Umzug anregen?"),
                T.t("Pennys Bank"), T.t("Melden{0}", seite), T.t("Welches Muster?{0}", seite), T.t("Musterbuch{0}", seite),
                T.t("Erledigte Meldungen") + seite, T.t("Offene Meldungen") + seite, T.t("Meldung #{0}", "1234"),
                T.t("Momos Möbelkatalog"), T.t("Ans Museum spenden"), T.t("Meine Muster"), T.t("Briefkasten"),
                T.t("An wen geht der Brief?"), T.t("Pflasterkelle"), T.t("Wohin soll die Reise gehen?"), T.t("Kiko kauft an"))) {
            passt(titel, t, zuLang);
        }
    }

    private static void passt(MenueTitel titel, String t, TreeSet<String> zuLang) {
        assertFalse(t.isBlank());
        if (!titel.kuerzen(t).equals(t)) zuLang.add(t);
    }

    /** Alle Namen einer Inhaltsdatei; auf Englisch stehen nur die übersetzten Texte darin. */
    private static List<String> namen(String ordner, String datei, String abschnitt) {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(RES.resolve(ordner + datei).toFile());
        ConfigurationSection s = y.getConfigurationSection(abschnitt);
        List<String> out = new ArrayList<>();
        for (String id : s.getKeys(false)) {
            String name = s.getString(id + ".name", s.getString(id + ".titel"));
            if (name != null) out.add(name);
        }
        assertFalse(out.isEmpty(), ordner + datei);
        return out;
    }
}
