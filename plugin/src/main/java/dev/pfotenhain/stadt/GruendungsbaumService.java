package dev.pfotenhain.stadt;

import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.sprache.T;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Pflege des Gründungsbaums: Gründer:in und Freunde gießen ihn einmal am Tag mit der Gießkanne, nach
 * genug Tagen wächst er eine Stufe (siehe {@link Gruendungsbaum}). Ist die Kanne weg, steht am Baum eine
 * neue. Niemand kann ihn abbauen, mit Knochenmehl beschleunigen oder als Setzling von selbst zu einer
 * gewöhnlichen Eiche wachsen lassen.
 */
public final class GruendungsbaumService implements Listener {

    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    static final String GIESSKANNE = "giesskanne";

    private final StadtService staedte;
    private final ItemFactory items;
    private final Supplier<LocalDate> spieltag;
    private final BiConsumer<Player, String> klang;

    public GruendungsbaumService(StadtService staedte, ItemFactory items, Supplier<LocalDate> spieltag,
                                 BiConsumer<Player, String> klang) {
        this.staedte = staedte;
        this.items = items;
        this.spieltag = spieltag;
        this.klang = klang;
    }

    /** Nach der Gründung: eine Gießkanne, falls noch keine im Inventar ist. */
    public void nachGruendung(Player p, Stadt s) {
        if (s.hatGruendungsbaum() && !hatKanne(p)) kanneGeben(p);
    }

    private boolean hatKanne(Player p) {
        for (ItemStack st : p.getInventory().getContents()) {
            if (items.is(st, GIESSKANNE)) return true;
        }
        return false;
    }

    private void kanneGeben(Player p) {
        p.getInventory().addItem(items.create(GIESSKANNE, 1)).values()
                .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
    }

    /** Bei der Ankunft: Wurde der Setzling (etwa nach einem Absturz beim Bauen) noch nicht gepflanzt, jetzt. */
    public void nachAnkunft(Player p, Stadt s) {
        if (s.hatGruendungsbaum() && s.baumStufe() < 0 && s.besitzer().equals(p.getUniqueId())) {
            staedte.baumPflanzen(s);
            staedte.speichern();
        }
    }

    /** Der Gründungsbaum in seiner jetzigen Größe (für den {@link Wiederaufbau}). */
    public List<Wiederaufbau.Bau> bauten(Stadt s) {
        int stufe = s.baumStufe();
        int[] f = stufe < 0 ? null : staedte.baumFuss(s);
        if (f == null) return List.of();
        long seed = staedte.layout(s).seed();
        List<Wiederaufbau.Stelle> baum = new ArrayList<>();
        Gruendungsbaum.bloecke(stufe, seed).forEach((p, block) ->
                baum.add(new Wiederaufbau.Stelle(f[0] + p.x(), f[1] + p.y(), f[2] + p.z(), Wiederaufbau.material(block))));
        return Wiederaufbau.baum(T.t("Gründungsbaum"), baum,
                fehlt -> Gruendungsbaum.setzen(staedte.welt(), f[0], f[1], f[2], -1, stufe, seed));
    }

    /** Die Stadt, zu deren Gründungsbaum dieser Block gehört (Stamm, Laub oder der Boden unter dem Stamm). */
    public Optional<Stadt> baumVon(Block b) {
        Optional<Stadt> s = staedte.stadtBei(b.getLocation());
        if (s.isEmpty() || s.get().baumStufe() < 0) return Optional.empty();
        int[] f = staedte.baumFuss(s.get());
        if (f == null) return Optional.empty();
        int dx = b.getX() - f[0];
        int dy = b.getY() - f[1];
        int dz = b.getZ() - f[2];
        if (dx == 0 && dz == 0 && dy == -1) return s;
        if (Math.abs(dx) > Gruendungsbaum.RADIUS || Math.abs(dz) > Gruendungsbaum.RADIUS || dy < 0 || dy > Gruendungsbaum.HOEHE) {
            return Optional.empty();
        }
        long seed = staedte.layout(s.get()).seed();
        return Gruendungsbaum.bloecke(s.get().baumStufe(), seed).containsKey(new Gruendungsbaum.Pos(dx, dy, dz)) ? s : Optional.empty();
    }

    /** Für den Stadtschutz: Teil eines Gründungsbaums? */
    public boolean istBaum(Block b) {
        return staedte.istStadtwelt(b.getWorld()) && baumVon(b).isPresent();
    }

