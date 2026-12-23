package dev.pfotenhain.club;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.gasse.Gassenplan;
import dev.pfotenhain.gasse.LindengasseService;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.musik.MusicDirector;
import dev.pfotenhain.npc.NpcService;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.zeit.GameClock;
import io.papermc.paper.math.Position;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Der Sternenkeller: ein Club für alle, tief unter der Lindengasse. Zu den Öffnungszeiten ({@code club}
 * in config.yml, Standard freitags und samstags von 20 bis 2 Uhr) führt die Tür des Sternenkellers
 * hinunter in den Keller, wo DJ Lux auflegt; durch die Tür im Keller geht es wieder hinaus. Die Musik
 * kommt vom Ort lindengasse_club (die Reihe "club"). Die Tanzfläche leuchtet für jeden Gast im Takt seiner
 * eigenen Musik (die Blöcke ändern sich nur für ihn, siehe {@link Discolicht}), die Discokugel dreht sich
 * und wirft Lichtpunkte, und wer auf der Fläche im Takt springt oder sich duckt, bringt sie zum Funkeln.
 * Kurz vor Schluss sagt Lux Bescheid, dann geht es für alle hinaus.
 */
public final class ClubService implements Listener, Runnable {

    public static final String FIGUR = "lux";
    /** Die Häuser in lindengasse.yml: der Eingang an der Gasse und der Club darunter. */
    public static final String EINGANG = "sternenkeller";
    public static final String KELLER = "keller";
    /** Das Schild neben der Tür (Öffnungszeiten) und der Aushang am Schwarzen Brett. */
    public static final char SCHILD = '1';
    public static final String BRETT = "brett";
    public static final char AUSHANG = '3';
    /** Die Tanzfläche: alle Blöcke aus schwarzem Glas im Keller. */
    public static final String PLATTE = "minecraft:black_stained_glass";
    /** So lange hat der Club bei {@code /pfote club probe} offen. */
    public static final Duration PROBE = Duration.ofMinutes(30);
    static final Duration WARNUNG = Duration.ofMinutes(5);
    /** Höchstens ein Musikwunsch so oft. */
    static final long WUNSCH_PAUSE_MS = 60_000L;
    /** Das Licht kommt so viel nach dem Schlag: So lange braucht die Musik ungefähr bis ins Ohr. */
    static final long VERSATZ_MS = 120L;
    private static final TextColor FARBE = TextColor.color(0xB48CF0);
    private static final TextColor SANFT = TextColor.color(0xD9CCF2);
    /** Das Modell der Discokugel im Ressourcenpaket (tools/pack/discokugel.py). */
    public static final String KUGEL = "pfotenhain:club/discokugel";
    private static final NamespacedKey KUGEL_MODELL = NamespacedKey.fromString(KUGEL);

    /** Wo im Club was ist, aus den Plänen der Lindengasse, in Weltkoordinaten. */
    private record Ort(World welt, Gassenplan.Stelle eingang, Gassenplan.Stelle ausgang, Location draussen,
                       Location drinnen, int[] raum, List<Gassenplan.Stelle> platten, Set<Long> plattenSchluessel,
                       int[] flaeche, Location kugel, List<Location> plattenspieler) {

        /** Im Club (einschließlich der Wände)? */
        boolean drin(Location l) {
            return l.getWorld() == welt && l.getX() >= raum[0] && l.getX() < raum[3] + 1 && l.getY() >= raum[1]
                    && l.getY() < raum[4] + 1 && l.getZ() >= raum[2] && l.getZ() < raum[5] + 1;
        }

        boolean platte(int x, int y, int z) {
            return plattenSchluessel.contains(schluessel(x, y, z));
        }
    }

    /** Wo ein Gast in seiner Musik ist: Schlag, Millisekunden seit Stückbeginn und die Takte. */
    private record Schlag(long nummer, long ms, int[] takte) {
    }

    /** Was ein Gast gerade sieht. */
    private static final class Gast {
        long schlag = Long.MIN_VALUE;
        boolean bunt;
        int serie;
        long letzterSchritt;
    }

