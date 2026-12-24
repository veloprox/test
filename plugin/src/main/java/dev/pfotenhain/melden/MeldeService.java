package dev.pfotenhain.melden;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.gui.Liste;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.muster.Muster;
import dev.pfotenhain.muster.MusterService;
import dev.pfotenhain.post.PostService;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import static dev.pfotenhain.gui.Feldart.SYMBOL;
import static dev.pfotenhain.gui.Feldart.WAHL;

/**
 * Melden: Wer etwas Unschönes sieht, sagt dem Team Bescheid, über eine Person oder ein Muster. Gewählt
 * wird in Truhen-Menüs (das geht auch auf Bedrock); mit {@code /pfote melden <Name> <was los ist>} geht es
 * direkt. Admins bekommen einen Hinweis und sehen alles unter {@code /pfote meldungen}. Ist eine Meldung
 * erledigt, bedankt sich Mira per Brief.
 */
public final class MeldeService implements Listener {

    public static final String ADMIN = "pfotenhain.admin";
    public static final String DANKE = "meldung.danke";
    private static final int ZEILE = 34;
    private static final TextColor AKZENT = TextColor.color(0xE0604A);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final TextColor GRAU = TextColor.color(0xA89A86);

    /** Was gemeldet werden soll, bevor der Grund feststeht. Bei Mustern ist {@code wer} die Person, der es gehört. */
    private record Ziel(Meldung.Art art, UUID wer, String name, int muster, String musterName, String ort) {
        String kurz() {
            return art == Meldung.Art.MUSTER ? T.t("„{0}“", musterName) : name;
        }
    }

    private final Plugin plugin;
    private final boolean aktiv;
    private final Meldungen meldungen;
    private final ItemFactory items;
    private final Geldbeutel beutel;
    private final PostService post;
    private final MusterService muster;
    private final ZoneId zone;
    private final Logger log;

    public MeldeService(Plugin plugin, boolean aktiv, Meldungen meldungen, ItemFactory items, Geldbeutel beutel,
                        PostService post, MusterService muster, ZoneId zone) {
        this.plugin = plugin;
        this.aktiv = aktiv;
        this.meldungen = meldungen;
        this.items = items;
        this.beutel = beutel;
        this.post = post;
        this.muster = muster;
        this.zone = zone;
        this.log = plugin.getLogger();
    }

    public void start() {
        meldungen.laden();
        if (aktiv) muster.beimMelden((p, mu) -> gruende(p, musterZiel(mu, "")));
    }

    public void stop() {
        muster.beimMelden(null);
    }

    public boolean aktiv() {
        return aktiv;
    }

    // ---- Spieler ---------------------------------------------------------------------------------

