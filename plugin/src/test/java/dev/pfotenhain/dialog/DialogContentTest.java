package dev.pfotenhain.dialog;

import dev.pfotenhain.bewohner.Bewohner;
import dev.pfotenhain.bewohner.BewohnerKatalog;
import dev.pfotenhain.bewohner.Wunsch;
import dev.pfotenhain.dialog.hud.HudLayout;
import dev.pfotenhain.dialog.hud.TextLayout;
import dev.pfotenhain.haus.Hausstufe;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.klang.SoundCatalog;
import dev.pfotenhain.natur.Fang;
import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.Season;
import dev.pfotenhain.zeit.WeatherForecast;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Prüft die mitgelieferten Figuren und Dialoge: Verweise, Platzhalter, Zeichen, Klänge, Längen. */
class DialogContentTest {

    static final Path RES = Path.of("src", "main", "resources");
    static final Path PACK = Path.of("..", "resourcepack", "assets");
    private static final Pattern TOKEN = Pattern.compile("\\{([a-z_]+)}");
    /** Breiteste erlaubte Antwort in Pixeln, damit das Auswahlschild nicht die ganze Box verdeckt. */
    private static final int MAX_CHOICE_WIDTH = 150;
    /** Eine Dialogseite darf höchstens so viele Bildschirme (je 3 Zeilen) füllen. */
    private static final int MAX_SCREENS = 3;
    private static final Set<String> VOICES = Set.of("piepsig", "hell", "mittel", "tief", "rau");
    /** Unterbefehle der Dialog-Aktionen museum: und stadt: (siehe PfotenhainPlugin#extraAction). */
    private static final Set<String> MUSEUM = Set.of("spenden", "bestimmen", "stand", "sammlung");
    private static final Set<String> STADT = Set.of("pruefen", "angebot", "gruenden", "heim", "lindengasse", "reise", "nachbarn",
            "bericht", "tipp", "mappe", "charta", "projekte");
    /** Unterbefehle der Dialog-Aktion bewohner: (siehe BewohnerService#aktion). */
    private static final Set<String> BEWOHNER = Set.of("plaudern", "geschenk", "wunsch", "wunsch-abgeben", "dankeschoen",
            "spruch eins", "spruch zwei", "spruch drei", "bleiben", "umziehen", "nachdenken");
    /** Unterbefehle von haus: und bank: (siehe HausService#aktion und BankService#aktion). */
    private static final Set<String> HAUS = Set.of("angebot", "ausbauen", "stand");
    private static final Set<String> BANK = Set.of("konto", "stand");
    private static final Set<String> POST = Set.of("schreiben", "abholen", "papier");
    /** Unterbefehle von moebel: (siehe PfotenhainPlugin#extraAction). */
    private static final Set<String> MOEBEL = Set.of("katalog");
    private static final Set<String> IMKEREI = Set.of("bestellung", "liefern");
    private static final Set<String> SCHATZ = Set.of("angebot", "kaufen", "geschichte");
    private static final Set<String> ATELIER = Set.of("portraet");
    private static final Set<String> CAFE = Set.of("fragen", "karte", "ueblich", "empfehlung");
    private static final Set<String> INSEL = Set.of("start", "aufgabe", "heim");
    private static final Set<String> WETTBEWERB = Set.of("samen", "wiegen", "stand");
    /** Unterbefehle von naturtag: (siehe NaturtagService#aktion). */
    private static final Set<String> NATURTAG = Set.of("stand", "regeln");
    private static final Set<String> MUSTER = Set.of("neu", "meine", "buch");
    /** Unterbefehle von rathaus: (siehe RathausService#aktion). */
    private static final Set<String> RATHAUS = Set.of("pruefen", "menue", "mappe", "nachbarn");
    /** Gespräche, die jeder Charakter braucht, weil das Plugin sie startet oder dorthin weiterleitet. */
    private static final List<String> BEWOHNER_PFLICHT = List.of("kennenlernen", "gruss", "fragen", "fragen.noch",
            "tschuess", "schlaf", "klingel.nacht", "freunde", "wunsch", "wunsch.ja", "wunsch.vielleicht", "wunsch.offen",
            "wunsch.keiner", "wunsch.erledigt", "wunsch.fertig", "geschenk.keins", "geschenk.behalten", "geschenk.schon",
            "geschenk.toll", "geschenk.gut", "geschenk.naja", "geschenk.baeh", "geburtstag", "gruss.geburtstag",
            "gruss.fest.laternenfest", "gruss.fest.geschenketag", "gruss.fest.neujahr", "erinnerung.geschenk",
            "erinnerung.wunsch", "spruch.frage", "spruch.neu", "spruch.behalten", "umzug.frage", "umzug.bleiben",
            "umzug.gehen", "umzug.spaeter", "umzug.packen", "besuch.ja", "besuch.nein", "besuch.spaeter",
            "besuch.urteil.toll", "besuch.urteil.gut", "besuch.urteil.wenig", "plaudern.geburtstag", "plaudern.tratsch");
    /** Startet das Plugin direkt, ohne dass ein anderer Dialog dorthin führt. */
    private static final List<String> BEWOHNER_CODE = List.of("kennenlernen", "freunde", "schlaf", "schlaf.2",
            "schlaf.3", "klingel.nacht", "wunsch", "wunsch.offen", "wunsch.keiner", "wunsch.erledigt", "wunsch.fertig",
            "geschenk.keins", "geschenk.behalten", "geschenk.schon", "geschenk.toll", "geschenk.gut", "geschenk.naja",
            "geschenk.baeh", "geburtstag", "erinnerung.geschenk", "erinnerung.wunsch", "spruch.frage", "spruch.neu", "umzug.frage",
            "umzug.bleiben", "umzug.gehen", "umzug.spaeter", "umzug.packen", "besuch.ja", "besuch.nein", "besuch.spaeter",
            "besuch.urteil.toll", "besuch.urteil.gut", "besuch.urteil.wenig", "plaudern.geburtstag", "plaudern.tratsch");
    private static final Pattern LITERAL = Pattern.compile("\"([a-z_]+(?:\\.[a-z_0-9]+)+)\"");

