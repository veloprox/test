package dev.pfotenhain.natur;

import dev.pfotenhain.item.ItemCatalog;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Die Modelldaten aus kreatur-modelle.json (erzeugt von tools/pack/kreaturen.py) passen zu kreaturen.yml und
 * zum Ressourcenpaket: Jedes Tier hat ein Modell, jede Fassung eine Item-Definition und ein Modell im Paket.
 */
class KreaturmodellTest {

    static final Path RES = Path.of("src", "main", "resources");
    static final Path PACK = Path.of("..", "resourcepack");
    static final Set<String> INSEKTEN_BEWEGUNG = Set.of("flattern", "schwirren", "schweben", "glimmen", "klettern",
            "huepfen", "flitzen", "lauern", "krabbeln", "schleichen");
    static final Set<String> FISCH_BEWEGUNG = Set.of("schwimmen", "treiben");

    static Map<String, Kreaturmodell> modelle() throws IOException {
        try (Reader r = Files.newBufferedReader(RES.resolve("kreatur-modelle.json"), StandardCharsets.UTF_8)) {
            return Kreaturmodell.laden(r);
        }
    }

    static ItemCatalog katalog() {
        return ItemCatalog.load(YamlConfiguration.loadConfiguration(RES.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(RES.resolve("kreaturen.yml").toFile()), new ArrayList<>());
    }

    @Test
    void jedesTierHatSeinModellImPaket() throws IOException {
        Map<String, Kreaturmodell> m = modelle();
        ItemCatalog c = katalog();
        List<String> fehler = new ArrayList<>();
        int tiere = 0;
        for (Kreatur.Art art : Kreatur.Art.values()) {
            for (Kreatur k : c.kreaturen(art)) {
                tiere++;
                Kreaturmodell km = m.get(k.id());
                if (km == null) {
                    fehler.add(k.id() + ": kein Modell");
                    continue;
                }
                Set<String> bewegungen = art == Kreatur.Art.FISCH ? FISCH_BEWEGUNG : INSEKTEN_BEWEGUNG;
                if (!bewegungen.contains(km.bewegung())) fehler.add(k.id() + ": unbekannte Bewegung " + km.bewegung());
                for (String f : km.fassungen()) {
                    String modell = km.modell(f);
                    Path def = PACK.resolve(Kreaturmodell.paketPfad(modell));
                    if (!Files.isRegularFile(def)) {
                        fehler.add(k.id() + ": Item-Definition fehlt: " + def);
                    } else if (!Files.readString(def).contains("\"pfotenhain:item/" + modell + "\"")) {
                        fehler.add(def + " zeigt nicht auf das Modell " + modell);
                    }
                    if (!Files.isRegularFile(PACK.resolve("assets/pfotenhain/models/item/" + modell + ".json"))) {
                        fehler.add(k.id() + ": Modell fehlt: " + modell);
                    }
                }
                // im Inventar das Bild, in der Hand das 3D-Modell
                Path hand = PACK.resolve("assets/pfotenhain/items/" + k.id() + ".json");
                if (!Files.isRegularFile(hand) || !Files.readString(hand).contains("kreatur/" + k.id() + "_hand")) {
                    fehler.add(k.id() + ": items/" + k.id() + ".json zeigt in der Hand nicht das 3D-Modell");
                }
            }
        }
        assertEquals(List.of(), fehler);
        assertEquals(tiere, m.size(), "kreatur-modelle.json hat genau die Tiere aus kreaturen.yml");
    }

    @Test
    void insektenHabenIhreEchteGroesseUndFischeIhreLaenge() throws IOException {
        for (Kreaturmodell km : modelle().values()) {
            if (FISCH_BEWEGUNG.contains(km.bewegung())) {
                // 50 cm sind ein halber Block lang
                assertEquals(0.5, km.skalierung(50) * km.laenge() / 16, 1e-5, km.id());
                assertEquals(Kreaturmodell.FISCH_MAX, km.skalierung(900) * km.laenge() / 16, 1e-5, km.id() + " (gedeckelt)");
                assertEquals(Kreaturmodell.FISCH_MIN, km.skalierung(2) * km.laenge() / 16, 1e-5, km.id() + " (mindestens)");
            } else {
                assertTrue(km.groesse() > 0.05 && km.groesse() < 0.6, km.id() + " ist " + km.groesse() + " Blöcke groß");
                assertEquals(km.groesse(), km.skalierung() * km.ausdehnung() / 16, 1e-5, km.id());
            }
        }
    }

    @Test
    void fehlendeFassungenFallenAufDenStandardZurueck() throws IOException {
        Kreaturmodell falter = modelle().get("kohlweissling");
        assertEquals("kreatur/kohlweissling_rast", falter.modell("rast"));
        assertEquals("kreatur/kohlweissling_flug", falter.modell("zappelt"));
        assertEquals("flug", falter.fassung("zappelt", "flug"));
        Kreaturmodell ameise = modelle().get("ameise");
        assertEquals("ruhe", ameise.fassung("flug"));
    }

    @Test
    void kaputteDateienWerdenMitGrundAbgelehnt() {
        assertThrows(IllegalArgumentException.class, () -> Kreaturmodell.laden(new StringReader("{")));
        assertThrows(IllegalArgumentException.class, () -> Kreaturmodell.laden(new StringReader("{}")));
        assertThrows(IllegalArgumentException.class, () -> Kreaturmodell.laden(new StringReader("[]")));
        assertThrows(IllegalArgumentException.class, () -> Kreaturmodell.laden(new StringReader(
                "{\"ameise\": {\"ansicht\": \"oben\", \"bewegung\": \"krabbeln\"}}")));
        assertThrows(IllegalArgumentException.class, () -> Kreaturmodell.laden(new StringReader(
                "{\"ameise\": {\"ansicht\": \"oben\", \"bewegung\": \"krabbeln\", \"groesse\": 0.1, \"vorne\": 180,"
                        + " \"laenge\": 10, \"ausdehnung\": 10, \"hoehe\": 1, \"fassungen\": []}}")));
    }

    /** Die Fische im Wasser (WasserFische) zeigen nur Arten, die schwimmen oder treiben können. */
    @Test
    void fastJederFischKannImWasserSchwimmen() throws IOException {
        Map<String, Kreaturmodell> m = modelle();
        List<String> nicht = new ArrayList<>();
        int fische = 0;
        for (Kreatur k : katalog().kreaturen(Kreatur.Art.FISCH)) {
            fische++;
            Kreaturmodell km = m.get(k.id());
            if (!"treiben".equals(km.bewegung()) && !km.fassungen().contains("schwimmt")) nicht.add(k.id());
        }
        assertEquals(List.of("frosch"), nicht, "nur der Frosch sitzt lieber am Ufer");
        assertTrue(fische > 30);
    }
}
