package dev.pfotenhain.stadt;

import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.Beschriftung;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Snowable;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

import static dev.pfotenhain.gui.Feldart.SYMBOL;

/**
 * Die Pflasterkelle aus Kikos Laden: Wege legen in der eigenen Stadt und bei Freunden. Rechtsklick
 * auf den Boden legt den gewählten {@link Belag} (gedrückt halten und loslaufen zieht einen Weg),
 * Linksklick nimmt ihn wieder auf, und darunter liegt wieder, was vorher da war ({@link Wegboden}).
 * Schleichen und Rechtsklick öffnet ein Menü für Belag und Breite; beides steht im Gegenstand selbst.
 *
 * <p>Gelegt wird auf natürlichen Boden (Gras, Erde, Sand, Kies …), auf den Boden, mit dem die Stadt
 * entstanden ist (Dorfplatz, Bahnsteig, Pfade), auf Selbstgesetztes und auf Wege der Kelle. Bauwerke,
 * Tafel, Rathaus und Gründungsbaum bleiben, wie sie sind, ebenso Haus, Bahnhof, Brücken und alles, was
 * die Stadt sonst gebaut hat ({@link Belag#ersetzbar}). Gras und Farn weichen dem Weg, Blumen bleiben
 * stehen. Von Hand abbauen lässt sich ein Weg nicht, sonst gäbe es Steine umsonst.
 */
public final class Pflasterkelle implements Listener {

    public static final String ID = "pflasterkelle";
    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final TextColor GRUEN = TextColor.color(0x6FB04A);
    private static final TextColor GOLD = TextColor.color(0xE0A84A);
    private static final long HINWEIS_MS = 2500;
    /** Die Materialien des Stadtplans, einmal nachgeschlagen. */
    private static final Map<StadtLayout.Boden, Material> PLAN = new EnumMap<>(StadtLayout.Boden.class);

    static {
        for (StadtLayout.Boden b : StadtLayout.Boden.values()) {
            Material m = Material.matchMaterial(b.id);
            if (m != null) PLAN.put(b, m);
        }
    }

    private final Plugin plugin;
    private final StadtService staedte;
    private final ItemFactory items;
    private final Geldbeutel beutel;
    private final Wegboden wegboden;
    private final Predicate<Block> selbstGesetzt;
    private final Predicate<Block> gruendungsbaum;
    private final Function<Block, String> bauwerk;
    private final NamespacedKey belagKey;
    private final NamespacedKey breiteKey;
    private final Map<UUID, Long> letzterHinweis = new HashMap<>();

    /**
     * @param selbstGesetzt  Blöcke, die Spieler gesetzt haben ({@link Gesetzt})
     * @param gruendungsbaum Blöcke des Gründungsbaums
     * @param bauwerk        wozu ein Block gehört (Bauwerk, Tafel, Spendenkasse, Rathaus), sonst null
     */
    public Pflasterkelle(Plugin plugin, StadtService staedte, ItemFactory items, Geldbeutel beutel, Wegboden wegboden,
                         Predicate<Block> selbstGesetzt, Predicate<Block> gruendungsbaum, Function<Block, String> bauwerk) {
        this.plugin = plugin;
        this.staedte = staedte;
        this.items = items;
        this.beutel = beutel;
        this.wegboden = wegboden;
        this.selbstGesetzt = selbstGesetzt;
        this.gruendungsbaum = gruendungsbaum;
        this.bauwerk = bauwerk;
        this.belagKey = new NamespacedKey(plugin, "kelle_belag");
        this.breiteKey = new NamespacedKey(plugin, "kelle_breite");
    }

    // ---- Einstellungen im Gegenstand -------------------------------------------------------------------

    Belag belag(ItemStack kelle) {
        String id = kelle.getPersistentDataContainer().get(belagKey, PersistentDataType.STRING);
        return Belag.von(id).orElse(Belag.STANDARD);
    }

    int breite(ItemStack kelle) {
        Integer b = kelle.getPersistentDataContainer().get(breiteKey, PersistentDataType.INTEGER);
        return b == null ? 1 : Math.clamp(b, 1, Belag.BREITE_MAX);
    }

