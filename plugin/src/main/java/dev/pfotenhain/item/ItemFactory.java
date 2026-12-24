package dev.pfotenhain.item;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.wirtschaft.Eicheln;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Baut die Pfotenhain-Gegenstände. Alle liegen auf demselben Grundgegenstand (Feuerstein) und
 * unterscheiden sich durch ihr Item-Modell {@code pfotenhain:<id>} und eine Markierung im
 * PersistentDataContainer. Ohne Ressourcenpaket sehen sie wie Feuerstein mit Namen aus.
 */
public final class ItemFactory implements Listener {

    public static final Material BASIS = Material.FLINT;

    /**
     * Minecraft zeichnet das Modell in einem Item-Display um 180° um die Hochachse gedreht (seit 23w16a,
     * damit es zu Rahmen und Köpfen passt). Als rechte Drehung einer Transformation hebt das diese halbe
     * Drehung wieder auf: Dann liegt ein Modell so in der Welt, wie die Paketwerkzeuge es zeichnen
     * (Südseite nach Süden, wenn die Anzeige nach Süden schaut).
     */
    public static Quaternionf wieGezeichnet() {
        return new Quaternionf().rotationY((float) Math.PI);
    }
    public static final String NS = "pfotenhain";
    /** So lange trinkt man an einem Getränk aus dem Café (wie in der Geyser-Zuordnung für Bedrock). */
    public static final float TRINKEN_SEKUNDEN = 1.6f;
    private static final TextColor GRAU = TextColor.color(0xA89A86);
    private static final TextColor GOLD = TextColor.color(0xE0A84A);
    /** Zeichen pro Tooltip-Zeile für Beschreibungen. */
    private static final int ZEILE = 44;

    private final ItemCatalog catalog;
    private final NamespacedKey idKey;
    private final NamespacedKey guiKey;
    /** Weitere Tooltip-Zeilen, z. B. die Wirkung eines Getränks (kommt vom Café). */
    private Function<ItemDef, List<String>> zusatz = d -> List.of();
    /** Von wem es ein Gesicht im Paket gibt: von allen, deren Porträt das Plugin mitbringt. */
    private final Predicate<String> gesichter;

    public ItemFactory(Plugin plugin, ItemCatalog catalog) {
        this.catalog = catalog;
        this.idKey = new NamespacedKey(plugin, "item");
        this.guiKey = new NamespacedKey(plugin, "gui");
        this.gesichter = id -> plugin.getClass().getResource("/portraets/" + id + ".png") != null;
    }

    public ItemCatalog catalog() {
        return catalog;
    }

    /** Weitere Tooltip-Zeilen für neue Gegenstände (grau, unter der Beschreibung). */
    public void zusatz(Function<ItemDef, List<String>> zusatz) {
        this.zusatz = zusatz == null ? d -> List.of() : zusatz;
    }

    /** Ein Gegenstand zum Behalten (mit Tooltip, Preis und Markierung). */
    public ItemStack create(String id, int amount) {
        ItemDef def = catalog.item(id).orElseThrow(() -> new IllegalArgumentException(T.t("Unbekannter Gegenstand {0}", id)));
        ItemStack st = ItemStack.of(BASIS, Math.max(1, Math.min(amount, def.stapel())));
        st.editMeta(meta -> {
            beschriftung(def).schreiben(meta);
            meta.setItemModel(new NamespacedKey(NS, def.modell()));
            meta.setMaxStackSize(def.stapel());
            meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
            if (def.gruppe() == ItemDef.Gruppe.ACCESSOIRE) {
                // Aufsetzbar wie ein Helm. Ohne eigenes Ausrüstungsmodell zeichnet der Client das
                // Item-Modell auf dem Kopf (Anzeige "head"); schützt nicht und nutzt sich nicht ab.
                var platz = meta.getEquippable();
                platz.setSlot(EquipmentSlot.HEAD);
                platz.setEquipSound(Sound.ITEM_ARMOR_EQUIP_LEATHER);
                platz.setSwappable(true);
                platz.setDamageOnHurt(false);
                meta.setEquippable(platz);
            }
        });
        if (def.gruppe() == ItemDef.Gruppe.GETRAENK) {
            // Trinkbar wie ein Trank, aber ohne Sättigung: Rechtsklick gedrückt halten. Was es bewirkt,
            // entscheidet das Café beim Trinken (PlayerItemConsumeEvent).
            st.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
                    .consumeSeconds(TRINKEN_SEKUNDEN)
                    .animation(ItemUseAnimation.DRINK)
                    .sound(Key.key("minecraft:entity.generic.drink"))
                    .hasConsumeParticles(false)
                    .build());
        }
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