    private static HudLayout layout;
    private static SoundCatalog sounds;
    private static Map<String, Dialog> dialogs;
    private static YamlConfiguration npcs;
    private static Map<String, String> vars;
    private static Map<String, String> varsBedrock;
    private static Set<String> shops;
    private static ItemCatalog catalog;
    private static BewohnerKatalog bewohner;
    /** Dialoge, die das Plugin selbst startet oder per Weiterleitung ansteuert (z. B. "tamsin.stand"). */
    private static Set<String> codeDialogs;

    @BeforeAll
    static void load() throws Exception {
        try (InputStream in = DialogContentTest.class.getResourceAsStream("/hud-layout.json")) {
            layout = HudLayout.load(in);
        }
        try (InputStream in = DialogContentTest.class.getResourceAsStream("/klang-manifest.json")) {
            sounds = SoundCatalog.load(in);
        }
        List<String> problems = new ArrayList<>();
        dialogs = DialogLoader.loadDirectory(RES.resolve("dialoge"), problems);
        assertEquals(List.of(), problems, "Ladeprobleme");
        npcs = YamlConfiguration.loadConfiguration(RES.resolve("npcs.yml").toFile());
        // Ein langer Wochentag, ein langer Spielername: schlimmster Fall für Breiten
        ZonedDateTime t = ZonedDateTime.of(2026, 12, 10, 21, 30, 0, 0, ZoneId.of("Europe/Berlin"));
        Moment m = new Moment(t, t.toLocalDate(), Season.WINTER, WeatherForecast.Weather.KLAR, false);
        String forecast = DialogEngine.forecastSentence(m, 14);
        vars = new HashMap<>(DialogEngine.variables("WWWWWWWWWWWWWWWW", "Pfotenhain", null, m, forecast, false));
        vars.putAll(Platzhalter.BEISPIELE);
        varsBedrock = new HashMap<>(DialogEngine.variables("Lena", "Pfotenhain", null, m, forecast, true));
        varsBedrock.putAll(Platzhalter.BEISPIELE);
        ConfigurationSection laeden = YamlConfiguration.loadConfiguration(RES.resolve("laden.yml").toFile())
                .getConfigurationSection("laeden");
        shops = new java.util.HashSet<>(laeden == null ? Set.of() : laeden.getKeys(false));
        // Momos Möbelecke legt das Plugin selbst an (aus moebel.yml)
        shops.add(dev.pfotenhain.moebel.MoebelService.LADEN);
        catalog = ItemCatalog.load(YamlConfiguration.loadConfiguration(RES.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(RES.resolve("kreaturen.yml").toFile()), new ArrayList<>());
        codeDialogs = codeDialogs();
        List<String> probleme = new ArrayList<>();
        bewohner = BewohnerKatalog.laden(YamlConfiguration.loadConfiguration(RES.resolve("bewohner.yml").toFile()), probleme);
        assertEquals(List.of(), probleme, "bewohner.yml");
        // Der breiteste Wunsch, den ein Nachbar äußern kann
        List<String> wuensche = new ArrayList<>(Wunsch.ALLTAG.stream().map(Wunsch::text).toList());
        for (Kreatur.Art art : List.of(Kreatur.Art.FISCH, Kreatur.Art.INSEKT)) {
            catalog.kreaturen(art).forEach(k -> wuensche.add(k.mitArtikelAkk()));
        }
        String breitester = wuensche.stream().max(java.util.Comparator.comparingInt(layout::width)).orElseThrow();
        vars.put("wunsch", breitester);
        varsBedrock.put("wunsch", breitester);
        // Die breiteste Erinnerung: jeder Gegenstand, jedes Möbel und alle festen Texte (mit Artikel, Akkusativ)
        List<String> erinnerungen = new ArrayList<>(dev.pfotenhain.bewohner.Erinnerungen.bekannteTexte());
        catalog.items().values().forEach(d -> erinnerungen.add(d.genus().den() + " " + d.name()));
        YamlConfiguration moebel = YamlConfiguration.loadConfiguration(RES.resolve("moebel.yml").toFile());
        ConfigurationSection ms = moebel.getConfigurationSection("moebel");
        if (ms != null) {
            for (String id : ms.getKeys(false)) {
                erinnerungen.add(dev.pfotenhain.item.Genus.of(ms.getString(id + ".genus")).den() + " " + ms.getString(id + ".name", id));
            }
        }
        String erinnerung = erinnerungen.stream().max(java.util.Comparator.comparingInt(layout::width)).orElseThrow();
        vars.put("erinnerung", erinnerung);
        varsBedrock.put("erinnerung", erinnerung);
    }

    /** String-Literale im Plugin-Code, die mit einer Figur beginnen ("kiko.verkauft") = Dialog-IDs. */
    private static Set<String> codeDialogs() throws Exception {
        Set<String> out = new HashSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src", "main", "java"))) {
            for (Path f : files.filter(x -> x.toString().endsWith(".java")).toList()) {
                Matcher m = LITERAL.matcher(Files.readString(f));
                while (m.find()) {
                    String id = m.group(1);
                    if (npcs.contains(id.substring(0, id.indexOf('.')))) out.add(id);
                }
            }
        }
        return out;
    }

