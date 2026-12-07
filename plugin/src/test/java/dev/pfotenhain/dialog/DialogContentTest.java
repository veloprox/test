package dev.pfotenhain.dialog;

import dev.pfotenhain.dialog.hud.HudLayout;
import dev.pfotenhain.dialog.hud.TextLayout;
import dev.pfotenhain.klang.SoundCatalog;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

    private static HudLayout layout;
    private static SoundCatalog sounds;
    private static Map<String, Dialog> dialogs;
    private static YamlConfiguration npcs;
    private static Map<String, String> vars;
    private static Map<String, String> varsBedrock;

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
        vars = DialogEngine.variables("WWWWWWWWWWWWWWWW", "Pfotenhain", null, m, forecast, false);
        varsBedrock = DialogEngine.variables("Lena", "Pfotenhain", null, m, forecast, true);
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
            if (d.speaker().isBlank() || !npcs.contains(d.speaker())) {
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
        List<String> orphans = dialogs.keySet().stream()
                .filter(id -> !reachable.contains(id))
                .filter(id -> starts.stream().noneMatch(b -> id.equals(b) || id.startsWith(b + ".")))
                .toList();
        assertEquals(List.of(), orphans, "Dialoge, zu denen nichts führt");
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
                yield (a[0].equals("auto") || sounds.has("musik." + a[0]))
                        && (a.length == 1 || (a.length == 2 && a[1].equals("dauerhaft")));
            }
            case "flag" -> !arg.isBlank() && !arg.equals("-");
            case "nachricht", "befehl" -> !arg.isBlank();
            case "ende" -> true;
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
