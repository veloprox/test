package dev.pfotenhain;

import dev.pfotenhain.befehl.PfoteCommand;
import dev.pfotenhain.dialog.Dialog;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.dialog.DialogListener;
import dev.pfotenhain.dialog.DialogLoader;
import dev.pfotenhain.dialog.hud.HudLayout;
import dev.pfotenhain.klang.SoundCatalog;
import dev.pfotenhain.musik.AmbienceDirector;
import dev.pfotenhain.musik.MusicDirector;
import dev.pfotenhain.npc.NpcRegistry;
import dev.pfotenhain.npc.NpcService;
import dev.pfotenhain.ort.PlaceRegistry;
import dev.pfotenhain.pack.ResourcePackService;
import dev.pfotenhain.plattform.Platform;
import dev.pfotenhain.spieler.PlayerPrefs;
import dev.pfotenhain.zeit.GameClock;
import dev.pfotenhain.zeit.PlayerClockService;
import dev.pfotenhain.zeit.SeasonPainter;
import dev.pfotenhain.zeit.TimeService;
import dev.pfotenhain.zeit.WeatherForecast;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Pfotenhain – gemütliches Dorfleben für Paper 26.3/26.4, Java und Bedrock. */
public final class PfotenhainPlugin extends JavaPlugin implements Listener {

    private static final List<String> DEFAULT_DIALOGS = List.of("dialoge/mira.yml", "dialoge/kiko_momo.yml",
            "dialoge/rowan.yml", "dialoge/otto.yml", "dialoge/juniper.yml", "dialoge/nebenfiguren.yml");

    private PfotenhainConfig config;
    private SoundCatalog sounds;
    private HudLayout hud;
    private PlayerPrefs prefs;
    private TimeService time;
    private PlayerClockService clockService;
    private PlaceRegistry places;
    private Platform platform;
    private ResourcePackService packs;
    private MusicDirector music;
    private AmbienceDirector ambience;
    private NpcService npcs;
    private DialogEngine dialogs;
    private SeasonPainter seasons;
    private final List<BukkitTask> tasks = new ArrayList<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveIfMissing("npcs.yml");
        DEFAULT_DIALOGS.forEach(this::saveIfMissing);
        try (InputStream manifest = getResource("klang-manifest.json"); InputStream layout = getResource("hud-layout.json")) {
            sounds = SoundCatalog.load(manifest);
            hud = HudLayout.load(layout);
        } catch (IOException e) {
            getLogger().severe("Plugin-Daten fehlen: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        prefs = new PlayerPrefs(this);
        platform = new Platform(getLogger());
        startServices();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new DialogListener(this::dialogs, this::npcs), this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(PfoteCommand.build(this), "Pfotenhain: Zeit, Musik, Dialoge", List.of("pf")));
        getLogger().info("Pfotenhain ist bereit: " + sounds.musicIds().size() + " Musikstücke, "
                + dialogs.dialogs().size() + " Dialoge, " + npcs.registry().all().size() + " Figuren.");
    }

    private void startServices() {
        config = PfotenhainConfig.from(getConfig(), getLogger());
        places = PlaceRegistry.load(getConfig().getConfigurationSection("orte"), getLogger());
        time = new TimeService(new GameClock(Clock.systemUTC(), config.zone()),
                new WeatherForecast(config.weatherSeed(), config.weatherFactor()), prefs, config);
        clockService = new PlayerClockService(time, config);
        seasons = new SeasonPainter(this, config, time.clock());
        getServer().getPluginManager().registerEvents(seasons, this);
        seasons.start();
        packs = new ResourcePackService(config.pack(), getDataFolder().toPath(), platform, getLogger());
        packs.start();
        music = new MusicDirector(sounds, places, prefs, time, config, packs::ready);
        ambience = new AmbienceDirector(sounds, places, prefs, time, config, packs::ready);
        NpcRegistry registry = new NpcRegistry(new File(getDataFolder(), "npcs.yml"));
        registry.load();
        npcs = new NpcService(this, registry, getLogger());
        dialogs = new DialogEngine(this, hud, sounds, platform, registry, npcs, prefs, time, config);
        dialogs.setActionHandler(this::extraAction);
        loadDialogs();

        tasks.add(Bukkit.getScheduler().runTaskTimer(this, clockService, 20L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, music, 40L, 10L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, ambience, 60L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, dialogs, 1L, 1L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, npcs, 20L, 2L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, seasons, 40L, 1L));
    }

    private void stopServices() {
        tasks.forEach(BukkitTask::cancel);
        tasks.clear();
        if (dialogs != null) dialogs.endAll();
        if (music != null) music.stopAll();
        if (ambience != null) ambience.stopAll();
        if (npcs != null) npcs.removeAll();
        if (packs != null) packs.stop();
        if (seasons != null) {
            seasons.stop();
            HandlerList.unregisterAll(seasons);
        }
    }

