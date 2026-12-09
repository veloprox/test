package dev.pfotenhain;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Was im Plugin steckt, kommt auch in den Datenordner und wird bei Updates abgeglichen. */
class MitgelieferteDateienTest {

    private static final Path RES = Path.of("src", "main", "resources");

    /** Fehlt eine Dialogdatei in der Liste, hat ein Charakter auf dem Server keine Gespräche. */
    @Test
    void everyDialogueFileIsShipped() throws Exception {
        List<String> dateien;
        try (Stream<Path> s = Files.walk(RES.resolve("dialoge"))) {
            dateien = s.filter(p -> p.toString().endsWith(".yml"))
                    .map(p -> RES.relativize(p).toString().replace('\\', '/')).sorted().toList();
        }
        assertEquals(dateien, PfotenhainPlugin.DEFAULT_DIALOGS.stream().sorted().toList());
    }

    /** Die Inhaltsdateien gibt es, und das Werkzeug für die Prüfsummen kennt sie alle. */
    @Test
    void contentFilesExistAndTheChecksumToolKnowsThem() throws Exception {
        String werkzeug = Files.readString(Path.of("..", "tools", "inhalte_fassungen.py"));
        for (String d : PfotenhainPlugin.INHALTE) {
            assertTrue(Files.isRegularFile(RES.resolve(d)), d + " fehlt im Plugin");
            assertTrue(werkzeug.contains("\"" + d + "\""), d + " fehlt in FESTE von tools/inhalte_fassungen.py");
        }
        for (String d : List.of("config.yml", "npcs.yml")) {
            assertTrue(werkzeug.contains("\"" + d + "\""), d + " fehlt in FESTE von tools/inhalte_fassungen.py");
        }
    }
}
