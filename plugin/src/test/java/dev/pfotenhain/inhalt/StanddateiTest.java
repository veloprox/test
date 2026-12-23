package dev.pfotenhain.inhalt;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StanddateiTest {

    private static final Logger LOG = Logger.getLogger("test");

    @TempDir
    Path ordner;

    private File datei(String inhalt) throws Exception {
        Path p = ordner.resolve("museum.yml");
        if (inhalt != null) Files.writeString(p, inhalt);
        return p.toFile();
    }

    private List<String> dateien() {
        String[] l = ordner.toFile().list();
        Arrays.sort(l);
        return List.of(l);
    }

    @Test
    void ohneDateiIstDerStandLeer() throws Exception {
        assertTrue(Standdatei.lesen(datei(null), LOG).getKeys(false).isEmpty());
        assertTrue(Standdatei.versuchen(datei(null), LOG).isPresent());
        assertEquals(List.of(), dateien());
    }

    @Test
    void schreibtUndLiest() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.set("spenden.karpfen.name", "Zoé");
        y.set("seed", -3666491218565840431L);
        File f = new File(ordner.toFile(), "neu/museum.yml");
        Standdatei.schreiben(f, y);
        Standdatei.schreiben(f, y); // auch über eine vorhandene Datei
        YamlConfiguration g = Standdatei.lesen(f, LOG);
        assertEquals("Zoé", g.getString("spenden.karpfen.name"));
        assertEquals(-3666491218565840431L, ((Number) g.get("seed")).longValue(), "der Weltseed bleibt auf die Ziffer genau");
        assertEquals(List.of("museum.yml"), List.of(f.getParentFile().list()), "keine halbe Datei bleibt liegen");
    }

    /** Ein Tippfehler von Hand: Das nächste Speichern darf den alten Inhalt nicht unwiederbringlich überschreiben. */
    @Test
    void beschaedigtesBleibtAlsKopieLiegen() throws Exception {
        String kaputt = "spenden:\n  karpfen: {name: Zoé\n  hecht: 3\n";
        File f = datei(kaputt);
        assertTrue(Standdatei.versuchen(f, LOG).isEmpty());
        assertTrue(Standdatei.lesen(f, LOG).getKeys(false).isEmpty());
        assertEquals(List.of("museum.yml", "museum.yml.kaputt"), dateien(), "zweimal gelesen, aber nur eine Kopie");
        assertEquals(kaputt, Files.readString(ordner.resolve("museum.yml.kaputt")));

        // später geht noch einmal etwas kaputt: Die erste Kopie bleibt
        Standdatei.lesen(datei("a: 1\n\tb: 2\n"), LOG);
        assertEquals(List.of("museum.yml", "museum.yml.kaputt", "museum.yml.kaputt2"), dateien());
        assertEquals(kaputt, Files.readString(ordner.resolve("museum.yml.kaputt")));
    }

    /** Nach einem Stromausfall kann eine Datei da sein, aber leer oder voller Nullen. */
    @Test
    void leereDateiGiltAlsBeschaedigt() throws Exception {
        assertTrue(Standdatei.versuchen(datei(""), LOG).isEmpty());
        assertTrue(Standdatei.versuchen(datei("\0\0\0\0"), LOG).isEmpty());
        assertTrue(Standdatei.versuchen(datei("# Nur eine Kopfzeile, noch keine Einträge\n"), LOG).isPresent());
    }
}
