package dev.pfotenhain.muster;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.gui.Liste;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.Beschriftung;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.post.PostService;
import dev.pfotenhain.web.Webserver;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import static dev.pfotenhain.gui.Feldart.WAHL;

/**
 * Sashas Muster-Atelier: Muster zeichnen im Browser (Einmal-Code, {@link MusterWeb}), drucken als
 * Karte für Rahmen, teilen über das Musterbuch. Geteilte Muster prüfen erst Admins (Prüfliste im
 * Browser oder {@code /pfote muster}). Gedruckte Karten zeigen immer die aktuelle Fassung: eigene
 * Drucke die eigene, Drucke aus dem Musterbuch die freigegebene. Wird ein Muster gelöscht oder von
 * Admins entfernt, werden seine Karten leer.
 */
public final class MusterService implements MusterWeb.Werkstatt, Runnable {

    /** Einstellungen aus config.yml (muster.*). */
    public record Einstellungen(boolean aktiv, int hoechstens, int minuten, long druckpreis) {
        public Einstellungen {
            hoechstens = Math.clamp(hoechstens, 1, 28);
            minuten = Math.clamp(minuten, 5, 24 * 60);
            druckpreis = Math.max(0, druckpreis);
        }
    }

    public static final String CODE = "sasha.muster.code";
    public static final String AUS = "sasha.muster.aus";
    public static final String VOLL = "sasha.muster.voll";
    static final String ORDNER = "muster";
    private static final UUID KONSOLE = new UUID(0, 0);
    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final TextColor GRAU = TextColor.color(0xA89A86);
    private static final TextColor ROSA = TextColor.color(0xE88AA2);
    private static final JsonArray FARBEN = farben();

    private final Plugin plugin;
    private final Logger log;
    private final Einstellungen e;
    private final Webserver web;
    private final ItemFactory items;
    private final DialogEngine dialogs;
    private final Geldbeutel beutel;
    private final PostService post;
    private final ZoneId zone;
    private final MusterAblage ablage;
    private final Codes codes;
    private final Map<Integer, Muster> muster;
    private final Map<Integer, Leinwand> leinwaende = new HashMap<>();
    private final Set<String> gemeldet = new HashSet<>();
    private BiConsumer<Player, Muster> melden;
    private final NamespacedKey keyMuster;
    private final NamespacedKey keyBuch;
    private int naechste;
    private boolean bereit;

