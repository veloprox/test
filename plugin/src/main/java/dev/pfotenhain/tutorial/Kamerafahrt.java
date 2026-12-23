package dev.pfotenhain.tutorial;

import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.sprache.T;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Rundflüge mit der Kamera. Die Spielerin oder der Spieler schaut als Zuschauer durch eine unsichtbare
 * Kamera (ein ItemDisplay ohne Gegenstand), die weich eine {@link Bahn} entlanggleitet; an den
 * Wegpunkten erscheinen Untertitel. Schleichen überspringt den Flug. Danach ist alles wie vorher:
 * Spielmodus, Ort (oder der Ort, an dem der Flug endet) und Fliegen. Wer mittendrin geht, steht beim
 * nächsten Mal wieder dort; selbst nach einem Absturz des Servers stellt der nächste Beitritt alles
 * wieder her. Bedrock (Geyser) kann keiner Kamera folgen: Dort gibt es nur den Titel.
 */
public final class Kamerafahrt implements Listener, Runnable {

    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor HELL = TextColor.color(0xFFF4E0);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    /** Markiert die unsichtbare Kamera. */
    public static final String KAMERA = "pfotenhain_kamera";
    /** Augenhöhe beim Stehen. */
    public static final double AUGE = 1.62;
    /** So viele Blöcke legt die Kamera im Mittel je Tick zurück … */
    static final double TEMPO = 0.5;
    /** … aber jede Fahrt dauert zwischen so vielen Ticks. */
    static final int KUERZESTE = 200;
    static final int LAENGSTE = 640;
    /** So viele Ticks steht die Kamera am Ende still, bevor sie zurückgibt. */
    private static final int NACHLAUF = 12;
    /** Nach so vielen Ticks übernimmt die Kamera den Blick (der Client muss sie erst kennen). */
    private static final int UEBERNAHME = 3;
    /** Untertitel erscheinen so viel vor ihrem Wegpunkt (in Abschnitten). */
    private static final double VORLAUF = 0.4;
    /** So lange wird höchstens auf das Laden der Chunks entlang des Wegs gewartet. */
    private static final long LADEZEIT_S = 8;

    private final Plugin plugin;
    private final Predicate<Player> bedrock;
    private final BooleanSupplier eingeschaltet;
    private final NamespacedKey zurueck;
    private final Map<UUID, Fahrt> fahrten = new HashMap<>();
    private final Set<UUID> wartend = new HashSet<>();

    /** Eine laufende Fahrt und alles, was danach wiederhergestellt wird. */
    private static final class Fahrt {
        final Player p;
        final World welt;
        final Bahn bahn;
        final int dauer;
        final ItemDisplay kamera;
        final Location vorher;
        final GameMode modus;
        final boolean darfFliegen;
        final boolean fliegt;
        final Runnable danach;
        /** Wo die Fahrt endet (null: wo sie begann). */
        Location ende;
        int tick;
        int gezeigt;
        boolean vorbei;
        boolean ueberspringen;
        boolean eigenerSprung;

        Fahrt(Player p, World welt, Bahn bahn, int dauer, ItemDisplay kamera, Location ende, Runnable danach) {
            this.p = p;
            this.welt = welt;
            this.bahn = bahn;
            this.dauer = dauer;
            this.kamera = kamera;
            this.ende = ende;
            this.vorher = p.getLocation();
            this.modus = p.getGameMode();
            this.darfFliegen = p.getAllowFlight();
            this.fliegt = p.isFlying();
            this.danach = danach;
        }
    }

    public Kamerafahrt(Plugin plugin, Predicate<Player> bedrock, BooleanSupplier eingeschaltet) {
        this.plugin = plugin;
        this.bedrock = bedrock;
        this.eingeschaltet = eingeschaltet;
        this.zurueck = new NamespacedKey(plugin, "kamerafahrt_zurueck");
    }

    /** Fliegt die Kamera gerade (oder bereitet sie sich vor)? */
    public boolean faehrt(Player p) {
        UUID id = p.getUniqueId();
        return fahrten.containsKey(id) || wartend.contains(id);
    }

