package dev.pfotenhain.fest;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.npc.NpcDefinition;
import dev.pfotenhain.npc.NpcService;
import dev.pfotenhain.post.PostService;
import dev.pfotenhain.spieler.PlayerPrefs;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.tagebuch.Erlebnis;
import dev.pfotenhain.tagebuch.Notiz;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.TimeService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/**
 * Feste im Jahreslauf (feste.yml) und Geburtstage: Ankündigung, Briefe, Begrüßungen und Effekte.
 * Feste gelten in der Zeitzone des Spielers; Laternen bei Figuren und Nachbarn richten sich nach der
 * Serverzeit, weil alle sie sehen.
 */
public final class FestService implements Runnable {

    private static final TextColor FEST = TextColor.color(0xF2A65A);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final Color[] FARBEN = {Color.fromRGB(0xFF8FAB), Color.fromRGB(0xFFD166), Color.fromRGB(0x8ECAE6),
            Color.fromRGB(0x95D5B2), Color.fromRGB(0xCDB4DB), Color.fromRGB(0xFFFFFF), Color.fromRGB(0xF4A261)};

    private final Plugin plugin;
    private final Festkalender kalender;
    private final TimeService time;
    private final PostService post;
    private final SpielstandService staende;
    private final PlayerPrefs prefs;
    private final NpcService npcs;
    private final Geldbeutel beutel;
    private Notiz tagebuch = Notiz.KEINE;
    private final Predicate<World> pfotenhainWelt;
    private final Predicate<Player> drinnen;
    private final Predicate<Player> imDialog;
    private final boolean aktiv;
    private final boolean feuerwerk;
    /** Zum Ausprobieren erzwungene Feste: id → bis wann. */
    private final Map<String, Instant> probe = new HashMap<>();
    /** Zuletzt gezeigte Zahl des Neujahrs-Countdowns (0 = schon gratuliert). */
    private final Map<UUID, Integer> countdown = new HashMap<>();
    private boolean laternenAn;
    private long tick;

    public FestService(Plugin plugin, Festkalender kalender, TimeService time, PostService post, SpielstandService staende,
                       PlayerPrefs prefs, NpcService npcs, Geldbeutel beutel, Predicate<World> pfotenhainWelt,
                       Predicate<Player> drinnen, Predicate<Player> imDialog) {
        this.plugin = plugin;
        this.kalender = kalender;
        this.time = time;
        this.post = post;
        this.staende = staende;
        this.prefs = prefs;
        this.npcs = npcs;
        this.beutel = beutel;
        this.pfotenhainWelt = pfotenhainWelt;
        this.drinnen = drinnen;
        this.imDialog = imDialog;
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("feste");
        this.aktiv = c == null || c.getBoolean("aktiv", true);
        this.feuerwerk = c == null || c.getBoolean("feuerwerk", true);
    }

    /** Was hier passiert, kommt ins Tagebuch. */
    public void tagebuch(Notiz tagebuch) {
        this.tagebuch = tagebuch == null ? Notiz.KEINE : tagebuch;
    }

    public Festkalender kalender() {
        return kalender;
    }

    // ---- Was läuft gerade? --------------------------------------------------------------------------

    /** Feste, die zu dieser Ortszeit laufen, samt der zum Ausprobieren erzwungenen. */
    public List<Festkalender.Laufend> laufend(LocalDateTime t) {
        if (!aktiv) return List.of();
        List<Festkalender.Laufend> l = new ArrayList<>(kalender.laufend(t));
        Instant jetzt = time.clock().now().toInstant();
        probe.values().removeIf(bis -> bis.isBefore(jetzt));
        for (String id : probe.keySet()) {
            if (l.stream().anyMatch(x -> x.fest().id().equals(id))) continue;
            kalender.fest(id).ifPresent(f -> l.add(new Festkalender.Laufend(f, t.getYear())));
        }
        return l;
    }

    public List<Festkalender.Laufend> laufend(Player p) {
        return laufend(time.moment(p).time().toLocalDateTime());
    }

    private boolean istProbe(Festkalender.Laufend l, LocalDateTime t) {
        return probe.containsKey(l.fest().id()) && kalender.laufend(t).stream().noneMatch(x -> x.fest().id().equals(l.fest().id()));
    }

    /** Laternenfest nach Serverzeit (Figuren und Nachbarn sehen alle gleich aus). */
    public boolean laternen() {
        return laufend(time.clock().now().toLocalDateTime()).stream().anyMatch(l -> l.fest().effekt().equals("laternen"));
    }