    @Test
    void dialogsStartedByCodeExist() {
        assertTrue(codeDialogs.size() >= 10, "zu wenige gefunden: " + codeDialogs);
        List<String> missing = codeDialogs.stream().filter(id -> !dialogs.containsKey(id)).sorted().toList();
        assertEquals(List.of(), missing, "Im Code verwendet, aber in keiner Dialogdatei");
    }

    @Test
    void thereIsContent() {
        assertTrue(dialogs.size() > 100, "nur " + dialogs.size() + " Dialoge");
        assertTrue(npcs.getKeys(false).size() >= 13);
    }

    @Test
    void referencesSpeakersAndActions() {
        List<String> errors = new ArrayList<>();
        for (Dialog d : dialogs.values()) {
            if (d.id().startsWith(Bewohner.PRAEFIX)) {
                // Nachbarn sprechen ohne festen Sprecher: Das Plugin gibt die Figur beim Start mit
                String charakter = d.id().substring(Bewohner.PRAEFIX.length()).split("\\.")[0];
                if (!bewohner.charaktere().containsKey(charakter)) errors.add(d.id() + ": unbekannter Charakter");
                if (!d.speaker().isBlank() && !npcs.contains(d.speaker())) errors.add(d.id() + ": unbekannter Sprecher");
            } else if (d.speaker().isBlank() || !npcs.contains(d.speaker())) {
                errors.add(d.id() + ": unbekannter Sprecher '" + d.speaker() + "'");
            }
            checkTarget(d.id(), d.next(), errors);
            d.actions().forEach(a -> checkAction(d.id(), a, errors));
            for (Dialog.Page p : d.pages()) {
                p.actions().forEach(a -> checkAction(d.id(), a, errors));
                if (p.choices().size() > layout.choiceMax()) errors.add(d.id() + ": zu viele Antworten");
                for (Dialog.Choice c : p.choices()) {
                    checkTarget(d.id(), c.next(), errors);
                    c.actions().forEach(a -> checkAction(d.id(), a, errors));
                }
            }
        }
        assertEquals(List.of(), errors, String.join("\n", errors));
    }