    public MusterService(Plugin plugin, Einstellungen e, Webserver web, ItemFactory items, DialogEngine dialogs,
                         Geldbeutel beutel, PostService post, ZoneId zone) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.e = e;
        this.web = web;
        this.items = items;
        this.dialogs = dialogs;
        this.beutel = beutel;
        this.post = post;
        this.zone = zone;
        this.ablage = new MusterAblage(new File(plugin.getDataFolder(), ORDNER), log);
        this.codes = new Codes(new SecureRandom(), Duration.ofMinutes(e.minuten()));
        this.muster = ablage.laden();
        this.naechste = ablage.naechste(muster);
        this.keyMuster = new NamespacedKey(plugin, "muster");
        this.keyBuch = new NamespacedKey(plugin, "muster_buch");
    }

    /** Karten bemalen und, wenn eingeschaltet, die Leinwand auf dem Webserver einhängen. */
    public void start() {
        int n = 0;
        for (Muster m : muster.values()) {
            int id = m.id();
            if (m.karte >= 0 && anbringen(m.karte, () -> eigenePunkte(id))) n++;
            if (m.buch != null && m.buch.karte >= 0 && anbringen(m.buch.karte, () -> buchPunkte(id))) n++;
        }
        if (n > 0) log.info(T.t("Muster, bemalte Karten: {0}.", n));
        if (!e.aktiv()) {
            log.info(T.t("Muster-Designer ist in config.yml ausgeschaltet (muster.aktiv)."));
            return;
        }
        web.kontext(MusterWeb.PFAD, new MusterWeb(this, this::aufHauptThread, System::currentTimeMillis));
        bereit = web.starten();
        if (bereit) log.info(T.t("Sashas Muster-Leinwand: {0}", adresse()));
    }

    public void stop() {
        for (Map.Entry<Integer, Leinwand> l : leinwaende.entrySet()) {
            MapView v = Bukkit.getMap(l.getKey());
            if (v != null) v.removeRenderer(l.getValue());
        }
        leinwaende.clear();
        bereit = false;
    }

    /** Läuft die Leinwand im Browser? */
    public boolean bereit() {
        return bereit;
    }

    /** Abgelaufene Codes wegräumen (Timer). */
    @Override
    public void run() {
        codes.aufraeumen(Instant.now());
        gemeldet.removeIf(c -> codes.finden(c, Instant.now()).isEmpty());
    }

    private String adresse() {
        return web.adresse() + MusterWeb.PFAD + "/";
    }

    // ---- Dialog ----------------------------------------------------------------------------------

    public Map<String, String> platzhalter(Player p) {
        return Map.of("muster_preis", Eicheln.format(e.druckpreis()), "muster_hoechstens", String.valueOf(e.hoechstens()),
                "muster_minuten", String.valueOf(e.minuten()));
    }

    /** Dialog-Aktionen muster:neu, muster:meine und muster:buch. */
    public void aktion(Player p, String arg) {
        String was = arg.isBlank() ? "" : arg.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        platzhalter(p).forEach((k, v) -> dialogs.setVar(p, k, v));
        switch (was) {
            case "neu" -> {
                if (!bereit) {
                    dialogs.redirect(p, AUS);
                } else if (eigene(p.getUniqueId()).size() >= e.hoechstens()) {
                    dialogs.redirect(p, VOLL);
                } else {
                    Codes.Code c = codes.neu(p.getUniqueId(), p.getName(), Codes.NEU, Instant.now());
                    dialogs.setVar(p, "muster_code", c.wert());
                    link(p, c, null);
                    dialogs.redirect(p, CODE);
                }
            }
            case "meine", "buch" -> {
                dialogs.end(p, true);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!p.isOnline()) return;
                    if (was.equals("meine")) meine(p);
                    else buch(p, 0);
                });
            }
            default -> log.warning(T.t("Dialog-Aktion muster: unbekannt: {0}", arg));
        }
    }

    private void link(Player p, Codes.Code c, Muster m) {
        String adresse = adresse();
        Component link = Component.text(adresse, AKZENT, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.openUrl(adresse + "#" + c.wert()))
                .hoverEvent(HoverEvent.showText(Component.text(T.t("Im Browser öffnen"))));
        p.sendMessage(Component.text("✿ ", AKZENT)
                .append(Component.text(m == null ? T.t("Sashas Leinwand: ") : T.t("„{0}“ bearbeiten: ", m.name()), SANFT))
                .append(link));
        p.sendMessage(Component.text(T.t("   Code: "), SANFT)
                .append(Component.text(c.wert(), NamedTextColor.WHITE, TextDecoration.BOLD))
                .append(Component.text(T.t(" · gilt {0} Minuten nach dem letzten Speichern", e.minuten()), GRAU)));
    }

    // ---- Menüs -----------------------------------------------------------------------------------

    /** Die eigenen Muster: drucken, bearbeiten, teilen, löschen. */
    public void meine(Player p) {
        List<Muster> eigene = eigene(p.getUniqueId());
        int reihen = (e.hoechstens() + 6) / 7;
        Menue m = new Menue(Math.min(6, reihen + 3), T.t("Meine Muster"), "sasha");
        for (int r = 0; r < reihen; r++) m.mulden(9 * (1 + r) + 1, 9 * (1 + r) + Math.min(7, e.hoechstens() - 7 * r));
        m.set(4, items.icon("musterheft", Component.text(T.t("Dein Musterheft"), Geldbeutel.FARBE), List.of(
                Component.text(T.t("{0} von {1} Mustern", eigene.size(), e.hoechstens()), NamedTextColor.WHITE),
                Component.text(T.t("Klick auf ein Muster: drucken,"), GRAU),
                Component.text(T.t("bearbeiten, teilen oder löschen."), GRAU))));
        for (int i = 0; i < Math.min(eigene.size(), 7 * reihen); i++) {
            Muster mu = eigene.get(i);
            m.set(9 * (1 + i / 7) + 1 + i % 7, symbol(mu, List.of(Component.text(T.t("Klick: Optionen"), Geldbeutel.FARBE))),
                    ev -> optionen(p, mu));
        }
        int unten = 9 * (m.reihen() - 1);
        geldbeutel(p, m, unten);
        if (bereit) {
            m.set(WAHL, unten + 3, items.icon("staffelei", Component.text(T.t("Neues Muster"), NamedTextColor.GREEN), List.of(
                    Component.text(T.t("Sasha gibt dir einen Code"), GRAU),
                    Component.text(T.t("für die Leinwand im Browser."), GRAU))), ev -> neu(p));
        }
        m.set(WAHL, unten + 5, items.icon("musterbuch", Component.text(T.t("Musterbuch"), Geldbeutel.FARBE), List.of(
                Component.text(T.t("Geteilte Muster von allen"), GRAU),
                Component.text(T.t("zum Nachdrucken."), GRAU))), ev -> buch(p, 0));
        m.set(unten + 8, items.icon("knopf_nein", Component.text(T.t("Schließen")), List.of()), ev -> p.closeInventory());
        beutel.klang(p, "ui.seite");
        m.oeffnen(p);
    }

    private void neu(Player p) {
        p.closeInventory();
        if (!bereit) {
            beutel.toast(p, T.t("Sashas Leinwand ist gerade eingepackt."));
            return;
        }
        if (eigene(p.getUniqueId()).size() >= e.hoechstens()) {
            beutel.klang(p, "ui.fehler");
            beutel.toast(p, T.t("Dein Musterheft ist voll. Lösch erst ein Muster."));
            return;
        }
        link(p, codes.neu(p.getUniqueId(), p.getName(), Codes.NEU, Instant.now()), null);
    }

    private void optionen(Player p, Muster mu) {
        if (!muster.containsKey(mu.id())) {
            meine(p);
            return;
        }
        Menue m = new Menue(3, T.t("Muster: {0}", mu.name()), "sasha");
        m.set(4, symbol(mu, List.of()));
        m.set(WAHL, 10, items.icon("muster", Component.text(T.t("Drucken"), NamedTextColor.GREEN), List.of(
                Component.text(T.t("Eine Karte für einen Rahmen,"), GRAU),
                Component.text(T.t("an der Wand oder auf dem Boden."), GRAU),
                Component.text(T.t("Kostet {0}.", Eicheln.text(e.druckpreis())), Geldbeutel.FARBE))), ev -> drucken(p, mu, false));
        if (bereit) {
            m.set(WAHL, 12, items.icon("staffelei", Component.text(T.t("Bearbeiten")), List.of(
                    Component.text(T.t("Sasha gibt dir einen Code"), GRAU),
                    Component.text(T.t("für die Leinwand im Browser."), GRAU),
                    Component.text(T.t("Gedruckte Karten ändern sich mit."), GRAU))), ev -> {
                p.closeInventory();
                link(p, codes.neu(p.getUniqueId(), p.getName(), mu.id(), Instant.now()), mu);
            });
        }
        if (mu.wartet()) {
            m.set(14, items.icon("musterbuch", Component.text(T.t("Wartet auf Prüfung"), GRAU), List.of(
                    Component.text(T.t("Ist es freigegeben, steht es"), GRAU),
                    Component.text(T.t("im Musterbuch. Sasha schreibt dir."), GRAU))));
        } else if (mu.kannTeilen()) {
            m.set(WAHL, 14, items.icon("musterbuch", Component.text(mu.buchAelter() ? T.t("Neue Fassung teilen") : T.t("Teilen"),
                    Geldbeutel.FARBE), List.of(
                    Component.text(T.t("Nach einer kurzen Prüfung steht es"), GRAU),
                    Component.text(T.t("im Musterbuch, für alle zum Drucken."), GRAU))), ev -> teilen(p, mu));
        } else {
            m.set(14, items.icon("musterbuch", Component.text(T.t("Im Musterbuch"), Geldbeutel.FARBE), List.of(
                    Component.text(mu.buch().map(b -> T.t("{0}× gedruckt", b.drucke())).orElse(""), GRAU))));
        }
        if (mu.geteilt()) {
            m.set(22, items.icon("knopf_nein", Component.text(T.t("Nicht mehr teilen")), List.of(
                    Component.text(T.t("Es verschwindet aus dem Musterbuch."), GRAU),
                    Component.text(T.t("Schon Gedrucktes bleibt, wie es ist."), GRAU))), ev -> {
                if (mu.nichtMehrTeilen()) ablage.speichern(mu);
                beutel.klang(p, "ui.seite");
                optionen(p, mu);
            });
        }
        m.set(WAHL, 16, items.icon("papierkorb", Component.text(T.t("Löschen"), NamedTextColor.RED), List.of(
                Component.text(T.t("Fragt noch einmal nach."), GRAU))), ev -> loeschenFragen(p, mu));
        geldbeutel(p, m, 18);
        m.set(26, items.icon("pfeil_links", Component.text(T.t("Zurück")), List.of()), ev -> meine(p));
        beutel.klang(p, "ui.auswahl");
        m.oeffnen(p);
    }

    private void teilen(Player p, Muster mu) {
        if (!mu.teilen(Instant.now())) return;
        ablage.speichern(mu);
        beutel.klang(p, "ui.kaufen");
        beutel.toast(p, T.t("„{0}“ wartet jetzt auf die Prüfung. Danach steht es im Musterbuch.", mu.name()));
        Component hinweis = Component.text(T.t("✿ Neues Muster zur Prüfung: „{0}“ von {1}. ", mu.name(), mu.besitzerName()), AKZENT)
                .append(Component.text(T.t("/pfote muster pruefen"), SANFT, TextDecoration.UNDERLINED)
                        .clickEvent(ClickEvent.runCommand(T.t("/pfote muster pruefen"))));
        for (Player a : Bukkit.getOnlinePlayers()) {
            if (a.hasPermission("pfotenhain.admin")) a.sendMessage(hinweis);
        }
        optionen(p, mu);
    }

    private void loeschenFragen(Player p, Muster mu) {
        Menue m = new Menue(3, T.t("Löschen: {0}", mu.name()), "sasha");
        m.set(13, symbol(mu, List.of()));
        List<Component> warnung = new ArrayList<>(List.of(Component.text(T.t("Gedruckte Karten davon werden leer."), GRAU)));
        if (mu.buch().isPresent()) warnung.add(Component.text(T.t("Auch die aus dem Musterbuch."), GRAU));
        m.set(11, items.icon("knopf_ok", Component.text(T.t("Ja, löschen"), NamedTextColor.RED), warnung), ev -> {
            loeschen(mu);
            beutel.klang(p, "ui.seite");
            beutel.toast(p, T.t("„{0}“ ist gelöscht.", mu.name()));
            meine(p);
        });
        m.set(15, items.icon("knopf_nein", Component.text(T.t("Lieber nicht")), List.of()), ev -> optionen(p, mu));
        beutel.klang(p, "ui.auswahl");
        m.oeffnen(p);
    }

    /** Was ein Rechtsklick im Musterbuch tut (Melden); null = nichts. */
    public void beimMelden(BiConsumer<Player, Muster> melden) {
        this.melden = melden;
    }

    /** Die Muster im Musterbuch, neueste zuerst. */
    public List<Muster> buchListe() {
        return muster.values().stream().filter(Muster::imBuch)
                .sorted(Comparator.comparing((Muster mu) -> mu.buch.fassung.zeit()).reversed()).toList();
    }

    /** Das Muster auf einer gedruckten Karte (eigene, aus dem Buch oder Vorschau). */
    public Optional<Muster> ausItem(ItemStack st) {
        if (st == null || st.getType() != Material.FILLED_MAP || !st.hasItemMeta()) return Optional.empty();
        Integer id = st.getItemMeta().getPersistentDataContainer().get(keyMuster, PersistentDataType.INTEGER);
        return id == null ? Optional.empty() : muster(id);
    }

    /** Das Musterbuch: freigegebene Muster aller, neueste zuerst. */
    public void buch(Player p, int seite) {
        List<Muster> liste = buchListe();
        int seiten = Math.max(1, Math.ceilDiv(liste.size(), Liste.JE_SEITE));
        int s = Math.clamp(seite, 0, seiten - 1);
        Liste l = Liste.von(liste.size());
        int unten = l.unten();
        Menue m = new Menue(l.reihen(), T.t("Musterbuch{0}", (seiten > 1 ? " (" + (s + 1) + "/" + seiten + ")" : "")), "sasha");
        if (l.kopf()) m.set(Liste.KOPF, items.icon("musterbuch", Component.text(T.t("Musterbuch"), Geldbeutel.FARBE), List.of()));
        for (int i = 0; i < Liste.JE_SEITE && s * Liste.JE_SEITE + i < liste.size(); i++) {
            Muster mu = liste.get(s * Liste.JE_SEITE + i);
            Muster.Buch b = mu.buch;
            List<Component> lore = new ArrayList<>(List.of(
                    Component.text(T.t("von {0}", mu.besitzerName()), GRAU),
                    Component.text(T.t("{0}× gedruckt", b.drucke), GRAU),
                    Component.text(T.t("Klick: drucken für {0}", Eicheln.text(e.druckpreis())), Geldbeutel.FARBE)));
            if (melden != null && !mu.besitzer().equals(p.getUniqueId())) lore.add(Component.text(T.t("Rechtsklick: melden"), GRAU));
            m.set(l.feld(i), items.icon("muster", Component.text(b.fassung.name(), Geldbeutel.FARBE), lore), ev -> {
                if (ev.isRightClick() && melden != null && !mu.besitzer().equals(p.getUniqueId())) melden.accept(p, mu);
                else drucken(p, mu, true);
            });
        }
        if (liste.isEmpty()) {
            m.set(Liste.HINWEIS, items.icon("unbekannt", Component.text(T.t("Noch leer"), GRAU), List.of(
                    Component.text(T.t("Teile ein Muster bei Sasha,"), GRAU),
                    Component.text(T.t("dann steht es bald hier."), GRAU))));
        }
        if (s > 0) m.set(unten, items.icon("pfeil_links", Component.text(T.t("Seite zurück")), List.of()), ev -> buch(p, s - 1));
        geldbeutel(p, m, unten + 2);
        m.set(unten + 4, items.icon("musterheft", Component.text(T.t("Meine Muster")), List.of()), ev -> meine(p));
        m.set(unten + 6, items.icon("knopf_nein", Component.text(T.t("Schließen")), List.of()), ev -> p.closeInventory());
        if (s < seiten - 1) m.set(unten + 8, items.icon("pfeil_rechts", Component.text(T.t("Weiter")), List.of()), ev -> buch(p, s + 1));
        beutel.klang(p, "ui.seite");
        m.oeffnen(p);
    }

    private ItemStack symbol(Muster mu, List<Component> extra) {
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(mu.status(), mu.geteilt() ? ROSA : GRAU));
        lore.add(Component.text(T.t("Seit {0}", Formate.datum(mu.erstellt().atZone(zone))), GRAU));
        lore.addAll(extra);
        return items.icon("muster", Component.text(mu.name(), Geldbeutel.FARBE), lore);
    }

    private void geldbeutel(Player p, Menue m, int slot) {
        m.set(slot, items.icon("eichelbeutel", Component.text(T.t("Dein Geldbeutel"), Geldbeutel.FARBE),
                List.of(Component.text(Eicheln.text(beutel.stand(p)), NamedTextColor.WHITE))));
    }

    // ---- Drucken und Karten ----------------------------------------------------------------------

    private void drucken(Player p, Muster mu, boolean ausBuch) {
        if (!muster.containsKey(mu.id()) || (ausBuch && !mu.imBuch())) {
            beutel.klang(p, "ui.fehler");
            beutel.toast(p, T.t("Dieses Muster gibt es so nicht mehr."));
            return;
        }
        long preis = e.druckpreis();
        if (beutel.stand(p) < preis) {
            beutel.klang(p, "ui.fehler");
            beutel.toast(p, T.t("Dafür reichen deine Eicheln nicht. Es fehlen {0}.", Eicheln.text(preis - beutel.stand(p))));
            return;
        }
        if (preis > 0 && !beutel.bezahlen(p, preis)) return;
        MapView v = ausBuch ? buchKarte(mu) : eigeneKarte(mu);
        Muster.Fassung f = ausBuch ? mu.buch.fassung : mu.aktuell;
        ItemStack karte = kartenItem(v, mu, f.name(), ausBuch ? T.t("aus dem Musterbuch") : null);
        p.getInventory().addItem(karte).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
        if (ausBuch) {
            mu.buch.drucke++;
            ablage.speichern(mu);
        }
        beutel.klang(p, "ui.kaufen");
        beutel.toast(p, T.t("Gedruckt: „{0}“. Ab in einen Rahmen damit!", f.name()));
    }

    private MapView eigeneKarte(Muster mu) {
        int id = mu.id();
        MapView v = mu.karte >= 0 ? Bukkit.getMap(mu.karte) : null;
        if (v == null) {
            v = Bukkit.createMap(Bukkit.getWorlds().getFirst());
            mu.karte = v.getId();
            ablage.speichern(mu);
        }
        if (!leinwaende.containsKey(v.getId())) anbringen(v.getId(), () -> eigenePunkte(id));
        return v;
    }

    private MapView buchKarte(Muster mu) {
        int id = mu.id();
        MapView v = mu.buch.karte >= 0 ? Bukkit.getMap(mu.buch.karte) : null;
        if (v == null) {
            v = Bukkit.createMap(Bukkit.getWorlds().getFirst());
            mu.buch.karte = v.getId();
            ablage.speichern(mu);
        }
        if (!leinwaende.containsKey(v.getId())) anbringen(v.getId(), () -> buchPunkte(id));
        return v;
    }

    private byte[] eigenePunkte(int id) {
        Muster mu = muster.get(id);
        return mu == null ? null : mu.aktuell.punkte();
    }

    private byte[] buchPunkte(int id) {
        Muster mu = muster.get(id);
        return mu == null || mu.buch == null ? null : mu.buch.fassung.punkte();
    }

    private ItemStack kartenItem(MapView v, Muster mu, String name, String zusatz) {
        ItemStack st = ItemStack.of(Material.FILLED_MAP);
        st.editMeta(MapMeta.class, meta -> {
            meta.setMapView(v);
            text(mu, Component.text(name), zusatz).schreiben(meta);
            meta.getPersistentDataContainer().set(keyMuster, PersistentDataType.INTEGER, mu.id());
            if (zusatz != null) meta.getPersistentDataContainer().set(keyBuch, PersistentDataType.BYTE, (byte) 1);
        });
        return st;
    }

    private static Beschriftung text(Muster mu, Component name, String zusatz) {
        return new Beschriftung(name, List.of(
                zeile(T.t("Muster von {0}{1}.", mu.besitzerName(), (zusatz == null ? "" : ", " + zusatz))),
                zeile(T.t("Für einen Rahmen an der Wand oder auf dem Boden.")),
                zeile(T.t("Der Rahmen verschwindet, außer beim Schleichen."))));
    }

    /**
     * Name und Tooltip einer gedruckten Karte: Der Name bleibt, wie er gedruckt wurde. Leer bei Vorschauen
     * und allem anderen.
     */
    public Optional<Beschriftung> beschriftung(ItemStack st) {
        Muster mu = ausItem(st).orElse(null);
        if (mu == null || !(st.getItemMeta() instanceof MapMeta m) || !m.hasItemName() || !m.hasMapView()
                || m.getMapView() == null) return Optional.empty();
        int karte = m.getMapView().getId();
        boolean ausBuch = mu.buch != null && karte == mu.buch.karte;
        if (!ausBuch && karte != mu.karte) return Optional.empty();
        return Optional.of(text(mu, m.itemName(), ausBuch ? T.t("aus dem Musterbuch") : null));
    }

    private static Component zeile(String text) {
        return Component.text(text, GRAU).decoration(TextDecoration.ITALIC, false);
    }

    private boolean anbringen(int karte, Supplier<byte[]> quelle) {
        MapView v = Bukkit.getMap(karte);
        if (v == null) return false;
        for (MapRenderer r : new ArrayList<>(v.getRenderers())) v.removeRenderer(r);
        v.setTrackingPosition(false);
        v.setUnlimitedTracking(false);
        v.setLocked(true);
        Leinwand l = new Leinwand(quelle);
        v.addRenderer(l);
        leinwaende.put(karte, l);
        return true;
    }

    private void neuMalen(Muster mu) {
        Leinwand l = leinwaende.get(mu.karte);
        if (l != null) l.neu();
        if (mu.buch != null) {
            Leinwand b = leinwaende.get(mu.buch.karte);
            if (b != null) b.neu();
        }
    }

    /** Malt das Muster einmal auf die Karte, jeden Musterpunkt 4 × 4 groß; leer, wenn es keins mehr gibt. */
    private static final class Leinwand extends MapRenderer {
        private final Supplier<byte[]> quelle;
        private boolean gemalt;

        Leinwand(Supplier<byte[]> quelle) {
            super(false);
            this.quelle = quelle;
        }

        void neu() {
            gemalt = false;
        }

        @Override
        public void render(MapView view, MapCanvas canvas, Player player) {
            if (gemalt) return;
            byte[] p = quelle.get();
            for (int y = 0; y < 128; y++) {
                for (int x = 0; x < 128; x++) {
                    canvas.setPixelColor(x, y, p == null ? null : Kartenfarben.farbe(p[Muster.musterpunkt(x, y)]));
                }
            }
            gemalt = true;
        }
    }

    // ---- Gemeinsam -------------------------------------------------------------------------------

    /** Die eigenen Muster, älteste zuerst. */
    public List<Muster> eigene(UUID spieler) {
        return muster.values().stream().filter(mu -> mu.besitzer().equals(spieler)).toList();
    }

    public Optional<Muster> muster(int id) {
        return Optional.ofNullable(muster.get(id));
    }

    /** Welches Muster auf dieser Karte ist (eigene oder aus dem Musterbuch). */
    public Optional<Muster> aufKarte(int karte) {
        if (karte < 0) return Optional.empty();
        return muster.values().stream()
                .filter(mu -> mu.karte == karte || (mu.buch != null && mu.buch.karte == karte)).findFirst();
    }

    private void loeschen(Muster mu) {
        muster.remove(mu.id());
        ablage.loeschen(mu.id());
        codes.verwerfen(mu.id());
        neuMalen(mu);
    }

    // ---- Admins ----------------------------------------------------------------------------------

    /** Muster, die auf die Prüfung warten, älteste zuerst. */
    public List<Muster> wartende() {
        return muster.values().stream().filter(Muster::wartet)
                .sorted(Comparator.comparing((Muster mu) -> mu.pruefung.zeit())).toList();
    }

    public int imBuch() {
        return (int) muster.values().stream().filter(Muster::imBuch).count();
    }

    public boolean freigeben(int id, String von) {
        Muster mu = muster.get(id);
        if (mu == null || !mu.freigeben(von, Instant.now())) return false;
        ablage.speichern(mu);
        neuMalen(mu);
        log.info(T.t("Muster #{0} „{1}“ von {2} freigegeben ({3}).", id, mu.buch.fassung.name(), mu.besitzerName(), von));
        brief(mu, "muster.frei", mu.buch.fassung.name(), T.t("Dein Muster „{0}“ steht jetzt im Musterbuch!", mu.buch.fassung.name()));
        return true;
    }

    public boolean ablehnen(int id, String von) {
        Muster mu = muster.get(id);
        if (mu == null || mu.pruefung == null) return false;
        String name = mu.pruefung.name();
        mu.ablehnen();
        ablage.speichern(mu);
        log.info(T.t("Muster #{0} „{1}“ von {2} abgelehnt ({3}).", id, name, mu.besitzerName(), von));
        brief(mu, "muster.abgelehnt", name, T.t("Dein Muster „{0}“ kommt leider nicht ins Musterbuch.", name));
        return true;
    }

    /** Ein Muster ganz entfernen (auch aus dem Buch); alle Karten davon werden leer. */
    public boolean entfernen(int id, String von) {
        Muster mu = muster.get(id);
        if (mu == null) return false;
        loeschen(mu);
        log.info(T.t("Muster #{0} „{1}“ von {2} entfernt ({3}).", id, mu.name(), mu.besitzerName(), von));
        brief(mu, "muster.entfernt", mu.name(), T.t("Sasha musste dein Muster „{0}“ abhängen.", mu.name()));
        return true;
    }

    private void brief(Muster mu, String anlass, String name, String sonst) {
        boolean ok = post.figurBrief(mu.besitzer(), mu.besitzerName(), "sasha", anlass, Map.of("muster_name", name));
        Player p = Bukkit.getPlayer(mu.besitzer());
        if (!ok && p != null) p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(sonst, SANFT)));
    }

    /** Eine Vorschau-Karte (die wartende Fassung, sonst die eigene); nach einem Neustart leer. */
    public Optional<ItemStack> vorschau(int id) {
        Muster mu = muster.get(id);
        if (mu == null) return Optional.empty();
        Muster.Fassung f = mu.pruefung != null ? mu.pruefung : mu.aktuell;
        MapView v = Bukkit.createMap(Bukkit.getWorlds().getFirst());
        byte[] punkte = f.punkte();
        anbringen(v.getId(), () -> punkte);
        return Optional.of(kartenItem(v, mu, T.t("Vorschau: {0}", f.name()), "#" + id + ", " + mu.status()));
    }

    /** Ein Prüf-Code samt Link für die Prüfliste im Browser; leer, wenn die Leinwand nicht läuft. */
    public Optional<Component> pruefLink(CommandSender s) {
        if (!bereit) return Optional.empty();
        UUID wer = s instanceof Player p ? p.getUniqueId() : KONSOLE;
        Codes.Code c = codes.admin(wer, s.getName(), Instant.now());
        String url = web.adresse() + MusterWeb.PFAD + "/pruefen#" + c.wert();
        return Optional.of(Component.text(T.t("✿ Prüfliste: "), AKZENT)
                .append(Component.text(url, SANFT, TextDecoration.UNDERLINED).clickEvent(ClickEvent.openUrl(url))
                        .hoverEvent(HoverEvent.showText(Component.text(T.t("Im Browser öffnen")))))
                .append(Component.text(T.t(" ({0} warten, Code gilt {1} Minuten)", wartende().size(), e.minuten()), GRAU)));
    }

    // ---- Werkstatt (Browser, Haupt-Thread) -------------------------------------------------------

    private MusterWeb.Antwort aufHauptThread(Callable<MusterWeb.Antwort> aufgabe) {
        try {
            return Bukkit.getScheduler().callSyncMethod(plugin, aufgabe).get(5, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return MusterWeb.Antwort.fehler(503, T.t(MusterWeb.BESCHAEFTIGT));
        } catch (ExecutionException ex) {
            log.log(Level.WARNING, T.t("Muster-Leinwand: {0}", ex.getCause()), ex.getCause());
            return MusterWeb.Antwort.fehler(500, T.t("Da ist etwas schiefgegangen."));
        } catch (TimeoutException | RuntimeException ex) {
            return MusterWeb.Antwort.fehler(503, T.t(MusterWeb.BESCHAEFTIGT));
        }
    }

    private Optional<Codes.Code> zeichenCode(String code) {
        return codes.finden(code, Instant.now()).filter(c -> !c.admin());
    }

    @Override
    public MusterWeb.Antwort oeffnen(String code) {
        Optional<Codes.Code> c = zeichenCode(code);
        if (c.isEmpty()) return MusterWeb.Antwort.codeFalsch();
        Muster mu = c.get().muster() == Codes.NEU ? null : muster.get(c.get().muster());
        if (c.get().muster() != Codes.NEU && mu == null) return MusterWeb.Antwort.fehler(410, T.t("Dieses Muster gibt es nicht mehr."));
        if (mu == null && eigene(c.get().spieler()).size() >= e.hoechstens()) {
            return MusterWeb.Antwort.fehler(409, T.t("Dein Musterheft ist voll ({0} Muster). Lösch erst eins bei Sasha.", e.hoechstens()));
        }
        codes.verlaengern(c.get(), Instant.now());
        JsonObject j = new JsonObject();
        j.addProperty("id", mu == null ? -1 : mu.id());
        j.addProperty("name", mu == null ? "" : mu.name());
        j.addProperty("punkte", Muster.hex(mu == null ? new byte[Muster.PUNKTE] : mu.aktuell.punkte()));
        j.addProperty("spieler", c.get().name());
        j.addProperty("minuten", e.minuten());
        j.addProperty("geteilt", mu != null && mu.geteilt());
        j.add("farben", FARBEN);
        return MusterWeb.Antwort.ok(j);
    }

    @Override
    public MusterWeb.Antwort speichern(String code, String name, String punkte) {
        Optional<Codes.Code> gefunden = zeichenCode(code);
        if (gefunden.isEmpty()) return MusterWeb.Antwort.codeFalsch();
        Codes.Code c = gefunden.get();
        Optional<String> n = Muster.name(name);
        if (n.isEmpty()) {
            return MusterWeb.Antwort.fehler(400, T.t("Der Name braucht 1 bis {0} Zeichen: Buchstaben, Ziffern, Leerzeichen und . , ! ? ' & ( ) + : -", Muster.NAME_MAX));
        }
        Optional<byte[]> p = Muster.punkte(punkte, Kartenfarben::erlaubt);
        if (p.isEmpty()) return MusterWeb.Antwort.fehler(400, T.t("Das Muster ist unterwegs kaputtgegangen. Versuch es noch mal."));
        if (Muster.leer(p.get())) return MusterWeb.Antwort.fehler(400, T.t("Die Leinwand ist noch leer."));
        Instant jetzt = Instant.now();
        Muster mu;
        boolean neu = c.muster() == Codes.NEU;
        if (neu) {
            if (eigene(c.spieler()).size() >= e.hoechstens()) {
                return MusterWeb.Antwort.fehler(409, T.t("Dein Musterheft ist voll ({0} Muster). Lösch erst eins bei Sasha.", e.hoechstens()));
            }
            mu = new Muster(naechste++, c.spieler(), c.name(), new Muster.Fassung(n.get(), p.get(), jetzt), jetzt);
            muster.put(mu.id(), mu);
            ablage.zaehler(naechste);
            c = codes.binden(c, mu.id(), jetzt);
        } else {
            mu = muster.get(c.muster());
            if (mu == null || !mu.besitzer().equals(c.spieler())) return MusterWeb.Antwort.fehler(410, T.t("Dieses Muster gibt es nicht mehr."));
            mu.bearbeiten(n.get(), p.get(), jetzt);
            mu.besitzerName = c.name();
            neuMalen(mu);
            c = codes.verlaengern(c, jetzt);
        }
        ablage.speichern(mu);
        Player sp = Bukkit.getPlayer(c.spieler());
        if (sp != null && gemeldet.add(c.wert())) {
            beutel.klang(sp, "ui.kaufen");
            sp.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(T.t("„{0}“ ist gespeichert. {1}", mu.name(), (neu ? T.t("Drucken kannst du es bei Sasha unter „Meine Muster“.") : T.t("Gedruckte Karten zeigen jetzt die neue Fassung."))), SANFT)));
        }
        JsonObject j = new JsonObject();
        j.addProperty("id", mu.id());
        j.addProperty("name", mu.name());
        j.addProperty("neu", neu);
        j.addProperty("geteilt", mu.geteilt());
        return MusterWeb.Antwort.ok(j);
    }

    private Optional<Codes.Code> pruefCode(String code) {
        return codes.finden(code, Instant.now()).filter(Codes.Code::admin);
    }

    @Override
    public MusterWeb.Antwort pruefliste(String code) {
        Optional<Codes.Code> c = pruefCode(code);
        if (c.isEmpty()) return MusterWeb.Antwort.codeFalsch();
        codes.verlaengern(c.get(), Instant.now());
        JsonArray wartet = new JsonArray();
        for (Muster mu : wartende()) wartet.add(eintrag(mu, mu.pruefung, mu.buch != null));
        JsonArray buch = new JsonArray();
        muster.values().stream().filter(mu -> mu.buch != null)
                .sorted(Comparator.comparing((Muster mu) -> mu.buch.fassung.zeit()).reversed())
                .forEach(mu -> {
                    JsonObject o = eintrag(mu, mu.buch.fassung, true);
                    o.addProperty("sichtbar", mu.buch.sichtbar);
                    o.addProperty("drucke", mu.buch.drucke);
                    buch.add(o);
                });
        JsonObject j = new JsonObject();
        j.addProperty("admin", c.get().name());
        j.add("wartet", wartet);
        j.add("buch", buch);
        j.add("farben", FARBEN);
        return MusterWeb.Antwort.ok(j);
    }

    private JsonObject eintrag(Muster mu, Muster.Fassung f, boolean imBuch) {
        JsonObject o = new JsonObject();
        o.addProperty("id", mu.id());
        o.addProperty("name", f.name());
        o.addProperty("von", mu.besitzerName());
        o.addProperty("zeit", Formate.datum(f.zeit().atZone(zone)));
        o.addProperty("punkte", Muster.hex(f.punkte()));
        o.addProperty("imBuch", imBuch);
        return o;
    }

    @Override
    public MusterWeb.Antwort entscheiden(String code, int id, String was) {
        Optional<Codes.Code> c = pruefCode(code);
        if (c.isEmpty()) return MusterWeb.Antwort.codeFalsch();
        codes.verlaengern(c.get(), Instant.now());
        String von = c.get().name();
        boolean ok = switch (was) {
            case "frei" -> freigeben(id, von);
            case "ab" -> ablehnen(id, von);
            case "weg" -> entfernen(id, von);
            default -> false;
        };
        return ok ? MusterWeb.Antwort.ok() : MusterWeb.Antwort.fehler(409, T.t("Das geht nicht (mehr). Die Liste ist neu geladen."));
    }

    private static JsonArray farben() {
        JsonArray a = new JsonArray();
        for (int b = 1; b < 256; b++) {
            int rgb = Kartenfarben.rgb((byte) b);
            if (rgb < 0) continue;
            JsonArray f = new JsonArray();
            f.add(b);
            f.add(String.format("#%06x", rgb));
            a.add(f);
        }
        return a;
    }
}
