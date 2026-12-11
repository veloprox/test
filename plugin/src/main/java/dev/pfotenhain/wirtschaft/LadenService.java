package dev.pfotenhain.wirtschaft;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.item.ItemFactory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Kikos Ankauf-Kiste und die Ladenregale (Kiko, Juniper, …). */
public final class LadenService {

    private static final TextColor GRAU = TextColor.color(0xA89A86);
    private static final TextColor ROT = TextColor.color(0xD8483E);
    private static final TextColor ZIMT = TextColor.color(0xD08A4A);

    private final ItemFactory items;
    private final Geldbeutel beutel;
    private final Laden.Katalog katalog;
    private final Supplier<LocalDate> heute;
    private BiConsumer<Player, Long> nachVerkauf = (p, n) -> { };
    private BiConsumer<Player, Laden.Angebot> nachKauf = (p, a) -> { };
    private java.util.function.ToDoubleFunction<Player> aufschlag = p -> 1.0;

    public LadenService(ItemFactory items, Geldbeutel beutel, Laden.Katalog katalog, Supplier<LocalDate> heute) {
        this.items = items;
        this.beutel = beutel;
        this.katalog = katalog;
        this.heute = heute;
    }

    public Laden.Katalog katalog() {
        return katalog;
    }

    /** Wird nach einem Verkauf aufgerufen, wenn die Kiste zu ist (z. B. für Kikos Dankeschön). */
    public void nachVerkauf(BiConsumer<Player, Long> handler) {
        this.nachVerkauf = handler;
    }

    /** Wird nach einem Kauf aufgerufen (z. B. damit Momo ein Möbel in ihren Katalog zeichnet). */
    public void nachKauf(BiConsumer<Player, Laden.Angebot> handler) {
        this.nachKauf = handler;
    }

    /** Aufschlag beim Ankauf für diesen Spieler (1 = normal; nach einem Kürbis-Chai mehr). */
    public void aufschlag(java.util.function.ToDoubleFunction<Player> a) {
        this.aufschlag = a == null ? p -> 1.0 : a;
    }

    /** Was Kiko für diese Summe tatsächlich zahlt (mit Aufschlag, auf ganze Eicheln gerundet). */
    long mitAufschlag(Player p, long summe) {
        double f = aufschlag.applyAsDouble(p);
        return f > 1.0 ? Math.round(summe * f) : summe;
    }

    /** Ankaufspreis pro Stück, 0 = kauft Kiko nicht. */
    public int preis(ItemStack st) {
        if (st == null || st.isEmpty() || items.isGui(st)) return 0;
        Optional<ItemDef> def = items.def(st);
        if (def.isPresent()) return def.get().preis();
        if (st.getType() == ItemFactory.BASIS) return 0;
        return katalog.ankauf().getOrDefault(st.getType(), 0);
    }

    // ---- Verkaufen ----------------------------------------------------------------------------

    public void verkaufen(Player p) {
        Menue m = new Menue(6, Component.text(T.t("Kiko kauft an")));
        m.frei(0, 44);
        long[] erloes = {0};
        boolean[] zu = {false};
        Runnable aktualisieren = () -> verkaufsLeiste(p, m);
        m.beiAenderung(aktualisieren);
        m.set(52, items.icon("knopf_nein", Component.text(T.t("Abbrechen"), ROT),
                List.of(Component.text(T.t("Du bekommst alles zurück."), GRAU))), e -> p.closeInventory());
        m.set(53, items.icon("knopf_ok", Component.text(T.t("Verkaufen")), List.of()), e -> {
            long summe = 0;
            Inventory inv = m.getInventory();
            for (int slot : m.freieFelder()) {
                ItemStack st = inv.getItem(slot);
                int preis = preis(st);
                if (preis > 0) {
                    summe += (long) preis * st.getAmount();
                    inv.setItem(slot, null);
                }
            }
            if (summe <= 0) {
                beutel.klang(p, "ui.fehler");
                beutel.toast(p, T.t("Leg zuerst etwas in die Kiste, das Kiko kaufen möchte."));
                return;
            }
            summe = mitAufschlag(p, summe);
            beutel.geben(p, summe);
            erloes[0] += summe;
            aktualisieren.run();
        });
        m.beimSchliessen(() -> {
            if (zu[0]) return;
            zu[0] = true;
            zurueckgeben(p, m);
            if (erloes[0] > 0) nachVerkauf.accept(p, erloes[0]);
        });
        verkaufsLeiste(p, m);
        m.oeffnen(p);
    }