    @Test
    void textsUseKnownTokensAndPrintableCharacters() {
        List<String> errors = new ArrayList<>();
        for (Dialog d : dialogs.values()) {
            for (Dialog.Page p : d.pages()) {
                checkText(d.id(), p.text(), errors);
                String shown = TextTokens.apply(p.text(), vars, layout.icons(), false);
                int lines = TextLayout.wrap(layout, shown, layout.textWidth()).size();
                if (lines > MAX_SCREENS * layout.lines()) {
                    errors.add(d.id() + ": Seite zu lang (" + lines + " Zeilen): " + p.text());
                }
                for (Dialog.Choice c : p.choices()) {
                    checkText(d.id(), c.text(), errors);
                    int w = layout.width(TextTokens.apply(c.text(), Map.of(), layout.icons(), false));
                    if (w > MAX_CHOICE_WIDTH) errors.add(d.id() + ": Antwort zu breit (" + w + " px): " + c.text());
                }
            }
        }
        assertEquals(List.of(), errors, String.join("\n", errors));
    }

    /** Fang-Meldungen, Kram aus dem Wasser und Tamsins Fossil-Beschreibungen müssen in die Box passen. */
    @Test
    void catchAndFindTextsFit() {
        List<String> errors = new ArrayList<>();
        List<Kreatur> alle = new ArrayList<>(catalog.kreaturen(Kreatur.Art.FISCH));
        alle.addAll(catalog.kreaturen(Kreatur.Art.INSEKT));
        for (Kreatur k : alle) {
            List<Dialog.Page> pages = new ArrayList<>(Fang.seiten(k, 999, true, false));
            pages.addAll(Fang.seiten(k, 999, false, true));
            for (Dialog.Page p : pages) {
                checkPage("fang." + k.id(), p.text(), errors);
                p.actions().forEach(a -> checkAction("fang." + k.id(), a, errors));
            }
        }
        for (ItemDef d : catalog.items().values()) {
            if (d.gruppe() == ItemDef.Gruppe.KRAM) checkPage("kram." + d.id(), "Oh … " + d.mitArtikel() + ". " + d.text(), errors);
            if (d.gruppe() == ItemDef.Gruppe.FOSSIL) checkPage("fossil." + d.id(), d.text(), errors);
        }
        assertEquals(List.of(), errors, String.join("\n", errors));
    }