    /** Das Menü „Melden“: wer gerade da ist, und „Ein Muster“. */
    public void menue(Player p, int seite) {
        if (!aus(p)) return;
        List<Player> andere = Bukkit.getOnlinePlayers().stream().filter(o -> !o.equals(p) && p.canSee(o))
                .sorted(Comparator.comparing(o -> o.getName().toLowerCase(Locale.ROOT))).map(o -> (Player) o).toList();
        int seiten = Math.max(1, Math.ceilDiv(andere.size(), Liste.JE_SEITE));
        int s = Math.clamp(seite, 0, seiten - 1);
        Liste l = Liste.von(andere.size());
        int unten = l.unten();
        Menue m = new Menue(l.reihen(), T.t("Melden{0}", (seiten > 1 ? " (" + (s + 1) + "/" + seiten + ")" : "")), null);
        if (l.kopf()) m.set(Liste.KOPF, items.icon("melden", Component.text(T.t("Beim Team melden"), AKZENT), List.of(
                Component.text(T.t("Wen oder was möchtest du melden?"), NamedTextColor.WHITE),
                Component.text(T.t("Das sieht nur das Team. Danke,"), GRAU),
                Component.text(T.t("dass du auf alle achtest!"), GRAU))));
        for (int i = 0; i < Liste.JE_SEITE && s * Liste.JE_SEITE + i < andere.size(); i++) {
            Player o = andere.get(s * Liste.JE_SEITE + i);
            m.set(l.feld(i), kopf(o.getUniqueId(), Component.text(o.getName(), NamedTextColor.WHITE),
                    List.of(zeile(T.t("Klick: melden"), GRAU))), ev -> gruende(p, spielerZiel(o.getUniqueId(), o.getName(), p)));
        }
        if (andere.isEmpty()) {
            m.set(Liste.HINWEIS, items.icon("haus", Component.text(T.t("Gerade ist niemand sonst da"), GRAU), List.of(
                    Component.text(T.t("Mit /pfote melden <Name> <was los ist>"), GRAU),
                    Component.text(T.t("geht es auch, wenn jemand offline ist."), GRAU))));
        }
        if (s > 0) m.set(unten, items.icon("pfeil_links", Component.text(T.t("Seite zurück")), List.of()), ev -> menue(p, s - 1));
        m.set(unten + 2, items.icon("muster", Component.text(T.t("Ein Muster"), Geldbeutel.FARBE), List.of(
                Component.text(T.t("Schau auf den Rahmen oder nimm"), GRAU),
                Component.text(T.t("die Karte in die Hand. Sonst"), GRAU),
                Component.text(T.t("wählst du es im Musterbuch."), GRAU))), ev -> musterMelden(p));
        m.set(unten + 4, items.icon("knopf_nein", Component.text(T.t("Schließen")), List.of()), ev -> p.closeInventory());
        m.set(unten + 6, items.icon("brief", Component.text(T.t("Deine offenen Meldungen"), Geldbeutel.FARBE), List.of(
                Component.text(T.t("{0} von {1}", meldungen.offenVon(p.getUniqueId()), Meldungen.OFFEN_HOECHSTENS), NamedTextColor.WHITE),
                Component.text(T.t("Ist eine erledigt, schreibt dir Mira."), GRAU))));
        if (s < seiten - 1) m.set(unten + 8, items.icon("pfeil_rechts", Component.text(T.t("Weiter")), List.of()), ev -> menue(p, s + 1));
        beutel.klang(p, "ui.seite");
        m.oeffnen(p);
    }

    /** {@code /pfote melden <Name> [was los ist]}: ohne Text geht es zur Auswahl der Gründe. */
    public void melden(Player p, String name, String text) {
        if (!aus(p)) return;
        Player online = Bukkit.getPlayerExact(name);
        OfflinePlayer o = online != null ? online : Bukkit.getOfflinePlayerIfCached(name);
        if (o == null || o.getName() == null || (online == null && !o.hasPlayedBefore())) {
            p.sendMessage(Component.text(T.t("Wer ist „{0}“? So jemanden kenne ich hier nicht.", name), NamedTextColor.RED));
            return;
        }
        Ziel z = spielerZiel(o.getUniqueId(), o.getName(), p);
        if (text == null || text.isBlank()) gruende(p, z);
        else absenden(p, z, Meldung.Grund.ANDERES, text);
    }

    private boolean aus(Player p) {
        if (aktiv) return true;
        p.sendMessage(Component.text(T.t("Melden ist auf diesem Server ausgeschaltet. Sprich das Team direkt an."), NamedTextColor.RED));
        return false;
    }

    private Ziel spielerZiel(UUID wer, String name, Player von) {
        return new Ziel(Meldung.Art.SPIELER, wer, name, -1, "", ort(von.getLocation()));
    }

    private Ziel musterZiel(Muster mu, String ort) {
        String name = mu.buch().map(b -> b.fassung().name()).filter(n -> mu.imBuch()).orElse(mu.name());
        return new Ziel(Meldung.Art.MUSTER, mu.besitzer(), mu.besitzerName(), mu.id(), name, ort);
    }

    /** Das Muster im Rahmen, auf den man schaut, sonst das in der Hand, sonst die Auswahl im Musterbuch. */
    private void musterMelden(Player p) {
        Entity e = p.getTargetEntity(6, false);
        if (e instanceof ItemFrame f) {
            Optional<Muster> mu = muster.ausItem(f.getItem());
            if (mu.isPresent()) {
                gruende(p, musterZiel(mu.get(), ort(f.getLocation())));
                return;
            }
        }
        Optional<Muster> inHand = muster.ausItem(p.getInventory().getItemInMainHand());
        if (inHand.isPresent()) {
            gruende(p, musterZiel(inHand.get(), ort(p.getLocation())));
            return;
        }
        musterWahl(p, 0);
    }

