package dev.pfotenhain;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.sprache.Uebersetzung;
import dev.pfotenhain.atelier.AtelierService;
import dev.pfotenhain.cafe.CafeService;
import dev.pfotenhain.cafe.Karte;
import dev.pfotenhain.cafe.Wirkung;
import dev.pfotenhain.club.ClubService;
import dev.pfotenhain.befehl.PfoteCommand;
import dev.pfotenhain.bewohner.Bewohner;
import dev.pfotenhain.bewohner.BewohnerKatalog;
import dev.pfotenhain.bewohner.BewohnerService;
import dev.pfotenhain.bewohner.Nachbarhaus;
import dev.pfotenhain.bewohner.Zimmerstueck;
import dev.pfotenhain.dialog.Dialog;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.dialog.DialogListener;
import dev.pfotenhain.dialog.DialogLoader;
import dev.pfotenhain.dialog.hud.HudLayout;
import dev.pfotenhain.fest.FestService;
import dev.pfotenhain.fest.Laternenschein;
import dev.pfotenhain.fest.Festkalender;
import dev.pfotenhain.gemeinde.BerichtService;
import dev.pfotenhain.gemeinde.Charta;
import dev.pfotenhain.gemeinde.ProjektKatalog;
import dev.pfotenhain.gemeinde.ProjektService;
import dev.pfotenhain.gemeinde.RathausService;
import dev.pfotenhain.gemeinde.Stadtbericht;
import dev.pfotenhain.gemeinde.TafelService;
import dev.pfotenhain.gui.MenueListener;
import dev.pfotenhain.haus.BankService;
import dev.pfotenhain.haus.Fensterlicht;
import dev.pfotenhain.haus.HausService;
import dev.pfotenhain.haus.Raumplan;
import dev.pfotenhain.haus.Hausbewertung;
import dev.pfotenhain.haus.Hausrundgang;
import dev.pfotenhain.haus.SitzService;
import dev.pfotenhain.inhalt.Inhalte;
import dev.pfotenhain.inhalt.Standdatei;
import dev.pfotenhain.item.Auffrischer;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.klang.SoundCatalog;
import dev.pfotenhain.moebel.Moebel;
import dev.pfotenhain.moebel.MoebelKatalog;
import dev.pfotenhain.moebel.MoebelMenue;
import dev.pfotenhain.moebel.MoebelService;
import dev.pfotenhain.museum.MuseumService;
import dev.pfotenhain.musik.AmbienceDirector;
import dev.pfotenhain.musik.MusicDirector;
import dev.pfotenhain.natur.AngelService;
import dev.pfotenhain.natur.FaellService;
import dev.pfotenhain.natur.Fang;
import dev.pfotenhain.natur.FossilService;
import dev.pfotenhain.natur.InsektenService;
import dev.pfotenhain.natur.Kreaturmodell;
import dev.pfotenhain.natur.TierAnzeigen;
import dev.pfotenhain.natur.WasserFische;
import dev.pfotenhain.npc.NpcDefinition;
import dev.pfotenhain.npc.NpcRegistry;
import dev.pfotenhain.npc.NpcService;
import dev.pfotenhain.obst.ObstService;
import dev.pfotenhain.ort.PlaceRegistry;
import dev.pfotenhain.gasse.LindengasseGenerator;
import dev.pfotenhain.gasse.LindengasseService;
import dev.pfotenhain.imkerei.ImkereiService;
import dev.pfotenhain.insel.WolkeninselGenerator;
import dev.pfotenhain.insel.WolkeninselService;
import dev.pfotenhain.melden.MeldeService;
import dev.pfotenhain.melden.Meldungen;
import dev.pfotenhain.muster.MusterRahmen;
import dev.pfotenhain.muster.MusterService;
import dev.pfotenhain.pack.ResourcePackService;
import dev.pfotenhain.plattform.GeyserNamen;
import dev.pfotenhain.plattform.Platform;
import dev.pfotenhain.post.BriefVorlagen;
import dev.pfotenhain.post.PostService;
import dev.pfotenhain.schatz.SchatzService;
import dev.pfotenhain.spieler.PlayerPrefs;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.Gemuetlich;
import dev.pfotenhain.stadt.Nachbarzimmer;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.tagebuch.TagebuchService;
import dev.pfotenhain.web.Webserver;
import dev.pfotenhain.wettbewerb.NaturtagService;
import dev.pfotenhain.wettbewerb.WettbewerbService;
import dev.pfotenhain.stadt.StadtSchutz;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import dev.pfotenhain.wirtschaft.Laden;
import dev.pfotenhain.wirtschaft.LadenService;
import dev.pfotenhain.zeit.GameClock;
import dev.pfotenhain.zeit.PlayerClockService;
import dev.pfotenhain.zeit.Season;
import dev.pfotenhain.zeit.SeasonPainter;
import dev.pfotenhain.zeit.TimeService;
import dev.pfotenhain.zeit.WeatherForecast;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Pfotenhain – gemütliches Dorfleben für Paper 26.3/26.4, Java und Bedrock. */
public final class PfotenhainPlugin extends JavaPlugin implements Listener {

    /** Alle Dialogdateien im Plugin (der Test prüft, dass keine fehlt). */
    static final List<String> DEFAULT_DIALOGS = List.of("dialoge/mira.yml", "dialoge/kiko_momo.yml",
            "dialoge/rowan.yml", "dialoge/otto.yml", "dialoge/juniper.yml", "dialoge/nebenfiguren.yml",
            "dialoge/tamsin.yml", "dialoge/bewohner/gemuetlich.yml", "dialoge/bewohner/sportlich.yml",
            "dialoge/bewohner/grummelig.yml", "dialoge/bewohner/schick.yml", "dialoge/bewohner/froehlich.yml",
            "dialoge/bewohner/fuersorglich.yml", "dialoge/bewohner/vertraeumt.yml", "dialoge/bewohner/neugierig.yml",
            "dialoge/lindengasse.yml", "dialoge/lux.yml");
    /** Weitere Dateien für den Datenordner (auch in FESTE von tools/inhalte_fassungen.py). */
    static final List<String> INHALTE = List.of("kreaturen.yml", "items.yml", "laden.yml", "bewohner.yml",
            "briefe.yml", "feste.yml", "projekte.yml", "moebel.yml", "lindengasse.yml", "cafe.yml");
    /** Englische Dialoge: gleiche IDs und gleicher Aufbau wie die deutschen. */
    static final List<String> DIALOGE_EN = DEFAULT_DIALOGS.stream().map(d -> Uebersetzung.ORDNER + d).toList();
    /**
     * Englische Texte der Inhaltsdateien und die Tierarten der Figuren aus npcs.yml: werden über die
     * deutschen gelegt (siehe {@link Uebersetzung}). Die Café-Karte hat keine eigenen Texte (Namen und
     * Beschreibungen der Getränke stehen in items.yml).
     */
    static final List<String> INHALTE_EN = java.util.stream.Stream.concat(
            INHALTE.stream().filter(d -> !d.equals("cafe.yml")), java.util.stream.Stream.of("npcs.yml"))
            .map(d -> Uebersetzung.ORDNER + d).toList();
    /** Geyser-Zuordnungen im Plugin (Gegenstände und Möbel-Blöcke für Bedrock). */
    private static final List<String> GEYSER = List.of("pfotenhain_items.json", "pfotenhain_moebel.json",
            "pfotenhain_tapeten.json");
    /** Miras Kommentar zum Stadtbericht, je nach Pfoten (1 bis 5). */
    private static final List<String> BERICHT = List.of("mira.bericht.1", "mira.bericht.2", "mira.bericht.3",
            "mira.bericht.4", "mira.bericht.5");
    /** Miras Tipp für die schwächste Kategorie. */
    private static final Map<Stadtbericht.Kategorie, String> TIPP = Map.of(
            Stadtbericht.Kategorie.BAEUME, "mira.bericht.tipp.baeume",
            Stadtbericht.Kategorie.BLUMEN, "mira.bericht.tipp.blumen",
            Stadtbericht.Kategorie.ORDNUNG, "mira.bericht.tipp.ordnung",
            Stadtbericht.Kategorie.BAUWERKE, "mira.bericht.tipp.bauwerke");

    private PfotenhainConfig config;
    private SoundCatalog sounds;
    private HudLayout hud;
    /** Gehört das Ressourcenpaket zu {@link #hud}? Sonst bleiben Menütitel und Brettchen schlichter Text. */
    private boolean hudImPaket;
    private PlayerPrefs prefs;
    private TimeService time;
    private PlayerClockService clockService;
    private PlaceRegistry places;
    private Platform platform;
    private Webserver web;
    private ResourcePackService packs;
    private MusicDirector music;
    private AmbienceDirector ambience;
    private NpcService npcs;
    private DialogEngine dialogs;
    private SeasonPainter seasons;
    private SpielstandService staende;
    private ItemCatalog catalog;
    private ItemFactory items;
    private Auffrischer auffrischer;
    private Geldbeutel geldbeutel;
    private LadenService laeden;
    private Fang fang;
    private StadtService staedte;
    private LindengasseService gasse;
    private InsektenService insekten;
    private TierAnzeigen tiere;
    private AngelService angel;
    private WasserFische wasserFische;
    private FossilService fossilien;
    private MuseumService museum;
    private BewohnerService bewohner;
    private HausService haus;
    private Hausrundgang hausrundgang;
    private BankService bank;
    private SitzService sitze;
    private PostService post;
    private FestService feste;
    private Laternenschein laternenschein;
    private ProjektService projekte;
    private TafelService tafel;
    private RathausService rathaus;
    private ObstService obst;
    private dev.pfotenhain.stadt.Wiederaufbau wiederaufbau;
    private FaellService faellen;
    private dev.pfotenhain.stadt.Stadtwahl stadtwahl;
    private dev.pfotenhain.stadt.GruendungsbaumService gruendungsbaum;
    private dev.pfotenhain.tutorial.Kamerafahrt kamerafahrt;
    private dev.pfotenhain.reise.Zugfahrt zug;
    private dev.pfotenhain.tutorial.Rundfluege rundfluege;
    private dev.pfotenhain.tutorial.ErsteSchritteService ersteSchritte;
    private BerichtService berichte;
    private MoebelKatalog moebelKatalog = MoebelKatalog.leer();
    private MoebelService moebel;
    private ImkereiService imkerei;
    private WolkeninselService insel;
    private SchatzService schatz;
    private AtelierService atelier;
    private CafeService cafe;
    private dev.pfotenhain.anzeige.Brettchen brettchen;
    private MoebelMenue moebelMenue;
    private TagebuchService tagebuch;
    private WettbewerbService wettbewerbe;
    private NaturtagService naturtage;
    private ClubService club;
    private MusterService muster;
    private MeldeService melden;
    /** In welcher Sprache die Befehle gebaut wurden (sie wechseln erst nach einem Neustart). */
    private Sprache.Code befehlsSprache;
    private final List<BukkitTask> tasks = new ArrayList<>();
    private final List<Listener> listeners = new ArrayList<>();

