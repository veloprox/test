package dev.pfotenhain.npc;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.profile.PlayerTextures;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Lässt die NPCs als Mannequins in der Welt erscheinen. Die Skins kommen direkt aus dem
 * Ressourcenpaket (SkinPatch), es wird kein Mojang-Skinserver gebraucht.
 * NPCs werden nicht gespeichert (nicht persistent) und bei geladenem Chunk automatisch neu erzeugt.
 */
public final class NpcService implements Runnable {

    private final Plugin plugin;
    private final NpcRegistry registry;
    private final Logger log;
    private final NamespacedKey tag;
    private final Map<String, UUID> entities = new HashMap<>();
    /** Spieler, mit dem ein NPC gerade spricht (NPC schaut ihn an). */
    private final Map<String, UUID> talkingTo = new HashMap<>();
    private long tick;

    public NpcService(Plugin plugin, NpcRegistry registry, Logger log) {
        this.plugin = plugin;
        this.registry = registry;
        this.log = log;
        this.tag = new NamespacedKey(plugin, "npc");
    }

    @Override
    public void run() {
        tick++;
        if (tick % 25 == 0) {
            ensureSpawned();
        }
        for (NpcDefinition def : registry.all()) {
            Entity e = entity(def.id());
            if (e == null) continue;
            Player target = null;
            UUID talking = talkingTo.get(def.id());
            if (talking != null) {
                target = Bukkit.getPlayer(talking);
            }
            if (target == null) {
                double best = 8 * 8;
                for (Player p : e.getWorld().getPlayers()) {
                    double d = p.getLocation().distanceSquared(e.getLocation());
                    if (d < best) {
                        best = d;
                        target = p;
                    }
                }
            }
            if (target != null) {
                Vector dir = target.getEyeLocation().toVector().subtract(e.getLocation().add(0, 1.62, 0).toVector());
                float yaw = (float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ()));
                float pitch = (float) Math.toDegrees(-Math.atan2(dir.getY(), Math.hypot(dir.getX(), dir.getZ())));
                e.setRotation(yaw, Math.max(-30f, Math.min(30f, pitch)));
            } else if (def.position() != null && tick % 40 == 0) {
                e.setRotation(def.position().yaw(), 0f);
            }
        }
    }

    public void ensureSpawned() {
        for (NpcDefinition def : registry.all()) {
            if (def.position() == null) continue;
            Entity e = entity(def.id());
            if (e != null && e.isValid()) continue;
            World w = Bukkit.getWorld(def.position().world());
            if (w == null) continue;
            NpcDefinition.NpcPosition p = def.position();
            if (!w.isChunkLoaded((int) Math.floor(p.x()) >> 4, (int) Math.floor(p.z()) >> 4)) continue;
            spawn(def, new Location(w, p.x(), p.y(), p.z(), p.yaw(), 0f));
        }
    }

    private void spawn(NpcDefinition def, Location loc) {
        Mannequin m = loc.getWorld().spawn(loc, Mannequin.class, mq -> {
            mq.setPersistent(false);
            mq.setInvulnerable(true);
            mq.setImmovable(true);
            mq.setSilent(true);
            mq.customName(Component.text(def.name(), TextColor.fromHexString(def.color())));
            mq.setCustomNameVisible(true);
            if (!def.species().isBlank()) {
                mq.setDescription(Component.text(def.species(), TextColor.color(0xF3E6CC)));
            }
            if (!def.skin().isBlank()) {
                PlayerTextures.SkinModel model = def.slim() ? PlayerTextures.SkinModel.SLIM : PlayerTextures.SkinModel.CLASSIC;
                mq.setProfile(ResolvableProfile.resolvableProfile()
                        .skinPatch(b -> b.body(Key.key(def.skin())).model(model))
                        .build());
            }
            mq.getPersistentDataContainer().set(tag, PersistentDataType.STRING, def.id());
        });
        entities.put(def.id(), m.getUniqueId());
    }

    public void respawn(String id) {
        Entity e = entity(id);
        if (e != null) e.remove();
        entities.remove(id);
        ensureSpawned();
    }

    public Entity entity(String id) {
        UUID u = entities.get(id);
        if (u == null) return null;
        Entity e = Bukkit.getEntity(u);
        return e != null && e.isValid() ? e : null;
    }

    public Optional<NpcDefinition> npcOf(Entity e) {
        String id = e.getPersistentDataContainer().get(tag, PersistentDataType.STRING);
        return id == null ? Optional.empty() : registry.get(id);
    }

    /** Entfernt NPC-Mannequins, die nicht mehr zur aktuellen Sitzung gehören (z. B. nach Absturz). */
    public void cleanupStale(Entity e) {
        String id = e.getPersistentDataContainer().get(tag, PersistentDataType.STRING);
        if (id != null && !e.getUniqueId().equals(entities.get(id))) {
            e.remove();
        }
    }

    public void talking(String npcId, Player p) {
        if (p == null) talkingTo.remove(npcId);
        else talkingTo.put(npcId, p.getUniqueId());
    }

    public void removeAll() {
        for (UUID u : entities.values()) {
            Entity e = Bukkit.getEntity(u);
            if (e != null) e.remove();
        }
        entities.clear();
        talkingTo.clear();
    }

    public NpcRegistry registry() {
        return registry;
    }

    public Logger log() {
        return log;
    }

    public Plugin plugin() {
        return plugin;
    }
}