    /** Wo jemand nach dem Flug steht; leer, wenn keiner läuft. */
    public Optional<Location> ziel(Player p) {
        return Optional.ofNullable(fahrten.get(p.getUniqueId())).map(f -> (f.ende != null ? f.ende : f.vorher).clone());
    }

    /** Sind Kamerafahrten eingeschaltet (config.yml: tutorial.kamerafahrt)? */
    public boolean an() {
        return eingeschaltet.getAsBoolean();
    }

    /**
     * Fliegt die Wegpunkte ab (Weltkoordinaten in {@code welt}) und stellt die Spielerin oder den Spieler
     * danach an {@code ende} (null: wohin sie oder er vorher stand). Zu Beginn erscheint der Titel.
     * {@code danach} läuft am Ende, auch nach dem Überspringen, aber nicht, wenn jemand den Server
     * verlässt. Auf Bedrock, wenn Kamerafahrten aus sind oder schon eine läuft, gibt es nur den Titel.
     */
    public void starten(Player p, World welt, List<Bahn.Wegpunkt> punkte, Component titel, Component untertitel,
                        Location ende, Runnable danach) {
        if (faehrt(p)) return;
        if (!an() || bedrock.test(p) || punkte.size() < 2 || p.getGameMode() == GameMode.SPECTATOR || p.getWorld() != welt) {
            nurTitel(p, titel, untertitel, danach);
            return;
        }
        Bahn bahn = new Bahn(punkte);
        UUID id = p.getUniqueId();
        wartend.add(id);
        // die Chunks entlang des Wegs vorladen (meist sind sie längst da), aber nicht ewig darauf warten
        List<CompletableFuture<?>> laden = new ArrayList<>();
        for (long k : chunks(bahn)) laden.add(welt.getChunkAtAsync((int) (k >> 32), (int) k));
        CompletableFuture.allOf(laden.toArray(CompletableFuture[]::new))
                .completeOnTimeout(null, LADEZEIT_S, TimeUnit.SECONDS)
                .handle((v, fehler) -> null)
                .thenRunAsync(() -> {
                    if (!wartend.remove(id) || !p.isOnline()) return;
                    if (p.getWorld() != welt || p.getGameMode() == GameMode.SPECTATOR) {
                        nurTitel(p, titel, untertitel, danach);
                        return;
                    }
                    beginnen(p, welt, bahn, titel, untertitel, ende, danach);
                }, Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    /** Statt der Fahrt nur der Titel; {@code danach} folgt drei Sekunden später. */
    private void nurTitel(Player p, Component titel, Component untertitel, Runnable danach) {
        Titel.zeigen(p, Title.title(titel, untertitel,
                Title.Times.times(Duration.ofMillis(500), Duration.ofMillis(2500), Duration.ofMillis(800))));
        if (danach != null) Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) danach.run();
        }, 60L);
    }

    private void beginnen(Player p, World welt, Bahn bahn, Component titel, Component untertitel, Location ende,
                          Runnable danach) {
        Bahn.Stand s = bahn.stand(0);
        Location start = new Location(welt, s.x(), s.y(), s.z(), s.yaw(), s.pitch());
        ItemDisplay kamera = welt.spawn(start, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setTeleportDuration(2);
            d.addScoreboardTag(KAMERA);
        });
        Fahrt f = new Fahrt(p, welt, bahn, dauer(bahn), kamera, ende, danach);
        fahrten.put(p.getUniqueId(), f);
        merken(f);
        f.eigenerSprung = true;
        try {
            p.setGameMode(GameMode.SPECTATOR);
            p.teleport(start);
        } finally {
            f.eigenerSprung = false;
        }
        Titel.zeigen(p, Title.title(titel, untertitel,
                Title.Times.times(Duration.ofMillis(600), Duration.ofMillis(3500), Duration.ofMillis(900))));
    }

    /** Fahrzeit in Ticks: gemächlich, aber nie endlos. */
    static int dauer(Bahn b) {
        return (int) Math.max(KUERZESTE, Math.min(LAENGSTE, Math.round(b.laenge() / TEMPO)));
    }

    /** Die Chunks entlang des Wegs (mit einem Chunk Rand) als Schlüssel x << 32 | z. */
    static Set<Long> chunks(Bahn b) {
        Set<Long> out = new LinkedHashSet<>();
        int n = Math.max(2, (int) Math.ceil(b.laenge() / 6));
        for (int i = 0; i <= n; i++) {
            Bahn.Stand s = b.stand(i / (double) n);
            int cx = (int) Math.floor(s.x()) >> 4;
            int cz = (int) Math.floor(s.z()) >> 4;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) out.add(((long) (cx + dx) << 32) | ((cz + dz) & 0xFFFFFFFFL));
            }
        }
        return out;
    }

    @Override
    public void run() {
        for (Fahrt f : List.copyOf(fahrten.values())) {
            if (f.vorbei) continue;
            Player p = f.p;
            if (!p.isOnline() || !f.kamera.isValid()) {
                beenden(f, false);
                continue;
            }
            if (f.ueberspringen) {
                beenden(f, true);
                continue;
            }
            if (p.getGameMode() != GameMode.SPECTATOR) {
                beenden(f, true);
                continue;
            }
            f.tick++;
            if (f.tick >= UEBERNAHME && p.getSpectatorTarget() != f.kamera && (f.tick == UEBERNAHME || f.tick % 10 == 0)) {
                f.eigenerSprung = true;
                try {
                    p.setSpectatorTarget(f.kamera);
                } finally {
                    f.eigenerSprung = false;
                }
            }
            Bahn.Stand s = f.bahn.stand(Math.min(1.0, f.tick / (double) f.dauer));
            f.kamera.teleport(new Location(f.welt, s.x(), s.y(), s.z(), s.yaw(), s.pitch()));
            untertitel(f, s);
            if (f.tick % 50 == 20) p.sendActionBar(Component.text(T.t("Schleichen überspringt den Rundflug"), SANFT));
            if (f.tick >= f.dauer + NACHLAUF) beenden(f, true);
        }
    }

    /** Zeigt die Untertitel der Wegpunkte, kurz bevor die Kamera sie erreicht. */
    private static void untertitel(Fahrt f, Bahn.Stand s) {
        List<Bahn.Wegpunkt> w = f.bahn.punkte();
        for (int i = f.gezeigt + 1; i < w.size(); i++) {
            if (s.t() < i - VORLAUF) break;
            f.gezeigt = i;
            String text = w.get(i).text();
            if (text == null || text.isBlank()) continue;
            Titel.zeigen(f.p, Title.title(Component.empty(), Component.text(text, HELL),
                    Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(3200), Duration.ofMillis(700))));
        }
    }

    /** Beendet eine Fahrt und stellt alles wieder her; mit {@code weiter} folgt, was danach kommen soll. */
    private void beenden(Fahrt f, boolean weiter) {
        if (f.vorbei) return;
        f.vorbei = true;
        fahrten.remove(f.p.getUniqueId());
        Player p = f.p;
        f.eigenerSprung = true;
        try {
            // hat jemand den Spielmodus unterwegs geändert (ein Befehl), bleibt der neue
            if (p.getGameMode() == GameMode.SPECTATOR) {
                if (p.getSpectatorTarget() != null) p.setSpectatorTarget(null);
                p.setGameMode(f.modus);
            }
            p.teleport(f.ende != null ? f.ende : f.vorher);
            p.setAllowFlight(f.darfFliegen || f.modus == GameMode.CREATIVE);
            p.setFlying(p.getAllowFlight() && f.fliegt);
            p.setFallDistance(0);
            if (f.ueberspringen) Titel.weg(p);
        } finally {
            f.eigenerSprung = false;
        }
        p.getPersistentDataContainer().remove(zurueck);
        f.kamera.remove();
        if (weiter && f.danach != null) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline()) f.danach.run();
            }, 10L);
        }
    }

    /** Beendet alle Fahrten (beim Abschalten des Plugins). */
    public void stop() {
        wartend.clear();
        for (Fahrt f : List.copyOf(fahrten.values())) beenden(f, false);
    }

    // ---- Wiederherstellen nach einem Absturz ------------------------------------------------------

    /** Merkt sich im Spieler selbst, wie es vorher war: Welt;x;y;z;yaw;pitch;Modus;darfFliegen;fliegt. */
    private void merken(Fahrt f) {
        Location l = f.ende != null ? f.ende : f.vorher;
        String text = String.join(";", l.getWorld().getName(), Double.toString(l.getX()), Double.toString(l.getY()),
                Double.toString(l.getZ()), Float.toString(l.getYaw()), Float.toString(l.getPitch()), f.modus.name(),
                Boolean.toString(f.darfFliegen), Boolean.toString(f.fliegt));
        f.p.getPersistentDataContainer().set(zurueck, PersistentDataType.STRING, text);
    }

    /** Liegt noch eine unterbrochene Fahrt im Spieler (nach einem Absturz)? Dann zurück wie vorher. */
    public void wiederherstellen(Player p) {
        if (fahrten.containsKey(p.getUniqueId())) return;
        String text = p.getPersistentDataContainer().get(zurueck, PersistentDataType.STRING);
        if (text == null) return;
        p.getPersistentDataContainer().remove(zurueck);
        String[] t = text.split(";");
        if (t.length < 9) return;
        try {
            GameMode modus = GameMode.valueOf(t[6].toUpperCase(Locale.ROOT));
            World w = Bukkit.getWorld(t[0]);
            Location ort = w == null ? Bukkit.getWorlds().getFirst().getSpawnLocation()
                    : new Location(w, Double.parseDouble(t[1]), Double.parseDouble(t[2]), Double.parseDouble(t[3]),
                    Float.parseFloat(t[4]), Float.parseFloat(t[5]));
            if (p.getGameMode() == GameMode.SPECTATOR) p.setGameMode(modus);
            p.teleport(ort);
            p.setAllowFlight(Boolean.parseBoolean(t[7]) || modus == GameMode.CREATIVE);
            p.setFlying(p.getAllowFlight() && Boolean.parseBoolean(t[8]));
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning(T.t("Unterbrochene Kamerafahrt von {0} ließ sich nicht zurücksetzen: {1}", p.getName(), text));
        }
    }

    // ---- Ereignisse -------------------------------------------------------------------------------

    /** Schleichen lässt die Kamera los: Dann ist der Flug vorbei. */
    @EventHandler
    public void losgelassen(PlayerStopSpectatingEntityEvent e) {
        Fahrt f = fahrten.get(e.getPlayer().getUniqueId());
        if (f == null || f.vorbei || f.eigenerSprung || e.getSpectatorTarget() != f.kamera) return;
        f.ueberspringen = true;
    }

    /** Schickt etwas anderes die Spielerin oder den Spieler woandershin, endet der Flug dort. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void sprung(PlayerTeleportEvent e) {
        Fahrt f = fahrten.get(e.getPlayer().getUniqueId());
        if (f == null || f.vorbei || f.eigenerSprung || e.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE) return;
        f.ende = e.getTo().clone();
        f.ueberspringen = true;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void weg(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        wartend.remove(id);
        Fahrt f = fahrten.get(id);
        if (f != null) beenden(f, false);
    }

    @EventHandler
    public void da(PlayerJoinEvent e) {
        wiederherstellen(e.getPlayer());
    }

    // ---- Ziel -------------------------------------------------------------------------------------

    /**
     * Das Ziel einer Fahrt, die bei {@code ende} landet: Augenhöhe und Blick wie dort. Für Wege relativ
     * zur Stadtmitte um ({@code mitteX}, {@code mitteZ}) verschoben.
     */
    public static Kamerawege.Ziel ziel(Location ende, double mitteX, double mitteZ) {
        Vector v = ende.getDirection().multiply(10);
        double x = ende.getX() - mitteX;
        double y = ende.getY() + AUGE;
        double z = ende.getZ() - mitteZ;
        return new Kamerawege.Ziel(x, y, z, x + v.getX(), y + v.getY(), z + v.getZ());
    }
}
