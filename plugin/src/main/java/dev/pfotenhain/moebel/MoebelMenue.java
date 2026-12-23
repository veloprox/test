package dev.pfotenhain.moebel;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.post.PostService;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Momos Möbelkatalog: ein Reiter je Set. Was eine Gründer:in schon einmal hatte oder in einer anderen
 * Stadt angeklickt hat, steht darin und lässt sich bestellen. Momo baut es nach, Otto bringt es mit der
 * nächsten Runde (Preis plus Porto). Ist die Post ausgeschaltet, gibt es das Möbel sofort.
 */
public final class MoebelMenue {

    private static final TextColor GRAU = TextColor.color(0xA89A86);
    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    /** So viele Stück lassen sich auf einmal bestellen. */
    static final int[] MENGEN = {1, 2, 4};
    /** Reiter in der obersten Reihe; bei mehr Sets blättert das letzte Feld weiter. */
    private static final int REITER = 8;

    private final MoebelService service;
    private final MoebelKatalog katalog;
    private final ItemFactory items;
    private final Geldbeutel beutel;
    private final SpielstandService staende;
    private final StadtService staedte;
    private final PostService post;

    /** @param post darf null sein (dann gibt es die Möbel sofort) */
    public MoebelMenue(MoebelService service, ItemFactory items, Geldbeutel beutel, SpielstandService staende,
                       StadtService staedte, PostService post) {
        this.service = service;
        this.katalog = service.katalog();
        this.items = items;
        this.beutel = beutel;
        this.staende = staende;
        this.staedte = staedte;
        this.post = post;
    }

    /** Öffnet den Katalog beim ersten Set, aus dem schon etwas drinsteht. */
    public void oeffnen(Player p) {
        List<String> sets = List.copyOf(katalog.sets().keySet());
        if (sets.isEmpty()) {
            beutel.toast(p, T.t("Momos Katalog ist noch leer."));
            return;
        }
        Spielstand sp = staende.get(p);
        seite(p, sets.stream().filter(s -> entdeckt(sp, s) > 0).findFirst().orElse(sets.getFirst()));
    }

    /** Wie viele Möbel eines Sets im Katalog stehen. */
    private long entdeckt(Spielstand sp, String set) {
        return katalog.set(set).stream().filter(m -> sp.kenntMoebel(m.id())).count();
    }

    private boolean perPost() {
        return post != null && post.aktiv();
    }

    private long porto() {
        return perPost() ? post.porto() : 0;
    }

    /** Was eine Bestellung kostet: Stückpreis mal Menge, dazu einmal Porto. */
    static long preis(Moebel m, int menge, long porto) {
        return (long) m.preis() * menge + porto;
    }

    private static String modell(Moebel m) {
        return "moebel/" + m.id();
    }

    // ---- Katalogseite -------------------------------------------------------------------------------

