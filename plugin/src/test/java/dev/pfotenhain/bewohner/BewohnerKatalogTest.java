package dev.pfotenhain.bewohner;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Prüft bewohner.yml: Charaktere, Nachbarn, Skins, Hobby-Blöcke und Dankeschöns. */
class BewohnerKatalogTest {

    static final Path RES = Path.of("src", "main", "resources");
    static final Path SKINS = Path.of("..", "resourcepack", "assets", "pfotenhain", "textures", "entity", "npc");
    private static final Pattern BLOCK = Pattern.compile("(?:minecraft:)?([a-z_]+)(?:\\[[a-z_]+=[a-z0-9_]+(?:,[a-z_]+=[a-z0-9_]+)*])?");
    private static final Pattern PLATZHALTER = Pattern.compile("\\{([a-z_]+)}");

    private static BewohnerKatalog katalog;

    @BeforeAll
    static void laden() {
        List<String> probleme = new ArrayList<>();
        katalog = BewohnerKatalog.laden(YamlConfiguration.loadConfiguration(RES.resolve("bewohner.yml").toFile()), probleme);
        assertEquals(List.of(), probleme, "bewohner.yml");
    }

    @Test
    void twentyFourNeighboursThreeForEachOfEightCharacters() {
        assertEquals(24, katalog.alle().size());
        assertEquals(Set.of("gemuetlich", "sportlich", "grummelig", "schick", "froehlich", "fuersorglich",
                "vertraeumt", "neugierig"), katalog.charaktere().keySet());
        Map<String, Long> proCharakter = katalog.alle().stream()
                .collect(Collectors.groupingBy(b -> b.charakter().id(), Collectors.counting()));
        assertEquals(8, proCharakter.size());
        proCharakter.forEach((c, n) -> assertEquals(3L, n, c));
    }

    /** Wörter zum Beibringen: genug Auswahl, alle gültig, und die eigenen Wörter wären auch erlaubt. */
    @Test
    void wordsToTeachAreValid() {
        assertTrue(katalog.sprueche().size() >= 20, "zu wenig Auswahl: " + katalog.sprueche().size());
        for (String w : katalog.sprueche()) assertTrue(BewohnerKatalog.gueltigerSpruch(w), w);
        for (Bewohner b : katalog.alle()) {
            assertTrue(BewohnerKatalog.gueltigerSpruch(b.spruch()), b.id() + ": " + b.spruch());
            assertFalse(katalog.sprueche().contains(b.spruch()), b.id() + ": „" + b.spruch() + "“ gehört schon jemandem");
        }
        assertTrue(BewohnerKatalog.gueltigerSpruch("voilà"));
        assertTrue(BewohnerKatalog.gueltigerSpruch("na sowas"));
        assertTrue(BewohnerKatalog.gueltigerSpruch("hui-hui"));
        assertFalse(BewohnerKatalog.gueltigerSpruch("x"));
        assertFalse(BewohnerKatalog.gueltigerSpruch("juhu!"));
        assertFalse(BewohnerKatalog.gueltigerSpruch("1a"));
        assertFalse(BewohnerKatalog.gueltigerSpruch(" juhu"));
        assertFalse(BewohnerKatalog.gueltigerSpruch("dreizehnlange"));
        assertFalse(BewohnerKatalog.gueltigerSpruch(null));
    }

    /** Jeder Nachbar bringt ein eigenes Lieblingsmöbel mit (ob es passt, prüft MoebelKatalogTest). */
    @Test
    void everyNeighbourHasItsOwnFavouriteFurniture() {
        Set<String> schon = new HashSet<>();
        for (Bewohner b : katalog.alle()) {
            assertTrue(b.moebel() != null, b.id() + " hat kein Lieblingsmöbel");
            assertTrue(schon.add(b.moebel()), b.id() + ": " + b.moebel() + " ist schon das Lieblingsmöbel von jemandem");
        }
    }

    /** Was nicht in die Ecke passt, steht im Log, und der Nachbar zieht ohne Lieblingsmöbel ein. */
    @Test
    void unsuitableFavouriteFurnitureIsDropped() {
        Bewohner broesel = katalog.bewohner("broesel").orElseThrow();
        List<String> probleme = new ArrayList<>();
        BewohnerKatalog k = katalog.lieblingsmoebelPruefen(
                (id, sockel) -> id.equals(broesel.moebel()) ? List.of(id + " ist zu groß") : List.of(), probleme);
        assertEquals(List.of("broesel.moebel: " + broesel.moebel() + " ist zu groß"), probleme);
        Bewohner ohne = k.bewohner("broesel").orElseThrow();
        assertEquals(null, ohne.moebel());
        assertEquals(null, ohne.sockel());
        assertEquals(broesel.ohneLieblingsmoebel(), ohne);
        assertEquals(broesel.name(), ohne.name());
        assertEquals(broesel.geburtstag(), ohne.geburtstag());
        // Alle anderen bleiben, wie sie sind, in derselben Reihenfolge
        assertEquals(katalog.ids(), k.ids());
        for (Bewohner b : katalog.alle()) {
            if (!b.id().equals("broesel")) assertEquals(b, k.bewohner(b.id()).orElseThrow());
        }
        assertEquals(katalog.sprueche(), k.sprueche());
        assertEquals(katalog.charaktere(), k.charaktere());
        // Passt alles, ändert sich nichts
        List<String> keine = new ArrayList<>();
        assertEquals(katalog.ids(), katalog.lieblingsmoebelPruefen((id, sockel) -> List.of(), keine).ids());
        assertEquals(List.of(), keine);
    }

