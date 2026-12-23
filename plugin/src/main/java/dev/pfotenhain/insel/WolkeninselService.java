package dev.pfotenhain.insel;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.PfotenhainConfig;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.moebel.Moebel;
import dev.pfotenhain.moebel.MoebelKatalog;
import dev.pfotenhain.moebel.MoebelService;
import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.npc.NpcService;
import dev.pfotenhain.post.PostService;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.tagebuch.Erlebnis;
import dev.pfotenhain.tagebuch.Notiz;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Ausflüge zur Wolkeninsel mit Greta. In der Lindengasse bucht man bei Greta eine Fahrt; wer in den
 * nächsten Sekunden dazubucht, fliegt mit (bis zu vier). Auf der Insel wartet Greta neben dem Ballon,
 * dort leben eigene Fische und Insekten, und jede Fahrt hat eine gemeinsame {@link Aufgabe}. Zurück
 * geht es bei Greta oder spätestens nach der Flugzeit.
 *
 * <p>Die Inseln selbst ändern sich nie (Spieler können dort nichts abbauen); ein Ausflug belegt nur
 * einen ihrer {@link Inselplan#PLAETZE Plätze}. Ausflüge leben nur im Speicher: Nach einem Neustart
 * landet, wer noch auf einer Insel stand, wieder bei Greta in der Lindengasse.</p>
 */
public final class WolkeninselService implements Listener, Runnable {

    public static final String WELT = PfotenhainConfig.INSEL_WELT;
    /** Das Möbelset, das es nur als Dank für eine geschaffte Aufgabe gibt. */
    public static final String SET = "wolkeninsel";
    static final String FIGUR = "greta";
    /** Spielstand: Spieltag des letzten Flugs und wie oft an diesem Tag geflogen. */
    static final String TAG = "insel.tag";
    static final String HEUTE = "insel.heute";
    static final String FAHRTEN = "insel.fahrten";
    static final String AUFGABEN = "insel.aufgaben";
    /** So weit darf man von Greta weg sein, um beim Abflug noch einzusteigen. */
    static final double EINSTIEG_RADIUS = 24;
    private static final TextColor AKZENT = TextColor.color(0xE0902A);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final TextColor HELL = TextColor.color(0xF3E6CC);

    private final Plugin plugin;
    private final Logger log;
    private final NpcService npcs;
    private final DialogEngine dialogs;
    private final Geldbeutel beutel;
    private Notiz tagebuch = Notiz.KEINE;
    private final SpielstandService staende;
    private final ItemFactory items;
    private final MoebelKatalog katalog;
    private final MoebelService moebel;
    private final PostService post;
    private final Supplier<LocalDate> spieltag;
    private final Supplier<Optional<Location>> heimat;
    private final boolean aktiv;
    private final int preis;
    private final int minuten;
    private final int einsteigen;
    private final int proTag;
    private final int belohnung;
    private volatile World welt;
    private Sprecher sprich = (p, id, vars) -> { };
    private Abflug abflug;
    private final Map<Integer, Ausflug> ausfluege = new LinkedHashMap<>();
    private final Map<UUID, Ausflug> wer = new HashMap<>();
    private int naechsteNummer = 1;
    private long takt;

    /** Wer gerade am Ballon in der Lindengasse auf den Abflug wartet. */
    private static final class Abflug {
        final List<UUID> mitglieder = new ArrayList<>();
        final Map<UUID, Integer> bezahlt = new HashMap<>();
        final long zeit;

        Abflug(long zeit) {
            this.zeit = zeit;
        }
    }

    /** Ein Ausflug: eine Gruppe auf einer Insel. */
    private static final class Ausflug {
        final int nummer;
        final Inselplan plan;
        final Aufgabe aufgabe;
        final Set<UUID> mitglieder = new LinkedHashSet<>();
        final Map<UUID, String> namen = new LinkedHashMap<>();
        final long beginn;
        final long ende;
        final BossBar leiste;
        final List<Feder> federn = new ArrayList<>();
        final String greta;
        int stand;
        boolean geschafft;
        boolean warnung5;
        boolean warnung1;

        Ausflug(int nummer, Inselplan plan, Aufgabe aufgabe, long beginn, long ende) {
            this.nummer = nummer;
            this.plan = plan;
            this.aufgabe = aufgabe;
            this.beginn = beginn;
            this.ende = ende;
            this.greta = "wolkeninsel:" + nummer;
            this.leiste = BossBar.bossBar(Component.text(aufgabe.stand(0)), 0f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
        }
    }

    /** Eine von Gretas Federn: wo sie liegt, und ob sie schon gefunden ist. */
    private static final class Feder {
        final Inselplan.Stelle stelle;
        UUID entity;
        boolean gefunden;

        Feder(Inselplan.Stelle stelle) {
            this.stelle = stelle;
        }
    }

    /**
     * @param heimat wohin es nach dem Ausflug geht (zu Greta in der Lindengasse), leer = Lindengasse aus
     */
    public WolkeninselService(Plugin plugin, NpcService npcs, DialogEngine dialogs, Geldbeutel beutel,
                              SpielstandService staende, ItemFactory items, MoebelKatalog katalog, MoebelService moebel,
                              PostService post, Supplier<LocalDate> spieltag, Supplier<Optional<Location>> heimat) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.npcs = npcs;
        this.dialogs = dialogs;
        this.beutel = beutel;
        this.staende = staende;
        this.items = items;
        this.katalog = katalog;
        this.moebel = moebel;
        this.post = post;
        this.spieltag = spieltag;
        this.heimat = heimat;
        var c = plugin.getConfig();
        aktiv = c.getBoolean("wolkeninsel.aktiv", true);
        preis = Math.max(0, c.getInt("wolkeninsel.preis", 800));
        minuten = Math.max(3, Math.min(120, c.getInt("wolkeninsel.minuten", 25)));
        einsteigen = Math.max(5, Math.min(120, c.getInt("wolkeninsel.einsteigen-sekunden", 30)));
        proTag = Math.max(0, c.getInt("wolkeninsel.fahrten-pro-tag", 1));
        belohnung = Math.max(0, c.getInt("wolkeninsel.belohnung", 1500));
    }

    /** Wie Greta etwas sagt: ein Gespräch mit der Figur (auf der Insel mit ihrer Kopie dort). */
    @FunctionalInterface
    public interface Sprecher {
        void sprich(Player p, String dialogId, Map<String, String> vars);
    }

    /** Was hier passiert, kommt ins Tagebuch. */
    public void tagebuch(Notiz tagebuch) {
        this.tagebuch = tagebuch == null ? Notiz.KEINE : tagebuch;
    }

    public void sprich(Sprecher sprich) {
        this.sprich = sprich == null ? (p, id, vars) -> { } : sprich;
    }

    /** Sobald der Spieler gerade kein anderes Gespräch führt (höchstens eine halbe Minute warten). */
    private void wennFrei(Player p, Ausflug f, Runnable r) {
        new org.bukkit.scheduler.BukkitRunnable() {
            int versuche;

            @Override
            public void run() {
                if (!p.isOnline() || wer.get(p.getUniqueId()) != f || ++versuche > 60) {
                    cancel();
                } else if (!dialogs.inDialog(p)) {
                    cancel();
                    r.run();
                }
            }
        }.runTaskTimer(plugin, 10L, 10L);
    }

    // ---- Welt -------------------------------------------------------------------------------------

    /** Legt die Welt der Wolkeninseln an oder lädt sie. */
    public void start() {
        if (!aktiv) {
            log.info(T.t("Die Wolkeninsel ist ausgeschaltet (wolkeninsel.aktiv: false)."));
            return;
        }
        World w = Bukkit.getWorld(WELT);
        if (w == null) {
            WolkeninselGenerator g = new WolkeninselGenerator(StadtService.biom("wolkeninsel"), log);
            w = new WorldCreator(WELT).environment(World.Environment.NORMAL).generator(g)
                    .biomeProvider(g.getDefaultBiomeProvider(null)).generateStructures(false).createWorld();
        } else if (!(w.getGenerator() instanceof WolkeninselGenerator)) {
            log.warning(T.t("Die Welt {0} wurde ohne den Pfotenhain-Generator geladen (z. B. von Multiverse). Neue Inseln entstehen dann falsch. Bitte die Welt nur vom Plugin laden lassen.", WELT));
        }
        if (w == null) {
            log.severe(T.t("Die Welt der Wolkeninsel ({0}) konnte nicht angelegt werden.", WELT));
            return;
        }
        StadtService.regeln(w);
        Inselplan.Platz a = Inselplan.von(0).ankunft(0);
        w.setSpawnLocation(new Location(w, a.x(), a.y(), a.z(), a.yaw(), 0f));
        welt = w;
    }

    public boolean aktiv() {
        return aktiv && welt != null && heimat.get().isPresent();
    }

    public boolean istInsel(World w) {
        World i = welt;
        return w != null && i != null && w.getUID().equals(i.getUID());
    }

    public int preis() {
        return preis;
    }

    /** Welches Gewässer liegt hier auf einer Wolkeninsel: Lagune ({@code MEER}) oder Quellteich? */
    public Optional<Kreatur.Ort> gewaesser(Location l) {
        if (l == null || !istInsel(l.getWorld())) return Optional.empty();
        return Inselplan.bei(l.getX(), l.getZ()).flatMap(p -> p.gewaesser(l.getBlockX(), l.getBlockZ()));
    }

    // ---- Dialog -----------------------------------------------------------------------------------

    /** Dialog-Aktion insel:start | insel:aufgabe | insel:heim. */
    public void aktion(Player p, String arg) {
        String was = arg == null || arg.isBlank() ? "" : arg.trim().split("\\s+")[0];
        switch (was) {
            case "start" -> buchen(p);
            case "aufgabe" -> {
                Ausflug f = wer.get(p.getUniqueId());
                if (f == null) return;
                dialogs.redirect(p, f.geschafft ? "greta.insel.aufgabe.geschafft" : aufgabeDialog(f.aufgabe.art()));
            }
            case "heim" -> {
                if (!wer.containsKey(p.getUniqueId())) return;
                dialogs.end(p, true);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (p.isOnline()) verlassen(p, true);
                });
            }
            default -> log.warning(T.t("Dialog-Aktion insel: unbekannt: {0}", arg));
        }
    }

    /** Platzhalter für Gretas Texte. */
    public Map<String, String> platzhalter(Player p) {
        Map<String, String> v = new HashMap<>();
        v.put("insel_preis", Eicheln.format(preis));
        v.put("insel_minuten", String.valueOf(minuten));
        Abflug a = abflug;
        long sek = a == null ? einsteigen : Math.max(1, (a.zeit - System.currentTimeMillis() + 999) / 1000);
        v.put("sekunden", String.valueOf(sek));
        List<String> andere = new ArrayList<>();
        if (a != null) {
            for (UUID u : a.mitglieder) {
                Player m = Bukkit.getPlayer(u);
                if (m != null && !m.equals(p)) andere.add(m.getName());
            }
        }
        v.put("mitflieger", andere.isEmpty() ? T.t("den Sandsäcken") : aufzaehlung(andere));
        v.put("insel_pro_tag", switch (proTag) {
            case 0 -> T.t("jeden Tag, so oft du magst");
            case 1 -> T.t("einmal am Tag");
            case 2 -> T.t("zweimal am Tag");
            case 3 -> T.t("dreimal am Tag");
            default -> T.t("{0}-mal am Tag", proTag);
        });
        Ausflug f = wer.get(p.getUniqueId());
        Aufgabe a2 = f == null ? new Aufgabe(Aufgabe.Art.FEDERN, Aufgabe.ziel(Aufgabe.Art.FEDERN, 1)) : f.aufgabe;
        v.put("insel_name", f == null ? Inselplan.von(0).name() : f.plan.name());
        v.put("aufgabe_menge", a2.menge());
        v.put("aufgabe_stand", f == null ? T.t("0 von {0}", a2.ziel()) : T.t("{0} von {1}", Math.min(f.stand, a2.ziel()), a2.ziel()));
        v.put("insel_rest", restText(f == null ? minuten * 60_000L : f.ende - System.currentTimeMillis()));
        return v;
    }

    /** Was Greta bei der Landung zur Aufgabe sagt. */
    static String ankunftDialog(Aufgabe.Art art) {
        return switch (art) {
            case FEDERN -> "greta.insel.ankunft.federn";
            case FISCHE -> "greta.insel.ankunft.fische";
            case INSEKTEN -> "greta.insel.ankunft.insekten";
        };
    }

    /** Was Greta auf „Wie weit sind wir?“ antwortet, solange die Aufgabe noch offen ist. */
    static String aufgabeDialog(Aufgabe.Art art) {
        return switch (art) {
            case FEDERN -> "greta.insel.aufgabe.federn";
            case FISCHE -> "greta.insel.aufgabe.fische";
            case INSEKTEN -> "greta.insel.aufgabe.insekten";
        };
    }

    /** „A, B und C“: Namen für Gretas Texte. */
    static String aufzaehlung(List<String> namen) {
        if (namen.size() == 1) return namen.getFirst();
        return T.t("{0} und {1}", String.join(", ", namen.subList(0, namen.size() - 1)), namen.getLast());
    }

    static String restText(long millis) {
        long min = Math.max(0, (millis + 59_999) / 60_000);
        return min <= 1 ? T.t("eine Minute") : T.t("{0} Minuten", min);
    }

    // ---- Buchen und Abflug ------------------------------------------------------------------------

    private int heuteGeflogen(Spielstand st) {
        String tag = st.notiz(TAG);
        return tag != null && tag.equals(String.valueOf(spieltag.get().toEpochDay())) ? st.notizZahl(HEUTE) : 0;
    }

    private void buchen(Player p) {
        UUID u = p.getUniqueId();
        if (!aktiv()) {
            dialogs.redirect(p, "greta.flug.aus");
            return;
        }
        if (abflug != null && abflug.mitglieder.contains(u)) {
            dialogs.redirect(p, "greta.flug.schon");
            return;
        }
        Spielstand st = staende.get(p);
        if (proTag > 0 && heuteGeflogen(st) >= proTag) {
            dialogs.redirect(p, "greta.flug.heute");
            return;
        }
        if (abflug != null && abflug.mitglieder.size() >= Aufgabe.GRUPPE_MAX) {
            dialogs.redirect(p, "greta.flug.voll");
            return;
        }
        if (freierPlatz() < 0) {
            dialogs.redirect(p, "greta.flug.inseln");
            return;
        }
        if (!beutel.bezahlen(p, preis)) {
            dialogs.redirect(p, "greta.flug.geld");
            return;
        }
        boolean neu = abflug == null;
        if (neu) abflug = new Abflug(System.currentTimeMillis() + einsteigen * 1000L);
        abflug.mitglieder.add(u);
        abflug.bezahlt.put(u, preis);
        dialogs.redirect(p, neu ? "greta.flug.los" : "greta.flug.mit");
        for (UUID m : abflug.mitglieder) {
            Player andere = Bukkit.getPlayer(m);
            if (andere != null && !andere.equals(p)) {
                andere.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(T.t("{0} fliegt mit zur Wolkeninsel!", p.getName()), SANFT)));
            }
        }
    }

    /** Ein Platz, auf dem gerade kein Ausflug ist (zufällig, damit die Inseln wechseln), sonst -1. */
    private int freierPlatz() {
        List<Integer> frei = new ArrayList<>();
        for (int i = 0; i < Inselplan.PLAETZE; i++) {
            if (!ausfluege.containsKey(i)) frei.add(i);
        }
        return frei.isEmpty() ? -1 : frei.get(ThreadLocalRandom.current().nextInt(frei.size()));
    }

    /** Steht der Spieler noch bei Gretas Ballon in der Lindengasse? */
    private boolean amBallon(Player p) {
        Optional<Location> g = heimat.get();
        return g.isPresent() && g.get().getWorld().equals(p.getWorld())
                && g.get().distanceSquared(p.getLocation()) <= EINSTIEG_RADIUS * EINSTIEG_RADIUS;
    }

    private void abheben() {
        Abflug a = abflug;
        abflug = null;
        List<Player> los = new ArrayList<>();
        for (UUID u : a.mitglieder) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) continue;
            if (!amBallon(p)) {
                beutel.geben(p, a.bezahlt.getOrDefault(u, 0));
                p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(
                        T.t("Greta musste ohne dich losfliegen. Die Eicheln für die Fahrt bekommst du zurück."), SANFT)));
                continue;
            }
            los.add(p);
        }
        if (los.isEmpty()) return;
        int platz = freierPlatz();
        if (platz < 0) {
            for (Player p : los) {
                beutel.geben(p, a.bezahlt.getOrDefault(p.getUniqueId(), 0));
                p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(
                        T.t("Alle Inseln sind gerade besucht. Greta gibt dir die Eicheln zurück."), SANFT)));
            }
            return;
        }
        losfliegen(los, platz);
    }

    /** Startet einen Ausflug für diese Spieler auf diesem Platz (auch für Admins zum Ausprobieren). */
    private void losfliegen(List<Player> los, int platz) {
        long jetzt = System.currentTimeMillis();
        long zufall = ThreadLocalRandom.current().nextLong();
        Inselplan plan = Inselplan.von(platz);
        Ausflug f = new Ausflug(naechsteNummer++, plan, Aufgabe.waehlen(zufall, los.size()), jetzt,
                jetzt + minuten * 60_000L);
        ausfluege.put(platz, f);
        if (f.aufgabe.art() == Aufgabe.Art.FEDERN) {
            List<Inselplan.Stelle> stellen = new ArrayList<>(plan.federStellen());
            Collections.shuffle(stellen, new Random(zufall));
            for (int i = 0; i < Math.min(f.aufgabe.ziel(), stellen.size()); i++) f.federn.add(new Feder(stellen.get(i)));
        }
        String tag = String.valueOf(spieltag.get().toEpochDay());
        for (Player p : los) {
            f.mitglieder.add(p.getUniqueId());
            f.namen.put(p.getUniqueId(), p.getName());
            wer.put(p.getUniqueId(), f);
            Spielstand st = staende.get(p);
            st.notiz(HEUTE, String.valueOf(heuteGeflogen(st) + 1));
            st.notiz(TAG, tag);
            st.notiz(FAHRTEN, String.valueOf(st.notizZahl(FAHRTEN) + 1));
            tagebuch.erlebt(p, Erlebnis.BALLON, T.t("Mit Greta im Ballon zur Wolkeninsel geflogen."));
            p.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 40, 1, false, false, false));
            Titel.zeigen(p, Title.title(Component.text(T.t("Ab in die Wolken!"), AKZENT), Component.text(T.t("Greta heizt den Brenner an …"), SANFT),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(1800), Duration.ofMillis(500))));
            p.playSound(Sound.sound(Key.key("minecraft:item.firecharge.use"), Sound.Source.MASTER, 0.8f, 0.8f), Sound.Emitter.self());
            p.playSound(Sound.sound(Key.key("minecraft:item.elytra.flying"), Sound.Source.MASTER, 0.35f, 1.2f), Sound.Emitter.self());
        }
        log.info(T.t("Wolkeninsel: Ausflug {0} nach „{1}“ (Platz {2}) mit {3}, Aufgabe {4} {5}", f.nummer, plan.name(), platz, String.join(", ", f.namen.values()), f.aufgabe.art().id(), f.aufgabe.ziel()));
        Bukkit.getScheduler().runTaskLater(plugin, () -> ankommen(f), 40L);
    }

    private void ankommen(Ausflug f) {
        World w = welt;
        if (w == null) return;
        int i = 0;
        for (UUID u : List.copyOf(f.mitglieder)) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) {
                weg(f, u);
                continue;
            }
            Inselplan.Platz a = f.plan.ankunft(i++);
            p.teleportAsync(new Location(w, a.x(), a.y(), a.z(), a.yaw(), 0f)).thenAccept(ok -> {
                if (!ok || !p.isOnline()) return;
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, false, false, false));
                Titel.zeigen(p, Title.title(Component.text(T.t("Wolkeninsel"), AKZENT), Component.text(T.t("Insel {0}", f.plan.name()), HELL),
                        Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(900))));
                p.showBossBar(f.leiste);
                gretaAufstellen(f);
                federnAuslegen(f);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (p.isOnline() && wer.get(p.getUniqueId()) == f && !dialogs.inDialog(p)) {
                        sprich.sprich(p, ankunftDialog(f.aufgabe.art()), platzhalter(p));
                    }
                }, 50L);
            });
        }
        leisteAktualisieren(f);
    }

    private void gretaAufstellen(Ausflug f) {
        World w = welt;
        if (w == null || !ausfluege.containsValue(f)) return;
        Inselplan.Platz g = f.plan.greta();
        if (!w.isChunkLoaded((int) Math.floor(g.x()) >> 4, (int) Math.floor(g.z()) >> 4)) return;
        if (npcs.zweitbesetzungDa(f.greta)) return;
        npcs.zweitbesetzung(f.greta, FIGUR, new Location(w, g.x(), g.y(), g.z(), g.yaw(), 0f));
    }

    // ---- Federn -----------------------------------------------------------------------------------

    private void federnAuslegen(Ausflug f) {
        World w = welt;
        if (w == null) return;
        for (Feder fe : f.federn) {
            if (fe.gefunden) continue;
            Entity e = fe.entity == null ? null : Bukkit.getEntity(fe.entity);
            if (e != null && e.isValid()) continue;
            Inselplan.Stelle s = fe.stelle;
            if (!w.isChunkLoaded(s.x() >> 4, s.z() >> 4)) continue;
            ItemStack bild = items.icon("gretas_feder", Component.text(T.t("Gretas Feder")), List.of());
            // schwebt eine Handbreit über dem Boden (auch über den Planken des Stegs)
            Item item = w.dropItem(new Location(w, s.x() + 0.5, s.y() + 0.6, s.z() + 0.5), bild, it -> {
                it.setPersistent(false);
                it.setGravity(false);
                it.setVelocity(new Vector());
                it.setUnlimitedLifetime(true);
                it.setPickupDelay(Integer.MAX_VALUE);
                it.setCanMobPickup(false);
                it.setCanPlayerPickup(false);
                it.setInvulnerable(true);
                it.setGlowing(true);
            });
            fe.entity = item.getUniqueId();
        }
    }

    private boolean istFeder(Entity e) {
        for (Ausflug f : ausfluege.values()) {
            for (Feder fe : f.federn) {
                if (e.getUniqueId().equals(fe.entity)) return true;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAufheben(EntityPickupItemEvent e) {
        if (istInsel(e.getEntity().getWorld()) && istFeder(e.getItem())) e.setCancelled(true);
    }

    private void federnPruefen(Ausflug f) {
        World w = welt;
        if (w == null || f.geschafft) return;
        for (UUID u : f.mitglieder) {
            Player p = Bukkit.getPlayer(u);
            if (p == null || !istInsel(p.getWorld())) continue;
            Location l = p.getLocation();
            for (Feder fe : f.federn) {
                if (fe.gefunden) continue;
                double dx = l.getX() - (fe.stelle.x() + 0.5);
                double dy = l.getY() - fe.stelle.y();
                double dz = l.getZ() - (fe.stelle.z() + 0.5);
                if (dx * dx + dz * dz < 1.6 * 1.6 && Math.abs(dy) < 2.0) federGefunden(f, fe, p);
            }
        }
    }

    private void federGefunden(Ausflug f, Feder fe, Player p) {
        fe.gefunden = true;
        Entity e = fe.entity == null ? null : Bukkit.getEntity(fe.entity);
        if (e != null) e.remove();
        World w = welt;
        if (w != null) {
            Location l = new Location(w, fe.stelle.x() + 0.5, fe.stelle.y() + 0.6, fe.stelle.z() + 0.5);
            w.spawnParticle(Particle.END_ROD, l, 14, 0.25, 0.3, 0.25, 0.04);
            w.playSound(l, "minecraft:entity.chicken.egg", 0.7f, 1.6f);
        }
        fortschritt(f, p, T.t("{0} hat eine Feder gefunden!", p.getName()));
    }

    // ---- Fang für die Aufgabe -----------------------------------------------------------------------

    /** Nach jedem Fang (vom Angeln und Insektenfangen): zählt er für die Aufgabe des Ausflugs? */
    public void gefangen(Player p, Kreatur k) {
        Ausflug f = wer.get(p.getUniqueId());
        if (f == null || f.geschafft || !istInsel(p.getWorld()) || !f.aufgabe.zaehlt(k)) return;
        fortschritt(f, p, p.getName() + (k.art() == Kreatur.Art.FISCH ? T.t(" hat einen Fisch fürs Logbuch!") : T.t(" hat ein Insekt gezählt!")));
    }

    private void fortschritt(Ausflug f, Player wer, String text) {
        f.stand++;
        for (UUID u : f.mitglieder) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) continue;
            p.sendActionBar(Component.text("✿ ", AKZENT).append(Component.text(T.t("{0}  ({1} von {2})", text, Math.min(f.stand, f.aufgabe.ziel()), f.aufgabe.ziel()), SANFT)));
            if (!p.equals(wer)) beutel.klang(p, "ui.seite");
        }
        beutel.klang(wer, "jingle.gegenstand");
        leisteAktualisieren(f);
        if (f.stand >= f.aufgabe.ziel()) geschafft(f);
    }

    private void geschafft(Ausflug f) {
        f.geschafft = true;
        leisteAktualisieren(f);
        for (UUID u : f.mitglieder) {
            Player p = Bukkit.getPlayer(u);
            if (p == null || !istInsel(p.getWorld())) continue;
            String geschenk = belohnen(p, f);
            Titel.zeigen(p, Title.title(Component.text(T.t("Geschafft!"), AKZENT), Component.text(T.t("Greta schnattert vor Freude"), HELL),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(2), Duration.ofMillis(700))));
            beutel.klang(p, "jingle.erfolg");
            wennFrei(p, f, () -> {
                Map<String, String> v = platzhalter(p);
                v.put("inselgeschenk", geschenk);
                sprich.sprich(p, "greta.insel.geschafft", v);
            });
        }
    }

    /**
     * Eicheln und ein Stück aus dem Set „Wolkeninsel“, das noch fehlt; liefert, was es gab
     * („1.500 Eicheln und einen Strandkorb“). Wer das ganze Set hat, bekommt mehr Eicheln.
     */
    private String belohnen(Player p, Ausflug f) {
        Spielstand st = staende.get(p);
        int vorher = st.notizZahl(AUFGABEN);
        st.notiz(AUFGABEN, String.valueOf(vorher + 1));
        if (belohnung > 0) beutel.geben(p, belohnung);
        List<Moebel> set = new ArrayList<>(katalog.set(SET));
        Collections.shuffle(set);
        Optional<Moebel> neu = set.stream().filter(m -> !st.kenntMoebel(m.id()) && items.catalog().item(m.id()).isPresent())
                .findFirst();
        String geschenk;
        if (neu.isPresent()) {
            Moebel m = neu.get();
            p.getInventory().addItem(items.create(m.id(), 1)).values()
                    .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline()) moebel.entdecken(p, m);
            }, 30L);
            geschenk = belohnung > 0 ? T.t("{0} und {1}", Eicheln.text(belohnung), m.mitArtikelAkk()) : m.mitArtikelAkk();
        } else {
            int extra = Math.max(500, belohnung / 2);
            beutel.geben(p, extra);
            geschenk = Eicheln.text(belohnung + extra);
        }
        if (vorher == 0) post.paket(p, FIGUR, "ausflug", Map.of("insel", f.plan.name()), null);
        return geschenk;
    }

    // ---- Heimflug ---------------------------------------------------------------------------------

    /** Ein Spieler fliegt heim (bei Greta gebucht oder am Ende der Flugzeit). */
    private void verlassen(Player p, boolean selbst) {
        Ausflug f = wer.get(p.getUniqueId());
        if (f == null) return;
        weg(f, p.getUniqueId());
        heimfliegen(p);
        if (selbst) {
            for (UUID u : f.mitglieder) {
                Player andere = Bukkit.getPlayer(u);
                if (andere != null) andere.sendMessage(Component.text("✿ ", AKZENT)
                        .append(Component.text(T.t("{0} fliegt schon mal heim. Greta kommt gleich zurück!", p.getName()), SANFT)));
            }
        }
    }

    /** Nimmt einen Spieler aus dem Ausflug (ohne ihn zu bewegen); ist niemand mehr da, endet er. */
    private void weg(Ausflug f, UUID u) {
        f.mitglieder.remove(u);
        wer.remove(u, f);
        Player p = Bukkit.getPlayer(u);
        if (p != null) p.hideBossBar(f.leiste);
        if (f.mitglieder.isEmpty()) beenden(f);
    }

    private void heimfliegen(Player p) {
        Optional<Location> ziel = heimat.get();
        Location l = ziel.orElseGet(() -> Bukkit.getWorlds().getFirst().getSpawnLocation());
        p.teleportAsync(l).thenAccept(ok -> {
            if (!ok || !p.isOnline()) return;
            p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 40, 0, false, false, false));
            Titel.zeigen(p, Title.title(Component.text(T.t("Zurück in der Lindengasse"), AKZENT), Component.text(T.t("Was für ein Ausflug!"), SANFT),
                    Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(2), Duration.ofMillis(800))));
        });
    }

    private void beenden(Ausflug f) {
        if (ausfluege.get(f.plan.platz()) != f) return;
        ausfluege.remove(f.plan.platz());
        for (UUID u : List.copyOf(f.mitglieder)) {
            wer.remove(u, f);
            Player p = Bukkit.getPlayer(u);
            if (p == null) continue;
            p.hideBossBar(f.leiste);
            if (istInsel(p.getWorld())) heimfliegen(p);
        }
        f.mitglieder.clear();
        for (Feder fe : f.federn) {
            Entity e = fe.entity == null ? null : Bukkit.getEntity(fe.entity);
            if (e != null) e.remove();
        }
        npcs.zweitbesetzungWeg(f.greta);
        log.info(T.t("Wolkeninsel: Ausflug {0} ist zu Ende ({1}).", f.nummer, (f.geschafft ? T.t("Aufgabe geschafft") : T.t("Aufgabe offen"))));
    }

    // ---- Takt -------------------------------------------------------------------------------------

    /** Alle 5 Ticks: Federn finden; jede Sekunde Abflug, Leisten, Zeit und Rettung. */
    @Override
    public void run() {
        takt++;
        for (Ausflug f : List.copyOf(ausfluege.values())) {
            if (f.aufgabe.art() == Aufgabe.Art.FEDERN) federnPruefen(f);
        }
        if (takt % 4 != 0) return;
        long jetzt = System.currentTimeMillis();
        Abflug a = abflug;
        if (a != null) {
            if (jetzt >= a.zeit) {
                abheben();
            } else {
                long sek = (a.zeit - jetzt + 999) / 1000;
                for (UUID u : a.mitglieder) {
                    Player p = Bukkit.getPlayer(u);
                    if (p != null && !dialogs.inDialog(p)) p.sendActionBar(Component.text("✿ ", AKZENT).append(Component.text(
                            T.t("Abflug in {0} s · {1} von {2} im Korb · bleib bei Greta!", sek, a.mitglieder.size(), Aufgabe.GRUPPE_MAX), SANFT)));
                }
            }
        }
        for (Ausflug f : List.copyOf(ausfluege.values())) sekunde(f, jetzt);
    }

    private void sekunde(Ausflug f, long jetzt) {
        World w = welt;
        if (w == null) return;
        gretaAufstellen(f);
        if (!f.geschafft) {
            federnAuslegen(f);
            if (takt % 8 == 0) {
                for (Feder fe : f.federn) {
                    if (fe.gefunden || !w.isChunkLoaded(fe.stelle.x() >> 4, fe.stelle.z() >> 4)) continue;
                    w.spawnParticle(Particle.END_ROD, fe.stelle.x() + 0.5, fe.stelle.y() + 0.9, fe.stelle.z() + 0.5, 2, 0.15, 0.25, 0.15, 0.01);
                }
            }
        }
        int i = 0;
        for (UUID u : List.copyOf(f.mitglieder)) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) {
                weg(f, u);
                continue;
            }
            if (!istInsel(p.getWorld())) continue;
            Location l = p.getLocation();
            if (l.getY() < Inselplan.ABSTURZ || !f.plan.nahe(l.getX(), l.getZ(), Inselplan.REICHWEITE + 16)) {
                Inselplan.Platz a = f.plan.ankunft(i);
                p.teleportAsync(new Location(w, a.x(), a.y(), a.z(), a.yaw(), 0f));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, false, false, false));
                p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(
                        T.t("Huch! Greta hat dich mit dem Ballonseil wieder eingefangen."), SANFT)));
            }
            i++;
        }
        long rest = f.ende - jetzt;
        if (!f.warnung5 && rest <= 5 * 60_000L && minuten > 6) {
            f.warnung5 = true;
            rufen(f, T.t("Noch fünf Minuten, dann heizt Greta den Brenner für den Heimflug an."));
        }
        if (!f.warnung1 && rest <= 60_000L) {
            f.warnung1 = true;
            rufen(f, T.t("Greta ruft: „Noch eine Minute! Gleich geht's heim!“"));
        }
        if (rest <= 0) {
            rufen(f, T.t("Alle an Bord! Der Ballon bringt euch zurück in die Lindengasse."));
            beenden(f);
            return;
        }
        if (takt % 20 == 0) leisteAktualisieren(f);
    }

    private void rufen(Ausflug f, String text) {
        for (UUID u : f.mitglieder) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(text, SANFT)));
        }
    }

    private void leisteAktualisieren(Ausflug f) {
        String zeit = T.t(" · noch {0}", restText(f.ende - System.currentTimeMillis()));
        if (f.geschafft) {
            f.leiste.name(Component.text(T.t("Aufgabe geschafft!{0}", zeit), HELL));
            f.leiste.color(BossBar.Color.GREEN);
            f.leiste.progress(1f);
        } else {
            f.leiste.name(Component.text(f.aufgabe.stand(f.stand) + zeit, HELL));
            f.leiste.progress(Math.max(0f, Math.min(1f, (float) f.stand / f.aufgabe.ziel())));
        }
    }

    // ---- Ereignisse -------------------------------------------------------------------------------

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        Abflug a = abflug;
        if (a != null && a.mitglieder.remove(p.getUniqueId())) {
            beutel.geben(p, a.bezahlt.getOrDefault(p.getUniqueId(), 0));
            if (a.mitglieder.isEmpty()) abflug = null;
        }
        Ausflug f = wer.get(p.getUniqueId());
        if (f != null) weg(f, p.getUniqueId());
    }

    /** Wer auf einer Insel ohne Ausflug auftaucht (nach Neustart oder Abmelden), landet bei Greta. */
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (!istInsel(p.getWorld())) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && istInsel(p.getWorld()) && !wer.containsKey(p.getUniqueId())) {
                heimfliegen(p);
                p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(
                        T.t("Greta hat dich sicher von der Wolkeninsel zurückgeflogen."), SANFT)));
            }
        }, 20L);
    }

    @EventHandler
    public void onWeltwechsel(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        Ausflug f = wer.get(p.getUniqueId());
        if (f != null && istInsel(e.getFrom()) && !istInsel(p.getWorld())) weg(f, p.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (!istInsel(p.getWorld())) return;
        Ausflug f = wer.get(p.getUniqueId());
        World w = welt;
        if (f != null && w != null) {
            Inselplan.Platz a = f.plan.ankunft(0);
            e.setRespawnLocation(new Location(w, a.x(), a.y(), a.z(), a.yaw(), 0f));
        } else {
            heimat.get().ifPresent(e::setRespawnLocation);
        }
    }

    // ---- Verwaltung -------------------------------------------------------------------------------

    /** Für /pfote wolkeninsel: alle Ausflüge gerade. */
    public List<String> uebersicht() {
        List<String> out = new ArrayList<>();
        long jetzt = System.currentTimeMillis();
        for (Ausflug f : ausfluege.values()) {
            out.add(T.t("Insel {0} (Platz {1}): {2} · {3}{4} · noch {5}", f.plan.name(), f.plan.platz(), String.join(", ", f.namen.values()), f.aufgabe.stand(f.stand), (f.geschafft ? " ✔" : ""), restText(f.ende - jetzt)));
        }
        if (abflug != null) out.add(T.t("Am Ballon warten {0} Spieler auf den Abflug.", abflug.mitglieder.size()));
        return out;
    }

    /** Für Admins: sofort allein losfliegen, ohne Preis und Tagesgrenze. */
    public boolean probeflug(Player p) {
        if (welt == null || wer.containsKey(p.getUniqueId())) return false;
        int platz = freierPlatz();
        if (platz < 0) return false;
        losfliegen(List.of(p), platz);
        return true;
    }

    /** Beim Abschalten: alle zurück in die Lindengasse (sofort, ohne Warten). */
    public void stop() {
        Abflug a = abflug;
        abflug = null;
        if (a != null) {
            for (UUID u : a.mitglieder) {
                Player p = Bukkit.getPlayer(u);
                if (p != null) beutel.geben(p, a.bezahlt.getOrDefault(u, 0));
            }
        }
        Optional<Location> ziel = heimat.get();
        for (Ausflug f : List.copyOf(ausfluege.values())) {
            for (UUID u : List.copyOf(f.mitglieder)) {
                Player p = Bukkit.getPlayer(u);
                if (p == null) continue;
                p.hideBossBar(f.leiste);
                if (istInsel(p.getWorld())) ziel.ifPresent(p::teleport);
            }
            f.mitglieder.clear();
            beenden(f);
        }
        wer.clear();
    }
}