    private void verkaufsLeiste(Player p, Menue m) {
        long summe = 0;
        int unverkaeuflich = 0;
        for (int slot : m.freieFelder()) {
            ItemStack st = m.getInventory().getItem(slot);
            if (st == null || st.isEmpty()) continue;
            int preis = preis(st);
            if (preis > 0) summe += (long) preis * st.getAmount();
            else unverkaeuflich += st.getAmount();
        }
        m.set(45, items.icon("eichelbeutel", Component.text(T.t("Dein Geldbeutel"), Geldbeutel.FARBE),
                List.of(Component.text(Eicheln.text(beutel.stand(p)), NamedTextColor.WHITE))));
        for (int s = 46; s <= 51; s++) m.set(s, items.filler(Material.BROWN_STAINED_GLASS_PANE));
        List<Component> lore = new ArrayList<>();
        long mit = mitAufschlag(p, summe);
        lore.add(Component.text(summe > 0 ? T.t("Kiko zahlt dir {0}", Eicheln.text(mit)) : T.t("Leg oben ab, was du verkaufen möchtest."),
                summe > 0 ? Geldbeutel.FARBE : GRAU));
        if (summe > 0 && mit > summe) {
            lore.add(Component.text(T.t("Zimtduft! Kiko legt {0} drauf.", Eicheln.text(mit - summe)), ZIMT));
        }
        if (unverkaeuflich > 0) {
            lore.add(Component.text(T.t("{0}× kauft Kiko nicht – das bekommst du zurück.", unverkaeuflich), GRAU));
        }
        ItemStack ok = m.getInventory().getItem(53);
        if (ok != null) {
            ok.editMeta(meta -> meta.lore(lore.stream().map(c -> c.decoration(TextDecoration.ITALIC, false)).toList()));
            m.getInventory().setItem(53, ok);
        }
    }

    private void zurueckgeben(Player p, Menue m) {
        Inventory inv = m.getInventory();
        for (int slot : m.freieFelder()) {
            ItemStack st = inv.getItem(slot);
            if (st == null || st.isEmpty()) continue;
            inv.setItem(slot, null);
            geben(p, st);
        }
    }

    // ---- Kaufen -------------------------------------------------------------------------------

    public boolean kaufen(Player p, String ladenId) {
        Laden laden = katalog.laeden().get(ladenId);
        if (laden == null) return false;
        List<Laden.Angebot> heute = laden.heute(this.heute.get());
        int reihenTag = Math.max(1, (heute.size() + 6) / 7);
        Menue m = new Menue(3 + reihenTag, Component.text(laden.titel()));
        platzieren(p, m, laden.immer(), 1);
        for (int r = 0; r < reihenTag; r++) {
            platzieren(p, m, heute.subList(r * 7, Math.min(heute.size(), r * 7 + 7)), 2 + r);
        }
        int unten = (2 + reihenTag) * 9;
        m.set(4, items.icon("fahrkarte", Component.text(laden.titel(), Geldbeutel.FARBE),
                List.of(Component.text(T.t("Obere Reihe: immer da"), GRAU), Component.text(T.t("Darunter: heute im Angebot"), GRAU),
                        Component.text(T.t("Klick kauft eins, Shift-Klick fünf."), GRAU))));
        geldbeutelIcon(p, m, unten);
        m.set(unten + 8, items.icon("knopf_nein", Component.text(T.t("Schließen")), List.of()), e -> p.closeInventory());
        m.oeffnen(p);
        return true;
    }

    private void geldbeutelIcon(Player p, Menue m, int slot) {
        m.set(slot, items.icon("eichelbeutel", Component.text(T.t("Dein Geldbeutel"), Geldbeutel.FARBE),
                List.of(Component.text(Eicheln.text(beutel.stand(p)), NamedTextColor.WHITE))));
    }

    private void platzieren(Player p, Menue m, List<Laden.Angebot> angebote, int reihe) {
        int start = reihe * 9 + 1 + (7 - angebote.size()) / 2;
        int unten = (m.getInventory().getSize() / 9 - 1) * 9;
        for (int i = 0; i < angebote.size(); i++) {
            Laden.Angebot a = angebote.get(i);
            ItemStack anzeige = ware(a);
            anzeige.editMeta(meta -> {
                List<Component> lore = new ArrayList<>(meta.hasLore() ? meta.lore() : List.of());
                lore.add(Component.text(T.t("Preis: {0}", Eicheln.text(a.preis())), Geldbeutel.FARBE)
                        .decoration(TextDecoration.ITALIC, false));
                meta.lore(lore);
            });
            m.set(start + i, anzeige, e -> {
                int anzahl = e.isShiftClick() ? 5 : 1;
                int gekauft = 0;
                for (int n = 0; n < anzahl; n++) {
                    if (!beutel.bezahlen(p, a.preis())) break;
                    geben(p, ware(a));
                    gekauft++;
                }
                if (gekauft == 0) {
                    long fehlt = a.preis() - beutel.stand(p);
                    beutel.toast(p, T.t("Dafür reichen deine Eicheln nicht. Es fehlen {0}.", Eicheln.text(fehlt)));
                } else {
                    nachKauf.accept(p, a);
                }
                geldbeutelIcon(p, m, unten);
            });
        }
    }

    private ItemStack ware(Laden.Angebot a) {
        return a.item() != null ? items.create(a.item(), a.menge()) : ItemStack.of(a.material(), a.menge());
    }

    private static void geben(Player p, ItemStack st) {
        Map<Integer, ItemStack> rest = p.getInventory().addItem(st);
        rest.values().forEach(r -> p.getWorld().dropItemNaturally(p.getLocation(), r));
    }
}
