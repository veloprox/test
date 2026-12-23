package dev.pfotenhain.dialog;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.PfotenhainConfig;
import dev.pfotenhain.dialog.hud.FrameComposer;
import dev.pfotenhain.dialog.hud.HudLayout;
import dev.pfotenhain.dialog.hud.TextLayout;
import dev.pfotenhain.klang.Klang;
import dev.pfotenhain.klang.SoundCatalog;
import dev.pfotenhain.npc.NpcDefinition;
import dev.pfotenhain.npc.NpcRegistry;
import dev.pfotenhain.npc.NpcService;
import dev.pfotenhain.plattform.Platform;
import dev.pfotenhain.spieler.PlayerPrefs;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.TimeService;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import dev.pfotenhain.zeit.DayPhase;
import dev.pfotenhain.zeit.WeatherForecast;

import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * Führt Gespräche: Schreibmaschinen-Text mit Brabbelstimme in der Dialogbox (Java) oder als
 * Formular (Bedrock), Auswahl mit W/S oder Mausrad, Bestätigen mit Leertaste/Klick.
 */
public final class DialogEngine implements Runnable {

    private static final String[] WOCHENTAGE = {"montag", "dienstag", "mittwoch", "donnerstag", "freitag", "samstag",
            "sonntag"};
    /** Wer in einem Tick weiter kommt als so viele Blöcke, ist nicht gelaufen, sondern gereist. */
    private static final double SPRUNG = 8;

    private final Plugin plugin;
    private final HudLayout layout;
    private final FrameComposer composer;
    private final SoundCatalog sounds;
    private final Platform platform;
    private final NpcRegistry npcs;
    private final NpcService npcService;
    private final PlayerPrefs prefs;
    private final TimeService time;
    private final PfotenhainConfig config;
    private final Logger log;
    private final NamespacedKey freezeKey;
    private final Map<UUID, DialogSession> sessions = new HashMap<>();
    /** Zuletzt gewählte Begrüßung je Spieler und NPC, damit sich nichts direkt wiederholt. */
    private final Map<String, String> lastGreeting = new HashMap<>();
    private Map<String, Dialog> dialogs = Map.of();
    private BiConsumer<Player, String> actionHandler = (p, a) -> {
    };
    private Function<Player, Map<String, String>> variableProvider = p -> Map.of();
    /** Besondere Anlässe eines Spielers ("fest.neujahr", "geburtstag") für die Begrüßung. */
    private Function<Player, List<String>> anlaesse = p -> List.of();
    private Function<Player, Optional<String>> ort = p -> Optional.empty();

    public DialogEngine(Plugin plugin, HudLayout layout, SoundCatalog sounds, Platform platform, NpcRegistry npcs,
                        NpcService npcService, PlayerPrefs prefs, TimeService time, PfotenhainConfig config) {
        this.plugin = plugin;
        this.layout = layout;
        this.composer = new FrameComposer(layout);
        this.sounds = sounds;
        this.platform = platform;
        this.npcs = npcs;
        this.npcService = npcService;
        this.prefs = prefs;
        this.time = time;
        this.config = config;
        this.log = plugin.getLogger();
        this.freezeKey = new NamespacedKey(plugin, "dialog_festhalten");
    }

    public void setDialogs(Map<String, Dialog> dialogs) {
        this.dialogs = Map.copyOf(dialogs);
    }

    public Map<String, Dialog> dialogs() {
        return dialogs;
    }

    /** Zusätzliche Platzhalter aus den Spielsystemen, z. B. {eicheln} oder {meine_stadt}. */
    public void setVariableProvider(Function<Player, Map<String, String>> provider) {
        this.variableProvider = provider;
    }

    /**
     * Springt nach den gerade laufenden Aktionen zu einem anderen Dialog. Für Aktionen, die je nach
     * Spielstand unterschiedlich weitergehen (z. B. "Du hast nichts zum Spenden dabei").
     */
    public void redirect(Player p, String dialogId) {
        DialogSession s = sessions.get(p.getUniqueId());
        if (s != null) s.redirect = dialogId;
    }

    /** Setzt einen Platzhalter nur für das laufende Gespräch. */
    public void setVar(Player p, String key, String value) {
        DialogSession s = sessions.get(p.getUniqueId());
        if (s != null) s.extraVars.put(key, value);
    }