    /** Anlässe für Begrüßungen: "fest.<id>" für laufende Feste, "geburtstag" am Geburtstag des Spielers. */
    public List<String> anlaesse(Player p) {
        Moment m = time.moment(p);
        List<String> a = new ArrayList<>();
        for (Festkalender.Laufend l : laufend(m.time().toLocalDateTime())) a.add("fest." + l.fest().id());
        if (staende.get(p).hatGeburtstag(m.time().toLocalDate())) a.add("geburtstag");
        return a;
    }

    /** Für Admins: Ein Fest läuft ab jetzt für ein paar Minuten (Briefe dazu einmal im Jahr). */
    public Optional<Fest> ausprobieren(String id, Duration dauer) {
        Optional<Fest> f = kalender.fest(id);
        f.ifPresent(x -> probe.put(id, time.clock().now().toInstant().plus(dauer)));
        return f;
    }

    // ---- Jede Sekunde -------------------------------------------------------------------------------

    @Override
    public void run() {
        if (!aktiv) return;
        tick++;
        if (tick % 2 == 0) {
            boolean an = laternen();
            if (an || laternenAn) npcLaternen(an);
            laternenAn = an;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            Moment m = time.moment(p);
            LocalDateTime t = m.time().toLocalDateTime();
            for (Festkalender.Laufend l : laufend(t)) {
                boolean test = istProbe(l, t);
                ankuendigen(p, l, test);
                post.festBriefe(p, l.fest().id(), l.jahr(), test);
                effekt(p, l, t);
            }
            geburtstag(p, m.time().toLocalDate());
        }
    }

    private void ankuendigen(Player p, Festkalender.Laufend l, boolean test) {
        String key = "fest." + l.termin() + (test ? ".probe" : "");
        if (prefs.flag(p, key) || imDialog.test(p)) return;
        prefs.flag(p, key, true);
        Fest f = l.fest();
        p.showTitle(Title.title(Component.text("✿ " + f.name() + " ✿", FEST), Component.text(f.text(), SANFT),
                Title.Times.times(Duration.ofMillis(600), Duration.ofSeconds(4), Duration.ofSeconds(1))));
        p.sendMessage(Component.text("✿ " + f.name() + (f.text().isBlank() ? "" : ": "), FEST)
                .append(Component.text(f.text(), SANFT)));
        beutel.klang(p, "jingle.erfolg");
        if (!test) tagebuch.erlebt(p, Erlebnis.FEST, T.t("„{0}“ mitgefeiert.", f.name()));
    }

