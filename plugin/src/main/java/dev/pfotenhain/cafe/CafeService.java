package dev.pfotenhain.cafe;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.gasse.Gassenplan;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.Genus;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.npc.NpcService;
import dev.pfotenhain.post.PostService;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import dev.pfotenhain.zeit.Season;
import dev.pfotenhain.zeit.TimeService;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * Das Café Gemächlich in der Lindengasse: Elio (Faultier) macht Getränke zum Mitnehmen, ganz in Ruhe.
 *
 * <ul>
 *   <li>Die Karte steht in {@code cafe.yml}: vier Getränke gibt es immer, eins je Jahreszeit.</li>
 *   <li>Getrunken wird mit Rechtsklick (gedrückt halten). Dann wirkt das Getränk eine Weile; eine
 *       Leiste oben am Bildschirm zeigt, wie lange noch. Es wirkt immer nur ein Getränk.</li>
 *   <li>Die Wirkungen knüpfen an vorhandene Systeme an (Angeln, Insekten, Nachbarn, Grabstellen,
 *       Treibgut, Schatzkarten, Kikos Ankauf); die anderen Dienste fragen {@link #wirkt} ab.</li>
 *   <li>Elio merkt sich, was man bestellt: Das Häufigste ist „das Übliche“ (ein Klick genügt), beim
 *       ersten Mal schickt Elio einen Becher davon per Post. Jeder zehnte Becher geht aufs Haus.</li>
 *   <li>Während Elios Mittagsschlaf gibt es nichts (die Begrüßung im Schlaf führt nicht zur Karte).</li>
 * </ul>
 *
 * Gespeichert wird im Spielstand als Merkzettel ({@code cafe.*}), auch die laufende Wirkung, damit
 * sie einen Neustart übersteht.
 */
public final class CafeService implements Runnable, Listener {

    public static final String FIGUR = "elio";
    /** Dialoge, die der Code ansteuert. */
    public static final String STAMMGAST = "elio.fragen.stammgast";
    public static final String SCHLAF = "elio.gruss.schlaf";
    /** Elios Empfehlung je Jahreszeit, in der Reihenfolge von {@link Season}. */
    public static final List<String> EMPFEHLUNGEN = List.of("elio.empfehlung.fruehling", "elio.empfehlung.sommer",
            "elio.empfehlung.herbst", "elio.empfehlung.winter");
    /** Brief mit Becher, wenn Elio sich zum ersten Mal „das Übliche“ merkt (briefe.yml: figuren.elio.stammgast). */
    public static final String BRIEF_ANLASS = "stammgast";
    /** So lange braucht Elio für ein Getränk (Ticks). Gemächlich eben. */
    static final long ZUBEREITUNG = 50;

    static final String WIRKUNG = "cafe.wirkung";
    static final String BECHER = "cafe.becher";
    static final String ZULETZT = "cafe.zuletzt";
    static final String BESTELLT = "cafe.bestellt.";
    static final String BRIEF = "cafe.stammgast";
    static final String ABHOLEN = "cafe.abholen";

    private static final TextColor AKZENT = TextColor.color(0xC98A5B);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final TextColor GRAU = TextColor.color(0xA89A86);
    private static final TextColor BRAUN = TextColor.color(0x8A5A3C);
    private static final TextColor ROSA = TextColor.color(0xE88AA2);
    private static final Key ZISCHEN = Key.key("minecraft:block.brewing_stand.brew");
    private static final Key FERTIG = Key.key("minecraft:block.amethyst_block.chime");

    /** Eine laufende Wirkung: bis wann (Epoch-Millis) und wie lange insgesamt. */
    record Aktiv(Karte.Getraenk getraenk, long bis, long dauer) {
        Wirkung wirkung() {
            return getraenk.wirkung();
        }

        /** "lindenbluetentee|1765300000000|1800000" */
        String alsNotiz() {
            return getraenk.id() + "|" + bis + "|" + dauer;
        }

        static Optional<Aktiv> ausNotiz(String s, Karte karte) {
            if (s == null || s.isBlank()) return Optional.empty();
            String[] t = s.split("\\|");
            if (t.length != 3) return Optional.empty();
            try {
                long bis = Long.parseLong(t[1].trim());
                long dauer = Math.max(1, Long.parseLong(t[2].trim()));
                return karte.getraenk(t[0].trim()).map(g -> new Aktiv(g, bis, dauer));
            } catch (NumberFormatException e) {
                return Optional.empty();
            }
        }
    }

    private final Plugin plugin;
    private final Logger log;
    private final SpielstandService staende;
    private final ItemFactory items;
    private final Geldbeutel beutel;
    private final DialogEngine dialogs;
    private final TimeService zeit;
    private final PostService post;
    private final NpcService npcs;
    private final Karte karte;
    private final Map<UUID, Aktiv> aktiv = new HashMap<>();
    private final Map<UUID, BossBar> leisten = new HashMap<>();
    private long takt;

    public CafeService(Plugin plugin, SpielstandService staende, ItemFactory items, Geldbeutel beutel, DialogEngine dialogs,
                       TimeService zeit, PostService post, NpcService npcs, Karte karte) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.staende = staende;
        this.items = items;
        this.beutel = beutel;
        this.dialogs = dialogs;
        this.zeit = zeit;
        this.post = post;
        this.npcs = npcs;
        this.karte = karte;
        // Im Tooltip jedes neuen Bechers steht, was er bewirkt
        items.zusatz(def -> karte.getraenk(def.id()).map(CafeService::tooltip).orElse(List.of()));
    }

    public Karte karte() {
        return karte;
    }

    /** Nach einem Neuladen: laufende Wirkungen der Spieler, die schon online sind, wieder aufnehmen. */
    public void start() {
        for (Player p : Bukkit.getOnlinePlayers()) aufnehmen(p);
    }

    public void stop() {
        for (Map.Entry<UUID, BossBar> e : leisten.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null) p.hideBossBar(e.getValue());
        }
        leisten.clear();
        aktiv.clear();
    }

    // ---- Abfragen für andere Dienste ----------------------------------------------------------------

    /** Wirkt bei diesem Spieler gerade ein Getränk mit dieser Wirkung? */
    public boolean wirkt(Player p, Wirkung w) {
        Aktiv a = aktiv.get(p.getUniqueId());
        return a != null && a.wirkung() == w && System.currentTimeMillis() < a.bis();
    }

    /** Die Wirkung, die gerade wirkt (leer, wenn keine). */
    public Optional<Wirkung> wirkung(Player p) {
        Aktiv a = aktiv.get(p.getUniqueId());
        return a == null || System.currentTimeMillis() >= a.bis() ? Optional.empty() : Optional.of(a.wirkung());
    }

    /** Für /pfote zeit: "Lindenblütentee · Plauderlaune, noch 12 Min." (leer, wenn nichts wirkt). */
    public Optional<String> stand(Player p) {
        Aktiv a = aktiv.get(p.getUniqueId());
        long jetzt = System.currentTimeMillis();
        if (a == null || jetzt >= a.bis()) return Optional.empty();
        String name = items.catalog().item(a.getraenk().id()).map(ItemDef::name).orElse(T.t("Getränk"));
        return Optional.of(name + " · " + a.wirkung().titel() + ", " + restText(a.bis() - jetzt));
    }

    // ---- Tafel vor dem Café -------------------------------------------------------------------------

    /** Wo ein langer Getränkename auf der Tafel getrennt werden darf ("Kirschblüten-" / "limo"). */
    private static final List<String> TRENNSTELLEN = List.of("limonade", "eistee", "schorle", "brause", "kaffee",
            "kakao", "punsch", "milch", "limo", "saft", "chai", "tee");

    /** Die Tafel vor dem Café, für alle gleich nach der Uhr des Servers (leer: der Text aus dem Bauplan). */
    public List<String> tafel() {
        Season s = zeit.moment(zeit.clock().now()).season();
        return tafel(karte, s, id -> items.catalog().item(id).map(ItemDef::name).orElse(id)).orElse(null);
    }

    /** "Zur Jahreszeit:", das Getränk der Jahreszeit (eine oder zwei Zeilen) und sein Preis. */
    static Optional<List<String>> tafel(Karte karte, Season s, Function<String, String> name) {
        return karte.heute(s).stream().filter(g -> !g.immer()).findFirst().map(g -> {
            List<String> z = new ArrayList<>();
            z.add(T.t("Zur Jahreszeit:"));
            z.addAll(schildZeilen(name.apply(g.id())));
            z.add(Eicheln.text(g.preis()));
            while (z.size() < 4) z.add("");
            return List.copyOf(z);
        });
    }

    /** Ein Name in höchstens zwei Zeilen eines Schilds (je {@value Gassenplan#SCHILD_ZEILE} Zeichen). */
    static List<String> schildZeilen(String name) {
        int max = Gassenplan.SCHILD_ZEILE;
        if (name.length() <= max) return List.of(name);
        List<String> woerter = ItemFactory.umbrechen(name.replace("-", "- "), max).stream()
                .map(z -> z.replace("- ", "-")).toList();
        if (woerter.size() == 2 && woerter.stream().allMatch(z -> z.length() <= max)) return woerter;
        String klein = name.toLowerCase(Locale.GERMAN);
        for (String wort : TRENNSTELLEN) {
            int i = name.length() - wort.length();
            if (klein.endsWith(wort) && i >= 3 && i < max) return List.of(name.substring(0, i) + "-", name.substring(i));
        }
        String rest = name.substring(max - 1);
        return List.of(name.substring(0, max - 1) + "-", rest.length() <= max ? rest : rest.substring(0, max - 1) + "…");
    }

    // ---- Dialog -------------------------------------------------------------------------------------

    public Map<String, String> platzhalter(Player p) {
        Map<String, String> v = new HashMap<>();
        v.put("lieblingsgetraenk", ueblich(p).map(g -> akkusativ(g.id())).orElse(T.t("etwas Warmes")));
        v.put("stempelkarte", String.valueOf(Math.max(1, karte.stempelkarte())));
        return v;
    }

    /**
     * Dialog-Aktionen von Elio:
     * <ul>
     *   <li>{@code cafe:fragen} (auf elio.fragen): Gibt es „das Übliche“ heute, geht es zu {@value #STAMMGAST}.</li>
     *   <li>{@code cafe:karte}: öffnet nach dem Gespräch die Karte.</li>
     *   <li>{@code cafe:ueblich}: bestellt das Übliche.</li>
     *   <li>{@code cafe:empfehlung}: springt zu elio.empfehlung.&lt;jahreszeit&gt;.</li>
     * </ul>
     * Döst Elio inzwischen, geht es zu {@value #SCHLAF}.
     */
    public void aktion(Player p, String arg) {
        String was = arg.isBlank() ? "" : arg.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        platzhalter(p).forEach((k, v) -> dialogs.setVar(p, k, v));
        if (!was.equals("fragen") && !was.equals("empfehlung") && npcs.doest(FIGUR)) {
            dialogs.redirect(p, SCHLAF);
            return;
        }
        switch (was) {
            case "fragen" -> {
                if (ueblich(p).isPresent()) dialogs.redirect(p, STAMMGAST);
            }
            case "karte" -> {
                dialogs.end(p, true);
                Bukkit.getScheduler().runTask(plugin, () -> karteZeigen(p));
            }
            case "ueblich" -> {
                Optional<Karte.Getraenk> g = ueblich(p);
                dialogs.end(p, true);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (g.isPresent()) bestellen(p, g.get());
                    else karteZeigen(p);
                });
            }
            case "empfehlung" -> dialogs.redirect(p, EMPFEHLUNGEN.get(saison(p).ordinal()));
            default -> log.warning(T.t("Dialog-Aktion cafe: unbekannt: {0}", arg));
        }
    }

    /** Das Übliche dieses Spielers, wenn es heute auf der Karte steht. */
    public Optional<Karte.Getraenk> ueblich(Player p) {
        Spielstand st = staende.get(p);
        Map<String, Integer> bestellt = new LinkedHashMap<>();
        for (Karte.Getraenk g : karte.alle()) bestellt.put(g.id(), st.notizZahl(BESTELLT + g.id()));
        Season s = saison(p);
        return Karte.ueblich(bestellt, st.notiz(ZULETZT), karte.stammgast()).flatMap(karte::getraenk)
                .filter(g -> g.gibtEs(s));
    }

    private Season saison(Player p) {
        return zeit.moment(p).season();
    }

    // ---- Karte (Menü) -------------------------------------------------------------------------------

    private void karteZeigen(Player p) {
        if (!p.isOnline()) return;
        Season s = saison(p);
        List<Karte.Getraenk> heute = karte.heute(s);
        Spielstand st = staende.get(p);
        String ueblich = ueblich(p).map(Karte.Getraenk::id).orElse(null);
        boolean frei = Karte.frei(st.notizZahl(BECHER), karte.stempelkarte());
        int reihen = Math.max(1, Math.min(4, (heute.size() + 6) / 7));
        Menue m = new Menue(reihen + 2, Component.text(T.t("Café Gemächlich")));
        m.set(4, items.icon("cafe_tafel", Component.text(T.t("Elios Karte · {0}", s.displayName()), AKZENT), List.of(
                Component.text(T.t("Alles zum Mitnehmen, ganz in Ruhe gemacht."), GRAU),
                Component.text(T.t("Trinken: Rechtsklick gedrückt halten."), GRAU),
                Component.text(T.t("Es wirkt immer nur ein Getränk:"), GRAU),
                Component.text(T.t("ein neues löst das alte ab."), GRAU))));
        for (int r = 0; r < reihen; r++) {
            List<Karte.Getraenk> reihe = heute.subList(r * 7, Math.min(heute.size(), r * 7 + 7));
            int start = 9 * (r + 1) + (9 - reihe.size()) / 2;
            for (int i = 0; i < reihe.size(); i++) {
                Karte.Getraenk g = reihe.get(i);
                m.set(start + i, symbol(g, s, g.id().equals(ueblich), frei), e -> bestellen(p, g));
            }
        }
        int unten = (reihen + 1) * 9;
        m.set(unten, items.icon("eichelbeutel", Component.text(T.t("Dein Geldbeutel"), Geldbeutel.FARBE),
                List.of(Component.text(Eicheln.text(beutel.stand(p)), NamedTextColor.WHITE))));
        m.set(unten + 4, stempelkarte(st));
        m.set(unten + 8, items.icon("knopf_nein", Component.text(T.t("Schließen")), List.of()), e -> p.closeInventory());
        beutel.klang(p, "ui.seite");
        m.oeffnen(p);
    }

    private ItemStack symbol(Karte.Getraenk g, Season s, boolean ueblich, boolean frei) {
        ItemDef def = items.catalog().item(g.id()).orElseThrow();
        List<Component> lore = new ArrayList<>();
        for (String z : ItemFactory.umbrechen(def.text(), 40)) lore.add(Component.text(z, GRAU));
        for (String z : tooltip(g)) lore.add(Component.text(z, Geldbeutel.FARBE));
        if (!g.immer()) lore.add(Component.text(T.t("Nur im {0}.", s.displayName()), GRAU));
        if (ueblich) lore.add(Component.text(T.t("★ Dein Übliches"), ROSA));
        lore.add(frei ? Component.text(T.t("Dieser Becher geht aufs Haus!"), NamedTextColor.GREEN)
                : Component.text(T.t("Preis: {0}", Eicheln.text(g.preis())), Geldbeutel.FARBE));
        lore.add(Component.text(T.t("Klick: bestellen"), NamedTextColor.WHITE));
        return items.icon(def.modell(), Component.text(def.name(), ueblich ? ROSA : SANFT), lore);
    }

    private ItemStack stempelkarte(Spielstand st) {
        int jeder = karte.stempelkarte();
        List<Component> lore = new ArrayList<>();
        if (jeder <= 0) {
            lore.add(Component.text(T.t("Heute ohne Stempel. Elio hat das Stempelkissen verlegt."), GRAU));
        } else {
            int becher = st.notizZahl(BECHER);
            int bis = Karte.bisFrei(becher, jeder);
            lore.add(Component.text(T.t("Jeder {0}. Becher geht aufs Haus.", jeder), GRAU));
            lore.add(Component.text(T.t("Stempel: {0}{1}", "●".repeat(jeder - 1 - bis), "○".repeat(bis)), AKZENT));
            lore.add(bis == 0 ? Component.text(T.t("Der nächste Becher ist geschenkt!"), NamedTextColor.GREEN)
                    : Component.text(T.t("Noch {0} Becher bis zum Geschenk.", bis), GRAU));
            lore.add(Component.text(T.t("Bisher {0} Becher bei Elio.", becher), GRAU));
        }
        return items.icon("stempelkarte", Component.text(T.t("Deine Stempelkarte"), AKZENT), lore);
    }

    /** Was im Tooltip eines Bechers steht: die Wirkung und wie lange sie hält. */
    static List<String> tooltip(Karte.Getraenk g) {
        List<String> out = new ArrayList<>(ItemFactory.umbrechen(T.t("Wirkung: {0}", g.wirkung().text()), 40));
        out.add(T.t("Hält {0} Minuten.", g.minuten()));
        return out;
    }

    // ---- Bestellen ----------------------------------------------------------------------------------

    private void bestellen(Player p, Karte.Getraenk g) {
        if (!p.isOnline()) return;
        Spielstand st = staende.get(p);
        int becher = st.notizZahl(BECHER);
        boolean frei = Karte.frei(becher, karte.stempelkarte());
        if (!frei) {
            if (beutel.stand(p) < g.preis()) {
                beutel.klang(p, "ui.fehler");
                beutel.toast(p, T.t("Dafür reichen deine Eicheln nicht. Es fehlen {0}.", Eicheln.text(g.preis() - beutel.stand(p))));
                return;
            }
            if (!beutel.bezahlen(p, g.preis())) return;
        }
        p.closeInventory();
        boolean warStammgast = ueblich(p).isPresent() || st.notiz(BRIEF) != null;
        st.notiz(BECHER, String.valueOf(becher + 1));
        st.notiz(BESTELLT + g.id(), String.valueOf(st.notizZahl(BESTELLT + g.id()) + 1));
        st.notiz(ZULETZT, g.id());
        zubereiten(p, g, frei);
        Optional<Karte.Getraenk> jetzt = ueblich(p);
        if (!warStammgast && jetzt.isPresent()) stammgastBrief(p, jetzt.get());
    }

    /** Elio macht das Getränk, ganz gemächlich: ein bisschen Dampf, ein Zischen, dann ist es fertig. */
    private void zubereiten(Player p, Karte.Getraenk g, boolean frei) {
        ItemDef def = items.catalog().item(g.id()).orElseThrow();
        meldung(p, frei ? T.t("Stempelkarte voll! Elio macht dir {0}, aufs Haus. Ganz in Ruhe …", akkusativ(g.id()))
                : T.t("Elio macht dir {0}. Ganz in Ruhe …", akkusativ(g.id())));
        Entity elio = npcs.entity(FIGUR);
        Location ort;
        if (elio != null && elio.getWorld().equals(p.getWorld())) {
            // Dampf über den Pfoten, ein Stück vor Elio
            double yaw = Math.toRadians(elio.getLocation().getYaw());
            ort = elio.getLocation().add(-Math.sin(yaw) * 0.45, 1.25, Math.cos(yaw) * 0.45);
        } else {
            ort = p.getLocation().add(0, 1.6, 0);
        }
        p.playSound(Sound.sound(ZISCHEN, Sound.Source.NEUTRAL, 0.5f, 1.15f), ort.getX(), ort.getY(), ort.getZ());
        UUID id = p.getUniqueId();
        for (long t = 0; t < ZUBEREITUNG; t += 10) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> ort.getWorld().spawnParticle(Particle.CLOUD, ort, 1, 0.06, 0.05, 0.06, 0.012), t);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> ausgeben(id, def), ZUBEREITUNG);
    }

    private void ausgeben(UUID id, ItemDef def) {
        Player p = Bukkit.getPlayer(id);
        if (p == null) {
            // inzwischen weg: Elio hebt den Becher auf, bis man wiederkommt
            staende.offline(id).ifPresent(st -> {
                String alt = st.notiz(ABHOLEN);
                st.notiz(ABHOLEN, alt == null || alt.isBlank() ? def.id() : alt + "," + def.id());
                staende.save(st);
            });
            return;
        }
        geben(p, items.create(def.id(), 1));
        p.playSound(Sound.sound(FERTIG, Sound.Source.NEUTRAL, 0.6f, 1.3f), Sound.Emitter.self());
        meldung(p, T.t("Bitte schön: {0}. Lass es dir schmecken, ganz in Ruhe.", def.mitArtikel()));
    }

    private void stammgastBrief(Player p, Karte.Getraenk g) {
        Spielstand st = staende.get(p);
        st.notiz(BRIEF, g.id());
        if (!post.aktiv()) return;
        ItemDef def = items.catalog().item(g.id()).orElseThrow();
        Optional<ZonedDateTime> an = post.paket(p, FIGUR, BRIEF_ANLASS, Map.of("getraenk", Genus.satz(def.name())), items.create(g.id(), 1));
        an.ifPresent(t -> Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) meldung(p, T.t("Elio hat sich etwas gemerkt. Otto bringt dir {0} einen Brief.", post.wann(p, t)));
        }, ZUBEREITUNG + 40));
    }

    /** "einen Lindenblütentee" */
    private String akkusativ(String getraenk) {
        return items.catalog().item(getraenk).map(ItemDef::mitArtikelAkk).orElse(T.t("etwas Feines"));
    }

    private void geben(Player p, ItemStack st) {
        p.getInventory().addItem(st).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
    }

    private static void meldung(Player p, String text) {
        p.sendMessage(Component.text("☕ ", AKZENT).append(Component.text(text, SANFT)));
    }

    // ---- Trinken und Wirkung ------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrinken(PlayerItemConsumeEvent e) {
        Optional<ItemDef> def = items.def(e.getItem());
        if (def.isEmpty() || def.get().gruppe() != ItemDef.Gruppe.GETRAENK) return;
        // Steht es nicht (mehr) auf der Karte, schmeckt es trotzdem, wirkt aber nicht
        karte.getraenk(def.get().id()).ifPresent(g -> wirken(e.getPlayer(), g, def.get()));
    }

    private void wirken(Player p, Karte.Getraenk g, ItemDef def) {
        long jetzt = System.currentTimeMillis();
        Aktiv alt = aktiv.get(p.getUniqueId());
        boolean abgeloest = alt != null && jetzt < alt.bis() && !alt.getraenk().id().equals(g.id());
        if (alt != null && alt.wirkung() != g.wirkung()) trankNehmen(p, alt.wirkung());
        Aktiv neu = new Aktiv(g, jetzt + g.millis(), g.millis());
        aktiv.put(p.getUniqueId(), neu);
        staende.get(p).notiz(WIRKUNG, neu.alsNotiz());
        trankGeben(p, neu, jetzt);
        leiste(p, neu, jetzt);
        String wirkt = T.t("{0}: {1} ({2} Minuten)", g.wirkung().titel(), g.wirkung().text(), g.minuten());
        if (abgeloest) {
            // "Der Lindenblütentee löst den Espresso ab."
            ItemDef a = items.catalog().item(alt.getraenk().id()).orElse(def);
            meldung(p, T.t("{0} löst {1} ab. {2}", gross(def.genus().der(def.name())), a.genus().den(a.name()), wirkt));
        } else {
            meldung(p, wirkt);
        }
        p.playSound(Sound.sound(FERTIG, Sound.Source.PLAYER, 0.5f, 1.6f), Sound.Emitter.self());
    }

    /** Jede Sekunde: Leisten nachführen, abgelaufene Wirkungen beenden. */
    @Override
    public void run() {
        takt++;
        long jetzt = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            Aktiv a = aktiv.get(p.getUniqueId());
            if (a == null) continue;
            if (jetzt >= a.bis()) {
                beenden(p, a);
                continue;
            }
            leiste(p, a, jetzt);
            // Milch oder ein Befehl haben den Trank weggenommen: Die Wirkung hält trotzdem, was sie verspricht
            PotionEffectType t = trank(a.wirkung());
            if (t != null && takt % 5 == 0 && !p.hasPotionEffect(t)) trankGeben(p, a, jetzt);
        }
    }

    private void beenden(Player p, Aktiv a) {
        aktiv.remove(p.getUniqueId());
        staende.get(p).notiz(WIRKUNG, null);
        BossBar b = leisten.remove(p.getUniqueId());
        if (b != null) p.hideBossBar(b);
        trankNehmen(p, a.wirkung());
        String der = items.catalog().item(a.getraenk().id()).map(d -> d.genus().der(d.name()))
                .orElse(dev.pfotenhain.item.Genus.N.der(T.t("Getränk")));
        meldung(p, T.t("{0} wirkt nicht mehr. Elio hat bestimmt noch einen da.", gross(der)));
        p.playSound(Sound.sound(FERTIG, Sound.Source.PLAYER, 0.35f, 0.9f), Sound.Emitter.self());
    }

    /** "der" → "Der" */
    private static String gross(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    private void leiste(Player p, Aktiv a, long jetzt) {
        long rest = Math.max(0, a.bis() - jetzt);
        String name = items.catalog().item(a.getraenk().id()).map(ItemDef::name).orElse(T.t("Getränk"));
        Component titel = Component.text("☕ " + name + " · " + a.wirkung().titel() + " · " + restText(rest));
        float anteil = (float) Math.max(0, Math.min(1, rest / (double) a.dauer()));
        BossBar b = leisten.get(p.getUniqueId());
        if (b == null) {
            b = BossBar.bossBar(titel, anteil, a.wirkung().farbe(), BossBar.Overlay.PROGRESS);
            leisten.put(p.getUniqueId(), b);
            p.showBossBar(b);
        } else {
            b.name(titel);
            b.progress(anteil);
            b.color(a.wirkung().farbe());
        }
    }

    /** "noch 23 Min." oder "noch 40 Sek." */
    static String restText(long millis) {
        long sek = (millis + 999) / 1000;
        if (sek >= 60) return T.t("noch {0} Min.", ((sek + 59) / 60));
        return T.t("noch {0} Sek.", sek);
    }

    private static PotionEffectType trank(Wirkung w) {
        return switch (w) {
            case FLINK -> PotionEffectType.SPEED;
            case LEICHT -> PotionEffectType.JUMP_BOOST;
            case WINTERLICHT -> PotionEffectType.NIGHT_VISION;
            default -> null;
        };
    }

    private void trankGeben(Player p, Aktiv a, long jetzt) {
        PotionEffectType t = trank(a.wirkung());
        if (t == null) return;
        long ticks = (a.bis() - jetzt) / 50 + 10;
        if (ticks <= 10) return;
        // dezent: ohne Partikel, Symbol oben rechts wie bei einem Leuchtfeuer
        p.addPotionEffect(new PotionEffect(t, (int) Math.min(Integer.MAX_VALUE, ticks), 0, true, false, true));
    }

    private static void trankNehmen(Player p, Wirkung w) {
        PotionEffectType t = trank(w);
        if (t == null) return;
        PotionEffect e = p.getPotionEffect(t);
        if (e != null && e.isAmbient() && e.getAmplifier() == 0) p.removePotionEffect(t);
    }

    // ---- Kommen und Gehen ---------------------------------------------------------------------------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        aufnehmen(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        aktiv.remove(id);
        BossBar b = leisten.remove(id);
        if (b != null) e.getPlayer().hideBossBar(b);
    }

    /** Laufende Wirkung und liegen gebliebene Becher aus dem Spielstand holen. */
    private void aufnehmen(Player p) {
        Spielstand st = staende.get(p);
        long jetzt = System.currentTimeMillis();
        Optional<Aktiv> a = Aktiv.ausNotiz(st.notiz(WIRKUNG), karte);
        if (a.isPresent() && jetzt < a.get().bis()) {
            aktiv.put(p.getUniqueId(), a.get());
            trankGeben(p, a.get(), jetzt);
            leiste(p, a.get(), jetzt);
        } else if (st.notiz(WIRKUNG) != null) {
            // Während man weg war, ist die Wirkung abgelaufen. Ein Trank aus Minecraft läuft aber nur
            // weiter, solange man online ist: den Rest jetzt wegnehmen.
            a.ifPresent(alt -> trankNehmen(p, alt.wirkung()));
            st.notiz(WIRKUNG, null);
        }
        String offen = st.notiz(ABHOLEN);
        if (offen != null && !offen.isBlank()) {
            st.notiz(ABHOLEN, null);
            for (String id : offen.split(",")) {
                if (items.catalog().item(id.trim()).isEmpty()) continue;
                geben(p, items.create(id.trim(), 1));
            }
            meldung(p, T.t("Elio hat deinen Becher warm gehalten. Hier ist er."));
        }
    }
}
