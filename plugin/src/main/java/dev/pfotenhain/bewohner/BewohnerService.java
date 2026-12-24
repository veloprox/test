package dev.pfotenhain.bewohner;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.gemeinde.Charta;
import dev.pfotenhain.gemeinde.Stadtbericht;
import dev.pfotenhain.haus.Hausbewertung;
import dev.pfotenhain.haus.Hausrundgang;
import dev.pfotenhain.haus.Innenweg;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.klang.SoundCatalog;
import dev.pfotenhain.moebel.Einrichtung;
import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.natur.Verfuegbarkeit;
import dev.pfotenhain.npc.NpcDefinition;
import dev.pfotenhain.spieler.PlayerPrefs;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.Nachbarzimmer;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout.Punkt;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.stadt.Wege;
import dev.pfotenhain.stadt.Wiederaufbau;
import dev.pfotenhain.tagebuch.Erlebnis;
import dev.pfotenhain.tagebuch.Notiz;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import dev.pfotenhain.zeit.GameClock;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.TimeService;
import dev.pfotenhain.zeit.WeatherForecast;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.profile.PlayerTextures;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Die Nachbarn in den Städten der Spieler: Sie ziehen ein, bekommen ein Häuschen, spazieren
 * tagsüber durch die Stadt, schlafen nachts zu Hause, plaudern, freuen sich über Geschenke,
 * haben Wünsche und werden mit der Zeit gute Freunde.
 *
 * <p>Eine Stadt lebt nur, solange jemand darin ist. Die Figuren sind Mannequins, die nicht
 * gespeichert werden; ihre Wege kommen aus dem Stadtplan ({@link Wege}). Was Spieler gebaut
 * haben, merken sie unterwegs und gehen außen herum.
 */
public final class BewohnerService implements Runnable {

    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor GEDANKE = TextColor.color(0xF3E6CC);
    /** Nach so vielen Ticks ohne Besuch schläft eine Stadt ein (Figuren verschwinden). */
    private static final long LEERE = 600;
    /** Wie lange ein Hindernis aus der Welt gemerkt wird (Ticks). */
    private static final long HINDERNIS_DAUER = 20L * 60 * 5;

    private enum Zustand { DAHEIM, STEHT, GEHT, BESUCH, TUER }

    /** Was im Zimmer am Ende eines Wegs passiert. */
    private enum Innenziel { STEHEN, BETT, TUER }

    private enum Ziel { HEIM, PAUSE, ORT, BESUCH }

    /** Durch die Haustür: so viele Ticks im Rahmen stehen, dann so viele für den Schritt hinaus oder hinein. */
    private static final int TUER_WARTEN = 5;
    private static final int TUER_GEHEN = 12;
    /** Die Karte, mit der man Nachbarn zu sich nach Hause einlädt (items.yml). */
    public static final String EINLADUNGSKARTE = "einladungskarte";
    /** Ab dieser Freundschaftsstufe („Freunde“) kommt ein Nachbar zu Besuch. */
    public static final int BESUCH_STUFE = 2;
    /** Freundschaftspunkte für einen Besuch (bei 4 oder 5 Pfoten einer mehr). */
    public static final int BESUCH_FREUNDSCHAFT = 2;
    /** So lange wartet ein Gast drinnen auf die Gründer:in (und später aufs Urteil-Sagen). */
    private static final long BESUCH_WARTEN = 20L * 60 * 3;
    /** Merkzettel im Spielstand: Tag der letzten Einladung, letzte und beste Pfoten, Zahl der Besuche, letzter Gast. */
    public static final String BESUCH_TAG = "hausbesuch.tag";
    public static final String BESUCH_PFOTEN = "hausbesuch.pfoten";
    public static final String BESUCH_BESTE = "hausbesuch.beste";
    public static final String BESUCH_ANZAHL = "hausbesuch.anzahl";
    public static final String BESUCH_GAST = "hausbesuch.gast";
    /** Merkzettel im Spielstand: an welchem Tag zuletzt an Geburtstage der Nachbarn erinnert wurde. */
    private static final String GEBURTSTAG_ERINNERT = "geburtstage.erinnert";

    private final Plugin plugin;
    private final Logger log;
    private final StadtService staedte;
    private final DialogEngine dialogs;
    private final TimeService zeit;
    private final SpielstandService staende;
    private final Geldbeutel geld;
    private Notiz tagebuch = Notiz.KEINE;
    private final ItemFactory items;
    private final ItemCatalog catalog;
    private final PlayerPrefs prefs;
    private final SoundCatalog sounds;
    private final BewohnerKatalog katalog;
    private final BiConsumer<Player, ItemStack> geben;
    private final boolean sued;
    private final boolean aktiv;
    private final int start;
    private final int hoechstens;
    private final int einzugAlleTage;
    private final boolean umzugAktiv;
    private final int umzugAbTagen;
    private final int umzugPause;
    private final int umzugChance;
    private final int umzugBleiben;
    private final NamespacedKey tag;
    private final Map<UUID, Leben> leben = new HashMap<>();
    /** Mit wem ein Spieler gerade spricht. */
    private final Map<UUID, Figur> gespraech = new HashMap<>();
    /** Wie viele Häuschen pro Stadt gerade gebaut werden (so lange zieht niemand Neues ein). */
    private final Map<UUID, Integer> imUmzug = new HashMap<>();
    /** Nachbarn (Besitzer/ID), deren Häuschen gerade ein Zimmer bekommt. */
    private final Set<String> imUmbau = new HashSet<>();
    /** Wortvorschläge, die ein Nachbar einem Spieler gerade gemacht hat. */
    private final Map<UUID, List<String>> vorschlaege = new HashMap<>();
    /** „Darüber muss ich nachdenken“: heute nicht noch einmal fragen ("spieler|nachbar" → Tag). */
    private final Map<String, LocalDate> bedenkzeit = new HashMap<>();
    private long tick;
    private GeschenkFolge nachGeschenk = (p, b, r) -> { };
    /** Was niemand als Geschenk annimmt, obwohl es kein Pfotenhain-Gegenstand ist (das Tagebuch). */
    private Predicate<ItemStack> eigenes = st -> false;
    private UmzugsPost umzugsPost = new UmzugsPost() {
        @Override
        public void abschied(Stadt alt, Bewohner b) {
        }

        @Override
        public void postkarte(Stadt alt, Bewohner b, Stadt neu) {
        }
    };
    private Zimmermoebel zimmermoebel = new Zimmermoebel() {
        @Override
        public boolean aufstellen(Stadt s, int grundstueck, Bewohner b) {
            return true;
        }

        @Override
        public void abbauen(Stadt s, String nachbar) {
        }

        @Override
        public boolean licht(Stadt s, Bewohner b, boolean an) {
            return true;
        }

        @Override
        public int fensterlicht(Bewohner b) {
            return 0;
        }

        @Override
        public boolean imWeg(int x, int y, int z) {
            return false;
        }
    };
    /** Laternenfest: Alle tragen eine Laterne und treffen sich gern auf dem Platz. */
    private java.util.function.BooleanSupplier laternen = () -> false;
    /** Das Haus der Stadt für Besuche (ohne: niemand kommt zu Besuch). */
    private Gastgeber gastgeber;
    private java.util.function.Predicate<Player> plauderlaune = x -> false;

    /** Was nach einem Geschenk an einen Nachbarn passiert (z. B. manchmal ein Dankesbrief). */
    @FunctionalInterface
    public interface GeschenkFolge {
        void nachGeschenk(Player p, Bewohner b, Geschmack.Reaktion r);
    }

    /** Post rund um Umzüge: ein Abschiedsbrief an die Gründer:in und später eine Postkarte vom neuen Zuhause. */
    public interface UmzugsPost {
        void abschied(Stadt alt, Bewohner b);

        void postkarte(Stadt alt, Bewohner b, Stadt neu);
    }

    /** Die Möbel im Zimmer eines Nachbarn, samt Lieblingsmöbel (stellt der Möbeldienst auf und ab). */
    public interface Zimmermoebel {
        /** Richtet das Zimmer ein: Was fehlt, kommt dazu. Darf oft aufgerufen werden. @return ob alles steht */
        boolean aufstellen(Stadt s, int grundstueck, Bewohner b);

        /** Räumt alles weg, was diesem Nachbarn gehört (auch wenn er in bewohner.yml fehlt). */
        void abbauen(Stadt s, String nachbar);

        /** Lampen an oder aus. @return false, wenn es später noch einmal versucht werden soll */
        boolean licht(Stadt s, Bewohner b, boolean an);

        /** Wie hell die Fenster draußen leuchten, wenn im Zimmer alle Lampen brennen (siehe Fensterlicht). */
        int fensterlicht(Bewohner b);

        /** Steht an dieser Stelle (Weltblock) ein Möbel, an dem man nicht vorbeikommt? Teppiche zählen nicht. */
        boolean imWeg(int x, int y, int z);
    }

    /** Das Haus einer Stadt, wenn ein Nachbar zu Besuch kommt (stellt das Plugin aus Haus und Möbeln bereit). */
    public interface Gastgeber {
        /** Ist der Spieler gerade in den Innenräumen dieser Stadt? */
        boolean drinnen(Player p, Stadt s);

        /** Wo man drinnen ankommt; leer, wenn die Stadt noch kein Haus hat. */
        Optional<Location> eingang(Stadt s);

        /** Rundgang und Urteil eines Gastes, der bei {@code start} steht. */
        Optional<Hausrundgang.Rundgang> rundgang(Stadt s, Bewohner b, Location start);

        /** Nach dem Urteil (z. B. fürs Tagebuch). */
        default void nachBesuch(Player p, Stadt s, Bewohner b, Hausbewertung.Ergebnis urteil) {
        }
    }

