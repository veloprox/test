package dev.pfotenhain.haus;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Pennys Bank: Eicheln einzahlen und abheben, monatliche Zinsen und den Kredit für den Hausausbau
 * abzahlen. Alles in einem Kisten-Menü, das auch auf Bedrock funktioniert.
 */
public final class BankService {

    private static final TextColor GRAU = TextColor.color(0xA89A86);
    private static final TextColor GRUEN = TextColor.color(0x6FB04A);
    private static final long[] BETRAEGE = {100, 1_000, 10_000};

    private final Plugin plugin;
    private final Logger log;
    private final SpielstandService staende;
    private final Geldbeutel beutel;
    private final ItemFactory items;
    private final DialogEngine dialogs;
    private final Supplier<YearMonth> monat;
    private final double prozent;
    private final long deckel;

    public BankService(Plugin plugin, SpielstandService staende, Geldbeutel beutel, ItemFactory items, DialogEngine dialogs,
                       Supplier<YearMonth> monat) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.staende = staende;
        this.beutel = beutel;
        this.items = items;
        this.dialogs = dialogs;
        this.monat = monat;
        this.prozent = Math.max(0, plugin.getConfig().getDouble("bank.zinsen-prozent", 0.5));
        this.deckel = Math.max(0, plugin.getConfig().getLong("bank.zinsen-hoechstens", 10_000));
    }

    public double prozent() {
        return prozent;
    }

    /** Schreibt fällige Zinsen gut. @return die Zinsen (0, wenn keine fällig waren) */
    public long zinsen(Player p) {
        Spielstand s = staende.get(p);
        YearMonth jetzt = monat.get();
        Bank.Gutschrift g = Bank.zinsen(s.konto(), Bank.monat(s.zinsMonat()), jetzt, prozent, deckel);
        if (!g.stand().toString().equals(s.zinsMonat())) s.zinsMonat(g.stand().toString());
        if (g.zinsen() > 0) s.konto(s.konto() + g.zinsen());
        return g.zinsen();
    }

    /** Dialog-Aktionen: bank:konto (Menü öffnen), bank:stand (Platzhalter für Penny setzen). */
    public void aktion(Player p, String arg) {
        String was = arg.isBlank() ? "" : arg.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        switch (was) {
            case "konto" -> {
                dialogs.end(p, true);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (p.isOnline()) oeffnen(p);
                });
            }
            case "stand" -> {
                long z = zinsen(p);
                Spielstand s = staende.get(p);
                dialogs.setVar(p, "konto", Eicheln.format(s.konto()));
                dialogs.setVar(p, "kredit", Eicheln.format(s.kredit()));
                dialogs.setVar(p, "zinsen", Eicheln.format(z));
                dialogs.setVar(p, "zinssatz", zinssatz());
                if (z > 0) dialogs.redirect(p, "penny.zinsen");
                else if (s.kredit() > 0) dialogs.redirect(p, "penny.stand.kredit");
                else dialogs.redirect(p, "penny.stand");
            }
            default -> log.warning(T.t("Dialog-Aktion bank: unbekannt: {0}", arg));
        }
    }

    /** "0,5 %" */
    public String zinssatz() {
        return (prozent == Math.floor(prozent) ? String.valueOf((long) prozent) : Formate.zahl(prozent, 1))
                + (dev.pfotenhain.sprache.Sprache.englisch() ? "%" : " %");
    }

    public void oeffnen(Player p) {
        long z = zinsen(p);
        if (z > 0) {
            beutel.klang(p, "ui.muenze");
            beutel.toast(p, T.t("Penny hat dir {0} Zinsen gutgeschrieben!", Eicheln.text(z)));
        }
        Menue m = new Menue(6, Component.text(T.t("Pennys Bank")));
        zeichnen(p, m);
        m.oeffnen(p);
    }

    private void zeichnen(Player p, Menue m) {
        Spielstand s = staende.get(p);
        for (int i = 0; i < 54; i++) m.set(i, null);
        m.set(4, items.icon("eichelbeutel", Component.text(T.t("Dein Konto"), Geldbeutel.FARBE), List.of(
                Component.text(T.t("Auf dem Konto: {0}", Eicheln.text(s.konto())), NamedTextColor.WHITE),
                Component.text(T.t("Im Geldbeutel: {0}", Eicheln.text(s.eicheln())), NamedTextColor.WHITE),
                Component.text(s.kredit() > 0 ? T.t("Kredit offen: {0}", Eicheln.text(s.kredit())) : T.t("Kein Kredit offen"),
                        s.kredit() > 0 ? Geldbeutel.FARBE : GRUEN),
                Component.text(T.t("Zinsen: {0} am Monatsanfang", zinssatz()), GRAU))));

        m.set(9, items.icon("pfeil_rechts", Component.text(T.t("Einzahlen"), Geldbeutel.FARBE),
                List.of(Component.text(T.t("Aus dem Geldbeutel aufs Konto"), GRAU))));
        for (int i = 0; i < BETRAEGE.length; i++) {
            long n = BETRAEGE[i];
            m.set(11 + i, knopf("pfeil_rechts", T.t("{0} einzahlen", Eicheln.format(n))), e -> einzahlen(p, m, n));
        }
        m.set(14, knopf("eichelbeutel", T.t("Alles einzahlen")), e -> einzahlen(p, m, Long.MAX_VALUE));

        m.set(18, items.icon("pfeil_links", Component.text(T.t("Abheben"), Geldbeutel.FARBE),
                List.of(Component.text(T.t("Vom Konto in den Geldbeutel"), GRAU))));
        for (int i = 0; i < BETRAEGE.length; i++) {
            long n = BETRAEGE[i];
            m.set(20 + i, knopf("pfeil_links", T.t("{0} abheben", Eicheln.format(n))), e -> abheben(p, m, n));
        }
        m.set(23, knopf("eichelbeutel", T.t("Alles abheben")), e -> abheben(p, m, Long.MAX_VALUE));

        if (s.kredit() > 0) {
            m.set(27, items.icon("haus", Component.text(T.t("Kredit abzahlen"), Geldbeutel.FARBE), List.of(
                    Component.text(T.t("Noch offen: {0}", Eicheln.text(s.kredit())), NamedTextColor.WHITE),
                    Component.text(T.t("Ohne Zinsen und ohne Eile."), GRAU),
                    Component.text(T.t("Erst wenn er abbezahlt ist, baut Bruno weiter."), GRAU))));
            m.set(29, knopf("knopf_ok", T.t("1.000 aus dem Geldbeutel")), e -> tilgen(p, m, false, 1_000));
            m.set(30, knopf("knopf_ok", T.t("10.000 aus dem Geldbeutel")), e -> tilgen(p, m, false, 10_000));
            m.set(31, knopf("knopf_ok", T.t("So viel wie geht aus dem Geldbeutel")), e -> tilgen(p, m, false, 0));
            m.set(32, knopf("knopf_ok", T.t("So viel wie geht vom Konto")), e -> tilgen(p, m, true, 0));
        } else {
            m.set(27, items.icon("haus", Component.text(T.t("Kein Kredit offen"), GRUEN), List.of(
                    Component.text(T.t("Bruno baut dein Haus aus, wenn du magst."), GRAU),
                    Component.text(T.t("Den Kredit zahlst du dann hier ab."), GRAU))));
        }
        for (int slot = 45; slot <= 52; slot++) m.set(slot, items.filler(Material.BROWN_STAINED_GLASS_PANE));
        m.set(53, items.icon("knopf_nein", Component.text(T.t("Schließen")), List.of()), e -> p.closeInventory());
    }

    private org.bukkit.inventory.ItemStack knopf(String icon, String text) {
        return items.icon(icon, Component.text(text, NamedTextColor.WHITE), List.of());
    }

    private void einzahlen(Player p, Menue m, long wunsch) {
        Spielstand s = staende.get(p);
        long n = Math.min(wunsch, s.eicheln());
        if (n <= 0) {
            fehler(p, T.t("Dein Geldbeutel ist leer."));
            return;
        }
        s.eicheln(s.eicheln() - n);
        s.konto(s.konto() + n);
        beutel.klang(p, "ui.muenze");
        beutel.toast(p, T.t("Eingezahlt: {0}  ·  Konto: {1}", Eicheln.text(n), Eicheln.text(s.konto())));
        zeichnen(p, m);
    }

    private void abheben(Player p, Menue m, long wunsch) {
        Spielstand s = staende.get(p);
        long n = Math.min(wunsch, s.konto());
        if (n <= 0) {
            fehler(p, T.t("Auf deinem Konto ist nichts."));
            return;
        }
        s.konto(s.konto() - n);
        s.eicheln(s.eicheln() + n);
        beutel.klang(p, "ui.muenze");
        beutel.toast(p, T.t("Abgehoben: {0}  ·  Geldbeutel: {1}", Eicheln.text(n), Eicheln.text(s.eicheln())));
        zeichnen(p, m);
    }

    private void tilgen(Player p, Menue m, boolean vomKonto, long wunsch) {
        Spielstand s = staende.get(p);
        long n = Bank.tilgung(s.kredit(), vomKonto ? s.konto() : s.eicheln(), wunsch);
        if (n <= 0) {
            fehler(p, vomKonto ? T.t("Auf deinem Konto ist nichts.") : T.t("Dein Geldbeutel ist leer."));
            return;
        }
        if (vomKonto) s.konto(s.konto() - n);
        else s.eicheln(s.eicheln() - n);
        s.kredit(s.kredit() - n);
        if (s.kredit() == 0) {
            beutel.klang(p, "jingle.erfolg");
            beutel.toast(p, T.t("Kredit abbezahlt! Bruno kann wieder für dich bauen."));
        } else {
            beutel.klang(p, "ui.kaufen");
            beutel.toast(p, T.t("Abgezahlt: {0}  ·  Noch offen: {1}", Eicheln.text(n), Eicheln.text(s.kredit())));
        }
        zeichnen(p, m);
    }

    private void fehler(Player p, String text) {
        beutel.klang(p, "ui.fehler");
        beutel.toast(p, text);
    }

    /** Kurzer Kontostand für Befehle. */
    public List<Component> stand(Player p) {
        Spielstand s = staende.get(p);
        List<Component> out = new ArrayList<>();
        out.add(Component.text(T.t("Konto bei Penny: {0}", Eicheln.text(s.konto())), Geldbeutel.FARBE));
        if (s.kredit() > 0) out.add(Component.text(T.t("Kredit für dein Haus: {0}", Eicheln.text(s.kredit())), GRAU));
        return out;
    }
}
