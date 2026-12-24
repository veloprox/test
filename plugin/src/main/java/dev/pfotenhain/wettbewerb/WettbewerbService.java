package dev.pfotenhain.wettbewerb;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.inhalt.Standdatei;
import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.fest.Fest;
import dev.pfotenhain.fest.FestService;
import dev.pfotenhain.fest.Festkalender;
import dev.pfotenhain.gasse.LindengasseLayout;
import dev.pfotenhain.gasse.LindengasseService;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.post.PostService;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.Halt;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtSchutz;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.tagebuch.Erlebnis;
import dev.pfotenhain.tagebuch.Notiz;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import dev.pfotenhain.zeit.TimeService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Die Wettbewerbe der Lindengasse.
 *
 * <p><b>Riesenkürbis</b> (Herbst): Wilma gibt acht Wochen vor dem Kürbiswiegen Samen aus. Gesät wird
 * auf freier Wiese in der eigenen Stadt, gegossen einmal am Spieltag mit der Gießkanne (auch von
 * Gästen). Der Kürbis wächst sichtbar in vier Stufen bis auf 3 × 3 × 3 Blöcke. Am Wiegetag (das Fest
 * mit {@code effekt: kuerbis} in {@code feste.yml}) wiegt Wilma ihn, danach schreibt sie allen Briefe
 * mit Platz und Preis.
 *
 * <p><b>Glühwürmchen-Nacht</b> (Sommer, das Fest mit {@code effekt: gluehwuermchen}): Wer an der alten
 * Linde ein Glühwürmchen in der Hand hält und klickt, lässt es frei. Mit jedem Zwischenziel aller
 * zusammen leuchtet die Gasse heller; am Ende bedankt sich Elio per Brief.
 *
 * <p>Der Stand liegt in {@code plugins/Pfotenhain/wettbewerbe.yml}.
 */
public final class WettbewerbService implements Listener, Runnable {

    public static final String KUERBIS = "kuerbis";
    public static final String NACHT = "gluehwuermchen";
    public static final String SAMEN = "riesenkuerbis_samen";
    public static final String GIESSKANNE = "giesskanne";
    public static final String GLUEHWUERMCHEN = "gluehwuermchen";
    /** So viele Tage vor dem Wiegetag gibt es Samen (beim 25. Oktober ab dem 1. September). */
    public static final int SAISON_TAGE = 54;
    /** So viele Tage vor der Glühwürmchen-Nacht lädt Elio per Brief ein (Zeit zum Fangen). */
    public static final int NACHT_VORLAUF_TAGE = 14;
    /** Notizen im Spielstand: In diesem Jahr kam die Einladung schon ("2026"). */
    static final String EINLADUNG_KUERBIS = "wettbewerb.einladung.kuerbis";
    static final String EINLADUNG_NACHT = "wettbewerb.einladung.nacht";
    /**
     * Das „Jahr“ eines Probelaufs ({@code /pfote fest test}, {@code /pfote wettbewerb probe}): zählt nie für
     * den echten Wettbewerb und ist nach {@code /pfote wettbewerb auswerten} wieder frei.
     */
    static final int PROBE = 0;
    static final Material STIEL = Material.SPRUCE_FENCE;
    /**
     * So lange nach dem Ende (Serverzeit) wird ausgewertet: Wer eine andere Zeitzone eingestellt hat, feiert
     * das Fest nach seiner Ortszeit und soll dabei nicht zu spät kommen.
     */
    public static final Duration NACHLAUF = Duration.ofHours(12);