    /**
     * Besondere Anlässe für die Begrüßung, z. B. "fest.neujahr" oder "geburtstag": Gibt es dazu eine
     * Variante ({@code <dialog>.fest.neujahr}), kommt sie mit Gewicht 50 dazu.
     */
    public void setAnlassProvider(Function<Player, List<String>> provider) {
        this.anlaesse = provider;
    }

    /**
     * Besondere Orte für die Begrüßung, z. B. "insel" auf der Wolkeninsel: Gibt es dazu Varianten
     * ({@code <dialog>.insel}, {@code <dialog>.insel.<tageszeit>}), kommen nur sie in Frage.
     */
    public void setOrtProvider(Function<Player, Optional<String>> provider) {
        this.ort = provider == null ? p -> Optional.empty() : provider;
    }

    /** Zusätzliche Aktionen (Musik, Befehle …), die nicht in der Engine selbst stecken. */
    public void setActionHandler(BiConsumer<Player, String> handler) {
        this.actionHandler = handler;
    }

    public boolean inDialog(Player p) {
        return sessions.containsKey(p.getUniqueId());
    }

    public Optional<DialogSession> session(Player p) {
        return Optional.ofNullable(sessions.get(p.getUniqueId()));
    }

    // ---- Start ----------------------------------------------------------------------------------

    /**
     * Passender Gesprächsanfang für einen NPC.
     * <ol>
     *   <li>döst die Figur gerade (Elio beim Mittagsschlaf): {@code <dialog>.schlaf}, falls vorhanden</li>
     *   <li>an besonderen Orten (Wolkeninsel): {@code <dialog>.<ort>} ×1 und {@code <dialog>.<ort>.<tageszeit>} ×2</li>
     *   <li>erstes Treffen ({@code erstes-treffen} in npcs.yml)</li>
     *   <li>feste Termine: {@code <dialog>.<wochentag>.<tageszeit>}, dann {@code <dialog>.<wochentag>}
     *       (nicht an Festen und am Geburtstag, wenn es dafür eine Variante gibt)</li>
     *   <li>sonst zufällig, gewichtet: Wetter ({@code .regen}/{@code .schnee}) und {@code .kirschbluete} ×3,
     *       Tageszeit ({@code .morgen}…{@code .nacht}) ×2, Jahreszeit ({@code .winter}…) ×1, Grundtext ×1,
     *       laufende Feste ({@code .fest.<fest>}) und der Geburtstag des Spielers ({@code .geburtstag}) ×50.
     *       Jede Variante darf Nummern haben ({@code mira.gruss.tag.2}); dieselbe kommt nie zweimal direkt
     *       hintereinander.</li>
     * </ol>
     */
    public Optional<String> greeting(Player p, NpcDefinition npc) {
        if (npcService.doest(npc.id())) {
            Optional<String> schlaf = pickGreeting(Map.of(npc.dialog() + ".schlaf", 1), dialogs.keySet()::contains, null,
                    ThreadLocalRandom.current());
            if (schlaf.isPresent()) return schlaf;
        }
        Moment m = time.moment(p);
        String base = npc.dialog();
        String memory = p.getUniqueId() + "|" + npc.id();
        Optional<String> hier = ort.apply(p);
        if (hier.isPresent()) {
            Map<String, Integer> g = new LinkedHashMap<>();
            g.put(base + "." + hier.get(), 1);
            g.put(base + "." + hier.get() + "." + m.phase().id(), 2);
            Optional<String> pick = pickGreeting(g, dialogs.keySet()::contains, lastGreeting.get(memory), ThreadLocalRandom.current());
            if (pick.isPresent()) {
                lastGreeting.put(memory, pick.get());
                return pick;
            }
        }
        if (!npc.firstMeet().isBlank() && !prefs.flag(p, "getroffen." + npc.id()) && dialogs.containsKey(npc.firstMeet())) {
            return Optional.of(npc.firstMeet());
        }
        List<String> besonders = anlaesse.apply(p).stream().map(a -> base + "." + a)
                .filter(id -> dialogs.containsKey(id) || dialogs.containsKey(id + ".2")).toList();
        String day = WOCHENTAGE[m.dayOfWeek().getValue() - 1];
        if (besonders.isEmpty()) {
            for (String id : List.of(base + "." + day + "." + m.phase().id(), base + "." + day)) {
                if (dialogs.containsKey(id)) return Optional.of(id);
            }
        }
        Map<String, Integer> groups = new LinkedHashMap<>();
        groups.put(base, 1);
        groups.put(base + "." + m.phase().id(), 2);
        groups.put(base + "." + m.season().name().toLowerCase(Locale.ROOT), 1);
        if (m.weather() != WeatherForecast.Weather.KLAR) {
            groups.put(base + "." + m.weather().name().toLowerCase(Locale.ROOT), 3);
        }
        if (m.cherryBlossom()) groups.put(base + ".kirschbluete", 3);
        besonders.forEach(id -> groups.put(id, 50));
        Optional<String> pick = pickGreeting(groups, dialogs.keySet()::contains, lastGreeting.get(memory),
                ThreadLocalRandom.current());
        pick.ifPresent(id -> lastGreeting.put(memory, id));
        return pick;
    }

