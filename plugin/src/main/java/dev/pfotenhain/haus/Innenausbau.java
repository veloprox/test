package dev.pfotenhain.haus;

import dev.pfotenhain.stadt.Wiederaufbau;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Bed;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Baut die Innenräume eines Hauses in die Welt oder erweitert sie auf eine höhere Stufe. Was drinnen
 * steht, bleibt stehen; nur was einer neuen Wand, Leiter oder Luke im Weg ist, wandert (samt
 * Kisteninhalt) in die Lagerfässer neben der Tür. Nur im Hauptthread und mit geladenen Chunks.
 */
public final class Innenausbau {

    private static final Map<String, BlockData> CACHE = new HashMap<>();

    private Innenausbau() {
    }

    /**
     * @param ax, az  Anker (Mitte des Hauptzimmers) in Weltkoordinaten; die Höhe ist {@link Raumplan#Y}
     * @param von     bisherige Stufe der Innenräume oder null, wenn es noch keine gibt
     * @param fund    Gegenstände, die zusätzlich ins Lager sollen (z. B. vom Umbau draußen)
     * @return was nicht mehr ins Lager gepasst hat und vor der Tür auf dem Boden liegt (Anzahl Stapel)
     */
    public static int bauen(World w, int ax, int az, Hausstufe von, Hausstufe nach, Ausstattung a, String wandHolz,
                            List<ItemStack> fund) {
        Raumplan neu = Raumplan.fuer(nach);
        Raumplan alt = von == null ? null : Raumplan.fuer(von);
        int ay = Raumplan.Y;
        List<ItemStack> insLager = new ArrayList<>(fund);

        // Lagerfässer ziehen um, wenn das Hauptzimmer wächst
        boolean lagerBleibt = alt != null && alt.lager().equals(neu.lager());
        if (alt != null && !lagerBleibt) {
            for (Raumplan.Pos p : alt.lager()) leeren(block(w, ax, ay, az, p), insLager);
        }
        // Eingerichtetes, das einer neuen Wand, Leiter oder Luke im Weg ist
        if (alt != null) {
            for (Raumplan.Stein s : neu.huelle().values()) {
                Raumplan.Pos p = s.pos();
                if (alt.stein(p.x(), p.y(), p.z()).isPresent() || !alt.frei(p.x(), p.y(), p.z())) continue;
                Block b = block(w, ax, ay, az, p);
                if (b.getType().isAir() || b.getType() == Material.LIGHT) continue;
                wegraeumen(b, insLager);
            }
        }
        // Die neue Hülle
        for (Raumplan.Stein s : neu.huelle().values()) {
            Block b = block(w, ax, ay, az, s.pos());
            if (s.teil() == Raumplan.Teil.LAGER && b.getType() == Material.BARREL) continue;
            b.setBlockData(daten(stein(s, a, wandHolz)), false);
        }
        // Alte Hülle, die jetzt Zimmer ist, wird Luft; was gar nicht mehr gebraucht wird, wieder Stein
        if (alt != null) {
            for (Raumplan.Stein s : alt.huelle().values()) {
                Raumplan.Pos p = s.pos();
                if (neu.stein(p.x(), p.y(), p.z()).isPresent()) continue;
                Block b = block(w, ax, ay, az, p);
                if (b.getState(false) instanceof Container c) c.getInventory().clear();
                b.setBlockData(daten(neu.frei(p.x(), p.y(), p.z()) ? "minecraft:air" : "minecraft:stone"), false);
            }
        }
        // Neue Zimmer aus dem Stein holen (was schon Zimmer war, bleibt, wie es ist)
        for (Raumplan.Box box : neu.raeume().values()) {
            for (int y = box.y1(); y <= box.y2(); y++) {
                for (int z = box.z1(); z <= box.z2(); z++) {
                    for (int x = box.x1(); x <= box.x2(); x++) aushoehlen(w, ax, ay, az, alt, neu, new Raumplan.Pos(x, y, z));
                }
            }
        }
        for (Raumplan.Pos p : neu.durchgaenge()) aushoehlen(w, ax, ay, az, alt, neu, p);
        // Licht unter der Decke (unsichtbar, nur wo Platz ist)
        for (Raumplan.Pos p : neu.lichter()) {
            Block b = block(w, ax, ay, az, p);
            if (b.getType().isAir()) b.setBlockData(daten(Raumplan.LICHT), false);
        }
        // Ab ins Lager, Rest vor die Tür
        int liegtVorDerTuer = 0;
        for (ItemStack rest : einlagern(w, ax, az, nach, insLager)) {
            Raumplan.Pos e = neu.eingang();
            Location l = new Location(w, ax + e.x() + 0.5, ay + e.y() + 0.2, az + e.z() - 1.5);
            w.dropItem(l, rest, item -> {
                item.setUnlimitedLifetime(true);
                item.setVelocity(new Vector());
            });
            liegtVorDerTuer++;
        }
        return liegtVorDerTuer;
    }