    private void geburtstag(Player p, LocalDate heute) {
        if (!staende.get(p).hatGeburtstag(heute)) return;
        post.geburtstagsBriefe(p, heute.getYear());
        String key = "geburtstag.gefeiert." + heute.getYear();
        if (prefs.flag(p, key) || imDialog.test(p)) return;
        prefs.flag(p, key, true);
        p.showTitle(Title.title(Component.text(T.t("Alles Gute zum Geburtstag!"), FEST), Component.text("✿ " + p.getName() + " ✿", SANFT),
                Title.Times.times(Duration.ofMillis(600), Duration.ofSeconds(5), Duration.ofSeconds(1))));
        p.sendMessage(Component.text(T.t("✿ Alles Gute zum Geburtstag, {0}! ", p.getName()), FEST)
                .append(Component.text(T.t("Heute wird im ganzen Dorf an dich gedacht. Schau mal in deinen Briefkasten."), SANFT)));
        beutel.klang(p, "jingle.geburtstag");
        tagebuch.erlebt(p, Erlebnis.GEBURTSTAG, T.t("Heute hatte ich Geburtstag! Das ganze Dorf hat an mich gedacht."));
        if (pfotenhainWelt.test(p.getWorld())) {
            p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1.2, 0), 30, 0.8, 0.8, 0.8, 0);
        }
    }

    // ---- Effekte ------------------------------------------------------------------------------------

    private void effekt(Player p, Festkalender.Laufend l, LocalDateTime t) {
        if (!pfotenhainWelt.test(p.getWorld())) return;
        switch (l.fest().effekt()) {
            case "feuerwerk" -> neujahr(p, t);
            case "blueten" -> {
                if (tick % 2 == 0 && !drinnen.test(p)) {
                    p.spawnParticle(Particle.CHERRY_LEAVES, p.getLocation().add(0, 4, 0), 10, 7, 2, 7, 0);
                }
            }
            default -> {
                // laternen: Figuren und Nachbarn, siehe npcLaternen und BewohnerService
            }
        }
    }

    /** Countdown in den letzten zehn Sekunden, „Frohes neues Jahr!“ und Raketen am Himmel. */
    private void neujahr(Player p, LocalDateTime t) {
        UUID id = p.getUniqueId();
        LocalTime uhr = t.toLocalTime();
        if (uhr.isAfter(LocalTime.of(23, 59, 45))) {
            LocalDateTime mitternacht = t.toLocalDate().plusDays(1).atStartOfDay();
            int rest = (int) Math.ceil(Duration.between(t, mitternacht).toMillis() / 1000.0);
            if (rest >= 1 && rest <= 10 && !Integer.valueOf(rest).equals(countdown.get(id)) && !imDialog.test(p)) {
                countdown.put(id, rest);
                p.showTitle(Title.title(Component.text(String.valueOf(rest), FEST), Component.empty(),
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(900), Duration.ofMillis(100))));
                beutel.klang(p, "ui.auswahl");
            }
        } else if (uhr.isBefore(LocalTime.of(0, 1)) && !Integer.valueOf(0).equals(countdown.get(id))) {
            countdown.put(id, 0);
            p.showTitle(Title.title(Component.text(T.t("Frohes neues Jahr!"), FEST), Component.text("✿ " + t.getYear() + " ✿", SANFT),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(5), Duration.ofSeconds(1))));
            beutel.klang(p, "jingle.erfolg");
            for (int i = 0; i < 6; i++) rakete(p);
        } else if (uhr.isAfter(LocalTime.NOON)) {
            countdown.remove(id); // neuer Abend, neues Jahr: Countdown und Glückwunsch wieder frei
        }
        if (!feuerwerk || drinnen.test(p)) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        boolean mitternacht = uhr.isBefore(LocalTime.of(0, 15));
        boolean spaet = uhr.isBefore(LocalTime.of(3, 0));
        boolean abends = uhr.isAfter(LocalTime.of(21, 0));
        int chance = mitternacht ? 85 : spaet ? 15 : abends ? 12 : 4;
        if (r.nextInt(100) < chance) rakete(p);
        if (mitternacht && r.nextInt(100) < 40) rakete(p);
    }

    /** Eine Rakete unter freiem Himmel in der Nähe, die hoch oben platzt. */
    private void rakete(Player p) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        World w = p.getWorld();
        double winkel = r.nextDouble(Math.PI * 2);
        double abstand = r.nextDouble(6, 18);
        int x = (int) Math.floor(p.getLocation().getX() + Math.cos(winkel) * abstand);
        int z = (int) Math.floor(p.getLocation().getZ() + Math.sin(winkel) * abstand);
        if (!w.isChunkLoaded(x >> 4, z >> 4)) return;
        int boden = w.getHighestBlockYAt(x, z);
        if (boden > p.getLocation().getY() + 6) return;
        Location l = new Location(w, x + 0.5, boden + 1.0, z + 0.5);
        w.spawn(l, Firework.class, fw -> {
            FireworkMeta m = fw.getFireworkMeta();
            m.addEffect(FireworkEffect.builder()
                    .with(switch (r.nextInt(4)) {
                        case 0 -> FireworkEffect.Type.BALL;
                        case 1 -> FireworkEffect.Type.STAR;
                        case 2 -> FireworkEffect.Type.BURST;
                        default -> FireworkEffect.Type.BALL_LARGE;
                    })
                    .withColor(FARBEN[r.nextInt(FARBEN.length)], FARBEN[r.nextInt(FARBEN.length)])
                    .withFade(FARBEN[r.nextInt(FARBEN.length)])
                    .trail(r.nextBoolean()).flicker(r.nextInt(3) == 0).build());
            m.setPower(2);
            fw.setFireworkMeta(m);
            fw.setTicksToDetonate(r.nextInt(32, 46));
        });
    }

    /** Am Laternenfest tragen die Figuren im Dorf eine Laterne. */
    private void npcLaternen(boolean an) {
        for (NpcDefinition d : npcs.registry().all()) {
            Entity e = npcs.entity(d.id());
            if (!(e instanceof LivingEntity le) || le.getEquipment() == null) continue;
            Material hand = le.getEquipment().getItemInMainHand().getType();
            if (an && hand != Material.LANTERN) le.getEquipment().setItemInMainHand(new ItemStack(Material.LANTERN));
            else if (!an && hand == Material.LANTERN) le.getEquipment().setItemInMainHand(null);
        }
    }

    public void stop() {
        if (laternenAn) npcLaternen(false);
        laternenAn = false;
    }
}
