package dev.pfotenhain.moebel;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pfotenhain.wirtschaft.Laden;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** moebel.yml und die Modelldaten aus tools/pack/moebel.py passen zusammen, dazu Pakete und Geyser. */
class MoebelKatalogTest {

    static final Path RES = Path.of("src", "main", "resources");
    static final Path ASSETS = Path.of("..", "resourcepack", "assets", "pfotenhain");
    private static MoebelKatalog katalog;

    @BeforeAll
    static void laden() throws Exception {
        katalog = echterKatalog();
    }

    /** Der mitgelieferte Katalog (muss ohne Probleme laden). */
    static MoebelKatalog echterKatalog() throws Exception {
        List<String> probleme = new ArrayList<>();
        MoebelKatalog k;
        try (Reader r = Files.newBufferedReader(RES.resolve("moebel-modelle.json"))) {
            k = MoebelKatalog.laden(YamlConfiguration.loadConfiguration(RES.resolve("moebel.yml").toFile()), r, probleme);
        }
        assertEquals(List.of(), probleme);
        return k;
    }

    @Test
    void derKatalogIstVollstaendig() {
        assertEquals(85, katalog.groesse());
        List<Integer> nummern = katalog.alle().stream().map(Moebel::nr).toList();
        for (int i = 0; i < nummern.size(); i++) assertEquals(i + 1, nummern.get(i), "Nummern ohne Lücke, sortiert");
        assertEquals(15, katalog.sets().size());
        for (String set : katalog.sets().keySet()) {
            assertTrue(katalog.set(set).size() >= 3, set + ": ein Set hat mindestens drei Teile");
            assertFalse(katalog.sets().get(set).text().isBlank(), set);
        }
        Set<Moebel.Typ> typen = EnumSet.noneOf(Moebel.Typ.class);
        for (Moebel m : katalog.alle()) {
            typen.add(m.typ());
            assertTrue(katalog.sets().containsKey(m.set()), m.id());
            assertTrue(m.name().length() <= 20, m.id() + ": Name zu lang für Menüs");
            assertTrue(!m.text().isBlank() && m.text().length() <= 60, m.id() + ": Text leer oder zu lang für eine Zeile");
            assertTrue(m.preis() >= 300 && m.preis() <= 9_000, m.id() + ": Preis " + m.preis());
            assertEquals(m.preis() / 4, m.ankauf());
            assertTrue(m.typ() == Moebel.Typ.BODEN || m.sitze().isEmpty(), m.id() + ": Sitzen geht nur auf Bodenmöbeln");
        }
        assertEquals(EnumSet.allOf(Moebel.Typ.class), typen, "von jeder Art mindestens ein Möbel");
    }

    /** Jedes Lieblingsmöbel passt in die freie Ecke im Nachbarhäuschen, Kleines steht auf einem Sockel mit Ablage. */
    @Test
    void lieblingsmoebelDerNachbarnPassen() {
        List<String> probleme = new ArrayList<>();
        dev.pfotenhain.bewohner.BewohnerKatalog nachbarn = dev.pfotenhain.bewohner.BewohnerKatalog.laden(
                YamlConfiguration.loadConfiguration(RES.resolve("bewohner.yml").toFile()), probleme);
        assertEquals(List.of(), probleme);
        List<String> fehler = new ArrayList<>();
        for (dev.pfotenhain.bewohner.Bewohner b : nachbarn.alle()) {
            for (String f : katalog.alsLieblingsmoebel(b.moebel(), b.sockel())) fehler.add(b.id() + ": " + f);
        }
        assertEquals(List.of(), fehler, String.join("\n", fehler));
    }

