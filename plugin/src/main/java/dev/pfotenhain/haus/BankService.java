package dev.pfotenhain.haus;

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
            default -> log.warning("Dialog-Aktion bank: unbekannt: " + arg);
        }
    }

    /** "0,5 %" */
    public String zinssatz() {
        return String.format(Locale.GERMANY, "%s %%", prozent == Math.floor(prozent)
                ? String.valueOf((long) prozent) : String.format(Locale.GERMANY, "%.1f", prozent));
    }

    public void oeffnen(Player p) {
        long z = zinsen(p);
        if (z > 0) {
            beutel.klang(p, "ui.muenze");
            beutel.toast(p, "Penny hat dir " + Eicheln.text(z) + " Zinsen gutgeschrieben!");
        }
        Menue m = new Menue(6, Component.text("Pennys Bank"));
        zeichnen(p, m);
        m.oeffnen(p);
    }

    private void zeichnen(Player p, Menue m) {
        Spielstand s = staende.get(p);
        for (int i = 0; i < 54; i++) m.set(i, null);
        m.set(4, items.icon("eichelbeutel", Component.text("Dein Konto", Geldbeutel.FARBE), List.of(
                Component.text("Auf dem Konto: " + Eicheln.text(s.konto()), NamedTextColor.WHITE),
                Component.text("Im Geldbeutel: " + Eicheln.text(s.eicheln()), NamedTextColor.WHITE),
                Component.text(s.kredit() > 0 ? "Kredit offen: " + Eicheln.text(s.kredit()) : "Kein Kredit offen",
                        s.kredit() > 0 ? Geldbeutel.FARBE : GRUEN),
                Component.text("Zinsen: " + zinssatz() + " am Monatsanfang", GRAU))));

        m.set(9, items.icon("pfeil_rechts", Component.text("Einzahlen", Geldbeutel.FARBE),
                List.of(Component.text("Aus dem Geldbeutel aufs Konto", GRAU))));
        for (int i = 0; i < BETRAEGE.length; i++) {
            long n = BETRAEGE[i];
            m.set(11 + i, knopf("pfeil_rechts", Eicheln.format(n) + " einzahlen"), e -> einzahlen(p, m, n));
        }
        m.set(14, knopf("eichelbeutel", "Alles einzahlen"), e -> einzahlen(p, m, Long.MAX_VALUE));

        m.set(18, items.icon("pfeil_links", Component.text("Abheben", Geldbeutel.FARBE),
                List.of(Component.text("Vom Konto in den Geldbeutel", GRAU))));
        for (int i = 0; i < BETRAEGE.length; i++) {
            long n = BETRAEGE[i];
            m.set(20 + i, knopf("pfeil_links", Eicheln.format(n) + " abheben"), e -> abheben(p, m, n));
        }
        m.set(23, knopf("eichelbeutel", "Alles abheben"), e -> abheben(p, m, Long.MAX_VALUE));

        if (s.kredit() > 0) {
            m.set(27, items.icon("haus", Component.text("Kredit abzahlen", Geldbeutel.FARBE), List.of(
                    Component.text("Noch offen: " + Eicheln.text(s.kredit()), NamedTextColor.WHITE),
                    Component.text("Ohne Zinsen und ohne Eile.", GRAU),
                    Component.text("Erst wenn er abbezahlt ist, baut Bruno weiter.", GRAU))));
            m.set(29, knopf("knopf_ok", "1.000 aus dem Geldbeutel"), e -> tilgen(p, m, false, 1_000));
            m.set(30, knopf("knopf_ok", "10.000 aus dem Geldbeutel"), e -> tilgen(p, m, false, 10_000));
            m.set(31, knopf("knopf_ok", "So viel wie geht aus dem Geldbeutel"), e -> tilgen(p, m, false, 0));
            m.set(32, knopf("knopf_ok", "So viel wie geht vom Konto"), e -> tilgen(p, m, true, 0));
        } else {
            m.set(27, items.icon("haus", Component.text("Kein Kredit offen", GRUEN), List.of(
                    Component.text("Bruno baut dein Haus aus, wenn du magst.", GRAU),
                    Component.text("Den Kredit zahlst du dann hier ab.", GRAU))));
        }
        for (int slot = 45; slot <= 52; slot++) m.set(slot, items.filler(Material.BROWN_STAINED_GLASS_PANE));
        m.set(53, items.icon("knopf_nein", Component.text("Schließen"), List.of()), e -> p.closeInventory());
    }

    private org.bukkit.inventory.ItemStack knopf(String icon, String text) {
        return items.icon(icon, Component.text(text, NamedTextColor.WHITE), List.of());
    }

    private void einzahlen(Player p, Menue m, long wunsch) {
        Spielstand s = staende.get(p);
        long n = Math.min(wunsch, s.eicheln());
        if (n <= 0) {
            fehler(p, "Dein Geldbeutel ist leer.");
            return;
        }
        s.eicheln(s.eicheln() - n);
        s.konto(s.konto() + n);
        beutel.klang(p, "ui.muenze");
        beutel.toast(p, "Eingezahlt: " + Eicheln.text(n) + "  ·  Konto: " + Eicheln.text(s.konto()));
        zeichnen(p, m);
    }

    private void abheben(Player p, Menue m, long wunsch) {
        Spielstand s = staende.get(p);
        long n = Math.min(wunsch, s.konto());
        if (n <= 0) {
            fehler(p, "Auf deinem Konto ist nichts.");
            return;
        }
        s.konto(s.konto() - n);
        s.eicheln(s.eicheln() + n);
        beutel.klang(p, "ui.muenze");
        beutel.toast(p, "Abgehoben: " + Eicheln.text(n) + "  ·  Geldbeutel: " + Eicheln.text(s.eicheln()));
        zeichnen(p, m);
    }

    private void tilgen(Player p, Menue m, boolean vomKonto, long wunsch) {
        Spielstand s = staende.get(p);
        long n = Bank.tilgung(s.kredit(), vomKonto ? s.konto() : s.eicheln(), wunsch);
        if (n <= 0) {
            fehler(p, vomKonto ? "Auf deinem Konto ist nichts." : "Dein Geldbeutel ist leer.");
            return;
        }
        if (vomKonto) s.konto(s.konto() - n);
        else s.eicheln(s.eicheln() - n);
        s.kredit(s.kredit() - n);
        if (s.kredit() == 0) {
            beutel.klang(p, "jingle.erfolg");
            beutel.toast(p, "Kredit abbezahlt! Bruno kann wieder für dich bauen.");
        } else {
            beutel.klang(p, "ui.kaufen");
            beutel.toast(p, "Abgezahlt: " + Eicheln.text(n) + "  ·  Noch offen: " + Eicheln.text(s.kredit()));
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
        out.add(Component.text("Konto bei Penny: " + Eicheln.text(s.konto()), Geldbeutel.FARBE));
        if (s.kredit() > 0) out.add(Component.text("Kredit für dein Haus: " + Eicheln.text(s.kredit()), GRAU));
        return out;
    }
}