    /**
     * Das Gesicht eines Nachbarn als Symbol. Wen ein Server selbst in bewohner.yml ergänzt hat, für den gibt es im Paket
     * kein Bild, dort steht ein Haus.
     */
    public ItemStack gesicht(String bewohner, Component name, List<Component> lore) {
        return icon(gesichter.test(bewohner) ? "gesicht/" + bewohner : "haus", name, lore);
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

    /** ID eines eigens gezeichneten Menüsymbols; leer für Tiere, Möbel und Minecraft-Material in Menüs. */
    public Optional<String> menuesymbol(ItemStack st) {
        return isGui(st) ? catalog.item(st.getPersistentDataContainer().get(guiKey, PersistentDataType.STRING))
                .filter(d -> d.gruppe() == ItemDef.Gruppe.GUI).map(ItemDef::id) : Optional.empty();
    }

    /** Name und Tooltip eines Gegenstands in der eingestellten Sprache. */
    public Beschriftung beschriftung(ItemDef def) {
        return new Beschriftung(Component.text(def.name()), lore(def));
    }

    /** Zieht Modell und Stapelgröße eines vorhandenen Gegenstands nach. @return ob sich etwas geändert hat */
    boolean form(ItemMeta meta, ItemDef def, int menge) {
        NamespacedKey modell = new NamespacedKey(NS, def.modell());
        boolean neu = !meta.hasItemModel() || !modell.equals(meta.getItemModel());
        if (neu) meta.setItemModel(modell);
        int bisher = meta.hasMaxStackSize() ? meta.getMaxStackSize() : BASIS.getMaxStackSize();
        int stapel = stapelgroesse(menge, bisher, def.stapel());
        if (stapel != bisher) {
            meta.setMaxStackSize(stapel);
            neu = true;
        }
        return neu;
    }

    /**
     * Die Stapelgröße für einen vorhandenen Stapel: die heutige, sobald er hineinpasst. Zehn alte Fische
     * bleiben also ein Stapel, bis sie verkauft, gespendet oder geteilt sind.
     */
    static int stapelgroesse(int menge, int bisher, int heute) {
        return menge <= heute ? heute : bisher;
    }

    private List<Component> lore(ItemDef def) {
        List<Component> out = new ArrayList<>();
        Optional<Kreatur> k = catalog.kreatur(def.id());
        if (k.isPresent()) {
            out.add(plain(Component.text(def.gruppe().anzeige() + " · " + k.get().ortText(), GRAU)));
        } else if (def.gruppe() == ItemDef.Gruppe.FOSSIL) {
            out.add(plain(Component.text(T.t("Fossil · bestimmt von Dr. Tamsin"), GRAU)));
        } else if (def.gruppe() == ItemDef.Gruppe.MOEBEL) {
            text(out, def.text());
            out.add(plain(Component.text(T.t("Möbel · Rechtsklick stellt es auf"), GRAU)));
        } else if (def.gruppe() == ItemDef.Gruppe.KURIOS) {
            text(out, def.text());
            out.add(plain(Component.text(T.t("Fundstück aus Zaras Truhe · fast echt"), GRAU)));
        } else if (def.gruppe() == ItemDef.Gruppe.ACCESSOIRE) {
            text(out, def.text());
            out.add(plain(Component.text(T.t("Accessoire aus Sashas Atelier · Rechtsklick setzt es auf"), GRAU)));
        } else if (def.gruppe() == ItemDef.Gruppe.OBST) {
            text(out, def.text());
            out.add(plain(Component.text(T.t("Obst · Rechtsklick auf die Wiese pflanzt einen Baum"), GRAU)));
        } else if (def.gruppe() == ItemDef.Gruppe.TAPETE) {
            text(out, def.text());
            out.add(plain(Component.text(T.t("Im Haus: schleichen und Rechtsklick auf Wand, Boden oder Decke"), GRAU)));
        } else if (def.gruppe() == ItemDef.Gruppe.GETRAENK) {
            text(out, def.text());
            for (String z : zusatz.apply(def)) out.add(plain(Component.text(z, GOLD)));
            out.add(plain(Component.text(T.t("Aus dem Café Gemächlich · Rechtsklick halten zum Trinken"), GRAU)));
        } else if (!def.text().isBlank()) {
            text(out, def.text());
        }
        if (def.preis() > 0) {
            out.add(plain(Component.text(T.t("Wert: {0} Eicheln", Eicheln.format(def.preis())), GOLD)));
        }
        return out;
    }

    /** Eine Beschreibung, umbrochen auf handliche Zeilen (Java bricht Tooltips nicht selbst um). */
    private static void text(List<Component> out, String text) {
        for (String z : umbrechen(text, ZEILE)) out.add(plain(Component.text(z, GRAU)));
    }

    /** Bricht an Leerzeichen um, sobald eine Zeile länger als {@code breite} Zeichen würde. */
    public static List<String> umbrechen(String text, int breite) {
        List<String> zeilen = new ArrayList<>();
        StringBuilder z = new StringBuilder();
        for (String wort : text.trim().split("\\s+")) {
            if (wort.isEmpty()) continue;
            if (!z.isEmpty() && z.length() + 1 + wort.length() > breite) {
                zeilen.add(z.toString());
                z.setLength(0);
            }
            if (!z.isEmpty()) z.append(' ');
            z.append(wort);
        }
        if (!z.isEmpty()) zeilen.add(z.toString());
        return zeilen;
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
