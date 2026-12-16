package dev.pfotenhain.bewohner;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Die Häuschen der Nachbarn von außen und innen: Durch die Haustür kommt man ins Zimmer darunter,
 * wenn der Nachbar daheim und wach ist. Schläft er oder ist er unterwegs, klopft man vergeblich.
 * Daneben hängt eine Klingel: Wer wach ist, kommt zur Tür; wer schläft, wacht erst beim zweiten
 * Klingeln kurz auf. Die Tür im Zimmer führt wieder hinaus.
 */
public final class Nachbarhaus implements Listener {

    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    /** So lange (Ticks) wartet man, bis man wieder klopfen oder klingeln kann. */
    private static final long PAUSE = 30;

    private final Plugin plugin;
    private final StadtService staedte;
    private final BewohnerService bewohner;
    private final Map<UUID, Long> zuletzt = new HashMap<>();

    public Nachbarhaus(Plugin plugin, StadtService staedte, BewohnerService bewohner) {
        this.plugin = plugin;
        this.staedte = staedte;
        this.bewohner = bewohner;
    }

    /**
     * Was am Nachbarhaus jeder anklicken darf (für den Bauschutz): die Klingel und das Bett im Zimmer
     * (darin wird nicht geschlafen, aber wer darin liegt, murmelt im Traum).
     */
    public boolean oeffentlich(Block b) {
        if (Tag.BUTTONS.isTagged(b.getType())) {
            return staedte.nachbartuer(b).filter(t -> t.art() == StadtService.Nachbartuer.Art.KLINGEL).isPresent();
        }
        return Tag.BEDS.isTagged(b.getType()) && staedte.nachbarzimmerBei(b.getLocation()).isPresent();
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onTuer(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        if (b == null || !staedte.istStadtwelt(b.getWorld())) return;
        if (Tag.BEDS.isTagged(b.getType())) {
            bett(e, b);
            return;
        }
        boolean tuer = Tag.DOORS.isTagged(b.getType());
        if (!tuer && !Tag.BUTTONS.isTagged(b.getType())) return;
        Optional<StadtService.Nachbartuer> ot = staedte.nachbartuer(b);
        if (ot.isEmpty()) return;
        StadtService.Nachbartuer t = ot.get();
        if (tuer == (t.art() == StadtService.Nachbartuer.Art.KLINGEL)) return;
        Optional<Stadt.Nachbar> n = t.stadt().nachbarn().stream().filter(x -> x.grundstueck() == t.grundstueck()).findFirst();
        if (n.isEmpty()) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        switch (t.art()) {
            case ZIMMERTUER -> hinaus(p, t.stadt(), t.grundstueck());
            case HAUSTUER -> {
                if (!n.get().hatZimmer()) {
                    p.sendActionBar(Component.text(T.t("{0} räumt gerade um. Versuch es gleich noch mal.", bewohner.name(n.get().id())), SANFT));
                    return;
                }
                BewohnerService.Daheim d = bewohner.daheim(t.stadt(), n.get().id());
                if (d == BewohnerService.Daheim.WACH || staedte.baumodus(p)) {
                    herein(p, t.stadt(), t.grundstueck(), n.get().id());
                } else if (darf(p)) {
                    klopfen(b, p, n.get().id(), d);
                }
            }
            case KLINGEL -> {
                if (darf(p)) klingeln(b, p, t.stadt(), n.get());
            }
        }
    }

    /** Ein Klick aufs Bett im Zimmer eines Nachbarn: Schlafende murmeln im Traum, sonst ist es nur ein Bett. */
    private void bett(PlayerInteractEvent e, Block b) {
        Optional<StadtService.Nachbartuer> t = staedte.nachbarzimmerBei(b.getLocation());
        if (t.isEmpty()) return;
        e.setCancelled(true);
        Optional<Stadt.Nachbar> n = t.get().stadt().nachbarn().stream()
                .filter(x -> x.grundstueck() == t.get().grundstueck()).findFirst();
        if (n.isEmpty()) return;
        Player p = e.getPlayer();
        if (!bewohner.imBettAnsprechen(p, t.get().stadt(), n.get().id())) {
            p.sendActionBar(Component.text(T.t("Das Bett von {0} ist ordentlich gemacht.", bewohner.name(n.get().id())), SANFT));
        }
    }

    /** Wer nicht gerade erst geklopft oder geklingelt hat. */
    private boolean darf(Player p) {
        long jetzt = Bukkit.getCurrentTick();
        Long vorher = zuletzt.get(p.getUniqueId());
        if (vorher != null && jetzt - vorher < PAUSE) return false;
        zuletzt.put(p.getUniqueId(), jetzt);
        return true;
    }

    /** Hinein ins Zimmer des Nachbarn. */
    private void herein(Player p, Stadt s, int grundstueck, String id) {
        Location tuer = staedte.nachbarTuer(s, grundstueck);
        p.getWorld().playSound(tuer, Sound.BLOCK_WOODEN_DOOR_OPEN, SoundCategory.BLOCKS, 0.7f, 1f);
        p.teleportAsync(staedte.nachbarEingang(s, grundstueck)).thenAccept(da -> {
            if (!da) return;
            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 14, 0, false, false, false));
            p.playSound(p.getLocation(), Sound.BLOCK_WOODEN_DOOR_CLOSE, 0.6f, 1f);
            p.sendActionBar(Component.text(T.t("Zu Besuch bei {0}", bewohner.name(id)), SANFT));
            bewohner.besuchKommt(s, id);
        });
    }

    /** Durch die Tür im Zimmer wieder hinaus, vor das Häuschen. */
    private void hinaus(Player p, Stadt s, int grundstueck) {
        Location l = staedte.nachbarTuer(s, grundstueck);
        l.setYaw(0f);
        p.teleportAsync(l).thenAccept(da -> {
            if (!da) return;
            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 14, 0, false, false, false));
            p.playSound(p.getLocation(), Sound.BLOCK_WOODEN_DOOR_CLOSE, 0.6f, 1f);
        });
    }

    /** Anklopfen, wenn niemand aufmacht. */
    private void klopfen(Block b, Player p, String id, BewohnerService.Daheim d) {
        Location l = b.getLocation().add(0.5, 0.5, 0.5);
        p.getWorld().playSound(l, Sound.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 0.9f, 0.8f);
        Bukkit.getScheduler().runTaskLater(plugin, () -> p.getWorld().playSound(l, Sound.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 0.9f, 0.9f), 4L);
        p.sendActionBar(Component.text(d == BewohnerService.Daheim.SCHLAEFT
                ? T.t("Psst … {0} schläft schon.", bewohner.name(id))
                : T.t("Niemand macht auf. {0} ist wohl unterwegs.", bewohner.name(id)), SANFT));
    }

    /**
     * Ding-dong (draußen und drinnen zu hören): Wer daheim und wach ist, macht auf. Wer schläft, hört
     * es erst, wenn gleich noch mal geklingelt wird.
     */
    private void klingeln(Block b, Player p, Stadt s, Stadt.Nachbar n) {
        Location l = b.getLocation().add(0.5, 0.5, 0.5);
        dingDong(l);
        if (n.hatZimmer()) dingDong(staedte.nachbarEingang(s, n.grundstueck()).add(0, 1, 0));
        p.getWorld().spawnParticle(Particle.NOTE, l.clone().add(0, 0.6, 0), 1, 0.1, 0.1, 0.1, 0.4);
        BewohnerService.Klingeln k = n.hatZimmer() ? bewohner.klingeln(p, s, n.id()) : BewohnerService.Klingeln.UNTERWEGS;
        String name = bewohner.name(n.id());
        String text = switch (k) {
            case AUF -> T.t("„Komm rein!“ ruft {0}.", name);
            case STILL -> T.t("Drinnen bleibt es still. {0} schläft schon.", name);
            case WACHT_AUF -> T.t("Drinnen geht ein Licht an …");
            case SCHLAEFT_WIEDER -> T.t("Drinnen ist es wieder still. Lass {0} lieber schlafen.", name);
            case UNTERWEGS -> T.t("Niemand macht auf. {0} ist wohl unterwegs.", name);
        };
        p.sendActionBar(Component.text(text, SANFT));
        if (k != BewohnerService.Klingeln.AUF) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && p.getWorld().equals(l.getWorld()) && p.getLocation().distanceSquared(l) < 6 * 6) {
                herein(p, s, n.grundstueck(), n.id());
            }
        }, 20L);
    }

    /** Zwei Töne, wie bei einer Türglocke. */
    private void dingDong(Location l) {
        World w = l.getWorld();
        if (w == null) return;
        w.playSound(l, Sound.BLOCK_NOTE_BLOCK_BELL, SoundCategory.BLOCKS, 0.8f, 1.26f);
        Bukkit.getScheduler().runTaskLater(plugin, () -> w.playSound(l, Sound.BLOCK_NOTE_BLOCK_BELL, SoundCategory.BLOCKS, 0.8f, 1f), 6L);
    }

    /** Wer im Zimmer eines Nachbarn aufwacht, der dort nicht mehr wohnt, steht vor dem Häuschen. */
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Optional<StadtService.Nachbartuer> t = staedte.nachbarzimmerBei(p.getLocation());
        if (t.isEmpty()) return;
        boolean bewohnt = t.get().stadt().nachbarn().stream()
                .anyMatch(n -> n.grundstueck() == t.get().grundstueck() && n.hatZimmer());
        if (bewohnt) return;
        Location l = staedte.nachbarTuer(t.get().stadt(), t.get().grundstueck());
        l.setYaw(0f);
        p.teleportAsync(l);
    }
}