    /** Jede Tierart nur einmal, auch im Vergleich mit den festen Figuren, damit man alle auseinanderhält. */
    @Test
    void namesIdsAndSpeciesAreUnique() {
        YamlConfiguration npcs = YamlConfiguration.loadConfiguration(RES.resolve("npcs.yml").toFile());
        Set<String> namen = new HashSet<>();
        Set<String> arten = new HashSet<>();
        for (String id : npcs.getKeys(false)) {
            namen.add(npcs.getString(id + ".name"));
            arten.add(npcs.getString(id + ".art"));
        }
        for (Bewohner b : katalog.alle()) {
            assertFalse(npcs.contains(b.id()), b.id() + " heißt wie eine feste Figur");
            assertTrue(namen.add(b.name()), b.name() + " gibt es schon");
            assertTrue(arten.add(b.art()), b.art() + " gibt es schon");
            assertFalse(b.spruch().isBlank(), b.id() + " hat kein Lieblingswort");
            assertTrue(b.tempo() >= 0.5 && b.tempo() <= 1.5, b.id() + ": Tempo");
            assertTrue(b.tonhoehe() >= 0.5 && b.tonhoehe() <= 2.0, b.id() + ": Tonhöhe");
        }
    }

    @Test
    void everyNeighbourHasASkinInTheRightFormat() throws Exception {
        List<String> fehler = new ArrayList<>();
        for (Bewohner b : katalog.alle()) {
            Path png = SKINS.resolve(b.id() + ".png");
            if (!Files.isRegularFile(png)) {
                fehler.add("Skin fehlt: " + png);
                continue;
            }
            BufferedImage img = ImageIO.read(png.toFile());
            if (img.getWidth() != 64 || img.getHeight() != 64) fehler.add(b.id() + ": Skin ist nicht 64×64");
            // Bei schmalen Armen (3 Pixel) bleiben die letzten Spalten des rechten Arms (x 54–55) durchsichtig
            boolean breit = (img.getRGB(55, 25) >>> 24) != 0;
            if (b.schmal() == breit) fehler.add(b.id() + ": schmal=" + b.schmal() + " passt nicht zum Skin");
            if (!b.npc().skin().equals("pfotenhain:entity/npc/" + b.id())) fehler.add(b.id() + ": Skin-Pfad");
            if (!b.npc().id().equals(Bewohner.PRAEFIX + b.id())) fehler.add(b.id() + ": NPC-ID");
        }
        assertEquals(List.of(), fehler, String.join("\n", fehler));
    }

    @Test
    void hobbyBlocksThankYouGiftsAndThoughtsAreValid() {
        List<String> fehler = new ArrayList<>();
        for (Charakter c : katalog.charaktere().values()) {
            Matcher m = BLOCK.matcher(c.hobby());
            if (!m.matches() || Material.matchMaterial(m.group(1)) == null) fehler.add(c.id() + ".hobby: " + c.hobby());
            if (c.dankeschoen().size() < 3) fehler.add(c.id() + ": zu wenige Dankeschöns");
            for (String d : c.dankeschoen()) {
                String[] t = d.trim().split("\\s+");
                if (Material.matchMaterial(t[0]) == null) fehler.add(c.id() + ".dankeschoen: " + d);
            }
            if (c.gedanken().size() < 3) fehler.add(c.id() + ": zu wenige Gedanken");
            for (String g : c.gedanken()) {
                Matcher p = PLATZHALTER.matcher(g);
                while (p.find()) {
                    if (!p.group(1).equals("spruch")) fehler.add(c.id() + ".gedanken: nur {spruch} erlaubt: " + g);
                }
                if (g.length() > 40) fehler.add(c.id() + ".gedanken: zu lang für das Namensschild: " + g);
            }
            if (c.orte().isEmpty()) fehler.add(c.id() + ": keine Orte");
            if (c.wuensche().isEmpty()) fehler.add(c.id() + ": keine Wünsche");
            if (c.mag().isEmpty()) fehler.add(c.id() + ": mag nichts");
            if (c.mag().stream().anyMatch(c.magNicht()::contains)) fehler.add(c.id() + ": mag und mag nicht zugleich");
        }
        assertEquals(List.of(), fehler, String.join("\n", fehler));
    }

