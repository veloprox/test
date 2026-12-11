package dev.pfotenhain.dialog;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.bewohner.BewohnerService;
import dev.pfotenhain.npc.NpcDefinition;
import dev.pfotenhain.npc.NpcService;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import org.bukkit.Input;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Eingaben während eines Gesprächs und Klicks auf NPCs. */
public final class DialogListener implements Listener {

    private final Supplier<DialogEngine> engineRef;
    private final Supplier<NpcService> npcsRef;
    private final Supplier<BewohnerService> bewohnerRef;
    private final Map<UUID, Input> lastInput = new HashMap<>();

    /** Lieferanten statt fester Objekte: nach /pfote neuladen gibt es neue Instanzen. */
    public DialogListener(Supplier<DialogEngine> engine, Supplier<NpcService> npcs, Supplier<BewohnerService> bewohner) {
        this.engineRef = engine;
        this.npcsRef = npcs;
        this.bewohnerRef = bewohner;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractNpc(PlayerInteractEntityEvent e) {
        DialogEngine engine = engineRef.get();
        NpcService npcs = npcsRef.get();
        if (e.getHand() != EquipmentSlot.HAND) return;
        Optional<NpcDefinition> npc = npcs.npcOf(e.getRightClicked());
        if (npc.isEmpty()) {
            BewohnerService bewohner = bewohnerRef.get();
            if (bewohner == null || !bewohner.istBewohner(e.getRightClicked())) return;
            e.setCancelled(true);
            if (engine.inDialog(e.getPlayer())) engine.advance(e.getPlayer());
            else bewohner.ansprechen(e.getPlayer(), e.getRightClicked());
            return;
        }
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (engine.inDialog(p)) {
            engine.advance(p);
            return;
        }
        engine.greeting(p, npc.get()).ifPresentOrElse(
                id -> engine.start(p, id, npc.get(), e.getRightClicked()),
                () -> p.sendActionBar(net.kyori.adventure.text.Component.text(T.t("{0} summt fröhlich vor sich hin.", npc.get().name()))));
    }

    @EventHandler
    public void onInput(PlayerInputEvent e) {
        DialogEngine engine = engineRef.get();
        NpcService npcs = npcsRef.get();
        Player p = e.getPlayer();
        Input now = e.getInput();
        Input before = lastInput.put(p.getUniqueId(), now);
        if (!engine.inDialog(p)) return;
        if (now.isJump() && (before == null || !before.isJump())) engine.advance(p);
        if (now.isSneak() && (before == null || !before.isSneak())) engine.advance(p);
        if (now.isForward() && (before == null || !before.isForward())) engine.moveSelection(p, -1);
        if (now.isBackward() && (before == null || !before.isBackward())) engine.moveSelection(p, 1);
    }

    @EventHandler
    public void onSwing(PlayerArmSwingEvent e) {
        DialogEngine engine = engineRef.get();
        NpcService npcs = npcsRef.get();
        if (e.getHand() == EquipmentSlot.HAND && engine.inDialog(e.getPlayer())) {
            engine.advance(e.getPlayer());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onScroll(PlayerItemHeldEvent e) {
        DialogEngine engine = engineRef.get();
        NpcService npcs = npcsRef.get();
        Player p = e.getPlayer();
        if (!engine.inDialog(p)) return;
        e.setCancelled(true);
        if (!engine.choicesVisible(p)) return;
        int delta = e.getNewSlot() - e.getPreviousSlot();
        if (delta > 4) delta -= 9;
        if (delta < -4) delta += 9;
        if (Math.abs(delta) == 1) {
            engine.moveSelection(p, delta);
        } else {
            engine.selectIndex(p, e.getNewSlot());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        DialogEngine engine = engineRef.get();
        NpcService npcs = npcsRef.get();
        if (engine.inDialog(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        DialogEngine engine = engineRef.get();
        NpcService npcs = npcsRef.get();
        if (engine.inDialog(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onNpcDamage(EntityDamageEvent e) {
        DialogEngine engine = engineRef.get();
        NpcService npcs = npcsRef.get();
        BewohnerService bewohner = bewohnerRef.get();
        if (npcs.npcOf(e.getEntity()).isPresent() || (bewohner != null && bewohner.istBewohner(e.getEntity()))) e.setCancelled(true);
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        DialogEngine engine = engineRef.get();
        NpcService npcs = npcsRef.get();
        for (Entity entity : e.getEntities()) {
            npcs.cleanupStale(entity);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        DialogEngine engine = engineRef.get();
        NpcService npcs = npcsRef.get();
        engine.end(e.getPlayer(), true);
        lastInput.remove(e.getPlayer().getUniqueId());
    }
}
