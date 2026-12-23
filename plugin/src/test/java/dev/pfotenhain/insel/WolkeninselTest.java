package dev.pfotenhain.insel;

import dev.pfotenhain.item.Genus;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.natur.Verfuegbarkeit;
import dev.pfotenhain.stadt.Halt;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.Season;
import dev.pfotenhain.zeit.WeatherForecast;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Die Wolkeninseln ohne Server: Lage, Plätze, Federn, Wasser, Blöcke, Inseltiere und Aufgaben. */
class WolkeninselTest {

    static final Path RES = Path.of("src", "main", "resources");

    @Test
    void inselnLiegenInEinerReiheMitAbstand() {
        Set<String> namen = new HashSet<>();
        for (int i = 0; i < Inselplan.PLAETZE; i++) {
            Inselplan p = Inselplan.von(i);
            assertSame(p, Inselplan.von(i), "jede Insel wird nur einmal berechnet");
            assertEquals(i, p.platz());
            assertTrue(namen.add(p.name()), "Name doppelt: " + p.name());
            assertEquals(OptionalInt.of(i), Inselplan.platzBei(p.mitteX() + 20, p.mitteZ() - 20));
            assertEquals(Optional.of(p), Inselplan.bei(p.mitteX() + 3, p.mitteZ()));
            assertTrue(Inselplan.bei(p.mitteX() + Inselplan.ABSTAND / 2.0 - 1, p.mitteZ()).isEmpty(), "zwischen den Inseln");
            // Die Insel passt in ihre Reichweite (dort sucht der Generator, dort fängt Greta auf)
            for (int x = p.mitteX() - Inselplan.REICHWEITE - 8; x <= p.mitteX() + Inselplan.REICHWEITE + 8; x += 2) {
                for (int z = p.mitteZ() - Inselplan.REICHWEITE - 8; z <= p.mitteZ() + Inselplan.REICHWEITE + 8; z += 2) {
                    if (p.spalte(x, z).isPresent() || !p.gebaut(x, z).isEmpty()) {
                        assertTrue(p.nahe(x + 0.5, z + 0.5, Inselplan.REICHWEITE), p.name() + ": " + x + "/" + z);
                    }
                }
            }
        }
        assertTrue(Inselplan.platzBei(-Inselplan.ABSTAND, Inselplan.reiheZ()).isEmpty());
        assertTrue(Inselplan.platzBei(0, Inselplan.reiheZ() + Inselplan.ABSTAND).isEmpty());
        assertTrue(Inselplan.platzBei(Inselplan.ABSTAND * Inselplan.PLAETZE, Inselplan.reiheZ()).isEmpty());
    }

    @Test
    void ankunftImKorbUndGretaStehenFrei() {
        for (int i = 0; i < Inselplan.PLAETZE; i++) {
            Inselplan p = Inselplan.von(i);
            Set<String> plaetze = new HashSet<>();
            for (int k = 0; k < Aufgabe.GRUPPE_MAX; k++) {
                Inselplan.Platz a = p.ankunft(k);
                assertTrue(plaetze.add(Math.floor(a.x()) + "/" + Math.floor(a.z())), p.name() + ": zwei Ankünfte auf einem Platz");
                frei(p, a, "Ankunft " + k);
                assertTrue(Math.abs(a.x() - p.korb().x() - 0.5) <= 1 && Math.abs(a.z() - p.korb().z() - 0.5) <= 1,
                        p.name() + ": Ankunft " + k + " liegt nicht im Korb");
            }
            assertEquals(p.ankunft(0), p.ankunft(Aufgabe.GRUPPE_MAX));
            frei(p, p.greta(), "Greta");
        }
    }