    private void musterWahl(Player p, int seite) {
        List<Muster> liste = muster.buchListe().stream().filter(mu -> !mu.besitzer().equals(p.getUniqueId())).toList();
        int seiten = Math.max(1, Math.ceilDiv(liste.size(), Liste.JE_SEITE));
        int s = Math.clamp(seite, 0, seiten - 1);
        Liste l = Liste.von(liste.size());
        int unten = l.unten();
        Menue m = new Menue(l.reihen(), T.t("Welches Muster?{0}", (seiten > 1 ? " (" + (s + 1) + "/" + seiten + ")" : "")), null);
        if (l.kopf()) m.set(Liste.KOPF, items.icon("musterbuch", Component.text(T.t("Musterbuch"), Geldbeutel.FARBE), List.of()));
        for (int i = 0; i < Liste.JE_SEITE && s * Liste.JE_SEITE + i < liste.size(); i++) {
            Muster mu = liste.get(s * Liste.JE_SEITE + i);
            Ziel z = musterZiel(mu, "");
            m.set(l.feld(i), items.icon("muster", Component.text(z.musterName(), Geldbeutel.FARBE), List.of(
                    Component.text(T.t("von {0}", mu.besitzerName()), GRAU), Component.text(T.t("Klick: melden"), GRAU))), ev -> gruende(p, z));
        }
        if (liste.isEmpty()) {
            m.set(Liste.HINWEIS, items.icon("unbekannt", Component.text(T.t("Im Musterbuch ist nichts zum Melden"), GRAU), List.of(
                    Component.text(T.t("Ein Muster im Rahmen meldest du, indem"), GRAU),
                    Component.text(T.t("du beim Befehl auf den Rahmen schaust."), GRAU))));
        }
        if (s > 0) m.set(unten, items.icon("pfeil_links", Component.text(T.t("Seite zurück")), List.of()), ev -> musterWahl(p, s - 1));
        m.set(unten + 4, items.icon("pfeil_links", Component.text(T.t("Zurück")), List.of()), ev -> menue(p, 0));
        if (s < seiten - 1) m.set(unten + 8, items.icon("pfeil_rechts", Component.text(T.t("Weiter")), List.of()), ev -> musterWahl(p, s + 1));
        beutel.klang(p, "ui.seite");
        m.oeffnen(p);
    }

    private void gruende(Player p, Ziel z) {
        if (z.wer().equals(p.getUniqueId())) {
            fehler(p, z.art() == Meldung.Art.MUSTER ? T.t("Das ist dein eigenes Muster.") : T.t("Dich selbst kannst du nicht melden."));
            return;
        }
        Menue m = new Menue(3, T.t("Melden: {0}", z.kurz()), null);
        List<Component> lore = new ArrayList<>();
        if (z.art() == Meldung.Art.MUSTER) lore.add(Component.text(T.t("Muster von {0}", z.name()), GRAU));
        lore.add(Component.text(T.t("Was ist los?"), NamedTextColor.WHITE));
        m.set(SYMBOL, 4, z.art() == Meldung.Art.MUSTER
                ? items.icon("muster", Component.text(z.kurz(), Geldbeutel.FARBE), lore)
                : kopf(z.wer(), Component.text(z.name(), NamedTextColor.WHITE), lore));
        List<Meldung.Grund> gruende = Meldung.Grund.fuer(z.art());
        for (int i = 0; i < gruende.size(); i++) {
            Meldung.Grund g = gruende.get(i);
            m.set(WAHL, 10 + 2 * i, items.icon(g.symbol(), Component.text(g.text(), NamedTextColor.WHITE),
                    List.of(Component.text(T.t("Klick: abschicken"), GRAU))), ev -> absenden(p, z, g, ""));
        }
        m.set(22, items.icon("knopf_nein", Component.text(T.t("Doch nicht")), List.of()), ev -> p.closeInventory());
        beutel.klang(p, "ui.auswahl");
        m.oeffnen(p);
    }