    /** Der Block an einer Stelle der Hülle: fest oder aus der Ausstattung (Tapete, Boden, Decke). */
    private static String stein(Raumplan.Stein s, Ausstattung a, String wandHolz) {
        return s.block().isEmpty() ? a.block(s.raum(), s.teil(), wandHolz) : s.block();
    }

    /** Die Hülle der Innenräume in der Welt (für den {@link Wiederaufbau}). */
    public static List<Wiederaufbau.Stelle> huelle(int ax, int az, Hausstufe stufe, Ausstattung a, String wandHolz) {
        List<Wiederaufbau.Stelle> out = new ArrayList<>();
        for (Raumplan.Stein s : Raumplan.fuer(stufe).huelle().values()) {
            Material m = Wiederaufbau.material(stein(s, a, wandHolz));
            if (Wiederaufbau.zaehlt(m)) {
                out.add(new Wiederaufbau.Stelle(ax + s.pos().x(), Raumplan.Y + s.pos().y(), az + s.pos().z(), m));
            }
        }
        return out;
    }

    /**
     * Baut die Innenräume neu, aber nur in diesen Chunks (Schlüssel von {@link org.bukkit.Chunk}), in denen
     * nichts mehr von ihnen da ist. Überall sonst bleibt alles stehen.
     */
    public static void flicken(World w, int ax, int az, Hausstufe stufe, Ausstattung a, String wandHolz, Set<Long> chunks) {
        Raumplan plan = Raumplan.fuer(stufe);
        Map<Raumplan.Pos, String> neu = new HashMap<>();
        for (Raumplan.Box box : plan.raeume().values()) {
            for (int y = box.y1(); y <= box.y2(); y++) {
                for (int z = box.z1(); z <= box.z2(); z++) {
                    for (int x = box.x1(); x <= box.x2(); x++) neu.put(new Raumplan.Pos(x, y, z), "minecraft:air");
                }
            }
        }
        for (Raumplan.Pos p : plan.durchgaenge()) neu.put(p, "minecraft:air");
        for (Raumplan.Pos p : plan.lichter()) neu.put(p, Raumplan.LICHT);
        for (Raumplan.Stein s : plan.huelle().values()) neu.put(s.pos(), stein(s, a, wandHolz));
        neu.forEach((p, id) -> {
            if (!chunks.contains(org.bukkit.Chunk.getChunkKey((ax + p.x()) >> 4, (az + p.z()) >> 4))) return;
            block(w, ax, Raumplan.Y, az, p).setBlockData(daten(id), false);
        });
    }

    /** Legt Gegenstände in die Lagerfässer. @return was nicht mehr hineinpasst */
    public static List<ItemStack> einlagern(World w, int ax, int az, Hausstufe stufe, List<ItemStack> sachen) {
        List<ItemStack> rest = new ArrayList<>();
        List<Inventory> faesser = lager(w, ax, az, stufe);
        for (ItemStack st : sachen) {
            if (st == null || st.isEmpty()) continue;
            ItemStack uebrig = st;
            for (Inventory inv : faesser) {
                Map<Integer, ItemStack> passt = inv.addItem(uebrig);
                if (passt.isEmpty()) {
                    uebrig = null;
                    break;
                }
                uebrig = passt.values().iterator().next();
            }
            if (uebrig != null) rest.add(uebrig);
        }
        return rest;
    }

    /** Die Inventare der Lagerfässer (leer, wenn die Chunks nicht geladen sind). */
    public static List<Inventory> lager(World w, int ax, int az, Hausstufe stufe) {
        List<Inventory> out = new ArrayList<>();
        for (Raumplan.Pos p : Raumplan.fuer(stufe).lager()) {
            int x = ax + p.x();
            int z = az + p.z();
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            if (w.getBlockAt(x, Raumplan.Y + p.y(), z).getState(false) instanceof Container c) out.add(c.getInventory());
        }
        return out;
    }