    // ---- Gießen ---------------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void giessen(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || e.getClickedBlock() == null) return;
        boolean leer = e.getItem() == null || e.getItem().getType().isAir();
        if (!leer && !items.is(e.getItem(), GIESSKANNE) || !staedte.istStadtwelt(e.getClickedBlock().getWorld())) return;
        Optional<Stadt> st = naheAmBaum(e.getClickedBlock());
        if (st.isEmpty()) return;
        Player p = e.getPlayer();
        Stadt s = st.get();
        if (leer) {
            if (s.darfBauen(p.getUniqueId())) ohneKanne(p);
            return;
        }
        e.setCancelled(true);
        if (!s.darfBauen(p.getUniqueId())) {
            p.sendActionBar(Component.text(T.t("Gießen dürfen hier {0} und Freunde.", s.besitzerName()), SANFT));
            return;
        }
        if (!s.baumGiessen(spieltag.get())) {
            p.sendActionBar(Component.text(T.t("Heute hat der Gründungsbaum schon Wasser bekommen. Morgen wieder!"), SANFT));
            return;
        }
        int[] f = staedte.baumFuss(s);
        World w = e.getClickedBlock().getWorld();
        Location mitte = new Location(w, f[0] + 0.5, f[1] + 0.6, f[2] + 0.5);
        w.spawnParticle(Particle.SPLASH, mitte, 40, 0.6, 0.3, 0.6, 0.1);
        w.playSound(mitte, Sound.ENTITY_GENERIC_SPLASH, 0.4f, 1.4f);
        int neu = Gruendungsbaum.stufe(s.baumPflege());
        if (neu > s.baumStufe()) {
            Gruendungsbaum.setzen(w, f[0], f[1], f[2], s.baumStufe(), neu, staedte.layout(s).seed());
            s.baumStufe(neu);
            w.spawnParticle(Particle.HAPPY_VILLAGER, mitte.clone().add(0, 2 + neu, 0), 30 + 15 * neu, 1 + neu / 2.0, 1 + neu / 2.0,
                    1 + neu / 2.0, 0);
            w.playSound(mitte, Sound.BLOCK_AZALEA_LEAVES_PLACE, 1f, 0.9f);
            klang.accept(p, "ui.bestaetigen");
            p.sendMessage(Component.text(T.t("✿ Der Gründungsbaum von {0} ist gewachsen: jetzt {1}!", s.name(),
                    Gruendungsbaum.name(neu)), AKZENT));
        }
        int fehlt = Gruendungsbaum.fehlt(s.baumPflege());
        String text = fehlt == 0 ? T.t("Gegossen! Die Linde ist ausgewachsen und freut sich trotzdem über jeden Schluck.")
                : fehlt == 1 ? T.t("Gegossen! Noch einen Tag gießen, dann wächst er weiter.")
                : T.t("Gegossen! Noch {0} Tage gießen, dann wächst er weiter.", fehlt);
        p.sendActionBar(Component.text(text, SANFT));
        staedte.speichern();
    }

    /** Mit leerer Hand am Baum: Wer seine Gießkanne verloren hat, findet hier eine neue. */
    private void ohneKanne(Player p) {
        if (hatKanne(p)) {
            p.sendActionBar(Component.text(T.t("Nimm die Gießkanne in die Hand, dann kannst du gießen."), SANFT));
            return;
        }
        kanneGeben(p);
        p.sendActionBar(Component.text(T.t("Neben dem Baum steht noch eine Gießkanne. Die gehört jetzt dir!"), SANFT));
        klang.accept(p, "ui.bestaetigen");
    }

    /** Ein Klick auf den Baum selbst oder den Boden direkt daneben (der Setzling ist klein). */
    private Optional<Stadt> naheAmBaum(Block b) {
        Optional<Stadt> s = baumVon(b);
        if (s.isPresent()) return s;
        Optional<Stadt> hier = staedte.stadtBei(b.getLocation());
        if (hier.isEmpty() || hier.get().baumStufe() < 0) return Optional.empty();
        int[] f = staedte.baumFuss(hier.get());
        if (f == null) return Optional.empty();
        boolean nah = Math.abs(b.getX() - f[0]) <= 1 && Math.abs(b.getZ() - f[2]) <= 1 && b.getY() >= f[1] - 1 && b.getY() <= f[1];
        return nah ? hier : Optional.empty();
    }

    // ---- kein Knochenmehl, kein Wachsen zur gewöhnlichen Eiche --------------------------------------

    @EventHandler(ignoreCancelled = true)
    public void wachsen(StructureGrowEvent e) {
        if (staedte.istStadtwelt(e.getWorld()) && baumVon(e.getLocation().getBlock()).isPresent()) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void duengen(BlockFertilizeEvent e) {
        if (!staedte.istStadtwelt(e.getBlock().getWorld()) || baumVon(e.getBlock()).isEmpty()) return;
        e.setCancelled(true);
        if (e.getPlayer() != null) {
            e.getPlayer().sendActionBar(Component.text(T.t("Der Gründungsbaum wächst nur mit Wasser und Geduld."), SANFT));
        }
    }
}