    /** Speichert Belag und Breite in der Kelle und schreibt sie oben in den Tooltip. */
    private void einstellen(ItemStack kelle, Belag belag, int breite) {
        kelle.editMeta(meta -> {
            meta.getPersistentDataContainer().set(belagKey, PersistentDataType.STRING, belag.id());
            meta.getPersistentDataContainer().set(breiteKey, PersistentDataType.INTEGER, breite);
        });
        beschriftung(kelle).ifPresent(b -> kelle.editMeta(b::schreiben));
    }

    /** Name und Tooltip einer Kelle, an der schon ein Belag eingestellt ist (sonst leer). */
    public Optional<Beschriftung> beschriftung(ItemStack kelle) {
        if (!items.is(kelle, ID) || !kelle.getPersistentDataContainer().has(belagKey, PersistentDataType.STRING)) {
            return Optional.empty();
        }
        return items.def(kelle).map(items::beschriftung).map(b -> {
            List<Component> zeilen = new ArrayList<>();
            zeilen.add(Component.text(T.t("Belag: {0} · Breite: {1}", belag(kelle).anzeige(), breite(kelle)), GOLD)
                    .decoration(TextDecoration.ITALIC, false));
            zeilen.addAll(b.zeilen());
            return new Beschriftung(b.name(), zeilen);
        });
    }