    private void seite(Player p, String setId) {
        Spielstand sp = staende.get(p);
        List<String> sets = List.copyOf(katalog.sets().keySet());
        int index = Math.max(0, sets.indexOf(setId));
        Menue m = new Menue(6, Component.text(T.t("Momos Möbelkatalog")));

        int proSeite = sets.size() <= REITER ? REITER : REITER - 1;
        int erster = index / proSeite * proSeite;
        for (int i = 0; i < proSeite && erster + i < sets.size(); i++) {
            String id = sets.get(erster + i);
            boolean offen = id.equals(sets.get(index));
            m.set(i, reiter(sp, id, offen), e -> {
                if (offen) return;
                beutel.klang(p, "ui.seite");
                seite(p, id);
            });
        }
        if (sets.size() > REITER) {
            String weiter = sets.get(erster + proSeite < sets.size() ? erster + proSeite : 0);
            m.set(REITER - 1, items.icon("pfeil_rechts", Component.text(T.t("Weitere Sets"), AKZENT), List.of()), e -> {
                beutel.klang(p, "ui.seite");
                seite(p, weiter);
            });
        }
        m.set(8, uebersicht(sp));

        Map<String, Long> daheim = staedte.stadt(p.getUniqueId()).map(service::zaehlen).orElse(Map.of());
        List<Moebel> liste = katalog.set(sets.get(index));
        int anzeigen = Math.min(liste.size(), 28);
        int reihen = (anzeigen + 6) / 7;
        int obenReihe = 1 + (4 - reihen) / 2;
        for (int i = 0; i < anzeigen; i++) {
            int reihe = i / 7;
            int slot = (obenReihe + reihe) * 9 + spalte(i % 7, Math.min(7, anzeigen - reihe * 7));
            Moebel mo = liste.get(i);
            if (sp.kenntMoebel(mo.id()) && !katalog.nachbestellbar(mo)) {
                m.set(slot, stueck(mo, daheim.getOrDefault(mo.id(), 0L), false)); // ein Preis: nur zu gewinnen
            } else if (sp.kenntMoebel(mo.id())) {
                m.set(slot, stueck(mo, daheim.getOrDefault(mo.id(), 0L), true), e -> bestellen(p, mo));
            } else {
                m.set(slot, items.icon("unbekannt", Component.text("???", GRAU), List.of(
                        Component.text(T.t("Noch nicht in deinem Katalog."), GRAU),
                        Component.text(T.t("Vielleicht bald in Momos Möbelecke?"), GRAU))));
            }
        }

        geldbeutel(p, m, 45);
        for (int s = 46; s <= 52; s++) m.set(s, items.filler(Material.BROWN_STAINED_GLASS_PANE));
        m.set(49, items.icon("unbekannt", Component.text(T.t("Wie kommt mehr in den Katalog?"), AKZENT), List.of(
                Component.text(T.t("Kauf Möbel in Momos Möbelecke: Jeden Tag gibt es andere."), GRAU),
                Component.text(T.t("Klick Möbel in anderen Städten an: Momo zeichnet sie ab."), GRAU),
                Component.text(T.t("Alles, was du einmal aufstellst, kommt auch hinein."), GRAU))));
        m.set(53, items.icon("knopf_nein", Component.text(T.t("Schließen")), List.of()), e -> p.closeInventory());
        m.oeffnen(p);
    }

    /**
     * Die Spalte eines Möbels in seiner Reihe, schön mittig: bis zu vier mit Lücke dazwischen, mehr dicht.
     *
     * @param i     Platz in der Reihe (ab 0)
     * @param inReihe wie viele in dieser Reihe stehen (1 bis 7)
     */
    static int spalte(int i, int inReihe) {
        if (inReihe <= 4) return 4 - (inReihe - 1) + 2 * i;
        return 4 - (inReihe - 1) / 2 + i;
    }

    private ItemStack reiter(Spielstand sp, String set, boolean offen) {
        MoebelKatalog.Moebelset s = katalog.sets().get(set);
        List<Moebel> liste = katalog.set(set);
        Optional<Moebel> bild = liste.stream().filter(m -> sp.kenntMoebel(m.id())).findFirst();
        ItemStack st = items.icon(bild.map(MoebelMenue::modell).orElse("unbekannt"),
                Component.text(s.name(), offen ? AKZENT : NamedTextColor.WHITE), List.of(
                        Component.text(s.text(), GRAU),
                        Component.text(T.t("{0} von {1} im Katalog", entdeckt(sp, set), liste.size()), SANFT)));
        if (offen) st.editMeta(meta -> meta.setEnchantmentGlintOverride(true));
        return st;
    }

    private ItemStack uebersicht(Spielstand sp) {
        long n = katalog.alle().stream().filter(m -> sp.kenntMoebel(m.id())).count();
        return items.icon("katalog", Component.text(T.t("Dein Möbelkatalog"), AKZENT), List.of(
                Component.text(T.t("{0} von {1} Möbeln", n, katalog.groesse()), NamedTextColor.WHITE),
                Component.text(T.t("Momo baut alles nach, was hier drinsteht."), GRAU),
                Component.text(perPost() ? T.t("Otto bringt es mit der nächsten Runde.") : T.t("Du bekommst es sofort."), GRAU)));
    }