    /** Fester Boden unter den Füßen, Platz für Füße und Kopf, kein Wasser. */
    private static void frei(Inselplan p, Inselplan.Platz pl, String was) {
        int x = (int) Math.floor(pl.x());
        int y = (int) Math.floor(pl.y());
        int z = (int) Math.floor(pl.z());
        Set<Integer> gebaut = new HashSet<>();
        p.gebaut(x, z).forEach(s -> gebaut.add(s.y()));
        assertTrue(gebaut.contains(y - 1) || p.boden(x, z) == y - 1, p.name() + " " + was + ": kein Boden unter den Füßen");
        assertFalse(gebaut.contains(y) || gebaut.contains(y + 1), p.name() + " " + was + ": steckt in etwas Gebautem");
        assertTrue(p.boden(x, z) < y, p.name() + " " + was + ": steckt im Boden");
        assertTrue(p.spalte(x, z).map(s -> !s.nass()).orElse(false), p.name() + " " + was + ": im Wasser");
    }

    @Test
    void federnLiegenFreiUndReichenFuerVier() {
        int hoechstens = Aufgabe.ziel(Aufgabe.Art.FEDERN, Aufgabe.GRUPPE_MAX);
        for (int i = 0; i < Inselplan.PLAETZE; i++) {
            Inselplan p = Inselplan.von(i);
            List<Inselplan.Stelle> federn = p.federStellen();
            assertTrue(federn.size() >= hoechstens, p.name() + ": nur " + federn.size() + " Stellen für Federn");
            Set<String> doppelt = new HashSet<>();
            boolean amSteg = false;
            for (Inselplan.Stelle f : federn) {
                assertTrue(doppelt.add(f.x() + "/" + f.z()), p.name() + ": zwei Federn an einer Stelle");
                assertTrue(p.nahe(f.x(), f.z(), Inselplan.REICHWEITE));
                if (p.steg(f.x(), f.z())) {
                    amSteg = true;
                    assertEquals(Inselplan.STRAND + 1, f.y(), p.name() + ": Feder auf dem Steg");
                    continue;
                }
                Optional<Inselplan.Spalte> s = p.spalte(f.x(), f.z());
                assertTrue(s.isPresent() && !s.get().nass(), p.name() + ": Feder im Wasser bei " + f);
                assertEquals(p.boden(f.x(), f.z()) + 1, f.y(), p.name() + ": Feder schwebt oder steckt im Boden bei " + f);
                assertTrue(p.gebaut(f.x(), f.z()).stream().noneMatch(st -> st.y() == f.y() || st.y() == f.y() + 1),
                        p.name() + ": Feder steckt in etwas Gebautem bei " + f);
            }
            assertTrue(amSteg, p.name() + ": eine Feder liegt am Ende des Stegs");
        }
    }