    public BewohnerService(Plugin plugin, StadtService staedte, DialogEngine dialogs, TimeService zeit,
                           SpielstandService staende, Geldbeutel geld, ItemFactory items, PlayerPrefs prefs,
                           SoundCatalog sounds, BewohnerKatalog katalog, BiConsumer<Player, ItemStack> geben,
                           boolean sued) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.staedte = staedte;
        this.dialogs = dialogs;
        this.zeit = zeit;
        this.staende = staende;
        this.geld = geld;
        this.items = items;
        this.catalog = items.catalog();
        this.prefs = prefs;
        this.sounds = sounds;
        this.katalog = katalog;
        this.geben = geben;
        this.sued = sued;
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("bewohner");
        this.aktiv = c == null || c.getBoolean("aktiv", true);
        this.hoechstens = Math.max(0, Math.min(StadtLayout.GRUNDSTUECKE, c == null ? 6 : c.getInt("hoechstens", 6)));
        this.start = Math.max(0, Math.min(hoechstens, c == null ? 3 : c.getInt("start", 3)));
        this.einzugAlleTage = Math.max(0, c == null ? 2 : c.getInt("einzug-alle-tage", 2));
        ConfigurationSection u = c == null ? null : c.getConfigurationSection("umzug");
        this.umzugAktiv = u == null || u.getBoolean("aktiv", true);
        this.umzugAbTagen = Math.max(1, u == null ? 14 : u.getInt("ab-tagen", 14));
        this.umzugPause = Math.max(1, u == null ? 10 : u.getInt("pause-tage", 10));
        this.umzugChance = Math.max(0, Math.min(100, u == null ? 25 : u.getInt("chance", 25)));
        this.umzugBleiben = Math.max(1, u == null ? 30 : u.getInt("bleiben-tage", 30));
        this.tag = new NamespacedKey(plugin, "bewohner");
        for (Charakter ch : katalog.charaktere().values()) {
            try {
                Bukkit.createBlockData(ch.hobby());
            } catch (IllegalArgumentException e) {
                log.warning(T.t("bewohner.yml: charaktere.{0}.hobby ist kein gültiger Block: {1}", ch.id(), ch.hobby()));
            }
        }
    }

    public BewohnerKatalog katalog() {
        return katalog;
    }

    public void nachGeschenk(GeschenkFolge f) {
        this.nachGeschenk = f;
    }

    /** Diese Gegenstände behält jede:r selbst: Die Nachbarn lehnen sie als Geschenk freundlich ab. */
    public void eigenes(Predicate<ItemStack> eigenes) {
        this.eigenes = eigenes;
    }

    /** Was hier passiert, kommt ins Tagebuch. */
    public void tagebuch(Notiz tagebuch) {
        this.tagebuch = tagebuch == null ? Notiz.KEINE : tagebuch;
    }

    /** Ab jetzt können Nachbarn zu Besuch kommen. */
    public void gastgeber(Gastgeber g) {
        this.gastgeber = g;
    }

    /** Ob gerade Laternenfest ist (dann tragen alle eine Laterne und gehen gern zum Platz). */
    public void laternen(java.util.function.BooleanSupplier s) {
        this.laternen = s;
    }

    public void umzugsPost(UmzugsPost p) {
        this.umzugsPost = p;
    }

    public void zimmermoebel(Zimmermoebel m) {
        this.zimmermoebel = m;
    }

    /** Wer gerade in Plauderlaune ist (Lindenblütentee aus dem Café): Das erste Gespräch bringt mehr. */
    public void plauderlaune(java.util.function.Predicate<Player> p) {
        this.plauderlaune = p == null ? x -> false : p;
    }

    /** Das Lieblingswort eines Nachbarn in dieser Stadt: beigebracht oder das eigene. */
    public static String spruch(Stadt s, Bewohner b) {
        return s == null ? b.spruch() : s.nachbar(b.id()).map(Stadt.Nachbar::spruch).orElse(b.spruch());
    }

    // ---- Einzug -------------------------------------------------------------------------------------

    /** Gleich nach der Gründung ziehen die ersten Nachbarn ein. */
    public void nachGruendung(Player p, Stadt s) {
        if (!aktiv || !staedte.aktiv()) return;
        List<Bewohner> neu = einziehen(s, Math.max(0, start - s.nachbarn().size()), null);
        neu.forEach(b -> log.info(T.t("{0} zieht nach {1}.", b.name(), s.name())));
        if (!neu.isEmpty()) {
            tagebuch.erlebt(p, Erlebnis.EINZUG, T.t("{0} gleich mit eingezogen.", (BewohnerKatalog.aufzaehlung(neu.stream().map(Bewohner::name).toList())
                    + (neu.size() == 1 ? T.t(" ist") : T.t(" sind")))));
        }
    }

    /**
     * Ist der Besitzer in seiner Stadt, zieht ab und zu jemand Neues ein: bis zur Startzahl sofort,
     * danach alle {@code einzug-alle-tage} Tage einer, bis die Grundstücke voll sind.
     */
    private void einzugPruefen(Stadt s, Player besitzer) {
        if (!aktiv || imUmzug.containsKey(s.besitzer())) return;
        LocalDate heute = zeit.moment(zeit.clock().now()).gameDay();
        auszuegeErledigen(s, besitzer, heute);
        umzugsfrage(s, besitzer, heute);
        int anzahl = s.nachbarn().size();
        int platz = Math.min(hoechstens, staedte.layout(s).grundstuecke().size());
        if (anzahl >= platz) return;
        int neu;
        if (anzahl < start && s.letzterAuszug() == null) {
            neu = start - anzahl;
        } else {
            LocalDate zuletzt = s.letzterEinzug();
            if (zuletzt != null && ChronoUnit.DAYS.between(zuletzt, heute) < einzugAlleTage) return;
            // Nach einem Auszug dauert es ein bisschen, bis jemand Neues kommt
            LocalDate weg = s.letzterAuszug();
            if (weg != null && ChronoUnit.DAYS.between(weg, heute) < Math.max(1, einzugAlleTage)) return;
            neu = 1;
        }
        List<Bewohner> eingezogen = einziehen(s, neu, null);
        if (eingezogen.isEmpty()) return;
        String namen = BewohnerKatalog.aufzaehlung(eingezogen.stream().map(b -> b.name() + " (" + b.art() + ")").toList());
        Titel.danach(besitzer, Title.title(Component.text(T.t("Neu in {0}!", s.name()), AKZENT),
                Component.text(T.t("{0} eingezogen.", (namen + (eingezogen.size() == 1 ? T.t(" ist") : T.t(" sind")))), SANFT),
                Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(4), Duration.ofMillis(800))), () -> {
            besitzer.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(T.t("{0} jetzt in deiner Stadt. Sag doch mal Hallo!", (namen
                    + (eingezogen.size() == 1 ? T.t(" wohnt") : T.t(" wohnen")))), SANFT)));
            sounds.find("jingle.willkommen").ifPresent(k -> besitzer.playSound(k.sound(Sound.Source.RECORD, 0.9f, 1f), Sound.Emitter.self()));
        });
        tagebuch.erlebt(besitzer, Erlebnis.EINZUG, T.t("Neu in der Nachbarschaft: {0}.", BewohnerKatalog.aufzaehlung(eingezogen.stream().map(Bewohner::name).toList())));
    }

    /**
     * Die Zimmer der Nachbarn: Wer noch im kleinen Häuschen von früher wohnt, bekommt sein Zimmer; in
     * den anderen kommt, was fehlt, wieder an seinen Platz. Was Nachbarn gehört, die hier nicht mehr
     * wohnen, wird weggeräumt. Nicht, solange in der Stadt gerade gebaut wird (Einzug).
     */
    private void zimmerPruefen(Leben l) {
        Stadt s = l.stadt;
        if (imUmzug.containsKey(s.besitzer())) return;
        Set<String> da = new HashSet<>();
        int grundstuecke = l.layout.grundstuecke().size();
        for (Stadt.Nachbar n : s.nachbarn()) {
            da.add(n.id());
            if (n.grundstueck() >= grundstuecke) continue;
            Optional<Bewohner> b = katalog.bewohner(n.id());
            if (b.isEmpty()) continue;
            if (n.zimmer() < Nachbarzimmer.FASSUNG) {
                umbauen(s, n, b.get());
                continue;
            }
            zimmermoebel.aufstellen(s, n.grundstueck(), b.get());
            l.figur(n.id()).ifPresent(f -> f.licht = null); // neue Lampen gleich richtig schalten
        }
        s.einrichtung().alle().stream().map(Einrichtung.Stueck::nachbar).filter(id -> id != null && !da.contains(id))
                .distinct().forEach(id -> zimmermoebel.abbauen(s, id));
    }

    /**
     * Ein Nachbar aus der Zeit vor den Zimmern (oder mit einem älteren Zimmer) zieht innen um: Häuschen
     * und Zimmer werden neu gebaut, die Möbel kommen hinein, und wer daheim ist, steht dann im Zimmer.
     */
    private void umbauen(Stadt s, Stadt.Nachbar n, Bewohner b) {
        String k = s.besitzer() + "/" + n.id();
        if (!imUmbau.add(k)) return;
        int g = n.grundstueck();
        staedte.grundstueckLaden(s, g).thenRun(() -> {
            Optional<Stadt.Nachbar> jetzt = s.nachbar(n.id());
            if (jetzt.isEmpty() || jetzt.get().grundstueck() != g || jetzt.get().zimmer() >= Nachbarzimmer.FASSUNG) return;
            hausNeu(s, g, b);
        }).whenComplete((v, fehler) -> {
            imUmbau.remove(k);
            if (fehler != null) log.warning(T.t("Das Häuschen von {0} ließ sich nicht bauen: {1}", b.name(), fehler.getMessage()));
        });
    }

    /** Setzt Häuschen, Zimmer und Möbel eines Nachbarn neu (Chunks müssen geladen sein). */
    private void hausNeu(Stadt s, int g, Bewohner b) {
        zimmermoebel.abbauen(s, b.id());
        staedte.nachbarHausSetzen(s, g, werte(b), b.name());
        zimmerSteht(s, g, b);
    }

    /**
     * Häuschen und Zimmer der Nachbarn, wie sie stehen sollen (für den Wiederaufbau). Wer noch gar kein
     * Zimmer hat, bekommt es von {@link #zimmerPruefen}.
     */
    public List<Wiederaufbau.Bau> bauten(Stadt s) {
        List<Wiederaufbau.Bau> out = new ArrayList<>();
        int grundstuecke = staedte.layout(s).grundstuecke().size();
        for (Stadt.Nachbar n : s.nachbarn()) {
            int g = n.grundstueck();
            if (g >= grundstuecke || n.zimmer() < Nachbarzimmer.FASSUNG) continue;
            katalog.bewohner(n.id()).ifPresent(b -> out.add(new Wiederaufbau.Bau(T.t("Häuschen von {0}", b.name()),
                    staedte.nachbarHausStellen(s, g, werte(b)), fehlt -> hausNeu(s, g, b))));
        }
        return out;
    }

    /** Häuschen und Zimmer stehen: Die Möbel kommen hinein, und wer daheim ist, steht jetzt im Zimmer. */
    private void zimmerSteht(Stadt s, int g, Bewohner b) {
        s.aendern(b.id(), x -> x.mitZimmer(Nachbarzimmer.FASSUNG));
        zimmermoebel.aufstellen(s, g, b);
        staedte.speichern();
        Leben l = leben.get(s.besitzer());
        if (l == null) return;
        l.figur(b.id()).ifPresent(f -> {
            f.licht = null;
            f.schild = null;
            f.fensterStufe = -1;
            f.zimmerStufe = -1;
            if (f.zustand == Zustand.DAHEIM) f.nachHause();
        });
    }

    /** Was im Bauplan von Häuschen und Zimmer eingesetzt wird. */
    private static Map<String, String> werte(Bewohner b) {
        return Map.of("dach", b.dach(), "wand", b.wand(), "farbe", b.teppich(), "hobby", b.charakter().hobby());
    }

    /**
     * Lässt Nachbarn einziehen und baut ihre Häuschen samt Zimmer.
     *
     * @param wunsch ein bestimmter Bewohner (oder null = zufällig, mit möglichst verschiedenen Charakteren)
     * @return wer eingezogen ist
     */
    public List<Bewohner> einziehen(Stadt s, int anzahl, Bewohner wunsch) {
        List<Bewohner> neu = new ArrayList<>();
        if (anzahl <= 0 || staedte.welt() == null) return neu;
        StadtLayout l = staedte.layout(s);
        int platz = Math.min(wunsch != null ? StadtLayout.GRUNDSTUECKE : hoechstens, l.grundstuecke().size());
        SplittableRandom r = new SplittableRandom(s.besitzer().getMostSignificantBits() ^ System.nanoTime());
        LocalDate heute = zeit.moment(zeit.clock().now()).gameDay();
        for (int k = 0; k < anzahl; k++) {
            int g = s.freiesGrundstueck(platz);
            if (g < 0) break;
            Bewohner b = wunsch != null ? wunsch : auswaehlen(s, r);
            if (b == null || s.nachbar(b.id()).isPresent()) break;
            List<Stadt> alt = alteStaedte(s, b.id(), heute);
            // Wer aus einer anderen Stadt kommt, bringt das Lieblingswort mit, das man dort beigebracht hat
            String wort = alt.stream().map(o -> o.ehemalige().get(b.id())).filter(x -> x != null && x.spruch() != null)
                    .map(Stadt.Ehemalig::spruch).findFirst().orElse(null);
            // Das Zimmer zählt erst, wenn es steht: Hält der Server vorher an, wird es beim nächsten Besuch gebaut
            s.einziehen(new Stadt.Nachbar(b.id(), g, heute).mitSpruch(wort));
            neu.add(b);
            imUmzug.merge(s.besitzer(), 1, Integer::sum);
            staedte.nachbarHausBauen(s, g, werte(b), b.name()).thenRun(() -> {
                if (s.nachbar(b.id()).isPresent()) zimmerSteht(s, g, b);
            }).whenComplete((v, fehler) -> {
                imUmzug.computeIfPresent(s.besitzer(), (wer, n) -> n > 1 ? n - 1 : null);
                if (fehler != null) log.warning(T.t("Das Häuschen von {0} ließ sich nicht bauen: {1}", b.name(), fehler.getMessage()));
            });
            // Ein Nachbar, der anderswo ausgezogen ist, hat hier ein neues Zuhause gefunden
            for (Stadt o : alt) {
                o.neuesZuhause(b.id(), s.name());
                umzugsPost.postkarte(o, b, s);
            }
            if (wunsch != null) break;
        }
        if (!neu.isEmpty()) staedte.speichern();
        return neu;
    }

    /**
     * Zufällig, aber bevorzugt ein Charakter, den es in der Stadt noch nicht gibt. Wer hier vor Kurzem
     * ausgezogen ist, kommt nicht gleich wieder. Wer anderswo ausgezogen ist und noch ein Zuhause sucht,
     * zieht gern hierher (dann bekommt die alte Stadt eine Postkarte).
     */
    private Bewohner auswaehlen(Stadt s, SplittableRandom r) {
        LocalDate heute = zeit.moment(zeit.clock().now()).gameDay();
        Set<String> da = s.nachbarn().stream().map(Stadt.Nachbar::id).collect(Collectors.toSet());
        Set<String> gerade = s.ehemalige().entrySet().stream()
                .filter(e -> ChronoUnit.DAYS.between(e.getValue().tag(), heute) < SPERRE_TAGE)
                .map(Map.Entry::getKey).collect(Collectors.toSet());
        Set<String> charaktere = s.nachbarn().stream().map(n -> katalog.bewohner(n.id()))
                .flatMap(Optional::stream).map(b -> b.charakter().id()).collect(Collectors.toSet());
        List<Bewohner> frei = katalog.alle().stream().filter(b -> !da.contains(b.id()) && !gerade.contains(b.id())).toList();
        if (frei.isEmpty()) frei = katalog.alle().stream().filter(b -> !da.contains(b.id())).toList();
        if (frei.isEmpty()) return null;
        List<Bewohner> unterwegs = frei.stream().filter(b -> !alteStaedte(s, b.id(), heute).isEmpty()).toList();
        if (!unterwegs.isEmpty() && r.nextBoolean()) frei = unterwegs;
        List<Bewohner> neuerCharakter = frei.stream().filter(b -> !charaktere.contains(b.charakter().id())).toList();
        List<Bewohner> wahl = neuerCharakter.isEmpty() ? frei : neuerCharakter;
        return wahl.get(r.nextInt(wahl.size()));
    }

    /** Wer vor Kurzem ausgezogen ist, kommt so lange nicht in dieselbe Stadt zurück (Tage). */
    private static final int SPERRE_TAGE = 60;
    /** So lange sucht jemand nach einem Auszug ein neues Zuhause in einer anderen Stadt (Tage). */
    private static final int UNTERWEGS_TAGE = 14;

    /** Andere Städte, aus denen dieser Nachbar vor Kurzem ausgezogen ist und noch kein Zuhause hat. */
    private List<Stadt> alteStaedte(Stadt neu, String id, LocalDate heute) {
        List<Stadt> alt = new ArrayList<>();
        for (Stadt o : staedte.alle()) {
            if (o == neu || o.besitzer().equals(neu.besitzer())) continue;
            Stadt.Ehemalig e = o.ehemalige().get(id);
            if (e != null && e.neueStadt() == null && ChronoUnit.DAYS.between(e.tag(), heute) <= UNTERWEGS_TAGE) alt.add(o);
        }
        return alt;
    }

    /** Zieht aus und reißt das Häuschen ab (ohne Abschiedsbrief, z. B. für /pfote bewohner). */
    public boolean ausziehen(Stadt s, String id) {
        Optional<Stadt.Nachbar> n = s.nachbar(id);
        if (n.isEmpty()) return false;
        zimmermoebel.abbauen(s, id);
        s.ausziehen(id);
        staedte.nachbarHausAbreissen(s, n.get().grundstueck());
        staedte.speichern();
        Leben l = leben.get(s.besitzer());
        if (l != null) {
            l.figuren.removeIf(f -> {
                if (!f.b.id().equals(id)) return false;
                f.entfernen();
                return true;
            });
        }
        return true;
    }

    /** Wer dem Umzug zugestimmt hat und dessen Tag gekommen ist, zieht jetzt aus. */
    private void auszuegeErledigen(Stadt s, Player besitzer, LocalDate heute) {
        for (Stadt.Nachbar n : s.nachbarn()) {
            if (n.auszug() == null || n.auszug().isAfter(heute)) continue;
            Optional<Bewohner> b = katalog.bewohner(n.id());
            // erst der Brief, solange das beigebrachte Lieblingswort noch gilt
            b.ifPresent(x -> umzugsPost.abschied(s, x));
            ausziehen(s, n.id());
            s.ausgezogen(n.id(), heute, n.spruch()); // das beigebrachte Wort zieht mit um
            staedte.speichern();
            b.ifPresent(x -> {
                log.info(T.t("{0} ist aus {1} weitergezogen.", x.name(), s.name()));
                besitzer.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(T.t("{0} ist heute weitergezogen. Otto bringt dir einen Abschiedsbrief.", x.name()), SANFT)));
            });
        }
    }

    /**
     * Einmal am Tag, wenn die Stadt voll ist: Vielleicht möchte jemand weiterziehen. Dann fragt der
     * Nachbar beim nächsten Gespräch die Gründer:in. Ohne Zustimmung zieht niemand aus.
     */
    private void umzugsfrage(Stadt s, Player besitzer, LocalDate heute) {
        if (!umzugAktiv || heute.equals(s.umzugGeprueft())) return;
        s.umzugGeprueft(heute);
        s.ehemaligeAufraeumen(heute, SPERRE_TAGE);
        List<Stadt.Nachbar> alle = s.nachbarn();
        int platz = Math.min(hoechstens, staedte.layout(s).grundstuecke().size());
        SplittableRandom r = new SplittableRandom(s.besitzer().getLeastSignificantBits() ^ heute.toEpochDay());
        Optional<Stadt.Nachbar> wer = Nachbarschaft.umzugWaehlen(alle, platz, s.letzterEinzug(), s.letzterAuszug(), heute,
                umzugAbTagen, umzugPause, umzugChance, id -> katalog.bewohner(id).map(b -> b.hatGeburtstag(heute)).orElse(true), r);
        if (wer.isPresent()) {
            s.aendern(wer.get().id(), n -> n.fragtNachUmzug(heute));
            katalog.bewohner(wer.get().id()).ifPresent(b -> besitzer.sendMessage(Component.text("✿ ", AKZENT)
                    .append(Component.text(T.t("{0} möchte etwas mit dir besprechen.", b.name()), SANFT))));
        }
        staedte.speichern();
    }

    // ---- Takt ---------------------------------------------------------------------------------------

    @Override
    public void run() {
        tick++;
        if (!aktiv) return;
        if (tick % 20 == 0) aktualisieren();
        for (Leben l : leben.values()) {
            for (Figur f : l.figuren) f.tick();
        }
    }

    private void aktualisieren() {
        World w = staedte.welt();
        if (w == null) return;
        for (Player p : w.getPlayers()) {
            Optional<StadtService.Lage> lage = staedte.lage(p.getLocation());
            if (lage.isEmpty() || lage.get().stadt() == null || !StadtLayout.inStadt(lage.get().x(), lage.get().z())) continue;
            Stadt s = lage.get().stadt();
            Leben l = leben.computeIfAbsent(s.besitzer(), k -> new Leben(s));
            l.zuletzt = tick;
            geburtstageErinnern(p, s);
            if (p.getUniqueId().equals(s.besitzer())) {
                l.bezug = p.getUniqueId();
                if (tick % 1200 == 20 || l.neu) einzugPruefen(s, p);
            } else if (l.bezug == null || Bukkit.getPlayer(l.bezug) == null) {
                l.bezug = p.getUniqueId();
            }
            l.neu = false;
        }
        for (Iterator<Leben> it = leben.values().iterator(); it.hasNext(); ) {
            Leben l = it.next();
            if (tick - l.zuletzt > LEERE) {
                l.figuren.forEach(Figur::entfernen);
                it.remove();
                continue;
            }
            l.abgleichen();
            l.hindernisse.values().removeIf(bis -> bis < tick);
            if (!l.zimmerGeprueft || tick % 1200 == 40) {
                l.zimmerGeprueft = true;
                zimmerPruefen(l);
            }
        }
        gespraech.entrySet().removeIf(e -> {
            Player p = Bukkit.getPlayer(e.getKey());
            return p == null || !dialogs.inDialog(p);
        });
    }

    /** Wo ein Nachbar gerade ist. */
    public enum Daheim {
        /** Im Zimmer und wach: Man darf hinein. */
        WACH,
        /** Im Zimmer und schläft. */
        SCHLAEFT,
        /** Draußen unterwegs oder zu Besuch. */
        UNTERWEGS
    }

    /** Ist dieser Nachbar gerade daheim, und ist er wach? */
    public Daheim daheim(Stadt s, String id) {
        Optional<Bewohner> b = katalog.bewohner(id);
        if (b.isEmpty()) return Daheim.UNTERWEGS;
        Leben l = leben.get(s.besitzer());
        int stunde = l != null ? l.moment().hour() : zeit.moment(zeit.clock().now()).hour();
        boolean wach = b.get().charakter().wach(stunde);
        Figur f = l == null ? null : l.figur(id).orElse(null);
        if (f == null) return wach ? Daheim.UNTERWEGS : Daheim.SCHLAEFT;
        return f.jetzt();
    }

    /** Was passiert, wenn jemand am Häuschen eines Nachbarn klingelt. */
    public enum Klingeln {
        /** Daheim und wach: Gleich geht die Tür auf. */
        AUF,
        /** Schläft: Drinnen bleibt es still. */
        STILL,
        /** Schläft, aber es hat gleich noch mal geklingelt: Drinnen geht ein Licht an. */
        WACHT_AUF,
        /** Ist eben erst wieder eingeschlafen. */
        SCHLAEFT_WIEDER,
        /** Niemand daheim. */
        UNTERWEGS
    }

    /** So lange (Ticks) brennt das Licht, wenn jemand nachts geweckt wird. */
    private static final long KURZ_WACH = 300;

    /**
     * Jemand klingelt am Häuschen eines Nachbarn. Wer wach daheim ist, kommt zur Tür. Wer schläft, hört
     * es erst beim zweiten Mal: Drinnen geht ein Licht an, und eine verschlafene Stimme antwortet durch
     * die Tür. Danach bleibt es eine Weile still.
     */
    public Klingeln klingeln(Player p, Stadt s, String id) {
        Daheim d = daheim(s, id);
        if (d == Daheim.UNTERWEGS) return Klingeln.UNTERWEGS;
        Leben l = leben.get(s.besitzer());
        Figur f = l == null ? null : l.figur(id).orElse(null);
        if (d == Daheim.WACH) {
            if (f != null) f.empfangen(false);
            return Klingeln.AUF;
        }
        if (f == null) return Klingeln.STILL;
        Nachtklingel.Ergebnis nachts = f.nachtklingel.klingeln(tick);
        if (nachts == Nachtklingel.Ergebnis.STILL) return Klingeln.STILL;
        if (nachts == Nachtklingel.Ergebnis.SCHLAEFT_WIEDER) return Klingeln.SCHLAEFT_WIEDER;
        f.kurzWachBis = tick + KURZ_WACH;
        f.licht();
        Bukkit.getScheduler().runTaskLater(plugin, () -> durchDieTuer(p, f), 30L);
        return Klingeln.WACHT_AUF;
    }

    /** Die verschlafene Antwort durch die Tür. Wer den Nachbarn noch nicht kennt, hört nur eine Stimme. */
    private void durchDieTuer(Player p, Figur f) {
        if (!p.isOnline() || dialogs.inDialog(p)) return;
        Location tuer = staedte.nachbarTuer(f.leben.stadt, f.grundstueck);
        if (!p.getWorld().equals(tuer.getWorld()) || p.getLocation().distanceSquared(tuer) > 8 * 8) return;
        NpcDefinition npc = f.b.npc();
        String id = f.b.dialog("klingel.nacht");
        if (!prefs.flag(p, "getroffen." + npc.id()) || !dialogs.dialogs().containsKey(id)) {
            p.sendActionBar(Component.text(T.t("„Wer ist da …?“, fragt eine verschlafene Stimme. Dann ist es wieder still."), SANFT));
            return;
        }
        Spielstand.Beziehung bz = staende.get(p).beziehung(f.b.id());
        dialogs.start(p, id, npc, null, vars(f, bz, zeit.moment(p).gameDay()));
    }

    /** Jemand kommt ins Zimmer eines Nachbarn: Wer wach daheim ist, kommt zur Tür und grüßt. */
    public void besuchKommt(Stadt s, String id) {
        Leben l = leben.get(s.besitzer());
        if (l != null) l.figur(id).ifPresent(f -> f.empfangen(true));
    }

    /**
     * Ein Klick aufs Bett im Zimmer: Wer darin schläft, murmelt im Traum (das Schlaf-Gespräch).
     *
     * @return false, wenn gerade niemand im Bett liegt
     */
    public boolean imBettAnsprechen(Player p, Stadt s, String id) {
        Leben l = leben.get(s.besitzer());
        Figur f = l == null ? null : l.figur(id).orElse(null);
        if (f == null || !f.liegt || dialogs.inDialog(p)) return f != null && f.liegt;
        Entity e = f.entity();
        if (e == null) return false;
        ansprechen(p, e);
        return true;
    }

    /** Der Name eines Nachbarn (oder die ID, wenn er in bewohner.yml fehlt). */
    public String name(String id) {
        return katalog.bewohner(id).map(Bewohner::name).orElse(id);
    }

    /** Entsteht gerade irgendwo ein Häuschen oder Zimmer für Nachbarn? */
    public boolean arbeitet() {
        return !imUmzug.isEmpty() || !imUmbau.isEmpty();
    }

    /** Alle Figuren entfernen (Neuladen, Serverstopp). */
    public void entfernenAlle() {
        leben.values().forEach(l -> l.figuren.forEach(Figur::entfernen));
        leben.clear();
        gespraech.clear();
    }

    // ---- Gespräche ----------------------------------------------------------------------------------

    public boolean istBewohner(Entity e) {
        return e.getPersistentDataContainer().has(tag, PersistentDataType.STRING);
    }

    private Optional<Figur> figurVon(Entity e) {
        String wert = e.getPersistentDataContainer().get(tag, PersistentDataType.STRING);
        if (wert == null) return Optional.empty();
        String[] teile = wert.split("/", 2);
        try {
            Leben l = leben.get(UUID.fromString(teile[0]));
            if (l == null || teile.length < 2) return Optional.empty();
            return l.figuren.stream().filter(f -> f.b.id().equals(teile[1]) && e.getUniqueId().equals(f.entity)).findFirst();
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /** Ein Spieler klickt einen Nachbarn an. */
    public void ansprechen(Player p, Entity e) {
        Optional<Figur> of = figurVon(e);
        if (of.isEmpty()) {
            e.remove();
            return;
        }
        Figur f = of.get();
        Bewohner b = f.b;
        NpcDefinition npc = b.npc();
        Moment m = zeit.moment(p);
        LocalDate heute = m.gameDay();
        Spielstand st = staende.get(p);
        Spielstand.Beziehung bz = st.beziehung(b.id());
        boolean kennt = prefs.flag(p, "getroffen." + npc.id());
        Stadt stadt = f.leben.stadt;
        Stadt.Nachbar n = stadt.nachbar(b.id()).orElse(null);
        Map<String, String> extra = new HashMap<>();
        String id;
        if (f.liegt || f.zustand == Zustand.DAHEIM && !b.charakter().wach(f.leben.moment().hour())) {
            id = zufall(b.dialog("schlaf"), b.dialog("schlaf.2"), b.dialog("schlaf.3"));
        } else {
            boolean ersterBesuch = !bz.heuteGesprochen(heute);
            if (ersterBesuch) {
                bz.gesprochen(heute);
                // Stadt-Charta „Gute Nachbarschaft“ und Elios Lindenblütentee: Plaudern bringt mehr Freundschaft
                Charta regel = stadt.gemeinde().regel(GameClock.gameDay(zeit.clock().now()));
                boolean laune = plauderlaune.test(p);
                bz.plus(1 + (regel == Charta.NACHBARSCHAFT ? Charta.EXTRA_FREUNDSCHAFT : 0)
                        + (laune ? dev.pfotenhain.cafe.Wirkung.PLAUDERN_EXTRA : 0));
                if (laune) e.getWorld().spawnParticle(org.bukkit.Particle.HEART, e.getLocation().add(0, 2.2, 0), 2, 0.25, 0.1, 0.25, 0);
            }
            String wunsch = bz.wunsch(heute);
            boolean besitzer = p.getUniqueId().equals(stadt.besitzer());
            Spielstand.Erinnerung erinnerung = bz.erinnerung();
            if (n != null && n.auszug() != null) {
                id = b.dialog("umzug.packen");
            } else if (kennt && items.is(p.getInventory().getItemInMainHand(), EINLADUNGSKARTE)) {
                id = einladen(p, f, bz, heute);
            } else if (kennt && ersterBesuch && b.hatGeburtstag(heute) && dialogs.dialogs().containsKey(b.dialog("geburtstag"))) {
                id = b.dialog("geburtstag");
                geburtstagErfahren(p, b, bz);
            } else if (kennt && Freundschaft.stufe(bz.punkte()) > bz.gefeiert()) {
                id = b.dialog("freunde");
            } else if (kennt && besitzer && n != null && n.fragt()
                    && !heute.equals(bedenkzeit.get(p.getUniqueId() + "|" + b.id()))) {
                id = b.dialog("umzug.frage");
            } else if (wunsch != null && !bz.wunschErfuellt(heute) && finde(p.getInventory(), wunsch) >= 0) {
                id = b.dialog("wunsch.fertig");
            } else if (kennt && ersterBesuch && Erinnerungen.erzaehlbar(erinnerung, heute)
                    && dialogs.dialogs().containsKey(b.dialog("erinnerung." + erinnerung.art()))
                    && ThreadLocalRandom.current().nextInt(100) < Erinnerungen.CHANCE) {
                id = b.dialog("erinnerung." + erinnerung.art());
                extra.put("erinnerung", erinnerung.text());
                bz.vergessen();
            } else if (kennt && ersterBesuch && spruchFrageFaellig(stadt, p, bz, heute)) {
                id = b.dialog("spruch.frage");
                List<String> v = Nachbarschaft.vorschlaege(katalog.sprueche(), b.spruch(), spruch(stadt, b), ThreadLocalRandom.current());
                vorschlaege.put(p.getUniqueId(), v);
                extra.put("vorschlag_eins", v.get(0));
                extra.put("vorschlag_zwei", v.get(1));
                extra.put("vorschlag_drei", v.get(2));
                bz.spruchGefragt(heute);
            } else {
                id = dialogs.greeting(p, npc).orElse(b.dialog("gruss"));
            }
        }
        f.redet = p.getUniqueId();
        gespraech.put(p.getUniqueId(), f);
        f.schauen(p);
        Map<String, String> v = vars(f, bz, heute);
        v.putAll(extra);
        dialogs.start(p, id, npc, e, v);
    }

    /** Ab „gute Freunde“ fragt ein Nachbar ab und zu nach einem neuen Lieblingswort (nur Leute aus der Stadt). */
    private boolean spruchFrageFaellig(Stadt s, Player p, Spielstand.Beziehung bz, LocalDate heute) {
        if (katalog.sprueche().size() < 5 || !s.darfBauen(p.getUniqueId())) return false;
        if (Freundschaft.stufe(bz.punkte()) < SPRUCH_STUFE) return false;
        LocalDate zuletzt = bz.spruchGefragt();
        if (zuletzt == null) return true;
        return ChronoUnit.DAYS.between(zuletzt, heute) >= SPRUCH_PAUSE && ThreadLocalRandom.current().nextInt(100) < 35;
    }

    /** Ab dieser Freundschaftsstufe („gute Freunde“) kann man ein Lieblingswort beibringen. */
    public static final int SPRUCH_STUFE = 3;
    /** So viele Tage vergehen mindestens, bis jemand wieder nach einem neuen Wort fragt. */
    private static final int SPRUCH_PAUSE = 10;

    private String zufall(String... ids) {
        List<String> da = new ArrayList<>();
        for (String id : ids) {
            if (dialogs.dialogs().containsKey(id)) da.add(id);
        }
        return da.isEmpty() ? ids[0] : da.get(ThreadLocalRandom.current().nextInt(da.size()));
    }

    private Map<String, String> vars(Figur f, Spielstand.Beziehung bz, LocalDate heute) {
        Map<String, String> v = new HashMap<>();
        v.put("spruch", spruch(f.leben.stadt, f.b));
        v.put("freundschaft", Freundschaft.name(bz.punkte()));
        v.put("herzen", Freundschaft.herzen(bz.punkte()));
        v.put("wunsch", bz.wunsch(heute) != null ? bz.wunschText() : T.t("etwas Schönes"));
        v.put("belohnung", Eicheln.format(bz.wunschLohn()));
        List<String> andere = f.leben.figuren.stream().filter(o -> o != f).map(o -> o.b.name()).toList();
        v.put("nachbar", andere.isEmpty() ? "Mira" : andere.get(ThreadLocalRandom.current().nextInt(andere.size())));
        v.put("meine_stadt", f.leben.stadt.name());
        return v;
    }

    /** Dialog-Aktion {@code bewohner:<was>} im Gespräch mit einem Nachbarn. */
    public void aktion(Player p, String was) {
        Figur f = gespraech.get(p.getUniqueId());
        if (f == null) {
            log.warning(T.t("Dialog-Aktion bewohner:{0} ohne Gespräch mit einem Nachbarn", was));
            return;
        }
        Bewohner b = f.b;
        LocalDate heute = zeit.moment(p).gameDay();
        Spielstand.Beziehung bz = staende.get(p).beziehung(b.id());
        String[] teile = was.trim().split("\\s+");
        switch (teile[0]) {
            case "plaudern" -> plaudern(p, f, bz, heute);
            case "geschenk" -> geschenk(p, f, bz, heute);
            case "wunsch" -> wunschFragen(p, f, bz, heute);
            case "wunsch-abgeben" -> wunschAbgeben(p, f, bz, heute);
            case "dankeschoen" -> dankeschoen(p, f, bz);
            case "spruch" -> spruchLernen(p, f, teile.length > 1 ? teile[1] : "");
            case "bleiben", "umziehen", "nachdenken" -> umzugAntwort(p, f, bz, heute, teile[0]);
            default -> log.warning(T.t("Dialog-Aktion bewohner: unbekannt: {0}", was));
        }
    }

    /**
     * „Lass uns plaudern!“: Ab und zu erzählt der Nachbar dabei von seinem Geburtstag oder, unter Freunden,
     * von dem eines anderen Nachbarn (siehe {@link Geburtstage}). Sonst geht es mit einer der Plaudereien weiter.
     */
    private void plaudern(Player p, Figur f, Spielstand.Beziehung bz, LocalDate heute) {
        Bewohner b = f.b;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        String selbst = b.dialog("plaudern.geburtstag");
        if (b.geburtstag() != null && dialogs.dialogs().containsKey(selbst) && Geburtstage.selbstErzaehlen(
                bz.geburtstagBekannt(), bz.punkte(), Geburtstage.tageBis(b.geburtstag(), heute), r.nextInt(100))) {
            dialogs.setVar(p, "mein_geburtstag", wann(b.geburtstag(), heute));
            geburtstagErfahren(p, b, bz);
            dialogs.redirect(p, selbst);
            return;
        }
        String tratsch = b.dialog("plaudern.tratsch");
        if (!dialogs.dialogs().containsKey(tratsch) || !Geburtstage.tratschen(bz.punkte(), r.nextInt(100))) return;
        Spielstand st = staende.get(p);
        // Wessen Geburtstag als Nächstes kommt, ist das spannendste Thema.
        f.leben.figuren.stream().map(o -> o.b)
                .filter(o -> !o.id().equals(b.id()) && o.geburtstag() != null && !kenntGeburtstag(st, o))
                .min(Comparator.comparingInt(o -> Geburtstage.tageBis(o.geburtstag(), heute)))
                .ifPresent(o -> {
                    dialogs.setVar(p, "geburtstagskind", o.name());
                    dialogs.setVar(p, "geburtstagskind_wann", wann(o.geburtstag(), heute));
                    geburtstagErfahren(p, o, st.beziehung(o.id()));
                    dialogs.redirect(p, tratsch);
                });
    }

    private static boolean kenntGeburtstag(Spielstand st, Bewohner b) {
        Spielstand.Beziehung z = st.beziehungen().get(b.id());
        return z != null && z.geburtstagBekannt();
    }

    /** "heute", "morgen" oder "am 3. Mai" */
    private static String wann(MonthDay geburtstag, LocalDate heute) {
        int tage = Geburtstage.tageBis(geburtstag, heute);
        return tage == 0 ? T.t("heute") : tage == 1 ? T.t("morgen") : T.t("am {0}", Formate.tagMonat(geburtstag));
    }

    /** Der Spieler kennt jetzt den Geburtstag: Ab jetzt steht er in /pfote bewohner und im Rathaus. */
    private void geburtstagErfahren(Player p, Bewohner b, Spielstand.Beziehung bz) {
        if (b.geburtstag() == null || !bz.geburtstagErfahren()) return;
        p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(
                T.t("Gemerkt: {0} hat am {1} Geburtstag. (/pfote bewohner)", b.name(), Formate.tagMonat(b.geburtstag())), SANFT)));
    }

    /**
     * Einmal am Tag: Hat in dieser Stadt heute oder morgen jemand Geburtstag, dessen Geburtstag der Spieler
     * kennt, kommt eine kleine Erinnerung. Nicht mitten in einem Gespräch, und nicht an wen, mit dem man
     * heute schon geredet hat (der hat es dann selbst erzählt).
     */
    private void geburtstageErinnern(Player p, Stadt s) {
        Spielstand st = staende.get(p);
        LocalDate heute = zeit.moment(p).gameDay();
        if (heute.toString().equals(st.notiz(GEBURTSTAG_ERINNERT)) || dialogs.inDialog(p)) return;
        List<String> heuteDran = new ArrayList<>();
        List<String> morgenDran = new ArrayList<>();
        for (Stadt.Nachbar n : s.nachbarn()) {
            katalog.bewohner(n.id()).filter(b -> b.geburtstag() != null && kenntGeburtstag(st, b)).ifPresent(b -> {
                int tage = Geburtstage.tageBis(b.geburtstag(), heute);
                if (tage == 0 && !st.beziehung(b.id()).heuteGesprochen(heute)) heuteDran.add(b.name());
                if (tage == 1) morgenDran.add(b.name());
            });
        }
        if (heuteDran.isEmpty() && morgenDran.isEmpty()) return;
        st.notiz(GEBURTSTAG_ERINNERT, heute.toString());
        if (!heuteDran.isEmpty()) {
            String wer = BewohnerKatalog.aufzaehlung(heuteDran);
            p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(heuteDran.size() == 1
                    ? T.t("Heute hat {0} Geburtstag! Ein kleines Geschenk wäre eine schöne Überraschung.", wer)
                    : T.t("Heute haben {0} Geburtstag! Ein kleines Geschenk wäre eine schöne Überraschung.", wer), SANFT)));
        }
        if (!morgenDran.isEmpty()) {
            String wer = BewohnerKatalog.aufzaehlung(morgenDran);
            p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(morgenDran.size() == 1
                    ? T.t("Morgen hat {0} Geburtstag. Vielleicht findest du noch ein Geschenk?", wer)
                    : T.t("Morgen haben {0} Geburtstag. Vielleicht findest du noch Geschenke?", wer), SANFT)));
        }
    }

    /** "Geburtstag am 3. Mai", solange unbekannt "Geburtstag: noch ein Geheimnis", ohne Geburtstag leer. */
    private static String geburtstagZeile(Spielstand st, Bewohner b) {
        if (b.geburtstag() == null) return "";
        return kenntGeburtstag(st, b) ? T.t("Geburtstag am {0}", Formate.tagMonat(b.geburtstag())) : T.t("Geburtstag: noch ein Geheimnis");
    }

    /** Wortnummern in der Dialog-Aktion bewohner:spruch &lt;nummer&gt;. */
    private static final List<String> NUMMERN = List.of("eins", "zwei", "drei");

    /** Der Nachbar übernimmt eines der vorgeschlagenen Lieblingswörter (gilt in dieser Stadt). */
    private void spruchLernen(Player p, Figur f, String nummer) {
        List<String> v = vorschlaege.remove(p.getUniqueId());
        int i = NUMMERN.indexOf(nummer);
        if (v == null || i < 0 || i >= v.size()) {
            dialogs.redirect(p, f.b.dialog("fragen.noch"));
            return;
        }
        String wort = v.get(i);
        f.leben.stadt.aendern(f.b.id(), n -> n.mitSpruch(wort.equals(f.b.spruch()) ? null : wort));
        staedte.speichern();
        dialogs.setVar(p, "spruch", wort);
        dialogs.redirect(p, f.b.dialog("spruch.neu"));
    }

    /** Antwort der Gründer:in auf die Umzugsfrage: bleiben, umziehen oder erst nachdenken. */
    private void umzugAntwort(Player p, Figur f, Spielstand.Beziehung bz, LocalDate heute, String antwort) {
        Stadt s = f.leben.stadt;
        Optional<Stadt.Nachbar> n = s.nachbar(f.b.id());
        if (!p.getUniqueId().equals(s.besitzer()) || n.isEmpty() || !n.get().fragt()) {
            dialogs.redirect(p, f.b.dialog("fragen.noch"));
            return;
        }
        switch (antwort) {
            case "bleiben" -> {
                s.aendern(f.b.id(), x -> x.bleibtBis(heute.plusDays(umzugBleiben)));
                bz.plus(2);
                dialogs.redirect(p, f.b.dialog("umzug.bleiben"));
            }
            case "umziehen" -> {
                s.aendern(f.b.id(), x -> x.ziehtAus(heute.plusDays(1)));
                log.info(T.t("{0} zieht morgen aus {1} weiter.", f.b.name(), s.name()));
                dialogs.redirect(p, f.b.dialog("umzug.gehen"));
            }
            default -> {
                bedenkzeit.put(p.getUniqueId() + "|" + f.b.id(), heute);
                dialogs.redirect(p, f.b.dialog("umzug.spaeter"));
            }
        }
        staedte.speichern();
    }

    private void geschenk(Player p, Figur f, Spielstand.Beziehung bz, LocalDate heute) {
        Bewohner b = f.b;
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType().isAir() || items.isGui(hand)) {
            dialogs.redirect(p, b.dialog("geschenk.keins"));
            return;
        }
        if (items.is(hand, EINLADUNGSKARTE)) {
            dialogs.redirect(p, einladen(p, f, bz, heute));
            return;
        }
        Optional<ItemDef> def = items.def(hand);
        if (eigenes.test(hand) || def.map(Geschmack::unverschenkbar).orElse(false)) {
            dialogs.redirect(p, b.dialog("geschenk.behalten"));
            return;
        }
        if (bz.heuteBeschenkt(heute)) {
            dialogs.redirect(p, b.dialog("geschenk.schon"));
            return;
        }
        // Vor dem Abziehen merken: Ein leerer Stapel heißt danach nur noch „Luft“.
        String material = hand.getType().getKey().toString();
        Geschmack.Art art = def.map(Geschmack::art).orElseGet(() -> Geschmack.art(hand.getType().getKey().getKey()));
        int wert = def.map(Geschmack::wert).orElseGet(() -> Geschmack.wert(hand.getType().getKey().getKey()));
        Geschmack.Reaktion r = Geschmack.bewerten(b.charakter(), art, wert);
        hand.setAmount(hand.getAmount() - 1);
        p.getInventory().setItemInMainHand(hand.getAmount() <= 0 ? null : hand);
        bz.beschenkt(heute);
        bz.plus(r.punkte);
        if (b.hatGeburtstag(heute) && r != Geschmack.Reaktion.BAEH) bz.plus(2);
        if (r == Geschmack.Reaktion.TOLL) {
            bz.erinnern(new Spielstand.Erinnerung("geschenk",
                    Erinnerungen.geschenk(def, material, art), heute));
            Entity e = f.entity();
            if (e != null) e.getWorld().spawnParticle(Particle.HEART, e.getLocation().add(0, 2.1, 0), 5, 0.3, 0.2, 0.3);
        }
        dialogs.redirect(p, b.dialog("geschenk." + r.id()));
        nachGeschenk.nachGeschenk(p, b, r);
    }

    /**
     * Die Gründer:in (oder wer hier mit baut) zeigt eine Einladungskarte. Gute Bekannte kommen gern, aber
     * nur einer am Tag, nicht kurz vor dem Schlafengehen und nur, wenn es ein Haus gibt.
     *
     * @return der Dialog: besuch.ja, besuch.nein (noch nicht befreundet genug) oder besuch.spaeter
     */
    private String einladen(Player p, Figur f, Spielstand.Beziehung bz, LocalDate heute) {
        Bewohner b = f.b;
        Stadt s = f.leben.stadt;
        if (Freundschaft.stufe(bz.punkte()) < BESUCH_STUFE) return b.dialog("besuch.nein");
        Spielstand st = staende.get(p);
        int stunde = f.leben.moment().hour();
        boolean spaet = !b.charakter().wach((stunde + 1) % 24);
        boolean schonJemand = f.leben.figuren.stream().anyMatch(o -> o.besuch != null);
        if (gastgeber == null || !s.darfBauen(p.getUniqueId()) || gastgeber.eingang(s).isEmpty() || spaet
                || schonJemand || heute.toString().equals(st.notiz(BESUCH_TAG))) {
            return b.dialog("besuch.spaeter");
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        ItemStack karte = hand.clone();
        karte.setAmount(1);
        hand.setAmount(hand.getAmount() - 1);
        p.getInventory().setItemInMainHand(hand.getAmount() <= 0 ? null : hand);
        st.notiz(BESUCH_TAG, heute.toString());
        f.besuch = new Besuch(p.getUniqueId(), karte);
        // Wer gerade spazieren geht, kommt gleich mit, statt erst ans andere Ende der Stadt zu laufen
        if (f.zustand == Zustand.GEHT) f.zustand = Zustand.STEHT;
        f.bis = tick + 40;
        log.info(T.t("{0} kommt in {1} zu Besuch bei {2}.", b.name(), s.name(), p.getName()));
        return b.dialog("besuch.ja");
    }

    private void wunschFragen(Player p, Figur f, Spielstand.Beziehung bz, LocalDate heute) {
        Bewohner b = f.b;
        if (bz.wunschErfuellt(heute)) {
            dialogs.redirect(p, b.dialog("wunsch.erledigt"));
            return;
        }
        if (bz.wunsch(heute) != null) {
            dialogs.setVar(p, "wunsch", bz.wunschText());
            dialogs.setVar(p, "belohnung", Eicheln.format(bz.wunschLohn()));
            dialogs.redirect(p, b.dialog("wunsch.offen"));
            return;
        }
        if (bz.heuteGefragt(heute)) {
            dialogs.redirect(p, b.dialog("wunsch.keiner"));
            return;
        }
        SplittableRandom r = new SplittableRandom(p.getUniqueId().getLeastSignificantBits() ^ b.id().hashCode() ^ heute.toEpochDay());
        Optional<Wunsch> w = r.nextInt(100) < 70 ? Wunsch.waehlen(b.charakter(), kandidaten(heute), r) : Optional.empty();
        if (w.isEmpty()) {
            bz.wunsch(heute, null, null, 0);
            dialogs.redirect(p, b.dialog("wunsch.keiner"));
            return;
        }
        bz.wunsch(heute, w.get().key(), w.get().text(), w.get().belohnung());
        dialogs.setVar(p, "wunsch", w.get().text());
        dialogs.setVar(p, "belohnung", Eicheln.format(w.get().belohnung()));
        dialogs.redirect(p, b.dialog("wunsch"));
    }

    /** Fische und Insekten, die es diesen Monat gibt, dazu Blumen und Essen. */
    private List<Wunsch> kandidaten(LocalDate heute) {
        List<Wunsch> liste = new ArrayList<>(Wunsch.alltag());
        int monat = heute.getMonthValue();
        for (Kreatur.Art art : Kreatur.Art.values()) {
            for (Kreatur k : catalog.kreaturen(art)) {
                // Tiere der Wolkeninsel wünscht sich niemand: Die kennt hier kaum jemand
                if (k.insel() || !Verfuegbarkeit.imMonat(k, monat, sued)) continue;
                int preis = catalog.item(k.id()).map(ItemDef::preis).orElse(500);
                liste.add(new Wunsch(ItemFactory.NS + ":" + k.id(), k.mitArtikelAkk(),
                        art == Kreatur.Art.FISCH ? "fisch" : "insekt", Wunsch.belohnung(preis)));
            }
        }
        return liste;
    }

    private void wunschAbgeben(Player p, Figur f, Spielstand.Beziehung bz, LocalDate heute) {
        String key = bz.wunsch(heute);
        int slot = key == null ? -1 : finde(p.getInventory(), key);
        if (bz.wunschErfuellt(heute)) {
            dialogs.redirect(p, f.b.dialog("wunsch.erledigt"));
            return;
        }
        if (slot < 0) {
            dialogs.redirect(p, f.b.dialog(key == null ? "wunsch.keiner" : "wunsch.offen"));
            return;
        }
        ItemStack st = p.getInventory().getItem(slot);
        st.setAmount(st.getAmount() - 1);
        p.getInventory().setItem(slot, st.getAmount() <= 0 ? null : st);
        bz.wunschErfuellt();
        bz.plus(3);
        bz.erinnern(new Spielstand.Erinnerung("wunsch", Erinnerungen.bestimmt(bz.wunschText()), heute));
        geld.geben(p, bz.wunschLohn());
        dialogs.setVar(p, "wunsch", bz.wunschText());
        dialogs.setVar(p, "belohnung", Eicheln.format(bz.wunschLohn()));
        Entity e = f.entity();
        if (e != null) e.getWorld().spawnParticle(Particle.HEART, e.getLocation().add(0, 2.1, 0), 4, 0.3, 0.2, 0.3);
    }

    private void dankeschoen(Player p, Figur f, Spielstand.Beziehung bz) {
        int stufe = Freundschaft.stufe(bz.punkte());
        if (stufe <= bz.gefeiert()) return;
        bz.gefeiert(stufe);
        tagebuch.erlebt(p, Erlebnis.FREUNDSCHAFT, freundschaftsEintrag(f.b.name(), stufe));
        List<String> liste = f.b.charakter().dankeschoen();
        if (!liste.isEmpty()) {
            String eintrag = liste.get(ThreadLocalRandom.current().nextInt(liste.size()));
            String[] teile = eintrag.trim().split("\\s+");
            Material mat = Material.matchMaterial(teile[0]);
            int menge = teile.length > 1 && teile[1].matches("[0-9]{1,2}") ? Math.max(1, Math.min(64, Integer.parseInt(teile[1]))) : 1;
            if (mat != null && mat.isItem() && !mat.isAir()) geben.accept(p, new ItemStack(mat, menge));
            else log.warning(T.t("bewohner.yml: dankeschoen \"{0}\" ist kein Gegenstand", eintrag));
        }
        geld.geben(p, 300L * stufe);
        dialogs.setVar(p, "freundschaft", Freundschaft.name(bz.punkte()));
        dialogs.setVar(p, "herzen", Freundschaft.herzen(bz.punkte()));
    }

    /** Der Tagebuch-Eintrag zu einer neuen Freundschaftsstufe. */
    static String freundschaftsEintrag(String name, int stufe) {
        return switch (stufe) {
            case 0, 1 -> T.t("{0} und ich kennen uns jetzt.", name);
            case 2 -> T.t("{0} und ich sind jetzt befreundet.", name);
            case 3 -> T.t("{0} und ich sind jetzt gut befreundet.", name);
            default -> T.t("{0} und ich sind jetzt beste Freunde!", name);
        };
    }

    /** Fach mit dem gewünschten Gegenstand ("pfotenhain:hecht" oder "minecraft:poppy"), sonst -1. */
    private int finde(PlayerInventory inv, String key) {
        boolean eigen = key.startsWith(ItemFactory.NS + ":");
        String id = key.substring(key.indexOf(':') + 1);
        Material mat = eigen ? null : Material.matchMaterial(key);
        ItemStack[] inhalt = inv.getStorageContents();
        for (int i = 0; i < inhalt.length; i++) {
            ItemStack st = inhalt[i];
            if (st == null || st.getType().isAir()) continue;
            if (eigen ? items.is(st, id) : st.getType() == mat && items.id(st).isEmpty()) return i;
        }
        return -1;
    }

    // ---- Abfragen für Befehle -----------------------------------------------------------------------

    /**
     * Ein Nachbar für die Liste im Rathaus: wer, wie gut befreundet und ob ein Umzug ansteht.
     *
     * @param geburtstag       "Geburtstag am 3. Mai" oder "Geburtstag: noch ein Geheimnis" (leer: hat keinen)
     * @param geburtstagGeheim den Geburtstag kennt der Spieler noch nicht
     */
    public record Eintrag(String id, String name, String beschreibung, int punkte, boolean packt, boolean fragt,
                          String geburtstag, boolean geburtstagGeheim) {
    }

    /** Die Nachbarn einer Stadt mit der Freundschaft zum Spieler (fürs Rathaus). */
    public List<Eintrag> eintraege(Stadt s, Player p) {
        Spielstand st = staende.get(p);
        List<Eintrag> out = new ArrayList<>();
        for (Stadt.Nachbar n : s.nachbarn()) {
            katalog.bewohner(n.id()).ifPresent(b -> {
                int punkte = st.beziehungen().containsKey(b.id()) ? st.beziehung(b.id()).punkte() : 0;
                out.add(new Eintrag(b.id(), b.name(), b.art() + " · " + b.charakter().name(), punkte, n.auszug() != null, n.fragt(),
                        geburtstagZeile(st, b), b.geburtstag() != null && !kenntGeburtstag(st, b)));
            });
        }
        return out;
    }

    /** Nachbarn einer Stadt mit der Freundschaft zum Spieler, für /pfote bewohner. */
    public List<String> liste(Stadt s, Player p) {
        Spielstand st = staende.get(p);
        List<String> zeilen = new ArrayList<>();
        for (Stadt.Nachbar n : s.nachbarn()) {
            katalog.bewohner(n.id()).ifPresent(b -> {
                int punkte = st.beziehungen().containsKey(b.id()) ? st.beziehung(b.id()).punkte() : 0;
                String tag = b.geburtstag() == null ? "" : kenntGeburtstag(st, b)
                        ? T.t("  · Geburtstag am {0}", Formate.tagMonat(b.geburtstag())) : T.t("  · Geburtstag noch unbekannt");
                String wort = n.spruch() == null ? "" : T.t("  · sagt jetzt „{0}“", n.spruch());
                String umzug = n.auszug() != null ? T.t("  · packt die Kisten") : n.fragt() ? T.t("  · möchte etwas besprechen") : "";
                zeilen.add(BewohnerKatalog.kurz(b) + "  " + Freundschaft.herzen(punkte) + "  " + Freundschaft.name(punkte)
                        + tag + wort + umzug);
            });
        }
        return zeilen;
    }

    /**
     * Für Admins (/pfote bewohner umzug): Der Nachbar möchte gleich fragen, ob ein Umzug in Ordnung wäre.
     * Ausziehen wird er trotzdem nur, wenn die Gründer:in zustimmt.
     */
    public boolean umzugFragen(Stadt s, String id) {
        LocalDate heute = zeit.moment(zeit.clock().now()).gameDay();
        boolean ok = s.aendern(id, n -> n.auszug() != null ? n : n.fragtNachUmzug(heute));
        if (ok) staedte.speichern();
        return ok;
    }

    // ---- Eine Stadt, solange jemand drin ist ---------------------------------------------------------

    /** Ein Nachbar auf Besuch im Haus: hingehen, drinnen warten, Rundgang, Urteil. */
    private static final class Besuch {
        enum Phase { HINWEG, WARTEN, RUNDGANG, URTEIL }

        final UUID gastgeber;
        /** Kommt zurück, wenn der Besuch ausfällt. */
        final ItemStack karte;
        Phase phase = Phase.HINWEG;
        long seit;
        Hausrundgang.Rundgang rundgang;
        int halt = -1;
        Gang gang;
        double y;
        long bis;
        boolean gesagt;

        Besuch(UUID gastgeber, ItemStack karte) {
            this.gastgeber = gastgeber;
            this.karte = karte;
        }

        Hausrundgang.Halt aktuell() {
            return rundgang.halte().get(halt);
        }
    }

    private final class Leben {
        final Stadt stadt;
        final StadtLayout layout;
        final Wege wege;
        final int mx;
        final int mz;
        final List<Figur> figuren = new ArrayList<>();
        /** Felder, auf denen gebaut wurde: Schlüssel → gemerkt bis Tick. */
        final Map<Long, Long> hindernisse = new HashMap<>();
        final Wege.Hindernis hindernis;
        long zuletzt;
        UUID bezug;
        boolean neu = true;
        boolean zimmerGeprueft;

        Leben(Stadt stadt) {
            this.stadt = stadt;
            this.layout = staedte.layout(stadt);
            this.wege = new Wege(layout);
            this.mx = stadt.zelle().mitteX();
            this.mz = stadt.zelle().mitteZ();
            StadtLayout.Punkt haus = layout.haus();
            this.hindernis = (x, z) -> {
                // das Haus wächst mit Brunos Ausbau: samt Dachüberstand, Hecken und Laternen umgehen
                int rand = stadt.hausStufe().breite() / 2 + 1;
                if (Math.abs(x - haus.x()) <= rand && Math.abs(z - haus.z()) <= rand) return true;
                Long bis = hindernisse.get(schluessel(x, z));
                return bis != null && bis > tick;
            };
            abgleichen();
        }

        /** Wer eingezogen oder ausgezogen ist, erscheint oder verschwindet. */
        void abgleichen() {
            List<Stadt.Nachbar> soll = stadt.nachbarn();
            figuren.removeIf(f -> {
                boolean weg = soll.stream().noneMatch(n -> n.id().equals(f.b.id()));
                if (weg) f.entfernen();
                return weg;
            });
            for (Stadt.Nachbar n : soll) {
                if (n.grundstueck() >= layout.grundstuecke().size()) continue;
                if (figuren.stream().anyMatch(f -> f.b.id().equals(n.id()))) continue;
                katalog.bewohner(n.id()).ifPresentOrElse(b -> figuren.add(new Figur(this, b, n.grundstueck())),
                        () -> log.warning(T.t("Stadt {0}: unbekannter Nachbar {1} (fehlt in bewohner.yml)", stadt.name(), n.id())));
            }
        }

        Optional<Figur> figur(String id) {
            return figuren.stream().filter(f -> f.b.id().equals(id)).findFirst();
        }

        Moment moment() {
            Player p = bezug == null ? null : Bukkit.getPlayer(bezug);
            return p != null ? zeit.moment(p) : zeit.moment(zeit.clock().now());
        }

        World welt() {
            return staedte.welt();
        }

        long schluessel(int x, int z) {
            return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        }

        /** Steht in der echten Welt etwas im Weg? (nur in geladenen Chunks; sonst gilt der Plan) */
        boolean frei(int x, int z) {
            World w = welt();
            int wx = mx + x;
            int wz = mz + z;
            if (w == null || !w.isChunkLoaded(wx >> 4, wz >> 4)) return true;
            int y = (int) Math.ceil(layout.gehY(x, z) - 0.01);
            Block fuss = w.getBlockAt(wx, y, wz);
            return fuss.isPassable() && fuss.getRelative(0, 1, 0).isPassable() && !fuss.getRelative(0, -1, 0).isPassable();
        }
    }

    // ---- Ein Nachbar ----------------------------------------------------------------------------------

    private final class Figur {
        final Leben leben;
        final Bewohner b;
        final int grundstueck;
        final SplittableRandom zufall;
        Zustand zustand = Zustand.STEHT;
        Ziel ziel = Ziel.ORT;
        Punkt zielFeld;
        Gang gang;
        double x;
        double y;
        double z;
        float yaw;
        long bis;
        long gedankeBis;
        UUID entity;
        UUID redet;
        int fehlversuche;
        /** Ob die Lampe im Häuschen gerade an ist (null = noch nicht abgeglichen). */
        Boolean licht;
        /** Zu Besuch bei der Gründer:in (oder auf dem Weg dorthin), sonst null. */
        Besuch besuch;
        /** Mitte des Grundstücks in der Welt; darunter liegt die Mitte des Zimmers. */
        final int[] mitte;
        /** Im Zimmer: der Weg (Felder relativ zur Zimmermitte) und was an seinem Ende passiert. */
        Gang innenGang;
        Innenziel innenZiel = Innenziel.STEHEN;
        /** Liegt im Bett und schläft. */
        boolean liegt;
        /** Wann aufgestanden wird, sobald Wachzeit ist (-1: noch nicht ausgewürfelt). */
        long aufwachen = -1;
        /** Frühestens dann geht es wieder ein paar Schritte durchs Zimmer. */
        long wandernAb;
        /** Durch die Haustür: hinaus oder herein, der wievielte Tick, und wie lange danach daheim. */
        boolean tuerHinaus;
        int tuerSchritt;
        long nachTuer;
        /** Wann die Tür im Zimmer wieder zugeht (0: sie ist zu). */
        long zimmertuerZu;
        /** Was gerade auf dem Türschild steht (null: noch nicht geschrieben). */
        Daheim schild;
        /** Nachts an der Tür: Erst ein zweites Klingeln weckt. */
        final Nachtklingel nachtklingel = new Nachtklingel();
        /** Nachts geweckt: Bis dann brennt das Licht. */
        long kurzWachBis;
        /** Zuletzt gesetztes Licht hinter den Fenstern und unter der Decke (-1: noch nicht gesetzt). */
        int fensterStufe = -1;
        int zimmerStufe = -1;

        Figur(Leben leben, Bewohner b, int grundstueck) {
            this.leben = leben;
            this.b = b;
            this.grundstueck = grundstueck;
            this.mitte = staedte.grundstueckMitte(leben.stadt, grundstueck);
            this.zufall = new SplittableRandom(b.id().hashCode() * 31L + leben.stadt.besitzer().hashCode() + System.nanoTime());
            if (b.charakter().wach(leben.moment().hour())) {
                // Die Stadt wacht auf: alle sind schon irgendwo unterwegs
                Punkt start = leben.layout.grundstueckTuer(grundstueck);
                Punkt wo = leben.wege.zufallsOrt(Wege.Ort.WIESE, start, zufall).orElse(start);
                setzen(leben.wege.mitAbstand(wo, besetzt(), leben.hindernis));
                warten(40, 300);
            } else {
                nachHause();
            }
        }

        Entity entity() {
            Entity e = entity == null ? null : Bukkit.getEntity(entity);
            return e != null && e.isValid() ? e : null;
        }

        void entfernen() {
            Entity e = entity();
            if (e != null) e.remove();
            entity = null;
            if (zustand == Zustand.TUER) staedte.nachbarHaustuer(leben.stadt, grundstueck, false);
            if (zimmertuerZu > 0) staedte.nachbarZimmertuer(leben.stadt, grundstueck, false);
            zimmertuerZu = 0;
        }

        /** Neu erscheinen (nach Hinlegen und Aufstehen: So stimmen Haltung und Blickrichtung gleich). */
        private void neuErscheinen() {
            Entity e = entity();
            if (e != null) e.remove();
            entity = null;
        }

        void tick() {
            Entity e = sichtbar();
            if (zimmertuerZu > 0 && tick >= zimmertuerZu) {
                zimmertuerZu = 0;
                staedte.nachbarZimmertuer(leben.stadt, grundstueck, false);
            }
            if (redet != null) {
                Player p = Bukkit.getPlayer(redet);
                if (p == null || !dialogs.inDialog(p)) {
                    redet = null;
                    if (zustand == Zustand.STEHT) bis = Math.max(bis, tick + 40);
                } else {
                    if (tick % 4 == 0) schauen(p);
                    return;
                }
            }
            if (gedankeBis > 0 && tick >= gedankeBis) {
                gedankeBis = 0;
                if (e instanceof Mannequin m) m.setDescription(beschreibung());
            }
            if (tick % 40 == 0 && !liegt && e instanceof LivingEntity le && le.getEquipment() != null) laterne(le);
            if (tick % 40 == 20) licht();
            if (tick % 40 == 30) schildPruefen();
            if (besuch != null && besuch.phase == Besuch.Phase.HINWEG && zustand != Zustand.GEHT) {
                // nach der Einladung: erst aus dem Zimmer, dann los zum Haus (klappt der Weg nicht, nach ein
                // paar Versuchen direkt hinein)
                if (zustand == Zustand.TUER) tuerTick(e);
                else if (zustand == Zustand.DAHEIM && hatZimmer()) aufbrechen(e);
                else if (tick >= bis || zustand == Zustand.DAHEIM) losgehen(staedte.hausTuer(leben.stadt), Ziel.BESUCH);
                return;
            }
            switch (zustand) {
                case DAHEIM -> daheim(e);
                case STEHT -> {
                    if (tick >= bis) entscheiden();
                    else if (tick % 10 == 0) umschauen(e);
                    if (tick % 200 == 0 && zufall.nextInt(4) == 0) gedanke(e);
                }
                case GEHT -> gehen(e);
                case BESUCH -> besuchen(e);
                case TUER -> tuerTick(e);
            }
        }

        /** Daheim und wach, im Bett (oder auf dem Weg dorthin) oder unterwegs? */
        Daheim jetzt() {
            if (zustand != Zustand.DAHEIM || besuch != null) return Daheim.UNTERWEGS;
            return b.charakter().wach(leben.moment().hour()) && !liegt ? Daheim.WACH : Daheim.SCHLAEFT;
        }

        /** Das Türschild sagt, ob der Nachbar daheim ist, schläft oder unterwegs ist. */
        private void schildPruefen() {
            if (!hatZimmer()) return;
            Daheim d = jetzt();
            if (d == schild) return;
            String text = switch (d) {
                case WACH -> T.t("ist daheim");
                case SCHLAEFT -> T.t("schläft gerade");
                case UNTERWEGS -> T.t("ist unterwegs");
            };
            if (staedte.nachbarSchild(leben.stadt, grundstueck, b.name(), text)) schild = d;
        }

        /** Besuch kommt: Wer wach im Zimmer ist, geht zur Tür (und grüßt, sobald der Besuch drin ist). */
        void empfangen(boolean gruss) {
            if (zustand != Zustand.DAHEIM || liegt || redet != null || !hatZimmer()) return;
            if (innenGang != null && innenZiel == Innenziel.BETT) return; // auf dem Weg ins Bett
            bis = Math.max(bis, tick + 600);
            innenLos(Nachbarzimmer.EMPFANG, Innenziel.STEHEN);
            Entity e = entity();
            if (gruss && e != null) denken(e, zufall.nextBoolean() ? T.t("Oh, Besuch!") : T.t("Schön, dass du da bist!"));
        }

        /**
         * Die Lampen im Zimmer sind aus, solange der Nachbar schläft (oder schlafen geht), und die Fenster
         * draußen leuchten so hell wie die Lampen drinnen: Abends sind die Häuschen erleuchtet, und eins
         * nach dem anderen wird dunkel, wenn die Nachbarn ins Bett gehen.
         */
        private void licht() {
            boolean an = !liegt && (zustand != Zustand.DAHEIM || b.charakter().wach(leben.moment().hour())) || tick < kurzWachBis;
            if ((licht == null || licht != an) && zimmermoebel.licht(leben.stadt, b, an)) licht = an;
            if (!hatZimmer()) return;
            int fenster = an ? zimmermoebel.fensterlicht(b) : 0;
            int zimmer = an ? Nachbarzimmer.LICHT_WACH : Nachbarzimmer.LICHT_NACHT;
            if (fenster == fensterStufe && zimmer == zimmerStufe) return;
            if (staedte.nachbarLicht(leben.stadt, grundstueck, zimmer, fenster)) {
                fensterStufe = fenster;
                zimmerStufe = zimmer;
            }
        }

        private void laterne(LivingEntity le) {
            dev.pfotenhain.fest.Laternen.tragen(le, b.id(), laternen.getAsBoolean());
        }

        private void daheim(Entity e) {
            boolean wach = b.charakter().wach(leben.moment().hour());
            if (!hatZimmer()) {
                imHaeuschen(e, wach);
                return;
            }
            if (innenGang != null) {
                innenSchritt(e);
                return;
            }
            if (liegt) {
                if (tick % 40 == 0 && e instanceof Mannequin m && gedankeBis == 0) m.setDescription(Component.text("Zzz …", GEDANKE));
                if (!wach) {
                    aufwachen = -1;
                } else if (aufwachen < 0) {
                    aufwachen = tick + zufall.nextInt(20, 1200); // nicht alle stehen in derselben Sekunde auf
                } else if (tick >= aufwachen) {
                    aufstehen();
                }
                return;
            }
            if (!wach) { // Schlafenszeit: ab ins Bett
                if (!innenLos(Nachbarzimmer.BETTKANTE, Innenziel.BETT)) hinlegen();
                return;
            }
            if (tick < bis || tick % 20 != 0) {
                if (tick % 10 == 0) umschauen(e);
                if (tick % 20 == 0 && tick >= wandernAb && zufall.nextInt(6) == 0) herumgehen();
                return;
            }
            if (regenPause()) {
                bis = tick + 1200;
                return;
            }
            if (besuchDrinnen()) { // wer Besuch hat, bleibt da
                bis = tick + 200;
                return;
            }
            // raus aus dem Haus: zur Tür und hinaus
            if (!innenLos(Nachbarzimmer.EINGANG, Innenziel.TUER)) hinausStarten();
        }

        /** Ohne Zimmer (bis zum Umbau): im Häuschen von früher stehen und bei Wachzeit hinaus. */
        private void imHaeuschen(Entity e, boolean wach) {
            if (tick % 40 == 0 && e instanceof Mannequin m && !wach && gedankeBis == 0) {
                m.setDescription(Component.text("Zzz …", GEDANKE));
            }
            if (tick < bis || tick % 20 != 0) {
                if (tick % 10 == 0) umschauen(e);
                return;
            }
            if (!wach || regenPause()) {
                bis = tick + 1200;
                return;
            }
            setzen(leben.layout.grundstueckTuer(grundstueck));
            yaw = 0f;
            if (e instanceof Mannequin m) m.setDescription(beschreibung());
            warten(20, 60);
        }

        // ---- Im Zimmer ---------------------------------------------------------------------------------

        /** Nach einer Einladung: aufstehen (falls nötig), zur Tür gehen und hinaus. */
        private void aufbrechen(Entity e) {
            if (liegt) aufstehen();
            if (innenGang != null && innenZiel == Innenziel.TUER) {
                innenSchritt(e);
            } else if (!innenLos(Nachbarzimmer.EINGANG, Innenziel.TUER)) {
                hinausStarten();
            }
        }

        /** Das Feld im Zimmer, auf dem die Figur gerade steht (relativ zur Zimmermitte). */
        private Punkt innenFeld() {
            return new Punkt((int) Math.floor(x) - mitte[0], (int) Math.floor(z) - mitte[1]);
        }

        /** Kann man im Zimmer über dieses Feld gehen? Bett, Hobby-Block und Möbel stehen im Weg. */
        private boolean innenFrei(int ix, int iz) {
            if (!Nachbarzimmer.begehbar(ix, iz)) return false;
            int wx = mitte[0] + ix;
            int wz = mitte[1] + iz;
            return !zimmermoebel.imWeg(wx, Nachbarzimmer.Y + 1, wz) && !zimmermoebel.imWeg(wx, Nachbarzimmer.Y + 2, wz);
        }

        /**
         * Los zu einem Feld im Zimmer. Ist man schon da, passiert gleich, was dort passieren soll.
         *
         * @return false, wenn es keinen Weg gibt
         */
        private boolean innenLos(Nachbarzimmer.Pos nach, Innenziel was) {
            Punkt von = innenFeld();
            Punkt ziel = new Punkt(nach.x(), nach.z());
            List<Punkt> weg = Innenweg.suchen(von, ziel, this::innenFrei, 200);
            if (weg.isEmpty()) return false;
            innenZiel = was;
            if (weg.size() < 2) {
                innenGang = null;
                innenAngekommen();
            } else {
                innenGang = new Gang(weg);
            }
            return true;
        }

        private void innenSchritt(Entity e) {
            innenGang.schritt(tempo() * 0.8);
            x = mitte[0] + innenGang.x();
            z = mitte[1] + innenGang.z();
            y = Nachbarzimmer.Y + 1;
            yaw = innenGang.blick();
            if (e != null) {
                e.teleport(new Location(e.getWorld(), x, y, z, yaw, 0f));
                if (e instanceof LivingEntity le) le.setBodyYaw(yaw);
            }
            if (innenGang.fertig()) {
                innenGang = null;
                innenAngekommen();
            }
        }

        private void innenAngekommen() {
            switch (innenZiel) {
                case BETT -> hinlegen();
                case TUER -> hinausStarten();
                case STEHEN -> wandernAb = tick + 20L * zufall.nextInt(15, 50);
            }
        }

        /** Ein paar Schritte durchs Zimmer, zu einem freien Feld. */
        private void herumgehen() {
            Punkt hier = innenFeld();
            for (int versuch = 0; versuch < 8; versuch++) {
                int ix = zufall.nextInt(-Nachbarzimmer.HALB, Nachbarzimmer.HALB + 1);
                int iz = zufall.nextInt(-Nachbarzimmer.HALB, Nachbarzimmer.HALB + 1);
                if ((ix == hier.x() && iz == hier.z()) || !innenFrei(ix, iz)) continue;
                if (innenLos(new Nachbarzimmer.Pos(ix, 1, iz), Innenziel.STEHEN)) return;
            }
            wandernAb = tick + 200;
        }

        /** Ins Bett: Der Kopf liegt auf dem Kissen, das Licht geht aus. */
        private void hinlegen() {
            Nachbarzimmer.Pos k = Nachbarzimmer.BETT_KOPF;
            Location l = staedte.imNachbarzimmer(leben.stadt, grundstueck, k.x() + 0.5, Nachbarzimmer.SCHLAF_HOEHE,
                    k.z() + 0.5 + Nachbarzimmer.SCHLAF_VERSATZ, Nachbarzimmer.SCHLAF_YAW);
            x = l.getX();
            y = l.getY();
            z = l.getZ();
            yaw = Nachbarzimmer.SCHLAF_YAW;
            zustand = Zustand.DAHEIM;
            innenGang = null;
            liegt = true;
            aufwachen = -1;
            licht = null;
            neuErscheinen();
        }

        /** Aus dem Bett: an der Bettkante stehen, mit Blick ins Zimmer. */
        private void aufstehen() {
            Location l = staedte.imNachbarzimmer(leben.stadt, grundstueck, Nachbarzimmer.BETTKANTE, 270f);
            x = l.getX();
            y = l.getY();
            z = l.getZ();
            yaw = 270f;
            liegt = false;
            aufwachen = -1;
            licht = null;
            bis = Math.max(bis, tick + 20L * zufall.nextInt(10, 40)); // erst mal wach werden
            wandernAb = tick + 100;
            neuErscheinen();
            Entity e = sichtbar();
            if (e != null) denken(e, T.t("Hach, gut geschlafen!"));
        }

        // ---- Durch die Haustür -------------------------------------------------------------------------

        /** Aus dem Zimmer: Die Haustür geht auf, und die Figur tritt aus dem Rahmen vors Häuschen. */
        private void hinausStarten() {
            staedte.nachbarZimmertuer(leben.stadt, grundstueck, true);
            zimmertuerZu = tick + 12;
            Location rahmen = staedte.nachbarTuerRahmen(leben.stadt, grundstueck);
            x = rahmen.getX();
            y = rahmen.getY();
            z = rahmen.getZ();
            yaw = 0f;
            innenGang = null;
            zustand = Zustand.TUER;
            tuerHinaus = true;
            tuerSchritt = 0;
            Entity e = entity();
            if (e != null) {
                e.teleport(new Location(e.getWorld(), x, y, z, yaw, 0f));
                if (e instanceof LivingEntity le) le.setBodyYaw(yaw);
                if (e instanceof Mannequin m && gedankeBis == 0) m.setDescription(beschreibung());
            }
            staedte.nachbarHaustuer(leben.stadt, grundstueck, true);
        }

        /** Nach Hause: vor der Tür stehen bleiben, die Tür geht auf, und hinein. Danach {@code dauer} Ticks daheim. */
        private void heimkommen(long dauer) {
            Location vor = staedte.nachbarTuer(leben.stadt, grundstueck);
            if (!hatZimmer() || Math.hypot(x - vor.getX(), z - vor.getZ()) > 2.5) { // weit weg (kein Weg): gleich hinein
                nachHause();
                bis = tick + dauer;
                return;
            }
            x = vor.getX();
            y = vor.getY();
            z = vor.getZ();
            yaw = 180f;
            zustand = Zustand.TUER;
            tuerHinaus = false;
            tuerSchritt = 0;
            nachTuer = dauer;
            staedte.nachbarHaustuer(leben.stadt, grundstueck, true);
        }

        /** Ein Schritt durch die offene Haustür: erst kurz stehen, dann gehen, dann geht die Tür zu. */
        private void tuerTick(Entity e) {
            tuerSchritt++;
            Location rahmen = staedte.nachbarTuerRahmen(leben.stadt, grundstueck);
            Location vor = staedte.nachbarTuer(leben.stadt, grundstueck);
            Location von = tuerHinaus ? rahmen : vor;
            Location nach = tuerHinaus ? vor : rahmen;
            double t = Math.min(1.0, Math.max(0, tuerSchritt - TUER_WARTEN) / (double) TUER_GEHEN);
            x = von.getX() + (nach.getX() - von.getX()) * t;
            y = von.getY() + (nach.getY() - von.getY()) * t;
            z = von.getZ() + (nach.getZ() - von.getZ()) * t;
            yaw = tuerHinaus ? 0f : 180f;
            if (e != null && tuerSchritt <= TUER_WARTEN + TUER_GEHEN) {
                e.teleport(new Location(e.getWorld(), x, y, z, yaw, 0f));
                if (e instanceof LivingEntity le) le.setBodyYaw(yaw);
            }
            if (tuerSchritt < TUER_WARTEN + TUER_GEHEN + 4) return;
            staedte.nachbarHaustuer(leben.stadt, grundstueck, false);
            if (tuerHinaus) {
                zustand = Zustand.STEHT;
                setzen(leben.layout.grundstueckTuer(grundstueck));
                warten(20, 60);
            } else {
                drinnenAnkommen();
            }
        }

        /** Durch die Tür ins Zimmer: an der Tür stehen, dann in die Mitte (oder gleich ins Bett). */
        private void drinnenAnkommen() {
            Location ein = staedte.nachbarEingang(leben.stadt, grundstueck);
            x = ein.getX();
            y = ein.getY();
            z = ein.getZ();
            yaw = 180f;
            zustand = Zustand.DAHEIM;
            bis = tick + nachTuer;
            wandernAb = tick + 60;
            Entity e = entity();
            if (e != null) {
                e.teleport(new Location(e.getWorld(), x, y, z, yaw, 0f));
                if (e instanceof LivingEntity le) le.setBodyYaw(yaw);
            }
            staedte.nachbarZimmertuer(leben.stadt, grundstueck, true);
            zimmertuerZu = tick + 12;
            if (!b.charakter().wach(leben.moment().hour())) {
                if (!innenLos(Nachbarzimmer.BETTKANTE, Innenziel.BETT)) hinlegen();
            } else {
                innenLos(Nachbarzimmer.STEHPLATZ, Innenziel.STEHEN);
            }
        }

        /** Wer Regen nicht mag, legt bei Regen und Schnee öfter eine Pause zu Hause ein. */
        private boolean regenPause() {
            Moment m = leben.moment();
            if (m.weather() == WeatherForecast.Weather.KLAR) return false;
            return b.charakter().regenScheu() && zufall.nextInt(3) > 0;
        }

        private void entscheiden() {
            if (!b.charakter().wach(leben.moment().hour())) {
                losgehen(leben.layout.grundstueckTuer(grundstueck), Ziel.HEIM);
                return;
            }
            if (regenPause()) {
                losgehen(leben.layout.grundstueckTuer(grundstueck), Ziel.PAUSE);
                return;
            }
            String ort = laternen.getAsBoolean() && zufall.nextInt(10) < 7 ? "platz" : gewichtet(b.charakter().orte());
            if (ort.equals("zuhause")) {
                losgehen(leben.layout.grundstueckTuer(grundstueck), Ziel.PAUSE);
                return;
            }
            Punkt von = feld();
            Punkt nach = switch (ort) {
                case "nachbarn" -> {
                    List<Figur> andere = leben.figuren.stream().filter(o -> o != this).toList();
                    if (andere.isEmpty()) yield leben.wege.zufallsOrt(Wege.Ort.PLATZ, von, zufall).orElse(null);
                    Punkt t = leben.layout.grundstueckTuer(andere.get(zufall.nextInt(andere.size())).grundstueck);
                    yield new Punkt(t.x() + zufall.nextInt(-2, 3), t.z() + zufall.nextInt(1, 3));
                }
                case "besuch" -> {
                    Punkt t = staedte.hausTuer(leben.stadt);
                    yield new Punkt(t.x() + zufall.nextInt(-3, 4), t.z() + zufall.nextInt(1, 4));
                }
                default -> leben.wege.zufallsOrt(Wege.Ort.valueOf(ort.toUpperCase(Locale.ROOT)), von, zufall).orElse(null);
            };
            if (nach == null) {
                warten(60, 140);
                return;
            }
            losgehen(leben.wege.mitAbstand(nach, besetzt(), leben.hindernis), Ziel.ORT);
        }

        /** Wo die anderen draußen gerade stehen oder hinwollen: Dort stellt sich niemand dazu. */
        private List<Punkt> besetzt() {
            return leben.figuren.stream()
                    .filter(o -> o != this && (o.zustand == Zustand.STEHT || o.zustand == Zustand.GEHT))
                    .map(o -> o.zustand == Zustand.GEHT && o.zielFeld != null ? o.zielFeld : o.feld())
                    .toList();
        }

        private String gewichtet(Map<String, Integer> gewichte) {
            int summe = gewichte.values().stream().mapToInt(Integer::intValue).sum();
            if (summe <= 0) return "wiese";
            int wurf = zufall.nextInt(summe);
            for (Map.Entry<String, Integer> e : gewichte.entrySet()) {
                wurf -= e.getValue();
                if (wurf < 0) return e.getKey();
            }
            return "wiese";
        }

        private void losgehen(Punkt nach, Ziel art) {
            List<Punkt> weg = leben.wege.suchen(feld(), nach, leben.hindernis);
            if (weg.size() < 2) {
                if (art != Ziel.ORT && weg.size() == 1) {
                    ziel = art;
                    ankommen();
                    return;
                }
                if (++fehlversuche > 4 && art != Ziel.ORT) {
                    // kein Weg nach Hause: einfach heimgehen
                    fehlversuche = 0;
                    ziel = art;
                    ankommen();
                    return;
                }
                warten(60, 160);
                return;
            }
            fehlversuche = 0;
            gang = new Gang(weg);
            zielFeld = weg.getLast();
            ziel = art;
            zustand = Zustand.GEHT;
        }

        private void gehen(Entity e) {
            double[] vor = gang.voraus(0.7);
            int vx = (int) Math.floor(vor[0]);
            int vz = (int) Math.floor(vor[1]);
            Punkt jetzt = feld();
            if ((vx != jetzt.x() || vz != jetzt.z()) && !leben.frei(vx, vz)) {
                leben.hindernisse.put(leben.schluessel(vx, vz), tick + HINDERNIS_DAUER);
                setzen(jetzt);
                if (zielFeld != null) losgehen(zielFeld, ziel);
                else warten(40, 100);
                return;
            }
            gang.schritt(tempo());
            x = leben.mx + gang.x();
            z = leben.mz + gang.z();
            double zielY = leben.layout.gehY((int) Math.floor(gang.x()), (int) Math.floor(gang.z()));
            y += Math.max(-0.25, Math.min(0.25, zielY - y));
            yaw = gang.blick();
            if (e != null) {
                e.teleport(new Location(e.getWorld(), x, y, z, yaw, 0f));
                if (e instanceof LivingEntity le) le.setBodyYaw(yaw);
            }
            if (gang.fertig()) ankommen();
        }

        private double tempo() {
            return b.charakter().gehen();
        }

        private void ankommen() {
            gang = null;
            switch (ziel) {
                case HEIM -> heimkommen(200);
                case PAUSE -> heimkommen(20L * zufall.nextInt(45, 120));
                case ORT -> {
                    zustand = Zustand.STEHT;
                    warten(300, 900);
                    if (zufall.nextInt(3) == 0) gedanke(entity());
                }
                case BESUCH -> hinein();
            }
        }

        // ---- Zu Besuch -------------------------------------------------------------------------------

        /** Vor der Haustür angekommen: anklopfen und hinein. */
        private void hinein() {
            Optional<Location> drin = besuch == null || gastgeber == null ? Optional.empty() : gastgeber.eingang(leben.stadt);
            if (drin.isEmpty()) {
                besuchAbbrechen();
                return;
            }
            Location tuer = staedte.tuer(leben.stadt);
            if (tuer.getWorld() != null) tuer.getWorld().playSound(tuer, org.bukkit.Sound.BLOCK_WOODEN_DOOR_OPEN, 0.8f, 1f);
            Location l = drin.get();
            x = l.getX();
            y = l.getY();
            z = l.getZ();
            yaw = 180f;
            zustand = Zustand.BESUCH;
            besuch.phase = Besuch.Phase.WARTEN;
            besuch.seit = tick;
            Entity e = entity();
            if (e != null) e.teleport(new Location(e.getWorld(), x, y, z, yaw, 0f));
            denken(e, T.t("Hallo? Ich bin da!"));
        }

        private void besuchen(Entity e) {
            Player gast = Bukkit.getPlayer(besuch.gastgeber);
            switch (besuch.phase) {
                case WARTEN -> {
                    if (gast != null && gastgeber.drinnen(gast, leben.stadt) && e != null) {
                        rundgangStarten();
                    } else if (gast == null || tick - besuch.seit > BESUCH_WARTEN) {
                        besuchAbbrechen();
                    } else {
                        if (tick % 10 == 0) umschauen(e);
                        if (tick % 400 == 200) denken(e, zufall.nextBoolean() ? T.t("Ob noch jemand kommt?") : T.t("Hübsch hier …"));
                    }
                }
                case RUNDGANG -> rundgangSchritt(e);
                case URTEIL -> urteilen(e, gast);
                default -> { }
            }
        }

        private void rundgangStarten() {
            Optional<Hausrundgang.Rundgang> r = gastgeber.rundgang(leben.stadt, b, new Location(leben.welt(), x, y, z));
            if (r.isEmpty()) {
                besuchAbbrechen();
                return;
            }
            besuch.rundgang = r.get();
            besuch.phase = Besuch.Phase.RUNDGANG;
            besuch.halt = -1;
            besuch.bis = tick + 40;
            denken(entity(), T.t("Dann schau ich mich mal um!"));
        }

        private void rundgangSchritt(Entity e) {
            if (besuch.gang != null) {
                besuch.gang.schritt(tempo());
                x = besuch.gang.x();
                z = besuch.gang.z();
                y = besuch.y;
                yaw = besuch.gang.blick();
                if (e != null) {
                    e.teleport(new Location(e.getWorld(), x, y, z, yaw, 0f));
                    if (e instanceof LivingEntity le) le.setBodyYaw(yaw);
                }
                if (besuch.gang.fertig()) {
                    besuch.gang = null;
                    angekommen(e);
                }
                return;
            }
            if (tick < besuch.bis) return;
            besuch.halt++;
            if (besuch.halt >= besuch.rundgang.halte().size()) {
                besuch.phase = Besuch.Phase.URTEIL;
                besuch.seit = tick;
                return;
            }
            Hausrundgang.Halt h = besuch.aktuell();
            besuch.y = h.y();
            if (h.weg().size() >= 2) {
                besuch.gang = new Gang(h.weg());
                return;
            }
            // über die Leiter: hinauf auf den Dachboden oder hinunter in den Keller (oder zurück)
            x = h.stehen().x() + 0.5;
            z = h.stehen().z() + 0.5;
            y = h.y();
            if (e != null) {
                e.teleport(new Location(e.getWorld(), x, y, z, yaw, 0f));
                e.getWorld().playSound(e.getLocation(), org.bukkit.Sound.BLOCK_LADDER_STEP, 0.7f, 1f);
            }
            angekommen(e);
        }

        /** An einem Halt: hinschauen, etwas denken, kurz stehen bleiben. */
        private void angekommen(Entity e) {
            Hausrundgang.Halt h = besuch.aktuell();
            if (e != null && h.schauen() != null) {
                Vector dir = h.schauen().toVector().subtract(e.getLocation().add(0, 1.62, 0).toVector());
                yaw = (float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ()));
                float pitch = (float) Math.toDegrees(-Math.atan2(dir.getY(), Math.hypot(dir.getX(), dir.getZ())));
                e.setRotation(yaw, Math.max(-40f, Math.min(40f, pitch)));
                if (e instanceof LivingEntity le) le.setBodyYaw(yaw);
            }
            denken(e, h.gedanke());
            besuch.bis = tick + 70 + zufall.nextInt(30);
        }

        /** Am Ende: sagen, wie es gefallen hat (sobald die Gründer:in drinnen ist und gerade nicht redet). */
        private void urteilen(Entity e, Player gast) {
            Hausbewertung.Ergebnis urteil = besuch.rundgang.urteil();
            if (besuch.gesagt) {
                if (tick >= besuch.bis) besuchBeenden();
                return;
            }
            if (gast == null || e == null || !gastgeber.drinnen(gast, leben.stadt) || dialogs.inDialog(gast)) {
                if (tick - besuch.seit > BESUCH_WARTEN) {
                    if (gast != null) {
                        urteilMerken(gast, urteil);
                        gast.sendMessage(Component.text(T.t("{0} war bei dir zu Besuch und gibt deinem Haus {1}.", b.name(), Stadtbericht.pfotenText(urteil.pfoten())), SANFT));
                    }
                    besuchBeenden();
                } else if (tick % 10 == 0) {
                    umschauen(e);
                }
                return;
            }
            LocalDate heute = zeit.moment(gast).gameDay();
            Spielstand.Beziehung bz = staende.get(gast).beziehung(b.id());
            urteilMerken(gast, urteil);
            Map<String, String> v = vars(this, bz, heute);
            v.put("pfoten", Integer.toString(urteil.pfoten()));
            v.put("haus_lob", urteil.lob());
            v.put("haus_tipp", urteil.tipp());
            besuch.gesagt = true;
            besuch.bis = tick + 60;
            redet = gast.getUniqueId();
            gespraech.put(gast.getUniqueId(), this);
            schauen(gast);
            dialogs.start(gast, b.dialog("besuch.urteil." + urteil.stufe()), b.npc(), e, v);
        }

        private void urteilMerken(Player gast, Hausbewertung.Ergebnis urteil) {
            Spielstand st = staende.get(gast);
            int pfoten = urteil.pfoten();
            st.beziehung(b.id()).plus(BESUCH_FREUNDSCHAFT + (pfoten >= 4 ? 1 : 0));
            st.notiz(BESUCH_PFOTEN, Integer.toString(pfoten));
            st.notiz(BESUCH_GAST, b.name());
            st.notiz(BESUCH_ANZAHL, Integer.toString(st.notizZahl(BESUCH_ANZAHL) + 1));
            if (pfoten > st.notizZahl(BESUCH_BESTE)) st.notiz(BESUCH_BESTE, Integer.toString(pfoten));
            tagebuch.erlebt(gast, Erlebnis.BESUCH, T.t("{0} war zu Besuch: {1}{2} für mein Haus.", b.name(), pfoten, (pfoten == 1 ? T.t(" Pfote") : T.t(" Pfoten"))));
            gastgeber.nachBesuch(gast, leben.stadt, b, urteil);
        }

        /** Der Besuch ist vorbei: zur Haustür hinaus und weiter wie immer. */
        private void besuchBeenden() {
            besuch = null;
            Location tuer = staedte.tuer(leben.stadt);
            if (tuer.getWorld() != null) tuer.getWorld().playSound(tuer, org.bukkit.Sound.BLOCK_WOODEN_DOOR_CLOSE, 0.8f, 1f);
            yaw = 0f;
            setzen(staedte.hausTuer(leben.stadt));
            denken(entity(), T.t("Danke für die Einladung!"));
            warten(60, 120);
        }

        /** Es wird nichts aus dem Besuch: Karte zurück, und man darf heute noch einmal einladen. */
        private void besuchAbbrechen() {
            Besuch bs = besuch;
            Player gast = Bukkit.getPlayer(bs.gastgeber);
            if (gast != null) {
                geben.accept(gast, bs.karte);
                staende.get(gast).notiz(BESUCH_TAG, null);
                gast.sendActionBar(Component.text(T.t("{0} ist wieder nach Hause gegangen. Die Karte bekommst du zurück.", b.name()), SANFT));
            }
            if (zustand == Zustand.BESUCH) {
                besuchBeenden();
            } else {
                besuch = null;
            }
        }

        /**
         * Sofort nach Hause, ohne Weg und Tür: ins Zimmer, mitten hinein, mit Blick zur Tür, oder gleich ins
         * Bett, wenn Schlafenszeit ist (ohne Zimmer: ins Häuschen von früher).
         */
        void nachHause() {
            innenGang = null;
            if (hatZimmer() && !b.charakter().wach(leben.moment().hour())) {
                bis = tick + 200;
                hinlegen();
                return;
            }
            if (liegt) {
                liegt = false;
                neuErscheinen();
            }
            Location drin;
            if (hatZimmer()) {
                drin = staedte.imNachbarzimmer(leben.stadt, grundstueck, Nachbarzimmer.STEHPLATZ, 0f);
            } else {
                StadtLayout.Punkt g = leben.layout.grundstuecke().get(grundstueck);
                drin = new Location(leben.welt(), leben.mx + g.x() + 0.5, leben.layout.hoehe(g.x(), g.z()) + 1.0625,
                        leben.mz + g.z() + 0.5, 0f, 0f);
            }
            x = drin.getX();
            y = drin.getY();
            z = drin.getZ();
            yaw = 0f;
            zustand = Zustand.DAHEIM;
            bis = tick + 200;
            Entity e = entity();
            if (e != null) e.teleport(new Location(e.getWorld(), x, y, z, yaw, 0f));
        }

        /** Wohnt der Nachbar schon im Zimmer unter seinem Häuschen? */
        boolean hatZimmer() {
            return leben.stadt.nachbar(b.id()).map(Stadt.Nachbar::hatZimmer).orElse(false);
        }

        /** Ist gerade jemand zu Besuch im Zimmer? */
        boolean besuchDrinnen() {
            World w = leben.welt();
            if (w == null || !hatZimmer()) return false;
            for (Player p : w.getPlayers()) {
                Optional<StadtService.Nachbartuer> t = staedte.nachbarzimmerBei(p.getLocation());
                if (t.isPresent() && t.get().grundstueck() == grundstueck && t.get().stadt().besitzer().equals(leben.stadt.besitzer())) {
                    return true;
                }
            }
            return false;
        }

        private void setzen(Punkt p) {
            x = leben.mx + p.x() + 0.5;
            z = leben.mz + p.z() + 0.5;
            y = leben.layout.gehY(p.x(), p.z());
            zustand = Zustand.STEHT;
            Entity e = entity();
            if (e != null) e.teleport(new Location(e.getWorld(), x, y, z, yaw, 0f));
        }

        private void warten(int min, int max) {
            zustand = Zustand.STEHT;
            bis = tick + zufall.nextInt(min, max + 1);
        }

        /** Das Feld im Stadtplan, auf dem man gerade steht (daheim und in der Tür: vor der Tür). */
        Punkt feld() {
            if (zustand == Zustand.DAHEIM || zustand == Zustand.TUER) return leben.layout.grundstueckTuer(grundstueck);
            return new Punkt((int) Math.floor(x) - leben.mx, (int) Math.floor(z) - leben.mz);
        }

        void schauen(Player p) {
            Entity e = entity();
            if (e == null || liegt) return;
            Vector dir = p.getEyeLocation().toVector().subtract(e.getLocation().add(0, 1.62, 0).toVector());
            float ya = (float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ()));
            float pi = (float) Math.toDegrees(-Math.atan2(dir.getY(), Math.hypot(dir.getX(), dir.getZ())));
            e.setRotation(ya, Math.max(-30f, Math.min(30f, pi)));
        }

        private void umschauen(Entity e) {
            if (e == null || liegt) return;
            Player naechster = null;
            double best = 6 * 6;
            for (Player p : e.getLocation().getNearbyPlayers(6)) {
                double d = p.getLocation().distanceSquared(e.getLocation());
                if (d < best) {
                    best = d;
                    naechster = p;
                }
            }
            if (naechster != null) schauen(naechster);
            else if (zufall.nextInt(12) == 0) e.setRotation(yaw + zufall.nextInt(-50, 51), 0f);
        }

        private void gedanke(Entity e) {
            if (!(e instanceof Mannequin m) || b.charakter().gedanken().isEmpty()) return;
            Stadt.Nachbar n = leben.stadt.nachbar(b.id()).orElse(null);
            String text;
            if (n != null && n.auszug() != null) {
                text = zufall.nextBoolean() ? T.t("Kisten packen …") : T.t("Hab ich alles?");
            } else if (n != null && n.fragt() && zufall.nextBoolean()) {
                text = T.t("Ob ich weiterziehe …?");
            } else {
                text = b.charakter().gedanken().get(zufall.nextInt(b.charakter().gedanken().size()))
                        .replace("{spruch}", spruch(leben.stadt, b));
            }
            denken(m, text);
        }

        /** Ein Gedanke erscheint unter dem Namen, mit dem Zeichen des Charakters. */
        private void denken(Entity e, String text) {
            if (!(e instanceof Mannequin m)) return;
            m.setDescription(Component.text(text, GEDANKE));
            gedankeBis = tick + 80;
            Location kopf = m.getLocation().add(0, 2.2, 0);
            switch (b.charakter().zeichen()) {
                case "noten" -> m.getWorld().spawnParticle(Particle.NOTE, kopf, 1, 0.2, 0.1, 0.2, 1.0);
                case "glitzer" -> m.getWorld().spawnParticle(Particle.END_ROD, kopf, 3, 0.25, 0.15, 0.25, 0.005);
                case "buchstaben" -> m.getWorld().spawnParticle(Particle.ENCHANT, kopf.add(0, 0.3, 0), 8, 0.3, 0.2, 0.3, 0.4);
                default -> { }
            }
        }

        private Component beschreibung() {
            return Component.text(b.art() + " · " + b.charakter().name(), GEDANKE);
        }

        /** Erzeugt die Figur, sobald ihr Chunk geladen ist. */
        private Entity sichtbar() {
            Entity e = entity();
            if (e != null) return e;
            entity = null;
            World w = leben.welt();
            if (w == null || !w.isChunkLoaded((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4)) return null;
            Mannequin m = w.spawn(new Location(w, x, y, z, yaw, 0f), Mannequin.class, mq -> {
                mq.setPersistent(false);
                mq.setInvulnerable(true);
                mq.setImmovable(true);
                mq.setGravity(false);
                mq.setSilent(true);
                mq.customName(Component.text(b.name(), TextColor.fromHexString(b.farbe())));
                mq.setCustomNameVisible(true);
                mq.setDescription(liegt || zustand == Zustand.DAHEIM && !b.charakter().wach(leben.moment().hour())
                        ? Component.text("Zzz …", GEDANKE) : beschreibung());
                // Liegend im Bett: Körper und Kopf zeigen gleich beim Erscheinen in dieselbe Richtung
                mq.setRotation(yaw, 0f);
                mq.setBodyYaw(yaw);
                if (liegt) mq.setPose(Pose.SLEEPING, true);
                mq.setProfile(ResolvableProfile.resolvableProfile()
                        .skinPatch(s -> s.body(Key.key("pfotenhain", "entity/npc/" + b.id()))
                                .model(b.schmal() ? PlayerTextures.SkinModel.SLIM : PlayerTextures.SkinModel.CLASSIC))
                        .build());
                mq.getPersistentDataContainer().set(tag, PersistentDataType.STRING, leben.stadt.besitzer() + "/" + b.id());
            });
            entity = m.getUniqueId();
            return m;
        }
    }

    /** Für Tests und /pfote bewohner: wer wohnt wo (Stadtname → Namen). */
    public Map<String, List<String>> uebersicht() {
        Map<String, List<String>> m = new java.util.TreeMap<>();
        for (Stadt s : staedte.alle()) {
            m.put(s.name(), s.nachbarn().stream().map(n -> katalog.bewohner(n.id()).map(Bewohner::name).orElse(n.id()))
                    .sorted(Comparator.naturalOrder()).toList());
        }
        return m;
    }
}