    // ---- Klicks ---------------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onKlick(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() == Action.PHYSICAL) return;
        ItemStack kelle = e.getItem();
        if (!items.is(kelle, ID)) return;
        Player p = e.getPlayer();
        Action a = e.getAction();
        boolean rechts = a == Action.RIGHT_CLICK_BLOCK || a == Action.RIGHT_CLICK_AIR;
        if (rechts && p.isSneaking()) {
            e.setUseInteractedBlock(Event.Result.DENY);
            e.setUseItemInHand(Event.Result.DENY);
            int platz = p.getInventory().getHeldItemSlot();
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (p.isOnline()) menue(p, platz);
            });
            return;
        }
        Block b = e.getClickedBlock();
        if (b == null) return;
        if (a == Action.RIGHT_CLICK_BLOCK) {
            Block boden = boden(b);
            if (boden == null) return;   // Türen, Truhen … bleiben, wie sie sind
            e.setUseInteractedBlock(Event.Result.DENY);
            e.setUseItemInHand(Event.Result.DENY);
            legen(p, boden, kelle);
        } else if (a == Action.LEFT_CLICK_BLOCK && aufnehmen(p, b, kelle)) {
            e.setCancelled(true);
        }
    }

    /** Der Boden unter einem Klick: der Block selbst oder, bei Gras und Farn, der darunter; sonst null. */
    private static Block boden(Block b) {
        Block boden = b;
        for (int i = 0; i < 2 && Belag.weich(boden.getType()); i++) boden = boden.getRelative(BlockFace.DOWN);
        return Belag.untergrund(boden.getType()) ? boden : null;
    }

    /** Darf der Spieler hier etwas legen oder aufnehmen? Sonst ein Hinweis, warum nicht. */
    private boolean darf(Player p, Block b) {
        Location l = b.getLocation();
        if (!staedte.istStadtwelt(b.getWorld())) {
            hinweis(p, T.t("Mit der Pflasterkelle legst du Wege in deiner Stadt."));
            return false;
        }
        if (staedte.imInnenraum(l)) {
            hinweis(p, T.t("Im Haus braucht es keine Wege. Dafür gibt es Teppiche!"));
            return false;
        }
        if (!staedte.darfBauen(p, l)) {
            hinweis(p, T.t("Hier legst du keine Wege. Das geht in deiner Stadt und bei Freunden, die dich eingetragen haben."));
            return false;
        }
        return true;
    }

    /** Eine Stelle neben der Mitte: auf gleicher Höhe, eine Stufe höher oder tiefer. */
    private Block nebenan(Player p, Block mitte, int dx, int dz, Predicate<Block> passt) {
        for (int dy : new int[]{0, 1, -1}) {
            Block s = mitte.getRelative(dx, dy, dz);
            if (!passt.test(s)) continue;
            Location l = s.getLocation();
            if (staedte.darfBauen(p, l) && !staedte.imInnenraum(l)) return s;
            return null;
        }
        return null;
    }

    /** Wozu ein Block gehört, der immer bleibt, wie er ist (Bauwerk, Tafel, Rathaus, Gründungsbaum), sonst null. */
    private String geschuetzt(Block b) {
        if (gruendungsbaum.test(b)) return T.t("Der Gründungsbaum");
        return bauwerk.apply(b);
    }

    /** Darf hier ein Weg hin (siehe {@link Belag#ersetzbar})? */
    private boolean ersetzbar(Block b) {
        return Belag.ersetzbar(b.getType(), geschuetzt(b) != null, staedte::freiesBauen, () -> stadtBoden(b),
                () -> selbstGesetzt.test(b), () -> wegboden.eintrag(b).isPresent());
    }

    /** Liegt hier noch der Boden, mit dem die Stadt entstanden ist (Dorfplatz, Bahnsteig, Pfade)? */
    private boolean stadtBoden(Block b) {
        Optional<StadtService.Lage> g = staedte.lage(b.getLocation());
        if (g.isEmpty() || !g.get().imBereich()) return false;
        StadtLayout l = g.get().layout();
        int x = g.get().x();
        int z = g.get().z();
        return l.hoehe(x, z) == b.getY() && PLAN.get(l.oben(x, z)) == b.getType();
    }

    // ---- Legen ----------------------------------------------------------------------------------------

    private void legen(Player p, Block mitte, ItemStack kelle) {
        if (!darf(p, mitte)) return;
        String was = geschuetzt(mitte);
        if (was != null) {
            hinweis(p, T.t("{0} lässt sich nicht überpflastern.", was));
            return;
        }
        if (!Belag.frei(mitte.getRelative(BlockFace.UP).getType())) {
            hinweis(p, T.t("Da steht noch etwas. Räum es weg, dann kommt der Weg."));
            return;
        }
        if (!ersetzbar(mitte)) {
            hinweis(p, T.t("Das bleibt, wie es ist. Wege legst du auf Wiese, Erde, Sand und Kies."));
            return;
        }
        Belag belag = belag(kelle);
        List<Block> stellen = new ArrayList<>();
        for (int[] d : Belag.quer(p.getFacing(), breite(kelle))) {
            Block s = d[0] == 0 && d[1] == 0 ? mitte : nebenan(p, mitte, d[0], d[1],
                    x -> ersetzbar(x) && Belag.frei(x.getRelative(BlockFace.UP).getType()));
            if (s != null) stellen.add(s);
        }
        BlockData klang = null;
        for (Block s : stellen) {
            if (belag.enthaelt(s.getType())) continue;   // liegt schon
            Material neu = belag.an(s.getX(), s.getY(), s.getZ());
            if (Belag.faellt(neu) && !s.getRelative(BlockFace.DOWN).getType().isSolid()) continue;
            String vorher = wegboden.eintrag(s).map(Wegboden.Eintrag::original).orElse(s.getBlockData().getAsString());
            freiraeumen(s.getRelative(BlockFace.UP));
            s.setType(neu, false);
            // wieder der alte Boden (etwa Rasen auf Gras): dann gibt es nichts mehr zu merken
            if (Wegboden.material(vorher) == neu) wegboden.vergessen(s);
            else wegboden.merken(s, new Wegboden.Eintrag(vorher, neu));
            BlockData d = s.getBlockData();
            s.getWorld().spawnParticle(Particle.BLOCK, s.getLocation().add(0.5, 1.02, 0.5), 8, 0.3, 0.02, 0.3, 0, d);
            klang = d;
        }
        if (klang != null) {
            geraeusch(mitte.getWorld(), mitte.getLocation().add(0.5, 1, 0.5), klang, true);
            letzterHinweis.remove(p.getUniqueId());
        }
    }

    /** Gras, Farn und Schnee über der Stelle verschwinden (hohes Gras samt oberer Hälfte). */
    private static void freiraeumen(Block oben) {
        Material t = oben.getType();
        if (!Belag.weich(t)) return;
        BlockData d = oben.getBlockData();
        if (d instanceof Bisected) {
            Block drueber = oben.getRelative(BlockFace.UP);
            if (drueber.getType() == t) drueber.setType(Material.AIR, false);
        }
        oben.setType(Material.AIR, false);
        oben.getWorld().spawnParticle(Particle.BLOCK, oben.getLocation().add(0.5, 0.3, 0.5), 6, 0.25, 0.15, 0.25, 0, d);
    }

    // ---- Aufnehmen ------------------------------------------------------------------------------------

    /** @return ob der Klick der Kelle galt (dann wird nicht gegraben) */
    private boolean aufnehmen(Player p, Block mitte, ItemStack kelle) {
        if (staedte.istStadtwelt(mitte.getWorld()) && geschuetzt(mitte) != null) {
            // hier hat Bruno inzwischen gebaut: Was die Kelle sich gemerkt hat, gilt nicht mehr
            wegboden.vergessen(mitte);
            return false;
        }
        Optional<Wegboden.Eintrag> eintrag = staedte.istStadtwelt(mitte.getWorld()) ? wegboden.eintrag(mitte) : Optional.empty();
        if (eintrag.isEmpty()) {
            // sonst gräbt die Kelle wie eine Hand, und der Stadtschutz sagt, warum das nicht geht
            if (!Belag.untergrund(mitte.getType()) || !staedte.istStadtwelt(mitte.getWorld())
                    || staedte.imInnenraum(mitte.getLocation()) || !staedte.darfBauen(p, mitte.getLocation())) return false;
            hinweis(p, T.t("Linksklick nimmt Wege wieder auf, die mit der Kelle gelegt wurden."));
            return true;
        }
        if (!darf(p, mitte)) return true;
        List<Block> stellen = new ArrayList<>();
        for (int[] d : Belag.quer(p.getFacing(), breite(kelle))) {
            Block s = d[0] == 0 && d[1] == 0 ? mitte : nebenan(p, mitte, d[0], d[1],
                    x -> wegboden.eintrag(x).isPresent() && geschuetzt(x) == null);
            if (s != null) stellen.add(s);
        }
        BlockData klang = null;
        for (Block s : stellen) {
            Optional<Wegboden.Eintrag> e = wegboden.eintrag(s);
            if (e.isEmpty()) continue;
            BlockData weg = s.getBlockData();
            s.setBlockData(alterBoden(e.get().original(), s.getRelative(BlockFace.UP).getType()), false);
            wegboden.vergessen(s);
            s.getWorld().spawnParticle(Particle.BLOCK, s.getLocation().add(0.5, 1.02, 0.5), 10, 0.3, 0.05, 0.3, 0, weg);
            klang = weg;
        }
        if (klang != null) {
            geraeusch(mitte.getWorld(), mitte.getLocation().add(0.5, 1, 0.5), klang, false);
            // gleich danach gräbt der gedrückte Knopf am alten Boden weiter: dafür keinen Hinweis zeigen
            letzterHinweis.put(p.getUniqueId(), System.currentTimeMillis());
        }
        return true;
    }

    /** Der Boden von vorher; Gras liegt ohne Schnee darüber auch ohne Schnee da. */
    static BlockData alterBoden(String text, Material oben) {
        BlockData d;
        try {
            d = Bukkit.createBlockData(text);
        } catch (IllegalArgumentException ex) {
            d = Material.GRASS_BLOCK.createBlockData();
        }
        if (d instanceof Snowable sn) sn.setSnowy(oben == Material.SNOW || oben == Material.SNOW_BLOCK);
        return d;
    }

    private static void geraeusch(World w, Location l, BlockData d, boolean legen) {
        var gruppe = d.getSoundGroup();
        w.playSound(l, legen ? gruppe.getPlaceSound() : gruppe.getBreakSound(), SoundCategory.BLOCKS,
                0.9f, gruppe.getPitch() * (legen ? 0.95f : 1.05f));
    }

    // ---- Von Hand abbauen geht nicht -------------------------------------------------------------------

    /**
     * Vor dem Stadtschutz: Einen Weg baut man nicht von Hand ab (sonst gäbe es Steine umsonst), sondern
     * nimmt ihn mit der Kelle auf. Im Baumodus und mit staedte.freies-bauen geht es doch.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAbbauen(BlockBreakEvent e) {
        Block b = e.getBlock();
        Player p = e.getPlayer();
        if (!staedte.istStadtwelt(b.getWorld()) || staedte.baumodus(p) || staedte.freiesBauen()) return;
        if (!Belag.untergrund(b.getType())) return;   // auch Erde: ein Trampelpfad, auf dem etwas steht
        if (!staedte.darfBauen(p, b.getLocation()) || wegboden.eintrag(b).isEmpty() || geschuetzt(b) != null) return;
        e.setCancelled(true);
        hinweis(p, T.t("Wege nimmst du mit der Pflasterkelle wieder auf: Linksklick."));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAbgebaut(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (staedte.istStadtwelt(b.getWorld())) wegboden.vergessen(b);
    }

    // ---- Menü -----------------------------------------------------------------------------------------

    /** Belag und Breite wählen; gilt für die Kelle in diesem Platz der Schnellleiste. */
    private void menue(Player p, int platz) {
        ItemStack kelle = p.getInventory().getItem(platz);
        if (!items.is(kelle, ID)) return;
        Menue m = new Menue(4, T.t("Pflasterkelle"), null);
        zeichnen(m, p, platz);
        m.oeffnen(p);
        beutel.klang(p, "ui.seite");
    }

    private void zeichnen(Menue m, Player p, int platz) {
        ItemStack kelle = p.getInventory().getItem(platz);
        if (!items.is(kelle, ID)) {
            p.closeInventory();
            return;
        }
        Belag gewaehlt = belag(kelle);
        int breite = breite(kelle);
        m.set(SYMBOL, 4, items.icon(ID, Component.text(T.t("Pflasterkelle"), AKZENT), List.of(
                Component.text(T.t("Belag: {0} · Breite: {1}", gewaehlt.anzeige(), breite), GOLD),
                Component.text(T.t("Rechtsklick legt, Linksklick nimmt wieder auf."), SANFT),
                Component.text(T.t("Gedrückt halten und loslaufen zieht einen Weg."), SANFT))));
        Belag[] alle = Belag.values();
        for (int i = 0; i < alle.length; i++) {
            Belag b = alle[i];
            boolean an = b == gewaehlt;
            ItemStack st = items.symbol(b.symbol(), Component.text(b.anzeige(), AKZENT), List.of(an
                    ? Component.text(T.t("Ausgewählt"), GRUEN)
                    : Component.text(T.t("Klick: auswählen"), SANFT)));
            if (an) st.editMeta(meta -> meta.setEnchantmentGlintOverride(true));
            m.set((i < 7 ? 10 : 19) + i % 7, st, k -> waehlen(m, p, platz, b, null));
        }
        for (int n = 1; n <= Belag.BREITE_MAX; n++) {
            int w = n;
            boolean an = n == breite;
            String text = switch (n) {
                case 1 -> T.t("Ein schmaler Pfad");
                case 2 -> T.t("Die Mitte und rechts daneben");
                default -> T.t("Die Mitte und beide Seiten");
            };
            ItemStack st = items.symbol(gewaehlt.symbol(), Component.text(T.t("Breite {0}", n), AKZENT), List.of(
                    Component.text(text, SANFT),
                    an ? Component.text(T.t("Ausgewählt"), GRUEN) : Component.text(T.t("Klick: auswählen"), SANFT)));
            st.editMeta(meta -> {
                meta.setMaxStackSize(Belag.BREITE_MAX);
                if (an) meta.setEnchantmentGlintOverride(true);
            });
            st.setAmount(n);
            m.set(29 + n, st, k -> waehlen(m, p, platz, null, w));
        }
        m.set(35, items.icon("knopf_ok", Component.text(T.t("Fertig"), GRUEN), List.of()), k -> p.closeInventory());
    }

    private void waehlen(Menue m, Player p, int platz, Belag belag, Integer breite) {
        ItemStack kelle = p.getInventory().getItem(platz);
        if (!items.is(kelle, ID)) {
            p.closeInventory();
            return;
        }
        einstellen(kelle, belag == null ? belag(kelle) : belag, breite == null ? breite(kelle) : breite);
        p.getInventory().setItem(platz, kelle);
        beutel.klang(p, "ui.auswahl");
        zeichnen(m, p, platz);
    }

    private void hinweis(Player p, String text) {
        long jetzt = System.currentTimeMillis();
        Long vorher = letzterHinweis.get(p.getUniqueId());
        if (vorher != null && jetzt - vorher < HINWEIS_MS) return;
        letzterHinweis.put(p.getUniqueId(), jetzt);
        p.sendActionBar(Component.text(text, SANFT));
    }
}
