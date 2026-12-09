package dev.pfotenhain.imkerei;

import dev.pfotenhain.imkerei.Honig.Fund;
import dev.pfotenhain.imkerei.Honig.Kasten;
import dev.pfotenhain.imkerei.Honig.Sorte;
import dev.pfotenhain.imkerei.Honig.Umgebung;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.zeit.Season;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HonigTest {

    private static final Function<LocalDate, Season> NORDEN = d -> Season.of(d, false);
    private static final LocalDate MAI = LocalDate.of(2026, 5, 4);

    private static Umgebung blueten(Object... paare) {
        java.util.EnumMap<Sorte, Integer> m = new java.util.EnumMap<>(Sorte.class);
        int blaetter = 0;
        for (int i = 0; i < paare.length; i += 2) {
            if (paare[i] == null) blaetter = (Integer) paare[i + 1];
            else m.put((Sorte) paare[i], (Integer) paare[i + 1]);
        }
        return new Umgebung(m, blaetter);
    }

    @Test
    void bluetenNachFarbe() {
        assertEquals(Optional.of(Sorte.LOEWENZAHN), Honig.bluete("dandelion", Season.SOMMER));
        assertEquals(Optional.of(Sorte.LOEWENZAHN), Honig.bluete("minecraft:sunflower", Season.SOMMER));
        assertEquals(Optional.of(Sorte.ROSE), Honig.bluete("minecraft:potted_poppy", Season.HERBST), "Topfblumen zählen mit");
        assertEquals(Optional.of(Sorte.FLIEDER), Honig.bluete("cornflower", Season.SOMMER));
        assertEquals(Optional.of(Sorte.WIESE), Honig.bluete("oxeye_daisy", Season.SOMMER));
        // Kirschbäume blühen nur im Frühling, sonst sind sie Laub
        assertEquals(Optional.of(Sorte.KIRSCHBLUETE), Honig.bluete("cherry_leaves", Season.FRUEHLING));
        assertEquals(Optional.empty(), Honig.bluete("cherry_leaves", Season.SOMMER));
        assertEquals(Fund.BLATT, Honig.fund("cherry_leaves", Season.SOMMER));
        assertEquals(Fund.BLUETE, Honig.fund("pink_petals", Season.FRUEHLING));
        assertEquals(Fund.NICHTS, Honig.fund("pink_petals", Season.WINTER), "Blütenblätter am Boden sind kein Laub");
        assertEquals(Fund.BLATT, Honig.fund("minecraft:oak_leaves", Season.WINTER));
        assertEquals(Fund.NICHTS, Honig.fund("stone", Season.SOMMER));
        assertEquals(Fund.NICHTS, Honig.fund("wither_rose", Season.SOMMER));
        assertEquals(Fund.BLUETE, Honig.fund("flowering_azalea_leaves", Season.SOMMER), "blühende Azaleen sind Blüten");
    }

    @Test
    void dieSorteRichtetSichNachDerHauptfarbe() {
        assertEquals(Optional.of(Sorte.LOEWENZAHN), blueten(Sorte.LOEWENZAHN, 10, Sorte.ROSE, 2).sorte());
        assertEquals(Optional.of(Sorte.WIESE), blueten(Sorte.LOEWENZAHN, 5, Sorte.ROSE, 5).sorte(), "gemischt");
        assertEquals(Optional.of(Sorte.WIESE), blueten(Sorte.FLIEDER, 3).sorte(), "zu wenige für Sortenhonig");
        assertEquals(Optional.of(Sorte.FLIEDER), blueten(Sorte.FLIEDER, 6, Sorte.WIESE, 4).sorte(), "60 % reichen");
        assertEquals(Optional.of(Sorte.WIESE), blueten(Sorte.FLIEDER, 5, Sorte.WIESE, 4).sorte(), "56 % nicht");
        // Waldhonig: fast keine Blüten, aber viel Laub
        assertEquals(Optional.of(Sorte.WALD), blueten(null, 30).sorte());
        assertEquals(Optional.of(Sorte.WALD), blueten(Sorte.ROSE, 2, null, 30).sorte());
        assertEquals(Optional.of(Sorte.WIESE), blueten(Sorte.ROSE, 3, null, 30).sorte());
        assertEquals(Optional.empty(), blueten(null, Honig.WALD_BLAETTER - 1).sorte());
        assertEquals(Optional.empty(), Umgebung.LEER.sorte());
        assertEquals(0.0, Umgebung.LEER.kraft());
        assertEquals(Optional.of(Sorte.WIESE), blueten(Sorte.WIESE, 1).sorte(), "eine Blume ist besser als keine");
    }

    @Test
    void mehrBluetenMehrKraft() {
        assertEquals(0.5, blueten(Sorte.WIESE, 6).kraft(), 1e-9);
        assertEquals(1.0, blueten(Sorte.WIESE, Honig.GENUG_BLUETEN).kraft(), 1e-9);
        assertEquals(1.0, blueten(Sorte.WIESE, 40).kraft(), 1e-9);
        assertEquals(0.6, blueten(null, Honig.GENUG_BLAETTER).kraft(), 1e-9, "Wald sammelt langsamer");
        assertTrue(blueten(null, 24).kraft() < blueten(null, 48).kraft());
    }

    @Test
    void zaehlerSortiertBlueteUndLaub() {
        Honig.Zaehler z = new Honig.Zaehler(Season.FRUEHLING);
        for (String b : List.of("dandelion", "dandelion", "poppy", "cherry_leaves", "cherry_leaves", "oak_leaves", "stone",
                "minecraft:potted_allium", "grass_block")) {
            z.zaehlen(b);
        }
        Umgebung u = z.umgebung();
        assertEquals(Map.of(Sorte.LOEWENZAHN, 2, Sorte.ROSE, 1, Sorte.KIRSCHBLUETE, 2, Sorte.FLIEDER, 1), u.blueten());
        assertEquals(1, u.blaetter());
        assertEquals(6, u.anzahl());
    }

    @Test
    void ertragNachJahreszeitUndRegen() {
        Umgebung voll = blueten(Sorte.WIESE, 12);
        assertEquals(0.0, Honig.tagesertrag(voll, Season.WINTER, 0), "Winterruhe");
        assertEquals(1.0, Honig.tagesertrag(voll, Season.FRUEHLING, 0), 1e-9);
        assertTrue(Honig.tagesertrag(voll, Season.SOMMER, 0) > Honig.tagesertrag(voll, Season.FRUEHLING, 0));
        assertTrue(Honig.tagesertrag(voll, Season.HERBST, 0) < Honig.tagesertrag(voll, Season.FRUEHLING, 0));
        assertEquals(0.5, Honig.tagesertrag(voll, Season.FRUEHLING, 14), 1e-9, "Dauerregen: halb so viel");
        assertEquals(0.5, Honig.tagesertrag(voll, Season.FRUEHLING, 99), 1e-9);
        assertEquals(0.75, Honig.tagesertrag(voll, Season.FRUEHLING, 7), 1e-9);
        assertEquals(0.0, Honig.tagesertrag(Umgebung.LEER, Season.SOMMER, 0));
    }

    @Test
    void derKastenFuelltSichUeberNacht() {
        Umgebung voll = blueten(Sorte.FLIEDER, 12);
        Kasten k = Kasten.neu(MAI);
        assertSame(k, k.nachholen(MAI, voll, d -> 0, NORDEN), "am selben Tag passiert nichts");
        Kasten morgen = k.nachholen(MAI.plusDays(1), voll, d -> 0, NORDEN);
        assertEquals(1, morgen.glaeser());
        assertEquals(Sorte.FLIEDER, morgen.sorte());
        assertEquals(MAI.plusDays(1), morgen.tag());
        // nach ein paar Tagen ist er voll und sammelt nicht weiter
        Kasten spaeter = k.nachholen(MAI.plusDays(6), voll, d -> 0, NORDEN);
        assertTrue(spaeter.voll());
        assertEquals(Honig.VOLL, spaeter.glaeser());
        assertEquals(0.0, spaeter.angefangen());
        // halbe Kraft: alle zwei Tage ein Glas
        Kasten halb = k.nachholen(MAI.plusDays(3), blueten(Sorte.WIESE, 6), d -> 0, NORDEN);
        assertEquals(1, halb.glaeser());
        assertEquals(0.5, halb.angefangen(), 1e-9);
        // Regen an jedem Tag
        Kasten nass = k.nachholen(MAI.plusDays(2), voll, d -> 14, NORDEN);
        assertEquals(1, nass.glaeser());
        assertEquals(0.0, nass.angefangen(), 1e-9);
        // Ernten leert, das angefangene Glas bleibt
        Kasten geerntet = halb.geerntet();
        assertEquals(0, geerntet.glaeser());
        assertEquals(0.5, geerntet.angefangen(), 1e-9);
        assertEquals(Sorte.WIESE, geerntet.sorte());
    }

    @Test
    void imWinterRuhenDieBienenUndOhneBlutenAuch() {
        LocalDate januar = LocalDate.of(2027, 1, 10);
        Kasten k = Kasten.neu(januar).nachholen(januar.plusDays(10), blueten(Sorte.WIESE, 20), d -> 0, NORDEN);
        assertEquals(0, k.glaeser());
        assertNull(k.sorte());
        Kasten leer = Kasten.neu(MAI).nachholen(MAI.plusDays(10), Umgebung.LEER, d -> 0, NORDEN);
        assertEquals(0, leer.glaeser());
        // Auf der Südhalbkugel ist im Januar Sommer
        Kasten sued = Kasten.neu(januar).nachholen(januar.plusDays(1), blueten(Sorte.WIESE, 12), d -> 0, d -> Season.of(d, true));
        assertEquals(1, sued.glaeser());
    }

    @Test
    void nachLangerPauseHoechstensZweiWochen() {
        List<LocalDate> gefragt = new ArrayList<>();
        Kasten k = Kasten.neu(MAI).nachholen(MAI.plusDays(100), blueten(Sorte.WIESE, 1), d -> {
            gefragt.add(d);
            return 0;
        }, NORDEN);
        assertEquals(Honig.NACHHOLEN_HOECHSTENS, gefragt.size());
        assertEquals(MAI.plusDays(100), k.tag());
        assertEquals(1, k.glaeser(), "14 Sommertage mit einer einzigen Blume");
    }

    @Test
    void kaputteWerteWerdenBegrenzt() {
        Kasten k = new Kasten(7, Double.NaN, Sorte.WALD, MAI);
        assertEquals(Honig.VOLL, k.glaeser());
        assertEquals(0.0, k.angefangen());
        assertEquals(0, new Kasten(-2, 3.5, null, MAI).glaeser());
        assertTrue(new Kasten(0, 3.5, null, MAI).angefangen() < 1.0);
    }

    @Test
    void wilmasBestellungGiltDieGanzeWoche() {
        LocalDate montag = LocalDate.of(2026, 6, 1);
        assertEquals(DayOfWeek.MONDAY, montag.getDayOfWeek());
        Honig.Bestellung b = Honig.bestellung(montag, NORDEN);
        for (int i = 1; i < 7; i++) assertEquals(b, Honig.bestellung(montag.plusDays(i), NORDEN));
        assertEquals("2026-W23", b.woche());
        Set<String> verschieden = new HashSet<>();
        Set<Sorte> sorten = EnumSet.noneOf(Sorte.class);
        int wieLetzteWoche = 0;
        Honig.Bestellung vorher = null;
        for (int w = 0; w < 52; w++) {
            LocalDate tag = montag.plusWeeks(w);
            Honig.Bestellung x = Honig.bestellung(tag, NORDEN);
            verschieden.add(x.sorte() + "/" + x.menge());
            if (vorher != null && x.sorte() != null && vorher.sorte() == x.sorte() && vorher.menge() == x.menge()) {
                wieLetzteWoche++;
            }
            vorher = x;
            assertEquals(Honig.woche(tag), x.woche());
            assertTrue(x.menge() >= 2 && x.menge() <= 4, x.toString());
            Season s = NORDEN.apply(tag);
            if (s == Season.WINTER) {
                assertNull(x.sorte(), "im Winter egal welche Sorte");
                assertTrue(x.passt(Sorte.KIRSCHBLUETE) && x.passt(Sorte.WALD));
            } else {
                assertTrue(Honig.bestellbar(s).contains(x.sorte()), tag + " " + x);
                sorten.add(x.sorte());
                assertFalse(s != Season.FRUEHLING && x.sorte() == Sorte.KIRSCHBLUETE, "Kirschblüten nur im Frühling");
            }
            assertFalse(x.passt(null));
            for (String zeile : x.aushang()) assertTrue(zeile.length() <= 15, "Schildzeile zu lang: " + zeile);
            assertEquals(4, x.aushang().size());
        }
        assertTrue(verschieden.size() >= 8, "zu wenig Abwechslung: " + verschieden);
        assertTrue(wieLetzteWoche <= 6, "zu oft dasselbe wie letzte Woche: " + wieLetzteWoche);
        assertEquals(EnumSet.allOf(Sorte.class), sorten, "übers Jahr wird jede Sorte gesucht");
    }

    @Test
    void bestellungTexteUndLohn() {
        Honig.Bestellung b = new Honig.Bestellung(Sorte.KIRSCHBLUETE, 3, "2026-W14");
        assertEquals("3 Gläser Kirschblütenhonig", b.text());
        assertEquals(List.of("Wilma sucht", "3 Gläser", "Kirschblüten-", "honig"), b.aushang());
        assertEquals(1440, b.lohn(320));
        assertEquals(490, new Honig.Bestellung(Sorte.WIESE, 2, "x").lohn(163), "auf zehn gerundet");
        Honig.Bestellung winter = new Honig.Bestellung(null, 2, "2027-W02");
        assertEquals("2 Gläser Honig, egal welche Sorte", winter.text());
        assertEquals(List.of("Wilma sucht", "2 Gläser Honig", "egal welche", "Sorte"), winter.aushang());
        assertEquals(List.of("Wilma sucht", "4 Gläser", "Rosenhonig", "bis Sonntag"),
                new Honig.Bestellung(Sorte.ROSE, 4, "x").aushang());
        assertTrue(b.passt(Sorte.KIRSCHBLUETE));
        assertFalse(b.passt(Sorte.WIESE));
    }

    @Test
    void wochenNachIso() {
        assertEquals("2026-W01", Honig.woche(LocalDate.of(2026, 1, 1)));
        assertEquals("2026-W53", Honig.woche(LocalDate.of(2027, 1, 1)), "gehört noch zur letzten Woche von 2026");
        assertEquals("2026-W50", Honig.woche(LocalDate.of(2026, 12, 9)));
    }

    @Test
    void sortenPassenZuItemsYml() {
        List<String> probleme = new ArrayList<>();
        Path res = Path.of("src", "main", "resources");
        ItemCatalog c = ItemCatalog.load(YamlConfiguration.loadConfiguration(res.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(res.resolve("kreaturen.yml").toFile()), probleme);
        assertEquals(List.of(), probleme);
        Set<Integer> preise = new HashSet<>();
        for (Sorte s : Sorte.values()) {
            ItemDef d = c.item(s.id()).orElseThrow(() -> new AssertionError(s.id() + " fehlt in items.yml"));
            assertEquals(ItemDef.Gruppe.ESSEN, d.gruppe(), s.id());
            assertEquals(s.anzeige(), d.name(), s.id());
            assertTrue(d.preis() >= 100 && d.preis() <= 400, s.id() + ": Preis " + d.preis());
            preise.add(d.preis());
            assertEquals(Optional.of(s), Sorte.von(s.id()));
            for (String zeile : s.schild()) assertTrue(zeile.length() <= 14, zeile);
        }
        assertTrue(c.item("kirschbluetenhonig").orElseThrow().preis() == preise.stream().mapToInt(Integer::intValue).max().orElseThrow(),
                "der seltene Frühlingshonig ist am meisten wert");
        assertEquals(Optional.empty(), Sorte.von("kunsthonig"));
        assertEquals(Optional.empty(), Sorte.von(null));
    }
}