    @Test
    void awakeHoursCanWrapAroundMidnight() {
        Charakter grummelig = katalog.charaktere().get("grummelig"); // wach [8, 2]
        assertTrue(grummelig.wach(8));
        assertTrue(grummelig.wach(23));
        assertTrue(grummelig.wach(1));
        assertFalse(grummelig.wach(2));
        assertFalse(grummelig.wach(7));
        Charakter sportlich = katalog.charaktere().get("sportlich"); // wach [6, 22]
        assertTrue(sportlich.wach(6));
        assertTrue(sportlich.wach(21));
        assertFalse(sportlich.wach(22));
        assertFalse(sportlich.wach(3));
    }

    @Test
    void lookupsAndTexts() {
        Bewohner b = katalog.bewohner("broesel").orElseThrow();
        assertEquals(b, katalog.zuNpc("bewohner.broesel").orElseThrow());
        assertTrue(katalog.zuNpc("broesel").isEmpty());
        assertTrue(katalog.zuNpc("bewohner.gibtsnicht").isEmpty());
        assertEquals("Brösel (Bär, gemütlich)", BewohnerKatalog.kurz(b));
        assertEquals("bewohner.gemuetlich.gruss", b.npc().dialog());
        assertEquals("bewohner.gemuetlich.kennenlernen", b.npc().firstMeet());
        assertEquals("bewohner.gemuetlich.wunsch.fertig", b.dialog("wunsch.fertig"));
        assertEquals(katalog.alle().size(), katalog.ids().size());
    }

    @Test
    void everyNeighbourHasItsOwnBirthday() {
        Set<MonthDay> tage = new HashSet<>();
        for (Bewohner b : katalog.alle()) {
            assertTrue(b.geburtstag() != null, b.id() + " hat keinen Geburtstag");
            assertTrue(tage.add(b.geburtstag()), b.id() + ": Geburtstag schon vergeben");
        }
        Bewohner broesel = katalog.bewohner("broesel").orElseThrow();
        assertEquals(MonthDay.of(10, 3), broesel.geburtstag());
        assertTrue(broesel.hatGeburtstag(LocalDate.of(2027, 10, 3)));
        assertFalse(broesel.hatGeburtstag(LocalDate.of(2027, 10, 4)));
    }

    @Test
    void namesAreListedLikeInASentence() {
        assertEquals("", BewohnerKatalog.aufzaehlung(List.of()));
        assertEquals("Brösel", BewohnerKatalog.aufzaehlung(List.of("Brösel")));
        assertEquals("Brösel und Flitz", BewohnerKatalog.aufzaehlung(List.of("Brösel", "Flitz")));
        assertEquals("Brösel, Flitz und Viola", BewohnerKatalog.aufzaehlung(List.of("Brösel", "Flitz", "Viola")));
    }

    @Test
    void brokenEntriesAreReported() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                charaktere:
                  x:
                    wach: [25, 3]
                    orte: {mond: 2, platz: 1}
                    mag: [kekse]
                    wuensche: {fisch: 1}
                    dankeschoen: ["CAKE", "COOKIE viele"]
                bewohner:
                  Gross:
                    charakter: x
                    stimme: brummig
                    dach: gold
                    teppich: lila
                    farbe: rot
                    geburtstag: "13-40"
                    moebel: "Großer Tisch"
                  y:
                    charakter: unbekannt
                  z:
                    charakter: x
                    sockel: kirsch_tisch
                sprueche: ["hui", "hui", "viel zu langes Wort", "x"]
                """);
        List<String> probleme = new ArrayList<>();
        BewohnerKatalog k = BewohnerKatalog.laden(y, probleme);
        for (String erwartet : List.of("charaktere.x.wach", "charaktere.x.orte.mond", "charaktere.x.mag",
                "charaktere.x.dankeschoen", "bewohner.Gross:", "bewohner.Gross.stimme", "bewohner.Gross.dach",
                "bewohner.Gross.teppich", "bewohner.Gross.farbe", "bewohner.Gross.geburtstag", "bewohner.Gross.moebel",
                "bewohner.y.charakter", "bewohner.z.sockel", "sprueche: \"hui\" steht doppelt", "sprueche: \"viel zu langes Wort\"",
                "sprueche: \"x\"")) {
            assertTrue(probleme.stream().anyMatch(p -> p.startsWith(erwartet)), erwartet + " fehlt in " + probleme);
        }
        assertTrue(k.bewohner("y").isEmpty(), "ohne Charakter kein Einzug");
        assertEquals(null, k.bewohner("z").orElseThrow().sockel(), "ohne Lieblingsmöbel kein Sockel");
        assertEquals(List.of("hui"), k.sprueche());
        assertEquals(Map.of("platz", 1), k.charaktere().get("x").orte());
    }
}
