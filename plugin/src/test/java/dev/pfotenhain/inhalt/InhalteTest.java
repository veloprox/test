package dev.pfotenhain.inhalt;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InhalteTest {

    @TempDir
    Path ordner;

    /** Ein Plugin-Jar zum Nachspielen: Pfad → Inhalt. */
    private final Map<String, String> jar = new HashMap<>();

    private InputStream quelle(String pfad) {
        String text = jar.get(pfad);
        return text == null ? null : new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    private Map<String, Inhalte.Aktion> abgleichen(Map<String, Inhalte.Art> dateien) throws Exception {
        Map<String, Inhalte.Aktion> out = new LinkedHashMap<>();
        for (Inhalte.Ergebnis e : Inhalte.abgleichen(ordner, dateien, this::quelle)) out.put(e.pfad(), e.aktion());
        return out;
    }

    private String lies(String pfad) throws Exception {
        return Files.readString(ordner.resolve(pfad));
    }

    private void schreib(String pfad, String text) throws Exception {
        Files.createDirectories(ordner.resolve(pfad).getParent());
        Files.writeString(ordner.resolve(pfad), text);
    }

    @Test
    void decidesLikeAnAdminWouldWant() {
        Set<String> alt = Set.of("a1", "a2");
        var d = Inhalte.Art.DANEBEN;
        assertEquals(Inhalte.Aktion.ANGELEGT, Inhalte.entscheiden(null, "j", null, alt, d));
        assertEquals(Inhalte.Aktion.AKTUELL, Inhalte.entscheiden("j", "j", "x", alt, d));
        assertEquals(Inhalte.Aktion.AKTUALISIERT, Inhalte.entscheiden("z", "j", "z", alt, d), "unverändert seit letztem Mal");
        assertEquals(Inhalte.Aktion.AKTUALISIERT, Inhalte.entscheiden("a2", "j", null, alt, d), "bekannte alte Fassung");
        assertEquals(Inhalte.Aktion.NEU_DANEBEN, Inhalte.entscheiden("eigen", "j", null, alt, d));
        assertEquals(Inhalte.Aktion.NEU_DANEBEN, Inhalte.entscheiden("eigen", "j", "z", alt, d));
        assertEquals(Inhalte.Aktion.ERGAENZT, Inhalte.entscheiden("eigen", "j", "z", alt, Inhalte.Art.ERGAENZEN));
        assertEquals(Inhalte.Aktion.BEHALTEN, Inhalte.entscheiden("eigen", "j", "j", alt, d), "nichts Neues mitgebracht");
    }

    @Test
    void updatesUntouchedFilesAndKeepsChangedOnes() throws Exception {
        Map<String, Inhalte.Art> dateien = Map.of("dialoge/a.yml", Inhalte.Art.DANEBEN, "dialoge/b.yml", Inhalte.Art.DANEBEN);
        jar.put("dialoge/a.yml", "a: 1\n");
        jar.put("dialoge/b.yml", "b: 1\n");
        assertEquals(Map.of("dialoge/a.yml", Inhalte.Aktion.ANGELEGT, "dialoge/b.yml", Inhalte.Aktion.ANGELEGT), abgleichen(dateien));
        assertEquals("a: 1\n", lies("dialoge/a.yml"));
        assertTrue(Files.exists(ordner.resolve(Inhalte.STAND)));
        assertEquals(Map.of("dialoge/a.yml", Inhalte.Aktion.AKTUELL, "dialoge/b.yml", Inhalte.Aktion.AKTUELL), abgleichen(dateien));

        // Der Admin ändert b, dann kommt ein Update mit neuen Fassungen von a und b
        schreib("dialoge/b.yml", "b: mein eigener Text\n");
        jar.put("dialoge/a.yml", "a: 2\n");
        jar.put("dialoge/b.yml", "b: 2\n");
        assertEquals(Map.of("dialoge/a.yml", Inhalte.Aktion.AKTUALISIERT, "dialoge/b.yml", Inhalte.Aktion.NEU_DANEBEN), abgleichen(dateien));
        assertEquals("a: 2\n", lies("dialoge/a.yml"));
        assertEquals("b: mein eigener Text\n", lies("dialoge/b.yml"));
        assertEquals("b: 2\n", lies("dialoge/b.yml.neu"));

        // Beim nächsten Start ohne Update bleibt alles ruhig
        assertEquals(Inhalte.Aktion.BEHALTEN, abgleichen(dateien).get("dialoge/b.yml"));
        assertEquals("b: mein eigener Text\n", lies("dialoge/b.yml"));

        // Übernimmt der Admin die neue Fassung, verschwindet die .neu-Datei
        schreib("dialoge/b.yml", "b: 2\n");
        assertEquals(Inhalte.Aktion.AKTUELL, abgleichen(dateien).get("dialoge/b.yml"));
        assertFalse(Files.exists(ordner.resolve("dialoge/b.yml.neu")));
    }

    @Test
    void whatAChangedFileLacksComesFromTheNewVersionUntilThatIsGone() throws Exception {
        schreib("items.yml", "tee:\n  minze:\n    name: Meine Minze\nliste: [a]\nsorte: gut\n");
        schreib("items.yml.neu", "tee:\n  minze:\n    name: Minztee\n    preis: 5\n  linde:\n    name: Lindentee\nliste: [a, b]\n"
                + "sorte:\n  eins: 1\nobst:\n  apfel:\n    preis: 100\n");
        YamlConfiguration y = Inhalte.laden(ordner.resolve("items.yml").toFile());
        assertEquals("Meine Minze", y.getString("tee.minze.name"), "was der Admin geschrieben hat, gilt");
        assertEquals(5, y.getInt("tee.minze.preis"));
        assertEquals("Lindentee", y.getString("tee.linde.name"));
        assertEquals(List.of("a"), y.getStringList("liste"), "eine Liste bleibt, wie sie ist");
        assertEquals("gut", y.getString("sorte"), "ein Wert wird nie zu einem Abschnitt");
        assertEquals(100, y.getInt("obst.apfel.preis"));
        Files.delete(ordner.resolve("items.yml.neu"));
        y = Inhalte.laden(ordner.resolve("items.yml").toFile());
        assertFalse(y.contains("obst") || y.contains("tee.linde"), "aufgeräumt gilt die eigene Datei allein");

        // Baupläne: ein Haus kommt ganz aus einer Fassung
        schreib("lindengasse.yml", "haeuser:\n  brett:\n    name: Mein Brett\n");
        schreib("lindengasse.yml.neu", "haeuser:\n  brett:\n    name: Schwarzes Brett\n    figur: mira\n  museum:\n    name: Museum\n");
        y = Inhalte.laden(ordner.resolve("lindengasse.yml").toFile());
        assertEquals("Mein Brett", y.getString("haeuser.brett.name"));
        assertFalse(y.contains("haeuser.brett.figur"));
        assertEquals("Museum", y.getString("haeuser.museum.name"));
    }

    @Test
    void recognisesOldVersionsFromBeforeTheStateFile() throws Exception {
        jar.put("items.yml", "neu: 1\n");
        jar.put(Inhalte.FASSUNGEN, "# alt\n" + Inhalte.summe("alt: 1\n".getBytes(StandardCharsets.UTF_8)) + "  items.yml\n");
        schreib("items.yml", "alt: 1\n");
        schreib("laden.yml", "eigener: laden\n");
        jar.put("laden.yml", "laden: neu\n");
        Map<String, Inhalte.Aktion> r = abgleichen(new LinkedHashMap<>(Map.of(
                "items.yml", Inhalte.Art.DANEBEN, "laden.yml", Inhalte.Art.DANEBEN)));
        assertEquals(Inhalte.Aktion.AKTUALISIERT, r.get("items.yml"));
        assertEquals("neu: 1\n", lies("items.yml"));
        assertEquals(Inhalte.Aktion.NEU_DANEBEN, r.get("laden.yml"));
        assertEquals("eigener: laden\n", lies("laden.yml"));
    }

    @Test
    void addsMissingSettingsWithCommentsAndKeepsTheAdminsValues() throws Exception {
        schreib("config.yml", """
                # Kopf
                stadt:
                  name: Mein Dorf
                musik:
                  aktiv: false
                orte:
                  marktplatz:
                    musik: dorf
                """);
        String neu = """
                # Kopf
                stadt:
                  name: Pfotenhain
                  # Neue Einstellung
                  welten: []
                musik:
                  aktiv: true
                  lautstaerke: 0.8
                orte: {}
                haus:
                  # Preise je Stufe
                  preise: [0, 25000]
                """;
        Path datei = ordner.resolve("config.yml");
        List<String> dazu = Inhalte.ergaenzen(datei, neu.getBytes(StandardCharsets.UTF_8));
        assertEquals(List.of("stadt.welten", "musik.lautstaerke", "haus"), dazu);
        YamlConfiguration y = YamlConfiguration.loadConfiguration(datei.toFile());
        assertEquals("Mein Dorf", y.getString("stadt.name"));
        assertFalse(y.getBoolean("musik.aktiv"));
        assertEquals(0.8, y.getDouble("musik.lautstaerke"));
        assertEquals(List.of(0, 25000), y.getIntegerList("haus.preise"));
        assertEquals("dorf", y.getString("orte.marktplatz.musik"));
        String text = Files.readString(datei);
        assertTrue(text.contains("# Preise je Stufe"), text);
        assertTrue(text.contains("# Neue Einstellung"), text);
        assertTrue(text.startsWith("# Kopf"), text);
    }

    @Test
    void neverTurnsAnAdminsValueIntoASection() throws Exception {
        schreib("npcs.yml", "mira:\n  name: Mira\nbruno: aus\n");
        String neu = "mira:\n  name: Mira\n  stimme: hell\nbruno:\n  name: Bruno\n";
        List<String> dazu = Inhalte.ergaenzen(ordner.resolve("npcs.yml"), neu.getBytes(StandardCharsets.UTF_8));
        assertEquals(List.of("mira.stimme"), dazu);
        YamlConfiguration y = YamlConfiguration.loadConfiguration(ordner.resolve("npcs.yml").toFile());
        assertEquals("aus", y.getString("bruno"));
        assertEquals("hell", y.getString("mira.stimme"));
    }

    @Test
    void shippedVersionListIsWellFormed() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/" + Inhalte.FASSUNGEN)) {
            Map<String, Set<String>> alt = Inhalte.lesen(in);
            assertTrue(alt.containsKey("config.yml") && alt.containsKey("dialoge/mira.yml") && alt.containsKey("npcs.yml"), alt.keySet().toString());
            long zeilen;
            try (InputStream again = getClass().getResourceAsStream("/" + Inhalte.FASSUNGEN)) {
                zeilen = new String(again.readAllBytes(), StandardCharsets.UTF_8).lines()
                        .filter(l -> !l.isBlank() && !l.startsWith("#")).count();
            }
            assertEquals(zeilen, alt.values().stream().mapToLong(Set::size).sum(), "jede Zeile lesbar");
        }
    }
}