    /** Brunos Angebot nennt jede Stufe beim Namen: Alle Namen und Beschreibungen müssen in die Box passen. */
    @Test
    void everyHouseStageFitsBrunosOffer() {
        List<String> errors = new ArrayList<>();
        Map<String, String> vorher = new HashMap<>(vars);
        try {
            for (Hausstufe h : Hausstufe.values()) {
                vars.put("ausbau_name", h.anzeigename());
                vars.put("ausbau_neu", h.neu());
                vars.put("haus_name", h.anzeigename());
                for (String id : dialogs.keySet().stream().filter(k -> k.startsWith("bruno.haus.")).sorted().toList()) {
                    for (Dialog.Page p : dialogs.get(id).pages()) checkPage(id + " (" + h + ")", p.text(), errors);
                }
            }
        } finally {
            vars.clear();
            vars.putAll(vorher);
        }
        assertEquals(List.of(), errors, String.join("\n", errors));
    }

    private static void checkPage(String from, String text, List<String> errors) {
        checkText(from, text, errors);
        int lines = TextLayout.wrap(layout, TextTokens.apply(text, vars, layout.icons(), false), layout.textWidth()).size();
        if (lines > MAX_SCREENS * layout.lines()) errors.add(from + ": zu lang (" + lines + " Zeilen): " + text);
    }

