package dev.pfotenhain.post;

import dev.pfotenhain.inhalt.Standdatei;
import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.bewohner.Bewohner;
import dev.pfotenhain.bewohner.BewohnerKatalog;
import dev.pfotenhain.bewohner.Freundschaft;
import dev.pfotenhain.bewohner.Geschmack;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.gui.Liste;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.Beschriftung;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.Halt;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.stadt.Wiederaufbau;
import dev.pfotenhain.tagebuch.Erlebnis;
import dev.pfotenhain.tagebuch.Notiz;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import dev.pfotenhain.zeit.GameClock;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.inventory.meta.WritableBookMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Logger;

import static dev.pfotenhain.gui.Feldart.SYMBOL;

/**
 * Die Post: ein Briefkasten vor jedem Haus, Ottos Post in der Lindengasse und Briefe von Spielern, Figuren
 * und Nachbarn. Briefe liegen in {@code plugins/Pfotenhain/post/<uuid>.yml}; Otto bringt sie in
 * festen Runden (config.yml: {@code post.runden}). Spieler schreiben in ein Buch mit Feder und geben
 * es bei Otto ab.
 */
public final class PostService implements Listener, Runnable {

    /** So viele Seiten darf ein Brief von Spielern haben. */
    public static final int SEITEN_MAX = 5;

    private static final TextColor POST = TextColor.color(0x7DA4D8);
    private static final TextColor GRAU = TextColor.color(0xA89A86);
    private static final TextColor NAME = TextColor.color(0xE8C9A0);
    private static final String PAPIER_HINWEIS = T.k("Schreib hinein und gib es bei Otto ab.");
    private static final Material PFOSTEN = Material.SPRUCE_FENCE;
    private static final Material KERZE = Material.RED_CANDLE;
    private static final int RECHTS = 2;
    private static final int VORNE = 7;
    private static final Color[] FARBEN = {Color.fromRGB(0xFFB3C7), Color.fromRGB(0xFFE08A), Color.fromRGB(0xA8D8FF),
            Color.fromRGB(0xB8F2C2), Color.fromRGB(0xD9B8FF), Color.fromRGB(0xFFFFFF)};

    private final Plugin plugin;
    private final Logger log;
    private final Path ordner;
    private final SpielstandService staende;
    private final StadtService staedte;
    private final BewohnerKatalog katalog;
    private final Geldbeutel beutel;
    private Notiz tagebuch = Notiz.KEINE;
    /** Bücher, die Otto nicht als Brief nimmt (das Tagebuch). */
    private java.util.function.Predicate<ItemStack> keinBrief = st -> false;
    private final DialogEngine dialogs;
    private final ItemFactory items;
    private final Supplier<ZonedDateTime> uhr;
    private final Function<Player, ZoneId> zone;
    private final Function<Player, LocalDate> spieltag;
    private final BriefVorlagen vorlagen;
    private final Function<String, String> figurName;
    private final Function<String, ItemStack> gegenstand;
    private final BiConsumer<Player, ItemStack> geben;
    private final String dorf;
    private final Zustellung zustellung;
    private final boolean aktiv;
    private final long porto;
    private final long papierPreis;
    private final int verspaetung;
    private final int dankProzent;
    private final NamespacedKey briefKey;
    private final NamespacedKey papierKey;
    private final Map<UUID, Postfach> faecher = new HashMap<>();
    private final Map<UUID, Entwurf> entwuerfe = new HashMap<>();
    /** Fehlende Vorlagen, die schon im Log stehen (damit es nicht bei jedem Versuch wieder kommt). */
    private final Set<String> fehlendGemeldet = new HashSet<>();

