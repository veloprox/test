package dev.pfotenhain.klang;

import org.junit.jupiter.api.Test;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundCatalogTest {

    static SoundCatalog load() throws Exception {
        try (InputStream in = SoundCatalogTest.class.getResourceAsStream("/klang-manifest.json")) {
            return SoundCatalog.load(in);
        }
    }

    @Test
    void everyHourHasItsOwnTrack() throws Exception {
        SoundCatalog c = load();
        for (int h = 0; h < 24; h++) {
            String id = String.format("musik.stunde_%02d", h);
            assertTrue(c.has(id), id);
            assertTrue(c.get(id).durationTicks() > 20 * 60, id + " zu kurz");
            assertTrue(c.get(id).stream(), id + " sollte gestreamt werden");
        }
    }

    @Test
    void uiJinglesAndVoicesExist() throws Exception {
        SoundCatalog c = load();
        for (String id : new String[]{"jingle.stunde", "jingle.willkommen", "ui.dialog_oeffnen", "ui.dialog_schliessen",
                "ui.dialog_weiter", "ui.auswahl", "ui.bestaetigen", "musik.lagerfeuer", "musik.ankunft",
                "musik.regen_tag", "musik.regen_nacht", "musik.schnee", "musik.wolkeninsel"}) {
            assertTrue(c.has(id), id);
        }
        for (String voice : new String[]{"piepsig", "hell", "mittel", "tief", "rau"}) {
            for (int i = 0; i < 16; i++) {
                assertTrue(c.has("stimme." + voice + "." + i), voice + " " + i);
            }
        }
    }
}