    /** Gewichtete Zufallswahl unter allen vorhandenen Varianten (ohne die zuletzt gewählte, falls möglich). */
    static Optional<String> pickGreeting(Map<String, Integer> groups, java.util.function.Predicate<String> exists,
                                         String last, java.util.random.RandomGenerator rng) {
        List<List<String>> options = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        int distinct = 0;
        for (Map.Entry<String, Integer> g : groups.entrySet()) {
            List<String> ids = new ArrayList<>();
            if (exists.test(g.getKey())) ids.add(g.getKey());
            for (int i = 2; i <= 9; i++) {
                if (exists.test(g.getKey() + "." + i)) ids.add(g.getKey() + "." + i);
            }
            distinct += ids.size();
            options.add(ids);
            weights.add(g.getValue());
        }
        if (distinct == 0) return Optional.empty();
        if (distinct > 1 && last != null) {
            options.forEach(ids -> ids.remove(last));
        }
        int total = 0;
        for (int i = 0; i < options.size(); i++) {
            if (!options.get(i).isEmpty()) total += weights.get(i);
        }
        int roll = rng.nextInt(total);
        for (int i = 0; i < options.size(); i++) {
            List<String> ids = options.get(i);
            if (ids.isEmpty()) continue;
            roll -= weights.get(i);
            if (roll < 0) return Optional.of(ids.get(rng.nextInt(ids.size())));
        }
        throw new IllegalStateException("unerreichbar");
    }

    public boolean start(Player p, String dialogId, NpcDefinition npc, Entity npcEntity) {
        return start(p, dialogId, npc, npcEntity, Map.of());
    }

    /** Wie {@link #start(Player, String, NpcDefinition, Entity)}, mit Platzhaltern nur für dieses Gespräch. */
    public boolean start(Player p, String dialogId, NpcDefinition npc, Entity npcEntity, Map<String, String> vars) {
        Dialog d = dialogs.get(dialogId);
        if (d == null) {
            log.warning(T.t("Dialog nicht gefunden: {0}", dialogId));
            return false;
        }
        return begin(p, d, npc, npcEntity, null, vars);
    }

    /**
     * Ein Gespräch, das nicht in den Dialogdateien steht (z. B. "Ich hab einen Hecht gefangen!").
     * Ohne Sprecher erscheint kein Namensschild; {@code title} ist die Überschrift auf Bedrock.
     */
    public boolean startInline(Player p, Dialog d, String title, Map<String, String> vars) {
        return begin(p, d, null, null, title, vars);
    }

    private boolean begin(Player p, Dialog d, NpcDefinition npc, Entity npcEntity, String title, Map<String, String> vars) {
        end(p, true);
        DialogSession s = new DialogSession(p, platform.isBedrock(p));
        s.title = title;
        s.extraVars.putAll(vars);
        s.npc = npc != null ? npc : npcs.get(d.speaker()).orElse(null);
        s.npcEntity = npcEntity == null ? null : npcEntity.getUniqueId();
        s.dialog = d;
        s.startedTick = Bukkit.getCurrentTick();
        s.lastInputTick = s.startedTick;
        sessions.put(p.getUniqueId(), s);
        if (s.npc != null) {
            prefs.flag(p, "getroffen." + s.npc.id(), true);
            if (npcEntity != null) {
                s.facingNpc = s.npc.id();
                npcService.talking(s.facingNpc, p);
            }
        }
        freeze(p, true);
        ui(p, "ui.dialog_oeffnen");
        loadPage(s, 0);
        return true;
    }