    @Test
    void everyFigureIsComplete() throws Exception {
        List<String> errors = new ArrayList<>();
        for (String id : npcs.getKeys(false)) {
            ConfigurationSection s = npcs.getConfigurationSection(id);
            String base = s.getString("dialog", id + ".gruss");
            if (dialogs.keySet().stream().noneMatch(k -> k.equals(base) || k.startsWith(base + "."))) {
                errors.add(id + ": keine Begrüßung " + base);
            }
            String first = s.getString("erstes-treffen", "");
            if (!first.isBlank() && !dialogs.containsKey(first)) errors.add(id + ": erstes-treffen fehlt " + first);
            if (!VOICES.contains(s.getString("stimme", "mittel"))) errors.add(id + ": unbekannte Stimme");
            String color = s.getString("farbe", "");
            if (!color.matches("#[0-9a-fA-F]{6}")) errors.add(id + ": Farbe " + color);
            double tempo = s.getDouble("tempo", 1.0);
            if (tempo < 0.3 || tempo > 2.0) errors.add(id + ": Tempo " + tempo);
            String skin = s.getString("skin", "");
            if (!skin.isBlank()) {
                String[] k = skin.split(":", 2);
                Path png = PACK.resolve(k[0]).resolve("textures").resolve(k[1] + ".png");
                if (!Files.isRegularFile(png)) errors.add(id + ": Skin fehlt " + png);
            }
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(RES.resolve("config.yml").toFile());
        String welcome = config.getString("willkommen.dialog", "");
        if (!dialogs.containsKey(welcome)) errors.add("config.yml: Willkommensdialog fehlt " + welcome);
        if (!npcs.contains(config.getString("willkommen.npc", ""))) errors.add("config.yml: Willkommens-NPC fehlt");
        assertEquals(List.of(), errors, String.join("\n", errors));
    }

    @Test
    void noOrphanDialogs() {
        Set<String> reachable = new HashSet<>();
        for (Dialog d : dialogs.values()) {
            addTargets(d.next(), reachable);
            for (Dialog.Page p : d.pages()) {
                for (Dialog.Choice c : p.choices()) addTargets(c.next(), reachable);
            }
        }
        List<String> starts = new ArrayList<>();
        for (String id : npcs.getKeys(false)) {
            starts.add(npcs.getString(id + ".dialog", id + ".gruss"));
            reachable.add(npcs.getString(id + ".erstes-treffen", ""));
        }
        reachable.add(YamlConfiguration.loadConfiguration(RES.resolve("config.yml").toFile()).getString("willkommen.dialog"));
        reachable.addAll(codeDialogs);
        for (String c : bewohner.charaktere().keySet()) {
            starts.add(Bewohner.PRAEFIX + c + ".gruss");
            BEWOHNER_CODE.forEach(rest -> reachable.add(Bewohner.PRAEFIX + c + "." + rest));
        }
        List<String> orphans = dialogs.keySet().stream()
                .filter(id -> !reachable.contains(id))
                .filter(id -> starts.stream().noneMatch(b -> id.equals(b) || id.startsWith(b + ".")))
                .toList();
        assertEquals(List.of(), orphans, "Dialoge, zu denen nichts führt");
    }

    /** Jeder Charakter aus bewohner.yml hat alle Gespräche, die das Plugin von ihm erwartet. */
    @Test
    void everyCharacterHasAllConversations() {
        List<String> errors = new ArrayList<>();
        assertTrue(bewohner.charaktere().size() >= 8, "zu wenige Charaktere");
        for (String c : bewohner.charaktere().keySet()) {
            for (String rest : BEWOHNER_PFLICHT) {
                if (!dialogs.containsKey(Bewohner.PRAEFIX + c + "." + rest)) errors.add(c + ": " + rest + " fehlt");
            }
            if (!hatAktion(Bewohner.PRAEFIX + c + ".wunsch.fertig", "bewohner:wunsch-abgeben")) {
                errors.add(c + ": wunsch.fertig nimmt den Wunsch nicht an");
            }
            if (!hatAktion(Bewohner.PRAEFIX + c + ".freunde", "bewohner:dankeschoen")) {
                errors.add(c + ": freunde schenkt nichts");
            }
            for (String aktion : List.of("bewohner:plaudern", "bewohner:geschenk", "bewohner:wunsch")) {
                if (!hatAktion(Bewohner.PRAEFIX + c + ".fragen", aktion) || !hatAktion(Bewohner.PRAEFIX + c + ".fragen.noch", aktion)) {
                    errors.add(c + ": fragen bietet " + aktion + " nicht an");
                }
            }
            for (String aktion : List.of("bewohner:spruch eins", "bewohner:spruch zwei", "bewohner:spruch drei")) {
                if (!hatAktion(Bewohner.PRAEFIX + c + ".spruch.frage", aktion)) errors.add(c + ": spruch.frage bietet " + aktion + " nicht an");
            }
            for (String aktion : List.of("bewohner:bleiben", "bewohner:umziehen", "bewohner:nachdenken")) {
                if (!hatAktion(Bewohner.PRAEFIX + c + ".umzug.frage", aktion)) errors.add(c + ": umzug.frage bietet " + aktion + " nicht an");
            }
        }
        for (var b : bewohner.alle()) {
            if (!dialogs.containsKey(b.npc().firstMeet())) errors.add(b.id() + ": kein Kennenlernen");
        }
        assertEquals(List.of(), errors, String.join("\n", errors));
    }

    private static boolean hatAktion(String id, String aktion) {
        Dialog d = dialogs.get(id);
        if (d == null) return false;
        if (d.actions().contains(aktion)) return true;
        for (Dialog.Page p : d.pages()) {
            if (p.actions().contains(aktion)) return true;
            for (Dialog.Choice c : p.choices()) {
                if (c.actions().contains(aktion)) return true;
            }
        }
        return false;
    }

    private static void addTargets(String target, Set<String> into) {
        if (target != null) into.addAll(List.of(target.split("\\|")));
    }

    private static void checkTarget(String from, String target, List<String> errors) {
        if (target == null) return;
        for (String t : target.split("\\|")) {
            if (!dialogs.containsKey(t)) errors.add(from + ": Ziel fehlt '" + t + "'");
        }
    }

    private static void checkAction(String from, String action, List<String> errors) {
        int colon = action.indexOf(':');
        String type = colon < 0 ? action : action.substring(0, colon);
        String arg = colon < 0 ? "" : action.substring(colon + 1).trim();
        boolean ok = switch (type) {
            case "jingle" -> sounds.has("jingle." + arg);
            case "klang", "sound" -> sounds.has(arg);
            case "musik" -> {
                String[] a = arg.split("\\s+");
                yield (a[0].equals("auto") || sounds.has("musik." + a[0])
                        || !dev.pfotenhain.musik.MusicDirector.reihe(a[0], sounds.musicIds()).isEmpty())
                        && (a.length == 1 || (a.length == 2 && a[1].equals("dauerhaft")));
            }
            case "flag" -> !arg.isBlank() && !arg.equals("-");
            case "nachricht", "befehl" -> !arg.isBlank();
            case "ende" -> true;
            case "laden" -> {
                String[] a = arg.split("\\s+");
                yield (a.length == 1 && a[0].equals("verkaufen")) || (a.length == 2 && a[0].equals("kaufen") && shops.contains(a[1]));
            }
            case "museum" -> MUSEUM.contains(arg);
            case "stadt" -> STADT.contains(arg);
            case "bewohner" -> BEWOHNER.contains(arg);
            case "haus" -> HAUS.contains(arg);
            case "bank" -> BANK.contains(arg);
            case "post" -> POST.contains(arg);
            case "moebel" -> MOEBEL.contains(arg);
            case "imkerei" -> IMKEREI.contains(arg);
            case "schatz" -> SCHATZ.contains(arg);
            case "atelier" -> ATELIER.contains(arg);
            case "cafe" -> CAFE.contains(arg);
            case "insel" -> INSEL.contains(arg);
            case "wettbewerb" -> WETTBEWERB.contains(arg);
            case "naturtag" -> NATURTAG.contains(arg);
            case "club" -> {
                String[] a = arg.split("\\s+");
                yield a.length == 2 && a[0].equals("wunsch") && (a[1].equals("zufall")
                        || dev.pfotenhain.musik.MusicDirector.reihe("club", sounds.musicIds()).contains(a[1]));
            }
            case "muster" -> MUSTER.contains(arg);
            case "rathaus" -> RATHAUS.contains(arg);
            case "item" -> {
                String[] a = arg.split("\\s+");
                yield catalog.item(a[0]).isPresent() && (a.length == 1 || (a.length == 2 && a[1].matches("[1-9][0-9]?")));
            }
            case "eicheln" -> arg.matches("[1-9][0-9]{0,8}");
            default -> false;
        };
        if (!ok) errors.add(from + ": ungültige Aktion '" + action + "'");
    }

    private static void checkText(String from, String text, List<String> errors) {
        Matcher m = TOKEN.matcher(text);
        while (m.find()) {
            String t = m.group(1);
            if (!vars.containsKey(t) && !layout.icons().containsKey(t)) errors.add(from + ": unbekannter Platzhalter {" + t + "}");
        }
        String java = TextTokens.apply(text, vars, layout.icons(), false);
        java.codePoints().filter(cp -> cp != ' ' && cp != '\n' && !layout.supports(cp)).distinct()
                .forEach(cp -> errors.add(from + ": Zeichen fehlt in der Schrift: '" + Character.toString(cp) + "'"));
        String bedrock = TextTokens.apply(text, varsBedrock, layout.icons(), true);
        if (bedrock.codePoints().anyMatch(cp -> cp >= 0xE000 && cp <= 0xF8FF)) {
            errors.add(from + ": Bedrock-Text enthält Java-Icons");
        }
        if (bedrock.isBlank()) errors.add(from + ": Bedrock-Text ist leer");
    }
}