    @Override
    public void onDisable() {
        stopServices();
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.resetPlayerTime();
            p.resetPlayerWeather();
        }
    }

    public void reloadEverything() {
        stopServices();
        reloadConfig();
        startServices();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (packs.active()) packs.send(p);
        }
    }

    private void loadDialogs() {
        List<String> problems = new ArrayList<>();
        try {
            Map<String, Dialog> all = DialogLoader.loadDirectory(getDataFolder().toPath().resolve("dialoge"), problems);
            dialogs.setDialogs(all);
        } catch (IOException e) {
            problems.add(e.getMessage());
        }
        problems.forEach(p -> getLogger().warning("Dialoge: " + p));
    }

    private void extraAction(Player p, String action) {
        if (action.startsWith("musik:")) {
            String[] arg = action.substring(6).trim().split("\\s+");
            String id = arg[0];
            if (id.isEmpty() || id.equals("auto")) {
                music.force(p, null);
            } else if (!sounds.has("musik." + id)) {
                getLogger().warning("Dialog-Aktion: unbekanntes Musikstück " + id);
            } else if (arg.length > 1 && arg[1].equals("dauerhaft")) {
                music.force(p, id);
            } else {
                music.playOnce(p, id);
            }
        } else if (action.startsWith("befehl:")) {
            String cmd = action.substring(7).trim().replace("{spieler}", p.getName());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
        } else {
            getLogger().warning("Unbekannte Dialog-Aktion: " + action);
        }
    }

    private void saveIfMissing(String resource) {
        Path target = getDataFolder().toPath().resolve(resource);
        if (!Files.exists(target) && getResource(resource) != null) {
            saveResource(resource, false);
        }
    }

    /** Speichert den Bereich der Jahreszeiten-Farben [minX, minZ, maxX, maxZ] und lädt neu. */
    public void saveSeasonArea(String world, List<Integer> area) {
        getConfig().set("jahreszeiten.welt", world);
        getConfig().set("jahreszeiten.bereich", area);
        saveConfig();
        reloadEverything();
    }

    /** Speichert einen würfelförmigen Ort um eine Position in config.yml und lädt neu. */
    public void savePlace(String id, Location center, int radius, String musicId) {
        String base = "orte." + id + ".";
        getConfig().set(base + "welt", center.getWorld().getName());
        getConfig().set(base + "min", List.of(center.getBlockX() - radius, center.getBlockY() - radius, center.getBlockZ() - radius));
        getConfig().set(base + "max", List.of(center.getBlockX() + radius, center.getBlockY() + radius, center.getBlockZ() + radius));
        getConfig().set(base + "musik", musicId);
        saveConfig();
        reloadEverything();
    }

    // ---- Spieler-Ereignisse -------------------------------------------------------------------------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        dialogs.unfreeze(p);
        clockService.apply(p);
        packs.send(p);
        if (packs.ready(p)) {
            scheduleWelcome(p);
        }
    }

    @EventHandler
    public void onPackStatus(PlayerResourcePackStatusEvent e) {
        packs.onStatus(e);
        if (e.getStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) {
            scheduleWelcome(e.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        music.forget(e.getPlayer());
        ambience.forget(e.getPlayer());
        packs.forget(e.getPlayer());
    }

    private void scheduleWelcome(Player p) {
        if (config.welcomeDialog().isBlank() || prefs.flag(p, "willkommen")) return;
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!p.isOnline() || dialogs.inDialog(p) || prefs.flag(p, "willkommen")) return;
            var npc = npcs.registry().get(config.welcomeNpc()).orElse(null);
            Entity entity = npc == null ? null : npcs.entity(npc.id());
            if (dialogs.start(p, config.welcomeDialog(), npc, entity)) {
                prefs.flag(p, "willkommen", true);
            }
        }, 60L);
    }

    // ---- Zugriff für Befehle ------------------------------------------------------------------------

    public PfotenhainConfig config() {
        return config;
    }

    public SeasonPainter seasons() {
        return seasons;
    }

    public SoundCatalog sounds() {
        return sounds;
    }

    public PlayerPrefs prefs() {
        return prefs;
    }

    public TimeService time() {
        return time;
    }

    public PlayerClockService clockService() {
        return clockService;
    }

    public MusicDirector music() {
        return music;
    }

    public ResourcePackService packs() {
        return packs;
    }

    public DialogEngine dialogs() {
        return dialogs;
    }

    public NpcService npcs() {
        return npcs;
    }
}
