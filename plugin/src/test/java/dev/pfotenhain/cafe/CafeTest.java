package dev.pfotenhain.cafe;

import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.post.BriefVorlagen;
import dev.pfotenhain.zeit.Season;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Elios Karte (cafe.yml): passt zu den Getränken in items.yml, jede Jahreszeit hat etwas, Regeln stimmen. */
class CafeTest {

    static final Path RES = Path.of("src", "main", "resources");
    private static ItemCatalog catalog;
    private static Karte karte;

    @BeforeAll
    static void laden() {
        List<String> probleme = new ArrayList<>();
        catalog = ItemCatalog.load(YamlConfiguration.loadConfiguration(RES.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(RES.resolve("kreaturen.yml").toFile()), probleme);
        assertEquals(List.of(), probleme);
        karte = Karte.laden(YamlConfiguration.loadConfiguration(RES.resolve("cafe.yml").toFile()),
                id -> catalog.item(id).map(d -> d.gruppe() == ItemDef.Gruppe.GETRAENK).orElse(false), probleme);
        assertEquals(List.of(), probleme, "cafe.yml");
    }

    @Test
    void jedesGetraenkStehtAufDerKarte() {
        Set<String> getraenke = catalog.gruppe(ItemDef.Gruppe.GETRAENK).stream().map(ItemDef::id).collect(Collectors.toSet());
        Set<String> aufDerKarte = karte.alle().stream().map(Karte.Getraenk::id).collect(Collectors.toSet());
        assertEquals(getraenke, aufDerKarte);
        for (ItemDef d : catalog.gruppe(ItemDef.Gruppe.GETRAENK)) {
            assertTrue(d.text().length() > 20, d.id() + ": Beschreibung fehlt");
            // Getränke gibt es nur bei Elio; Kiko kauft sie nicht an
            assertEquals(0, d.preis(), d.id());
        }
    }

    @Test
    void jedeJahreszeitHatEtwasUndAllesPasstInEineReihe() {
        long immer = karte.alle().stream().filter(Karte.Getraenk::immer).count();
        assertTrue(immer >= 3, "zu wenig für das ganze Jahr: " + immer);
        for (Season s : Season.values()) {
            List<Karte.Getraenk> heute = karte.heute(s);
            assertTrue(heute.stream().anyMatch(g -> !g.immer()), "nichts Besonderes im " + s);
            assertTrue(heute.size() <= 7, s + ": " + heute.size() + " Getränke passen nicht in eine Reihe");
            // erst die Getränke für das ganze Jahr, dann die der Jahreszeit
            assertTrue(heute.getFirst().immer());
            assertFalse(heute.getLast().immer());
        }
    }

    @Test
    void jedeWirkungKommtVor() {
        Set<Wirkung> genutzt = EnumSet.noneOf(Wirkung.class);
        karte.alle().forEach(g -> genutzt.add(g.wirkung()));
        assertEquals(EnumSet.allOf(Wirkung.class), genutzt);
        for (Wirkung w : Wirkung.values()) {
            assertEquals(Optional.of(w), Wirkung.von(w.id()));
            assertTrue(w.text().endsWith("."), w + ": Satzende");
        }
        assertEquals(Optional.of(Wirkung.SPUERNASE), Wirkung.von(" Spürnase "));
        assertEquals(Optional.empty(), Wirkung.von("fliegen"));
        // Der Text verspricht, was der Code tut
        assertTrue(Wirkung.ZIMT.text().contains(Math.round(Wirkung.ZIMT_AUFSCHLAG * 100) + " %"), Wirkung.ZIMT.text());
        assertTrue(Wirkung.GEDULD_ZEIT > 0 && Wirkung.GEDULD_ZEIT < 1);
        assertTrue(Wirkung.LOCKEN_CHANCE > 0.55 && Wirkung.LOCKEN_CHANCE <= 1);
    }

    @Test
    void stempelkarte() {
        assertEquals(10, karte.stempelkarte());
        assertFalse(Karte.frei(0, 10));
        assertTrue(Karte.frei(9, 10), "der zehnte Becher");
        assertFalse(Karte.frei(10, 10));
        assertTrue(Karte.frei(19, 10), "der zwanzigste Becher");
        assertFalse(Karte.frei(5, 0), "ohne Stempelkarte nie");
        assertEquals(9, Karte.bisFrei(0, 10));
        assertEquals(0, Karte.bisFrei(9, 10));
        assertEquals(9, Karte.bisFrei(10, 10));
        assertEquals("10", dev.pfotenhain.dialog.Platzhalter.BEISPIELE.get("stempelkarte"));
    }

    @Test
    void dasUeblicheIstDasHaeufigsteAbDerSchwelle() {
        Map<String, Integer> b = new LinkedHashMap<>();
        b.put("espresso", 2);
        b.put("honigmilch", 1);
        assertEquals(Optional.empty(), Karte.ueblich(b, "espresso", 3), "noch kein Stammgast");
        b.put("espresso", 3);
        assertEquals(Optional.of("espresso"), Karte.ueblich(b, "honigmilch", 3));
        b.put("honigmilch", 3);
        assertEquals(Optional.of("honigmilch"), Karte.ueblich(b, "honigmilch", 3), "Gleichstand: das zuletzt bestellte");
        assertEquals(Optional.of("espresso"), Karte.ueblich(b, "kakao", 3), "Gleichstand sonst: das erste");
        b.put("kakao", 7);
        assertEquals(Optional.of("kakao"), Karte.ueblich(b, "espresso", 3));
    }

    @Test
    void laufendeWirkungUebersteht() {
        Karte.Getraenk g = karte.getraenk("lindenbluetentee").orElseThrow();
        CafeService.Aktiv a = new CafeService.Aktiv(g, 1_765_300_000_000L, g.millis());
        assertEquals(Optional.of(a), CafeService.Aktiv.ausNotiz(a.alsNotiz(), karte));
        assertEquals(Optional.empty(), CafeService.Aktiv.ausNotiz("gibtsnicht|1|2", karte));
        assertEquals(Optional.empty(), CafeService.Aktiv.ausNotiz("espresso|bald|2", karte));
        assertEquals(Optional.empty(), CafeService.Aktiv.ausNotiz(null, karte));
    }

    @Test
    void restzeit() {
        assertEquals("noch 30 Min.", CafeService.restText(30 * 60_000L));
        assertEquals("noch 2 Min.", CafeService.restText(61_000L));
        assertEquals("noch 1 Min.", CafeService.restText(60_000L));
        assertEquals("noch 59 Sek.", CafeService.restText(58_200L));
    }

    @Test
    void tooltipNenntWirkungUndDauer() {
        Karte.Getraenk g = karte.getraenk("geduldstee").orElseThrow();
        List<String> t = CafeService.tooltip(g);
        assertTrue(t.getFirst().startsWith("Wirkung: "), t.toString());
        assertEquals("Hält " + g.minuten() + " Minuten.", t.getLast());
    }

    @Test
    void empfehlungenInDerReihenfolgeDerJahreszeiten() {
        assertEquals(Season.values().length, CafeService.EMPFEHLUNGEN.size());
        for (Season s : Season.values()) {
            assertTrue(CafeService.EMPFEHLUNGEN.get(s.ordinal()).endsWith("." + s.name().toLowerCase(java.util.Locale.ROOT)));
        }
    }

    @Test
    void elioSchreibtStammgaesten() {
        List<String> probleme = new ArrayList<>();
        BriefVorlagen v = BriefVorlagen.laden(YamlConfiguration.loadConfiguration(RES.resolve("briefe.yml").toFile()), probleme);
        assertEquals(List.of(), probleme);
        BriefVorlagen.Vorlage brief = v.figur(CafeService.FIGUR, CafeService.BRIEF_ANLASS, new SplittableRandom(3)).orElseThrow();
        assertTrue(String.join(" ", brief.seiten()).contains("{getraenk}"), "Der Brief nennt das Getränk");
    }

    @Test
    void dieTafelZeigtDasGetraenkDerJahreszeit() {
        for (Season s : Season.values()) {
            List<String> t = CafeService.tafel(karte, s, id -> catalog.item(id).orElseThrow().name()).orElseThrow();
            assertEquals(4, t.size(), t.toString());
            for (String z : t) assertTrue(z.length() <= dev.pfotenhain.gasse.Gassenplan.SCHILD_ZEILE, s + ": " + z);
            Karte.Getraenk g = karte.heute(s).stream().filter(x -> !x.immer()).findFirst().orElseThrow();
            String name = catalog.item(g.id()).orElseThrow().name();
            String auf = String.join("", t.subList(1, 3)).replace("-", "");
            assertTrue(auf.startsWith(name.replace("-", "")), s + ": " + t);
            assertTrue(t.contains(dev.pfotenhain.wirtschaft.Eicheln.text(g.preis())), s + ": " + t);
        }
        assertEquals(Optional.empty(), CafeService.tafel(Karte.leer(), Season.SOMMER, id -> id));
    }

    @Test
    void langeNamenWerdenAufDerTafelGetrennt() {
        assertEquals(List.of("Kakao mit Sahne"), CafeService.schildZeilen("Kakao mit Sahne"));
        assertEquals(List.of("Kirschblüten-", "limo"), CafeService.schildZeilen("Kirschblütenlimo"));
        assertEquals(List.of("Holunderblüten-", "Schorle"), CafeService.schildZeilen("Holunderblüten-Schorle"));
        assertEquals(List.of("Heiße", "Zimtschokolade"), CafeService.schildZeilen("Heiße Zimtschokolade"));
        for (String z : CafeService.schildZeilen("Donaudampfschifffahrtsgesellschaft")) {
            assertTrue(z.length() <= dev.pfotenhain.gasse.Gassenplan.SCHILD_ZEILE, z);
        }
    }

    @Test
    void keinLadenVerkauftGetraenke() {
        var laeden = YamlConfiguration.loadConfiguration(RES.resolve("laden.yml").toFile());
        String text = laeden.saveToString();
        for (Karte.Getraenk g : karte.alle()) {
            assertFalse(text.matches("(?s).*\\b" + g.id() + "\\s*:.*"), g.id() + " gibt es nur bei Elio");
        }
    }
}