    private void absenden(Player p, Ziel z, Meldung.Grund grund, String text) {
        p.closeInventory();
        switch (meldungen.pruefen(p.getUniqueId(), z.art(), z.wer(), z.muster())) {
            case SELBST -> fehler(p, z.art() == Meldung.Art.MUSTER ? T.t("Das ist dein eigenes Muster.") : T.t("Dich selbst kannst du nicht melden."));
            case DOPPELT -> fehler(p, T.t("Das hast du schon gemeldet. Das Team schaut es sich an."));
            case ZU_VIELE -> fehler(p, T.t("Du hast schon {0} offene Meldungen. Warte, bis das Team sie angesehen hat.", Meldungen.OFFEN_HOECHSTENS));
            case OK -> {
                Meldung m = meldungen.melden(p.getUniqueId(), p.getName(), z.art(), z.wer(), z.name(), z.muster(),
                        z.musterName(), grund, text, z.ort(), Instant.now());
                meldungen.speichern();
                beutel.klang(p, "ui.kaufen");
                p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(
                        T.t("Danke! Deine Meldung ist beim Team. Wenn sie erledigt ist, schreibt dir Mira."), SANFT)));
                log.info(T.t("Meldung #{0}: {1} meldet {2} ({3}{4}).", m.id(), m.vonName(), m.worum(), m.grund().text(), (m.text().isEmpty() ? "" : ": " + m.text())));
                Component hinweis = Component.text(T.t("✿ Neue Meldung #{0}: ", m.id()), AKZENT)
                        .append(Component.text(T.t("{0} meldet {1} ({2}). ", m.vonName(), m.worum(), m.grund().text()), SANFT))
                        .append(ansehen());
                for (Player a : Bukkit.getOnlinePlayers()) {
                    if (a.hasPermission(ADMIN)) a.sendMessage(hinweis);
                }
            }
        }
    }

    private void fehler(Player p, String text) {
        p.closeInventory();
        beutel.klang(p, "ui.fehler");
        beutel.toast(p, text);
    }

    // ---- Team ------------------------------------------------------------------------------------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (!p.hasPermission(ADMIN)) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            int n = meldungen.offen().size();
            if (n == 0 || !p.isOnline()) return;
            p.sendMessage(Component.text("✿ " + (n == 1 ? T.t("Eine offene Meldung. ") : T.t("{0} offene Meldungen. ", n)), AKZENT)
                    .append(ansehen()));
        }, 60L);
    }

    private static Component ansehen() {
        return Component.text(T.t("[ansehen]"), AKZENT, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.runCommand(T.t("/pfote meldungen")))
                .hoverEvent(HoverEvent.showText(Component.text(T.t("/pfote meldungen"))));
    }

    /** Die Übersicht für Admins: offene Meldungen (neueste zuerst) oder die zuletzt erledigten. */
    public void uebersicht(Player a, boolean erledigte, int seite) {
        List<Meldung> liste = erledigte ? meldungen.erledigte() : meldungen.offen();
        int seiten = Math.max(1, Math.ceilDiv(liste.size(), Liste.JE_SEITE));
        int s = Math.clamp(seite, 0, seiten - 1);
        Liste l = Liste.von(liste.size());
        int unten = l.unten();
        Menue m = new Menue(l.reihen(), (erledigte ? T.t("Erledigte Meldungen") : T.t("Offene Meldungen"))
                + (seiten > 1 ? " (" + (s + 1) + "/" + seiten + ")" : ""), null);
        if (l.kopf()) m.set(Liste.KOPF, items.icon("melden", Component.text(erledigte ? T.t("Erledigte Meldungen") : T.t("Offene Meldungen"), AKZENT), List.of()));
        for (int i = 0; i < Liste.JE_SEITE && s * Liste.JE_SEITE + i < liste.size(); i++) {
            Meldung mel = liste.get(s * Liste.JE_SEITE + i);
            m.set(l.feld(i), symbol(mel, true), ev -> optionen(a, mel));
        }
        if (liste.isEmpty()) {
            m.set(Liste.HINWEIS, items.icon("knopf_ok", Component.text(erledigte ? T.t("Noch nichts erledigt") : T.t("Alles ruhig"), Geldbeutel.FARBE),
                    List.of(Component.text(erledigte ? T.t("Hier stehen später die erledigten.") : T.t("Keine offenen Meldungen."), GRAU))));
        }
        if (s > 0) m.set(unten, items.icon("pfeil_links", Component.text(T.t("Seite zurück")), List.of()), ev -> uebersicht(a, erledigte, s - 1));
        m.set(unten + 3, items.icon(erledigte ? "melden" : "knopf_ok", Component.text(erledigte ? T.t("Offene ansehen") : T.t("Erledigte ansehen"),
                Geldbeutel.FARBE), List.of(Component.text(erledigte ? T.t("{0} offen", meldungen.offen().size())
                : T.t("Die letzten {0} bleiben gespeichert.", Meldungen.ERLEDIGTE_BEHALTEN), GRAU))), ev -> uebersicht(a, !erledigte, 0));
        m.set(unten + 5, items.icon("knopf_nein", Component.text(T.t("Schließen")), List.of()), ev -> a.closeInventory());
        if (s < seiten - 1) m.set(unten + 8, items.icon("pfeil_rechts", Component.text(T.t("Weiter")), List.of()), ev -> uebersicht(a, erledigte, s + 1));
        beutel.klang(a, "ui.seite");
        m.oeffnen(a);
    }

    private void optionen(Player a, Meldung mel) {
        Menue m = new Menue(3, T.t("Meldung #{0}", mel.id()), null);
        m.set(SYMBOL, 4, symbol(mel, false));
        Optional<Location> ort = ort(mel.ort());
        if (ort.isPresent()) {
            m.set(WAHL, 10, items.icon("fahrkarte", Component.text(T.t("Hinreisen"), Geldbeutel.FARBE), List.of(
                    Component.text(T.t("Dorthin, wo gemeldet wurde:"), GRAU), Component.text(mel.ort(), GRAU))), ev -> {
                a.closeInventory();
                a.teleport(ort.get());
            });
        }
        if (mel.art() == Meldung.Art.SPIELER) {
            Player ziel = Bukkit.getPlayer(mel.ziel());
            if (ziel != null) {
                m.set(WAHL, 12, kopf(mel.ziel(), Component.text(T.t("Zu {0} reisen", ziel.getName()), Geldbeutel.FARBE),
                        List.of(zeile(T.t("Gerade online."), GRAU))), ev -> {
                    a.closeInventory();
                    if (ziel.isOnline()) a.teleport(ziel);
                });
            }
        } else if (muster.muster(mel.muster()).isPresent()) {
            m.set(WAHL, 12, items.icon("muster", Component.text(T.t("Vorschau-Karte"), Geldbeutel.FARBE), List.of(
                    Component.text(T.t("Eine Karte ins Inventar, zum Ansehen."), GRAU))), ev -> muster.vorschau(mel.muster())
                    .ifPresent(karte -> a.getInventory().addItem(karte).values()
                            .forEach(rest -> a.getWorld().dropItemNaturally(a.getLocation(), rest))));
            m.set(WAHL, 14, items.icon("papierkorb", Component.text(T.t("Muster entfernen"), NamedTextColor.RED), List.of(
                    Component.text(T.t("Löscht es ganz, auch im Musterbuch."), GRAU),
                    Component.text(T.t("Alle Karten davon werden leer."), GRAU),
                    Component.text(T.t("Fragt noch einmal nach."), GRAU))), ev -> entfernenFragen(a, mel));
        } else {
            m.set(SYMBOL, 12, items.icon("unbekannt", Component.text(T.t("Das Muster gibt es nicht mehr"), GRAU), List.of()));
        }
        if (mel.offen()) {
            m.set(16, items.icon("knopf_ok", Component.text(T.t("Erledigt"), NamedTextColor.GREEN), List.of(
                    Component.text(T.t("Mira bedankt sich per Brief"), GRAU),
                    Component.text(T.t("bei {0}.", mel.vonName()), GRAU))), ev -> {
                erledigen(mel, a.getName());
                uebersicht(a, false, 0);
            });
        }
        m.set(22, items.icon("pfeil_links", Component.text(T.t("Zurück")), List.of()), ev -> uebersicht(a, !mel.offen(), 0));
        beutel.klang(a, "ui.auswahl");
        m.oeffnen(a);
    }

    private void entfernenFragen(Player a, Meldung mel) {
        Menue m = new Menue(3, T.t("Muster entfernen: {0}", mel.musterName()), null);
        m.set(SYMBOL, 4, symbol(mel, false));
        m.set(11, items.icon("knopf_ok", Component.text(T.t("Ja, entfernen"), NamedTextColor.RED), List.of(
                Component.text(T.t("Sasha schreibt {0} einen Brief.", mel.zielName()), GRAU),
                Component.text(T.t("Alle Meldungen dazu sind dann erledigt."), GRAU))), ev -> {
            if (muster.entfernen(mel.muster(), a.getName())) {
                for (Meldung andere : meldungen.offenZuMuster(mel.muster())) erledigen(andere, a.getName());
                a.sendMessage(Component.text(T.t("✿ Muster #{0} ist entfernt.", mel.muster()), AKZENT));
            }
            uebersicht(a, false, 0);
        });
        m.set(15, items.icon("knopf_nein", Component.text(T.t("Lieber nicht")), List.of()), ev -> optionen(a, mel));
        beutel.klang(a, "ui.auswahl");
        m.oeffnen(a);
    }

    /** Für die Konsole: offene Meldungen als Text. */
    public void liste(CommandSender s) {
        List<Meldung> offen = meldungen.offen();
        s.sendMessage(Component.text(T.t("✿ {0} offene Meldungen.", offen.size()), AKZENT));
        for (Meldung m : offen) {
            s.sendMessage(Component.text(T.t("  #{0} {1}: {2} meldet {3} ({4}{5}){6}", m.id(), Formate.datumZeit(m.zeit().atZone(zone)), m.vonName(), m.worum(), m.grund().text(), (m.text().isEmpty() ? "" : ": " + m.text()), (m.ort().isEmpty() ? "" : T.t(" bei {0}", m.ort()))), NamedTextColor.WHITE));
        }
        if (!offen.isEmpty()) s.sendMessage(Component.text(T.t("  Erledigen: /pfote meldungen erledigt <Nummer>"), GRAU));
    }

    /** @return false, wenn es die Meldung nicht gibt oder sie schon erledigt ist */
    public boolean erledigen(int id, String von) {
        Optional<Meldung> m = meldungen.meldung(id);
        return m.isPresent() && erledigen(m.get(), von);
    }

    private boolean erledigen(Meldung mel, String von) {
        if (!meldungen.erledigen(mel.id(), von, Instant.now())) return false;
        meldungen.speichern();
        log.info(T.t("Meldung #{0} erledigt ({1}).", mel.id(), von));
        boolean brief = post.figurBrief(mel.von(), mel.vonName(), "mira", DANKE, Map.of());
        Player p = Bukkit.getPlayer(mel.von());
        if (!brief && p != null) {
            p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(
                    T.t("Danke für deine Meldung! Das Team hat sie sich angesehen."), SANFT)));
        }
        return true;
    }

    // ---- Bausteine -------------------------------------------------------------------------------

    private ItemStack symbol(Meldung mel, boolean klick) {
        List<Component> lore = new ArrayList<>();
        lore.add(zeile(Formate.datumZeit(mel.zeit().atZone(zone)), GRAU));
        lore.add(zeile(T.t("gemeldet von {0}", mel.vonName()), NamedTextColor.WHITE));
        if (mel.art() == Meldung.Art.MUSTER) lore.add(zeile(T.t("Muster #{0} von {1}", mel.muster(), mel.zielName()), GRAU));
        lore.add(zeile(mel.grund().text(), Geldbeutel.FARBE));
        for (String z : umbrechen(mel.text().isEmpty() ? "" : T.t("„{0}“", mel.text()), ZEILE)) lore.add(zeile(z, NamedTextColor.WHITE));
        if (!mel.ort().isEmpty()) lore.add(zeile(T.t("Ort: {0}", mel.ort()), GRAU));
        mel.erledigt().ifPresent(t -> lore.add(zeile(T.t("Erledigt von {0}, {1}", mel.erledigtVon(), Formate.datumZeit(t.atZone(zone))), NamedTextColor.GREEN)));
        if (klick) lore.add(zeile(T.t("Klick: Optionen"), Geldbeutel.FARBE));
        Component name = Component.text("#" + mel.id() + " " + (mel.art() == Meldung.Art.MUSTER ? T.t("„{0}“", mel.musterName())
                : mel.zielName()), mel.offen() ? AKZENT : GRAU);
        return mel.art() == Meldung.Art.MUSTER ? items.icon("muster", name, lore) : kopf(mel.ziel(), name, lore);
    }

    private static ItemStack kopf(UUID wer, Component name, List<Component> lore) {
        ItemStack kopf = new ItemStack(Material.PLAYER_HEAD);
        kopf.editMeta(SkullMeta.class, m -> {
            m.setOwningPlayer(Bukkit.getOfflinePlayer(wer));
            m.displayName(name.decoration(TextDecoration.ITALIC, false));
            m.lore(lore.stream().map(c -> c.decoration(TextDecoration.ITALIC, false)).toList());
        });
        return kopf;
    }

    private static Component zeile(String text, TextColor farbe) {
        return Component.text(text, farbe).decoration(TextDecoration.ITALIC, false);
    }

    /** Ein Ort als „welt x y z“ (ganze Blöcke). */
    static String ort(Location l) {
        return l.getWorld() == null ? "" : l.getWorld().getName() + " " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ();
    }

    /** Liest „welt x y z“ (der Weltname darf Leerzeichen haben); leer, wenn die Welt nicht geladen ist. */
    static Optional<Location> ort(String text) {
        Optional<String[]> teile = ortTeile(text);
        if (teile.isEmpty()) return Optional.empty();
        World w = Bukkit.getWorld(teile.get()[0]);
        if (w == null) return Optional.empty();
        return Optional.of(new Location(w, Integer.parseInt(teile.get()[1]) + 0.5, Integer.parseInt(teile.get()[2]),
                Integer.parseInt(teile.get()[3]) + 0.5));
    }

    /** „welt x y z“ zerlegt in Welt, x, y, z; leer, wenn es so nicht aussieht. */
    static Optional<String[]> ortTeile(String text) {
        if (text == null) return Optional.empty();
        String[] t = text.strip().split(" ");
        if (t.length < 4) return Optional.empty();
        for (int i = t.length - 3; i < t.length; i++) {
            if (!t[i].matches("-?\\d{1,8}")) return Optional.empty();
        }
        String welt = String.join(" ", java.util.Arrays.copyOf(t, t.length - 3));
        return welt.isBlank() ? Optional.empty() : Optional.of(new String[]{welt, t[t.length - 3], t[t.length - 2], t[t.length - 1]});
    }

    /** Bricht Text an Leerzeichen in Zeilen von höchstens {@code breite} Zeichen um (lange Wörter werden geteilt). */
    static List<String> umbrechen(String text, int breite) {
        List<String> zeilen = new ArrayList<>();
        if (text == null || text.isBlank()) return zeilen;
        StringBuilder z = new StringBuilder();
        for (String wort : text.strip().split("\\s+")) {
            while (wort.length() > breite) {
                if (!z.isEmpty()) {
                    zeilen.add(z.toString());
                    z.setLength(0);
                }
                zeilen.add(wort.substring(0, breite));
                wort = wort.substring(breite);
            }
            if (z.isEmpty()) z.append(wort);
            else if (z.length() + 1 + wort.length() <= breite) z.append(' ').append(wort);
            else {
                zeilen.add(z.toString());
                z.setLength(0);
                z.append(wort);
            }
        }
        if (!z.isEmpty()) zeilen.add(z.toString());
        return zeilen;
    }
}
