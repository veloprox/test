package dev.pfotenhain.npc;

import dev.pfotenhain.sprache.T;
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
import org.bukkit.entity.Pose;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.profile.PlayerTextures;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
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
    /** Wer gerade da ist (Zara nur an ihren Tagen) und wer gerade döst (Elio mittags). */
    private Predicate<String> da = id -> true;
    private Predicate<String> doest = id -> false;
    /** Das „z Z z“ über einer dösenden Figur. */
    private final Map<String, UUID> zzz = new HashMap<>();
    /**
     * Zweitbesetzungen: dieselbe Figur noch einmal an einem anderen Ort (Greta auf der Wolkeninsel,
     * Mira in jedem Rathaus). Ohne Wesen (entity null) steht die Kopie erst, wenn ihr Chunk geladen ist.
     */
    private final Map<String, Kopie> kopien = new HashMap<>();
    private long tick;

    private record Kopie(String id, UUID entity, Location ort) {
    }

    public NpcService(Plugin plugin, NpcRegistry registry, Logger log) {
        this.plugin = plugin;
        this.registry = registry;
        this.log = log;
        this.tag = new NamespacedKey(plugin, "npc");
    }

    /** Wer da ist und wer döst; beides wird laufend abgefragt (also bitte schnell). */
    public void anwesenheit(Predicate<String> da, Predicate<String> doest) {
        this.da = da;
        this.doest = doest;
    }

    /** Döst die Figur gerade? (Dann begrüßt sie mit der Variante {@code .schlaf}.) */
    public boolean doest(String id) {
        return doest.test(id);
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
            if (doesen(def, e)) continue;
            anschauen(def, e, def.position() == null ? null : def.position().yaw());
        }
        for (Map.Entry<String, Kopie> k : kopien.entrySet()) {
            Kopie kopie = k.getValue();
            Entity e = kopie.entity() == null ? null : Bukkit.getEntity(kopie.entity());
            Optional<NpcDefinition> def = registry.get(kopie.id());
            if (def.isEmpty()) continue;
            if (e == null || !e.isValid()) {
                // nach dem Entladen des Chunks neu aufstellen, sobald er wieder geladen ist
                Location o = kopie.ort();
                if (tick % 25 == 0 && o.getWorld() != null && o.getWorld().isChunkLoaded(o.getBlockX() >> 4, o.getBlockZ() >> 4)) {
                    k.setValue(new Kopie(kopie.id(), spawnen(def.get(), o).getUniqueId(), o));
                }
                continue;
            }
            anschauen(def.get(), e, kopie.ort().getYaw());
        }
    }

    /** Die Figur schaut zum Gesprächspartner oder zum nächsten Spieler, sonst in ihre Grundrichtung. */
    private void anschauen(NpcDefinition def, Entity e, Float grundBlick) {
        Player target = null;
        UUID talking = talkingTo.get(def.id());
        if (talking != null) {
            target = Bukkit.getPlayer(talking);
            if (target != null && (target.getWorld() != e.getWorld()
                    || target.getLocation().distanceSquared(e.getLocation()) > 12 * 12)) target = null;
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
        } else if (grundBlick != null && tick % 40 == 0) {
            e.setRotation(grundBlick, 0f);
        }
    }

    /**
     * Stellt eine Figur ein zweites Mal auf, z. B. Greta auf einer Wolkeninsel, während sie auch in der
     * Lindengasse steht. Die Kopie spricht wie die Figur selbst (gleiche ID) und verschwindet mit
     * {@link #zweitbesetzungWeg(String)}. Eine vorhandene Kopie mit demselben Schlüssel wird ersetzt.
     */
    public Optional<Entity> zweitbesetzung(String schluessel, String id, Location ort) {
        zweitbesetzungWeg(schluessel);
        Optional<NpcDefinition> def = registry.get(id);
        if (def.isEmpty() || ort.getWorld() == null) return Optional.empty();
        Mannequin m = spawnen(def.get(), ort);
        kopien.put(schluessel, new Kopie(id, m.getUniqueId(), ort.clone()));
        return Optional.of(m);
    }

    /**
     * Merkt eine Kopie vor, ohne sie gleich aufzustellen: {@link #run()} stellt sie auf, sobald ihr
     * Chunk geladen ist (z. B. Mira in den Rathäusern aller Städte). Eine vorhandene Kopie mit
     * demselben Schlüssel wird ersetzt; steht sie schon am selben Ort, bleibt sie, wie sie ist.
     */
    public void vormerken(String schluessel, String id, Location ort) {
        Kopie alt = kopien.get(schluessel);
        if (alt != null && alt.id().equals(id) && alt.ort().equals(ort)) return;
        zweitbesetzungWeg(schluessel);
        if (registry.get(id).isEmpty() || ort.getWorld() == null) return;
        kopien.put(schluessel, new Kopie(id, null, ort.clone()));
    }

    /** Die Kopie der Figur in der Nähe (höchstens {@code radius} Blöcke), falls es eine gibt. */
    public Optional<Entity> kopieNahe(String id, Location ort, double radius) {
        Entity best = null;
        double d = radius * radius;
        for (Kopie k : kopien.values()) {
            if (!k.id().equals(id) || k.entity() == null) continue;
            Entity e = Bukkit.getEntity(k.entity());
            if (e == null || !e.isValid() || !e.getWorld().equals(ort.getWorld())) continue;
            double x = e.getLocation().distanceSquared(ort);
            if (x <= d) {
                d = x;
                best = e;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Ob es die Kopie gibt (fehlt ihr Wesen, stellt {@link #run()} es von selbst neu auf). */
    public boolean zweitbesetzungDa(String schluessel) {
        return kopien.containsKey(schluessel);
    }

    public void zweitbesetzungWeg(String schluessel) {
        Kopie k = kopien.remove(schluessel);
        if (k != null) weg(k.entity());
    }

    /** Lässt eine Figur dösen (geduckt, Kopf gesenkt, „z Z z“) oder weckt sie wieder. */
    private boolean doesen(NpcDefinition def, Entity e) {
        boolean schlaeft = doest.test(def.id());
        if (!schlaeft) {
            if (e.hasFixedPose()) {
                e.setPose(Pose.STANDING, false);
                if (e instanceof Mannequin mq && !def.species().isBlank()) {
                    mq.setDescription(Component.text(def.species(), TextColor.color(0xF3E6CC)));
                }
            }
            weg(zzz.remove(def.id()));
            return false;
        }
        if (!e.hasFixedPose()) {
            e.setPose(Pose.SNEAKING, true);
            if (e instanceof Mannequin mq) mq.setDescription(Component.text(T.t("döst gerade …"), TextColor.color(0xC9A27E)));
        }
        if (def.position() != null && tick % 20 == 0) e.setRotation(def.position().yaw(), 35f);
        UUID u = zzz.get(def.id());
        Entity z = u == null ? null : Bukkit.getEntity(u);
        if (z == null || !z.isValid()) {
            z = e.getWorld().spawn(e.getLocation().add(0, 2.05, 0), TextDisplay.class, td -> {
                td.setPersistent(false);
                td.setBillboard(Display.Billboard.CENTER);
                td.setDefaultBackground(false);
                td.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0));
                td.setShadowed(true);
                td.text(Component.text("z", TextColor.color(0xDDE6F2)));
            });
            zzz.put(def.id(), z.getUniqueId());
        }
        if (tick % 15 == 0 && z instanceof TextDisplay td) {
            String[] bilder = {"z", "z Z", "z Z z", "Z z", " "};
            td.text(Component.text(bilder[(int) ((tick / 15) % bilder.length)], TextColor.color(0xDDE6F2)));
        }
        return true;
    }

    private static void weg(UUID u) {
        if (u == null) return;
        Entity e = Bukkit.getEntity(u);
        if (e != null) e.remove();
    }

    public void ensureSpawned() {
        for (NpcDefinition def : registry.all()) {
            if (def.position() == null) continue;
            if (!da.test(def.id())) {
                // heute nicht da (z. B. Zara an anderen Tagen)
                Entity weg = entity(def.id());
                if (weg != null) weg.remove();
                entities.remove(def.id());
                weg(zzz.remove(def.id()));
                continue;
            }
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
        entities.put(def.id(), spawnen(def, loc).getUniqueId());
    }

    private Mannequin spawnen(NpcDefinition def, Location loc) {
        return loc.getWorld().spawn(loc, Mannequin.class, mq -> {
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
        if (id != null && !e.getUniqueId().equals(entities.get(id))
                && kopien.values().stream().noneMatch(k -> e.getUniqueId().equals(k.entity()))) {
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
        zzz.values().forEach(NpcService::weg);
        zzz.clear();
        kopien.values().forEach(k -> weg(k.entity()));
        kopien.clear();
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
