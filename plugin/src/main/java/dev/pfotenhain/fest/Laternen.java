package dev.pfotenhain.fest;

import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.sprache.T;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Die Laternen vom Laternenfest (seit 1.1): runde Papierlaternen auf einem Stab, in 3D und leuchtend
 * (Modelle: tools/pack/laterne.py). Figuren und Nachbarn tragen sie am Festabend in der Hand, jede
 * Figur immer in derselben Farbe. Gründer:innen haben den Laternenstab aus items.yml. Um alle, die eine
 * Laterne tragen, wird es hell ({@link Laternenschein}).
 */
public final class Laternen {

    /** Die Farben wie FARBEN in tools/pack/laterne.py: Item-Modelle pfotenhain:laterne/&lt;farbe&gt;. */
    public static final List<String> FARBEN = List.of("orange", "rot", "gelb", "blau", "gruen");
    /** Der Laternenstab der Gründer:innen (items.yml, Gruppe werkzeug). */
    public static final String STAB = "laternenstab";
    private static final String NS = "pfotenhain";

    private Laternen() {
    }

    /** Immer dieselbe Farbe für dieselbe Figur, gut gemischt (nebeneinander stehen selten zwei gleiche). */
    public static String farbe(String figur) {
        int h = figur.hashCode();
        h ^= h >>> 16;
        h *= 0x45d9f3b;
        h ^= h >>> 16;
        return FARBEN.get(Math.floorMod(h, FARBEN.size()));
    }

    /** Die Laterne für die Hand einer Figur (nur zum Tragen, kein Gegenstand für Spieler:innen). */
    public static ItemStack fuer(String figur) {
        ItemStack st = ItemStack.of(ItemFactory.BASIS);
        st.editMeta(meta -> {
            meta.itemName(Component.text(T.t("Laterne")));
            meta.setItemModel(new NamespacedKey(NS, "laterne/" + farbe(figur)));
            meta.setMaxStackSize(1);
        });
        return st;
    }

    /** Ist das eine leuchtende Laterne (die einer Figur oder der Laternenstab)? */
    public static boolean ist(ItemStack st) {
        if (st == null || st.isEmpty() || st.getType() != ItemFactory.BASIS) return false;
        return istModell(st.getData(DataComponentTypes.ITEM_MODEL));
    }

    /** pfotenhain:laterne/&lt;farbe&gt; oder pfotenhain:laternenstab */
    public static boolean istModell(Key modell) {
        if (modell == null || !NS.equals(modell.namespace())) return false;
        String k = modell.value();
        return k.equals(STAB) || k.startsWith("laterne/") && FARBEN.contains(k.substring("laterne/".length()));
    }

    /** Trägt jemand eine Laterne in einer Hand? */
    public static boolean traegt(LivingEntity le) {
        EntityEquipment eq = le.getEquipment();
        return eq != null && (ist(eq.getItemInMainHand()) || ist(eq.getItemInOffHand()));
    }

    /**
     * Gibt einer Figur ihre Laterne in die rechte Hand (an) oder nimmt sie wieder weg. Eine flache
     * Vanilla-Laterne aus Pfotenhain 1.0 wird dabei ausgetauscht bzw. ebenfalls weggenommen.
     */
    public static void tragen(LivingEntity le, String figur, boolean an) {
        EntityEquipment eq = le.getEquipment();
        if (eq == null) return;
        ItemStack hand = eq.getItemInMainHand();
        if (an && !ist(hand)) eq.setItemInMainHand(fuer(figur));
        else if (!an && (ist(hand) || hand.getType() == Material.LANTERN)) eq.setItemInMainHand(null);
    }
}
