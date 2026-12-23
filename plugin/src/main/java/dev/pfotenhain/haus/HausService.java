package dev.pfotenhain.haus;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.item.Genus;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Bisected;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Das eigene Haus: Die Haustür führt in die Innenräume, Wände, Boden und Decke gehören zum Haus
 * (umgestalten mit Schleichen + Rechtsklick und einem Block oder einer Tapete aus Brunos Tapetenregal),
 * und Bruno baut über Nacht aus.
 * Bezahlt wird der Ausbau mit einem Kredit, den man bei Penny abzahlt.
 */
public final class HausService implements Listener, Runnable {

    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);

    private final Plugin plugin;
    private final Logger log;
    private final StadtService staedte;
    private final SpielstandService staende;
    private final Geldbeutel beutel;
    private final DialogEngine dialogs;
    private final Supplier<LocalDate> spieltag;
    private final long[] preise;
    private final Set<UUID> imBau = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> letzterHinweis = new HashMap<>();
    private Consumer<Stadt> nachUmbau = s -> { };
    /** Tapete von Bruno → Block, der sie trägt (kommt vom Gegenstandskatalog) */
    private Function<ItemStack, Optional<String>> tapeten = st -> Optional.empty();

    public HausService(Plugin plugin, StadtService staedte, SpielstandService staende, Geldbeutel beutel,
                       DialogEngine dialogs, Supplier<LocalDate> spieltag) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.staedte = staedte;
        this.staende = staende;
        this.beutel = beutel;
        this.dialogs = dialogs;
        this.spieltag = spieltag;
        this.preise = Hausstufe.preise(plugin.getConfig().getLongList("haus.preise"));
    }

    /** Erkennt Tapeten und Böden aus Brunos Tapetenregal und nennt den Block, der das Muster trägt. */
    public void tapeten(Function<ItemStack, Optional<String>> tapeten) {
        this.tapeten = tapeten == null ? st -> Optional.empty() : tapeten;
    }

    /** Wird nach jedem Umbau der Innenräume aufgerufen (z. B. damit Möbel, die im Weg sind, ins Lager kommen). */
    public void nachUmbau(Consumer<Stadt> c) {
        this.nachUmbau = c;
    }

    private void umgebaut(Stadt s) {
        try {
            nachUmbau.accept(s);
        } catch (RuntimeException ex) {
            log.log(Level.WARNING, T.t("Nach dem Umbau bei {0} ging etwas schief", s.besitzerName()), ex);
        }
    }

    public long preis(Hausstufe s) {
        return preise[s.nummer()];
    }

    // ---- Wo liegt etwas? ----------------------------------------------------------------------------

    /** Ein Ort in den Innenräumen einer Stadt: Stadt, Plan der gebauten Stufe und Lage relativ zum Anker. */
    public record Innen(Stadt stadt, Raumplan plan, int x, int y, int z) {
        public Optional<Raumplan.Stein> stein() {
            return plan.stein(x, y, z);
        }
    }

    public Optional<Innen> innen(Location l) {
        if (l == null || !staedte.istStadtwelt(l.getWorld())) return Optional.empty();
        Optional<Stadt> st = staedte.stadtBei(l);
        if (st.isEmpty() || st.get().innenStufe() == null) return Optional.empty();
        Stadt s = st.get();
        int[] m = staedte.hausMitte(s);
        int x = l.getBlockX() - m[0];
        int y = l.getBlockY() - Raumplan.Y;
        int z = l.getBlockZ() - m[1];
        if (!Raumplan.BEREICH.enthaelt(x, y, z)) return Optional.empty();
        Raumplan plan = Raumplan.fuer(s.innenStufe());
        return plan.imHaus(x, y, z) ? Optional.of(new Innen(s, plan, x, y, z)) : Optional.empty();
    }

    /** Ist der Spieler gerade in seinen (oder fremden) Innenräumen? */
    public boolean drinnen(Player p) {
        return innen(p.getLocation()).isPresent();
    }

    private boolean huelle(Block b) {
        return innen(b.getLocation()).flatMap(Innen::stein).isPresent();
    }

    /** Wo man drinnen ankommt: vor der Tür, Blick ins Zimmer. */
    public Location eingang(Stadt s) {
        Raumplan.Pos e = Raumplan.fuer(s.innenStufe() == null ? s.hausStufe() : s.innenStufe()).eingang();
        int[] m = staedte.hausMitte(s);
        return new Location(staedte.welt(), m[0] + e.x() + 0.5, Raumplan.Y + e.y(), m[1] + e.z() + 0.5, 180f, 0f);
    }

    // ---- Türen --------------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.LOW)
    public void onTuer(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        if (b == null || !Tag.DOORS.isTagged(b.getType()) || !staedte.istStadtwelt(b.getWorld())) return;
        if (e.getPlayer().isSneaking() && e.getItem() != null && e.getItem().getType().isBlock()) return;
        Optional<Stadt> st = staedte.stadtBei(b.getLocation());
        if (st.isEmpty()) return;
        Stadt s = st.get();
        int y = b.getBlockData() instanceof Bisected h && h.getHalf() == Bisected.Half.TOP ? b.getY() - 1 : b.getY();
        int[] m = staedte.hausMitte(s);
        Player p = e.getPlayer();
        if (s.innenStufe() != null) {
            Raumplan.Pos t = Raumplan.fuer(s.innenStufe()).tuer();
            if (b.getX() == m[0] + t.x() && y == Raumplan.Y + t.y() && b.getZ() == m[1] + t.z()) {
                e.setCancelled(true);
                hinaus(p, s);
                return;
            }
        }
        if (haustuer(s, m, b.getX(), y, b.getZ())) {
            e.setCancelled(true);
            herein(p, s);
        }
    }

    private boolean haustuer(Stadt s, int[] m, int x, int y, int z) {
        if (!s.gebaut()) return false;
        if (staedte.eigeneVorlage(s.hausStufe())) {
            // eigene Vorlage: jede Tür auf dem Hausgrundstück führt hinein
            return Math.abs(x - m[0]) <= 6 && Math.abs(z - m[1]) <= 6 && y > StadtLayout.BODEN - 4 && y <= StadtLayout.BODEN + 20;
        }
        return x == m[0] && y == StadtLayout.BODEN + 1 && z == m[1] + Fassade.tuerZ(s.hausStufe());
    }

    /** Ins Haus: Innenräume bei Bedarf erst bauen (alte Städte), dann hinein. */
    public void herein(Player p, Stadt s) {
        bereit(s).thenAccept(ok -> {
            if (!ok || !p.isOnline()) return;
            p.teleportAsync(eingang(s)).thenAccept(da -> {
                if (!da) return;
                p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 14, 0, false, false, false));
                p.playSound(p.getLocation(), Sound.BLOCK_WOODEN_DOOR_CLOSE, 0.6f, 1f);
                if (!s.besitzer().equals(p.getUniqueId())) {
                    p.sendActionBar(Component.text(T.t("Zu Besuch bei {0}", s.besitzerName()), SANFT));
                }
            });
        });
    }

    public void hinaus(Player p, Stadt s) {
        Location l = staedte.tuer(s);
        l.setYaw(0f);
        p.teleportAsync(l).thenAccept(da -> {
            if (!da) return;
            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 14, 0, false, false, false));
            p.playSound(p.getLocation(), Sound.BLOCK_WOODEN_DOOR_CLOSE, 0.6f, 1f);
        });
    }

    /**
     * Sorgt dafür, dass die Innenräume zur Hausstufe passen. Städte aus 0.2/0.3 ziehen dabei um: Möbel
     * und Truheninhalt aus dem alten Häuschen kommen in die Lagerfässer, außen steht die neue Fassade.
     */
    private CompletableFuture<Boolean> bereit(Stadt s) {
        Hausstufe innen = s.innenStufe();
        if (innen != null && innen.nummer() >= s.hausStufe().nummer()) return CompletableFuture.completedFuture(true);
        if (!imBau.add(s.besitzer())) return CompletableFuture.completedFuture(false);
        return staedte.hausChunks(s).thenApply(chunks -> {
            try {
                List<ItemStack> fund = new ArrayList<>();
                boolean umzug = s.innenStufe() == null && s.altesHaus();
                if (umzug) {
                    staedte.fassadeUmbauen(s, s.hausStufe(), s.hausStufe(), fund);
                    s.altesHausErledigt();
                }
                boolean sachen = !fund.isEmpty();
                staedte.innenraumBauen(s, s.hausStufe(), fund);
                umgebaut(s);
                staedte.speichern();
                staedte.weltSichern();
                Player besitzer = Bukkit.getPlayer(s.besitzer());
                if (umzug && sachen && besitzer != null) {
                    Bukkit.getScheduler().runTaskLater(plugin, () -> besitzer.sendMessage(Component.text(
                            T.t("✿ Bruno hat beim Umzug geholfen: Deine Sachen aus dem alten Häuschen liegen jetzt in den Fässern neben der Haustür (drinnen)."), AKZENT)), 40L);
                }
                return true;
            } catch (RuntimeException ex) {
                log.log(Level.SEVERE, T.t("Innenräume von {0} ließen sich nicht bauen", s.besitzerName()), ex);
                return false;
            } finally {
                imBau.remove(s.besitzer());
            }
        });
    }

    // ---- Schutz der Hülle ---------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (!huelle(e.getBlock())) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        Optional<Stadt> s = staedte.stadtBei(e.getBlock().getLocation());
        boolean gast = s.isPresent() && !staedte.darfBauen(p, e.getBlock().getLocation());
        hinweis(p, gast ? T.t("Hier dürfen nur {0} und Freunde etwas verändern.", s.get().besitzerName())
                : T.t("Wände, Boden und Decke gehören zum Haus. Neu gestalten: Schleichen + Rechtsklick mit einem Block."));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (huelle(e.getBlockPlaced())) e.setCancelled(true);
    }

    /**
     * Wände, Boden und Decke bleiben, wie sie sind: Eine Axt schabt sonst das Wachs vom Kupfer ab, auf
     * dem die Tapeten liegen, und eine Wabe wachst es neu.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onVeraendern(EntityChangeBlockEvent e) {
        if (huelle(e.getBlock())) e.setCancelled(true);
    }

    /** Ein geschnitzter Kürbis auf einem Tapetenboden baut keinen Kupfergolem (der nähme den Boden mit). */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onGolem(CreatureSpawnEvent e) {
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.BUILD_COPPERGOLEM && innen(e.getLocation()).isPresent()) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPiston(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(this::huelle)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPiston(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(this::huelle)) e.setCancelled(true);
    }

    private void hinweis(Player p, String text) {
        long jetzt = System.currentTimeMillis();
        Long vorher = letzterHinweis.get(p.getUniqueId());
        if (vorher != null && jetzt - vorher < 2500) return;
        letzterHinweis.put(p.getUniqueId(), jetzt);
        p.sendActionBar(Component.text(text, SANFT));
    }

    // ---- Tapezieren -----------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.LOW)
    public void onGestalten(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        ItemStack st = e.getItem();
        Block b = e.getClickedBlock();
        if (!p.isSneaking() || st == null || b == null) return;
        Optional<Innen> lage = innen(b.getLocation());
        if (lage.isEmpty() || lage.get().stein().isEmpty()) return;
        Innen in = lage.get();
        if (!in.stein().get().teil().gestaltbar()) return;
        e.setCancelled(true);
        if (!in.stadt().darfBauen(p.getUniqueId()) && !staedte.baumodus(p)) {
            hinweis(p, T.t("Hier dürfen nur {0} und Freunde etwas verändern.", in.stadt().besitzerName()));
            return;
        }
        Optional<String> muster = tapeten.apply(st);
        if (muster.isEmpty() && !tapete(st.getType())) {
            hinweis(p, T.t("Damit geht es nicht. Nimm eine Tapete von Bruno oder einen ganzen, festen Block (Holz, Stein, Wolle, Ziegel …)."));
            return;
        }
        Location fuesse = p.getLocation();
        int[] m = staedte.hausMitte(in.stadt());
        Optional<Raumplan.Raum> raum = in.plan().raumBei(fuesse.getBlockX() - m[0], fuesse.getBlockY() - Raumplan.Y,
                fuesse.getBlockZ() - m[1]);
        Raumplan.Raum r = raum.orElse(in.stein().get().raum());
        Optional<Raumplan.Teil> teil = in.plan().gestaltbarerTeil(r, in.x(), in.y(), in.z());
        if (teil.isEmpty()) {
            r = in.stein().get().raum();
            teil = in.plan().gestaltbarerTeil(r, in.x(), in.y(), in.z());
        }
        if (teil.isEmpty()) return;
        String block = muster.orElseGet(() -> st.getType().getKey().toString());
        Stadt s = in.stadt();
        if (block.equals(s.ausstattung().block(r, teil.get(), s.wand()))) {
            hinweis(p, T.t("Das ist schon so."));
            return;
        }
        s.ausstattung().setzen(r, teil.get(), block);
        int n = Innenausbau.gestalten(b.getWorld(), m[0], m[1], s.innenStufe(), r, teil.get(), block);
        staedte.speichern();
        if (p.getGameMode() != GameMode.CREATIVE) st.subtract(1);
        if (muster.isPresent()) {
            // Papier rascheln, Kleister andrücken
            p.playSound(b.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1f, 0.8f);
            p.playSound(b.getLocation(), Sound.BLOCK_WOOL_PLACE, 0.7f, 1.2f);
        } else {
            p.playSound(b.getLocation(), b.getBlockData().getSoundGroup().getPlaceSound(), 1f, 0.9f);
        }
        String was = switch (teil.get()) {
            case WAND -> T.t("Neue Tapete");
            case BODEN -> T.t("Neuer Boden");
            default -> T.t("Neue Decke");
        };
        hinweis(p, T.t("{0} {1} ({2} Blöcke) ✿", was, r.wo(), n));
    }

    /**
     * Taugt dieser Block als Tapete, Boden oder Decke? Ganze, feste, ruhige Blöcke: nichts, was fällt,
     * sich öffnen lässt oder etwas aufbewahrt (sonst gingen beim nächsten Tapezieren Sachen verloren).
     */
    @SuppressWarnings("deprecation") // isInteractable: eine bessere Abfrage gibt es in der API noch nicht
    static boolean tapete(Material m) {
        if (!m.isBlock() || !m.isItem() || m.isAir()) return false;
        if (!m.isSolid() || !m.isOccluding() || m.hasGravity() || m.isInteractable()) return false;
        if (m.createBlockData().createBlockState() instanceof TileState) return false;
        String n = m.name();
        return m != Material.TNT && m != Material.SPAWNER && !n.endsWith("SHULKER_BOX") && !n.contains("COMMAND_BLOCK")
                && !n.startsWith("INFESTED_") && m != Material.BARRIER && m != Material.BEDROCK && m != Material.STRUCTURE_BLOCK
                && m != Material.JIGSAW;
    }

    // ---- Ausbau (Bruno) -----------------------------------------------------------------------------

    /** Dialog-Aktionen: haus:angebot, haus:ausbauen, haus:stand. */
    public void aktion(Player p, String arg) {
        String was = arg.isBlank() ? "" : arg.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        Optional<Stadt> st = staedte.stadt(p.getUniqueId());
        switch (was) {
            case "angebot" -> {
                String weiter = angebot(p, st.orElse(null));
                if (weiter != null) dialogs.redirect(p, weiter);
            }
            case "ausbauen" -> {
                String hindernis = angebot(p, st.orElse(null));
                if (!"bruno.haus.angebot".equals(hindernis)) {
                    if (hindernis != null) dialogs.redirect(p, hindernis);
                    return;
                }
                Stadt s = st.get();
                Hausstufe neu = s.hausStufe().naechste();
                if (!s.ausbauBestellen(spieltag.get())) return;
                Spielstand stand = staende.get(p);
                stand.kredit(stand.kredit() + preis(neu));
                staedte.speichern();
                staedte.geruestAufstellen(s);
                beutel.klang(p, "jingle.ausbau");
            }
            case "stand" -> {
                if (st.isEmpty()) {
                    dialogs.redirect(p, "bruno.haus.keinestadt");
                    return;
                }
                Stadt s = st.get();
                dialogs.setVar(p, "haus_name", Genus.satz(s.hausStufe().anzeigename()));
                dialogs.setVar(p, "haus_stufe", String.valueOf(s.hausStufe().nummer() + 1));
                dialogs.setVar(p, "haus_stufen", String.valueOf(Hausstufe.values().length));
                if (s.ausbau() != null) {
                    dialogs.setVar(p, "ausbau_name", Genus.satz(s.ausbau().anzeigename()));
                    dialogs.redirect(p, "bruno.haus.stand.baustelle");
                } else if (s.hausStufe().letzte()) {
                    dialogs.redirect(p, "bruno.haus.stand.fertig");
                }
            }
            default -> log.warning(T.t("Dialog-Aktion haus: unbekannt: {0}", arg));
        }
    }

    /**
     * Setzt die Platzhalter für Brunos Angebot und sagt, wie es weitergeht: das Angebot selbst oder
     * warum es gerade keins gibt (keine Stadt, Baustelle, offener Kredit, alles fertig).
     */
    private String angebot(Player p, Stadt s) {
        if (s == null) return "bruno.haus.keinestadt";
        if (s.ausbau() != null) {
            dialogs.setVar(p, "ausbau_name", Genus.satz(s.ausbau().anzeigename()));
            return "bruno.haus.baustelle";
        }
        long kredit = staende.get(p).kredit();
        if (kredit > 0) {
            dialogs.setVar(p, "kredit", Eicheln.format(kredit));
            return "bruno.haus.kredit";
        }
        if (s.hausStufe().letzte()) return "bruno.haus.fertig";
        Hausstufe neu = s.hausStufe().naechste();
        dialogs.setVar(p, "ausbau_name", Genus.satz(neu.anzeigename()));
        dialogs.setVar(p, "ausbau_neu", neu.neu());
        dialogs.setVar(p, "ausbau_preis", Eicheln.format(preis(neu)));
        return "bruno.haus.angebot";
    }

    /** Alle 10 Sekunden: fällige Ausbauten erledigen (einen nach dem anderen). */
    @Override
    public void run() {
        if (!staedte.aktiv()) return;
        LocalDate heute = spieltag.get();
        for (Stadt s : staedte.alle()) {
            if (!s.ausbauFaellig(heute) || imBau.contains(s.besitzer())) continue;
            ausbauen(s, s.ausbau());
            return;
        }
    }

    /** Baut das Haus außen und innen auf eine Stufe um (Admins können damit auch zurückbauen, nur außen). */
    public CompletableFuture<Boolean> ausbauen(Stadt s, Hausstufe nach) {
        if (!imBau.add(s.besitzer())) return CompletableFuture.completedFuture(false);
        Hausstufe von = s.hausStufe();
        return staedte.hausChunks(s).thenApply(chunks -> {
            chunks.forEach(c -> c.addPluginChunkTicket(plugin));
            try {
                List<ItemStack> fund = new ArrayList<>();
                if (s.innenStufe() == null) staedte.innenraumBauen(s, von, List.of());
                staedte.fassadeUmbauen(s, von, nach, fund);
                Hausstufe innen = s.innenStufe().nummer() >= nach.nummer() ? s.innenStufe() : nach;
                int draussen = staedte.innenraumBauen(s, innen, fund);
                s.ausgebaut(nach);
                s.innenStufe(innen);
                umgebaut(s);
                Player besitzer = Bukkit.getPlayer(s.besitzer());
                s.hausNeuigkeit(besitzer == null || !staedte.istStadtwelt(besitzer.getWorld()));
                staedte.speichern();
                staedte.weltSichern();
                if (!s.hausNeuigkeit() && besitzer != null) melden(besitzer, s);
                if (draussen > 0) log.info(T.t("Ausbau bei {0}: Stapel, die nicht ins Lager passten: {1}.", s.besitzerName(), draussen));
                return true;
            } catch (RuntimeException ex) {
                log.log(Level.SEVERE, T.t("Der Ausbau des Hauses von {0} ist fehlgeschlagen", s.besitzerName()), ex);
                return false;
            } finally {
                chunks.forEach(c -> c.removePluginChunkTicket(plugin));
                imBau.remove(s.besitzer());
            }
        });
    }

    /** Baut Bruno gerade irgendwo ein Haus um? */
    public boolean arbeitet() {
        return !imBau.isEmpty();
    }

    /** Nach der Ankunft in der eigenen Stadt: Bruno ist fertig geworden, während man weg war. */
    public void nachAnkunft(Player p, Stadt s) {
        if (s.besitzer().equals(p.getUniqueId()) && s.hausNeuigkeit()) {
            s.hausNeuigkeit(false);
            staedte.speichern();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline()) melden(p, s);
            }, 50L);
        }
    }

    private void melden(Player p, Stadt s) {
        Titel.danach(p, Title.title(Component.text(T.t("Bruno ist fertig!"), AKZENT),
                Component.text(T.t("Dein Haus ist jetzt: {0}", s.hausStufe().anzeigename()), SANFT),
                Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(3), Duration.ofMillis(800))),
                () -> beutel.klang(p, "jingle.ausbau"));
        p.sendMessage(Component.text(T.t("✿ Bruno hat dir {0} gebaut.", s.hausStufe().neu()), AKZENT));
        long kredit = staende.get(p).kredit();
        if (kredit > 0) {
            p.sendMessage(Component.text(T.t("  Den Kredit ({0}) zahlst du ganz in Ruhe bei Penny ab.", Eicheln.text(kredit)), SANFT));
        }
    }

    /** Kurzer Stand fürs Befehlsfenster. */
    public List<Component> stand(Stadt s) {
        List<Component> out = new ArrayList<>();
        Hausstufe h = s.hausStufe();
        out.add(Component.text(T.t("Haus: {0} (Stufe {1} von {2})", h.anzeigename(), (h.nummer() + 1), Hausstufe.values().length), AKZENT));
        StringBuilder zimmer = new StringBuilder();
        for (Raumplan.Raum r : h.raeume()) {
            if (!zimmer.isEmpty()) zimmer.append(", ");
            zimmer.append(r.anzeigename());
        }
        out.add(Component.text(T.t("Zimmer: {0}", zimmer), SANFT));
        if (s.ausbau() != null) out.add(Component.text(T.t("Bruno baut gerade: {0} (morgen fertig)", s.ausbau().anzeigename()), SANFT));
        else if (!h.letzte()) out.add(Component.text(T.t("Nächste Stufe bei Bruno: {0} für {1}", h.naechste().anzeigename(), Eicheln.text(preis(h.naechste()))), SANFT));
        return out;
    }

    /** Für Befehle: Chunks laden und ein Ding im Hauptthread erledigen. */
    public CompletableFuture<List<Chunk>> chunks(Stadt s) {
        return staedte.hausChunks(s);
    }
}