    private final Plugin plugin;
    private final Logger log;
    private final LindengasseService gasse;
    private final MusicDirector musik;
    private final NpcService npcs;
    private final DialogEngine dialogs;
    private final Supplier<ZonedDateTime> uhr;
    private final Function<Player, ZoneId> zone;
    private final Predicate<Player> baumodus;
    private final boolean aktiv;
    private final Clubzeiten zeiten;
    private final BlockData dunkel = Material.BLACK_STAINED_GLASS.createBlockData();
    private final BlockData[] glas;
    /** Takt für alle ohne Clubmusik (Musik aus, oder das Stück wechselt gerade). */
    private final long uhrStart = MusicDirector.jetzt();

    private boolean offen;
    /** Ende eines Probeabends (Millisekunden), 0 ohne Probe. */
    private long probeBis;
    /** Ein Admin hat früher zugemacht: zu bis zum Ende dieses Abends. */
    private LocalDateTime zuBis;
    private boolean gewarnt;
    private long tick;
    private long wunschBis;
    private long djSchlag = Long.MIN_VALUE;
    private UUID kugel;
    private float kugelWinkel;
    private Ort ort;
    private Gassenplan ortPlan;
    private final Map<UUID, Gast> gaeste = new HashMap<>();
    /** Wer an diesem Abend schon hereingekommen ist (die Begrüßung kommt einmal). */
    private final Set<UUID> begruesst = new HashSet<>();

