package dev.pfotenhain;

import dev.pfotenhain.sprache.Sprache;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Was aus config.yml bei den Spielern ankommt: der Name der Welt und der Satz zum Ressourcenpaket. */
class PfotenhainConfigTest {

    private static final Path RES = Path.of("src", "main", "resources");

    @AfterEach
    void zurueck() {
        Sprache.setzen(Sprache.Code.DE, java.util.Map.of());
    }

    private static PfotenhainConfig config(String... werte) {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(RES.resolve("config.yml").toFile());
        for (int i = 0; i < werte.length; i += 2) y.set(werte[i], werte[i + 1]);
        return PfotenhainConfig.from(y, Logger.getAnonymousLogger());
    }

    /** Alle sehen die Abfrage beim ersten Beitreten: in der Sprache des Servers und mit dem eigenen Namen. */
    @Test
    void thePackPromptFollowsLanguageAndName() throws Exception {
        assertEquals("Pfotenhain braucht sein Ressourcenpaket für Musik, Stimmen und die Dialogbox.", config().pack().prompt());
        assertEquals("Kleewinkel braucht sein Ressourcenpaket für Musik, Stimmen und die Dialogbox.",
                config("stadt.name", "Kleewinkel").pack().prompt());
        try (Reader r = Files.newBufferedReader(RES.resolve("sprache/en.yml"))) {
            Sprache.setzen(Sprache.Code.EN, Sprache.tabelle(r));
        }
        String englisch = "Pfotenhain needs its resource pack for music, voices and the dialog box.";
        assertEquals(englisch, config().pack().prompt());
        assertEquals(englisch, config("ressourcenpaket.hinweis",
                "Pfotenhain braucht sein Ressourcenpaket für Musik, Stimmen und die Dialogbox.").pack().prompt(),
                "Der alte Standardsatz aus 1.0 zählt nicht als eigener Text");
        assertEquals("Bitte einmal Ja sagen!", config("ressourcenpaket.hinweis", "Bitte einmal Ja sagen!").pack().prompt());
    }
}