    /**
     * @param uhr        jetzt (Zeitzone des Servers, nach ihr geht Otto seine Runden)
     * @param zone       die eigene Zeitzone eines Spielers (so werden ihm die Zeiten gesagt)
     * @param spieltag   der Spieltag eines Spielers (beginnt um 5 Uhr), für „einmal am Tag“
     * @param figurName  Anzeigename einer Figur ("mira" → "Mira")
     * @param gegenstand "CAKE", "COOKIE 8" oder ein Pfotenhain-Gegenstand → Gegenstand (oder null)
     * @param dorf       Name des Dorfs (config.yml: stadt.name)
     */
    public PostService(Plugin plugin, SpielstandService staende, StadtService staedte, BewohnerKatalog katalog,
                       Geldbeutel beutel, DialogEngine dialogs, ItemFactory items, Supplier<ZonedDateTime> uhr,
                       Function<Player, ZoneId> zone,
                       Function<Player, LocalDate> spieltag, BriefVorlagen vorlagen, Function<String, String> figurName,
                       Function<String, ItemStack> gegenstand, BiConsumer<Player, ItemStack> geben, String dorf) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.ordner = plugin.getDataFolder().toPath().resolve("post");
        this.staende = staende;
        this.staedte = staedte;
        this.katalog = katalog;
        this.beutel = beutel;
        this.dialogs = dialogs;
        this.items = items;
        this.uhr = uhr;
        this.zone = zone;
        this.spieltag = spieltag;
        this.vorlagen = vorlagen;
        this.figurName = figurName;
        this.gegenstand = gegenstand;
        this.geben = geben;
        this.dorf = dorf;
        this.briefKey = new NamespacedKey(plugin, "brief");
        this.papierKey = new NamespacedKey(plugin, "briefpapier");
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("post");
        if (c == null) c = new YamlConfiguration();
        this.aktiv = c.getBoolean("aktiv", true);
        this.zustellung = new Zustellung(c.isList("runden") ? c.getIntegerList("runden") : List.of(9, 13, 18),
                c.isList("runden-sonntag") ? c.getIntegerList("runden-sonntag") : List.of(13));
        this.porto = Math.max(0, c.getLong("porto", 50));
        this.papierPreis = Math.max(0, c.getLong("papier-preis", 20));
        this.verspaetung = Math.max(0, Math.min(100, c.getInt("verspaetung-prozent", 10)));
        this.dankProzent = Math.max(0, Math.min(100, c.getInt("dankesbrief-prozent", 30)));
    }

    public boolean aktiv() {
        return aktiv;
    }

    public Zustellung zustellung() {
        return zustellung;
    }

    /** Porto für einen Brief oder ein Paket, in Eicheln. */
    public long porto() {
        return porto;
    }

    /** Wann Otto das nächste Mal kommt: "heute um 13 Uhr". */
    public String naechsteRunde(Player p) {
        return wann(p, zustellung.naechste(uhr.get()));
    }

    private Instant jetzt() {
        return uhr.get().toInstant();
    }

    // ---- Speichern und Laden ------------------------------------------------------------------------

    /** Das Postfach eines Spielers (lädt es von der Platte, wenn nötig). */
    public Postfach fach(UUID id) {
        return faecher.computeIfAbsent(id, this::laden);
    }

    private Path datei(UUID id) {
        return ordner.resolve(id + ".yml");
    }

    private Postfach laden(UUID id) {
        Postfach f = new Postfach();
        Path d = datei(id);
        if (!Files.isRegularFile(d)) return f;
        YamlConfiguration y = Standdatei.lesen(d.toFile(), log);
        String g = y.getString("gemeldet");
        if (g != null) {
            try {
                f.gemeldet(Instant.parse(g));
            } catch (DateTimeParseException e) {
                log.warning(T.t("post/{0}.yml: gemeldet ist kein Zeitpunkt: {1}", id, g));
            }
        }
        y.getStringList("erledigt").forEach(f::merken);
        for (Map<?, ?> m : y.getMapList("briefe")) {
            try {
                if (!f.einwerfen(Brief.ausMap(m))) log.warning(T.t("post/{0}.yml: mehr als {1} Briefe", id, Postfach.GROESSE));
            } catch (IllegalArgumentException e) {
                log.warning(T.t("post/{0}.yml: {1}", id, e.getMessage()));
                Standdatei.aufheben(d.toFile(), log);
            }
        }
        f.gespeichert();
        return f;
    }

    private void speichern(UUID id, Postfach f) {
        Path d = datei(id);
        try {
            if (f.alle().isEmpty() && f.erledigte().isEmpty()) {
                Files.deleteIfExists(d);
            } else {
                Files.createDirectories(ordner);
                YamlConfiguration y = new YamlConfiguration();
                y.options().setHeader(List.of(T.t("Briefe für {0} (Pfotenhain). Geschenke stehen als Base64 unter anhang.", Optional.ofNullable(Bukkit.getOfflinePlayer(id).getName()).orElse(id.toString()))));
                if (f.gemeldet() != null) y.set("gemeldet", f.gemeldet().toString());
                y.set("erledigt", List.copyOf(f.erledigte()));
                y.set("briefe", f.alle().stream().map(Brief::alsMap).toList());
                Standdatei.schreiben(d.toFile(), y);
            }
            f.gespeichert();
        } catch (IOException e) {
            log.warning(T.t("Konnte die Post von {0} nicht speichern: {1}", id, e.getMessage()));
        }
    }

    /** Speichert geänderte Postfächer und vergisst die von Spielern, die nicht da sind. */
    public void speichern() {
        Iterator<Map.Entry<UUID, Postfach>> it = faecher.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Postfach> e = it.next();
            if (e.getValue().geaendert()) speichern(e.getKey(), e.getValue());
            if (Bukkit.getPlayer(e.getKey()) == null && !e.getValue().geaendert()) it.remove();
        }
    }

    public void stop() {
        for (Map.Entry<UUID, Postfach> e : faecher.entrySet()) {
            if (e.getValue().geaendert()) speichern(e.getKey(), e.getValue());
        }
        faecher.clear();
    }

    // ---- Zustellen ----------------------------------------------------------------------------------

    private static String neueId() {
        return Long.toString(System.currentTimeMillis(), 36) + "-" + Integer.toString(ThreadLocalRandom.current().nextInt(1 << 20), 36);
    }

    /** Wirft einen Brief ein. @return false, wenn der Briefkasten voll ist */
    public boolean einwerfen(UUID an, Brief b) {
        Postfach f = fach(an);
        if (!f.einwerfen(b)) return false;
        Player p = Bukkit.getPlayer(an);
        if (p != null && b.angekommen(jetzt())) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (p.isOnline()) melden(p);
            });
        }
        return true;
    }

    /** Ein Brief aus einer Vorlage, Platzhalter ausgefüllt, Geschenk eingepackt. */
    private Brief brief(BriefVorlagen.Vorlage v, String von, Map<String, String> werte, Bewohner b, Instant ankunft) {
        BriefVorlagen.Vorlage f = v.fuellen(werte);
        ItemStack g = geschenk(f.geschenk(), b);
        return new Brief(neueId(), von, null, f.titel(), f.seiten(), g == null ? null : verpacken(g), jetzt(), ankunft, false);
    }

    private Map<String, String> werte(UUID spieler, String spielerName, String npc, Bewohner b, int jahr) {
        Map<String, String> w = new HashMap<>(platzhalter(Bukkit.getPlayer(spieler)));
        Optional<Stadt> s = staedte.stadt(spieler);
        w.put("spieler", spielerName);
        w.put("npc", npc);
        w.put("stadt", dorf);
        w.put("meine_stadt", s.map(Stadt::name).orElse(dorf));
        w.put("jahr", String.valueOf(jahr));
        w.put("datum", Formate.tagMonat(uhr.get()));
        // in der eigenen Stadt gilt das beigebrachte Lieblingswort
        w.put("spruch", b == null ? "" : s.flatMap(st -> st.nachbar(b.id())).map(Stadt.Nachbar::spruch).orElse(b.spruch()));
        List<String> andere = s.map(Stadt::nachbarn).orElse(List.of()).stream()
                .filter(n -> b == null || !n.id().equals(b.id()))
                .flatMap(n -> katalog.bewohner(n.id()).stream()).map(Bewohner::name).toList();
        w.put("nachbar", andere.isEmpty() ? figurName.apply("mira") : andere.get(ThreadLocalRandom.current().nextInt(andere.size())));
        return w;
    }

    /** Schickt einen Brief einer Figur ("mira", "willkommen"), falls es eine Vorlage gibt. */
    private boolean figurBrief(Player p, String figur, String anlass, int jahr, Instant ankunft) {
        Optional<BriefVorlagen.Vorlage> v = vorlagen.figur(figur, anlass, ThreadLocalRandom.current());
        if (v.isEmpty()) return false;
        String name = figurName.apply(figur);
        return einwerfen(p.getUniqueId(), brief(v.get(), name, werte(p.getUniqueId(), p.getName(), name, null, jahr), null, ankunft));
    }

    /** Schickt einen Brief eines Nachbarn, falls sein Charakter eine Vorlage für den Anlass hat. */
    private boolean bewohnerBrief(Player p, Bewohner b, String anlass, int jahr, Instant ankunft) {
        return bewohnerBrief(p.getUniqueId(), p.getName(), b, anlass, jahr, Map.of(), ankunft);
    }

    /** Wie oben, auch für Spieler, die gerade nicht online sind; {@code extra} = weitere Platzhalter. */
    private boolean bewohnerBrief(UUID an, String name, Bewohner b, String anlass, int jahr, Map<String, String> extra,
                                  Instant ankunft) {
        Optional<BriefVorlagen.Vorlage> v = vorlagen.bewohner(b.charakter().id(), anlass, ThreadLocalRandom.current());
        if (v.isEmpty()) {
            log.warning(T.t("briefe.yml: bewohner.{0}.{1} fehlt", b.charakter().id(), anlass));
            return false;
        }
        Map<String, String> w = werte(an, name, b.name(), b, jahr);
        w.putAll(extra);
        return einwerfen(an, brief(v.get(), b.name(), w, b, ankunft));
    }

    /**
     * Ein Nachbar ist weitergezogen: Abschiedsbrief an die Gründer:in der alten Stadt, mit dem
     * Lieblingsmöbel als Geschenk (Vorlage {@code bewohner.<charakter>.abschied}). Kommt mit der nächsten Runde.
     */
    public void abschied(Stadt alt, Bewohner b) {
        if (!aktiv) return;
        ZonedDateTime jetzt = uhr.get();
        bewohnerBrief(alt.besitzer(), alt.besitzerName(), b, "abschied", jetzt.getYear(), Map.of(),
                zustellung.naechste(jetzt).toInstant());
    }

    /**
     * Ein ehemaliger Nachbar hat ein neues Zuhause gefunden und schickt der alten Stadt eine Postkarte
     * (mit dem Lieblingswort, das er jetzt sagt: Ein beigebrachtes zieht mit um).
     */
    public void postkarte(Stadt alt, Bewohner b, Stadt neu) {
        if (!aktiv) return;
        ZonedDateTime jetzt = uhr.get();
        String spruch = neu.nachbar(b.id()).map(Stadt.Nachbar::spruch).orElse(b.spruch());
        bewohnerBrief(alt.besitzer(), alt.besitzerName(), b, "postkarte", jetzt.getYear(),
                Map.of("neue_stadt", neu.name(), "spruch", spruch), zustellung.naechste(jetzt).toInstant());
    }

    /** Nachbarn in der Stadt des Spielers, die ihn mindestens gut kennen ("Bekannte"). */
    private List<Bewohner> bekannte(Player p) {
        Spielstand st = staende.get(p);
        return staedte.stadt(p.getUniqueId()).map(Stadt::nachbarn).orElse(List.of()).stream()
                .flatMap(n -> katalog.bewohner(n.id()).stream())
                .filter(b -> st.beziehungen().containsKey(b.id()) && st.beziehung(b.id()).punkte() >= Freundschaft.AB[1])
                .toList();
    }

    /**
     * Mira gratuliert zur besten Stadtnote bisher (Vorlage {@code figuren.mira.stadtnote.<pfoten>}).
     * Geht auch, wenn die Gründer:in gerade nicht da ist; jede Note gibt es nur einmal.
     */
    public boolean stadtnote(UUID spieler, String spielerName, int pfoten) {
        String anlass = "stadtnote." + pfoten;
        if (!aktiv || vorlagen.figur("mira", anlass, ThreadLocalRandom.current()).isEmpty()) return false;
        if (!fach(spieler).merken(anlass)) return false;
        BriefVorlagen.Vorlage v = vorlagen.figur("mira", anlass, ThreadLocalRandom.current()).orElseThrow();
        String name = figurName.apply("mira");
        return einwerfen(spieler, brief(v, name, werte(spieler, spielerName, name, null, uhr.get().getYear()), null, jetzt()));
    }

    /**
     * Ein Brief einer Figur (Vorlage {@code figuren.<figur>.<anlass>}) an jemanden, der nicht online sein
     * muss, z. B. nach einem Wettbewerb. Kommt mit der nächsten Runde.
     *
     * @param extra weitere Platzhalter
     * @return false, wenn die Post aus ist, die Vorlage fehlt oder der Briefkasten voll ist
     */
    public boolean figurBrief(UUID an, String name, String figur, String anlass, Map<String, String> extra) {
        if (!aktiv) return false;
        Optional<BriefVorlagen.Vorlage> v = vorlagen.figur(figur, anlass, ThreadLocalRandom.current());
        if (v.isEmpty()) {
            if (fehlendGemeldet.add(figur + "." + anlass)) log.warning(T.t("briefe.yml: figuren.{0}.{1} fehlt", figur, anlass));
            return false;
        }
        String von = figurName.apply(figur);
        Map<String, String> w = werte(an, name, von, null, uhr.get().getYear());
        w.putAll(extra);
        return einwerfen(an, brief(v.get(), von, w, null, zustellung.naechste(uhr.get()).toInstant()));
    }

    /** Nach dem Gründen: Mira schreibt gleich (der Brief liegt schon im neuen Briefkasten). */
    public void nachGruendung(Player p, Stadt s) {
        if (!aktiv) return;
        aufstellen(s);
        if (fach(p.getUniqueId()).merken("willkommen")) {
            figurBrief(p, "mira", "willkommen", uhr.get().getYear(), jetzt());
        }
    }

    /** Nach jeder Ankunft in einer Stadt: Briefkasten aufstellen (auch in Städten von vor 0.5). */
    public void nachAnkunft(Player p, Stadt s) {
        if (aktiv) kastenPruefen(s);
    }

    /** Stellt den Briefkasten auf, wenn er fehlt, und zündet die Kerze an, wenn Post da ist. */
    private void kastenPruefen(Stadt s) {
        aufstellen(s);
        Player besitzer = Bukkit.getPlayer(s.besitzer());
        if (besitzer != null) kerze(s, !fach(s.besitzer()).angekommen(jetzt()).isEmpty());
    }

    /** Der Briefkasten, wie er stehen soll (für den Wiederaufbau). */
    public List<Wiederaufbau.Bau> bauten(Stadt s) {
        if (!aktiv) return List.of();
        int[] o = ort(s);
        return List.of(new Wiederaufbau.Bau(T.t("Briefkasten"), List.of(new Wiederaufbau.Stelle(o[0], StadtLayout.BODEN + 1, o[1], PFOSTEN),
                new Wiederaufbau.Stelle(o[0], StadtLayout.BODEN + 2, o[1], Material.BARREL)), fehlt -> kastenPruefen(s)));
    }

    /** Was hier passiert, kommt ins Tagebuch. */
    public void tagebuch(Notiz tagebuch) {
        this.tagebuch = tagebuch == null ? Notiz.KEINE : tagebuch;
    }

    /** Bücher, die man nicht verschicken kann (das Tagebuch bleibt bei seiner Gründer:in). */
    public void keinBrief(java.util.function.Predicate<ItemStack> keinBrief) {
        this.keinBrief = keinBrief == null ? st -> false : keinBrief;
    }

    /**
     * Briefe zu einem Fest (einmal pro Fest und Jahr): von jeder Figur mit einer Vorlage
     * {@code fest.<fest>} und von Nachbarn, die den Spieler kennen. Kommen sofort an.
     *
     * @param probe zum Ausprobieren erzwungen (eigener Merker, damit die echten Briefe noch kommen)
     */
    public void festBriefe(Player p, String fest, int jahr, boolean probe) {
        if (!aktiv || !fach(p.getUniqueId()).merken("fest." + fest + "." + jahr + (probe ? ".probe" : ""))) return;
        String anlass = "fest." + fest;
        for (String figur : vorlagen.figurenMit(anlass)) figurBrief(p, figur, anlass, jahr, jetzt());
        for (Bewohner b : bekannte(p)) bewohnerBrief(p, b, anlass, jahr, jetzt());
    }

    /** Geburtstagsbriefe von Mira und den Nachbarn, die den Spieler kennen (einmal im Jahr). */
    public void geburtstagsBriefe(Player p, int jahr) {
        if (!aktiv || !fach(p.getUniqueId()).merken("geburtstag." + jahr)) return;
        for (String figur : vorlagen.figurenMit("geburtstag")) figurBrief(p, figur, "geburtstag", jahr, jetzt());
        for (Bewohner b : bekannte(p)) bewohnerBrief(p, b, "geburtstag", jahr, jetzt());
    }

    /** Nach einem tollen oder guten Geschenk schreibt ein Nachbar manchmal (mit der nächsten Runde). */
    public void nachGeschenk(Player p, Bewohner b, Geschmack.Reaktion r) {
        if (!aktiv || (r != Geschmack.Reaktion.TOLL && r != Geschmack.Reaktion.GUT)) return;
        if (ThreadLocalRandom.current().nextInt(100) >= dankProzent) return;
        bewohnerBrief(p, b, "dank", uhr.get().getYear(), zustellung.naechste(uhr.get()).toInstant());
    }

    /** Kann Otto diesem Spieler gerade etwas bringen? (Post an und Briefkasten nicht voll) */
    public boolean nimmtAn(UUID spieler) {
        return aktiv && !fach(spieler).voll();
    }

    /**
     * Ein Paket von einer Figur: ein Brief aus der Vorlage {@code figuren.<figur>.<anlass>} mit
     * {@code inhalt} als Beilage (oder ohne, wenn {@code null}). Otto bringt es mit der nächsten Runde.
     *
     * @param extra weitere Platzhalter, z. B. {@code moebel}
     * @return wann es ankommt; leer, wenn die Post aus ist, die Vorlage fehlt oder der Briefkasten voll ist
     */
    public Optional<ZonedDateTime> paket(Player p, String figur, String anlass, Map<String, String> extra, ItemStack inhalt) {
        if (!aktiv) return Optional.empty();
        Optional<BriefVorlagen.Vorlage> v = vorlagen.figur(figur, anlass, ThreadLocalRandom.current());
        if (v.isEmpty()) {
            log.warning(T.t("briefe.yml: figuren.{0}.{1} fehlt, das Paket bleibt bei der Post", figur, anlass));
            return Optional.empty();
        }
        String name = figurName.apply(figur);
        Map<String, String> w = werte(p.getUniqueId(), p.getName(), name, null, uhr.get().getYear());
        w.putAll(extra);
        BriefVorlagen.Vorlage f = v.get().fuellen(w);
        ZonedDateTime ankunft = zustellung.naechste(uhr.get());
        Brief b = new Brief(neueId(), name, null, f.titel(), f.seiten(), inhalt == null ? null : verpacken(inhalt), jetzt(),
                ankunft.toInstant(), false);
        return einwerfen(p.getUniqueId(), b) ? Optional.of(ankunft) : Optional.empty();
    }

    /** Für Admins: Alles, was unterwegs ist, kommt sofort an. @return wie viele Briefe */
    public int sofortZustellen() {
        Instant jetzt = jetzt();
        int n = 0;
        for (Player p : Bukkit.getOnlinePlayers()) n += fach(p.getUniqueId()).sofort(jetzt);
        run();
        return n;
    }

    // ---- Melden -------------------------------------------------------------------------------------

    @Override
    public void run() {
        if (!aktiv) return;
        for (Player p : Bukkit.getOnlinePlayers()) melden(p);
        speichern();
    }

    /** Meldet neu angekommene Briefe und zündet die Kerze auf dem Briefkasten an. */
    private void melden(Player p) {
        Instant jetzt = jetzt();
        Postfach f = fach(p.getUniqueId());
        List<Brief> neu = f.neuMelden(jetzt);
        staedte.stadt(p.getUniqueId()).ifPresent(s -> kerze(s, !f.angekommen(jetzt).isEmpty()));
        if (neu.isEmpty()) return;
        List<String> von = neu.stream().map(Brief::von).distinct().toList();
        String was = neu.size() == 1 ? T.t("einen Brief") : T.t("{0} Briefe", neu.size());
        p.sendMessage(Component.text("✉ ", POST).append(Component.text(T.t("Otto hat dir {0} gebracht", was), POST))
                .append(Component.text(T.t(" (von {0})", BewohnerKatalog.aufzaehlung(von)), GRAU)));
        if (neu.stream().anyMatch(Brief::spaet)) {
            p.sendMessage(Component.text(T.t("  Otto war etwas später dran. Er musste unterwegs etwas Glänzendes ansehen."), GRAU));
        }
        p.sendMessage(Component.text("  " + (staedte.stadt(p.getUniqueId()).isPresent()
                ? T.t("Die Post liegt in deinem Briefkasten vor dem Haus. Auch Otto in der Lindengasse gibt sie dir.")
                : T.t("Die Post wartet bei Otto in der Lindengasse.")), GRAU));
        beutel.klang(p, "jingle.brief");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (!aktiv) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            Instant jetzt = jetzt();
            Postfach f = fach(p.getUniqueId());
            List<Brief> neu = f.neuMelden(jetzt);
            int da = f.angekommen(jetzt).size();
            if (da == 0) return;
            String text = da == 1 ? T.t("In deinem Briefkasten liegt ein Brief") : T.t("In deinem Briefkasten liegen {0} Briefe", da);
            if (!neu.isEmpty()) text += neu.size() == da ? T.t(" (neu!)") : T.t(" ({0} neu)", neu.size());
            p.sendMessage(Component.text("✉ ", POST).append(Component.text(text + ".", POST)));
            if (!neu.isEmpty()) beutel.klang(p, "jingle.brief");
        }, 100L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        entwuerfe.remove(id);
        Postfach f = faecher.remove(id);
        if (f != null && f.geaendert()) speichern(id, f);
    }

    // ---- Der Briefkasten vor dem Haus ---------------------------------------------------------------

    /** Wo der Briefkasten steht (x, z in der Welt): zwei rechts und sieben vor der Hausmitte. */
    public int[] ort(Stadt s) {
        int[] m = staedte.hausMitte(s);
        return new int[]{m[0] + RECHTS, m[1] + VORNE};
    }

    /** Stellt den Briefkasten auf, wenn dort Platz ist und die Chunks geladen sind. */
    public void aufstellen(Stadt s) {
        World w = staedte.welt();
        if (w == null || !s.gebaut()) return;
        int[] o = ort(s);
        if (!w.isChunkLoaded(o[0] >> 4, o[1] >> 4)) return;
        Block boden = w.getBlockAt(o[0], StadtLayout.BODEN, o[1]);
        Block pfosten = boden.getRelative(BlockFace.UP);
        Block fass = pfosten.getRelative(BlockFace.UP);
        if (pfosten.getType() == PFOSTEN && fass.getType() == Material.BARREL) return;
        if (!boden.getType().isSolid() || !frei(pfosten) || !frei(fass)) return;
        pfosten.setType(PFOSTEN, false);
        Halt.nachbessern(pfosten);
        fass.setBlockData(Bukkit.createBlockData("minecraft:barrel[facing=south]"), false);
    }

    private static boolean frei(Block b) {
        return b.isEmpty() || (b.isReplaceable() && !b.isLiquid());
    }

    /** Rote Kerze auf dem Briefkasten = Post ist da. */
    private void kerze(Stadt s, boolean post) {
        World w = staedte.welt();
        if (w == null || !s.gebaut()) return;
        int[] o = ort(s);
        if (!w.isChunkLoaded(o[0] >> 4, o[1] >> 4)) return;
        Block fass = w.getBlockAt(o[0], StadtLayout.BODEN + 2, o[1]);
        if (fass.getType() != Material.BARREL || fass.getRelative(BlockFace.DOWN).getType() != PFOSTEN) return;
        Block k = fass.getRelative(BlockFace.UP);
        if (post && k.isEmpty()) {
            BlockData d = Bukkit.createBlockData("minecraft:red_candle[candles=1,lit=true]");
            k.setBlockData(d, false);
        } else if (!post && k.getType() == KERZE) {
            k.setType(Material.AIR, false);
        }
    }

    /** Gehört der Block zu einem Briefkasten? Dann die Stadt, sonst null. */
    private Stadt briefkastenVon(Block b) {
        if (!aktiv || !staedte.istStadtwelt(b.getWorld())) return null;
        int dy = b.getY() - StadtLayout.BODEN;
        if (dy < 1 || dy > 3) return null;
        Block fass = b.getWorld().getBlockAt(b.getX(), StadtLayout.BODEN + 2, b.getZ());
        if (fass.getType() != Material.BARREL || fass.getRelative(BlockFace.DOWN).getType() != PFOSTEN) return null;
        if (dy == 3 && b.getType() != KERZE) return null;
        Stadt s = staedte.stadtBei(b.getLocation()).orElse(null);
        if (s == null || !s.gebaut()) return null;
        int[] o = ort(s);
        return b.getX() == o[0] && b.getZ() == o[1] ? s : null;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onKlick(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Stadt s = briefkastenVon(e.getClickedBlock());
        if (s == null) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (s.besitzer().equals(p.getUniqueId())) {
            oeffnen(p);
        } else {
            p.sendActionBar(Component.text(T.t("✉ Der Briefkasten von {0}. Briefe an {1} gibst du bei Otto in der Lindengasse ab.", s.besitzerName(), s.besitzerName()), GRAU));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAbbau(BlockBreakEvent e) {
        if (briefkastenVon(e.getBlock()) == null) return;
        e.setCancelled(true);
        e.getPlayer().sendActionBar(Component.text(T.t("✉ Der Briefkasten bleibt, wo er ist. Otto kennt den Weg."), GRAU));
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplosion(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> briefkastenVon(b) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplosion(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> briefkastenVon(b) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onKolben(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> briefkastenVon(b) != null)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onKolben(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> briefkastenVon(b) != null)) e.setCancelled(true);
    }

    // ---- Briefkasten-Menü ---------------------------------------------------------------------------

    /** Öffnet den eigenen Briefkasten (vor dem Haus oder bei Otto). */
    public void oeffnen(Player p) {
        Menue m = new Menue(4, T.t("Briefkasten"), "otto");
        zeichnen(p, m);
        m.oeffnen(p);
    }

    private void zeichnen(Player p, Menue m) {
        for (int i = 0; i < 36; i++) m.set(i, null);
        m.mulden(0, Postfach.GROESSE - 1);
        Instant jetzt = jetzt();
        Postfach f = fach(p.getUniqueId());
        List<Brief> da = f.angekommen(jetzt);
        for (int i = 0; i < da.size() && i < Postfach.GROESSE; i++) {
            Brief b = da.get(i);
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text(T.t("Von {0}", b.von()), NamedTextColor.WHITE));
            lore.add(Component.text(T.t("Angekommen am {0}", Formate.tagMonat(b.ankunft().atZone(uhr.get().getZone()))), GRAU));
            if (b.mitGeschenk()) lore.add(Component.text(T.t("Mit Geschenk!"), Geldbeutel.FARBE));
            lore.add(Component.text(T.t("Klicken: herausnehmen"), GRAU));
            m.set(i, items.icon(b.mitGeschenk() ? "brief_geschenk" : "brief", Component.text(b.titel(), NAME), lore),
                    e -> nehmen(p, m, b.id()));
        }
        List<Brief> unterwegs = f.unterwegs(jetzt);
        List<Component> info = new ArrayList<>();
        info.add(Component.text(da.isEmpty() ? T.t("Gerade ist nichts da.") : da.size() == 1 ? T.t("Ein Brief ist da.") : T.t("{0} Briefe sind da.", da.size()),
                NamedTextColor.WHITE));
        if (!unterwegs.isEmpty()) {
            info.add(Component.text(T.t("{0} unterwegs.", (unterwegs.size() == 1 ? T.t("Ein Brief ist") : T.t("{0} Briefe sind", unterwegs.size()))), GRAU));
        }
        info.add(Component.text(T.t("Otto kommt {0}.", naechsteRunde(p)), GRAU));
        info.add(Component.text(T.t("Platz für {0} Briefe.", Postfach.GROESSE), GRAU));
        m.set(31, items.icon("brief", Component.text(T.t("Dein Briefkasten"), POST), info));
        if (!da.isEmpty()) {
            m.set(35, items.icon("knopf_ok", Component.text(T.t("Alle herausnehmen"), Geldbeutel.FARBE),
                    List.of(Component.text(T.t("So viele, wie ins Inventar passen"), GRAU))), e -> alleNehmen(p, m));
        }
    }

    private void nehmen(Player p, Menue m, String id) {
        if (!herausgeben(p, id)) {
            p.sendActionBar(Component.text(T.t("✉ In deinem Inventar ist kein Platz mehr."), GRAU));
            beutel.klang(p, "ui.fehler");
        } else {
            beutel.klang(p, "ui.seite");
        }
        zeichnen(p, m);
        staedte.stadt(p.getUniqueId()).ifPresent(s -> kerze(s, !fach(p.getUniqueId()).angekommen(jetzt()).isEmpty()));
    }

    private void alleNehmen(Player p, Menue m) {
        int n = 0;
        for (Brief b : fach(p.getUniqueId()).angekommen(jetzt())) {
            if (!herausgeben(p, b.id())) break;
            n++;
        }
        if (n > 0) beutel.klang(p, "ui.seite");
        else beutel.klang(p, "ui.fehler");
        zeichnen(p, m);
        staedte.stadt(p.getUniqueId()).ifPresent(s -> kerze(s, !fach(p.getUniqueId()).angekommen(jetzt()).isEmpty()));
    }

    /** Gibt einen Brief (als Buch) samt Geschenk heraus, wenn genug Platz im Inventar ist. */
    private boolean herausgeben(Player p, String id) {
        Instant jetzt = jetzt();
        Postfach f = fach(p.getUniqueId());
        Brief b = f.brief(id).filter(x -> x.angekommen(jetzt)).orElse(null);
        if (b == null) return true;
        ItemStack anhang = b.mitGeschenk() ? auspacken(b.anhang()) : null;
        if (freieFaecher(p.getInventory()) < (anhang == null ? 1 : 2)) return false;
        f.nehmen(id, jetzt);
        p.getInventory().addItem(buch(b));
        if (anhang != null) geben.accept(p, anhang);
        else if (b.mitGeschenk()) p.sendMessage(Component.text(T.t("✉ Das Geschenk in diesem Brief ließ sich leider nicht mehr auspacken."), GRAU));
        return true;
    }

    private static int freieFaecher(PlayerInventory inv) {
        int n = 0;
        for (ItemStack st : inv.getStorageContents()) {
            if (st == null || st.getType().isAir()) n++;
        }
        return n;
    }

    /** Der Brief als signiertes Buch. */
    public ItemStack buch(Brief b) {
        ItemStack st = new ItemStack(Material.WRITTEN_BOOK);
        st.editMeta(BookMeta.class, meta -> {
            meta.title(Component.text(b.titel()));
            meta.author(Component.text(b.von()));
            meta.setGeneration(BookMeta.Generation.ORIGINAL);
            List<Component> seiten = new ArrayList<>();
            for (String s : b.seiten()) seiten.add(Component.text(s));
            if (seiten.isEmpty()) seiten.add(Component.empty());
            meta.pages(seiten);
            meta.getPersistentDataContainer().set(briefKey, PersistentDataType.STRING, b.id());
        });
        return st;
    }

    static String verpacken(ItemStack st) {
        return Base64.getEncoder().encodeToString(st.serializeAsBytes());
    }

    private ItemStack auspacken(String base64) {
        try {
            return ItemStack.deserializeBytes(Base64.getDecoder().decode(base64));
        } catch (RuntimeException e) {
            log.warning(T.t("Ein Geschenk in einem Brief ließ sich nicht auspacken: {0}", e.getMessage()));
            return null;
        }
    }

    /**
     * "CAKE", "COOKIE 8", "feuerwerk 6", "dankeschoen" (aus der Liste des Nachbarn) oder
     * "lieblingsmoebel" (das Lieblingsmöbel des Nachbarn) → Gegenstand.
     */
    private ItemStack geschenk(String eintrag, Bewohner b) {
        if (eintrag == null || eintrag.isBlank()) return null;
        String e = eintrag;
        if (e.equals(BriefVorlagen.LIEBLINGSMOEBEL)) {
            if (b != null && b.moebel() != null) return gegenstand.apply(b.moebel());
            e = BriefVorlagen.DANKESCHOEN;
        }
        if (e.equals(BriefVorlagen.DANKESCHOEN)) {
            List<String> liste = b == null ? List.of() : b.charakter().dankeschoen();
            if (liste.isEmpty()) return null;
            e = liste.get(ThreadLocalRandom.current().nextInt(liste.size()));
        }
        String[] t = e.trim().split("\\s+");
        if (t[0].equalsIgnoreCase("feuerwerk")) {
            int menge = t.length > 1 && t[1].matches("[0-9]{1,2}") ? Math.max(1, Math.min(64, Integer.parseInt(t[1]))) : 4;
            return feuerwerk(menge);
        }
        ItemStack st = gegenstand.apply(e);
        if (st == null) log.warning(T.t("briefe.yml: Geschenk \"{0}\" ist kein Gegenstand", e));
        return st;
    }

    /** Bunte Raketen. */
    public static ItemStack feuerwerk(int menge) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        ItemStack st = new ItemStack(Material.FIREWORK_ROCKET, menge);
        st.editMeta(FireworkMeta.class, m -> {
            m.setPower(2);
            m.addEffect(FireworkEffect.builder()
                    .with(r.nextBoolean() ? FireworkEffect.Type.BALL_LARGE : FireworkEffect.Type.STAR)
                    .withColor(FARBEN[r.nextInt(FARBEN.length)], FARBEN[r.nextInt(FARBEN.length)])
                    .withFade(FARBEN[r.nextInt(FARBEN.length)])
                    .trail(true).flicker(r.nextBoolean()).build());
        });
        return st;
    }

    // ---- Otto: Briefe schreiben ---------------------------------------------------------------------

    /** Ein Brief, den ein Spieler gerade bei Otto abgibt. */
    private static final class Entwurf {
        final ItemStack buch;
        final String titel;
        final List<String> seiten;
        int fach;
        Empfaenger an;
        boolean fertig;

        Entwurf(ItemStack buch, int fach, String titel, List<String> seiten) {
            this.buch = buch;
            this.fach = fach;
            this.titel = titel;
            this.seiten = seiten;
        }
    }

    /** Ein Spieler (spieler gesetzt) oder ein Nachbar aus der eigenen Stadt (bewohner gesetzt). */
    private record Empfaenger(UUID spieler, Bewohner bewohner, String name) {
    }

    /** Dialog-Aktionen bei Otto: post:schreiben, post:abholen, post:papier. */
    public void aktion(Player p, String arg) {
        String was = arg.isBlank() ? "" : arg.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        if (!aktiv) {
            dialogs.redirect(p, "otto.post.aus");
            return;
        }
        switch (was) {
            case "schreiben" -> schreiben(p);
            case "abholen" -> {
                if (fach(p.getUniqueId()).angekommen(jetzt()).isEmpty()) {
                    dialogs.setVar(p, "otto_kommt", naechsteRunde(p));
                    dialogs.redirect(p, "otto.abholen.leer");
                    return;
                }
                dialogs.end(p, true);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (p.isOnline()) oeffnen(p);
                });
            }
            case "papier" -> {
                if (!beutel.bezahlen(p, papierPreis)) {
                    dialogs.redirect(p, "otto.papier.pleite");
                    return;
                }
                geben.accept(p, briefpapier());
                dialogs.redirect(p, "otto.papier.danke");
            }
            default -> log.warning(T.t("Dialog-Aktion post: unbekannt: {0}", arg));
        }
    }

    /** Platzhalter für Ottos Dialoge und Briefe (ohne Spieler: Zeiten nach der Uhr des Servers). */
    public Map<String, String> platzhalter(Player p) {
        int versatz = versatz(p);
        Map<String, String> v = new HashMap<>();
        v.put("porto", Eicheln.format(porto));
        v.put("papier_preis", Eicheln.format(papierPreis));
        v.put("runden", stunden(zustellung.runden(), versatz));
        v.put("runden_sonntag", zustellung.sonntags().isEmpty() ? T.t("gar nicht") : stunden(zustellung.sonntags(), versatz));
        return v;
    }

    /** Um so viele Minuten geht die Uhr dieses Spielers der des Servers voraus (0 ohne Spieler). */
    private int versatz(Player p) {
        return p == null ? 0 : GameClock.versatz(uhr.get(), zone.apply(p));
    }

    /** [9, 13, 18] → "um 9, um 13 und um 18 Uhr", auf einer Uhr, die um versatz Minuten vorgeht */
    static String stunden(List<Integer> s, int versatz) {
        if (s.isEmpty()) return T.t("sofort");
        List<String> teile = s.stream().map(h -> Math.floorMod(h * 60 + versatz, 24 * 60)).sorted()
                .map(m -> T.t("um {0}", Formate.stunde(m / 60, m % 60))).toList();
        return T.t("{0} Uhr", Formate.aufzaehlung(teile));
    }

    /** "heute um 13 Uhr", "morgen um 9 Uhr", "am Montag um 9 Uhr", so wie es auf der Uhr dieses Spielers steht */
    public String wann(Player p, ZonedDateTime ankunft) {
        ZoneId hier = zone.apply(p);
        ZonedDateTime t = ankunft.withZoneSameInstant(hier);
        LocalDate heute = uhr.get().withZoneSameInstant(hier).toLocalDate();
        String tag = t.toLocalDate().equals(heute) ? T.t("heute") : t.toLocalDate().equals(heute.plusDays(1)) ? T.t("morgen")
                : T.t("am {0}", Formate.wochentag(t.getDayOfWeek()));
        return T.t("{0} um {1} Uhr", tag, Formate.stunde(t.getHour(), t.getMinute()));
    }

    private ItemStack briefpapier() {
        ItemStack st = new ItemStack(Material.WRITABLE_BOOK);
        st.editMeta(m -> {
            papierText().schreiben(m);
            m.getPersistentDataContainer().set(papierKey, PersistentDataType.BYTE, (byte) 1);
        });
        return st;
    }

    private static Beschriftung papierText() {
        return new Beschriftung(Component.text(T.t("Briefpapier"), NAME).decoration(TextDecoration.ITALIC, false),
                List.of(Component.text(T.t(PAPIER_HINWEIS), GRAU).decoration(TextDecoration.ITALIC, false)), true);
    }

    /**
     * Name und Tooltip von Ottos Briefpapier (leer bei allem anderen, auch bei selbst gebastelten Büchern).
     * Wer sein Papier am Amboss umbenannt hat, behält den Namen.
     */
    public Optional<Beschriftung> beschriftung(ItemStack st) {
        if (st.getType() != Material.WRITABLE_BOOK) return Optional.empty();
        ItemMeta meta = st.getItemMeta();
        if (!meta.getPersistentDataContainer().has(papierKey, PersistentDataType.BYTE)) {
            // Briefpapier aus 1.0 trägt noch keine Markierung, aber den deutschen Hinweis im Tooltip
            List<Component> zeilen = meta.lore();
            if (zeilen == null || zeilen.size() != 1
                    || !PlainTextComponentSerializer.plainText().serialize(zeilen.getFirst()).equals(PAPIER_HINWEIS)) {
                return Optional.empty();
            }
        }
        Beschriftung heute = papierText();
        Component name = meta.hasDisplayName() ? meta.displayName() : null;
        boolean umbenannt = name != null && !NAME.equals(name.color());
        return Optional.of(umbenannt ? new Beschriftung(name, heute.zeilen(), true) : heute);
    }

    private void schreiben(Player p) {
        PlayerInventory inv = p.getInventory();
        if (keinBrief.test(inv.getItemInMainHand())) {
            dialogs.redirect(p, "otto.schreiben.tagebuch");
            return;
        }
        Entwurf e = entwurf(inv.getItemInMainHand(), inv.getHeldItemSlot());
        if (e == null) {
            dialogs.redirect(p, "otto.schreiben.keinbuch");
            return;
        }
        if (e.seiten.size() > SEITEN_MAX) {
            dialogs.redirect(p, "otto.schreiben.zulang");
            return;
        }
        if (empfaenger(p).isEmpty()) {
            dialogs.redirect(p, "otto.schreiben.niemand");
            return;
        }
        entwuerfe.put(p.getUniqueId(), e);
        dialogs.end(p, true);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) empfaengerMenue(p, 0);
        });
    }

    /** Ein Buch mit Text in der Hand → Entwurf, sonst null. */
    private static Entwurf entwurf(ItemStack hand, int fach) {
        if (hand == null) return null;
        String titel = "";
        List<String> seiten = new ArrayList<>();
        if (hand.getType() == Material.WRITABLE_BOOK && hand.getItemMeta() instanceof WritableBookMeta m) {
            seiten.addAll(m.getPages());
        } else if (hand.getType() == Material.WRITTEN_BOOK && hand.getItemMeta() instanceof BookMeta m) {
            for (Component c : m.pages()) seiten.add(PlainTextComponentSerializer.plainText().serialize(c));
            if (m.hasTitle()) titel = m.getTitle();
        } else {
            return null;
        }
        while (!seiten.isEmpty() && seiten.getLast().isBlank()) seiten.removeLast();
        if (seiten.isEmpty()) return null;
        return new Entwurf(hand.clone(), fach, titel == null ? "" : titel, List.copyOf(seiten));
    }

    /** An wen man schreiben kann: Nachbarn der eigenen Stadt, Freunde, wer einen als Freund hat, wer online ist. */
    private List<Empfaenger> empfaenger(Player p) {
        UUID ich = p.getUniqueId();
        List<Empfaenger> out = new ArrayList<>();
        Optional<Stadt> meine = staedte.stadt(ich);
        meine.ifPresent(s -> s.nachbarn().forEach(n -> katalog.bewohner(n.id())
                .ifPresent(b -> out.add(new Empfaenger(null, b, b.name())))));
        Map<UUID, String> spieler = new LinkedHashMap<>();
        meine.ifPresent(s -> s.freunde().forEach(id -> name(id).ifPresent(n -> spieler.put(id, n))));
        for (Stadt s : staedte.alle()) {
            if (s.istFreund(ich)) spieler.put(s.besitzer(), s.besitzerName());
        }
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (!o.equals(p) && p.canSee(o)) spieler.putIfAbsent(o.getUniqueId(), o.getName());
        }
        spieler.remove(ich);
        spieler.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER))
                .forEach(e -> out.add(new Empfaenger(e.getKey(), null, e.getValue())));
        return out;
    }

    private Optional<String> name(UUID id) {
        Optional<String> s = staedte.stadt(id).map(Stadt::besitzerName);
        if (s.isPresent()) return s;
        OfflinePlayer o = Bukkit.getOfflinePlayer(id);
        return Optional.ofNullable(o.getName());
    }

    private void empfaengerMenue(Player p, int seite) {
        Entwurf e = entwuerfe.get(p.getUniqueId());
        if (e == null) return;
        List<Empfaenger> alle = empfaenger(p);
        int seiten = Math.max(1, Math.ceilDiv(alle.size(), Liste.JE_SEITE));
        int s = Math.max(0, Math.min(seite, seiten - 1));
        Liste l = Liste.von(alle.size());
        int unten = l.unten();
        Menue m = new Menue(l.reihen(), T.t("An wen geht der Brief?"), "otto");
        if (l.kopf()) m.set(Liste.KOPF, umschlag(p, e, List.of()));
        for (int i = 0; i < Liste.JE_SEITE && s * Liste.JE_SEITE + i < alle.size(); i++) {
            Empfaenger an = alle.get(s * Liste.JE_SEITE + i);
            m.set(l.feld(i), symbol(an), ev -> {
                e.an = an;
                bestaetigen(p);
            });
        }
        if (s > 0) m.set(unten, items.icon("pfeil_links", Component.text(T.t("Zurück"), NAME), List.of()), ev -> empfaengerMenue(p, s - 1));
        if (s < seiten - 1) m.set(unten + 8, items.icon("pfeil_rechts", Component.text(T.t("Weiter"), NAME), List.of()), ev -> empfaengerMenue(p, s + 1));
        m.set(unten + 4, items.icon("knopf_nein", Component.text(T.t("Doch nicht"), NAME),
                List.of(Component.text(T.t("Der Brief bleibt bei dir."), GRAU))), ev -> {
            entwuerfe.remove(p.getUniqueId());
            p.closeInventory();
        });
        m.oeffnen(p);
    }

    /** Der fertige Brief als Bild: Titel und Zahl der Seiten, davor eigene Zeilen. */
    private ItemStack umschlag(Player p, Entwurf e, List<Component> davor) {
        List<Component> lore = new ArrayList<>(davor);
        lore.add(Component.text(e.seiten.size() == 1 ? T.t("Eine Seite") : T.t("{0} Seiten", e.seiten.size()), GRAU));
        return items.icon("brief", Component.text(e.titel.isBlank() ? T.t("Brief von {0}", p.getName()) : e.titel, NAME), lore);
    }

    private ItemStack symbol(Empfaenger an) {
        if (an.bewohner() != null) {
            return items.gesicht(an.bewohner().id(), Component.text(an.name(), NAME), List.of(
                    Component.text(BewohnerKatalog.kurz(an.bewohner()), GRAU),
                    Component.text(T.t("Wohnt in deiner Stadt und antwortet bestimmt."), GRAU)));
        }
        ItemStack kopf = new ItemStack(Material.PLAYER_HEAD);
        kopf.editMeta(SkullMeta.class, m -> {
            m.setOwningPlayer(Bukkit.getOfflinePlayer(an.spieler()));
            m.displayName(Component.text(an.name(), NAME).decoration(TextDecoration.ITALIC, false));
            m.lore(List.of(Component.text(Bukkit.getPlayer(an.spieler()) != null ? T.t("gerade da") : T.t("gerade unterwegs"), GRAU)
                    .decoration(TextDecoration.ITALIC, false)));
        });
        return kopf;
    }

    /** Letzter Schritt: Geschenk beilegen (nur an Spieler), Porto zahlen, abschicken. */
    private void bestaetigen(Player p) {
        Entwurf e = entwuerfe.get(p.getUniqueId());
        if (e == null || e.an == null) return;
        boolean anSpieler = e.an.spieler() != null;
        Menue m = new Menue(3, T.t("Brief an {0}", e.an.name()), "otto");
        m.set(4, umschlag(p, e, List.of(Component.text(T.t("An {0}", e.an.name()), NamedTextColor.WHITE))));
        if (anSpieler) {
            m.frei(13, 13);
            m.set(22, items.icon("brief_geschenk", Component.text(T.t("Geschenk beilegen?"), NAME), List.of(
                    Component.text(T.t("Leg etwas in das freie Feld darüber."), GRAU),
                    Component.text(T.t("Ohne Geschenk geht es auch."), GRAU))));
        } else {
            m.set(SYMBOL, 13, items.gesicht(e.an.bewohner().id(), Component.text(T.t("{0} freut sich über Post", e.an.name()), NAME), List.of(
                    Component.text(T.t("Geschenke gibst du Nachbarn lieber persönlich."), GRAU))));
        }
        m.set(11, items.icon("knopf_nein", Component.text(T.t("Abbrechen"), NAME), List.of(
                Component.text(T.t("Der Brief bleibt bei dir."), GRAU))), ev -> p.closeInventory());
        m.set(15, items.icon("knopf_ok", Component.text(T.t("Abschicken"), Geldbeutel.FARBE), List.of(
                Component.text(T.t("Porto: {0}", Eicheln.text(porto)), NamedTextColor.WHITE),
                Component.text(T.t("Otto kommt {0}.", naechsteRunde(p)), GRAU))), ev -> {
            ItemStack beilage = anSpieler ? m.getInventory().getItem(13) : null;
            if (abschicken(p, e, beilage)) {
                e.fertig = true;
                if (anSpieler) m.getInventory().setItem(13, null);
            }
            p.closeInventory();
        });
        m.beimSchliessen(() -> {
            ItemStack rest = anSpieler ? m.getInventory().getItem(13) : null; // sonst ist dort das Gesicht des Nachbarn
            if (rest != null && !rest.getType().isAir()) {
                m.getInventory().setItem(13, null);
                geben.accept(p, rest);
            }
            entwuerfe.remove(p.getUniqueId(), e);
        });
        m.oeffnen(p);
    }

    /** Porto zahlen, Buch abgeben, Brief einwerfen. @return true, wenn der Brief unterwegs ist */
    private boolean abschicken(Player p, Entwurf e, ItemStack beilage) {
        if (beilage != null && (beilage.getType().isAir() || beilage.getAmount() <= 0)) beilage = null;
        if (beilage != null && items.isGui(beilage)) beilage = null;
        boolean buchIstBeilage = beilage != null && beilage.isSimilar(e.buch);
        ZonedDateTime jetzt = uhr.get();
        if (e.an.spieler() != null && fach(e.an.spieler()).voll()) {
            fehler(p, T.t("Der Briefkasten von {0} ist voll. Otto bekommt nichts mehr hinein.", e.an.name()));
            return false;
        }
        if (!buchIstBeilage && !buchFinden(p.getInventory(), e)) {
            fehler(p, T.t("Wo ist denn dein Brief hin? Halt das Buch in der Hand und frag Otto noch einmal."));
            return false;
        }
        if (!beutel.bezahlen(p, porto)) {
            fehler(p, T.t("Für das Porto fehlen dir Eicheln: Es kostet {0}.", Eicheln.text(porto)));
            return false;
        }
        if (buchIstBeilage) {
            beilage = null;
        } else {
            ItemStack st = p.getInventory().getItem(e.fach);
            st.setAmount(st.getAmount() - 1);
            p.getInventory().setItem(e.fach, st.getAmount() <= 0 ? null : st);
        }
        boolean spaet = ThreadLocalRandom.current().nextInt(100) < verspaetung;
        ZonedDateTime ankunft = zustellung.ankunft(jetzt, spaet);
        String nachricht;
        if (e.an.spieler() != null) {
            Brief b = new Brief(neueId(), p.getName(), p.getUniqueId(), e.titel, e.seiten,
                    beilage == null ? null : verpacken(beilage), jetzt.toInstant(), ankunft.toInstant(), spaet);
            einwerfen(e.an.spieler(), b);
            nachricht = T.t("Otto bringt deinen Brief an {0} {1}.", e.an.name(), wann(p, zustellung.naechste(jetzt)));
        } else {
            Bewohner nb = e.an.bewohner();
            Spielstand.Beziehung bz = staende.get(p).beziehung(nb.id());
            LocalDate heute = spieltag.apply(p);
            if (!bz.heuteGeschrieben(heute)) {
                bz.geschrieben(heute);
                bz.plus(1);
            }
            Postfach meins = fach(p.getUniqueId());
            if (!meins.voll()) {
                bewohnerBrief(p, nb, "antwort", jetzt.getYear(), zustellung.naechste(ankunft).toInstant());
            }
            nachricht = T.t("Otto bringt deinen Brief zu {0}. Vielleicht kommt bald eine Antwort!", nb.name());
        }
        p.sendMessage(Component.text("✉ ", POST).append(Component.text(T.t("Abgeschickt! "), POST))
                .append(Component.text(nachricht, GRAU)));
        tagebuch.erlebt(p, Erlebnis.BRIEF, T.t("Einen Brief an {0} geschrieben.", e.an.name()));
        beutel.klang(p, "jingle.brief");
        return true;
    }

    /** Sucht das Buch (erst im Fach, in dem es lag, sonst im ganzen Inventar) und merkt sich das Fach. */
    private static boolean buchFinden(PlayerInventory inv, Entwurf e) {
        ItemStack st = inv.getItem(e.fach);
        if (st != null && st.isSimilar(e.buch)) return true;
        ItemStack[] inhalt = inv.getStorageContents();
        for (int i = 0; i < inhalt.length; i++) {
            if (inhalt[i] != null && inhalt[i].isSimilar(e.buch)) {
                e.fach = i;
                return true;
            }
        }
        return false;
    }

    private void fehler(Player p, String text) {
        p.sendMessage(Component.text("✉ ", POST).append(Component.text(text, GRAU)));
        beutel.klang(p, "ui.fehler");
    }

    // ---- Abfragen für Befehle -----------------------------------------------------------------------

    /** Kurzer Stand für /pfote post. */
    public List<String> stand(Player p) {
        Instant jetzt = jetzt();
        Postfach f = fach(p.getUniqueId());
        List<String> z = new ArrayList<>();
        int da = f.angekommen(jetzt).size();
        int unterwegs = f.unterwegs(jetzt).size();
        z.add(T.t("Im Briefkasten: {0}{1} (Platz für {2})", (da == 0 ? T.t("nichts") : da == 1 ? T.t("ein Brief") : T.t("{0} Briefe", da)), (unterwegs > 0 ? T.t(", unterwegs: {0}", unterwegs) : ""), Postfach.GROESSE));
        z.add(T.t("Otto kommt {0}. Runden: {1}, sonntags {2}.", naechsteRunde(p), stunden(zustellung.runden(), versatz(p)), (zustellung.sonntags().isEmpty() ? T.t("keine") : stunden(zustellung.sonntags(), versatz(p)))));
        z.add(T.t("Porto: {0}, Briefpapier bei Otto: {1}.", Eicheln.text(porto), Eicheln.text(papierPreis)));
        return z;
    }

    /** Für Tests und Befehle: alle Briefe im Kasten, älteste zuerst. */
    public List<Brief> briefe(Player p) {
        return fach(p.getUniqueId()).alle().stream().sorted(Comparator.comparing(Brief::ankunft)).toList();
    }
}