    private static final TextColor KUERBIS_FARBE = TextColor.color(0xE8862A);
    private static final TextColor NACHT_FARBE = TextColor.color(0xF0E68C);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);

    /** Ein Riesenkürbis in einer Stadt. {@code y} ist die erste Lage über dem Boden. */
    static final class Kuerbis {
        UUID spieler;
        String name;
        int jahr;
        String welt;
        int x;
        int y;
        int z;
        double kg = Riesenkuerbis.START_KG;
        int tage;
        int serie;
        LocalDate gesaet;
        LocalDate gegossen;
        double gewogen;
        long gewogenUm;

        boolean gewogen() {
            return gewogen > 0;
        }
    }

    private record Pos(String welt, int x, int y, int z) {
        static Pos von(Block b) {
            return new Pos(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        }
    }

    private final Plugin plugin;
    private final Logger log;
    private final SpielstandService staende;
    private final StadtService staedte;
    private final LindengasseService gasse;
    private final FestService feste;
    private final TimeService time;
    private final ItemFactory items;
    private final DialogEngine dialogs;
    private final PostService post;
    private final Geldbeutel beutel;
    private final Supplier<LocalDate> spieltag;
    private final File datei;
    private Notiz tagebuch = Notiz.KEINE;

    private final Map<UUID, Kuerbis> kuerbisse = new HashMap<>();
    /** Blöcke der wachsenden Kürbisse → wem sie gehören. */
    private final Map<Pos, UUID> bloecke = new HashMap<>();
    private int nachtJahr = -1;
    private int nachtGesamt;
    private final Map<UUID, Integer> nachtSpieler = new LinkedHashMap<>();
    private final Map<UUID, String> nachtNamen = new HashMap<>();
    private final Set<String> ausgewertet = new HashSet<>();
    /** Admins, die mit {@code /pfote wettbewerb probe} einen Probe-Samen bekommen haben. */
    private final Set<UUID> probeSaat = new HashSet<>();
    private boolean dirty;
    private long tick;

    public WettbewerbService(Plugin plugin, SpielstandService staende, StadtService staedte, LindengasseService gasse,
                             FestService feste, TimeService time, ItemFactory items, DialogEngine dialogs, PostService post,
                             Geldbeutel beutel, Supplier<LocalDate> spieltag) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.staende = staende;
        this.staedte = staedte;
        this.gasse = gasse;
        this.feste = feste;
        this.time = time;
        this.items = items;
        this.dialogs = dialogs;
        this.post = post;
        this.beutel = beutel;
        this.spieltag = spieltag;
        this.datei = new File(plugin.getDataFolder(), "wettbewerbe.yml");
        laden();
    }

    /** Was hier passiert, kommt ins Tagebuch. */
    public void tagebuch(Notiz tagebuch) {
        this.tagebuch = tagebuch == null ? Notiz.KEINE : tagebuch;
    }

    // ---- Termine ------------------------------------------------------------------------------------

    /** Das Fest mit diesem Effekt aus feste.yml (Kürbiswiegen bzw. Glühwürmchen-Nacht). */
    private Optional<Fest> fest(String effekt) {
        return feste.kalender().feste().stream().filter(f -> effekt.equals(f.effekt())).findFirst();
    }

    /**
     * Läuft das Fest zu dieser Zeit? Das Jahr, in dem es begonnen hat; {@link #PROBE}, wenn es ein Admin
     * nur ausprobiert ({@code /pfote fest test}); sonst -1.
     */
    private int jahr(LocalDateTime t, String effekt) {
        int jahr = -1;
        for (Festkalender.Laufend l : feste.laufend(t)) {
            if (!effekt.equals(l.fest().effekt())) continue;
            int echt = l.fest().laeuft(t);
            if (echt >= 0) return echt;
            jahr = PROBE;
        }
        return jahr;
    }

    /** Wie {@link #jahr(LocalDateTime, String)}, in der Ortszeit des Spielers. */
    private int laeuft(Player p, String effekt) {
        return jahr(ortszeit(p), effekt);
    }

    /** Zu welchem Kürbiswiegen gehört dieser Zeitpunkt (das laufende oder das nächste)? */
    static int kuerbisJahr(Fest wiegen, LocalDateTime t) {
        return t.isBefore(wiegen.ende(t.getYear())) ? t.getYear() : t.getYear() + 1;
    }

    /** Ab wann es Samen gibt. */
    static LocalDate saisonStart(Fest wiegen, int jahr) {
        return wiegen.beginn(jahr).toLocalDate().minusDays(SAISON_TAGE);
    }

    /** Gibt es gerade Samen (und darf gesät werden)? */
    static boolean saison(Fest wiegen, LocalDateTime t) {
        int jahr = kuerbisJahr(wiegen, t);
        return !t.isBefore(saisonStart(wiegen, jahr).atStartOfDay()) && t.isBefore(wiegen.beginn(jahr));
    }

    private LocalDateTime ortszeit(Player p) {
        return time.moment(p).time().toLocalDateTime();
    }

    /** "25. Oktober": der nächste (oder heutige) Wiegetag. */
    private String wiegetag(LocalDateTime t) {
        return fest(KUERBIS).map(f -> Formate.tagMonat(f.beginn(kuerbisJahr(f, t)))).orElse(T.t("Wiegetag"));
    }

    /** Zu welcher Glühwürmchen-Nacht gehört dieser Zeitpunkt (die laufende oder die nächste)? */
    static int nachtJahrBei(Fest nacht, LocalDateTime t) {
        return t.isBefore(nacht.ende(t.getYear())) ? t.getYear() : t.getYear() + 1;
    }

    private String nachtTag(LocalDateTime t) {
        return fest(NACHT).map(f -> Formate.tagMonat(f.beginn(nachtJahrBei(f, t)))).orElse(T.t("Sommer"));
    }

    /** "1. September": ab dann gibt es Samen für das nächste (oder laufende) Kürbiswiegen. */
    private String samenAb(LocalDateTime t) {
        return fest(KUERBIS).map(f -> Formate.tagMonat(saisonStart(f, kuerbisJahr(f, t)))).orElse(T.t("Herbst"));
    }

    /** Platzhalter für alle Dialoge: {wiegetag}, {samen_ab}, {nacht_tag}, {nacht_gesamt}. */
    public Map<String, String> platzhalter(Player p) {
        LocalDateTime t = ortszeit(p);
        int jahr = laeuft(p, NACHT);
        return Map.of("wiegetag", wiegetag(t), "samen_ab", samenAb(t), "nacht_tag", nachtTag(t),
                "nacht_gesamt", String.valueOf(jahr >= 0 && jahr == nachtJahr ? nachtGesamt : 0));
    }

    // ---- Dialog-Aktionen ----------------------------------------------------------------------------

    /**
     * wettbewerb:samen (Wilma gibt Samen und Gießkanne), wettbewerb:wiegen (am Wiegetag),
     * wettbewerb:stand (wer liegt vorn).
     */
    public void aktion(Player p, String arg) {
        String was = arg == null || arg.isBlank() ? "" : arg.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        platzhalter(p).forEach((k, v) -> dialogs.setVar(p, k, v));
        switch (was) {
            case "samen" -> samen(p);
            case "wiegen" -> wiegen(p);
            case "stand" -> standDialog(p);
            default -> log.warning(T.t("Dialog-Aktion wettbewerb: unbekannt: {0}", arg));
        }
    }

    private void samen(Player p) {
        Optional<Fest> f = fest(KUERBIS);
        if (f.isEmpty()) {
            dialogs.redirect(p, "wilma.kuerbis.keinfest");
            return;
        }
        if (laeuft(p, KUERBIS) >= 0) {
            dialogs.redirect(p, "wilma.gruss.fest.kuerbiswiegen");
            return;
        }
        LocalDateTime t = ortszeit(p);
        if (!saison(f.get(), t)) {
            dialogs.redirect(p, "wilma.kuerbis.spaeter");
            return;
        }
        if (staedte.stadt(p.getUniqueId()).isEmpty()) {
            dialogs.redirect(p, "wilma.kuerbis.keinestadt");
            return;
        }
        // Ein Kürbis pro Jahr; wer den Samen verbummelt hat, bekommt einen neuen (säen geht trotzdem nur einmal)
        Kuerbis k = kuerbisse.get(p.getUniqueId());
        boolean gesaet = k != null && k.jahr == kuerbisJahr(f.get(), t);
        boolean kanne = hat(p, GIESSKANNE);
        if (gesaet || hat(p, SAMEN)) {
            if (!kanne) geben(p, items.create(GIESSKANNE, 1));
            dialogs.redirect(p, kanne ? "wilma.kuerbis.schon" : "wilma.kuerbis.kanne");
            return;
        }
        geben(p, items.create(SAMEN, 1));
        if (!kanne) geben(p, items.create(GIESSKANNE, 1));
    }

    private void wiegen(Player p) {
        int jahr = laeuft(p, KUERBIS);
        if (jahr < 0) {
            dialogs.redirect(p, "wilma.kuerbis.spaeter");
            return;
        }
        if (ausgewertet.contains(KUERBIS + "-" + jahr)) {
            dialogs.redirect(p, "wilma.kuerbis.zuspaet");
            return;
        }
        Kuerbis k = kuerbisse.get(p.getUniqueId());
        if (k == null || k.jahr != jahr) {
            dialogs.redirect(p, "wilma.kuerbis.keiner");
            return;
        }
        if (k.gewogen()) {
            ergebnisVars(p, k);
            dialogs.redirect(p, "wilma.kuerbis.gewogen.schon");
            return;
        }
        k.gewogen = k.kg;
        k.gewogenUm = System.currentTimeMillis();
        k.name = p.getName();
        abbauen(k);
        dirty = true;
        geben(p, new ItemStack(Material.PUMPKIN_PIE, Riesenkuerbis.kuchen(k.kg)));
        ergebnisVars(p, k);
        if (jahr != PROBE) tagebuch.erlebt(p, Erlebnis.WETTBEWERB, T.t("Beim Kürbiswiegen: {0}!", Riesenkuerbis.kg(k.kg)));
        dialogs.redirect(p, k.kg < 50 ? "wilma.kuerbis.gewogen.klein"
                : k.kg >= 400 ? "wilma.kuerbis.gewogen.riesig" : "wilma.kuerbis.gewogen");
    }

    private void ergebnisVars(Player p, Kuerbis k) {
        List<Riesenkuerbis.Gewogen> liste = rangliste(k.jahr);
        dialogs.setVar(p, "kuerbis_gewicht", Riesenkuerbis.kg(k.gewogen));
        dialogs.setVar(p, "kuerbis_platz", String.valueOf(Math.max(1, Riesenkuerbis.platz(liste, k.spieler))));
        dialogs.setVar(p, "kuerbis_teilnehmer", String.valueOf(liste.size()));
    }

    private void standDialog(Player p) {
        int jahr = laeuft(p, KUERBIS);
        List<Riesenkuerbis.Gewogen> liste = rangliste(jahr >= 0 ? jahr : kuerbisJahr(fest(KUERBIS).orElse(null), p));
        if (liste.isEmpty()) {
            dialogs.redirect(p, "wilma.kuerbis.stand.leer");
            return;
        }
        dialogs.setVar(p, "kuerbis_erster", liste.getFirst().name());
        dialogs.setVar(p, "kuerbis_bestwert", Riesenkuerbis.kg(liste.getFirst().kg()));
        dialogs.setVar(p, "kuerbis_teilnehmer", String.valueOf(liste.size()));
        dialogs.redirect(p, "wilma.kuerbis.stand");
    }

    private int kuerbisJahr(Fest f, Player p) {
        return f == null ? ortszeit(p).getYear() : kuerbisJahr(f, ortszeit(p));
    }

    List<Riesenkuerbis.Gewogen> rangliste(int jahr) {
        List<Riesenkuerbis.Gewogen> alle = new ArrayList<>();
        for (Kuerbis k : kuerbisse.values()) {
            if (k.jahr == jahr && k.gewogen()) alle.add(new Riesenkuerbis.Gewogen(k.spieler, k.name, k.gewogen, k.gewogenUm));
        }
        return Riesenkuerbis.rangliste(alle);
    }

    // ---- Säen, gießen, schützen ---------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_BLOCK && a != Action.RIGHT_CLICK_AIR) return;
        if (e.getHand() != EquipmentSlot.HAND) {
            // Auch mit der anderen Hand wird nichts geschnitzt oder abgeerntet
            if (a == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null && geschuetzt(e.getClickedBlock())) e.setCancelled(true);
            return;
        }
        Player p = e.getPlayer();
        ItemStack hand = e.getItem();
        Block b = e.getClickedBlock();
        if (a == Action.RIGHT_CLICK_BLOCK && b != null) {
            if (geschuetzt(b)) {
                e.setCancelled(true);
                Kuerbis k = kuerbisse.get(bloecke.get(Pos.von(b)));
                if (items.is(hand, GIESSKANNE)) giessen(p, k);
                else zeigen(p, k);
                return;
            }
            if (items.is(hand, SAMEN)) {
                // Wer durch eine Tür geht oder eine Truhe öffnet, will gerade nicht säen
                if (e.useItemInHand() == Event.Result.DENY || !p.isSneaking() && StadtSchutz.reagiert(b)) return;
                e.setCancelled(true);
                if (e.getBlockFace() == BlockFace.UP) pflanzen(p, b);
                else leise(p, T.t("Säen kannst du nur oben auf die Wiese."));
                return;
            }
        }
        if (items.is(hand, GLUEHWUERMCHEN) && gasse != null && gasse.aktiv() && gasse.istGasse(p.getWorld())
                && fest(NACHT).isPresent()
                && LindengasseLayout.abstandAlteLinde(p.getLocation().getBlockX(), p.getLocation().getBlockZ())
                <= Gluehwuermchennacht.FREILASSEN_RADIUS) {
            e.setCancelled(true);
            freilassen(p);
        }
    }

    private static boolean kuerbisBlock(Block b) {
        return b.getType() == Material.PUMPKIN || b.getType() == STIEL;
    }

    private void pflanzen(Player p, Block boden) {
        Location l = boden.getLocation();
        Optional<Stadt> s = staedte.stadtBei(l);
        if (s.isEmpty() || !s.get().besitzer().equals(p.getUniqueId())) {
            leise(p, T.t("Den Riesenkürbis säst du in deiner eigenen Stadt."));
            return;
        }
        if (staedte.imInnenraum(l)) {
            leise(p, T.t("Drinnen wächst kein Riesenkürbis. Ab nach draußen!"));
            return;
        }
        Optional<Fest> f = fest(KUERBIS);
        if (f.isEmpty()) {
            leise(p, T.t("In diesem Jahr gibt es kein Kürbiswiegen."));
            return;
        }
        LocalDateTime t = ortszeit(p);
        int jahr = kuerbisJahr(f.get(), t);
        boolean probe = probeSaat.contains(p.getUniqueId());
        if (!probe && !saison(f.get(), t)) {
            leise(p, T.t("Gesät wird ab dem {0}, gewogen am {1}.", Formate.tagMonat(saisonStart(f.get(), jahr)), wiegetag(t)));
            return;
        }
        Kuerbis alt = kuerbisse.get(p.getUniqueId());
        if (alt != null && (probe ? aktiv(alt) : alt.jahr == jahr)) {
            leise(p, probe ? T.t("Erst muss dein Riesenkürbis gewogen werden, dann geht die Probe.")
                    : T.t("Du hast dieses Jahr schon einen Riesenkürbis gesät."));
            return;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Block g = boden.getRelative(dx, 0, dz);
                if (!erde(g) || !staedte.darfBauen(p, g.getLocation())) {
                    leise(p, T.t("Das Beet braucht 3 × 3 Blöcke Wiese oder Erde, eben und frei."));
                    return;
                }
                for (int dy = 1; dy <= Riesenkuerbis.HOEHE; dy++) {
                    Block o = boden.getRelative(dx, dy, dz);
                    if (!frei(o) || !staedte.darfBauen(p, o.getLocation())) {
                        leise(p, T.t("Über dem Beet braucht er Platz: 3 × 3 Blöcke, vier Blöcke hoch."));
                        return;
                    }
                }
            }
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!items.is(hand, SAMEN)) return;
        hand.setAmount(hand.getAmount() - 1);
        p.getInventory().setItemInMainHand(hand.getAmount() <= 0 ? null : hand);
        Kuerbis k = new Kuerbis();
        k.spieler = p.getUniqueId();
        k.name = p.getName();
        k.jahr = probe ? PROBE : jahr;
        k.welt = boden.getWorld().getName();
        k.x = boden.getX();
        k.y = boden.getY() + 1;
        k.z = boden.getZ();
        k.gesaet = spieltag.get();
        if (alt != null) entfernenAusIndex(alt);
        if (probe) probeSaat.remove(p.getUniqueId());
        kuerbisse.put(k.spieler, k);
        aufbauen(k);
        dirty = true;
        Location mitte = new Location(boden.getWorld(), k.x + 0.5, k.y + 0.2, k.z + 0.5);
        boden.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, mitte, 12, 0.8, 0.3, 0.8, 0);
        p.playSound(mitte, Sound.ITEM_CROP_PLANT, 1f, 0.9f);
        p.sendMessage(Component.text(T.t("✿ Gesät! "), KUERBIS_FARBE).append(Component.text(
                T.t("Gieß deinen Riesenkürbis jeden Tag mit der Gießkanne. Am {0} wird bei Wilma in der Lindengasse gewogen.", wiegetag(t)), SANFT)));
        if (!probe) tagebuch.erlebt(p, Erlebnis.WETTBEWERB, T.t("Einen Riesenkürbis gesät. Jetzt heißt es: jeden Tag gießen!"));
    }

    /** Wiese, Erde, Moos, Acker: Hier wächst ein Kürbis. */
    private static boolean erde(Block b) {
        return Halt.erde(b.getType()) || b.getType() == Material.FARMLAND;
    }

    private static boolean frei(Block b) {
        Material m = b.getType();
        return m.isAir() || b.isReplaceable() || Tag.SMALL_FLOWERS.isTagged(m);
    }

    private void giessen(Player p, Kuerbis k) {
        LocalDate heute = spieltag.get();
        if (heute.equals(k.gegossen)) {
            leise(p, T.t("Er hat heute schon Wasser bekommen. Morgen wieder!"));
            return;
        }
        int stufeVorher = Riesenkuerbis.stufe(k.kg);
        k.serie = Riesenkuerbis.serie(k.gegossen, heute, k.serie);
        double zufall = new SplittableRandom(k.spieler.getMostSignificantBits() ^ heute.toEpochDay() * 7919L).nextDouble();
        k.kg += Riesenkuerbis.zuwachs(k.kg, k.serie, zufall);
        k.tage++;
        k.gegossen = heute;
        dirty = true;
        aufbauen(k);
        World w = Bukkit.getWorld(k.welt);
        if (w != null) {
            Location oben = new Location(w, k.x + 0.5, k.y + Riesenkuerbis.stiel(Riesenkuerbis.stufe(k.kg))[1] + 0.3, k.z + 0.5);
            w.spawnParticle(Particle.SPLASH, oben, 40, 1.0, 0.4, 1.0, 0.1);
            w.playSound(oben, Sound.ITEM_BUCKET_EMPTY, 0.7f, 1.3f);
        }
        String wem = k.spieler.equals(p.getUniqueId()) ? "" : T.t(" (für {0})", k.name);
        String serie = k.serie >= 2 ? T.t(", {0} Tage am Stück", k.serie) : "";
        p.sendActionBar(Component.text(T.t("Gegossen{0}! Jetzt etwa {1}{2}.", wem, Riesenkuerbis.kg(k.kg), serie), KUERBIS_FARBE));
        if (Riesenkuerbis.stufe(k.kg) > stufeVorher && w != null) {
            w.playSound(new Location(w, k.x + 0.5, k.y + 1, k.z + 0.5), Sound.BLOCK_GRASS_PLACE, 1f, 0.6f);
            p.sendMessage(Component.text("✿ ", KUERBIS_FARBE).append(Component.text(
                    T.t("Der Riesenkürbis ist über Nacht ein ganzes Stück gewachsen!"), SANFT)));
        }
    }

    private void zeigen(Player p, Kuerbis k) {
        String wessen = k.spieler.equals(p.getUniqueId()) ? T.t("Dein Riesenkürbis") : T.t("Der Riesenkürbis von {0}", k.name);
        String durst = spieltag.get().equals(k.gegossen) ? T.t("Heute schon gegossen.") : T.t("Er hat Durst! (Gießkanne)");
        p.sendActionBar(Component.text(T.t("{0}: etwa {1}. {2}", wessen, Riesenkuerbis.kg(k.kg), durst), KUERBIS_FARBE));
    }

    /** Setzt die Blöcke der aktuellen Stufe (nur, wo Platz ist) und merkt sie sich. */
    private void aufbauen(Kuerbis k) {
        World w = Bukkit.getWorld(k.welt);
        if (w == null) return;
        int stufe = Riesenkuerbis.stufe(k.kg);
        for (int s = 1; s <= 4; s++) {
            if (s == stufe) continue;
            int[] d = Riesenkuerbis.stiel(s);
            Block b = w.getBlockAt(k.x + d[0], k.y + d[1], k.z + d[2]);
            if (b.getType() == STIEL) b.setType(Material.AIR, false);
        }
        for (int[] d : Riesenkuerbis.form(stufe)) {
            Block b = w.getBlockAt(k.x + d[0], k.y + d[1], k.z + d[2]);
            if (frei(b) || b.getType() == STIEL) b.setType(Material.PUMPKIN, false);
        }
        int[] st = Riesenkuerbis.stiel(stufe);
        Block stiel = w.getBlockAt(k.x + st[0], k.y + st[1], k.z + st[2]);
        if (frei(stiel)) stiel.setType(STIEL, false);
        indexieren(k);
    }

    private void indexieren(Kuerbis k) {
        entfernenAusIndex(k);
        if (!aktiv(k)) return;
        for (int[] d : Riesenkuerbis.form(4)) bloecke.put(new Pos(k.welt, k.x + d[0], k.y + d[1], k.z + d[2]), k.spieler);
        for (int s = 1; s <= 4; s++) {
            int[] d = Riesenkuerbis.stiel(s);
            bloecke.put(new Pos(k.welt, k.x + d[0], k.y + d[1], k.z + d[2]), k.spieler);
        }
    }

    private void entfernenAusIndex(Kuerbis k) {
        bloecke.values().removeIf(k.spieler::equals);
    }

    /** Wächst er noch (nicht gewogen, Ergebnisse noch offen, das Kürbiswiegen steht im Kalender)? */
    private boolean aktiv(Kuerbis k) {
        return !k.gewogen() && !ausgewertet.contains(KUERBIS + "-" + k.jahr) && fest(KUERBIS).isPresent();
    }

    /** Gehört der Block zu einem Riesenkürbis, der noch wächst? */
    private boolean geschuetzt(Block b) {
        UUID wem = bloecke.get(Pos.von(b));
        if (wem == null || !kuerbisBlock(b)) return false;
        Kuerbis k = kuerbisse.get(wem);
        return k != null && aktiv(k);
    }

    /** Nach dem Wiegen: Der Kürbis kommt aus der Stadt weg (Wilmas Helfer haben ihn abgeholt). */
    private void abbauen(Kuerbis k) {
        entfernenAusIndex(k);
        World w = Bukkit.getWorld(k.welt);
        if (w == null) return;
        for (int[] d : Riesenkuerbis.form(4)) {
            Block b = w.getBlockAt(k.x + d[0], k.y + d[1], k.z + d[2]);
            if (b.getType() == Material.PUMPKIN) b.setType(Material.AIR, false);
        }
        for (int s = 1; s <= 4; s++) {
            int[] d = Riesenkuerbis.stiel(s);
            Block b = w.getBlockAt(k.x + d[0], k.y + d[1], k.z + d[2]);
            if (b.getType() == STIEL) b.setType(Material.AIR, false);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (!geschuetzt(e.getBlock())) return;
        e.setCancelled(true);
        LocalDateTime t = ortszeit(e.getPlayer());
        leise(e.getPlayer(), T.t("Der Riesenkürbis wächst noch. Gewogen wird am {0} bei Wilma.", wiegetag(t)));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPiston(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(this::geschuetzt)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPiston(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(this::geschuetzt)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(this::geschuetzt);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(this::geschuetzt);
    }

    /** Endermen und Co. tragen keinen Riesenkürbis weg. */
    @EventHandler(ignoreCancelled = true)
    public void onChange(EntityChangeBlockEvent e) {
        if (geschuetzt(e.getBlock())) e.setCancelled(true);
    }

    /** Der Stiel ist aus Holz. */
    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        if (geschuetzt(e.getBlock())) e.setCancelled(true);
    }

    // ---- Glühwürmchen-Nacht -------------------------------------------------------------------------

    private void freilassen(Player p) {
        int jahr = laeuft(p, NACHT);
        if (jahr < 0) {
            leise(p, T.t("Heb deine Glühwürmchen für die Glühwürmchen-Nacht am {0} auf!", nachtTag(ortszeit(p))));
            return;
        }
        if (ausgewertet.contains(NACHT + "-" + jahr)) {
            leise(p, T.t("Die Glühwürmchen-Nacht ist schon vorbei."));
            return;
        }
        if (nachtJahr != jahr) {
            nachtJahr = jahr;
            nachtGesamt = 0;
            nachtSpieler.clear();
            nachtNamen.clear();
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        int n = p.isSneaking() ? hand.getAmount() : 1;
        hand.setAmount(hand.getAmount() - n);
        p.getInventory().setItemInMainHand(hand.getAmount() <= 0 ? null : hand);
        boolean erstes = !nachtSpieler.containsKey(p.getUniqueId());
        int stufeVorher = Gluehwuermchennacht.stufe(nachtGesamt);
        nachtGesamt += n;
        nachtSpieler.merge(p.getUniqueId(), n, Integer::sum);
        nachtNamen.put(p.getUniqueId(), p.getName());
        dirty = true;
        // Die Lichter fliegen von der Pfote hinauf unters Blätterdach, auf dieser Seite des Stamms
        Location von = p.getEyeLocation();
        World w = p.getWorld();
        double weit = Math.max(0.001, Math.hypot(von.getX(), von.getZ()));
        double zielX = von.getX() / weit * 2.5;
        double zielZ = von.getZ() / weit * 2.5;
        double zielY = LindengasseLayout.BODEN + 7.5;
        for (int i = 0; i <= 12; i++) {
            double f = i / 12.0;
            w.spawnParticle(Particle.FIREFLY, von.getX() + (zielX - von.getX()) * f, von.getY() + (zielY - von.getY()) * f,
                    von.getZ() + (zielZ - von.getZ()) * f, Math.min(4, n + 1), 0.25, 0.25, 0.25, 0);
        }
        w.playSound(von, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.5f);
        p.sendActionBar(Component.text(T.t("{0} in die alte Linde. Zusammen schon {1}!", (n == 1 ? T.t("Ein Glühwürmchen fliegt") : T.t("{0} Glühwürmchen fliegen", n)), nachtGesamt), NACHT_FARBE));
        if (erstes && jahr != PROBE) {
            tagebuch.erlebt(p, Erlebnis.WETTBEWERB, T.t("Bei der Glühwürmchen-Nacht Glühwürmchen an der alten Linde freigelassen."));
        }
        int stufe = Gluehwuermchennacht.stufe(nachtGesamt);
        if (stufe > stufeVorher) heller(stufe);
    }

    private void heller(int stufe) {
        String text = T.t(Gluehwuermchennacht.TEXTE[Math.min(stufe, Gluehwuermchennacht.TEXTE.length) - 1]);
        for (Player q : gasse.welt().getPlayers()) {
            Titel.zeigen(q, Title.title(Component.text(T.t("✿ Es wird heller ✿"), NACHT_FARBE), Component.text(text, SANFT),
                    Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(800))));
            q.sendMessage(Component.text(T.t("✿ Glühwürmchen-Nacht: "), NACHT_FARBE).append(Component.text(T.t("{0} ({1} Glühwürmchen)", text, nachtGesamt), SANFT)));
            beutel.klang(q, "jingle.erfolg");
        }
    }

    // ---- Jede Sekunde -------------------------------------------------------------------------------

    @Override
    public void run() {
        tick++;
        LocalDateTime jetzt = time.clock().now().toLocalDateTime();
        leuchten(jetzt);
        if (tick % 10 == 0) auswerten(jetzt, false);
        if (tick % 30 == 15) einladen();
        if (dirty && tick % 60 == 0) speichern();
    }

    /**
     * Einladungen per Brief, einmal im Jahr an alle mit eigener Stadt: Wilma, sobald es Samen gibt, und
     * Elio zwei Wochen vor der Glühwürmchen-Nacht (Zeit zum Fangen).
     */
    private void einladen() {
        Optional<Fest> wiegen = fest(KUERBIS);
        Optional<Fest> nacht = fest(NACHT);
        if (wiegen.isEmpty() && nacht.isEmpty()) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (staedte.stadt(p.getUniqueId()).isEmpty()) continue;
            LocalDateTime t = ortszeit(p);
            Spielstand s = staende.get(p);
            if (wiegen.isPresent() && saison(wiegen.get(), t)) {
                einladen(p, s, EINLADUNG_KUERBIS, kuerbisJahr(wiegen.get(), t), "wilma", "wettbewerb.kuerbis.samen",
                        Map.of("wiegetag", wiegetag(t)));
            }
            if (nacht.isPresent()) {
                int jahr = nachtJahrBei(nacht.get(), t);
                LocalDateTime beginn = nacht.get().beginn(jahr);
                if (!t.isBefore(beginn.minusDays(NACHT_VORLAUF_TAGE)) && t.isBefore(beginn)) {
                    einladen(p, s, EINLADUNG_NACHT, jahr, "elio", "wettbewerb.nacht.einladung", Map.of("nacht_tag", nachtTag(t)));
                }
            }
        }
    }

    private void einladen(Player p, Spielstand s, String notiz, int jahr, String figur, String anlass, Map<String, String> werte) {
        if (String.valueOf(jahr).equals(s.notiz(notiz))) return;
        if (post.figurBrief(p.getUniqueId(), p.getName(), figur, anlass, werte)) s.notiz(notiz, String.valueOf(jahr));
    }

    /** Lichter in der Linde und, je nach Stufe, über Platz und Gasse (nur, solange die Nacht läuft). */
    private void leuchten(LocalDateTime jetzt) {
        if (gasse == null || !gasse.aktiv() || gasse.welt() == null || gasse.welt().getPlayers().isEmpty()) return;
        int jahr = jahr(jetzt, NACHT);
        if (jahr < 0) return;
        int stufe = jahr == nachtJahr ? Gluehwuermchennacht.stufe(nachtGesamt) : 0;
        World w = gasse.welt();
        SplittableRandom r = new SplittableRandom(System.nanoTime());
        for (int i = 0; i < Gluehwuermchennacht.teilchen(stufe); i++) {
            double[] o = Gluehwuermchennacht.ort(stufe, r, LindengasseLayout.WEST + 6, LindengasseLayout.OST - 6);
            w.spawnParticle(Particle.FIREFLY, o[0], LindengasseLayout.BODEN + o[1], o[2], 1, 0.1, 0.1, 0.1, 0, null, true);
        }
    }

    /**
     * Zwölf Stunden nach dem Ende (Serverzeit, siehe {@link #NACHLAUF}): Rangliste und Briefe zum
     * Kürbiswiegen, Elios Dank für die Nacht. Jeder Termin wird nur einmal ausgewertet.
     *
     * @param sofort für Admins: auch, wenn das Fest gerade erst läuft
     */
    public List<String> auswerten(LocalDateTime jetzt, boolean sofort) {
        List<String> erledigt = new ArrayList<>();
        fest(KUERBIS).ifPresent(f -> {
            for (int jahr = jetzt.getYear() - 1; jahr <= jetzt.getYear(); jahr++) {
                if (faellig(f, jahr, jetzt, sofort) && ausgewertet.add(KUERBIS + "-" + jahr)) {
                    kuerbisBriefe(jahr);
                    erledigt.add(f.name() + " " + jahr);
                }
            }
        });
        fest(NACHT).ifPresent(f -> {
            for (int jahr = jetzt.getYear() - 1; jahr <= jetzt.getYear(); jahr++) {
                if (faellig(f, jahr, jetzt, sofort) && ausgewertet.add(NACHT + "-" + jahr)) {
                    nachtBriefe(jahr);
                    erledigt.add(f.name() + " " + jahr);
                }
            }
        });
        if (!erledigt.isEmpty()) {
            dirty = true;
            speichern();
        }
        return erledigt;
    }

    /**
     * Für Admins ({@code /pfote wettbewerb auswerten}): was schon begonnen hat, gleich auswerten, dazu
     * die Probeläufe (Briefe wie echt, danach ist alles wieder frei).
     */
    public List<String> auswertenSofort() {
        List<String> erledigt = new ArrayList<>(auswerten(time.clock().now().toLocalDateTime(), true));
        if (kuerbisse.values().stream().anyMatch(k -> k.jahr == PROBE)) {
            kuerbisBriefe(PROBE);
            kuerbisse.values().removeIf(k -> k.jahr == PROBE);
            erledigt.add(T.t("Kürbiswiegen (Probe)"));
        }
        if (nachtJahr == PROBE) {
            if (!nachtSpieler.isEmpty()) erledigt.add(T.t("Glühwürmchen-Nacht (Probe)"));
            nachtBriefe(PROBE);
            nachtJahr = -1;
            nachtGesamt = 0;
            nachtSpieler.clear();
            nachtNamen.clear();
        }
        dirty = true;
        speichern();
        return erledigt;
    }

    /**
     * Für Admins ({@code /pfote wettbewerb probe}): ein Samen, der auch außerhalb der Saat aufgeht. Der
     * Kürbis zählt nur für den Probelauf.
     *
     * @return false, wenn noch ein eigener Riesenkürbis wächst
     */
    public boolean probe(Player p) {
        Kuerbis k = kuerbisse.get(p.getUniqueId());
        if (k != null && aktiv(k) || fest(KUERBIS).isEmpty()) return false;
        probeSaat.add(p.getUniqueId());
        geben(p, items.create(SAMEN, 1));
        if (!hat(p, GIESSKANNE)) geben(p, items.create(GIESSKANNE, 1));
        return true;
    }

    /** Ist dieser Termin dran (vorbei samt Nachlauf, oder für Admins schon begonnen)? */
    static boolean faellig(Fest f, int jahr, LocalDateTime jetzt, boolean sofort) {
        return !jetzt.isBefore(f.ende(jahr).plus(NACHLAUF)) || sofort && !jetzt.isBefore(f.beginn(jahr));
    }

    private void kuerbisBriefe(int jahr) {
        List<Riesenkuerbis.Gewogen> liste = rangliste(jahr);
        for (int i = 0; i < liste.size(); i++) {
            Riesenkuerbis.Gewogen g = liste.get(i);
            int platz = i + 1;
            post.figurBrief(g.spieler(), g.name(), "wilma", "wettbewerb.kuerbis." + (platz <= 3 ? platz : "dabei"),
                    Map.of("kuerbis_gewicht", Riesenkuerbis.kg(g.kg()), "kuerbis_platz", String.valueOf(platz),
                            "kuerbis_teilnehmer", String.valueOf(liste.size())));
        }
        if (!liste.isEmpty()) {
            log.info(T.t("Kürbiswiegen {0} (Kürbisse: {1}), vorn {2} mit {3}", (jahr == PROBE ? T.t("(Probe)") : jahr), liste.size(), liste.getFirst().name(), Riesenkuerbis.kg(liste.getFirst().kg())));
        }
        // Was nicht gewogen wurde, bleibt als Deko stehen und darf abgebaut werden
        for (Kuerbis k : kuerbisse.values()) {
            if (k.jahr == jahr) entfernenAusIndex(k);
        }
    }

    private void nachtBriefe(int jahr) {
        if (nachtJahr != jahr || nachtSpieler.isEmpty()) return;
        String anlass = Gluehwuermchennacht.stufe(nachtGesamt) >= Gluehwuermchennacht.STUFEN.length
                ? "wettbewerb.nacht.hell" : "wettbewerb.nacht.danke";
        nachtSpieler.forEach((id, anzahl) -> post.figurBrief(id, nachtNamen.getOrDefault(id, "du"), "elio", anlass,
                Map.of("nacht_anzahl", String.valueOf(anzahl), "nacht_gesamt", String.valueOf(nachtGesamt))));
        log.info(T.t("Glühwürmchen-Nacht {0}, Glühwürmchen: {1}, dabei waren: {2}", (jahr == PROBE ? T.t("(Probe)") : jahr), nachtGesamt, nachtSpieler.size()));
    }

    // ---- /pfote wettbewerb ----------------------------------------------------------------------------

    /** Der eigene Stand bei beiden Wettbewerben. */
    public List<Component> stand(Player p) {
        List<Component> out = new ArrayList<>();
        LocalDateTime t = ortszeit(p);
        Optional<Fest> wiegen = fest(KUERBIS);
        if (wiegen.isPresent()) {
            int jahr = kuerbisJahr(wiegen.get(), t);
            out.add(Component.text(T.t("✿ Riesenkürbis: "), KUERBIS_FARBE).append(Component.text(
                    T.t("gewogen wird am {0} bei Wilma, Samen ab dem {1}.", wiegetag(t), Formate.tagMonat(saisonStart(wiegen.get(), jahr))), SANFT)));
            Kuerbis k = kuerbisse.get(p.getUniqueId());
            if (k != null && (k.jahr == jahr || k.jahr == PROBE)) {
                String zeile = (k.jahr == PROBE ? T.t("(Probe) ") : "") + (k.gewogen() ? T.t("Gewogen: {0}, Platz {1}.", Riesenkuerbis.kg(k.gewogen), Riesenkuerbis.platz(rangliste(k.jahr), k.spieler))
                        : T.t("Dein Kürbis: etwa {0}, {1}{2} gegossen{3}", Riesenkuerbis.kg(k.kg), k.tage, (k.tage == 1 ? T.t(" Tag") : T.t(" Tage")), (spieltag.get().equals(k.gegossen) ? T.t(", heute schon.") : T.t(", heute noch nicht."))));
                out.add(Component.text("  " + zeile, SANFT));
            }
            List<Riesenkuerbis.Gewogen> liste = rangliste(jahr);
            for (int i = 0; i < Math.min(3, liste.size()); i++) {
                out.add(Component.text("  " + (i + 1) + ". " + liste.get(i).name() + ": " + Riesenkuerbis.kg(liste.get(i).kg()), SANFT));
            }
        }
        if (fest(NACHT).isPresent()) {
            int jahr = laeuft(p, NACHT);
            String zeile = jahr >= 0
                    ? T.t("heute Nacht! Bisher {0} Glühwürmchen an der alten Linde.", (jahr == nachtJahr ? nachtGesamt : 0))
                    : T.t("am {0} an der alten Linde in der Lindengasse.", nachtTag(t));
            out.add(Component.text(T.t("✿ Glühwürmchen-Nacht: "), NACHT_FARBE).append(Component.text(zeile, SANFT)));
        }
        if (out.isEmpty()) out.add(Component.text(T.t("✿ In diesem Jahr gibt es keine Wettbewerbe."), SANFT));
        return out;
    }

    /** Für Admins: Der eigene Kürbis bekommt {@code tage} gegossene Tage auf einmal. */
    public Optional<String> wachsen(Player p, int tage) {
        Kuerbis k = kuerbisse.get(p.getUniqueId());
        if (k == null || !aktiv(k)) return Optional.empty();
        for (int i = 0; i < tage; i++) {
            k.serie = Math.min(k.serie + 1, Riesenkuerbis.SERIE_HOECHSTENS);
            k.kg += Riesenkuerbis.zuwachs(k.kg, k.serie, 0.5);
            k.tage++;
        }
        dirty = true;
        aufbauen(k);
        return Optional.of(Riesenkuerbis.kg(k.kg));
    }

    // ---- Hilfen -------------------------------------------------------------------------------------

    private boolean hat(Player p, String id) {
        for (ItemStack st : p.getInventory().getContents()) {
            if (items.is(st, id)) return true;
        }
        return false;
    }

    private static void geben(Player p, ItemStack st) {
        p.getInventory().addItem(st).values().forEach(x -> p.getWorld().dropItemNaturally(p.getLocation(), x));
    }

    private static void leise(Player p, String text) {
        p.sendActionBar(Component.text(text, SANFT));
    }

    // ---- Speichern ----------------------------------------------------------------------------------

    private void laden() {
        YamlConfiguration y = Standdatei.lesen(datei, log);
        ConfigurationSection ks = y.getConfigurationSection("kuerbis");
        if (ks != null) {
            for (String id : ks.getKeys(false)) {
                ConfigurationSection c = ks.getConfigurationSection(id);
                if (c == null) continue;
                try {
                    Kuerbis k = new Kuerbis();
                    k.spieler = UUID.fromString(id);
                    k.name = c.getString("name", "?");
                    k.jahr = c.getInt("jahr");
                    k.welt = c.getString("welt", "");
                    k.x = c.getInt("x");
                    k.y = c.getInt("y");
                    k.z = c.getInt("z");
                    k.kg = c.getDouble("kg", Riesenkuerbis.START_KG);
                    k.tage = c.getInt("tage");
                    k.serie = c.getInt("serie");
                    k.gesaet = datum(c.getString("gesaet"));
                    k.gegossen = datum(c.getString("gegossen"));
                    k.gewogen = c.getDouble("gewogen");
                    k.gewogenUm = c.getLong("gewogen-um");
                    kuerbisse.put(k.spieler, k);
                } catch (IllegalArgumentException e) {
                    log.warning(T.t("wettbewerbe.yml: Kürbis {0} übersprungen: {1}", id, e.getMessage()));
                    Standdatei.aufheben(datei, log);
                }
            }
        }
        ausgewertet.addAll(y.getStringList("ausgewertet"));
        ConfigurationSection n = y.getConfigurationSection("nacht");
        if (n != null) {
            nachtJahr = n.getInt("jahr", -1);
            nachtGesamt = n.getInt("gesamt");
            ConfigurationSection sp = n.getConfigurationSection("spieler");
            ConfigurationSection na = n.getConfigurationSection("namen");
            if (sp != null) {
                for (String id : sp.getKeys(false)) {
                    try {
                        UUID u = UUID.fromString(id);
                        nachtSpieler.put(u, sp.getInt(id));
                        nachtNamen.put(u, na == null ? "?" : na.getString(id, "?"));
                    } catch (IllegalArgumentException ignored) {
                        // kaputte Zeile
                    }
                }
            }
        }
        for (Kuerbis k : kuerbisse.values()) indexieren(k);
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
        y.options().setHeader(List.of(T.t("Pfotenhain: Stand der Wettbewerbe (Riesenkürbis, Glühwürmchen-Nacht)."),
                T.t("Wird vom Plugin geschrieben; nur bei gestopptem Server von Hand ändern.")));
        for (Kuerbis k : kuerbisse.values()) {
            String b = "kuerbis." + k.spieler + ".";
            y.set(b + "name", k.name);
            y.set(b + "jahr", k.jahr);
            y.set(b + "welt", k.welt);
            y.set(b + "x", k.x);
            y.set(b + "y", k.y);
            y.set(b + "z", k.z);
            y.set(b + "kg", Math.round(k.kg * 100) / 100.0);
            y.set(b + "tage", k.tage);
            y.set(b + "serie", k.serie);
            y.set(b + "gesaet", k.gesaet == null ? null : k.gesaet.toString());
            y.set(b + "gegossen", k.gegossen == null ? null : k.gegossen.toString());
            y.set(b + "gewogen", Math.round(k.gewogen * 100) / 100.0);
            y.set(b + "gewogen-um", k.gewogenUm);
        }
        y.set("ausgewertet", new ArrayList<>(ausgewertet));
        y.set("nacht.jahr", nachtJahr);
        y.set("nacht.gesamt", nachtGesamt);
        nachtSpieler.forEach((id, anzahl) -> {
            y.set("nacht.spieler." + id, anzahl);
            y.set("nacht.namen." + id, nachtNamen.getOrDefault(id, "?"));
        });
        try {
            Standdatei.schreiben(datei, y);
            dirty = false;
        } catch (IOException e) {
            log.warning(T.t("wettbewerbe.yml ließ sich nicht speichern: {0}", e.getMessage()));
        }
    }

    public void stop() {
        if (dirty) speichern();
    }
}
