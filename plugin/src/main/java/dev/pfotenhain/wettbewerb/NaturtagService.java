package dev.pfotenhain.wettbewerb;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.gasse.Gassenplan;
import dev.pfotenhain.gasse.LindengasseService;
import dev.pfotenhain.inhalt.Standdatei;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.npc.NpcService;
import dev.pfotenhain.post.PostService;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.tagebuch.Erlebnis;
import dev.pfotenhain.tagebuch.Notiz;
import dev.pfotenhain.zeit.GameClock;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Die Naturtage für alle (Regeln und Punkte: {@link Naturtag}). Wer am Naturtag einen Fisch oder ein
 * Insekt fängt, ist dabei, ganz von selbst. Die Besten stehen an der Siegertafel am Lindenplatz, und Dr.
 * Tamsin steht an dem Tag daneben statt im Museum. Ist der Tag vorbei, schreibt sie allen, die mitgemacht
 * haben, den ersten drei mit Pokal. Termine nach der Uhr des Servers (zeit.zeitzone), für alle gleich.
 *
 * <p>Der Stand liegt in {@code plugins/Pfotenhain/naturtage.yml}.
 */
public final class NaturtagService implements Listener, Runnable {

    public static final String FIGUR = "tamsin";
    /** Schlüssel der Kopie von Tamsin an der Siegertafel. */
    static final String KOPIE = "naturtag/tamsin";
    /** Wo Tamsin an der Siegertafel steht (im ungedrehten Plan): vorn rechts, neben dem Treppchen. */
    static final int[] TAMSIN_STELLE = {5, 1, 3};
    /** Notiz im Spielstand: Die Einladung zu den Naturtagen kam schon. */
    static final String EINLADUNG = "wettbewerb.einladung.naturtag";
    /** So lange dauert ein Probelauf ({@code /pfote wettbewerb naturtag}). */
    public static final Duration PROBE = Duration.ofMinutes(20);
    /** Höchstens so oft wird allen gesagt, wer vorn liegt. */
    private static final long FUEHRUNG_PAUSE_MS = 90_000L;
    private static final TextColor FARBE = TextColor.color(0x9CCB7A);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);

    /** Ein Platz am Treppchen, wie er nach dem Auswerten auf der Tafel stehen bleibt. */
    record Treppe(String name, int punkte, String extra) {
    }

    private final Plugin plugin;
    private final Logger log;
    private final ItemCatalog catalog;
    private final PostService post;
    private final SpielstandService staende;
    private final StadtService staedte;
    private final LindengasseService gasse;
    private final NpcService npcs;
    private final DialogEngine dialogs;
    private final Supplier<ZonedDateTime> uhr;
    private final boolean sued;
    private final boolean aktiv;
    private final DayOfWeek wochentag;
    private final File datei;
    private Notiz tagebuch = Notiz.KEINE;

    /** Der laufende Naturtag (null: heute keiner). */
    private LocalDate tag;
    private Naturtag.Art art;
    /** Ende eines Probelaufs (Millisekunden); 0 bei einem echten Naturtag. */
    private long probeBis;
    private final Map<UUID, Naturtag.Teilnahme> teilnahme = new LinkedHashMap<>();
    /** Der zuletzt ausgewertete Naturtag, für die Tafel. */
    private LocalDate letzterTag;
    private Naturtag.Art letzteArt;
    private int letzteDabei;
    private final List<Treppe> letzteTreppe = new ArrayList<>();
    /** Tagebuch-Einträge für alle, die beim Auswerten nicht online waren. */
    private final Map<UUID, String> offen = new LinkedHashMap<>();
    /** Wer heute schon gehört hat, dass Naturtag ist. */
    private final Set<UUID> angesagt = new HashSet<>();
    private UUID vorn;
    private long vornGemeldet;
    private boolean dirty;
    private long tick;

    public NaturtagService(Plugin plugin, ItemCatalog catalog, PostService post, SpielstandService staende, StadtService staedte,
                           LindengasseService gasse, NpcService npcs, DialogEngine dialogs, Supplier<ZonedDateTime> uhr,
                           boolean sued) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.catalog = catalog;
        this.post = post;
        this.staende = staende;
        this.staedte = staedte;
        this.gasse = gasse;
        this.npcs = npcs;
        this.dialogs = dialogs;
        this.uhr = uhr;
        this.sued = sued;
        this.aktiv = plugin.getConfig().getBoolean("naturtage.aktiv", true);
        DayOfWeek d = dev.pfotenhain.ort.PlaceRegistry.parseDay(plugin.getConfig().getString("naturtage.wochentag", "samstag"));
        if (d == null) log.warning(T.t("config.yml: naturtage.wochentag ist kein Wochentag, nehme Samstag"));
        this.wochentag = d == null ? DayOfWeek.SATURDAY : d;
        this.datei = new File(plugin.getDataFolder(), "naturtage.yml");
        laden();
        for (char c : Siegertafel.TREPPCHEN) gasse.aushang(Siegertafel.HAUS, c, () -> treppchen(c));
        gasse.aushang(Siegertafel.HAUS, Siegertafel.KOPF, this::kopf);
        gasse.aushang(Siegertafel.HAUS, Siegertafel.WEITERE, this::weitere);
    }

    /** Was hier passiert, kommt ins Tagebuch. */
    public void tagebuch(Notiz tagebuch) {
        this.tagebuch = tagebuch == null ? Notiz.KEINE : tagebuch;
    }

    // ---- Abfragen ---------------------------------------------------------------------------------

    /** Läuft gerade ein Naturtag (oder ein Probelauf)? */
    public boolean laeuft() {
        return tag != null && art != null;
    }

    /** Die Art des laufenden Naturtags, sonst die des nächsten. */
    public Naturtag.Art artJetztOderBald() {
        return laeuft() ? art : Naturtag.art(naechsterTag(), insekten(), sued);
    }

    private LocalDate heute() {
        return GameClock.gameDay(uhr.get());
    }

    /** Der nächste Naturtag nach heute (heute selbst, falls er noch kommt). */
    private LocalDate naechsterTag() {
        LocalDate heute = heute();
        LocalDate n = Naturtag.naechster(heute, wochentag);
        return n.equals(heute) && heute.equals(letzterTag) ? Naturtag.naechster(heute.plusDays(1), wochentag) : n;
    }

    private List<Kreatur> insekten() {
        return catalog.kreaturen(Kreatur.Art.INSEKT);
    }

    /** Steht die Figur heute an ihrem Platz im Museum? (Am Naturtag steht Tamsin an der Siegertafel.) */
    public boolean daheim(String npcId) {
        return !FIGUR.equals(npcId) || !npcs.zweitbesetzungDa(KOPIE);
    }

    /** Ein Anlass für die Begrüßung: Am Naturtag grüßt Tamsin mit {@code tamsin.gruss.naturtag}. */
    public List<String> anlaesse() {
        return laeuft() ? List.of("naturtag") : List.of();
    }

    // ---- Jede Sekunde -----------------------------------------------------------------------------

    @Override
    public void run() {
        tick++;
        LocalDate heute = heute();
        if (laeuft() && (probeBis > 0 ? System.currentTimeMillis() >= probeBis : !tag.equals(heute))) {
            auswerten();
        }
        if (!laeuft() && aktiv && heute.getDayOfWeek() == wochentag && !heute.equals(letzterTag)) {
            beginnen(heute, Naturtag.art(heute, insekten(), sued), 0);
        }
        if (laeuft() && tick % 5 == 0) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (angesagt.add(p.getUniqueId())) ansagen(p);
            }
        }
        if (aktiv && tick % 30 == 20) einladen();
        tamsin();
        if (dirty && tick % 60 == 0) speichern();
    }

    private void beginnen(LocalDate t, Naturtag.Art a, long bis) {
        tag = t;
        art = a;
        probeBis = bis;
        teilnahme.clear();
        angesagt.clear();
        vorn = null;
        dirty = true;
        speichern();
        log.info(T.t("Naturtag: {0} {1}", a.anzeige(), bis > 0 ? T.t("(Probe)") : Formate.datum(t)));
        for (Player p : Bukkit.getOnlinePlayers()) {
            angesagt.add(p.getUniqueId());
            ansagen(p);
            Titel.danach(p, Title.title(Component.text("✿ " + a.anzeige() + " ✿", FARBE),
                    Component.text(T.t("Alles, was du heute fängst, zählt!"), SANFT),
                    Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(800))), () -> { });
        }
    }

    /** Einmal schreibt Tamsin allen mit eigener Stadt, was es mit den Naturtagen auf sich hat. */
    private void einladen() {
        LocalDate n = laeuft() ? tag : naechsterTag();
        Map<String, String> werte = Map.of("naturtag_art", artJetztOderBald().anzeige(),
                "naturtag_tag", Formate.wochentag(n.getDayOfWeek()) + ", " + Formate.tagMonat(n));
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (staedte.stadt(p.getUniqueId()).isEmpty()) continue;
            Spielstand s = staende.get(p);
            if (s.notiz(EINLADUNG) != null) continue;
            if (post.figurBrief(p.getUniqueId(), p.getName(), FIGUR, "wettbewerb.naturtag.einladung", werte)) s.notiz(EINLADUNG, "1");
        }
    }

    /** Sagt, dass heute Naturtag ist und wie es geht. */
    private void ansagen(Player p) {
        String wie = art == Naturtag.Art.ANGELN
                ? T.t("Je größer und seltener ein Fisch, desto mehr Punkte; es zählen deine drei besten Arten.")
                : T.t("Jede Insektenart zählt einmal, seltene mehr.");
        String bis = probeBis > 0 ? T.t("(Probelauf, {0} Minuten)", PROBE.toMinutes())
                : T.t("Bis morgen früh um {0} Uhr zählt alles, was du fängst.", Formate.stunde(GameClock.DAY_START_HOUR));
        p.sendMessage(Component.text(T.t("✿ Heute ist {0}! ", art.anzeige()), FARBE)
                .append(Component.text(bis + " " + wie + " " + T.t("Die Besten stehen an der Siegertafel am Lindenplatz."), SANFT)));
    }

    /** Tamsin steht am Naturtag an der Siegertafel, sonst im Museum. */
    private void tamsin() {
        Optional<Location> ort = laeuft() ? tamsinOrt() : Optional.empty();
        if (ort.isPresent()) {
            if (!npcs.zweitbesetzungDa(KOPIE)) npcs.vormerken(KOPIE, FIGUR, ort.get());
        } else if (npcs.zweitbesetzungDa(KOPIE)) {
            npcs.zweitbesetzungWeg(KOPIE);
        }
    }

    private Optional<Location> tamsinOrt() {
        World w = gasse.welt();
        if (!gasse.aktiv() || w == null) return Optional.empty();
        return gasse.plan().haus(Siegertafel.HAUS).map(h -> {
            Gassenplan.Stelle s = Gassenplan.inWelt(h, TAMSIN_STELLE);
            return new Location(w, s.x() + 0.5, s.y(), s.z() + 0.5, Gassenplan.blick(h), 0f);
        });
    }

    // ---- Fänge ------------------------------------------------------------------------------------

    /** Nach jedem Fisch und Insekt (cm = 0 bei Insekten). */
    public void gefangen(Player p, Kreatur k, int cm) {
        if (!laeuft() || k.art() != art.fang()) return;
        Naturtag.Teilnahme t = teilnahme.computeIfAbsent(p.getUniqueId(), id -> new Naturtag.Teilnahme(p.getName()));
        t.name = p.getName();
        int vorher = t.punkte;
        if (!t.fang(art, k, cm, System.currentTimeMillis())) return;
        dirty = true;
        List<Naturtag.Platz> liste = Naturtag.rangliste(teilnahme);
        int platz = Naturtag.platz(liste, p.getUniqueId());
        String text = vorher == 0
                ? T.t("Du bist dabei: {0}, Platz {1} von {2}.", Siegertafel.punkte(t.punkte), platz, liste.size())
                : T.t("+{0} – jetzt {1}, Platz {2} von {3}.", t.punkte - vorher, Siegertafel.punkte(t.punkte), platz, liste.size());
        // erst nach der Fang-Meldung, damit sie nicht in der Dialogbox untergeht
        String tagName = art.anzeige();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            p.sendMessage(Component.text("✿ " + tagName + ": ", FARBE).append(Component.text(text, SANFT)));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.5f, 1.4f);
        }, 50L);
        fuehrung(liste);
    }

    /** Liegt jemand Neues vorn, erfahren es alle (nicht öfter als alle anderthalb Minuten). */
    private void fuehrung(List<Naturtag.Platz> liste) {
        if (liste.isEmpty() || liste.getFirst().spieler().equals(vorn)) return;
        vorn = liste.getFirst().spieler();
        long jetzt = System.currentTimeMillis();
        if (liste.size() < 2 || jetzt - vornGemeldet < FUEHRUNG_PAUSE_MS) return;
        vornGemeldet = jetzt;
        Naturtag.Platz erster = liste.getFirst();
        Component c = Component.text("✿ " + art.anzeige() + ": ", FARBE).append(Component.text(
                T.t("{0} liegt jetzt vorn, mit {1}!", erster.name(), Siegertafel.punkte(erster.punkte())), SANFT));
        Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(c));
    }

    // ---- Auswerten --------------------------------------------------------------------------------

    /**
     * Der Naturtag ist vorbei: Briefe von Tamsin an alle mit Punkten (die ersten drei mit Pokal), eine
     * Ansage, die Tafel zeigt das Ergebnis.
     *
     * @return was ausgewertet wurde ("Angeltag 19. Dezember 2026"), leer, wenn keiner lief
     */
    public Optional<String> auswerten() {
        if (!laeuft()) return Optional.empty();
        List<Naturtag.Platz> liste = Naturtag.rangliste(teilnahme);
        boolean probe = probeBis > 0;
        String name = art.anzeige() + " " + (probe ? T.t("(Probe)") : Formate.datum(tag));
        for (int i = 0; i < liste.size(); i++) {
            Naturtag.Platz pl = liste.get(i);
            int platz = i + 1;
            Naturtag.Teilnahme t = teilnahme.get(pl.spieler());
            Map<String, String> werte = Map.of("naturtag_art", art.anzeige(), "naturtag_punkte", Formate.zahl(pl.punkte()),
                    "naturtag_platz", String.valueOf(platz), "naturtag_teilnehmer", String.valueOf(liste.size()),
                    "naturtag_bester", bester(t));
            post.figurBrief(pl.spieler(), pl.name(), FIGUR, "wettbewerb.naturtag." + (platz <= 3 ? platz : "dabei"), werte);
            String notiz = T.t("{0}: Platz {1} von {2}, mit {3}.", art.anzeige(), platz, liste.size(), Siegertafel.punkte(pl.punkte()));
            Player p = Bukkit.getPlayer(pl.spieler());
            if (p != null) tagebuch.erlebt(p, Erlebnis.WETTBEWERB, notiz);
            else offen.put(pl.spieler(), notiz);
        }
        ergebnisAnsagen(liste);
        letzterTag = tag;
        letzteArt = art;
        letzteDabei = liste.size();
        letzteTreppe.clear();
        for (int i = 0; i < Math.min(3, liste.size()); i++) {
            Naturtag.Platz pl = liste.get(i);
            letzteTreppe.add(new Treppe(pl.name(), pl.punkte(), extra(teilnahme.get(pl.spieler()))));
        }
        log.info(liste.isEmpty() ? T.t("{0}: niemand hat mitgemacht", name)
                : T.t("{0}: {1} dabei, vorn {2} mit {3}", name, liste.size(), liste.getFirst().name(), Siegertafel.punkte(liste.getFirst().punkte())));
        tag = null;
        art = null;
        probeBis = 0;
        teilnahme.clear();
        angesagt.clear();
        vorn = null;
        dirty = true;
        speichern();
        tamsin();
        return Optional.of(name);
    }

    private void ergebnisAnsagen(List<Naturtag.Platz> liste) {
        Component c;
        if (liste.isEmpty()) {
            c = Component.text(T.t("✿ Der {0} ist vorbei. ", art.anzeige()), FARBE)
                    .append(Component.text(T.t("Diesmal hat niemand etwas gefangen. Nächste Woche!"), SANFT));
        } else {
            List<String> teile = new ArrayList<>();
            for (int i = 0; i < Math.min(3, liste.size()); i++) {
                teile.add(T.t("{0}. {1} ({2})", i + 1, liste.get(i).name(), Formate.zahl(liste.get(i).punkte())));
            }
            c = Component.text(T.t("✿ Der {0} ist vorbei! ", art.anzeige()), FARBE)
                    .append(Component.text(String.join(", ", teile) + ". " + T.t("Dr. Tamsin schreibt allen, die mitgemacht haben."), SANFT));
        }
        Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(c));
    }

    /** "Thunfisch (142 cm)" oder "Hirschkäfer": der Fang mit den meisten Punkten. */
    private String bester(Naturtag.Teilnahme t) {
        String id = t == null ? null : t.bester();
        if (id == null) return "";
        String n = catalog.kreatur(id).map(Kreatur::name).orElse(id);
        Integer cm = t.cm.get(id);
        return cm == null || cm <= 0 ? n : T.t("{0} ({1} cm)", n, cm);
    }

    /** Die letzte Zeile am Treppchen: der beste Fisch, beim Krabbeltag die Zahl der Arten. */
    private String extra(Naturtag.Teilnahme t) {
        if (t == null || art == null) return "";
        if (art == Naturtag.Art.KRABBELN) return t.arten.size() == 1 ? T.t("1 Art") : T.t("{0} Arten", t.arten.size());
        String id = t.bester();
        return id == null ? "" : catalog.kreatur(id).map(Kreatur::name).orElse("");
    }

    // ---- Siegertafel ------------------------------------------------------------------------------

    private List<String> kopf() {
        if (laeuft()) return Siegertafel.heute(art, teilnahme.size());
        LocalDate n = naechsterTag();
        return aktiv ? Siegertafel.naechster(Naturtag.art(n, insekten(), sued), n)
                : List.of(T.t("Naturtage"), T.t("machen gerade"), T.t("Pause."), "");
    }

    private List<String> weitere() {
        if (laeuft()) return Siegertafel.weitere(Naturtag.rangliste(teilnahme));
        return Siegertafel.zuletzt(letzteArt, letzterTag, letzteDabei);
    }

    private List<String> treppchen(char c) {
        int platz = c - Siegertafel.TREPPCHEN[0] + 1;
        if (laeuft()) {
            List<Naturtag.Platz> liste = Naturtag.rangliste(teilnahme);
            Naturtag.Platz p = liste.size() >= platz ? liste.get(platz - 1) : null;
            return Siegertafel.treppchen(platz, p, p == null ? "" : extra(teilnahme.get(p.spieler())));
        }
        if (letzteTreppe.size() < platz) return Siegertafel.treppchen(platz, null, "");
        Treppe t = letzteTreppe.get(platz - 1);
        return Siegertafel.treppchen(platz, new Naturtag.Platz(null, t.name(), t.punkte(), 0), t.extra());
    }

    // ---- Dialoge ----------------------------------------------------------------------------------

    /**
     * Platzhalter für alle Dialoge: {naturtag_art} (heute oder der nächste), {naturtag_tag} ("Samstag, 19.
     * Dezember"), {naturtag_punkte}, {naturtag_platz}, {naturtag_teilnehmer} und {naturtag_vorn} (wer vorn liegt).
     */
    public Map<String, String> platzhalter(Player p) {
        Map<String, String> v = new HashMap<>();
        LocalDate t = laeuft() ? tag : naechsterTag();
        v.put("naturtag_art", artJetztOderBald().anzeige());
        v.put("naturtag_tag", Formate.wochentag(t.getDayOfWeek()) + ", " + Formate.tagMonat(t));
        List<Naturtag.Platz> liste = laeuft() ? Naturtag.rangliste(teilnahme) : List.of();
        Naturtag.Teilnahme eigene = teilnahme.get(p.getUniqueId());
        v.put("naturtag_punkte", Formate.zahl(eigene == null ? 0 : eigene.punkte));
        int platz = Naturtag.platz(liste, p.getUniqueId());
        v.put("naturtag_platz", platz == 0 ? "–" : String.valueOf(platz));
        v.put("naturtag_teilnehmer", String.valueOf(liste.size()));
        v.put("naturtag_vorn", liste.isEmpty() ? T.t("niemand") : liste.getFirst().name());
        return v;
    }

    /**
     * naturtag:stand (Tamsin sagt, wie es steht, oder wann der nächste ist), naturtag:regeln (wie man
     * Punkte bekommt).
     */
    public void aktion(Player p, String arg) {
        String was = arg == null || arg.isBlank() ? "stand" : arg.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        platzhalter(p).forEach((k, v) -> dialogs.setVar(p, k, v));
        Naturtag.Art a = artJetztOderBald();
        switch (was) {
            case "stand" -> {
                if (!laeuft()) {
                    dialogs.redirect(p, aktiv ? "tamsin.naturtag.bald" : "tamsin.naturtag.pause");
                } else {
                    Naturtag.Teilnahme t = teilnahme.get(p.getUniqueId());
                    dialogs.redirect(p, t == null || t.punkte == 0 ? "tamsin.naturtag.heute.neu"
                            : Naturtag.platz(Naturtag.rangliste(teilnahme), p.getUniqueId()) == 1
                            ? "tamsin.naturtag.heute.vorn" : "tamsin.naturtag.heute");
                }
            }
            case "regeln" -> dialogs.redirect(p, a == Naturtag.Art.ANGELN ? "tamsin.naturtag.regeln.angeln"
                    : "tamsin.naturtag.regeln.krabbeln");
            default -> log.warning(T.t("Dialog-Aktion naturtag: unbekannt: {0}", arg));
        }
    }

    // ---- /pfote wettbewerb ------------------------------------------------------------------------

    /** Der eigene Stand beim Naturtag (oder wann der nächste ist). */
    public List<Component> stand(Player p) {
        List<Component> out = new ArrayList<>();
        if (laeuft()) {
            List<Naturtag.Platz> liste = Naturtag.rangliste(teilnahme);
            int platz = Naturtag.platz(liste, p.getUniqueId());
            Naturtag.Teilnahme t = teilnahme.get(p.getUniqueId());
            String zeile = platz == 0 ? T.t("heute! Fang etwas, dann bist du dabei.")
                    : T.t("heute! Du: {0}, Platz {1} von {2}.", Siegertafel.punkte(t.punkte), platz, liste.size());
            out.add(Component.text(T.t("✿ {0}: ", art.anzeige()), FARBE).append(Component.text(zeile, SANFT)));
            for (int i = 0; i < Math.min(3, liste.size()); i++) {
                out.add(Component.text("  " + (i + 1) + ". " + liste.get(i).name() + ": " + Siegertafel.punkte(liste.get(i).punkte()), SANFT));
            }
        } else if (aktiv) {
            LocalDate n = naechsterTag();
            out.add(Component.text(T.t("✿ Naturtag: "), FARBE).append(Component.text(
                    T.t("{0} am {1}, {2}. Alles, was du an dem Tag fängst, zählt.", Naturtag.art(n, insekten(), sued).anzeige(),
                            Formate.wochentag(n.getDayOfWeek()), Formate.tagMonat(n)), SANFT)));
        }
        return out;
    }

    /**
     * Für Admins: ein Probelauf über {@link #PROBE} (Briefe wie echt). Geht nicht, solange schon ein
     * Naturtag läuft.
     */
    public boolean probe(Naturtag.Art a) {
        if (laeuft()) return false;
        beginnen(heute(), a, System.currentTimeMillis() + PROBE.toMillis());
        return true;
    }

    /** Für Admins ({@code /pfote wettbewerb auswerten}): einen laufenden Probelauf gleich auswerten. */
    public Optional<String> probeAuswerten() {
        return probeBis > 0 ? auswerten() : Optional.empty();
    }

    // ---- Tagebuch für alle, die beim Auswerten nicht da waren --------------------------------------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        String notiz = offen.remove(e.getPlayer().getUniqueId());
        if (notiz == null) return;
        dirty = true;
        Bukkit.getScheduler().runTaskLater(plugin, () -> tagebuch.erlebt(e.getPlayer(), Erlebnis.WETTBEWERB, notiz), 100L);
    }

    // ---- Speichern --------------------------------------------------------------------------------

    private void laden() {
        YamlConfiguration y = Standdatei.lesen(datei, log);
        tag = datum(y.getString("tag"));
        art = Naturtag.Art.von(y.getString("art"));
        probeBis = y.getLong("probe-bis");
        if (tag == null || art == null) {
            tag = null;
            art = null;
            probeBis = 0;
        }
        ConfigurationSection sp = y.getConfigurationSection("spieler");
        if (sp != null && tag != null) {
            for (String id : sp.getKeys(false)) {
                ConfigurationSection c = sp.getConfigurationSection(id);
                if (c == null) continue;
                try {
                    Naturtag.Teilnahme t = new Naturtag.Teilnahme(c.getString("name", "?"));
                    t.punkte = c.getInt("punkte");
                    t.seit = c.getLong("seit");
                    ConfigurationSection ar = c.getConfigurationSection("arten");
                    if (ar != null) ar.getKeys(false).forEach(k -> t.arten.put(k, ar.getInt(k)));
                    ConfigurationSection cm = c.getConfigurationSection("cm");
                    if (cm != null) cm.getKeys(false).forEach(k -> t.cm.put(k, cm.getInt(k)));
                    teilnahme.put(UUID.fromString(id), t);
                } catch (IllegalArgumentException e) {
                    log.warning(T.t("naturtage.yml: {0} übersprungen: {1}", id, e.getMessage()));
                    Standdatei.aufheben(datei, log);
                }
            }
        }
        letzterTag = datum(y.getString("letzter.tag"));
        letzteArt = Naturtag.Art.von(y.getString("letzter.art"));
        letzteDabei = y.getInt("letzter.dabei");
        for (Map<?, ?> m : y.getMapList("letzter.treppe")) {
            letzteTreppe.add(new Treppe(String.valueOf(m.get("name")), m.get("punkte") instanceof Number n ? n.intValue() : 0,
                    m.get("extra") == null ? "" : String.valueOf(m.get("extra"))));
        }
        ConfigurationSection of = y.getConfigurationSection("tagebuch");
        if (of != null) {
            for (String id : of.getKeys(false)) {
                try {
                    offen.put(UUID.fromString(id), of.getString(id, ""));
                } catch (IllegalArgumentException ignored) {
                    // kaputte Zeile
                }
            }
        }
    }

    private static LocalDate datum(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public void speichern() {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of(T.t("Pfotenhain: Stand der Naturtage (Angeltag und Krabbeltag)."),
                T.t("Wird vom Plugin geschrieben; nur bei gestopptem Server von Hand ändern.")));
        if (laeuft()) {
            y.set("tag", tag.toString());
            y.set("art", art.id());
            if (probeBis > 0) y.set("probe-bis", probeBis);
            teilnahme.forEach((id, t) -> {
                String b = "spieler." + id + ".";
                y.set(b + "name", t.name);
                y.set(b + "punkte", t.punkte);
                y.set(b + "seit", t.seit);
                t.arten.forEach((k, v) -> y.set(b + "arten." + k, v));
                t.cm.forEach((k, v) -> y.set(b + "cm." + k, v));
            });
        }
        if (letzterTag != null && letzteArt != null) {
            y.set("letzter.tag", letzterTag.toString());
            y.set("letzter.art", letzteArt.id());
            y.set("letzter.dabei", letzteDabei);
            List<Map<String, Object>> treppe = new ArrayList<>();
            for (Treppe t : letzteTreppe) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("name", t.name());
                m.put("punkte", t.punkte());
                m.put("extra", t.extra());
                treppe.add(m);
            }
            y.set("letzter.treppe", treppe);
        }
        offen.forEach((id, text) -> y.set("tagebuch." + id, text));
        try {
            Standdatei.schreiben(datei, y);
            dirty = false;
        } catch (IOException e) {
            log.warning(T.t("naturtage.yml ließ sich nicht speichern: {0}", e.getMessage()));
        }
    }

    public void stop() {
        npcs.zweitbesetzungWeg(KOPIE);
        if (dirty) speichern();
    }
}