    @Override
    public void onEnable() {
        spracheLaden();
        inhalteAbgleichen();
        try (InputStream manifest = getResource("klang-manifest.json"); InputStream layout = getResource("hud-layout.json")) {
            sounds = SoundCatalog.load(manifest);
            hud = HudLayout.load(layout);
        } catch (IOException e) {
            getLogger().severe(T.t("Plugin-Daten fehlen: {0}", e.getMessage()));
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        prefs = new PlayerPrefs(this);
        platform = new Platform(getLogger());
        staende = new SpielstandService(this, getDataFolder().toPath().resolve("spieler"));
        getServer().getPluginManager().registerEvents(staende, this);
        geyserZuordnung();
        startServices();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new DialogListener(this::dialogs, this::npcs, this::bewohner), this);
        getServer().getPluginManager().registerEvents(new MenueListener(this), this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            befehlsSprache = Sprache.aktiv();
            event.registrar().register(PfoteCommand.build(this), T.t("Pfotenhain: Stadt, Zeit, Musik, Dialoge"), List.of("pf"));
        });
        getLogger().info(T.t("Pfotenhain ist bereit: {0} Musikstücke, {1} Dialoge, {2} Figuren, {3} Gegenstände. Städte: {4}.", sounds.musicIds().size(), dialogs.dialogs().size(), npcs.registry().all().size(), catalog.items().size(), staedte.alle().size()));
    }

    private void startServices() {
        spracheLaden();
        config = PfotenhainConfig.from(getConfig(), getLogger());
        places = PlaceRegistry.load(getConfig().getConfigurationSection("orte"), getLogger()).mit(LindengasseService.orte());
        time = new TimeService(new GameClock(Clock.systemUTC(), config.zone()),
                new WeatherForecast(config.weatherSeed(), config.weatherFactor()), prefs, config);
        clockService = new PlayerClockService(time, config);
        // Eingebauter Webserver: Ressourcenpaket und Sashas Muster-Leinwand
        web = new Webserver(config.pack().host(), config.pack().port(), config.pack().publicAddress(), Bukkit::getIp,
                getLogger());
        packs = new ResourcePackService(config.pack(), getDataFolder().toPath(), platform, web, getLogger());
        packs.start();
        hudImPaket = packs.active() && hud.passtZu(packs.lesen(HudLayout.STAND_IM_PAKET));
        if (packs.active() && !hudImPaket) {
            getLogger().warning(T.t("Das Ressourcenpaket gehört zu einer anderen Fassung des Plugins: Gespräche sind damit nicht lesbar, Menüs und Uhrzeit bleiben schlichter Text. Bitte Pfotenhain-Java.zip aus demselben Download in den Plugin-Ordner kopieren und /pfote neuladen eingeben."));
        }
        dev.pfotenhain.gui.Menue.titelgeber(menuetitel(new dev.pfotenhain.dialog.hud.MenueTitel(hud)));
        music = new MusicDirector(sounds, places, prefs, time, config, packs::ready);
        ambience = new AmbienceDirector(sounds, places, prefs, time, config, packs::ready);
        ambience.anker(this, platform::isBedrock); // Meer und Fluss aus Richtung des Wassers (Java)
        NpcRegistry registry = new NpcRegistry(new File(getDataFolder(), "npcs.yml"), y -> fertig("npcs.yml", y));
        registry.load();
        // Die Figuren der Lindengasse stehen fest in ihren Häusern
        gasse = new LindengasseService(this);
        gasse.figuren().forEach(registry::festerPlatz);
        gasse.uhr(() -> time.clock().now());
        npcs = new NpcService(this, registry, getLogger());
        // Zara kommt an zwei Tagen pro Woche, Elio hält Mittagsschlaf, Tamsin steht am Naturtag an der Siegertafel,
        // Lux legt nur auf, solange der Sternenkeller offen hat
        npcs.anwesenheit(id -> gasse.da(id) && (naturtage == null || naturtage.daheim(id)) && (club == null || club.da(id)),
                gasse::doest);
        dialogs = new DialogEngine(this, hud, sounds, platform, registry, npcs, prefs, time, config);
        dialogs.setActionHandler(this::extraAction);
        loadDialogs();

        // Gegenstände, Geld, Läden
        catalog = ladeKatalog();
        moebelKatalog = ladeMoebel();
        items = new ItemFactory(this, catalog);
        auffrischer = new Auffrischer(items);
        geldbeutel = new Geldbeutel(staende, sounds, dialogs::inDialog);
        laeden = new LadenService(items, geldbeutel, ladeLaeden(), this::heute);
        laeden.nachVerkauf(this::nachVerkauf);
        laeden.nachKauf(this::nachKauf);
        fang = new Fang(staende, dialogs);
        boolean sued = config.southernHemisphere();

        // Eigene Städte (vor den Jahreszeiten, damit das Biom der Stadtwelt gleich stimmt)
        staedte = new StadtService(this, items, this::heute);
        staedte.start(Season.biomeFor(heute(), sued));
        staedte.nachGruendung(this::nachGruendung);
        // vor der Gründung: Gegend auf Miras Stadtplan aussuchen, dann den Namen
        stadtwahl = new dev.pfotenhain.stadt.Stadtwahl(this, staedte, platform::isBedrock, geldbeutel::klang);
        // mitten auf dem Dorfplatz neuer Städte: der Gründungsbaum, gegossen mit der Gießkanne
        gruendungsbaum = new dev.pfotenhain.stadt.GruendungsbaumService(staedte, items, this::heute, geldbeutel::klang);
        // Die Lindengasse: eigene Welt mit den Häusern aus lindengasse.yml, erreichbar über jeden Fahrplan
        gasse.start(Season.biomeFor(heute(), sued));
        // Rundflüge des Tutorials: über die Lindengasse beim ersten Besuch, über die eigene Stadt nach der Gründung
        kamerafahrt = new dev.pfotenhain.tutorial.Kamerafahrt(this, platform::isBedrock,
                () -> getConfig().getBoolean("tutorial.kamerafahrt", true));
        rundfluege = new dev.pfotenhain.tutorial.Rundfluege(this, kamerafahrt, staedte, gasse);
        // Reisen mit dem Dampfzug: Er fährt am Bahnsteig ein (Modelle aus dem Ressourcenpaket, nur Java)
        zug = new dev.pfotenhain.reise.Zugfahrt(this, ladeZug(), sounds, p -> packs.geladen(p) && !platform.isBedrock(p),
                () -> getConfig().getBoolean("staedte.zug", true));
        staedte.zug(zug);
        gasse.zug(zug);
        // im Zug und beim Rundflug spielt schon die Musik vom Ziel
        music.reiseziel(p -> zug.ziel(p).or(() -> kamerafahrt.ziel(p)));
        // ohne eigene Stadt beginnt man am Bahnhof der Lindengasse, vor Mira (oder wer sonst begrüßt)
        staedte.lindengasse(gasse.aktiv() ? gasse::reisen : null, gasse::istGlocke,
                () -> gasse.aktiv() ? gasse.vorFigur(config.welcomeNpc(), 2.5) : null);
        seasons = new SeasonPainter(this, config, time.clock(),
                w -> StadtService.WELT.equals(w) || LindengasseService.WELT.equals(w), biom -> {
                    staedte.jahreszeit(biom);
                    gasse.jahreszeit(biom);
                });
        seasons.start();

        // Natur und Museum
        java.util.function.Predicate<World> pfotenhainWelt = w -> config.isTownWorld(w.getName());
        // Fische und Insekten als 3D-Modelle (Bedrock: schwebende Bilder), wo sie in der Welt auftauchen
        tiere = new TierAnzeigen(this, items, platform, ladeKreaturen());
        // Angeln: Der Fisch schwimmt sichtbar heran, beißt, wird gedrillt und zeigt sich mit Maßband.
        // Stadt-Charta „Anglerglück“ (in der Stadt) und Elios Geduldstee (überall): Die Fische beißen schneller an
        angel = new AngelService(this, catalog, items, tiere, time, fang, pfotenhainWelt,
                l -> insel != null && insel.istInsel(l.getWorld()) ? insel.gewaesser(l) : staedte.gewaesser(l), sued,
                p -> staedte.stadtBei(p.getLocation())
                        .map(s -> s.gemeinde().regel(spieltag()) == Charta.ANGLERGLUECK ? Charta.ANGEL_ZEIT : 1.0).orElse(1.0)
                        * (wirkt(p, Wirkung.GEDULD) ? Wirkung.GEDULD_ZEIT : 1.0),
                () -> getConfig().getBoolean("angeln.drill", true), dialogs::inDialog, platform::isBedrock);
        // Fische, die man im Wasser schwimmen sieht (scheu; einer kommt vielleicht an den Köder)
        wasserFische = new WasserFische(this, tiere, pfotenhainWelt, angel::artBei,
                () -> getConfig().getInt("angeln.fische-im-wasser", 3));
        angel.schwarm(wasserFische);
        insekten = new InsektenService(this, catalog, items, tiere, time, fang, pfotenhainWelt, dialogs::inDialog, sued);
        int proTag = Math.max(0, Math.min(8, getConfig().getInt("staedte.fossilien-pro-tag", 4)));
        // Stadt-Charta „Fundgrube“: zwei Erdhügel mehr am Tag
        fossilien = new FossilService(this, staedte, catalog, items, fang, platform, this::heute,
                s -> proTag + (s.gemeinde().regel(spieltag()) == Charta.FUNDGRUBE ? Charta.EXTRA_HUEGEL : 0));
        museum = new MuseumService(this, catalog, items, staende, dialogs, sounds, time, sued);
        museum.sprich((p, id) -> mitFigur(p, id, "tamsin", Map.of()));
        // Fische, Insekten und Fossilien hängen fest im Museum der Lindengasse
        museum.festeWaende(LindengasseService.WELT, gasse.museumWaende());
        dialogs.setVariableProvider(this::platzhalter);

        // Nachbarn
        bewohner = new BewohnerService(this, staedte, dialogs, time, staende, geldbeutel, items, prefs, sounds,
                ladeBewohner(), this::geben, sued);
        Nachbarhaus nachbarhaus = new Nachbarhaus(this, staedte, bewohner);

        // Zuhause: Innenräume, Ausbau bei Bruno, Bank bei Penny
        haus = new HausService(this, staedte, staende, geldbeutel, dialogs, this::spieltag);
        haus.tapeten(st -> items.def(st).flatMap(d -> catalog.tapete(d.id())));
        bank = new BankService(this, staende, geldbeutel, items, dialogs, () -> YearMonth.from(time.clock().now()));
        ambience.drinnen(this::drinnen, p -> moebel != null && moebel.feuerNah(p, 12));

        // Post: Briefkasten vor dem Haus, Otto in der Lindengasse, Briefe von Figuren und Nachbarn
        post = new PostService(this, staende, staedte, bewohner.katalog(), geldbeutel, dialogs, items, time.clock()::now, time::zone,
                p -> time.moment(p).gameDay(), ladeBriefe(), this::figurName, this::geschenk, this::geben, config.townName());
        bewohner.nachGeschenk(post::nachGeschenk);

        // Feste und Geburtstage
        feste = new FestService(this, ladeFeste(), time, post, staende, prefs, npcs, geldbeutel, pfotenhainWelt,
                this::drinnen, dialogs::inDialog);
        dialogs.setAnlassProvider(p -> {
            List<String> a = feste.anlaesse(p);
            if (naturtage == null || !naturtage.laeuft()) return a;
            List<String> mit = new ArrayList<>(a);
            mit.addAll(naturtage.anlaesse());
            return mit;
        });
        bewohner.laternen(feste::laternen);
        // Um jede Laterne (Figuren am Laternenfest, Laternenstäbe von Gründer:innen) wird es hell
        laternenschein = new Laternenschein(pfotenhainWelt, feste::laternen);

        // Stadtprojekte, Stadttafel und Miras Stadtbericht
        projekte = new ProjektService(this, staedte, items, geldbeutel, staende, this::spieltag, ladeProjekte(),
                getConfig().getInt("stadtprojekte.hoechstens", 40));
        // Beim Abstecken zeigt das Bauschild das Bauwerk als Geisterbild (Bedrock: nur die Funken am Rand)
        projekte.geisterbild(p -> !platform.isBedrock(p));
        tafel = new TafelService(this, staedte, items, geldbeutel, projekte, this::spieltag);
        berichte = new BerichtService(this, staedte, projekte, items, platform, geldbeutel, this::spieltag,
                getConfig().getInt("stadtprojekte.treibgut-hoechstens", 8));
        projekte.zurMappe(tafel::mappe);
        projekte.beiAenderung(tafel::beschriften);
        berichte.beiNeuemBericht(tafel::beschriften);
        berichte.beiBestnote((s, pfoten) -> post.stadtnote(s.besitzer(), s.besitzerName(), pfoten));
        // Rathaus am Dorfplatz jeder Stadt, Mira hinter dem Tresen (Name, Tor, Freunde, Nachbarn)
        rathaus = new RathausService(this, staedte, projekte, tafel, bewohner, npcs, dialogs, items, geldbeutel);
        rathaus.start();
        tafel.verwaltung(rathaus::menue);
        berichte.beiNeuemBericht(rathaus::beschriften);
        music.ortMusik(p -> rathaus.imRathaus(p) ? Optional.of("rathaus") : Optional.empty());

        // Die Obstwiese: Bäume mit der Heimatfrucht der Stadt, pflücken, Obst pflanzen
        obst = new ObstService(this, staedte, items, this::spieltag, geldbeutel::klang, projekte::belegtUndGeplant);
        // Bäume fällen mit der Axt; Laub in der Farbe der Jahreszeit braucht die Laub-Modelle im Paket
        dev.pfotenhain.stadt.Gesetzt gesetzt = new dev.pfotenhain.stadt.Gesetzt(this);
        boolean laubImPaket = packs.active() && packs.enthaelt(FaellService.PAKET_PFAD);
        if (packs.active() && !laubImPaket) {
            getLogger().info(T.t("Im Ressourcenpaket fehlen die Laub-Modelle: Fallende Bäume zeigen ihr Laub im Standard-Grün, bis dist/Pfotenhain-Java.zip neu im Plugin-Ordner liegt."));
        }
        faellen = new FaellService(this, staedte, gesetzt, obst, items, gruendungsbaum::istBaum, packs::geladen,
                platform::isBedrock, laubImPaket);
        // In Städten von vor 1.1 hat sich niemand gemerkt, was Spieler gesetzt haben: Dort zählt der Stadtplan
        dev.pfotenhain.stadt.Altbestand altbestand = new dev.pfotenhain.stadt.Altbestand(staedte::lage, staedte::hausOderBahnhof,
                b -> obst.baumAn(b).isPresent(), faellen::istBaum);
        // Wege legen mit der Pflasterkelle aus Kikos Laden; was darunter lag, merkt sich der Chunk.
        // Bauwerke, Tafel, Rathaus und Gründungsbaum überpflastert sie nie.
        dev.pfotenhain.stadt.Pflasterkelle kelle = new dev.pfotenhain.stadt.Pflasterkelle(this, staedte, items, geldbeutel,
                new dev.pfotenhain.stadt.Wegboden(this), b -> gesetzt.enthaelt(b) || altbestand.enthaelt(b),
                gruendungsbaum::istBaum, projekte::geschuetzt);

        staedte.nachAnkunft((p, s) -> {
            gruendungsbaum.nachAnkunft(p, s);
            haus.nachAnkunft(p, s);
            post.nachAnkunft(p, s);
            projekte.nachAnkunft(p, s);
            // erst das Rathaus, dann die Tafel, zuletzt die Obstwiese älterer Städte: So lässt jedes dem
            // vorigen Raum
            rathaus.nachAnkunft(p, s).whenComplete((ok, fehler) -> {
                if (fehler != null) getLogger().warning(T.t("Rathaus in {0}: {1}", s.name(), String.valueOf(fehler)));
                tafel.nachAnkunft(p, s).whenComplete((ok2, fehler2) -> {
                    if (fehler2 != null) getLogger().warning(T.t("Tafel in {0}: {1}", s.name(), String.valueOf(fehler2)));
                    obst.nachAnkunft(p, s);
                });
            });
        });
        sitze = new SitzService(this, pfotenhainWelt, dialogs::inDialog);
        boolean sitzen = getConfig().getBoolean("sitzen.aktiv", true);

        // Eigene Möbel: aufstellen, drehen, sitzen, Lampen; Momos Katalog mit Bestellung per Post
        moebel = new MoebelService(this, staedte, moebelKatalog, items, geldbeutel, platform, staende, sitzen ? sitze : null,
                p -> time.moment(p).time(), dialogs::inDialog,
                getConfig().getInt("moebel.hoechstens", MoebelService.HOECHSTENS));
        moebelMenue = new MoebelMenue(moebel, items, geldbeutel, staende, staedte, post);
        haus.nachUmbau(moebel::pruefen);
        // Fehlt in der Welt etwas, das dastehen sollte (Absturz, gelöschte Welt), kommt es wieder: erst die
        // Häuser, dann die Möbel darin
        wiederaufbau = new dev.pfotenhain.stadt.Wiederaufbau(this, staedte).quelle(staedte::bauten).quelle(gruendungsbaum::bauten)
                .quelle(bewohner::bauten).quelle(rathaus::bauten).quelle(tafel::bauten).quelle(projekte::bauten)
                .quelle(obst::bauten).quelle(post::bauten).quelle(moebel::bauten);
        // Möbel und Bauprojekte kommen sich nicht in die Quere
        moebel.baustelle(projekte::baustelleOderBauwerk);
        projekte.moebelImWeg(moebel::geschuetzt);
        // Die Zimmer der Nachbarn (Einrichtung samt Lieblingsmöbel), Abschiedsbriefe und Postkarten beim Umzug
        moebel.nachbarNamen(id -> bewohner.katalog().bewohner(id).map(Bewohner::name).orElse(id));
        bewohner.zimmermoebel(new BewohnerService.Zimmermoebel() {
            @Override
            public boolean aufstellen(Stadt s, int grundstueck, Bewohner b) {
                int[] m = staedte.grundstueckMitte(s, grundstueck);
                return moebel.nachbarEinrichten(s, b.id(), b.einrichtung().stream()
                        .map(st -> new MoebelService.NachbarStueck(st.moebel(), m[0] + st.x(), Nachbarzimmer.Y + st.y(),
                                m[1] + st.z(), st.drehung()))
                        .toList());
            }

            @Override
            public void abbauen(Stadt s, String nachbar) {
                moebel.nachbarMoebelAbbauen(s, nachbar);
            }

            @Override
            public boolean licht(Stadt s, Bewohner b, boolean an) {
                return moebel.nachbarLicht(s, b.id(), an);
            }

            @Override
            public int fensterlicht(Bewohner b) {
                return Fensterlicht.stufe(moebel.lampen(b.einrichtung().stream().map(Zimmerstueck::moebel).toList()));
            }

            @Override
            public boolean imWeg(int x, int y, int z) {
                return moebel.imWeg(x, y, z);
            }
        });
        // Fensterlicht am eigenen Haus: so hell, wie drinnen die Lampen brennen
        staedte.hauslampen(moebel::hauslampen);
        moebel.hauslicht(staedte::hauslichtPruefen);
        // Hausbesuche: Mit einer Einladungskarte kommen befreundete Nachbarn vorbei und bewerten das Haus
        hausrundgang = new Hausrundgang(staedte, () -> moebelKatalog);
        bewohner.gastgeber(new BewohnerService.Gastgeber() {
            @Override
            public boolean drinnen(Player p, Stadt s) {
                return haus.innen(p.getLocation()).filter(i -> i.stadt().besitzer().equals(s.besitzer())).isPresent();
            }

            @Override
            public Optional<Location> eingang(Stadt s) {
                return s.innenStufe() == null ? Optional.empty() : Optional.of(haus.eingang(s));
            }

            @Override
            public Optional<Hausrundgang.Rundgang> rundgang(Stadt s, Bewohner b, Location start) {
                return hausrundgang.rundgang(s, geschmack(b), start);
            }
        });
        // Lindengasse: Wilmas Imkerei (Bienenkästen in den Städten, Wochenbestellung am Schwarzen Brett)
        imkerei = new ImkereiService(this, staedte, items, geldbeutel, staende, dialogs, time, sued);
        imkerei.anMoebel(moebel);
        gasse.aushang("brett", '1', imkerei::aushang);
        // Lindengasse: Zaras Schatzkarten (Karte der eigenen Stadt, kalt/warm, Truhe ausgraben)
        schatz = new SchatzService(this, staedte, items, moebelKatalog, moebel, geldbeutel, staende, dialogs, this::spieltag);
        // Sashas Atelier: Porträts von besten Freunden (die Accessoires gibt es im Laden "sasha")
        atelier = new AtelierService(this, staende, bewohner.katalog(), geldbeutel, post, items, dialogs, this::spieltag);
        // Elios Café Gemächlich: Getränke zum Mitnehmen, die eine Weile an anderen Systemen drehen
        cafe = new CafeService(this, staende, items, geldbeutel, dialogs, time, post, npcs, ladeKarte());
        gasse.tageskarte(cafe::tafel);
        // Gretas Ballonfahrten zur Wolkeninsel: eigene Welt, Inseltiere und eine gemeinsame Aufgabe
        insel = new WolkeninselService(this, npcs, dialogs, geldbeutel, staende, items, moebelKatalog, moebel, post,
                this::spieltag, this::beiGreta);
        insel.start();
        insel.sprich((p, id, vars) -> mitFigur(p, id, "greta", vars));
        angel.wolkeninsel(insel::istInsel);
        insekten.wolkeninsel(insel::istInsel);
        fang.danach((p, k, cm) -> insel.gefangen(p, k));
        dialogs.setOrtProvider(p -> insel.istInsel(p.getWorld()) ? Optional.of("insel")
                : rathaus.imRathaus(p) ? Optional.of("rathaus") : Optional.empty());
        insekten.lockt(p -> wirkt(p, Wirkung.LOCKEN));
        bewohner.plauderlaune(p -> wirkt(p, Wirkung.PLAUDERN));
        fossilien.spuernase(p -> wirkt(p, Wirkung.SPUERNASE));
        berichte.spuernase(p -> wirkt(p, Wirkung.SPUERNASE));
        schatz.spuernase(p -> wirkt(p, Wirkung.SPUERNASE));
        laeden.aufschlag(p -> wirkt(p, Wirkung.ZIMT) ? 1 + Wirkung.ZIMT_AUFSCHLAG : 1.0);
        bewohner.umzugsPost(new BewohnerService.UmzugsPost() {
            @Override
            public void abschied(Stadt alt, Bewohner b) {
                post.abschied(alt, b);
            }

            @Override
            public void postkarte(Stadt alt, Bewohner b, Stadt neu) {
                post.postkarte(alt, b, neu);
            }
        });

        // Tagebuch: Was man erlebt, kommt als Eintrag hinein; nach und nach schlagen sich Kapitel auf
        tagebuch = new TagebuchService(this, staende, staedte, catalog, platform, geldbeutel, this::spieltag, dialogs::inDialog,
                config.townName());
        fang.tagebuch(tagebuch);
        bewohner.tagebuch(tagebuch);
        insel.tagebuch(tagebuch);
        feste.tagebuch(tagebuch);
        post.tagebuch(tagebuch);
        post.keinBrief(tagebuch::istTagebuch);
        bewohner.eigenes(tagebuch::istTagebuch);
        // Erste Schritte in neuen Städten: eine kleine Liste mit Lohn, die auch im Tagebuch steht
        ersteSchritte = new dev.pfotenhain.tutorial.ErsteSchritteService(staedte, staende, catalog, geldbeutel, tagebuch,
                tagebuch::auffrischen, this::spieltag, p -> dialogs.inDialog(p) || kamerafahrt.faehrt(p) || zug.faehrt(p),
                p -> rathaus.rathausBei(p.getLocation()));
        tagebuch.ersteSchritte(dev.pfotenhain.tutorial.ErsteSchritteService::zeilen);
        // Wettbewerbe: Riesenkürbis (Herbst, Samen bei Wilma) und Glühwürmchen-Nacht (Sommer, alte Linde)
        wettbewerbe = new WettbewerbService(this, staende, staedte, gasse, feste, time, items, dialogs, post, geldbeutel,
                this::spieltag);
        wettbewerbe.tagebuch(tagebuch);
        // Naturtage: jeden Samstag Angel- oder Krabbeltag für alle, Siegertafel am Lindenplatz, Pokale von Tamsin
        naturtage = new NaturtagService(this, catalog, post, staende, staedte, gasse, npcs, dialogs, () -> time.clock().now(), sued);
        naturtage.tagebuch(tagebuch);
        fang.danach(naturtage::gefangen);
        // Der Sternenkeller: Club unter der Lindengasse, freitags und samstags abends, mit DJ Lux
        club = new ClubService(this, gasse, music, npcs, dialogs, () -> time.clock().now(), time::zone, staedte::baumodus);
        // Sashas Muster-Designer: zeichnen im Browser (Einmal-Code), drucken als Karte, Musterbuch nach Prüfung
        muster = new MusterService(this, new MusterService.Einstellungen(getConfig().getBoolean("muster.aktiv", true),
                getConfig().getInt("muster.hoechstens", 12), getConfig().getInt("muster.code-minuten", 60),
                getConfig().getLong("muster.druckpreis", 100)), web, items, dialogs, geldbeutel, post, config.zone());
        // Melden: Spieler und Muster beim Team melden, Übersicht für Admins
        melden = new MeldeService(this, getConfig().getBoolean("melden.aktiv", true),
                new Meldungen(new java.io.File(getDataFolder(), "meldungen.yml"), getLogger()), items, geldbeutel, post,
                muster, config.zone());

        // Das Brettchen oben in der Mitte: Uhrzeit, Tag und Eicheln (Bild aus dem Paket, sonst Text)
        brettchen = ladeBrettchen();

        // Gegenstände tragen Name und Tooltip fest in sich: Nach einem Sprachwechsel ziehen alte nach
        auffrischer.eigene(kelle::beschriftung);
        auffrischer.eigene(projekte::beschriftung);
        auffrischer.eigene(schatz::beschriftung);
        auffrischer.eigene(atelier::beschriftung);
        auffrischer.eigene(muster::beschriftung);
        auffrischer.eigene(post::beschriftung);

        registrieren(brettchen, seasons, items, auffrischer, angel, tiere, insekten, fossilien, staedte, stadtwahl, gruendungsbaum, kamerafahrt, zug, haus, post, projekte, tafel, rathaus,
                berichte, moebel, obst, faellen, kelle, nachbarhaus,
                new StadtSchutz(staedte, gesetzt, altbestand::enthaelt, w -> gasse.istGasse(w) || insel.istInsel(w), this::eigeneFigur,
                        b -> projekte.istKasse(b) || tafel.istTafel(b) || rathaus.istSchild(b) || nachbarhaus.oeffentlich(b),
                        gruendungsbaum::istBaum),
                gasse, schatz, cafe, insel, tagebuch, ersteSchritte, wettbewerbe, naturtage, club, new MusterRahmen(this), melden,
                new Gemuetlich(pfotenhainWelt, getConfig().getBoolean("gemuetlich.kein-hunger", true),
                        getConfig().getBoolean("gemuetlich.kein-schaden", true)));

        tasks.add(Bukkit.getScheduler().runTaskTimer(this, clockService, 20L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, music, 40L, 1L)); // jeden Tick: Wechsel auf dem Takt
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, ambience, 60L, 2L)); // Klanganker gleiten
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, dialogs, 1L, 1L));
        Titel.einrichten(p -> dialogs.inDialog(p) || kamerafahrt.faehrt(p) || zug.faehrt(p));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, Titel::takt, 20L, Titel.TAKT));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, npcs, 20L, 2L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, seasons, 40L, 1L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, insekten, 80L, 1L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, angel, 20L, 1L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, wasserFische, 100L, 1L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, fossilien, 60L, 10L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, staedte, 40L, 10L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, stadtwahl, 20L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, kamerafahrt, 1L, 1L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, brettchen, 40L, dev.pfotenhain.anzeige.Brettchen.TAKT));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, zug, 1L, 1L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, gasse, 60L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, imkerei, 80L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, schatz, 60L, 10L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, cafe, 40L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, insel, 40L, 5L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, museum, 100L, 100L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, bewohner, 60L, 1L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, haus, 200L, 200L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, post, 200L, 400L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, feste, 100L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, laternenschein, 100L, Laternenschein.TAKT));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, projekte, 80L, 4L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, berichte, 100L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, tagebuch, 100L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, ersteSchritte, 100L, 40L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, wettbewerbe, 120L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, naturtage, 130L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, club, 140L, 1L)); // jeden Tick: Licht auf dem Takt
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, muster, 1200L, 1200L));
        moebel.start();
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, moebel, 20L, 2L));
        obst.start();
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, obst, 100L, 100L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, faellen, 1L, 1L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, wiederaufbau, 60L, 20L));
        schatz.start();
        atelier.start();
        muster.start();
        melden.start();
        cafe.start();
        if (sitzen) {
            registrieren(sitze);
            tasks.add(Bukkit.getScheduler().runTaskTimer(this, sitze, 20L, 20L));
        }
        tasks.add(Bukkit.getScheduler().runTaskTimer(this, staende, 2400L, 2400L));
    }

    /** Drinnen: im eigenen Haus oder im Zimmer eines Nachbarn (fürs Ambiente und die Feste). */
    private boolean drinnen(Player p) {
        return haus.drinnen(p) || staedte.nachbarzimmerBei(p.getLocation()).isPresent();
    }

    private void registrieren(Listener... neue) {
        for (Listener l : neue) {
            getServer().getPluginManager().registerEvents(l, this);
            listeners.add(l);
        }
    }

    private void stopServices() {
        tasks.forEach(BukkitTask::cancel);
        tasks.clear();
        listeners.forEach(HandlerList::unregisterAll);
        listeners.clear();
        if (dialogs != null) dialogs.endAll();
        if (insel != null) insel.stop();
        if (music != null) music.stopAll();
        if (ambience != null) ambience.stopAll();
        if (npcs != null) npcs.removeAll();
        if (packs != null) packs.stop();
        if (seasons != null) seasons.stop();
        if (insekten != null) insekten.entfernenAlle();
        if (angel != null) angel.entfernenAlle();
        if (wasserFische != null) wasserFische.entfernenAlle();
        if (fossilien != null) fossilien.entfernenAlle();
        if (berichte != null) berichte.entfernenAlle();
        if (museum != null) museum.entfernenAlle();
        if (bewohner != null) bewohner.entfernenAlle();
        if (sitze != null) sitze.alleAufstehen();
        if (moebel != null) moebel.stop();
        if (faellen != null) faellen.stop();
        if (projekte != null) projekte.stop();
        if (obst != null) obst.stop();
        if (stadtwahl != null) stadtwahl.stop();
        if (kamerafahrt != null) kamerafahrt.stop();
        if (zug != null) zug.stop();
        if (staedte != null) staedte.stop();
        if (gasse != null) gasse.stop();
        if (imkerei != null) imkerei.stop();
        if (schatz != null) schatz.stop();
        if (atelier != null) atelier.stop();
        if (brettchen != null) brettchen.stop();
        if (cafe != null) cafe.stop();
        if (post != null) post.stop();
        if (feste != null) feste.stop();
        if (laternenschein != null) laternenschein.stop();
        if (wettbewerbe != null) wettbewerbe.stop();
        if (naturtage != null) naturtage.stop();
        if (club != null) club.stop();
        if (melden != null) melden.stop();
        if (muster != null) muster.stop();
        if (web != null) web.stop();
        if (staende != null) staende.saveAll();
    }

    @Override
    public void onDisable() {
        stopServices();
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.resetPlayerTime();
            p.resetPlayerWeather();
            if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof dev.pfotenhain.gui.Menue) p.closeInventory();
        }
    }

    /** So lange wartet das Neuladen höchstens, bis Angefangenes fertig ist (in Ticks). */
    private static final int NEULADEN_GEDULD = 30 * 20;

    /**
     * Lädt alles neu, sobald nichts mehr halb fertig ist: Die neuen Dienste lesen die gespeicherten
     * Städte und wüssten nicht, was die alten erst danach fertig bauen oder zählen.
     *
     * @param danach läuft, wenn neu geladen ist
     * @return false, wenn das Neuladen noch auf etwas wartet
     */
    public boolean neuLaden(Runnable danach) {
        return neuLaden(danach, 0);
    }

    private boolean neuLaden(Runnable danach, int gewartet) {
        if (arbeitet() && gewartet < NEULADEN_GEDULD) {
            Bukkit.getScheduler().runTaskLater(this, () -> neuLaden(danach, gewartet + 5), 5L);
            return false;
        }
        reloadEverything();
        danach.run();
        return true;
    }

    private boolean arbeitet() {
        return !gasse.fertig() || staedte.arbeitet() || haus.arbeitet() || rathaus.arbeitet() || tafel.arbeitet()
                || projekte.arbeitet() || obst.arbeitet() || bewohner.arbeitet() || berichte.arbeitet()
                || wiederaufbau.arbeitet();
    }

    private void reloadEverything() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof dev.pfotenhain.gui.Menue) p.closeInventory();
        }
        stopServices();
        reloadConfig();
        Sprache.Code vorher = Sprache.aktiv();
        spracheLaden();
        if (Sprache.aktiv() != vorher) inhalteAbgleichen(); // legt die Dateien der anderen Sprache an
        ResourcePackService bisher = packs;
        startServices();
        if (bisher != null) packs.uebernehmen(bisher);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!packs.geladen(p)) packs.send(p);
            auffrischer.auffrischen(p.getInventory());
        }
        if (befehlsSprache != null && befehlsSprache != Sprache.aktiv()) {
            getLogger().warning(T.t("Die Befehle wechseln die Sprache erst beim nächsten Serverstart."));
        }
    }

    /**
     * Stellt die Sprache aus config.yml ein (sprache: en oder de) und lädt die englischen Texte: die aus
     * dem Plugin, darüber eigene aus sprache/en.yml im Datenordner.
     */
    private void spracheLaden() {
        Sprache.Code code = Sprache.Code.von(getConfig().getString("sprache", "en"));
        Map<String, String> tabelle = Map.of();
        try (InputStream in = getResource("sprache/en.yml")) {
            tabelle = Sprache.tabelle(in, getDataFolder().toPath().resolve("sprache").resolve("en.yml"));
        } catch (IOException | RuntimeException e) {
            getLogger().warning("sprache/en.yml: " + e.getMessage());
        }
        Sprache.setzen(code, tabelle);
        Sprache.beiFehlendem(s -> getLogger().info("No English text yet for: " + s));
    }

    /**
     * Für bukkit.yml oder Multiverse: {@code generator: Pfotenhain} erzeugt die Stadtwelt,
     * {@code generator: Pfotenhain:lindengasse} (oder der Weltname der Lindengasse) die Lindengasse,
     * {@code generator: Pfotenhain:wolkeninsel} die Wolkeninseln.
     */
    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        String biom = Season.biomeFor(LocalDate.now(), getConfig().getBoolean("zeit.suedhalbkugel"));
        if (LindengasseService.WELT.equals(worldName) || "lindengasse".equalsIgnoreCase(id)) {
            return new LindengasseGenerator(new dev.pfotenhain.stadt.StadtBiome(StadtService.biom(biom), StadtService.alleBiome()),
                    getLogger());
        }
        if (PfotenhainConfig.INSEL_WELT.equals(worldName) || "wolkeninsel".equalsIgnoreCase(id)) {
            return new WolkeninselGenerator(StadtService.biom("wolkeninsel"), getLogger());
        }
        return StadtService.neuerGenerator(getLogger(), biom);
    }

    private LocalDate heute() {
        return time.clock().now().toLocalDate();
    }

    /** Der Spieltag (wechselt morgens um 5 Uhr): Bauwerke, Charta und Stadtbericht rechnen damit. */
    public LocalDate spieltag() {
        return GameClock.gameDay(time.clock().now());
    }

    // ---- Inhalte laden ------------------------------------------------------------------------------

    /**
     * Mitgelieferte Dateien bei Updates auf den neuen Stand bringen (siehe {@link Inhalte}): Unveränderte
     * werden ersetzt, geänderte bleiben (neue Fassung als .neu daneben), config.yml und npcs.yml
     * bekommen fehlende Einträge dazu.
     */
    private void inhalteAbgleichen() {
        Map<String, Inhalte.Art> dateien = new LinkedHashMap<>();
        dateien.put("config.yml", Inhalte.Art.ERGAENZEN);
        dateien.put("npcs.yml", Inhalte.Art.ERGAENZEN);
        // Dialoge nur in der eingestellten Sprache, die Inhaltsdateien (mit Preisen usw.) immer
        (Sprache.englisch() ? DIALOGE_EN : DEFAULT_DIALOGS).forEach(d -> dateien.put(d, Inhalte.Art.DANEBEN));
        INHALTE.forEach(d -> dateien.put(d, Inhalte.Art.DANEBEN));
        if (Sprache.englisch()) INHALTE_EN.forEach(d -> dateien.put(d, Inhalte.Art.DANEBEN));
        try {
            List<Inhalte.Ergebnis> ergebnis = Inhalte.abgleichen(getDataFolder().toPath(), dateien, this::getResource);
            List<String> aktualisiert = new ArrayList<>();
            List<String> daneben = new ArrayList<>();
            for (Inhalte.Ergebnis e : ergebnis) {
                switch (e.aktion()) {
                    case AKTUALISIERT -> aktualisiert.add(e.pfad());
                    case NEU_DANEBEN -> daneben.add(e.pfad());
                    case ERGAENZT -> {
                        if (!e.ergaenzt().isEmpty()) {
                            getLogger().info(T.t("{0}: neu dazugekommen: {1}", e.pfad(), String.join(", ", e.ergaenzt())));
                        }
                    }
                    case BEHALTEN -> {
                        if (Files.exists(getDataFolder().toPath().resolve(e.pfad() + ".neu"))) daneben.add(e.pfad());
                    }
                    default -> {
                    }
                }
            }
            if (!aktualisiert.isEmpty()) getLogger().info(T.t("Auf den neuen Stand gebracht: {0}", String.join(", ", aktualisiert)));
            if (!daneben.isEmpty()) {
                getLogger().warning(T.t("Diese Dateien hast du geändert, deshalb bleiben sie, wie sie sind: {0}. Die neue Fassung liegt jeweils als <datei>.neu daneben; übernimm daraus, was du brauchst, und lösch die .neu-Datei. Fehlende Dialoge und Einträge nimmt das Plugin bis dahin aus der neuen Fassung.", String.join(", ", daneben)));
            }
        } catch (IOException | RuntimeException e) {
            getLogger().warning(T.t("Konnte die mitgelieferten Dateien nicht abgleichen: {0}", e.getMessage()));
            saveDefaultConfig();
            saveIfMissing("npcs.yml");
            (Sprache.englisch() ? DIALOGE_EN : DEFAULT_DIALOGS).forEach(this::saveIfMissing);
            INHALTE.forEach(this::saveIfMissing);
            if (Sprache.englisch()) INHALTE_EN.forEach(this::saveIfMissing);
        }
        reloadConfig();
    }

    /** Ob eine Datei in dialoge/ (Pfad im Ordner, mit '/') selbst angelegt ist und nicht vom Plugin kommt. */
    static boolean eigeneDialogdatei(String pfad) {
        return !DEFAULT_DIALOGS.contains("dialoge/" + pfad);
    }

    /**
     * Lädt die Dialoge: erst die mitgelieferten aus dem Plugin, darüber die Dateien im Datenordner. So
     * fehlt nach einem Update kein Dialog, auch wenn eine Datei geändert wurde und deshalb alt blieb. Auf
     * Englisch liegen die englischen Dialoge über den deutschen (falls einer fehlt) und kommen aus
     * sprache/en/dialoge/ im Datenordner. Eigene Dateien in dialoge/, die das Plugin nicht mitbringt,
     * gelten in beiden Sprachen.
     */
    private void loadDialogs() {
        List<String> problems = new ArrayList<>();
        Map<String, Dialog> all = new LinkedHashMap<>();
        List<String> eingebaut = new ArrayList<>(DEFAULT_DIALOGS);
        if (Sprache.englisch()) eingebaut.addAll(DIALOGE_EN);
        for (String res : eingebaut) {
            try (InputStream in = getResource(res)) {
                if (in == null) continue;
                all.putAll(DialogLoader.parse(DialogLoader.yaml(new InputStreamReader(in, StandardCharsets.UTF_8)),
                        new ArrayList<>(), res));
            } catch (IOException | InvalidConfigurationException e) {
                problems.add(T.t("{0} im Plugin: {1}", res, e.getMessage()));
            }
        }
        try {
            if (Sprache.englisch()) {
                all.putAll(DialogLoader.loadDirectory(getDataFolder().toPath().resolve("dialoge"),
                        PfotenhainPlugin::eigeneDialogdatei, problems));
            }
            String ordner = (Sprache.englisch() ? Uebersetzung.ORDNER : "") + "dialoge/";
            Map<String, Dialog> eigene = DialogLoader.loadDirectory(getDataFolder().toPath().resolve(ordner), problems);
            List<String> nurImPlugin = all.keySet().stream().filter(id -> !eigene.containsKey(id)).sorted().toList();
            if (!nurImPlugin.isEmpty()) {
                getLogger().info(T.t("Im Ordner {1} fehlen Dialoge, sie kommen aus dem Plugin (Anzahl: {0}), z. B. {2}", nurImPlugin.size(), ordner, String.join(", ", nurImPlugin.subList(0, Math.min(5, nurImPlugin.size())))));
            }
            all.putAll(eigene);
        } catch (IOException e) {
            problems.add(e.getMessage());
        }
        dialogs.setDialogs(all);
        problems.forEach(p -> getLogger().warning(T.t("Dialoge: {0}", p)));
    }

    private YamlConfiguration yaml(String datei) {
        return fertig(datei, Inhalte.laden(new File(getDataFolder(), datei)));
    }

    /** Der gelesene Inhalt in der eingestellten Sprache; steht nichts Lesbares darin, die Fassung aus dem Plugin. */
    private YamlConfiguration fertig(String datei, YamlConfiguration y) {
        if (y.getKeys(false).isEmpty() && getResource(datei) != null) {
            getLogger().warning(T.t("{0} ist leer oder kaputt, nehme die eingebaute Fassung.", datei));
            y = eingebaut(datei);
        }
        return Uebersetzung.anwenden(this, datei, y);
    }

    /** Eine Datei, wie sie im Plugin steckt. */
    private YamlConfiguration eingebaut(String datei) {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(getResource(datei), StandardCharsets.UTF_8));
    }

    private ItemCatalog ladeKatalog() {
        List<String> probleme = new ArrayList<>();
        ItemCatalog k = ItemCatalog.load(yaml("items.yml"), yaml("kreaturen.yml"), probleme);
        probleme.forEach(p -> getLogger().warning(T.t("Gegenstände: {0}", p)));
        return k;
    }

    /**
     * Titel der Menüs: Java-Spieler mit geladenem Paket sehen dasselbe Namensschild wie in den Gesprächen,
     * in der Farbe der Figur, der das Menü gehört. Alle anderen sehen den Titel als Text.
     */
    private dev.pfotenhain.gui.Menue.Titelgeber menuetitel(dev.pfotenhain.dialog.hud.MenueTitel schild) {
        return (p, m) -> hudImPaket && packs.geladen(p) && !platform.isBedrock(p)
                ? schild.titel(m.titel(), figurFarbe(m.figur()), m.reihen(), m.felder(st -> items.menuesymbol(st).orElse(null)))
                : net.kyori.adventure.text.Component.text(m.titel());
    }

    /** Die Farbe einer Figur der Lindengasse oder eines Nachbarn ("#rrggbb"), sonst null. */
    private String figurFarbe(String figur) {
        if (figur == null) return null;
        return npcs.registry().get(figur).map(dev.pfotenhain.npc.NpcDefinition::color)
                .or(() -> bewohner.katalog().bewohner(figur).map(dev.pfotenhain.bewohner.Bewohner::farbe)).orElse(null);
    }

    /**
     * Das Brettchen: ein Bild für Java-Spieler mit geladenem Paket, schlichter Text auf Bedrock und auf
     * Servern ohne (oder mit einem unpassenden) Paket.
     */
    private dev.pfotenhain.anzeige.Brettchen ladeBrettchen() {
        dev.pfotenhain.dialog.hud.BrettComposer setzer = hud.hatBrett() ? new dev.pfotenhain.dialog.hud.BrettComposer(hud) : null;
        return new dev.pfotenhain.anzeige.Brettchen(setzer, time::moment, geldbeutel::stand, p -> {
            if (platform.isBedrock(p) || !packs.active()) return dev.pfotenhain.anzeige.Brettchen.Art.TEXT;
            if (!packs.geladen(p)) return dev.pfotenhain.anzeige.Brettchen.Art.KEINE;
            return hudImPaket ? dev.pfotenhain.anzeige.Brettchen.Art.BILD : dev.pfotenhain.anzeige.Brettchen.Art.TEXT;
        }, p -> prefs.flag(p, HUD_AUS) || kamerafahrt.faehrt(p),
                () -> getConfig().getBoolean("anzeige.brettchen", true), hud.icon("eichel"));
    }

    /** Merker am Spieler: Brettchen ausgeblendet (/pfote hud aus). */
    public static final String HUD_AUS = "hud_aus";

    public dev.pfotenhain.anzeige.Brettchen brettchen() {
        return brettchen;
    }

    /**
     * Der Zug aus zug-modelle.json. Fehlt die Datei oder liegt noch ein Ressourcenpaket ohne Zug im Ordner,
     * fährt keiner: Dann reisen alle wie früher direkt ans Ziel.
     */
    private dev.pfotenhain.reise.Zugmodell ladeZug() {
        try (InputStream in = getResource("zug-modelle.json")) {
            if (in == null) {
                getLogger().warning(T.t("zug-modelle.json fehlt im Plugin: Es fährt kein Zug."));
                return null;
            }
            dev.pfotenhain.reise.Zugmodell m = dev.pfotenhain.reise.Zugmodell.laden(new InputStreamReader(in, StandardCharsets.UTF_8));
            if (packs.active()) {
                for (String modell : m.modelle()) {
                    if (packs.enthaelt(dev.pfotenhain.reise.Zugmodell.paketPfad(modell))) continue;
                    getLogger().warning(T.t("Im Ressourcenpaket fehlt der Zug ({0}). Bitte dist/Pfotenhain-Java.zip neu in den Plugin-Ordner kopieren; bis dahin reisen alle direkt.", modell));
                    return null;
                }
            }
            return m;
        } catch (IOException | IllegalArgumentException e) {
            getLogger().warning(T.t("Zug: {0}", e.getMessage()));
            return null;
        }
    }

    /**
     * Die 3D-Modelle der Fische und Insekten aus kreatur-modelle.json. Fehlt die Datei oder liegt noch ein
     * Ressourcenpaket ohne sie im Ordner, bleiben Fische und Insekten flache Bilder.
     */
    private Map<String, Kreaturmodell> ladeKreaturen() {
        try (InputStream in = getResource("kreatur-modelle.json")) {
            if (in == null) {
                getLogger().warning(T.t("kreatur-modelle.json fehlt im Plugin: Fische und Insekten bleiben flach."));
                return Map.of();
            }
            Map<String, Kreaturmodell> m = Kreaturmodell.laden(new InputStreamReader(in, StandardCharsets.UTF_8));
            if (packs.active()) {
                List<String> pfade = new ArrayList<>();
                for (Kreaturmodell k : m.values()) {
                    for (String f : k.fassungen()) pfade.add(Kreaturmodell.paketPfad(k.modell(f)));
                }
                String fehlt = packs.ersteFehlende(pfade);
                if (fehlt != null) {
                    getLogger().warning(T.t("Im Ressourcenpaket fehlen die 3D-Tiere ({0}). Bitte dist/Pfotenhain-Java.zip neu in den Plugin-Ordner kopieren; bis dahin bleiben Fische und Insekten flach.", fehlt));
                    return Map.of();
                }
            }
            return m;
        } catch (IOException | IllegalArgumentException e) {
            getLogger().warning(T.t("Tiermodelle: {0}", e.getMessage()));
            return Map.of();
        }
    }

    /** Möbel aus moebel.yml mit den Modelldaten aus dem Plugin; jedes Möbel ist auch ein Gegenstand. */
    private MoebelKatalog ladeMoebel() {
        List<String> probleme = new ArrayList<>();
        MoebelKatalog k;
        try (InputStream in = getResource("moebel-modelle.json")) {
            if (in == null) {
                getLogger().warning(T.t("moebel-modelle.json fehlt im Plugin: Es gibt keine Möbel."));
                return MoebelKatalog.leer();
            }
            k = MoebelKatalog.laden(yaml("moebel.yml"), new InputStreamReader(in, StandardCharsets.UTF_8), probleme);
        } catch (IOException | RuntimeException e) {
            getLogger().warning(T.t("Möbel: {0}", e.getMessage()));
            return MoebelKatalog.leer();
        }
        for (Moebel m : k.alle()) {
            catalog.hinzufuegen(new ItemDef(m.id(), m.name(), m.genus(), ItemDef.Gruppe.MOEBEL, m.ankauf(), 16, m.text()), probleme);
        }
        probleme.forEach(p -> getLogger().warning(T.t("Möbel: {0}", p)));
        return k;
    }

    /** Elios Karte aus cafe.yml; nur Getränke, die es in items.yml unter "getraenke" gibt. */
    private Karte ladeKarte() {
        List<String> probleme = new ArrayList<>();
        Karte k = Karte.laden(yaml("cafe.yml"),
                id -> catalog.item(id).map(d -> d.gruppe() == ItemDef.Gruppe.GETRAENK).orElse(false), probleme);
        probleme.forEach(p -> getLogger().warning(T.t("Café: {0}", p)));
        return k;
    }

    /** Wirkt bei diesem Spieler gerade ein Getränk aus Elios Café mit dieser Wirkung? */
    private boolean wirkt(Player p, Wirkung w) {
        return cafe != null && cafe.wirkt(p, w);
    }

    private BewohnerKatalog ladeBewohner() {
        List<String> probleme = new ArrayList<>();
        BewohnerKatalog k = BewohnerKatalog.laden(yaml("bewohner.yml"), probleme);
        // Lieblingsmöbel: Gibt es sie, und passen sie in die Ecke der Häuschen? Sonst ziehen die Nachbarn ohne ein.
        if (moebelKatalog.groesse() > 0) k = k.lieblingsmoebelPruefen(moebelKatalog::alsLieblingsmoebel, probleme);
        probleme.forEach(p -> getLogger().warning(T.t("Bewohner: {0}", p)));
        return k;
    }

    private BriefVorlagen ladeBriefe() {
        List<String> probleme = new ArrayList<>();
        BriefVorlagen v = BriefVorlagen.laden(yaml("briefe.yml"), probleme);
        probleme.forEach(p -> getLogger().warning(T.t("Briefe: {0}", p)));
        return v;
    }

    private ProjektKatalog ladeProjekte() {
        List<String> probleme = new ArrayList<>();
        ProjektKatalog k = ProjektKatalog.laden(yaml("projekte.yml"), probleme);
        probleme.forEach(p -> getLogger().warning(T.t("Bauprojekte: {0}", p)));
        return ProjektService.pruefen(k, getLogger());
    }

    private Festkalender ladeFeste() {
        List<String> probleme = new ArrayList<>();
        Festkalender k = Festkalender.laden(yaml("feste.yml"), probleme);
        probleme.forEach(p -> getLogger().warning(T.t("Feste: {0}", p)));
        return k;
    }

    /** "mira" → "Mira" (Name aus npcs.yml). */
    private String figurName(String id) {
        return npcs.registry().get(id).map(NpcDefinition::name)
                .orElse(id.isEmpty() ? id : Character.toUpperCase(id.charAt(0)) + id.substring(1));
    }

    private Laden.Katalog ladeLaeden() {
        List<String> probleme = new ArrayList<>();
        Laden.Katalog k = Laden.Katalog.load(yaml("laden.yml"), id -> catalog.item(id).isPresent(), probleme);
        probleme.forEach(p -> getLogger().warning(T.t("Läden: {0}", p)));
        // Momos Möbelecke: jeden Tag andere Möbel aus moebel.yml (laden.yml darf sie überschreiben)
        if (moebelKatalog.groesse() == 0 || k.laeden().containsKey(MoebelService.LADEN)) return k;
        Map<String, Laden> mit = new LinkedHashMap<>(k.laeden());
        mit.put(MoebelService.LADEN, MoebelService.moebelecke(moebelKatalog));
        return new Laden.Katalog(Collections.unmodifiableMap(mit), k.ankauf());
    }

    /**
     * Legt die Geyser-Zuordnungen (Gegenstände, Möbel-Blöcke und Tapeten) in Geysers Ordner custom_mappings,
     * falls Geyser da ist, mit den Namen in der Sprache des Servers.
     */
    private void geyserZuordnung() {
        for (String ordner : List.of("Geyser-Spigot", "Geyser-Paper", "Geyser")) {
            Path geyser = getDataFolder().toPath().getParent().resolve(ordner);
            if (!Files.isDirectory(geyser)) continue;
            List<String> kopiert = new ArrayList<>();
            Map<String, String> namen = bedrockNamen();
            for (String datei : GEYSER) {
                Path ziel = geyser.resolve("custom_mappings").resolve(datei);
                try (InputStream in = getResource("geyser/" + datei)) {
                    if (in == null) continue;
                    byte[] neu = in.readAllBytes();
                    if (!namen.isEmpty()) {
                        neu = GeyserNamen.einsetzen(new String(neu, StandardCharsets.UTF_8), namen).getBytes(StandardCharsets.UTF_8);
                    }
                    if (Files.exists(ziel) && Arrays.equals(Files.readAllBytes(ziel), neu)) continue;
                    Files.createDirectories(ziel.getParent());
                    Path tmp = ziel.resolveSibling(datei + ".tmp");
                    Files.write(tmp, neu);
                    Files.move(tmp, ziel, StandardCopyOption.REPLACE_EXISTING);
                    kopiert.add(datei);
                } catch (IOException e) {
                    getLogger().warning(T.t("Konnte die Geyser-Zuordnung {0} nicht kopieren: {1}", datei, e.getMessage()));
                }
            }
            if (!kopiert.isEmpty()) {
                getLogger().info(T.t("Geyser-Zuordnung {0} nach {1} kopiert. Geyser einmal neu starten, damit Bedrock sie sieht.", String.join(T.t(" und "), kopiert), geyser.resolve("custom_mappings")));
            }
            return;
        }
    }

    /** Deutscher Name → englischer Name für die Geyser-Zuordnungen; leer, wenn der Server Deutsch spricht. */
    private Map<String, String> bedrockNamen() {
        if (!Sprache.englisch()) return Map.of();
        Map<String, String> namen = new HashMap<>(Map.of("Laterne", T.t("Laterne")));
        for (String datei : List.of("items.yml", "kreaturen.yml", "moebel.yml", "bewohner.yml")) {
            GeyserNamen.paare(eingebaut(datei), eingebaut(Uebersetzung.ORDNER + datei), namen);
        }
        return namen;
    }

    // ---- Dialog-Anbindung ---------------------------------------------------------------------------

    private Map<String, String> platzhalter(Player p) {
        Map<String, String> v = new HashMap<>();
        v.put("eicheln", Eicheln.format(geldbeutel.stand(p)));
        v.put("meine_stadt", staedte.stadt(p.getUniqueId()).map(Stadt::name).orElse(T.t("deiner Stadt")));
        var stand = staende.get(p);
        v.put("konto", Eicheln.format(stand.konto()));
        v.put("kredit", Eicheln.format(stand.kredit()));
        v.put("zinssatz", bank.zinssatz());
        v.putAll(post.platzhalter(p));
        long moebelBekannt = moebelKatalog.alle().stream().filter(m -> stand.kenntMoebel(m.id())).count();
        v.put("moebel_katalog", T.t("{0} von {1}", moebelBekannt, moebelKatalog.groesse()));
        if (imkerei != null) v.putAll(imkerei.platzhalter(p));
        if (schatz != null) v.putAll(schatz.platzhalter(p));
        if (atelier != null) v.putAll(atelier.platzhalter(p));
        if (cafe != null) v.putAll(cafe.platzhalter(p));
        if (insel != null) v.putAll(insel.platzhalter(p));
        if (wettbewerbe != null) v.putAll(wettbewerbe.platzhalter(p));
        if (naturtage != null) v.putAll(naturtage.platzhalter(p));
        if (club != null) v.putAll(club.platzhalter(p));
        if (muster != null) v.putAll(muster.platzhalter(p));
        if (rathaus != null) v.putAll(rathaus.platzhalter(p));
        return v;
    }

    /** Vor Gretas Ballon in der Lindengasse, mit Blick zu ihr: Hier geht es nach dem Ausflug weiter. */
    private Optional<Location> beiGreta() {
        if (gasse == null || !gasse.aktiv()) return Optional.empty();
        return Optional.of(gasse.vorFigur("greta", 2.5));
    }

    /** Startet einen Dialog mit einer Figur, samt Figur, falls sie in der Welt steht. */
    private void mitFigur(Player p, String dialogId, String npcId, Map<String, String> vars) {
        NpcDefinition npc = npcs.registry().get(npcId).orElse(null);
        Entity entity = npc == null ? null : npcs.entity(npc.id());
        if (entity != null && !entity.getWorld().equals(p.getWorld())) entity = null;
        // auf der Wolkeninsel spricht Gretas Kopie dort
        if (entity == null && npc != null) entity = npcs.kopieNahe(npc.id(), p.getLocation(), 48).orElse(null);
        dialogs.start(p, dialogId, npc, entity, vars);
    }

    private void nachVerkauf(Player p, long erloes) {
        Bukkit.getScheduler().runTask(this, () -> {
            if (p.isOnline() && !dialogs.inDialog(p)) {
                // Nach einem Kürbis-Chai schnuppert Kiko erst einmal
                String id = wirkt(p, Wirkung.ZIMT) ? "kiko.verkauft.zimt" : "kiko.verkauft";
                mitFigur(p, id, "kiko", Map.of("erloes", Eicheln.format(erloes)));
            }
        });
    }

    /** Nach einem Kauf im Laden: Möbel kommen in den Katalog. */
    private void nachKauf(Player p, Laden.Angebot a) {
        if (moebel != null && a.item() != null) moebelKatalog.moebel(a.item()).ifPresent(m -> moebel.entdecken(p, m));
    }

    /**
     * Gleich nach dem Bau der neuen Stadt: Umzugsgeschenk, Gießkanne, Tagebuch, die ersten Nachbarn und
     * Miras Brief. Zurück kommt der Empfang, wenn die Gründer:in mit dem Zug angekommen ist.
     */
    private Runnable nachGruendung(Player p, Stadt s) {
        long startgeld = umzugsgeschenk(p, s);
        gruendungsbaum.nachGruendung(p, s);
        // gleich mit der Stadt: die Obstwiese (Rathaus und Tafel bekommen ihren Platz trotzdem, siehe belegtUndGeplant)
        obst.anlegen(s);
        tagebuch.gruendung(p, s);
        bewohner.nachGruendung(p, s);
        post.nachGruendung(p, s);
        // erst ein Rundflug über die neue Stadt bis vor die Haustür, dann erzählt Mira, wie es weitergeht,
        // und danach kommt die Liste mit den ersten Schritten
        Runnable mira = () -> {
            if (p.isOnline()) {
                mitFigur(p, "mira.stadt.gegruendet", "mira",
                        Map.of("meine_stadt", s.name(), "startgeld", Eicheln.format(startgeld)));
                nachDialog(p, () -> ersteSchritte.beginnen(p));
            }
        };
        return () -> Bukkit.getScheduler().runTaskLater(this, () -> {
            if (p.isOnline()) rundfluege.stadt(p, s, mira);
        }, 30L);
    }

    /**
     * Legt das Umzugsgeschenk (config.yml: staedte.umzugsgeschenk) in ein Lagerfass im neuen Haus, stellt
     * die ersten Möbel auf und steckt das Startgeld in den Geldbeutel. Was nicht ins Fass passt, bekommt der
     * Spieler direkt.
     *
     * @return das ausgezahlte Startgeld
     */
    private long umzugsgeschenk(Player p, Stadt s) {
        ConfigurationSection c = getConfig().getConfigurationSection("staedte.umzugsgeschenk");
        if (c == null) return 0;
        ersteMoebel(s, c.getStringList("moebel"));
        Inventory truhe = staedte.truhe(s).orElse(null);
        for (String eintrag : c.getStringList("gegenstaende")) {
            ItemStack st = geschenk(eintrag);
            if (st == null) {
                getLogger().warning(T.t("staedte.umzugsgeschenk: unbekannter Gegenstand \"{0}\"", eintrag));
                continue;
            }
            if (truhe == null) geben(p, st);
            else truhe.addItem(st).values().forEach(rest -> geben(p, rest));
        }
        long startgeld = Math.max(0, c.getLong("eicheln", 0));
        geldbeutel.geben(p, startgeld);
        return startgeld;
    }

    /**
     * Die ersten Möbel im neuen Haus, geschrieben wie die Zimmer in bewohner.yml: "werkbank 3 1 -2 1", mit der
     * Lage ab der Zimmermitte. Sie gehören der Gründer:in und lassen sich einpacken wie alle anderen.
     */
    private void ersteMoebel(Stadt s, List<String> eintraege) {
        if (moebel == null || s.innenStufe() == null) return;
        int[] m = staedte.hausMitte(s);
        List<MoebelService.NachbarStueck> soll = new ArrayList<>();
        for (String eintrag : eintraege) {
            Optional<Zimmerstueck> z = Zimmerstueck.lesen(eintrag).filter(x -> moebelKatalog.moebel(x.moebel()).isPresent());
            if (z.isEmpty()) {
                getLogger().warning(T.t("staedte.umzugsgeschenk: unbekannter Gegenstand \"{0}\"", eintrag));
                continue;
            }
            soll.add(new MoebelService.NachbarStueck(z.get().moebel(), m[0] + z.get().x(), Raumplan.Y + z.get().y(),
                    m[1] + z.get().z(), z.get().drehung()));
        }
        moebel.ausstatten(s, soll);
    }

    /** "netz", "FISHING_ROD" oder "bread 8": erst Pfotenhain-Gegenstände, dann Minecraft-Materialien. */
    private ItemStack geschenk(String eintrag) {
        String[] t = eintrag.trim().split("\\s+");
        if (t.length == 0 || t[0].isEmpty()) return null;
        int menge = 1;
        if (t.length > 1) {
            try {
                menge = Math.max(1, Math.min(64, Integer.parseInt(t[1])));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        if (catalog.item(t[0]).isPresent()) return items.create(t[0], menge);
        Material m = Material.matchMaterial(t[0]);
        return m == null || !m.isItem() || m.isAir() ? null : new ItemStack(m, menge);
    }

    /** Führt etwas aus, sobald der Spieler sein Gespräch beendet hat (z. B. Reisen nach "Bis bald!"). */
    private void nachDialog(Player p, Runnable r) {
        new org.bukkit.scheduler.BukkitRunnable() {
            int runden;

            @Override
            public void run() {
                if (!p.isOnline() || ++runden > 24 * 60 * 2) {
                    cancel();
                } else if (!dialogs.inDialog(p)) {
                    cancel();
                    r.run();
                }
            }
        }.runTaskTimer(this, 2L, 5L);
    }

    private void extraAction(Player p, String action) {
        int doppelpunkt = action.indexOf(':');
        String art = doppelpunkt < 0 ? action : action.substring(0, doppelpunkt);
        String arg = doppelpunkt < 0 ? "" : action.substring(doppelpunkt + 1).trim();
        String[] teile = arg.isEmpty() ? new String[0] : arg.split("\\s+");
        switch (art) {
            case "musik" -> musikAktion(p, teile);
            case "befehl" -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), arg.replace("{spieler}", p.getName()));
            case "laden" -> {
                dialogs.end(p, true);
                if (teile.length >= 1 && teile[0].equals("verkaufen")) {
                    Bukkit.getScheduler().runTask(this, () -> laeden.verkaufen(p));
                } else if (teile.length >= 2 && teile[0].equals("kaufen")) {
                    Bukkit.getScheduler().runTask(this, () -> laeden.kaufen(p, teile[1]));
                } else {
                    getLogger().warning(T.t("Dialog-Aktion laden: erwartet \"verkaufen\" oder \"kaufen <laden>\": {0}", action));
                }
            }
            case "museum" -> {
                switch (teile.length == 0 ? "" : teile[0]) {
                    case "spenden" -> museum.spenden(p);
                    case "bestimmen" -> museum.bestimmen(p);
                    case "stand" -> museum.stand(p);
                    case "sammlung" -> {
                        dialogs.end(p, true);
                        Bukkit.getScheduler().runTask(this, () -> museum.sammlung(p, ItemDef.Gruppe.FISCH));
                    }
                    default -> getLogger().warning(T.t("Dialog-Aktion museum: unbekannt: {0}", action));
                }
            }
            case "stadt" -> {
                switch (teile.length == 0 ? "" : teile[0]) {
                    case "pruefen" -> dialogs.redirect(p, staedte.hindernis(p).isPresent() ? "mira.stadt.aus"
                            : staedte.stadt(p.getUniqueId()).isPresent() ? "mira.stadt.da" : "mira.stadt.keine");
                    case "angebot" -> {
                        if (staedte.hindernis(p).isEmpty() && staedte.stadt(p.getUniqueId()).isEmpty()) dialogs.redirect(p, "mira.stadt.angebot");
                    }
                    case "gruenden" -> nachDialog(p, () -> stadtwahl.starten(p));
                    case "heim" -> nachDialog(p, () -> staedte.heim(p));
                    // "dorf" ist der alte Name aus 1.0 (eigene Dialoge können ihn noch haben)
                    case "lindengasse", "dorf" -> nachDialog(p, () -> staedte.inDieGasse(p));
                    case "reise" -> nachDialog(p, () -> staedte.reiseMenue(p));
                    case "bericht" -> staedte.stadt(p.getUniqueId()).ifPresent(s -> {
                        // Mira kommentiert den letzten Stadtbericht (noch keiner: weiter wie in der Antwort)
                        Stadtbericht b = s.gemeinde().bericht();
                        if (b == null) return;
                        dialogs.setVar(p, "pfoten", String.valueOf(b.pfoten()));
                        dialogs.setVar(p, "baeume", String.valueOf(b.baeume()));
                        dialogs.setVar(p, "blumen", String.valueOf(b.blumen()));
                        dialogs.setVar(p, "treibgut", String.valueOf(b.treibgut()));
                        dialogs.setVar(p, "bauwerke", String.valueOf(b.bauwerke()));
                        dialogs.redirect(p, BERICHT.get(Math.max(1, Math.min(5, b.pfoten())) - 1));
                    });
                    case "tipp" -> staedte.stadt(p.getUniqueId()).map(s -> s.gemeinde().bericht())
                            .filter(b -> b.pfoten() < Stadtbericht.MAX_PFOTEN)
                            .ifPresent(b -> dialogs.redirect(p, TIPP.get(b.schwaechste())));
                    case "charta", "mappe", "projekte" -> staedte.stadt(p.getUniqueId()).ifPresent(s -> {
                        dialogs.end(p, true);
                        Bukkit.getScheduler().runTask(this, () -> {
                            if (!p.isOnline()) return;
                            switch (teile[0]) {
                                case "charta" -> tafel.charta(p, s);
                                case "projekte" -> projekte.katalogMenue(p, s);
                                default -> tafel.mappe(p, s);
                            }
                        });
                    });
                    case "nachbarn" -> staedte.stadt(p.getUniqueId()).ifPresent(s -> {
                        // Mira stellt nach dem Gründen die ersten Nachbarn vor (falls schon welche da sind)
                        List<String> namen = s.nachbarn().stream()
                                .flatMap(n -> bewohner.katalog().bewohner(n.id()).stream())
                                .map(b -> b.name()).toList();
                        if (!namen.isEmpty()) {
                            dialogs.setVar(p, "neue_nachbarn", BewohnerKatalog.aufzaehlung(namen));
                            dialogs.redirect(p, "mira.stadt.nachbarn");
                        }
                    });
                    default -> getLogger().warning(T.t("Dialog-Aktion stadt: unbekannt: {0}", action));
                }
            }
            case "item" -> {
                if (teile.length == 0 || catalog.item(teile[0]).isEmpty()) {
                    getLogger().warning(T.t("Dialog-Aktion item: unbekannter Gegenstand in {0}", action));
                    return;
                }
                int menge = teile.length > 1 ? Math.max(1, Math.min(64, Integer.parseInt(teile[1]))) : 1;
                geben(p, items.create(teile[0], menge));
            }
            case "bewohner" -> bewohner.aktion(p, arg);
            case "rathaus" -> rathaus.aktion(p, arg);
            case "haus" -> haus.aktion(p, arg);
            case "imkerei" -> imkerei.aktion(p, arg);
            case "schatz" -> schatz.aktion(p, arg);
            case "atelier" -> atelier.aktion(p, arg);
            case "cafe" -> cafe.aktion(p, arg);
            case "insel" -> insel.aktion(p, arg);
            case "wettbewerb" -> wettbewerbe.aktion(p, arg);
            case "naturtag" -> naturtage.aktion(p, arg);
            case "club" -> club.aktion(p, arg);
            case "muster" -> muster.aktion(p, arg);
            case "bank" -> bank.aktion(p, arg);
            case "post" -> post.aktion(p, arg);
            case "moebel" -> {
                if (teile.length >= 1 && teile[0].equals("katalog")) {
                    dialogs.end(p, true);
                    Bukkit.getScheduler().runTask(this, () -> {
                        if (p.isOnline()) moebelMenue.oeffnen(p);
                    });
                } else {
                    getLogger().warning(T.t("Dialog-Aktion moebel: erwartet \"katalog\": {0}", action));
                }
            }
            case "eicheln" -> {
                try {
                    geldbeutel.geben(p, Long.parseLong(arg));
                } catch (NumberFormatException e) {
                    getLogger().warning(T.t("Dialog-Aktion eicheln: keine Zahl in {0}", action));
                }
            }
            default -> getLogger().warning(T.t("Unbekannte Dialog-Aktion: {0}", action));
        }
    }

    private void musikAktion(Player p, String[] arg) {
        String id = arg.length == 0 ? "" : arg[0];
        if (id.isEmpty() || id.equals("auto")) {
            music.force(p, null);
        } else if (music.titel(id).isEmpty()) { // ein Stück oder eine Reihe wie "club"
            getLogger().warning(T.t("Dialog-Aktion: unbekanntes Musikstück {0}", id));
        } else if (arg.length > 1 && arg[1].equals("dauerhaft")) {
            music.force(p, id);
        } else {
            music.playOnce(p, id);
        }
    }

    /** Gibt einen Gegenstand; was nicht ins Inventar passt, fällt vor die Füße. */
    public void geben(Player p, ItemStack st) {
        auffrischer.auffrischen(st); // Geschenke können lange in einem Brief gelegen haben
        p.getInventory().addItem(st).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
    }

    private boolean eigeneFigur(Entity e) {
        return npcs.npcOf(e).isPresent() || insekten.istInsekt(e) || tiere.istErsatz(e) || angel.istAngelbild(e)
                || wasserFische.istWasserfisch(e)
                || fossilien.istGrabstelle(e)
                || bewohner.istBewohner(e)
                || berichte.istTreibgut(e) || (moebel != null && moebel.istMoebel(e)) || (obst != null && obst.istFrucht(e));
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
        einstellungenSpeichern();
        neuLaden(() -> { });
    }

    /** Speichert einen würfelförmigen Ort um eine Position in config.yml und lädt neu. */
    public void savePlace(String id, Location center, int radius, String musicId) {
        String base = "orte." + id + ".";
        getConfig().set(base + "welt", center.getWorld().getName());
        getConfig().set(base + "min", List.of(center.getBlockX() - radius, center.getBlockY() - radius, center.getBlockZ() - radius));
        getConfig().set(base + "max", List.of(center.getBlockX() + radius, center.getBlockY() + radius, center.getBlockZ() + radius));
        getConfig().set(base + "musik", musicId);
        einstellungenSpeichern();
        neuLaden(() -> { });
    }

    /** Steckt ein Tippfehler in config.yml, gelten gerade die Standardwerte: Dann bleibt die Datei vorher als Kopie liegen. */
    private void einstellungenSpeichern() {
        Standdatei.versuchen(new File(getDataFolder(), "config.yml"), getLogger());
        saveConfig();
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

    /** Beim Weltwechsel stoppt der Client alle Klänge: Musik und Ambiente beginnen kurz darauf neu. */
    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent e) {
        music.weltwechsel(e.getPlayer());
        ambience.weltwechsel(e.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        // erst nach der Wiederbelebung (dann gibt es die neue Spielfigur auf dem Client)
        Bukkit.getScheduler().runTask(this, () -> {
            if (!p.isOnline()) return;
            music.weltwechsel(p);
            ambience.weltwechsel(p);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        music.forget(e.getPlayer());
        ambience.forget(e.getPlayer());
        packs.forget(e.getPlayer());
        Titel.vergessen(e.getPlayer());
    }

    private void scheduleWelcome(Player p) {
        if (config.welcomeDialog().isBlank() || prefs.flag(p, "willkommen")) return;
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!p.isOnline() || dialogs.inDialog(p) || prefs.flag(p, "willkommen") || kamerafahrt.faehrt(p) || zug.faehrt(p)) return;
            var npc = npcs.registry().get(config.welcomeNpc()).orElse(null);
            Runnable begruessen = () -> {
                if (!p.isOnline() || dialogs.inDialog(p) || prefs.flag(p, "willkommen")) return;
                Entity entity = npc == null ? null : npcs.entity(npc.id());
                if (dialogs.start(p, config.welcomeDialog(), npc, entity)) {
                    prefs.flag(p, "willkommen", true);
                }
            };
            // beim allerersten Besuch zuerst ein Rundflug über die Lindengasse, der vor der Figur am Bahnhof endet
            if (npc != null && !prefs.flag(p, "rundflug.gasse")) {
                prefs.flag(p, "rundflug.gasse", true);
                rundfluege.gasse(p, npc.id(), npc.name(), begruessen);
            } else {
                begruessen.run();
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

    public ItemCatalog catalog() {
        return catalog;
    }

    public ItemFactory items() {
        return items;
    }

    public Geldbeutel geldbeutel() {
        return geldbeutel;
    }

    public LadenService laeden() {
        return laeden;
    }

    public StadtService staedte() {
        return staedte;
    }

    public LindengasseService gasse() {
        return gasse;
    }

    public MuseumService museum() {
        return museum;
    }

    public WettbewerbService wettbewerbe() {
        return wettbewerbe;
    }

    public NaturtagService naturtage() {
        return naturtage;
    }

    public ClubService club() {
        return club;
    }

    public MusterService muster() {
        return muster;
    }

    public MeldeService melden() {
        return melden;
    }

    public TagebuchService tagebuch() {
        return tagebuch;
    }

    public BewohnerService bewohner() {
        return bewohner;
    }

    public SpielstandService staende() {
        return staende;
    }

    public HausService haus() {
        return haus;
    }

    public BankService bank() {
        return bank;
    }

    public PostService post() {
        return post;
    }

    public FestService feste() {
        return feste;
    }

    public ProjektService projekte() {
        return projekte;
    }

    public TafelService tafel() {
        return tafel;
    }

    public RathausService rathaus() {
        return rathaus;
    }

    public dev.pfotenhain.stadt.Stadtwahl stadtwahl() {
        return stadtwahl;
    }

    public BerichtService berichte() {
        return berichte;
    }

    public MoebelService moebel() {
        return moebel;
    }

    public MoebelMenue moebelMenue() {
        return moebelMenue;
    }

    public WolkeninselService insel() {
        return insel;
    }

    public CafeService cafe() {
        return cafe;
    }

    public Optional<Stadt> stadt(Player p) {
        return staedte.stadt(p.getUniqueId());
    }

    /** Was einem Nachbarn beim Hausbesuch besonders gefällt. */
    private static Hausbewertung.Geschmack geschmack(Bewohner b) {
        return new Hausbewertung.Geschmack(b.moebel(), b.charakter().einrichtung());
    }
}