    /** Tapeziert oder belegt einen Teil eines Zimmers neu. @return Anzahl geänderter Blöcke */
    public static int gestalten(World w, int ax, int az, Hausstufe stufe, Raumplan.Raum r, Raumplan.Teil teil, String block) {
        BlockData d = daten(block);
        int n = 0;
        for (Raumplan.Pos p : Raumplan.fuer(stufe).teile(r, teil)) {
            Block b = block(w, ax, Raumplan.Y, az, p);
            if (b.getBlockData().matches(d)) continue;
            b.setBlockData(d, false);
            n++;
        }
        return n;
    }

    private static void aushoehlen(World w, int ax, int ay, int az, Raumplan alt, Raumplan neu, Raumplan.Pos p) {
        if (neu.stein(p.x(), p.y(), p.z()).isPresent()) return;
        if (alt != null && (alt.frei(p.x(), p.y(), p.z()) || alt.stein(p.x(), p.y(), p.z()).isPresent())) return;
        block(w, ax, ay, az, p).setBlockData(daten("minecraft:air"), false);
    }

    private static Block block(World w, int ax, int ay, int az, Raumplan.Pos p) {
        return w.getBlockAt(ax + p.x(), ay + p.y(), az + p.z());
    }

    /** Nimmt einen Block (samt Inhalt) weg und legt, was er fallen ließe, in die Liste. */
    public static void wegraeumen(Block b, List<ItemStack> ziel) {
        leeren(b, ziel);
        ziel.addAll(b.getDrops());
        // Betten, Türen und hohe Blumen lassen nur eine ihrer Hälften fallen: beide fragen, eine liefert
        andereHaelfte(b).ifPresent(o -> {
            ziel.addAll(o.getDrops());
            o.setBlockData(daten("minecraft:air"), false);
        });
        b.setBlockData(daten("minecraft:air"), false);
    }

    private static void leeren(Block b, List<ItemStack> ziel) {
        if (!(b.getState(false) instanceof Container c)) return;
        for (ItemStack st : c.getInventory().getContents()) {
            if (st != null && !st.isEmpty()) ziel.add(st.clone());
        }
        c.getInventory().clear();
    }

    /** Die zweite Hälfte von Türen, hohen Blumen und Betten, damit keine halben Blöcke übrig bleiben. */
    private static Optional<Block> andereHaelfte(Block b) {
        BlockData d = b.getBlockData();
        if (d instanceof Bed bett) {
            BlockFace f = bett.getPart() == Bed.Part.FOOT ? bett.getFacing() : bett.getFacing().getOppositeFace();
            Block o = b.getRelative(f);
            return o.getType() == b.getType() ? Optional.of(o) : Optional.empty();
        }
        if (d instanceof Bisected halb) {
            Block o = b.getRelative(halb.getHalf() == Bisected.Half.BOTTOM ? BlockFace.UP : BlockFace.DOWN);
            return o.getType() == b.getType() ? Optional.of(o) : Optional.empty();
        }
        return Optional.empty();
    }

    static BlockData daten(String id) {
        return CACHE.computeIfAbsent(id, Bukkit::createBlockData);
    }

    /** Alle festen Blöcke der Innenräume und die Standard-Ausstattung (zum Prüfen beim Start). */
    public static List<String> alleBloecke(List<String> wandHoelzer) {
        List<String> alle = new ArrayList<>();
        for (Hausstufe s : Hausstufe.values()) {
            for (Raumplan.Stein st : Raumplan.fuer(s).huelle().values()) {
                if (!st.block().isEmpty() && !alle.contains(st.block())) alle.add(st.block());
            }
        }
        alle.add(Raumplan.LICHT);
        for (Raumplan.Raum r : Raumplan.Raum.values()) {
            for (Raumplan.Teil t : List.of(Raumplan.Teil.WAND, Raumplan.Teil.BODEN, Raumplan.Teil.DECKE)) {
                for (String holz : wandHoelzer) {
                    String id = Ausstattung.standard(r, t).replace("{wand}", holz);
                    if (!alle.contains(id)) alle.add(id);
                }
            }
        }
        return alle;
    }

    /** Prüft alle Blöcke einmal (nur im Hauptthread). @return die Block-Texte, die Minecraft nicht kennt */
    public static List<String> vorbereiten(List<String> wandHoelzer) {
        List<String> fehler = new ArrayList<>();
        for (String id : alleBloecke(wandHoelzer)) {
            try {
                daten(id);
            } catch (IllegalArgumentException e) {
                fehler.add(id);
            }
        }
        return fehler;
    }
}
