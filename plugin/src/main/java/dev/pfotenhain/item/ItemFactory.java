package dev.pfotenhain.item;

import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.wirtschaft.Eicheln;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Baut die Pfotenhain-Gegenstände. Alle liegen auf demselben Grundgegenstand (Feuerstein) und
 * unterscheiden sich durch ihr Item-Modell {@code pfotenhain:<id>} und eine Markierung im
 * PersistentDataContainer. Ohne Ressourcenpaket sehen sie wie Feuerstein mit Namen aus.
 */
public final class ItemFactory implements Listener {

    public static final Material BASIS = Material.FLINT;
    public static final String NS = "pfotenhain";
    private static final TextColor GRAU = TextColor.color(0xA89A86);
    private static final TextColor GOLD = TextColor.color(0xE0A84A);

    private final ItemCatalog catalog;
    private final NamespacedKey idKey;
    private final NamespacedKey guiKey;

    public ItemFactory(Plugin plugin, ItemCatalog catalog) {
        this.catalog = catalog;
        this.idKey = new NamespacedKey(plugin, "item");
        this.guiKey = new NamespacedKey(plugin, "gui");
    }

    public ItemCatalog catalog() {
        return catalog;
    }

    /** Ein Gegenstand zum Behalten (mit Tooltip, Preis und Markierung). */
    public ItemStack create(String id, int amount) {
        ItemDef def = catalog.item(id).orElseThrow(() -> new IllegalArgumentException("Unbekannter Gegenstand " + id));
        ItemStack st = ItemStack.of(BASIS, Math.max(1, Math.min(amount, def.stapel())));
        st.editMeta(meta -> {
            meta.itemName(Component.text(def.name()));
            meta.setItemModel(new NamespacedKey(NS, def.modell()));
            meta.setMaxStackSize(def.stapel());
            meta.lore(lore(def));
            meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
        });
        return st;
    }

    /**
     * Ein Symbol für Menüs: eigener Name und Tooltip, nicht stapelbar mit echten Gegenständen.
     *
     * @param id Item-Modell im Namensraum pfotenhain ("knopf_ok", "moebel/kirsch_stuhl")
     */
    public ItemStack icon(String id, Component name, List<Component> lore) {
        ItemStack st = ItemStack.of(BASIS);
        st.editMeta(meta -> {
            meta.itemName(name);
            meta.setItemModel(new NamespacedKey(NS, id));
            meta.setMaxStackSize(1);
            meta.lore(lore.stream().map(ItemFactory::plain).toList());
            meta.getPersistentDataContainer().set(guiKey, PersistentDataType.STRING, id);
        });
        return st;
    }

    /** Ein Minecraft-Material als Menü-Symbol mit Namen und Tooltip (z. B. ein Brunnen im Baukatalog). */
    public ItemStack symbol(Material material, Component name, List<Component> lore) {
        ItemStack st = ItemStack.of(material.isItem() && !material.isAir() ? material : Material.BRICKS);
        st.editMeta(meta -> {
            meta.itemName(name);
            meta.setMaxStackSize(1);
            meta.lore(lore.stream().map(ItemFactory::plain).toList());
            meta.getPersistentDataContainer().set(guiKey, PersistentDataType.STRING, "symbol");
        });
        return st;
    }

    /** Ein Minecraft-Material als Menü-Symbol (z. B. Glasscheiben als Füllung). */
    public ItemStack filler(Material material) {
        ItemStack st = ItemStack.of(material);
        st.editMeta(meta -> {
            meta.setHideTooltip(true);
            meta.getPersistentDataContainer().set(guiKey, PersistentDataType.STRING, "fuellung");
        });
        return st;
    }

    public Optional<String> id(ItemStack st) {
        if (st == null || st.getType() != BASIS || st.isEmpty()) return Optional.empty();
        return Optional.ofNullable(st.getPersistentDataContainer().get(idKey, PersistentDataType.STRING));
    }

    public Optional<ItemDef> def(ItemStack st) {
        return id(st).flatMap(catalog::item);
    }

    public boolean is(ItemStack st, String id) {
        return id(st).map(id::equals).orElse(false);
    }

    public boolean isGui(ItemStack st) {
        return st != null && !st.isEmpty() && st.getPersistentDataContainer().has(guiKey, PersistentDataType.STRING);
    }

    private List<Component> lore(ItemDef def) {
        List<Component> out = new ArrayList<>();
        Optional<Kreatur> k = catalog.kreatur(def.id());
        if (k.isPresent()) {
            out.add(plain(Component.text(def.gruppe().anzeige() + " · " + k.get().ort().anzeige(), GRAU)));
        } else if (def.gruppe() == ItemDef.Gruppe.FOSSIL) {
            out.add(plain(Component.text("Fossil · bestimmt von Dr. Tamsin", GRAU)));
        } else if (def.gruppe() == ItemDef.Gruppe.MOEBEL) {
            out.add(plain(Component.text(def.text(), GRAU)));
            out.add(plain(Component.text("Möbel · Rechtsklick stellt es auf", GRAU)));
        } else if (!def.text().isBlank()) {
            out.add(plain(Component.text(def.text(), GRAU)));
        }
        if (def.preis() > 0) {
            out.add(plain(Component.text("Wert: " + Eicheln.format(def.preis()) + " Eicheln", GOLD)));
        }
        return out;
    }

    static Component plain(Component c) {
        return c.decoration(TextDecoration.ITALIC, false).colorIfAbsent(NamedTextColor.WHITE);
    }

    /** Pfotenhain-Gegenstände sind kein Feuerstein: nicht für Pfeile oder Feuerzeuge verwenden. */
    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack st : e.getInventory().getMatrix()) {
            if (id(st).isPresent() || isGui(st)) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }
}
