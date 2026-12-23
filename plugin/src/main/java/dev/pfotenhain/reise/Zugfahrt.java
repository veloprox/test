package dev.pfotenhain.reise;

import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.klang.SoundCatalog;
import dev.pfotenhain.sprache.T;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Der Dampfzug. Wer verreist, sitzt ein Stück vor dem Ziel im Wagen, fährt am Bahnsteig ein und steigt
 * dort aus; danach pfeift die Lok und dampft wieder davon. Schleichen springt gleich zum Halt.
 *
 * <p>Der Zug besteht aus ItemDisplays mit den Modellen aus {@code tools/pack/zug.py}. Sie sitzen als
 * Mitfahrer auf einem unsichtbaren Display, und nur dieses wird jeden Tick ein Stück weitergeschoben; die
 * Räder drehen sich passend zum Weg. Keines dieser Wesen wird gespeichert. Wer mitten in der Fahrt den
 * Server verlässt, steht schon am Bahnsteig; nach einem Absturz holt der nächste Beitritt sie oder ihn
 * vom Gleis.</p>
 *
 * <p>Ohne Zug reist man wie früher direkt ans Ziel: auf Bedrock, ohne geladenes Ressourcenpaket (oder mit
 * einem Paket ohne Zug) und wenn der Zug ausgeschaltet ist (config.yml: staedte.zug).</p>
 */
public final class Zugfahrt implements Listener, Runnable {

    /** Markiert alle Teile eines Zugs. */
    public static final String ZUG = "pfotenhain_zug";
    /** Spieler sitzen so weit über ihren Füßen (Minecraft setzt sie so auf ein Fahrzeug). */
    static final double MITFAHRER = 0.6;
    /** So viele Ticks nach dem Halt steigt man aus. */
    static final int AUSSTIEG = 8;
    /** So viele Ticks vor der Abfahrt pfeift die Lok. */
    static final int PFIFF_VORHER = 16;
    /** Alle so viele Blöcke stößt die Lok Dampf aus … */
    static final double PUFF = 2.86;
    /** … und alle so viele rumpelt der Wagen über einen Schienenstoß. */
    static final double STOSS = 3.5;
    /** So lang klingt die Bremse (Ticks): So früh vor dem Halt setzt sie ein. */
    static final int BREMSE = 44;
    /** Weiter dreht sich ein Rad je Tick nie, sonst scheint es rückwärts zu laufen (Bogenmaß). */
    static final double DREHUNG = 1.1;
    /** Alle so viele Ticks steht der nächste Halt in der Aktionsleiste. */
    private static final int ANSAGE = 40;
    /** Sichtweite der Teile (1 = 64 Blöcke): Der Zug ist schon von Weitem zu sehen. */
    private static final float SICHT = 2.0f;
    private static final TextColor SANFT = TextColor.color(0xC9A27E);

    private enum Phase { EINFAHRT, HALT, ABFAHRT }

    /** Ein Zug auf seinem Gleis, mit oder ohne Mitfahrer. */
    private static final class Fahrt {
        final World welt;
        final Strecke strecke;
        final ItemDisplay basis;
        final List<ItemDisplay> teile = new ArrayList<>();
        final List<ItemDisplay> achsen = new ArrayList<>();
        final double[] winkel;
        final String ziel;
        final Location ausstieg;
        final Location ersatz;
        /** So weit fährt der Zug nach dem Halt noch, bis die Lok am Ende des Gleises ist. */
        final double weit;
        /** Wer drinsitzt (null, sobald sie oder er ausgestiegen ist). */
        Player p;
        Runnable angekommen;
        Phase phase = Phase.EINFAHRT;
        int t;
        /** Stand des Sitzplatzes, gemessen vom Halt (vorher negativ). */
        double vomHalt;
        double gefahren;
        double naechsterPuff;
        double naechsterStoss;
        int puffe;
        boolean ueberspringen;

        Fahrt(World welt, Strecke strecke, ItemDisplay basis, int achsen, String ziel, Location ausstieg,
              Location ersatz, double weit, double vomHalt) {
            this.welt = welt;
            this.strecke = strecke;
            this.basis = basis;
            this.winkel = new double[achsen];
            this.ziel = ziel;
            this.ausstieg = ausstieg;
            this.ersatz = ersatz;
            this.weit = weit;
            this.vomHalt = vomHalt;
        }
    }