    @Test
    void wasKeinLieblingsmoebelSeinKann() {
        assertEquals(List.of("gibtsnicht gibt es nicht in moebel.yml"), katalog.alsLieblingsmoebel("gibtsnicht", null));
        Moebel wand = katalog.alle().stream().filter(m -> m.typ() == Moebel.Typ.WAND).findFirst().orElseThrow();
        assertFalse(katalog.alsLieblingsmoebel(wand.id(), null).isEmpty(), "an der Wand geht nicht");
        Moebel breit = katalog.alle().stream()
                .filter(m -> m.zellen().stream().anyMatch(z -> z.pos().x() != 0 || z.pos().z() != 0)).findFirst().orElseThrow();
        assertFalse(katalog.alsLieblingsmoebel(breit.id(), null).isEmpty(), breit.id() + " ist zu breit");
        // Auf einem Sockel steht nur Kleines, und der Sockel braucht eine Ablage
        assertFalse(katalog.alsLieblingsmoebel("ohrensessel", "kirsch_tisch").isEmpty());
        assertFalse(katalog.alsLieblingsmoebel("teekanne", "gibtsnicht").isEmpty());
        Moebel ohneAblage = katalog.alle().stream()
                .filter(m -> m.typ() == Moebel.Typ.BODEN && m.zellen().size() == 1 && !m.istAblage(new Raster.Pos(0, 0, 0)))
                .findFirst().orElseThrow();
        assertFalse(katalog.alsLieblingsmoebel("teekanne", ohneAblage.id()).isEmpty(), ohneAblage.id() + " hat keine Ablage");
        assertEquals(List.of(), katalog.alsLieblingsmoebel("teekanne", "herd"));
        assertEquals(List.of(), katalog.alsLieblingsmoebel("teekanne", null), "Kleines darf auch auf dem Boden stehen");
    }