    // ---- Ablauf ---------------------------------------------------------------------------------

    private void loadPage(DialogSession s, int index) {
        s.pageIndex = index;
        Dialog.Page page = s.page();
        for (String a : page.actions()) runAction(s.player, a);
        if (sessions.get(s.player.getUniqueId()) != s) return; // Aktion hat beendet
        if (followRedirect(s)) return;
        String text = TextTokens.apply(page.text(), vars(s), layout.icons(), s.bedrock);
        if (s.bedrock) {
            showForm(s, text);
            queueBedrockBabble(s, text);
            return;
        }
        text = TextLayout.sanitize(layout, text);
        s.screens = TextLayout.paginate(TextLayout.wrap(layout, text, layout.textWidth()), layout.lines());
        s.screenIndex = 0;
        startTyping(s);
    }

    private void startTyping(DialogSession s) {
        s.revealed = 0;
        s.total = TextLayout.length(s.screen());
        s.typing = s.total > 0;
        s.pause = 0;
        s.selected = 0;
        s.lastRenderedCount = -1;
        render(s, true);
    }

    @Override
    public void run() {
        long now = Bukkit.getCurrentTick();
        for (DialogSession s : List.copyOf(sessions.values())) {
            if (!s.player.isOnline() || versetzt(s)) {
                end(s.player, true);
                continue;
            }
            if (s.bedrock) {
                tickBedrockBabble(s, now);
                continue;
            }
            if (s.typing) {
                typeTick(s);
            }
            render(s, false);
        }
    }

    /** Wurde der Spieler seit dem letzten Tick weggebracht (Reise, Befehl)? Dann ist das Gespräch zu Ende. */
    private static boolean versetzt(DialogSession s) {
        Location vorher = s.ort;
        s.ort = s.player.getLocation();
        return !s.ort.getWorld().equals(vorher.getWorld()) || s.ort.distanceSquared(vorher) > SPRUNG * SPRUNG;
    }

    private void typeTick(DialogSession s) {
        if (s.pause > 0) {
            s.pause--;
            return;
        }
        int before = (int) s.revealed;
        double tempo = s.npc == null ? 1.0 : s.npc.tempo();
        s.revealed = Math.min(s.total, s.revealed + Math.max(0.1, config.charsPerTick() * tempo));
        int after = (int) s.revealed;
        List<String> screen = s.screen();
        for (int i = before; i < after; i++) {
            int cp = TextLayout.codePointAt(screen, i);
            babble(s, cp, i);
            if (i < s.total - 1 && isPause(cp)) {
                s.pause = (cp == ',' || cp == ';' || cp == ':') ? 3 : 7;
                s.revealed = i + 1;
                break;
            }
        }
        if (s.revealed >= s.total) {
            s.typing = false;
        }
    }

    private static boolean isPause(int cp) {
        return cp == '.' || cp == '!' || cp == '?' || cp == '…' || cp == ',' || cp == ';' || cp == ':';
    }

    private void render(DialogSession s, boolean force) {
        long now = Bukkit.getCurrentTick();
        int count = (int) s.revealed;
        Integer arrow = null;
        if (!s.typing && !s.choicesVisible()) {
            arrow = (int) ((now / 8) % 2);
        }
        boolean changed = count != s.lastRenderedCount || (arrow == null ? -1 : arrow) != s.lastArrow;
        if (!force && !changed && now - s.lastRenderTick < 20) {
            return;
        }
        List<String> choices = s.choicesVisible()
                ? s.page().choices().stream()
                .map(c -> TextLayout.sanitize(layout, TextTokens.apply(c.text(), vars(s), layout.icons(), false)))
                .toList()
                : null;
        String name = s.npc == null ? null : s.npc.name();
        String color = s.npc == null ? null : s.npc.color();
        List<FrameComposer.Segment> segs = composer.compose(new FrameComposer.Frame(name, color,
                TextLayout.reveal(s.screen(), count), choices, s.selected, arrow));
        s.player.sendActionBar(FrameComposer.toComponent(segs));
        s.lastRenderedCount = count;
        s.lastArrow = arrow == null ? -1 : arrow;
        s.lastRenderTick = now;
    }