    public ClubService(Plugin plugin, LindengasseService gasse, MusicDirector musik, NpcService npcs, DialogEngine dialogs,
                       Supplier<ZonedDateTime> uhr, Function<Player, ZoneId> zone, Predicate<Player> baumodus) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.gasse = gasse;
        this.musik = musik;
        this.npcs = npcs;
        this.dialogs = dialogs;
        this.uhr = uhr;
        this.zone = zone;
        this.baumodus = baumodus;
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("club");
        this.aktiv = c == null || c.getBoolean("aktiv", true);
        List<String> probleme = new ArrayList<>();
        List<String> tage = c == null ? List.of() : c.getStringList("tage");
        this.zeiten = c == null ? Clubzeiten.STANDARD : Clubzeiten.aus(tage.isEmpty() ? List.of("freitag", "samstag") : tage,
                c.getInt("von", Clubzeiten.STANDARD.von()), c.getInt("bis", Clubzeiten.STANDARD.bis()), probleme);
        probleme.forEach(pr -> log.warning("config.yml: " + pr));
        this.glas = new BlockData[Discolicht.FARBEN.size()];
        for (int i = 0; i < glas.length; i++) {
            Material m = Material.matchMaterial(Discolicht.FARBEN.get(i) + "_stained_glass");
            glas[i] = (m == null ? Material.WHITE_STAINED_GLASS : m).createBlockData();
        }
        gasse.aushang(EINGANG, SCHILD, this::schild);
        gasse.aushang(BRETT, AUSHANG, this::aushang);
    }

    // ---- Abfragen ---------------------------------------------------------------------------------

    public boolean offen() {
        return offen;
    }

    public Clubzeiten zeiten() {
        return zeiten;
    }

    /** Ist die Figur da? Lux steht nur im Keller, solange der Club offen hat. */
    public boolean da(String npcId) {
        return !FIGUR.equals(npcId) || offen;
    }

    private LocalDateTime jetzt() {
        return uhr.get().toLocalDateTime();
    }

    /** Wann der laufende Abend endet (bei einer Probe deren Ende, falls es später ist). */
    private Optional<LocalDateTime> schluss(LocalDateTime jetzt) {
        Optional<LocalDateTime> regulaer = aktiv && zuBis == null ? zeiten.schluss(jetzt) : Optional.empty();
        if (probeBis <= 0) return regulaer;
        LocalDateTime probe = jetzt.plus(Duration.ofMillis(Math.max(0, probeBis - System.currentTimeMillis())));
        return Optional.of(regulaer.filter(r -> r.isAfter(probe)).orElse(probe));
    }

    /** "gerade jetzt", "heute ab 20 Uhr", "morgen ab 20 Uhr", "am Freitag ab 20 Uhr" */
    private String naechster(LocalDateTime jetzt, int versatz) {
        if (offen) return T.t("gerade jetzt");
        if (!aktiv) return T.t("erst nach der Pause");
        return zeiten.naechsteOeffnung(jetzt)
                .map(t -> Clubzeiten.wann(jetzt.plusMinutes(versatz), t.plusMinutes(versatz))).orElse("–");
    }

    /**
     * Der Club richtet sich nach der Uhr des Servers, gesagt wird die Zeit aber so, wie sie auf der eigenen Uhr
     * steht: Um so viele Minuten geht die Uhr dieses Spielers voraus (0 ohne Spieler).
     */
    private int versatz(Player p) {
        return p == null ? 0 : GameClock.versatz(uhr.get(), zone.apply(p));
    }

    private static String uhrzeit(Optional<LocalDateTime> t, int versatz) {
        return t.map(x -> Clubzeiten.uhr(x.plusMinutes(versatz))).orElse("–");
    }

    // ---- Jeden Tick -------------------------------------------------------------------------------

    @Override
    public void run() {
        tick++;
        if (tick % 20 == 0) sekunde();
        if (offen) licht();
    }

    private void sekunde() {
        LocalDateTime jetzt = jetzt();
        if (probeBis > 0 && System.currentTimeMillis() >= probeBis) probeBis = 0;
        if (zuBis != null && !jetzt.isBefore(zuBis)) zuBis = null;
        boolean soll = probeBis > 0 || (aktiv && zuBis == null && zeiten.offen(jetzt));
        if (soll && !offen) oeffnen(jetzt);
        else if (!soll && offen) schliessen(T.t("Der Sternenkeller macht zu. Gute Nacht und bis zum nächsten Mal!"));
        Ort o = ort();
        if (o == null) return;
        if (offen) {
            Optional<LocalDateTime> s = schluss(jetzt);
            if (!gewarnt && s.isPresent() && !jetzt.plus(WARNUNG).isBefore(s.get())) {
                gewarnt = true;
                warnen(o);
            }
            kugel(o);
        } else {
            // wer bei geschlossenem Club im Keller steht (etwa nach dem Einloggen), kommt hinaus
            for (Player p : o.welt().getPlayers()) {
                if (o.drin(p.getLocation()) && !baumodus.test(p)) hinaus(p, o, T.t("Der Sternenkeller hat gerade zu."));
            }
        }
    }

    private void oeffnen(LocalDateTime jetzt) {
        offen = true;
        gewarnt = false;
        wunschBis = 0;
        begruesst.clear();
        Optional<LocalDateTime> bis = schluss(jetzt);
        log.info(T.t("Sternenkeller: offen bis {0}{1}", uhrzeit(bis, 0), probeBis > 0 ? T.t(" (Probe)") : ""));
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(Component.text(T.t("✦ Der Sternenkeller hat geöffnet! "), FARBE).append(Component.text(
                    T.t("DJ Lux legt bis {0} auf. Die Tür ist in der Lindengasse, gegenüber vom Haus am Bach.", uhrzeit(bis, versatz(p))), SANFT)));
            p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.5f, 1.2f);
        }
    }

    private void schliessen(String nachricht) {
        offen = false;
        probeBis = 0;
        log.info(T.t("Sternenkeller: zu"));
        Ort o = ort();
        if (o != null) {
            for (Player p : o.welt().getPlayers()) {
                if (o.drin(p.getLocation()) && !baumodus.test(p)) hinaus(p, o, nachricht);
            }
            for (UUID u : gaeste.keySet()) {
                Player p = Bukkit.getPlayer(u);
                if (p != null) zurueck(p, o);
            }
        }
        gaeste.clear();
        kugelWeg();
    }

    private void warnen(Ort o) {
        Component c = Component.text(T.t("✦ Lux: "), FARBE).append(Component.text(
                T.t("„Noch {0} Minuten, dann ist Schluss für heute. Das letzte Lied geht an euch!“", WARNUNG.toMinutes()), SANFT));
        for (Player p : o.welt().getPlayers()) {
            if (o.drin(p.getLocation())) p.sendMessage(c);
        }
    }

    // ---- Licht im Takt ----------------------------------------------------------------------------

    private void licht() {
        Ort o = ort();
        if (o == null) return;
        long jetzt = MusicDirector.jetzt();
        Set<UUID> da = new HashSet<>();
        Gast taktgeber = null;
        for (Player p : o.welt().getPlayers()) {
            if (!o.drin(p.getLocation())) continue;
            da.add(p.getUniqueId());
            Gast g = gaeste.computeIfAbsent(p.getUniqueId(), u -> new Gast());
            if (taktgeber == null) taktgeber = g;
            Schlag s = schlag(p, jetzt);
            if (s.nummer() == g.schlag || s.nummer() < 0) continue;
            g.schlag = s.nummer();
            flaeche(p, o, s.nummer());
            g.bunt = true;
            funkeln(p, o, s.nummer());
        }
        // Wer anders hinausgekommen ist (Befehl, Reise): Die Fläche sieht wieder aus wie gebaut
        gaeste.entrySet().removeIf(e -> {
            if (da.contains(e.getKey())) return false;
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null && e.getValue().bunt && p.getWorld() == o.welt()) zurueck(p, o);
            return true;
        });
        // Lux und die Plattenspieler gehen mit dem ersten Gast mit
        if (taktgeber != null && taktgeber.schlag != djSchlag && taktgeber.schlag >= 0) {
            djSchlag = taktgeber.schlag;
            dj(o, djSchlag);
        }
    }

    private Schlag schlag(Player p, long jetzt) {
        Optional<MusicDirector.Takt> t = musik.takt(p);
        if (t.isPresent() && t.get().takteMs().length >= 2) {
            long ms = jetzt - t.get().beginn() - VERSATZ_MS;
            return new Schlag(Discolicht.schlag(ms, t.get().takteMs()), ms, t.get().takteMs());
        }
        long ms = jetzt - uhrStart;
        return new Schlag(Discolicht.schlag(ms, null), ms, null);
    }

    private void flaeche(Player p, Ort o, long s) {
        Map<Position, BlockData> m = new HashMap<>();
        int[] f = o.flaeche();
        for (Gassenplan.Stelle st : o.platten()) {
            int farbe = Discolicht.farbe(s, st.x() - f[0], st.z() - f[1], f[2], f[3]);
            m.put(Position.block(st.x(), st.y(), st.z()), farbe == Discolicht.AUS ? dunkel : glas[farbe]);
        }
        p.sendMultiBlockChange(m);
    }

    /** Die Tanzfläche wieder so, wie sie gebaut ist. */
    private void zurueck(Player p, Ort o) {
        if (!p.isOnline() || p.getWorld() != o.welt()) return;
        Map<Position, BlockData> m = new HashMap<>();
        for (Gassenplan.Stelle st : o.platten()) {
            if (!o.welt().isChunkLoaded(st.x() >> 4, st.z() >> 4)) continue;
            m.put(Position.block(st.x(), st.y(), st.z()), o.welt().getBlockAt(st.x(), st.y(), st.z()).getBlockData());
        }
        if (!m.isEmpty()) p.sendMultiBlockChange(m);
    }

    /** Lichtpunkte der Discokugel an Wänden und Decke, nur für diesen Gast und in seinem Takt. */
    private void funkeln(Player p, Ort o, long s) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int[] raum = o.raum();
        double x1 = raum[0] + 1.05;
        double x2 = raum[3] - 0.05;
        double z1 = raum[2] + 1.05;
        double z2 = raum[5] - 0.05;
        double y1 = raum[1] + 2.4;
        double y2 = raum[4] - 0.05;
        for (int i = 0; i < 6; i++) {
            double x = r.nextDouble(x1, x2);
            double y = r.nextDouble(y1, y2);
            double z = r.nextDouble(z1, z2);
            switch (r.nextInt(5)) {
                case 0 -> x = x1;
                case 1 -> x = x2;
                case 2 -> z = z1;
                case 3 -> z = z2;
                default -> y = y2;
            }
            int rgb = Discolicht.RGB[r.nextInt(Discolicht.RGB.length)];
            p.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(rgb), 1.4f));
        }
        if (s % 4 == 0) p.spawnParticle(Particle.END_ROD, o.kugel(), 4, 0.3, 0.3, 0.3, 0.015);
    }

    /** Lux schwingt im Takt die Pfoten, über den Plattenspielern tanzen Noten. */
    private void dj(Ort o, long s) {
        if (s % 2 == 0 && npcs.entity(FIGUR) instanceof LivingEntity lux) {
            if ((s / 2) % 2 == 0) lux.swingMainHand();
            else lux.swingOffHand();
        }
        if (s % 4 == 0) {
            double farbe = ((s / 4) % 24) / 24.0;
            for (Location l : o.plattenspieler()) o.welt().spawnParticle(Particle.NOTE, l, 0, farbe, 0, 0, 1);
        }
    }

    // ---- Discokugel -------------------------------------------------------------------------------

    private void kugel(Ort o) {
        Entity e = kugel == null ? null : Bukkit.getEntity(kugel);
        if (e == null || !e.isValid()) {
            kugel = null;
            Location l = o.kugel();
            if (!l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) return;
            ItemStack item = ItemStack.of(ItemFactory.BASIS);
            item.editMeta(m -> m.setItemModel(KUGEL_MODELL));
            ItemDisplay d = l.getWorld().spawn(l, ItemDisplay.class, it -> {
                it.setPersistent(false);
                it.setItemStack(item);
                it.setBrightness(new Display.Brightness(15, 15));
                it.setViewRange(0.6f);
                it.setTransformation(kugelForm(kugelWinkel));
            });
            kugel = d.getUniqueId();
            return;
        }
        if (tick % 40 == 0 && e instanceof ItemDisplay d) {
            // eine Vierteldrehung in zwei Sekunden: Der Client gleitet hinüber, die Kugel dreht sich ruhig
            kugelWinkel = (kugelWinkel + 90f) % 360f;
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(40);
            d.setTransformation(kugelForm(kugelWinkel));
        }
    }

    private static Transformation kugelForm(float winkel) {
        return new Transformation(new Vector3f(), new Quaternionf().rotationY((float) Math.toRadians(winkel)),
                new Vector3f(0.9f), new Quaternionf());
    }

    private void kugelWeg() {
        Entity e = kugel == null ? null : Bukkit.getEntity(kugel);
        if (e != null) e.remove();
        kugel = null;
    }

    // ---- Türen ------------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.LOW)
    public void onTuer(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        if (b == null || !Tag.DOORS.isTagged(b.getType())) return;
        Ort o = ort();
        if (o == null || b.getWorld() != o.welt()) return;
        Player p = e.getPlayer();
        if (p.isSneaking() && e.getItem() != null && e.getItem().getType().isBlock()) return; // im Baumodus etwas anbauen
        int y = b.getBlockData() instanceof Bisected h && h.getHalf() == Bisected.Half.TOP ? b.getY() - 1 : b.getY();
        if (gleich(o.eingang(), b.getX(), y, b.getZ())) {
            e.setCancelled(true);
            if (offen) hinein(p, o);
            else zuMeldung(p);
        } else if (gleich(o.ausgang(), b.getX(), y, b.getZ())) {
            e.setCancelled(true);
            hinaus(p, o, null);
        }
    }

    private static boolean gleich(Gassenplan.Stelle s, int x, int y, int z) {
        return s.x() == x && s.y() == y && s.z() == z;
    }

    private void hinein(Player p, Ort o) {
        p.teleportAsync(o.drinnen()).thenAccept(ok -> {
            if (!ok || !p.isOnline()) return;
            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 14, 0, false, false, false));
            p.playSound(o.drinnen(), Sound.BLOCK_WOODEN_DOOR_CLOSE, 0.6f, 1f);
            if (begruesst.add(p.getUniqueId())) {
                Titel.zeigen(p, Title.title(Component.text(T.t("✦ Sternenkeller ✦"), FARBE), Component.text(T.t("DJ Lux legt auf"), SANFT),
                        Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(2500), Duration.ofMillis(900))));
            }
        });
    }

    private void hinaus(Player p, Ort o, String nachricht) {
        Gast g = gaeste.remove(p.getUniqueId());
        if (g != null && g.bunt) zurueck(p, o);
        p.teleportAsync(o.draussen()).thenAccept(ok -> {
            if (!ok || !p.isOnline()) return;
            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 14, 0, false, false, false));
            p.playSound(o.draussen(), Sound.BLOCK_WOODEN_DOOR_CLOSE, 0.6f, 1f);
            if (nachricht != null) p.sendMessage(Component.text("✦ " + nachricht, SANFT));
        });
    }

    private void zuMeldung(Player p) {
        int v = versatz(p);
        String text = aktiv ? T.t("Der Sternenkeller hat gerade zu. Offen ist {0}, das nächste Mal {1}.", zeiten.text(v), naechster(jetzt(), v))
                : T.t("Der Sternenkeller macht gerade Pause.");
        p.sendMessage(Component.text("✦ ", FARBE).append(Component.text(text, SANFT)));
        p.playSound(p.getLocation(), Sound.BLOCK_WOODEN_TRAPDOOR_CLOSE, 0.5f, 0.7f);
    }

    // ---- Tanzen -----------------------------------------------------------------------------------

    @EventHandler
    public void onDucken(PlayerToggleSneakEvent e) {
        if (e.isSneaking()) tanzen(e.getPlayer());
    }

    @EventHandler
    public void onSprung(PlayerJumpEvent e) {
        tanzen(e.getPlayer());
    }

    /** Ein Schritt auf der Tanzfläche: Im Takt funkelt es (für alle zu sehen), und die Serie wächst. */
    private void tanzen(Player p) {
        if (!offen) return;
        Ort o = ort();
        if (o == null) return;
        Location l = p.getLocation();
        if (!o.platte(l.getBlockX(), l.getBlockY() - 1, l.getBlockZ())) return;
        Gast g = gaeste.computeIfAbsent(p.getUniqueId(), u -> new Gast());
        long jetzt = MusicDirector.jetzt();
        if (jetzt - g.letzterSchritt < 180) return; // Sprung und Ducken zugleich zählen einmal
        g.letzterSchritt = jetzt;
        Schlag s = schlag(p, jetzt);
        if (Discolicht.abstand(s.ms(), s.takte()) > Discolicht.IM_TAKT_MS) {
            g.serie = 0;
            return;
        }
        g.serie++;
        int rgb = Discolicht.RGB[(int) Math.floorMod(s.nummer(), Discolicht.RGB.length)];
        World w = o.welt();
        w.spawnParticle(Particle.DUST, l.getX(), l.getY() + 0.15, l.getZ(), 10, 0.35, 0.05, 0.35, 0,
                new Particle.DustOptions(Color.fromRGB(rgb), 1.1f));
        boolean stern = g.serie % 16 == 0;
        if (stern) {
            w.spawnParticle(Particle.END_ROD, l.getX(), l.getY() + 1.0, l.getZ(), 14, 0.4, 0.6, 0.4, 0.03);
            p.playSound(l, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.4f);
        }
        p.sendActionBar(Component.text(stern ? T.t("✦ Tanzstern! {0} im Takt ✦", g.serie) : T.t("♪ Im Takt! ×{0}", g.serie),
                stern ? FARBE : SANFT));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        gaeste.remove(e.getPlayer().getUniqueId());
    }

    // ---- Schilder ---------------------------------------------------------------------------------

    private List<String> schild() {
        LocalDateTime jetzt = jetzt();
        return zeiten.schild(jetzt, offen, schluss(jetzt).orElse(jetzt), aktiv);
    }

    private List<String> aushang() {
        LocalDateTime jetzt = jetzt();
        return zeiten.aushang(jetzt, offen, schluss(jetzt).orElse(jetzt), aktiv);
    }

    // ---- Dialoge ----------------------------------------------------------------------------------

    /**
     * Platzhalter für alle Dialoge: {club_zeiten} ("freitags und samstags von 20 bis 2 Uhr"), {club_schluss}
     * (wann der laufende oder nächste Abend endet, "2 Uhr") und {club_naechster} ("heute ab 20 Uhr").
     */
    public Map<String, String> platzhalter(Player p) {
        LocalDateTime jetzt = jetzt();
        int versatz = versatz(p);
        Map<String, String> v = new HashMap<>();
        v.put("club_zeiten", zeiten.text(versatz));
        v.put("club_schluss", uhrzeit(schluss(jetzt).or(() -> zeiten.naechsteOeffnung(jetzt).flatMap(zeiten::schluss)), versatz));
        v.put("club_naechster", naechster(jetzt, versatz));
        return v;
    }

    /**
     * club:wunsch &lt;stück&gt; (oder "zufall"): Lux spielt allen im Keller ein Stück aus der Reihe club,
     * höchstens eins pro Minute (sonst geht es mit lux.wunsch.warte weiter).
     */
    public void aktion(Player p, String arg) {
        String[] a = arg == null ? new String[0] : arg.trim().split("\\s+");
        if (a.length == 2 && a[0].equals("wunsch")) {
            wunsch(p, a[1]);
        } else {
            log.warning(T.t("Dialog-Aktion club: unbekannt: {0}", arg));
        }
    }

    private void wunsch(Player p, String stueck) {
        List<String> reihe = musik.reihe("club");
        Ort o = ort();
        if (reihe.isEmpty() || o == null || !offen) return;
        long ms = System.currentTimeMillis();
        if (ms < wunschBis) {
            dialogs.redirect(p, "lux.wunsch.warte");
            return;
        }
        String s = stueck.equals("zufall") ? reihe.get(ThreadLocalRandom.current().nextInt(reihe.size())) : stueck;
        if (!reihe.contains(s)) {
            log.warning(T.t("Dialog-Aktion club: kein Clubstück: {0}", stueck));
            return;
        }
        wunschBis = ms + WUNSCH_PAUSE_MS;
        Component c = Component.text(T.t("✦ Lux spielt „{0}“", musik.titel(s).orElse(s)), FARBE)
                .append(Component.text(T.t(" – gewünscht von {0}!", p.getName()), SANFT));
        for (Player q : o.welt().getPlayers()) {
            if (!o.drin(q.getLocation())) continue;
            musik.playOnce(q, s);
            q.sendMessage(c);
        }
    }

    // ---- /pfote club ------------------------------------------------------------------------------

    /** Öffnungszeiten, ob gerade offen ist und wie viele da sind. @param fragt wer fragt (null: die Konsole) */
    public List<Component> info(Player fragt) {
        LocalDateTime jetzt = jetzt();
        int v = versatz(fragt);
        List<Component> out = new ArrayList<>();
        if (offen) {
            Ort o = ort();
            long da = o == null ? 0 : o.welt().getPlayers().stream().filter(p -> o.drin(p.getLocation())).count();
            out.add(Component.text(T.t("✦ Sternenkeller: "), FARBE).append(Component.text(T.t("offen bis {0}, gerade {1} im Club. Die Tür ist in der Lindengasse, gegenüber vom Haus am Bach.",
                    uhrzeit(schluss(jetzt), v), da), SANFT)));
        } else if (aktiv) {
            out.add(Component.text(T.t("✦ Sternenkeller: "), FARBE).append(Component.text(T.t("offen {0}. Das nächste Mal {1}.",
                    zeiten.text(v), naechster(jetzt, v)), SANFT)));
        } else {
            out.add(Component.text(T.t("✦ Sternenkeller: "), FARBE).append(Component.text(T.t("macht gerade Pause."), SANFT)));
        }
        return out;
    }

    /** Für Admins: Der Club hat {@link #PROBE} lang offen. Geht nicht, solange er schon offen ist. */
    public boolean probe() {
        if (offen) return false;
        probeBis = System.currentTimeMillis() + PROBE.toMillis();
        oeffnen(jetzt());
        return true;
    }

    /** Für Admins: jetzt zumachen (eine Probe endet, ein regulärer Abend ist für heute vorbei). */
    public boolean zumachen() {
        if (!offen) return false;
        LocalDateTime jetzt = jetzt();
        zuBis = zeiten.schluss(jetzt).orElse(null);
        schliessen(T.t("Der Sternenkeller macht heute früher zu. Gute Nacht!"));
        return true;
    }

    public void stop() {
        Ort o = ort();
        if (o != null) {
            for (UUID u : gaeste.keySet()) {
                Player p = Bukkit.getPlayer(u);
                if (p != null) zurueck(p, o);
            }
        }
        gaeste.clear();
        kugelWeg();
    }

    // ---- Ort --------------------------------------------------------------------------------------

    private Ort ort() {
        World w = gasse.welt();
        if (!gasse.aktiv() || w == null) return null;
        Gassenplan plan = gasse.plan();
        if (plan == ortPlan && (ort == null || ort.welt() == w)) return ort;
        ortPlan = plan;
        ort = ortAus(w, plan);
        if (ort == null) log.warning(T.t("Sternenkeller: In lindengasse.yml fehlen Eingang oder Keller (mit Tür und Tanzfläche)."));
        return ort;
    }

    private static Ort ortAus(World w, Gassenplan plan) {
        Optional<Gassenplan.Haus> he = plan.haus(EINGANG);
        Optional<Gassenplan.Haus> hk = plan.haus(KELLER);
        if (he.isEmpty() || hk.isEmpty()) return null;
        Gassenplan.Haus e = he.get();
        Gassenplan.Haus k = hk.get();
        Optional<Gassenplan.Stelle> te = Gassenplan.tuer(e);
        Optional<Gassenplan.Stelle> tk = Gassenplan.tuer(k);
        List<Gassenplan.Stelle> platten = genau(k, PLATTE);
        if (te.isEmpty() || tk.isEmpty() || platten.isEmpty()) return null;
        int[] ve = Gassenplan.vorn(e);
        int[] vk = Gassenplan.vorn(k);
        Gassenplan.Stelle a = te.get();
        Gassenplan.Stelle b = tk.get();
        Location draussen = new Location(w, a.x() + ve[0] + 0.5, a.y(), a.z() + ve[1] + 0.5, Gassenplan.blick(e), 0f);
        Location drinnen = new Location(w, b.x() - vk[0] + 0.5, b.y(), b.z() - vk[1] + 0.5, Gassenplan.blick(k) + 180f, 0f);
        int[] f = Gassenplan.flaeche(k);
        int y0 = Gassenplan.ecke(k).y();
        int[] raum = {f[0], y0, f[1], f[2], y0 + k.plan().hoehe() - 1, f[3]};
        int x1 = Integer.MAX_VALUE;
        int z1 = Integer.MAX_VALUE;
        int x2 = Integer.MIN_VALUE;
        int z2 = Integer.MIN_VALUE;
        Set<Long> schluessel = new HashSet<>();
        for (Gassenplan.Stelle s : platten) {
            x1 = Math.min(x1, s.x());
            z1 = Math.min(z1, s.z());
            x2 = Math.max(x2, s.x());
            z2 = Math.max(z2, s.z());
            schluessel.add(schluessel(s.x(), s.y(), s.z()));
        }
        int[] flaeche = {x1, z1, x2 - x1 + 1, z2 - z1 + 1};
        int boden = platten.getFirst().y();
        Location kugel = genau(k, "minecraft:iron_chain").stream().min(Comparator.comparingInt(Gassenplan.Stelle::y))
                .map(s -> new Location(w, s.x() + 0.5, s.y() - 0.47, s.z() + 0.5)) // die Öse berührt die Kette
                .orElse(new Location(w, (x1 + x2 + 1) / 2.0, boden + 5.5, (z1 + z2 + 1) / 2.0));
        List<Location> plattenspieler = genau(k, "minecraft:jukebox").stream()
                .map(s -> new Location(w, s.x() + 0.5, s.y() + 1.2, s.z() + 0.5)).toList();
        return new Ort(w, a, b, draussen, drinnen, raum, platten, schluessel, flaeche, kugel, plattenspieler);
    }

    /** Die Stellen genau dieses Blocks im Haus (ohne Blöcke, deren Name nur so anfängt). */
    private static List<Gassenplan.Stelle> genau(Gassenplan.Haus h, String block) {
        List<Gassenplan.Stelle> out = new ArrayList<>();
        for (Map.Entry<Character, String> e : h.plan().palette().entrySet()) {
            String b = e.getValue();
            int k = b.indexOf('[');
            if ((k < 0 ? b : b.substring(0, k)).equals(block)) out.addAll(Gassenplan.finde(h, e.getKey()));
        }
        return out;
    }

    private static long schluessel(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }
}
