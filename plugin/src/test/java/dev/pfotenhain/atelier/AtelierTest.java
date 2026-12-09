package dev.pfotenhain.atelier;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Sasha kann alle Nachbarn malen: Für jeden gibt es ein fertiges Kartenbild (tools/pack/portraets.py). */
class AtelierTest {

    static final Path RES = Path.of("src", "main", "resources");

    @Test
    void jederNachbarHatEinPortraet() throws Exception {
        Set<String> nachbarn = YamlConfiguration.loadConfiguration(RES.resolve("bewohner.yml").toFile())
                .getConfigurationSection("bewohner").getKeys(false);
        Set<String> bilder = new HashSet<>();
        try (Stream<Path> s = Files.list(RES.resolve("portraets"))) {
            s.filter(p -> p.toString().endsWith(".png")).forEach(p -> bilder.add(p.getFileName().toString().replace(".png", "")));
        }
        assertEquals(nachbarn, bilder);
        for (String id : nachbarn) {
            try (InputStream in = Files.newInputStream(RES.resolve("portraets/" + id + ".png"))) {
                Optional<int[]> px = AtelierService.lesen(in);
                assertTrue(px.isPresent(), id + ": kein Bild mit 128 × 128 Pixeln");
                long deckend = java.util.Arrays.stream(px.get()).filter(c -> (c >>> 24) == 0xFF).count();
                assertEquals((long) AtelierService.N * AtelierService.N, deckend, id + ": Bild hat Löcher");
            }
        }
    }

    @Test
    void preisPasstZumDialog() {
        assertEquals("2.500", dev.pfotenhain.dialog.Platzhalter.BEISPIELE.get("portraet_preis"));
        assertEquals("2.500", dev.pfotenhain.wirtschaft.Eicheln.format(AtelierService.PREIS));
    }
}