    private final Plugin plugin;
    private final Zugmodell modell;
    private final SoundCatalog klaenge;
    private final Predicate<Player> mitPaket;
    private final BooleanSupplier eingeschaltet;
    private final NamespacedKey merker;
    private final List<Fahrt> zuege = new ArrayList<>();
    private final Map<UUID, Fahrt> mitfahrer = new HashMap<>();

    /**
     * @param modell        der Zug aus zug-modelle.json (null: kein Zug, alle reisen direkt)
     * @param mitPaket      sieht diese Spielerin oder dieser Spieler die Modelle (Java mit geladenem Paket)?
     * @param eingeschaltet fährt der Zug überhaupt (config.yml: staedte.zug)?
     */
    public Zugfahrt(Plugin plugin, Zugmodell modell, SoundCatalog klaenge, Predicate<Player> mitPaket,
                    BooleanSupplier eingeschaltet) {
        this.plugin = plugin;
        this.modell = modell;
        this.klaenge = klaenge;
        this.mitPaket = mitPaket;
        this.eingeschaltet = eingeschaltet;
        this.merker = new NamespacedKey(plugin, "zug_ausstieg");
    }

    /** Fährt diese Spielerin oder dieser Spieler mit dem Zug (sonst geht es direkt ans Ziel)? */
    public boolean moeglich(Player p) {
        return modell != null && eingeschaltet.getAsBoolean() && p.getGameMode() != GameMode.SPECTATOR && mitPaket.test(p);
    }

    /** Sitzt sie oder er gerade im Zug? */
    public boolean faehrt(Player p) {
        return mitfahrer.containsKey(p.getUniqueId());
    }

    /** Wo sie oder er gleich aussteigt; leer, wenn niemand fährt. */
    public Optional<Location> ziel(Player p) {
        return Optional.ofNullable(mitfahrer.get(p.getUniqueId())).map(f -> f.ausstieg.clone());
    }

    /**
     * Bringt eine Spielerin oder einen Spieler mit dem Zug an den Bahnsteig der {@code strecke} in
     * {@code welt}; {@code ziel} steht als nächster Halt in der Aktionsleiste. Ohne Zug geht es direkt nach
     * {@code ersatz}, ebenso, wenn der Ausstieg verbaut ist. {@code angekommen} läuft, sobald sie oder er am
     * Ziel steht, aber nicht, wenn sie oder er unterwegs geht oder woandershin geschickt wird. Das Ergebnis
     * sagt, ob die Reise begonnen hat (im Hauptthread).
     */
    public CompletableFuture<Boolean> fahren(Player p, World welt, Strecke strecke, String ziel, Location ersatz,
                                             Runnable angekommen) {
        Fahrt alt = mitfahrer.get(p.getUniqueId());
        if (alt != null) verlassen(alt, false);
        if (!moeglich(p)) return direkt(p, ersatz, angekommen);
        Location fuesse = ort(welt, strecke, -modell.fahrplan().strecke()).subtract(0, MITFAHRER, 0);
        fuesse.setYaw(strecke.blick() + strecke.seitenblick());
        fuesse.setPitch(4f);
        return p.teleportAsync(fuesse).thenCompose(ok -> {
            if (!ok || !p.isOnline()) return CompletableFuture.completedFuture(false);
            if (p.getWorld() != welt || !einsteigen(p, welt, strecke, ziel, ersatz, angekommen)) {
                return direkt(p, ersatz, angekommen);
            }
            return CompletableFuture.completedFuture(true);
        });
    }

    private static CompletableFuture<Boolean> direkt(Player p, Location ziel, Runnable angekommen) {
        return p.teleportAsync(ziel).thenApply(ok -> {
            if (ok && angekommen != null) angekommen.run();
            return ok;
        });
    }