    // ---- Eingaben -------------------------------------------------------------------------------

    /** Leertaste, Klick oder Schleichen: Text sofort zeigen, weiterblättern oder Auswahl bestätigen. */
    public void advance(Player p) {
        DialogSession s = sessions.get(p.getUniqueId());
        if (s == null || s.bedrock) return;
        long now = Bukkit.getCurrentTick();
        if (now - s.startedTick < 8 || now - s.lastInputTick < 4) return;
        s.lastInputTick = now;
        if (s.typing) {
            s.revealed = s.total;
            s.typing = false;
            render(s, true);
            return;
        }
        if (!s.lastScreen()) {
            s.screenIndex++;
            ui(p, "ui.dialog_weiter");
            startTyping(s);
            return;
        }
        if (s.page().hasChoices()) {
            choose(s, s.selected);
            return;
        }
        ui(p, "ui.dialog_weiter");
        nextPage(s);
    }

    public void moveSelection(Player p, int delta) {
        DialogSession s = sessions.get(p.getUniqueId());
        if (s == null || s.bedrock || !s.choicesVisible()) return;
        int n = Math.min(layout.choiceMax(), s.page().choices().size());
        s.selected = Math.floorMod(s.selected + delta, n);
        ui(p, "ui.auswahl");
        render(s, true);
    }

    /** Das Mausrad: Der Spieler hat einen anderen Platz der Schnellleiste gewählt. */
    public void mausrad(Player p, int fest, int neu) {
        DialogSession s = sessions.get(p.getUniqueId());
        if (s == null || s.bedrock || !s.choicesVisible()) return;
        moveSelection(p, s.rad.schritte(fest, neu, System.currentTimeMillis()));
    }

    private void choose(DialogSession s, int index) {
        Dialog.Page page = s.page();
        if (index < 0 || index >= page.choices().size()) return;
        Dialog.Choice c = page.choices().get(index);
        ui(s.player, "ui.bestaetigen");
        for (String a : c.actions()) runAction(s.player, a);
        if (sessions.get(s.player.getUniqueId()) != s) return; // Aktion hat beendet
        if (followRedirect(s)) return;
        if (c.next() != null) {
            switchDialog(s, c.next());
        } else {
            nextPage(s);
        }
    }

    private void nextPage(DialogSession s) {
        if (s.pageIndex + 1 < s.dialog.pages().size()) {
            loadPage(s, s.pageIndex + 1);
            return;
        }
        for (String a : s.dialog.actions()) runAction(s.player, a);
        if (sessions.get(s.player.getUniqueId()) != s) return;
        if (followRedirect(s)) return;
        if (s.dialog.next() != null) {
            switchDialog(s, s.dialog.next());
        } else {
            end(s.player, false);
        }
    }

    private boolean followRedirect(DialogSession s) {
        if (s.redirect == null) return false;
        String target = s.redirect;
        s.redirect = null;
        switchDialog(s, target);
        return true;
    }

    private void switchDialog(DialogSession s, String target) {
        String[] options = target.split("\\|");
        String id = options[ThreadLocalRandom.current().nextInt(options.length)];
        Dialog d = dialogs.get(id);
        if (d == null) {
            log.warning(T.t("Dialog nicht gefunden: {0}", id));
            end(s.player, false);
            return;
        }
        s.dialog = d;
        if (!d.speaker().isBlank() && (s.npc == null || !s.npc.id().equals(d.speaker()))) {
            s.npc = npcs.get(d.speaker()).orElse(s.npc);
            if (s.npc != null) prefs.flag(s.player, "getroffen." + s.npc.id(), true);
        }
        loadPage(s, 0);
    }

    public void end(Player p, boolean silent) {
        DialogSession s = sessions.remove(p.getUniqueId());
        if (s == null) return;
        if (s.facingNpc != null) npcService.talking(s.facingNpc, null);
        freeze(p, false);
        if (!s.bedrock) {
            p.sendActionBar(Component.empty());
        }
        if (!silent) ui(p, "ui.dialog_schliessen");
    }