    /** Schilf wächst nur direkt neben dem Wasser, Blumen auf Erde: Nichts bricht beim nächsten Blockupdate ab. */
    @Test
    void aufDenInselnHatAllesHalt() {
        List<String> fehler = new ArrayList<>();
        int schilf = 0;
        for (int i = 0; i < Inselplan.PLAETZE; i++) {
            Inselplan p = Inselplan.von(i);
            java.util.Map<Long, List<Inselplan.Stueck>> alle = new java.util.HashMap<>();
            Halt.Sicht sicht = (x, y, z) -> {
                Optional<Inselplan.Spalte> s = p.spalte(x, z);
                List<Inselplan.Stueck> da = alle.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL,
                        k -> s.map(sp -> p.stuecke(x, z, sp)).orElseGet(() -> p.gebaut(x, z)));
                for (Inselplan.Stueck st : da) if (st.y() == y) return st.block();
                if (s.isEmpty() || y < s.get().unten()) return "minecraft:air";
                if (y <= s.get().oben()) return y == s.get().oben() ? s.get().decke() : "minecraft:dirt";
                return y <= s.get().wasser() ? "minecraft:water" : "minecraft:air";
            };
            for (int x = p.mitteX() - Inselplan.REICHWEITE; x <= p.mitteX() + Inselplan.REICHWEITE; x++) {
                for (int z = p.mitteZ() - Inselplan.REICHWEITE; z <= p.mitteZ() + Inselplan.REICHWEITE; z++) {
                    int px = x;
                    int pz = z;
                    List<Inselplan.Stueck> da = p.spalte(x, z).map(s -> p.stuecke(px, pz, s)).orElseGet(() -> p.gebaut(px, pz));
                    for (Inselplan.Stueck s : da) {
                        if (s.block().equals("minecraft:sugar_cane")) schilf++;
                        if (!Halt.haelt(sicht, x, s.y(), z)) fehler.add(p.name() + ": " + s.block() + " bei " + x + ", " + s.y() + ", " + z);
                    }
                }
            }
        }
        assertEquals(List.of(), fehler);
        assertTrue(schilf > 200, "nur " + schilf + " Schilf auf allen Inseln");
    }

    @Test
    void jedeInselHatLaguneQuellteichUndSteg() {
        for (int i = 0; i < Inselplan.PLAETZE; i++) {
            Inselplan p = Inselplan.von(i);
            assertEquals(Optional.of(Kreatur.Ort.MEER), p.gewaesser(p.mitteX(), p.mitteZ()), p.name() + ": Lagune in der Mitte");
            double[] t = p.teich();
            assertEquals(Optional.of(Kreatur.Ort.TEICH), p.gewaesser((int) Math.floor(t[0]), (int) Math.floor(t[1])),
                    p.name() + ": Quellteich");
            assertTrue(t[2] >= 1.8, p.name() + ": Teich zu klein");
            int steg = 0;
            int ueberWasser = 0;
            int land = 0;
            for (int x = p.mitteX() - Inselplan.REICHWEITE; x <= p.mitteX() + Inselplan.REICHWEITE; x++) {
                for (int z = p.mitteZ() - Inselplan.REICHWEITE; z <= p.mitteZ() + Inselplan.REICHWEITE; z++) {
                    Optional<Inselplan.Spalte> s = p.spalte(x, z);
                    if (s.isPresent() && !s.get().nass()) land++;
                    if (!p.steg(x, z)) continue;
                    steg++;
                    if (s.map(Inselplan.Spalte::nass).orElse(false)) ueberWasser++;
                }
            }
            assertTrue(steg >= 9 && ueberWasser >= 6, p.name() + ": Steg " + steg + ", davon über Wasser " + ueberWasser);
            assertTrue(land > 1200, p.name() + ": nur " + land + " Blöcke Land");
            assertEquals(Optional.empty(), p.gewaesser(p.mitteX() + Inselplan.REICHWEITE, p.mitteZ()), "außerhalb kein Wasser");
        }
    }

    @Test
    void alleBloeckeGibtEsUndDerGeneratorKenntSie() {
        List<String> fehler = new ArrayList<>();
        Set<String> bekannt = new HashSet<>(Inselplan.alleBloecke());
        for (String id : bekannt) {
            String name = id.contains("[") ? id.substring(0, id.indexOf('[')) : id;
            if (Material.matchMaterial(name) == null) fehler.add(id + ": gibt es nicht");
            if (id.contains("[") && !id.matches("minecraft:[a-z_]+\\[[a-z_]+=[a-z0-9_]+(,[a-z_]+=[a-z0-9_]+)*]")) {
                fehler.add(id + ": Schreibweise");
            }
        }
        for (int i = 0; i < Inselplan.PLAETZE; i += 3) {
            Inselplan p = Inselplan.von(i);
            for (int x = p.mitteX() - Inselplan.REICHWEITE; x <= p.mitteX() + Inselplan.REICHWEITE; x++) {
                for (int z = p.mitteZ() - Inselplan.REICHWEITE; z <= p.mitteZ() + Inselplan.REICHWEITE; z++) {
                    Optional<Inselplan.Spalte> s = p.spalte(x, z);
                    List<Inselplan.Stueck> teile = s.isPresent() ? p.stuecke(x, z, s.get()) : p.gebaut(x, z);
                    for (Inselplan.Stueck t : teile) {
                        if (!bekannt.contains(t.block())) fehler.add(t.block() + ": fehlt in alleBloecke()");
                    }
                    if (s.isEmpty()) continue;
                    if (!bekannt.contains(s.get().decke())) fehler.add(s.get().decke() + ": fehlt in alleBloecke()");
                    for (int y = s.get().unten(); y < s.get().oben(); y++) {
                        String g = p.gestein(x, y, z, s.get());
                        if (!bekannt.contains(g)) fehler.add(g + ": fehlt in alleBloecke()");
                    }
                }
            }
        }
        assertEquals(List.of(), fehler.stream().distinct().toList());
    }

    @Test
    void inseltiereLebenNurObenUndSindImmerDa() {
        ItemCatalog c = ItemCatalog.load(YamlConfiguration.loadConfiguration(RES.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(RES.resolve("kreaturen.yml").toFile()), new ArrayList<>());
        List<Kreatur> fische = c.kreaturen(Kreatur.Art.FISCH);
        List<Kreatur> insekten = c.kreaturen(Kreatur.Art.INSEKT);
        assertEquals(10, fische.stream().filter(Kreatur::insel).count());
        assertEquals(10, insekten.stream().filter(Kreatur::insel).count());
        assertTrue(fische.stream().filter(Kreatur::insel).allMatch(k -> k.ort() == Kreatur.Ort.MEER || k.ort() == Kreatur.Ort.TEICH),
                "Inselfische leben in der Lagune oder im Quellteich");
        assertTrue(fische.size() <= 45 && insekten.size() <= 45, "das Sammelbuch zeigt höchstens 45 je Gruppe");
        List<String> luecken = new ArrayList<>();
        for (boolean sued : List.of(false, true)) {
            for (int monat = 1; monat <= 12; monat++) {
                for (int stunde = 0; stunde < 24; stunde++) {
                    ZonedDateTime t = ZonedDateTime.of(2026, monat, 15, stunde, 30, 0, 0, ZoneId.of("Europe/Berlin"));
                    Moment m = new Moment(t, t.toLocalDate(), Season.of(t.toLocalDate(), sued), WeatherForecast.Weather.KLAR, false);
                    for (Kreatur.Ort ort : List.of(Kreatur.Ort.MEER, Kreatur.Ort.TEICH)) {
                        List<Kreatur> oben = Verfuegbarkeit.verfuegbar(fische, ort, m, sued, true);
                        if (oben.isEmpty()) luecken.add("Insel " + ort + " " + monat + "/" + stunde);
                        assertTrue(oben.stream().allMatch(Kreatur::insel));
                    }
                    for (Kreatur.Ort ort : List.of(Kreatur.Ort.MEER, Kreatur.Ort.TEICH, Kreatur.Ort.FLUSS)) {
                        assertTrue(Verfuegbarkeit.verfuegbar(fische, ort, m, sued, false).stream().noneMatch(Kreatur::insel),
                                "unten beißt kein Inselfisch an");
                    }
                    if (insekten.stream().noneMatch(k -> k.insel() && Verfuegbarkeit.jetzt(k, m, sued))) {
                        luecken.add("Inselinsekten " + monat + "/" + stunde);
                    }
                }
            }
        }
        assertEquals(List.of(), luecken);
        Kreatur anemone = c.kreaturen(Kreatur.Art.FISCH).stream().filter(k -> k.id().equals("anemonenfisch")).findFirst().orElseThrow();
        assertEquals("Wolkeninsel, Lagune", anemone.ortText());
        assertEquals("ganzjährig", Verfuegbarkeit.monate(anemone, false));
    }

    private static Kreatur tier(Kreatur.Art art, boolean insel) {
        Kreatur.Ort ort = art == Kreatur.Art.FISCH ? Kreatur.Ort.MEER : Kreatur.Ort.BLUMEN;
        return new Kreatur("x", "Test", Genus.M, art, ort, 0b1_1111_1111_1110, List.of(), Kreatur.Wetter.ALLE,
                10, 20, 100, 10, "Hallo.", false, insel);
    }

    @Test
    void aufgabenRichtenSichNachDerGruppe() {
        assertEquals(new Aufgabe(Aufgabe.Art.FEDERN, 8), Aufgabe.waehlen(0, 1));
        assertEquals(new Aufgabe(Aufgabe.Art.FISCHE, 11), Aufgabe.waehlen(1, 4));
        assertEquals(new Aufgabe(Aufgabe.Art.INSEKTEN, 7), Aufgabe.waehlen(-1, 2));
        assertEquals(14, Aufgabe.waehlen(3, 9).ziel(), "mehr als vier zählen wie vier");
        assertEquals(8, Aufgabe.waehlen(3, 0).ziel(), "allein zählt wie eins");
        Set<Aufgabe.Art> arten = EnumSet.noneOf(Aufgabe.Art.class);
        for (long z = 0; z < 30; z++) arten.add(Aufgabe.waehlen(z * 7919, 2).art());
        assertEquals(EnumSet.allOf(Aufgabe.Art.class), arten);

        Aufgabe federn = new Aufgabe(Aufgabe.Art.FEDERN, 8);
        assertEquals("Gretas Federn: 3 von 8", federn.stand(3));
        assertEquals("Gretas Federn: 8 von 8", federn.stand(12));
        assertEquals("8 Federn", federn.menge());
        assertEquals("1 Fisch", new Aufgabe(Aufgabe.Art.FISCHE, 1).menge());
        assertEquals("5 Insekten", new Aufgabe(Aufgabe.Art.INSEKTEN, 5).menge());

        Aufgabe fische = new Aufgabe(Aufgabe.Art.FISCHE, 5);
        Aufgabe insekten = new Aufgabe(Aufgabe.Art.INSEKTEN, 5);
        assertTrue(fische.zaehlt(tier(Kreatur.Art.FISCH, true)));
        assertFalse(fische.zaehlt(tier(Kreatur.Art.FISCH, false)), "Fische von unten zählen nicht");
        assertFalse(fische.zaehlt(tier(Kreatur.Art.INSEKT, true)));
        assertTrue(insekten.zaehlt(tier(Kreatur.Art.INSEKT, true)));
        assertFalse(insekten.zaehlt(tier(Kreatur.Art.INSEKT, false)));
        assertFalse(federn.zaehlt(tier(Kreatur.Art.FISCH, true)), "Federn findet man nur");
    }

    @Test
    void gretasTexteFuerGruppeUndZeit() {
        assertEquals("Ada", WolkeninselService.aufzaehlung(List.of("Ada")));
        assertEquals("Ada und Bo", WolkeninselService.aufzaehlung(List.of("Ada", "Bo")));
        assertEquals("Ada, Bo und Cy", WolkeninselService.aufzaehlung(List.of("Ada", "Bo", "Cy")));
        assertEquals("eine Minute", WolkeninselService.restText(0));
        assertEquals("eine Minute", WolkeninselService.restText(42_000));
        assertEquals("2 Minuten", WolkeninselService.restText(61_000));
        assertEquals("25 Minuten", WolkeninselService.restText(25 * 60_000L));
    }

    @Test
    void wolkenmeerHatLueckenUndBausche() {
        int luecken = 0;
        int dick = 0;
        for (int x = 0; x < 400; x += 3) {
            for (int z = Inselplan.reiheZ() - 200; z < Inselplan.reiheZ() + 200; z += 3) {
                int w = Inselplan.wolke(x, z);
                assertTrue(w >= 0 && w <= 4);
                if (w == 0) luecken++;
                if (w >= 3) dick++;
            }
        }
        assertTrue(luecken > 500 && dick > 500, "Lücken " + luecken + ", dicke Wolken " + dick);
    }
}