    /** Jedes Möbel ist auch ein Gegenstand: Seine ID darf es in items.yml noch nicht geben (z. B. „giesskanne“). */
    @Test
    void moebelIdsSindNochKeineGegenstaende() {
        List<String> probleme = new ArrayList<>();
        dev.pfotenhain.item.ItemCatalog items = dev.pfotenhain.item.ItemCatalog.load(
                YamlConfiguration.loadConfiguration(RES.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(RES.resolve("kreaturen.yml").toFile()), probleme);
        assertEquals(List.of(), probleme);
        for (Moebel m : katalog.alle()) {
            items.hinzufuegen(new dev.pfotenhain.item.ItemDef(m.id(), m.name(), m.genus(),
                    dev.pfotenhain.item.ItemDef.Gruppe.MOEBEL, m.ankauf(), 16, m.text()), probleme);
        }
        assertEquals(List.of(), probleme);
    }

    /**
     * Die Imkerei gibt es nur bei Wilma, Fernweh nur in Zaras Schatztruhen, die Wolkeninsel nur als Dank
     * von Greta, den Garten nur bei Juniper, die Pokale nur als Preis am Naturtag, alles andere in Momos
     * Möbelecke.
     */
    @Test
    void setsAusAnderenLaeden() {
        assertEquals("wilma", katalog.sets().get("imkerei").laden());
        assertEquals("schatz", katalog.sets().get("fernweh").laden());
        assertEquals("insel", katalog.sets().get("wolkeninsel").laden());
        assertEquals("juniper", katalog.sets().get("garten").laden());
        assertEquals("naturtag", katalog.sets().get("naturtag").laden());
        assertEquals(List.of("pokal_gold", "pokal_silber", "pokal_bronze"),
                katalog.set("naturtag").stream().map(Moebel::id).toList());
        assertEquals(List.of("haengematte", "bambussessel", "korallenlampe", "topfpalme", "wolkenteppich", "ballonmobile"),
                katalog.set(dev.pfotenhain.insel.WolkeninselService.SET).stream().map(Moebel::id).toList());
        assertEquals(List.of("kofferstapel", "fernrohr", "weltkarte", "seekiste", "kompassteppich", "lampion"),
                katalog.set("fernweh").stream().map(Moebel::id).toList());
        Laden ecke = MoebelService.moebelecke(katalog);
        Set<String> beiMomo = new HashSet<>();
        ecke.auswahl().forEach(a -> beiMomo.add(a.item()));
        for (Moebel m : katalog.alle()) {
            assertEquals(!Set.of("imkerei", "fernweh", "wolkeninsel", "garten", "naturtag").contains(m.set()),
                    beiMomo.contains(m.id()), m.id());
            // Pokale sind Preise: Momo baut sie nicht nach, alles andere schon, sobald man es kennt
            assertEquals(!m.set().equals("naturtag"), katalog.nachbestellbar(m), m.id());
        }
    }

    @Test
    void aktionenUndBuecher() {
        Map<Moebel.Aktion, Set<String>> nachAktion = new HashMap<>();
        for (Moebel m : katalog.alle()) nachAktion.computeIfAbsent(m.aktion(), a -> new HashSet<>()).add(m.id());
        assertEquals(Set.of("standuhr", "wanduhr"), nachAktion.get(Moebel.Aktion.UHR));
        assertEquals(Set.of("globus"), nachAktion.get(Moebel.Aktion.GLOBUS));
        assertEquals(Set.of("buecherregal", "buecherstapel"), nachAktion.get(Moebel.Aktion.BUCH));
        assertEquals(Set.of("bienenkasten"), nachAktion.get(Moebel.Aktion.BIENEN));
        assertEquals(Set.of("grammophon"), nachAktion.get(Moebel.Aktion.WALZER));
        assertEquals(Set.of("schlagzeug"), nachAktion.get(Moebel.Aktion.TROMMELN));
        assertEquals(Set.of("mikroskop"), nachAktion.get(Moebel.Aktion.MIKROSKOP));
        assertEquals(Set.of("werkbank"), nachAktion.get(Moebel.Aktion.WERKBANK));
        assertTrue(katalog.buecher().size() >= 10);
        for (String b : katalog.buecher()) assertTrue(b.length() <= 45, "Buchtitel zu lang: " + b);
        // „Unter dem Mikroskop: …“: klein anfangen, mit Punkt oder Fragezeichen enden, kurz bleiben
        assertTrue(katalog.mikroskop().size() >= 10);
        for (String f : katalog.mikroskop()) {
            assertTrue(f.length() <= 45 && Character.isLowerCase(f.charAt(0)) && f.matches(".*[.?!]$"), f);
        }
        assertEquals(katalog.buecher().size(), new HashSet<>(katalog.buecher()).size(), "Buchtitel doppelt");
    }

    @Test
    void lampenHabenLichtUndEinAusModell() throws Exception {
        int lampen = 0;
        for (Moebel m : katalog.alle()) {
            assertEquals("pfotenhain:moebel/" + m.id(), m.modell());
            assertTrue(Files.isRegularFile(ASSETS.resolve("items/moebel/" + m.id() + ".json")), m.id());
            if (!m.lampe()) {
                assertEquals(m.modell(), m.modellAus());
                for (Moebel.Zelle z : m.zellen()) assertEquals(z.traeger(), z.traegerAus(), m.id());
                continue;
            }
            lampen++;
            assertEquals(m.modell() + "_aus", m.modellAus());
            assertTrue(Files.isRegularFile(ASSETS.resolve("items/moebel/" + m.id() + "_aus.json")), m.id() + "_aus");
            Moebel.Zelle licht = m.lichtZelle().orElseThrow();
            assertFalse(licht.fest(), m.id() + ": Im Lichtblock darf keine Barriere stehen");
            assertEquals(m.licht(), licht.licht(), m.id());
            // Bedrock: nur der eingeschaltete Träger leuchtet, also muss die Lichtzelle umschalten
            for (int d = 0; d < 4; d++) {
                assertNotEquals(licht.traeger(d, true), licht.traeger(d, false), m.id() + " Drehung " + d);
            }
        }
        assertEquals(12, lampen);
    }

    @Test
    void bedrockKenntJedenTraegerblockGenauEinmal() throws Exception {
        JsonObject root = JsonParser.parseString(Files.readString(RES.resolve("geyser/pfotenhain_moebel.json"))).getAsJsonObject();
        // Träger sind seltene Notenblock-Zustände und (seit 1.1) Zustände des kalibrierten Sculk-Sensors,
        // die es im Spiel nie gibt: Stärke über 0, obwohl er ruht oder abklingt
        Set<String> gemappt = new HashSet<>();
        Set<String> namen = new HashSet<>();
        for (String name : root.getAsJsonObject("blocks").keySet()) {
            JsonObject block = root.getAsJsonObject("blocks").getAsJsonObject(name);
            assertTrue(Set.of(NOTENBLOCK, SENSOR).contains(name), name);
            assertTrue(block.get("only_override_states").getAsBoolean(), "nur die Möbel-Zustände, keine echten Blöcke");
            assertTrue(namen.add(block.get("name").getAsString()), "jeder Träger wird ein eigener Bedrock-Block");
            for (String zustand : block.getAsJsonObject("state_overrides").keySet()) {
                if (name.equals(SENSOR)) {
                    assertTrue(zustand.matches("facing=(north|east|south|west),power=([1-9]|1[0-5]),"
                            + "sculk_sensor_phase=(inactive|cooldown),waterlogged=(true|false)"), zustand);
                }
                gemappt.add(name + "[" + zustand + "]");
            }
        }
        assertTrue(root.getAsJsonObject("blocks").has(NOTENBLOCK), "die Möbel von 1.0 behalten ihre Notenblöcke");
        // Jeder Zustand gehört genau einer Zelle in einer Drehung (an oder aus)
        Map<String, String> wem = new HashMap<>();
        for (Moebel m : katalog.alle()) {
            for (Moebel.Zelle z : m.zellen()) {
                for (int d = 0; d < 4; d++) {
                    // Zellen einer Lampe, die beim Schalten gleich aussehen, teilen sich an und aus
                    boolean schaltet = !z.traeger(d, true).equals(z.traeger(d, false));
                    for (boolean an : new boolean[]{true, false}) {
                        String t = z.traeger(d, an);
                        assertTrue(gemappt.contains(t), m.id() + " " + z.pos() + ": " + t + " fehlt in Geyser");
                        String wer = m.id() + " " + z.pos() + " " + d + (schaltet && !an ? " aus" : "");
                        String vorher = wem.putIfAbsent(t, wer);
                        assertTrue(vorher == null || vorher.equals(wer), t + ": " + vorher + " und " + wer);
                    }
                }
            }
        }
        assertEquals(gemappt, wem.keySet(), "Geyser kennt keine Zustände, die kein Möbel benutzt");
    }

    private static final String NOTENBLOCK = "minecraft:note_block";
    private static final String SENSOR = "minecraft:calibrated_sculk_sensor";

    @Test
    void momosMoebeleckeBietetAllesAn() {
        Laden l = MoebelService.moebelecke(katalog);
        assertEquals(MoebelService.LADEN, l.id());
        assertEquals(List.of(), l.immer());
        // alles außer den Sets, die es nur anderswo gibt (Imkerei bei Wilma, Fernweh in Zaras Truhen,
        // Wolkeninsel als Dank von Greta, Garten bei Juniper, Pokale vom Naturtag)
        assertEquals(katalog.groesse() - katalog.set("imkerei").size() - katalog.set("fernweh").size()
                - katalog.set("wolkeninsel").size() - katalog.set("garten").size() - katalog.set("naturtag").size(),
                l.auswahl().size());
        for (Laden.Angebot a : l.auswahl()) {
            Moebel m = katalog.moebel(a.item()).orElseThrow();
            assertEquals(m.preis(), a.preis());
            assertEquals(1, a.menge());
        }
        List<Laden.Angebot> heute = l.heute(LocalDate.of(2026, 12, 8));
        assertEquals(MoebelService.ANGEBOT_PRO_TAG, heute.size());
        assertEquals(heute, l.heute(LocalDate.of(2026, 12, 8)), "für alle gleich");
        assertFalse(heute.equals(l.heute(LocalDate.of(2026, 12, 9))), "jeden Tag anders");
    }

    @Test
    void hinweiseFuerJedeArt() {
        for (Moebel.Typ t : Moebel.Typ.values()) {
            Moebel m = katalog.alle().stream().filter(x -> x.typ() == t).findFirst().orElseThrow();
            assertFalse(MoebelService.typHinweis(m).isBlank());
        }
        Moebel stuhl = katalog.moebel("kirsch_stuhl").orElseThrow();
        assertEquals("den Kirschholzstuhl", stuhl.genus().den() + " " + stuhl.name());
        assertEquals("einen Kirschholzstuhl", stuhl.mitArtikelAkk());
        assertEquals("die Teekanne", katalog.moebel("teekanne").orElseThrow().mitArtikel());
    }

    // ---- Kaputte Dateien ----------------------------------------------------------------------------

    private static final String ZELLE = "{\"pos\":[0,0,0],\"fest\":true,\"box\":[0,0,0,16,16,16],"
            + "\"traeger\":[\"a\",\"b\",\"c\",\"d\"],\"traeger_aus\":[\"a\",\"b\",\"c\",\"d\"]}";

    private static String modell(String typ, String zellen) {
        return "{\"typ\":\"" + typ + "\",\"modell\":\"pfotenhain:moebel/x\",\"sitze\":[],\"ablage\":[],\"licht\":0,"
                + "\"zellen\":[" + zellen + "]}";
    }

    @Test
    void kaputteEintraegeWerdenGemeldet() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                sets:
                  a: {name: A, text: "Ein Set"}
                moebel:
                  gut: {nr: 1, name: Gut, set: a, preis: 100, text: "ok"}
                  doppelt: {nr: 1, name: Doppelt, set: a, preis: 100}
                  ohne_modell: {nr: 2, name: Ohne, set: a, preis: 100}
                  falsches_set: {nr: 3, name: Falsch, set: b, preis: 100}
                  komische_aktion: {nr: 4, name: Komisch, set: a, preis: 100, aktion: tanzen}
                  zu_weit: {nr: 5, name: Weit, set: a, preis: 100}
                """);
        String json = "{\"moebel\":{"
                + "\"gut\":" + modell("boden", ZELLE) + ","
                + "\"doppelt\":" + modell("boden", ZELLE) + ","
                + "\"falsches_set\":" + modell("boden", ZELLE) + ","
                + "\"komische_aktion\":" + modell("boden", ZELLE) + ","
                + "\"zu_weit\":" + modell("boden", ZELLE + "," + ZELLE.replace("[0,0,0],", "[3,0,0],")) + ","
                + "\"verwaist\":" + modell("boden", ZELLE) + "}}";
        List<String> probleme = new ArrayList<>();
        MoebelKatalog k = MoebelKatalog.laden(y, new StringReader(json), probleme);
        assertTrue(probleme.stream().anyMatch(p -> p.startsWith("doppelt:") && p.contains("doppelt")), probleme.toString());
        assertTrue(probleme.stream().anyMatch(p -> p.startsWith("ohne_modell:")), probleme.toString());
        assertTrue(probleme.stream().anyMatch(p -> p.startsWith("falsches_set:")), probleme.toString());
        assertTrue(probleme.stream().anyMatch(p -> p.startsWith("komische_aktion:")), probleme.toString());
        assertTrue(probleme.stream().anyMatch(p -> p.startsWith("zu_weit:") && p.contains("zu weit")), probleme.toString());
        assertTrue(probleme.stream().anyMatch(p -> p.startsWith("verwaist:")), probleme.toString());
        assertTrue(k.moebel("gut").isPresent());
        assertTrue(k.moebel("zu_weit").isEmpty());

        List<String> kaputt = new ArrayList<>();
        assertEquals(0, MoebelKatalog.laden(y, new StringReader("{kein json"), kaputt).groesse());
        assertEquals(1, kaputt.size());
        List<String> leer = new ArrayList<>();
        assertEquals(0, MoebelKatalog.laden(y, new StringReader("{\"format\": 1}"), leer).groesse());
        assertEquals(1, leer.size(), leer.toString());
    }

    @Test
    void dieRegelnFuerModelle() {
        Moebel.Box voll = new Moebel.Box(0, 0, 0, 16, 16, 16);
        List<String> t = List.of("a", "b", "c", "d");
        Moebel.Zelle anker = new Moebel.Zelle(new Raster.Pos(0, 0, 0), true, voll, 0, t, t);
        Moebel.Zelle oben = new Moebel.Zelle(new Raster.Pos(0, 1, 0), false, voll, 0, t, t);
        Moebel.Zelle neben = new Moebel.Zelle(new Raster.Pos(1, 0, 0), false, voll, 0, t, t);
        assertNull(MoebelKatalog.pruefen(moebel(Moebel.Typ.BODEN, List.of(anker, oben), List.of(), 0)));
        assertNotNull(MoebelKatalog.pruefen(moebel(Moebel.Typ.BODEN, List.of(oben), List.of(), 0)), "ohne Anker");
        assertNotNull(MoebelKatalog.pruefen(moebel(Moebel.Typ.BODEN, List.of(anker, anker), List.of(), 0)), "doppelt");
        assertNotNull(MoebelKatalog.pruefen(moebel(Moebel.Typ.KLEIN, List.of(anker, neben), List.of(), 0)), "klein = eine Zelle");
        assertNotNull(MoebelKatalog.pruefen(moebel(Moebel.Typ.WAND, List.of(anker), List.of(), 0)), "Barriere an der Wand");
        assertNotNull(MoebelKatalog.pruefen(moebel(Moebel.Typ.TEPPICH, List.of(anker), List.of(), 0)), "fester Teppich");
        // Ablage: muss zum Möbel gehören, und darüber muss Platz sein
        assertNull(MoebelKatalog.pruefen(moebel(Moebel.Typ.BODEN, List.of(anker), List.of(new Raster.Pos(0, 0, 0)), 0)));
        assertNotNull(MoebelKatalog.pruefen(moebel(Moebel.Typ.BODEN, List.of(anker, oben), List.of(new Raster.Pos(0, 0, 0)), 0)));
        assertNotNull(MoebelKatalog.pruefen(moebel(Moebel.Typ.BODEN, List.of(anker), List.of(new Raster.Pos(1, 0, 0)), 0)));
        // Lampe: Licht und Lichtzelle gehören zusammen
        Moebel.Zelle hell = new Moebel.Zelle(new Raster.Pos(0, 1, 0), false, voll, 14, t, t);
        assertNull(MoebelKatalog.pruefen(moebel(Moebel.Typ.BODEN, List.of(anker, hell), List.of(), 14)));
        assertNotNull(MoebelKatalog.pruefen(moebel(Moebel.Typ.BODEN, List.of(anker, oben), List.of(), 14)));
        assertNotNull(MoebelKatalog.pruefen(moebel(Moebel.Typ.BODEN, List.of(anker, hell), List.of(), 0)));
    }

    static Moebel moebel(Moebel.Typ typ, List<Moebel.Zelle> zellen, List<Raster.Pos> ablage, int licht) {
        return new Moebel("test", 1, "Test", dev.pfotenhain.item.Genus.M, "a", 100, "", Moebel.Aktion.KEINE, typ, zellen,
                List.of(), ablage, licht, "pfotenhain:moebel/test", "pfotenhain:moebel/test");
    }
}