    public void endAll() {
        for (DialogSession s : List.copyOf(sessions.values())) {
            end(s.player, true);
        }
    }

    // ---- Bedrock --------------------------------------------------------------------------------

    private void showForm(DialogSession s, String text) {
        Dialog.Page page = s.page();
        List<String> buttons = new ArrayList<>();
        if (page.hasChoices()) {
            for (Dialog.Choice c : page.choices()) {
                buttons.add(TextTokens.apply(c.text(), vars(s), layout.icons(), true));
            }
        } else {
            boolean last = s.pageIndex + 1 >= s.dialog.pages().size() && s.dialog.next() == null;
            buttons.add(last ? T.t("Tschüss!") : T.t("Weiter ▸"));
        }
        String title = s.npc == null ? (s.title != null ? s.title : config.townName())
                : s.npc.name() + (s.npc.species().isBlank() ? "" : " · " + s.npc.species());
        s.awaitingForm = true;
        Player p = s.player;
        boolean sent = platform.showForm(p, title, text, buttons,
                clicked -> Bukkit.getScheduler().runTask(plugin, () -> onFormClick(p, s, clicked)),
                () -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (sessions.get(p.getUniqueId()) == s && s.awaitingForm) end(p, false);
                }));
        if (!sent) {
            p.sendMessage(Component.text((s.npc == null ? "" : s.npc.name() + ": ") + text));
            end(p, true);
        }
    }

    private void onFormClick(Player p, DialogSession s, int clicked) {
        if (sessions.get(p.getUniqueId()) != s) return;
        s.awaitingForm = false;
        if (s.page().hasChoices()) {
            choose(s, clicked);
        } else {
            ui(p, "ui.dialog_weiter");
            nextPage(s);
        }
    }

    private void queueBedrockBabble(DialogSession s, String text) {
        s.bedrockBabble.clear();
        long t = Bukkit.getCurrentTick() + 2;
        int index = 0;
        for (int i = 0; i < text.length() && s.bedrockBabble.size() < 28; ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isLetterOrDigit(cp) && index % 2 == 0) {
                s.bedrockBabble.add(new int[]{(int) (t + index), cp, index});
            }
            index++;
        }
    }

    private void tickBedrockBabble(DialogSession s, long now) {
        while (!s.bedrockBabble.isEmpty() && s.bedrockBabble.peek()[0] <= now) {
            int[] b = s.bedrockBabble.poll();
            babble(s, b[1], b[2]);
        }
    }

    // ---- Klänge und Hilfen ----------------------------------------------------------------------

    private void babble(DialogSession s, int cp, int index) {
        if (!config.babble() || s.npc == null || index % 2 != 0) return;
        int syl = Babble.syllable(cp, index);
        if (syl < 0) return;
        Optional<Klang> k = sounds.find("stimme." + s.npc.voice() + "." + syl);
        if (k.isEmpty()) return;
        boolean question = s.typing && s.total > 0 && TextLayout.codePointAt(s.screen(), s.total - 1) == '?';
        float pitch = Babble.pitch(s.npc.pitch(), index, question, index > s.total - 8);
        Location at = s.player.getLocation();
        if (s.npcEntity != null) {
            Entity e = Bukkit.getEntity(s.npcEntity);
            if (e != null) at = e.getLocation().add(0, 1.6, 0);
        }
        s.player.playSound(k.get().sound(Sound.Source.VOICE, config.voiceVolume(), pitch), at.getX(), at.getY(), at.getZ());
    }

    private void ui(Player p, String id) {
        sounds.find(id).ifPresent(k -> p.playSound(k.sound(Sound.Source.MASTER, 0.6f, 1f), Sound.Emitter.self()));
    }

    private Map<String, String> vars(DialogSession s) {
        Moment m = time.moment(s.player);
        int change = time.forecast().nextChange(m.time().toLocalDate(), m.hour(), m.season());
        Map<String, String> v = variables(s.player.getName(), config.townName(), s.npc, m, forecastSentence(m, change), s.bedrock);
        v.putAll(variableProvider.apply(s.player));
        v.putAll(s.extraVars);
        return v;
    }

    /** Alle Platzhalter für Dialogtexte (ohne Icons). */
    static Map<String, String> variables(String player, String town, NpcDefinition npc, Moment m, String forecast,
                                         boolean bedrock) {
        Map<String, String> v = new HashMap<>();
        v.put("spieler", player);
        v.put("stadt", town);
        v.put("npc", npc == null ? "" : npc.name());
        v.put("gruss", DayPhase.greetingAt(m.hour()));
        v.put("abschied", m.phase().farewell());
        v.put("uhrzeit", Formate.uhrzeit(m.time()));
        v.put("wochentag", Formate.wochentag(m.dayOfWeek()));
        v.put("datum", Formate.tagMonat(m.time()));
        v.put("jahreszeit", m.season().displayName());
        v.put("wetter", weatherWord(m));
        v.put("vorhersage", forecast);
        v.put("steuerung", bedrock
                ? T.t("Tippe einfach auf die Knöpfe unter dem Text.")
                : T.t("Leertaste oder Klick blättert weiter. Mit W und S oder dem Mausrad wählst du eine Antwort."));
        v.put("plan_steuerung", bedrock
                ? T.t("Benutz den Plan, dann zeigt er die nächste Gegend. Gefällt dir eine, schleich und benutz ihn nochmal.")
                : T.t("Rechtsklick zeigt die nächste Gegend, Linksklick die vorige. Gefällt dir eine, schleich und klick nochmal rechts."));
        return v;
    }

    static String weatherWord(Moment m) {
        return switch (m.weather()) {
            case KLAR -> m.night() ? T.t("sternenklar") : T.t("sonnig");
            case REGEN -> T.t("regnerisch");
            case SCHNEE -> T.t("verschneit");
        };
    }

    /** Ein Satz zur Wettervorhersage; {@code changeHour} aus {@link WeatherForecast#nextChange}, -1 = keine Änderung. */
    static String forecastSentence(Moment m, int changeHour) {
        if (changeHour < 0) {
            return T.t("Bis morgen bleibt es so, sagt mein Gefühl.");
        }
        String h = T.t("Gegen {0} Uhr", Formate.stunde(changeHour));
        boolean winter = m.season() == dev.pfotenhain.zeit.Season.WINTER;
        return switch (m.weather()) {
            case KLAR -> winter ? T.t("{0} soll es anfangen zu schneien!", h) : T.t("{0} soll es anfangen zu regnen. Schirm nicht vergessen!", h);
            case REGEN -> T.t("{0} soll der Regen aufhören.", h);
            case SCHNEE -> T.t("{0} soll es aufhören zu schneien.", h);
        };
    }

    private void runAction(Player p, String action) {
        int colon = action.indexOf(':');
        String type = colon < 0 ? action : action.substring(0, colon);
        String arg = colon < 0 ? "" : action.substring(colon + 1).trim();
        switch (type) {
            case "jingle" -> sounds.find("jingle." + arg).ifPresent(k ->
                    p.playSound(k.sound(Sound.Source.RECORD, 1f, 1f), Sound.Emitter.self()));
            case "klang", "sound" -> sounds.find(arg).ifPresent(k ->
                    p.playSound(k.sound(k.defaultSource(), 1f, 1f), Sound.Emitter.self()));
            case "flag" -> {
                if (arg.startsWith("-")) prefs.flag(p, arg.substring(1), false);
                else prefs.flag(p, arg, true);
            }
            case "nachricht" -> p.sendMessage(Component.text(TextTokens.apply(arg, Map.of("spieler", p.getName(),
                    "stadt", config.townName()), Map.of(), true)));
            case "ende" -> end(p, false);
            default -> actionHandler.accept(p, action);
        }
    }

    // ---- Festhalten -----------------------------------------------------------------------------

    private void freeze(Player p, boolean on) {
        if (!config.freezeInDialog() && on) return;
        for (Attribute attr : List.of(Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH)) {
            AttributeInstance inst = p.getAttribute(attr);
            if (inst == null) continue;
            inst.removeModifier(freezeKey);
            if (on) {
                inst.addTransientModifier(new AttributeModifier(freezeKey, -1.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
            }
        }
    }

    /** Beim Einloggen: eventuell hängengebliebene Festhalte-Modifikatoren entfernen. */
    public void unfreeze(Player p) {
        freeze(p, false);
    }
}
