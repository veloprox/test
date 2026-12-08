package dev.pfotenhain.stadt;

import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;

import java.util.function.Predicate;

/** In den Pfotenhain-Welten gibt es keinen Hunger und keinen Schaden. Gemütlich eben. */
public final class Gemuetlich implements Listener {

    private final Predicate<World> gemuetlich;
    private final boolean keinHunger;
    private final boolean keinSchaden;

    public Gemuetlich(Predicate<World> gemuetlich, boolean keinHunger, boolean keinSchaden) {
        this.gemuetlich = gemuetlich;
        this.keinHunger = keinHunger;
        this.keinSchaden = keinSchaden;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent e) {
        if (keinHunger && e.getEntity() instanceof Player p && gemuetlich.test(p.getWorld()) && e.getFoodLevel() < p.getFoodLevel()) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!keinSchaden || !(e.getEntity() instanceof Player p) || !gemuetlich.test(p.getWorld())) return;
        EntityDamageEvent.DamageCause c = e.getCause();
        if (c != EntityDamageEvent.DamageCause.VOID && c != EntityDamageEvent.DamageCause.KILL) e.setCancelled(true);
    }
}