    private boolean einsteigen(Player p, World welt, Strecke st, String ziel, Location ersatz, Runnable angekommen) {
        double start = -modell.fahrplan().strecke();
        Location sitz = ort(welt, st, start);
        ItemDisplay basis = welt.spawn(sitz, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setTeleportDuration(2);
            d.addScoreboardTag(ZUG);
        });
        Location ausstieg = new Location(welt, st.ausstiegX(), st.ausstiegY(), st.ausstiegZ(), st.ausstiegBlick(), 0f);
        Fahrt f = new Fahrt(welt, st, basis, modell.achsen().size(), ziel, ausstieg, ersatz,
                abfahrtsweg(st, modell), start);
        for (Zugmodell.Teil t : modell.teile()) f.teile.add(teil(welt, sitz, t.modell(), t.mitte(), false));
        for (Zugmodell.Achse a : modell.achsen()) f.achsen.add(teil(welt, sitz, a.modell(), a.mitte(), true));
        f.teile.forEach(basis::addPassenger);
        f.achsen.forEach(basis::addPassenger);
        zuege.add(f);
        if (!basis.addPassenger(p)) {
            entfernen(f);
            return false;
        }
        f.p = p;
        f.angekommen = angekommen;
        mitfahrer.put(p.getUniqueId(), f);
        merken(p, f);
        klang(f, "zug.pfiff", punkt(f, modell.schornstein()), 2.5f, 1f);
        ansage(f);
        return true;
    }

    private ItemDisplay teil(World welt, Location ort, String modell, Zugmodell.Punkt mitte, boolean achse) {
        return welt.spawn(ort, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(ZUG);
            d.setItemStack(modellItem(modell));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setTransformation(lage(mitte, 0));
            d.setViewRange(SICHT);
            if (achse) d.setInterpolationDuration(1);
        });
    }

    private static ItemStack modellItem(String modell) {
        ItemStack st = ItemStack.of(ItemFactory.BASIS);
        NamespacedKey key = NamespacedKey.fromString(modell);
        st.editMeta(meta -> {
            if (key != null) meta.setItemModel(key);
            meta.setMaxStackSize(1);
        });
        return st;
    }

    /**
     * Lage eines Teils im Zug: an seiner Mitte, um die eigene Achse (links–rechts) gedreht. Die halbe
     * Drehung, mit der der Client Item-Displays zeichnet, ist ausgeglichen: Die Lok schaut nach vorn.
     */
    static Transformation lage(Zugmodell.Punkt mitte, double winkel) {
        return new Transformation(new Vector3f((float) mitte.links(), (float) mitte.oben(), (float) mitte.vorn()),
                new Quaternionf().rotateX((float) winkel), new Vector3f(1, 1, 1), ItemFactory.wieGezeichnet());
    }

    /** So weit fährt der Sitzplatz nach dem Halt, bis die Lok das Ende des Gleises erreicht. */
    static double abfahrtsweg(Strecke st, Zugmodell m) {
        return Math.max(0, st.voraus() - m.vorn());
    }

    /** Der Sitzplatz in der Welt, {@code vomHalt} Blöcke vor (oder hinter) dem Halt, Blick in Fahrtrichtung. */
    private Location ort(World welt, Strecke st, double vomHalt) {
        double[] s = st.punkt(vomHalt, modell.sitz(), 0, 0, 0);
        return new Location(welt, s[0], s[1], s[2], st.blick(), 0f);
    }

    private double[] punkt(Fahrt f, Zugmodell.Punkt p) {
        return f.strecke.punkt(f.vomHalt, modell.sitz(), p.links(), p.oben(), p.vorn());
    }

    // ---- Jeder Tick -------------------------------------------------------------------------------

    @Override
    public void run() {
        if (zuege.isEmpty()) return;
        for (Fahrt f : List.copyOf(zuege)) {
            if (!f.basis.isValid()) {
                entfernen(f);
                continue;
            }
            Player p = f.p;
            if (p != null && (!p.isOnline() || !f.basis.equals(p.getVehicle()) || p.getGameMode() == GameMode.SPECTATOR)) {
                verlassen(f, false);
            }
            switch (f.phase) {
                case EINFAHRT -> einfahrt(f);
                case HALT -> halten(f);
                case ABFAHRT -> abfahrt(f);
            }
        }
    }

    private void einfahrt(Fahrt f) {
        Fahrplan plan = modell.fahrplan();
        int ende = plan.einfahrt();
        f.t = f.ueberspringen ? ende : f.t + 1;
        double vomHalt = f.t >= ende ? 0 : plan.weg(f.t) - plan.strecke();
        if (!bewegen(f, vomHalt, f.t < ende - BREMSE)) {
            entfernen(f);
            return;
        }
        if (f.t == ende - BREMSE) klang(f, "zug.bremse", punkt(f, new Zugmodell.Punkt(0, -0.5, 0.5)), 1.2f, 1f);
        if (f.t % ANSAGE == 0 && f.t < ende) ansage(f);
        if (f.t < ende) return;
        f.phase = Phase.HALT;
        f.t = 0;
        if (!modell.zylinder().isEmpty()) klang(f, "zug.zischen", punkt(f, modell.zylinder().getFirst()), 1f, 1f);
        if (f.ueberspringen) aussteigen(f);
    }

    private void halten(Fahrt f) {
        f.t++;
        if (f.t <= 14 && f.t % 2 == 0) zylinderdampf(f);
        if (f.t >= AUSSTIEG || f.ueberspringen) aussteigen(f);
        int halt = modell.fahrplan().halt();
        if (f.t == Math.max(AUSSTIEG + 1, halt - PFIFF_VORHER)) klang(f, "zug.pfiff", punkt(f, modell.schornstein()), 2.5f, 1.06f);
        if (f.t >= Math.max(AUSSTIEG + 1, halt)) {
            f.phase = Phase.ABFAHRT;
            f.t = 0;
        }
    }

    private void abfahrt(Fahrt f) {
        Fahrplan plan = modell.fahrplan();
        f.t++;
        if (bewegen(f, plan.abfahrtWeg(f.t, f.weit), true) && f.t < plan.abfahrt(f.weit)) return;
        verdampfen(f);
        entfernen(f);
    }

    /**
     * Schiebt den Zug an seinen neuen Platz, dreht die Räder und macht Dampf und Geräusche. Falsch, wenn
     * das Gleis dort nicht geladen ist.
     */
    private boolean bewegen(Fahrt f, double vomHalt, boolean dampfen) {
        double ds = Math.abs(vomHalt - f.vomHalt);
        if (ds < 1e-6) return true;
        Location ziel = ort(f.welt, f.strecke, vomHalt);
        if (!f.welt.isChunkLoaded(ziel.getBlockX() >> 4, ziel.getBlockZ() >> 4)) return false;
        // seit Paper 1.21.10 nimmt ein Teleport die Mitfahrer immer mit (wie in Vanilla)
        f.basis.teleport(ziel);
        f.vomHalt = vomHalt;
        f.gefahren += ds;
        for (int i = 0; i < f.achsen.size(); i++) {
            Zugmodell.Achse a = modell.achsen().get(i);
            f.winkel[i] = (f.winkel[i] + Math.min(ds / a.radius(), DREHUNG)) % (2 * Math.PI);
            ItemDisplay d = f.achsen.get(i);
            d.setInterpolationDelay(0);
            d.setTransformation(lage(a.mitte(), f.winkel[i]));
        }
        if (f.gefahren >= f.naechsterPuff) {
            f.naechsterPuff = f.gefahren + PUFF;
            if (dampfen) puff(f);
        }
        if (f.gefahren >= f.naechsterStoss) {
            f.naechsterStoss = f.gefahren + STOSS;
            klang(f, "zug.schiene", punkt(f, new Zugmodell.Punkt(0, -0.7, 0)), 0.8f, hoehe(0.94, 1.06));
        }
        return true;
    }

    /** Ein Dampfstoß aus dem Schornstein, jeder zweite mit einer Rauchfahne, die lange in der Luft steht. */
    private void puff(Fahrt f) {
        f.puffe++;
        double[] s = punkt(f, modell.schornstein());
        f.welt.spawnParticle(Particle.CLOUD, s[0], s[1] + 0.1, s[2], 4, 0.12, 0.08, 0.12, 0.02);
        if (f.puffe % 2 == 0) {
            f.welt.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, s[0], s[1], s[2], 0, 0, 1, 0, 0.07, null, true);
        }
        klang(f, "zug.dampf", s, 1f, hoehe(0.92, 1.08));
    }

    /** Am Ende des Gleises verschwindet der Zug in einer Dampfwolke. */
    private void verdampfen(Fahrt f) {
        for (double vorn = modell.hinten(); vorn <= modell.vorn(); vorn += 0.75) {
            double[] s = punkt(f, new Zugmodell.Punkt(0, 1.2, vorn));
            f.welt.spawnParticle(Particle.CLOUD, s[0], s[1], s[2], 6, 0.45, 0.6, 0.45, 0.03, null, true);
        }
        double[] s = punkt(f, modell.schornstein());
        for (int i = 0; i < 3; i++) {
            f.welt.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, s[0], s[1] + i * 0.4, s[2], 0, 0, 1, 0, 0.05, null, true);
        }
    }

    /** Beim Halten zischt seitlich aus den Zylindern Dampf. */
    private void zylinderdampf(Fahrt f) {
        for (Zugmodell.Punkt z : modell.zylinder()) {
            double seite = Math.signum(z.links());
            double[] s = punkt(f, z);
            double[] daneben = punkt(f, new Zugmodell.Punkt(z.links() + seite, z.oben() - 0.1, z.vorn()));
            double dx = daneben[0] - s[0];
            double dz = daneben[2] - s[2];
            for (int i = 0; i < 2; i++) {
                f.welt.spawnParticle(Particle.CLOUD, s[0], s[1], s[2], 0, dx, -0.1, dz, 0.14);
            }
        }
    }

    private void ansage(Fahrt f) {
        Player p = f.p;
        if (p != null) {
            p.sendActionBar(Component.text(T.t("Nächster Halt: {0} · Schleichen: gleich aussteigen", f.ziel), SANFT));
        }
    }

    private void klang(Fahrt f, String id, double[] wo, float lautstaerke, float hoehe) {
        klaenge.find(id).ifPresent(k -> f.welt.playSound(k.sound(Sound.Source.NEUTRAL, lautstaerke, hoehe), wo[0], wo[1], wo[2]));
    }

    private static float hoehe(double von, double bis) {
        return (float) ThreadLocalRandom.current().nextDouble(von, bis);
    }

    // ---- Aussteigen und Aufräumen ------------------------------------------------------------------

    /** Am Bahnsteig aussteigen; danach kommt, was bei der Ankunft geschehen soll. */
    private void aussteigen(Fahrt f) {
        Player p = f.p;
        if (p == null) return;
        Runnable danach = f.angekommen;
        absetzen(f, p);
        if (!p.isOnline()) return;
        p.teleport(ausstiegsort(f));
        p.setFallDistance(0);
        p.sendActionBar(Component.empty());
        if (danach != null) danach.run();
    }

    /**
     * Die Fahrt endet für den Mitfahrer ohne Ankunft (Server verlassen, weggeschickt, Abschalten). Mit
     * {@code zumBahnsteig} steht sie oder er danach am Ausstieg, sonst bleibt sie oder er, wo sie oder er ist.
     */
    private void verlassen(Fahrt f, boolean zumBahnsteig) {
        Player p = f.p;
        if (p == null) return;
        absetzen(f, p);
        if (zumBahnsteig) {
            p.teleport(ausstiegsort(f));
            p.setFallDistance(0);
        }
    }

    /** Holt sie oder ihn aus dem Zug; der Zug selbst fährt allein weiter. */
    private void absetzen(Fahrt f, Player p) {
        f.p = null;
        f.angekommen = null;
        mitfahrer.remove(p.getUniqueId(), f);
        p.getPersistentDataContainer().remove(merker);
        if (f.basis.equals(p.getVehicle())) p.leaveVehicle();
    }

    private static Location ausstiegsort(Fahrt f) {
        return frei(f.ausstieg) ? f.ausstieg.clone() : f.ersatz.clone();
    }

    /** Kann man hier stehen (fester Boden, Platz für Füße und Kopf)? */
    static boolean frei(Location l) {
        Block fuss = l.getBlock();
        return fuss.isPassable() && fuss.getRelative(BlockFace.UP).isPassable() && fuss.getRelative(BlockFace.DOWN).isSolid();
    }

    /** Nimmt den Zug vom Gleis; wer noch drinsitzt, steigt vorher am Bahnsteig aus (und ist angekommen). */
    private void entfernen(Fahrt f) {
        aussteigen(f);
        zuege.remove(f);
        f.achsen.forEach(Entity::remove);
        f.teile.forEach(Entity::remove);
        f.basis.remove();
    }

    /** Hält alle Züge an (beim Abschalten): Wer noch drinsitzt, steht danach am Bahnsteig. */
    public void stop() {
        for (Fahrt f : List.copyOf(zuege)) {
            verlassen(f, true);
            entfernen(f);
        }
        zuege.clear();
        mitfahrer.clear();
    }

    // ---- Ereignisse -------------------------------------------------------------------------------

    /** Schleichen springt zum Halt; wird jemand anders aus dem Zug geholt (Teleport, Tod), fährt er leer weiter. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void absteigen(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Fahrt f = mitfahrer.get(p.getUniqueId());
        if (f == null || !f.basis.equals(e.getDismounted())) return;
        if (e.isCancellable()) {
            e.setCancelled(true);
            f.ueberspringen = true;
        } else {
            f.p = null;
            f.angekommen = null;
            mitfahrer.remove(p.getUniqueId(), f);
            p.getPersistentDataContainer().remove(merker);
        }
    }

    /** Wer mitten in der Fahrt geht, steht beim nächsten Mal schon am Bahnsteig. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void weg(PlayerQuitEvent e) {
        Fahrt f = mitfahrer.get(e.getPlayer().getUniqueId());
        if (f != null) verlassen(f, true);
    }

    @EventHandler
    public void da(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        // ein gespeichertes Fahrzeug setzt Minecraft erst nach dem Beitritt wieder ein
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) wiederherstellen(p);
        }, 2L);
    }

    // ---- Nach einem Absturz -----------------------------------------------------------------------

    /** Merkt sich im Spieler, wo er aussteigt und wo das Gleis liegt: Welt;x;y;z;Blick;Halt x;Halt z;Richtung x;Richtung z;Schiene. */
    private void merken(Player p, Fahrt f) {
        Strecke st = f.strecke;
        Location a = f.ausstieg;
        String text = String.join(";", f.welt.getName(), Double.toString(a.getX()), Double.toString(a.getY()),
                Double.toString(a.getZ()), Float.toString(a.getYaw()), Double.toString(st.haltX()),
                Double.toString(st.haltZ()), Integer.toString(st.richtungX()), Integer.toString(st.richtungZ()),
                Double.toString(st.schiene()));
        p.getPersistentDataContainer().set(merker, PersistentDataType.STRING, text);
    }

    /**
     * Sitzt jemand nach einem Absturz noch in einem alten Zug oder steht auf dem Gleis, auf dem er zuletzt
     * fuhr? Dann weg mit dem Zug und hinüber auf den Bahnsteig.
     */
    void wiederherstellen(Player p) {
        if (mitfahrer.containsKey(p.getUniqueId())) return;
        Entity fahrzeug = p.getVehicle();
        if (fahrzeug != null && fahrzeug.getScoreboardTags().contains(ZUG)) {
            Entity wurzel = fahrzeug;
            while (wurzel.getVehicle() != null) wurzel = wurzel.getVehicle();
            p.leaveVehicle();
            for (Entity e : wurzel.getPassengers()) {
                if (e.getScoreboardTags().contains(ZUG)) e.remove();
            }
            wurzel.remove();
        }
        String text = p.getPersistentDataContainer().get(merker, PersistentDataType.STRING);
        if (text == null) return;
        p.getPersistentDataContainer().remove(merker);
        String[] t = text.split(";");
        try {
            if (t.length < 10) throw new IllegalArgumentException(text);
            World w = Bukkit.getWorld(t[0]);
            if (w == null || !w.equals(p.getWorld())) return;
            Location l = p.getLocation();
            if (!aufDemGleis(l.getX(), l.getY(), l.getZ(), Double.parseDouble(t[5]), Double.parseDouble(t[6]),
                    Integer.parseInt(t[7]), Integer.parseInt(t[8]), Double.parseDouble(t[9]))) return;
            p.teleport(new Location(w, Double.parseDouble(t[1]), Double.parseDouble(t[2]), Double.parseDouble(t[3]),
                    Float.parseFloat(t[4]), 0f));
            p.setFallDistance(0);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning(T.t("Unterbrochene Zugfahrt von {0} ließ sich nicht zurücksetzen: {1}", p.getName(), text));
        }
    }

    /** Steht man (x, y, z) auf oder dicht neben dem Gleis durch (haltX, haltZ) in Richtung (rx, rz)? */
    static boolean aufDemGleis(double x, double y, double z, double haltX, double haltZ, int rx, int rz, double schiene) {
        double quer = Math.abs((x - haltX) * rz - (z - haltZ) * rx);
        return quer <= 3 && y > schiene - 3 && y < schiene + 4;
    }
}