    private ItemStack stueck(Moebel mo, long daheim, boolean bestellbar) {
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(mo.text(), GRAU));
        lore.add(Component.text(MoebelService.typHinweis(mo), GRAU));
        if (daheim > 0) lore.add(Component.text(T.t("In deiner Stadt: {0}", daheim), SANFT));
        if (!bestellbar) {
            lore.add(Component.text(T.t("Nur zu gewinnen, nicht zum Nachbestellen."), SANFT));
            return items.icon(modell(mo), Component.text(mo.name(), NamedTextColor.WHITE), lore);
        }
        lore.add(Component.text(T.t("Preis: {0}{1}", Eicheln.text(mo.preis()), (porto() > 0 ? T.t(" + Porto") : "")), Geldbeutel.FARBE));
        lore.add(Component.text(T.t("Klick: bestellen"), NamedTextColor.WHITE));
        return items.icon(modell(mo), Component.text(mo.name(), NamedTextColor.WHITE), lore);
    }

    private void geldbeutel(Player p, Menue m, int slot) {
        m.set(slot, items.icon("eichelbeutel", Component.text(T.t("Dein Geldbeutel"), Geldbeutel.FARBE),
                List.of(Component.text(Eicheln.text(beutel.stand(p)), NamedTextColor.WHITE))));
    }

    // ---- Bestellen ----------------------------------------------------------------------------------

    private void bestellen(Player p, Moebel mo) {
        beutel.klang(p, "ui.seite");
        Menue m = new Menue(3, Component.text(T.t("{0} bestellen", mo.name())));
        m.set(4, items.icon(modell(mo), Component.text(mo.name(), AKZENT), List.of(
                Component.text(mo.text(), GRAU),
                Component.text(MoebelService.typHinweis(mo), GRAU))));
        int[] slots = {11, 13, 15};
        long porto = porto();
        for (int i = 0; i < MENGEN.length; i++) {
            int n = MENGEN[i];
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text(n + " × " + Eicheln.text(mo.preis()) + (porto > 0 ? T.t(" + {0} Porto", Eicheln.text(porto)) : ""), GRAU));
            lore.add(Component.text(T.t("Zusammen: {0}", Eicheln.text(preis(mo, n, porto))), Geldbeutel.FARBE));
            lore.add(Component.text(perPost() ? T.t("Otto bringt es {0}.", post.naechsteRunde(p)) : T.t("Du bekommst es sofort."), GRAU));
            ItemStack knopf = items.icon(modell(mo), Component.text(n + "× " + mo.name(), NamedTextColor.WHITE), lore);
            knopf.editMeta(meta -> meta.setMaxStackSize(Math.max(1, n)));
            knopf.setAmount(n);
            m.set(slots[i], knopf, e -> kaufen(p, mo, n));
        }
        geldbeutel(p, m, 18);
        for (int s : new int[]{19, 20, 21, 23, 24, 25}) m.set(s, items.filler(Material.BROWN_STAINED_GLASS_PANE));
        m.set(22, items.icon("pfeil_links", Component.text(T.t("Zurück zum Katalog")), List.of()), e -> seite(p, mo.set()));
        m.set(26, items.icon("knopf_nein", Component.text(T.t("Schließen")), List.of()), e -> p.closeInventory());
        m.oeffnen(p);
    }

    private void kaufen(Player p, Moebel mo, int n) {
        boolean perPost = perPost();
        long summe = preis(mo, n, porto());
        if (perPost && !post.nimmtAn(p.getUniqueId())) {
            beutel.klang(p, "ui.fehler");
            beutel.toast(p, T.t("Dein Briefkasten ist voll. Hol erst deine Post ab, dann passt das Paket hinein."));
            return;
        }
        if (beutel.stand(p) < summe) {
            beutel.klang(p, "ui.fehler");
            beutel.toast(p, T.t("Dafür reichen deine Eicheln nicht. Es fehlen {0}.", Eicheln.text(summe - beutel.stand(p))));
            return;
        }
        if (!beutel.bezahlen(p, summe)) return;
        ItemStack ware = items.create(mo.id(), n);
        // Englisch mit Artikel: "Momo hands you the armchair.", "In this parcel: the armchair."
        String was = n == 1 ? T.de(mo.name(), mo.mitArtikel()) : n + "× " + mo.name();
        if (!perPost) {
            p.getInventory().addItem(ware).values().forEach(r -> p.getWorld().dropItemNaturally(p.getLocation(), r));
            p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(T.t("Momo reicht dir {0}.", was), SANFT)));
            seite(p, mo.set());
            return;
        }
        Optional<ZonedDateTime> an = post.paket(p, "momo", "bestellung", Map.of("moebel", was), ware);
        if (an.isEmpty()) {
            beutel.geben(p, summe);
            beutel.toast(p, T.t("Otto konnte das Paket nicht mitnehmen. Du bekommst deine Eicheln zurück."));
            return;
        }
        p.sendMessage(Component.text(T.t("✿ Bestellt: "), AKZENT).append(Component.text(T.t("{0}. Momo baut es, Otto bringt das Paket {1}.", was, post.wann(p, an.get())), SANFT)));
        seite(p, mo.set());
    }
}
