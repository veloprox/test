package dev.pfotenhain.musik;

import dev.pfotenhain.PfotenhainConfig;
import dev.pfotenhain.klang.Klang;
import dev.pfotenhain.klang.SoundCatalog;
import dev.pfotenhain.ort.Place;
import dev.pfotenhain.ort.PlaceRegistry;
import dev.pfotenhain.spieler.PlayerPrefs;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.TimeService;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Spielt jedem Spieler seine Musik: Stundenstücke, Wetter- und Ortsvarianten. Der Client wiederholt
 * Server-Sounds nicht selbst, deshalb startet der Director jedes Stück nach seinem Ende neu (Länge
 * aus dem Klang-Manifest). Wann gewechselt wird, entscheidet der {@link Musikablauf}: Hintergrundmusik
 * spielt zu Ende, an Orten mit eigener Musik endet das Stück auf einer Taktgrenze mit seinem Ausklang.
 * Läuft jeden Tick, damit ein Schnitt auf dem Takt liegt.
 */
public final class MusicDirector implements Runnable {

    /** So oft (in Ticks) schaut der Director nach, ob ein anderes Stück passt, wenn nichts fällig ist. */
    private static final int UMSCHAUEN = 10;
    /** Reihen von Stücken, die nacheinander laufen: ID → Präfix ihrer Stücke. */
    static final Map<String, String> REIHEN = Map.of("club", "club_");

    private final SoundCatalog sounds;
    private final PlaceRegistry places;
    private final PlayerPrefs prefs;
    private final TimeService time;
    private final PfotenhainConfig config;
    private final Predicate<Player> ready;
    private final Musikablauf.Katalog katalog;
    /** Orte, die nicht in places stehen, weil es sie in jeder Stadt gibt (z. B. das Rathaus). */
    private Function<Player, Optional<String>> ortMusik = p -> Optional.empty();
    /** Wohin jemand gerade unterwegs ist (Zug, Rundflug). */
    private Function<Player, Optional<Location>> reiseziel = p -> Optional.empty();
    private final Map<UUID, Musikablauf> ablaeufe = new HashMap<>();
    private final Map<String, List<String>> reihen = new HashMap<>();
    private long runde;

    public MusicDirector(SoundCatalog sounds, PlaceRegistry places, PlayerPrefs prefs, TimeService time,
                         PfotenhainConfig config, Predicate<Player> ready) {
        this.sounds = sounds;
        this.places = places;
        this.prefs = prefs;
        this.time = time;
        this.config = config;
        this.ready = ready;
        this.katalog = katalog(sounds);
    }

    /** Die Sicht des Ablaufs auf den Klang-Katalog. */
    public static Musikablauf.Katalog katalog(SoundCatalog sounds) {
        return new Musikablauf.Katalog() {
            @Override
            public long dauerMs(String klang) {
                return sounds.find(klang).map(Klang::durationMs).orElse(0L);
            }

            @Override
            public int[] takteMs(String klang) {
                return sounds.find(klang).map(Klang::takteMs).orElse(new int[0]);
            }

            @Override
            public long weiterMs(String klang) {
                return sounds.find(klang).map(Klang::weiterMs).orElse(0L);
            }

            @Override
            public boolean gibt(String klang) {
                return sounds.has(klang);
            }
        };
    }

    /** Echte Zeit in Millisekunden (monoton), unabhängig davon, wie flüssig der Server tickt. */
    public static long jetzt() {
        return System.nanoTime() / 1_000_000L;
    }

    @Override
    public void run() {
        runde++;
        long jetzt = jetzt();
        for (Player p : Bukkit.getOnlinePlayers()) {
            // nicht alle in derselben Runde umschauen lassen
            update(p, jetzt, Math.floorMod(runde + p.getEntityId(), UMSCHAUEN) == 0);
        }
    }

    private void update(Player p, long jetzt, boolean umschauen) {
        Musikablauf a = ablauf(p);
        if (!aktiv(p)) {
            ausfuehren(p, a.anhalten());
            return;
        }
        if (!umschauen && !a.faellig(jetzt)) return;
        a.einstellen(Math.round(config.musicGapSeconds() * 1000), config.hourChime());
        ausfuehren(p, a.weiter(jetzt, soll(p)));
    }

    private boolean aktiv(Player p) {
        String welt = p.getWorld().getName();
        return config.musicEnabled() && prefs.music(p) && ready.test(p)
                && (config.isTownWorld(welt) || config.isIslandWorld(welt));
    }

    private Musikablauf ablauf(Player p) {
        return ablaeufe.computeIfAbsent(p.getUniqueId(), u -> new Musikablauf(katalog, this::reihe));
    }

    /** Das Stück (oder die Reihe) der Automatik; fehlt es im Paket, das Stundenstück. */
    private String soll(Player p) {
        String s = desired(p);
        return bekannt(s) != null ? s : MusicSelector.hourly(time.moment(p).hour());
    }

    /** Die Stücke einer Reihe aus dem Paket, z. B. "club" → alle "club_…"; sonst leer. */
    public List<String> reihe(String id) {
        if (id == null || !REIHEN.containsKey(id)) return List.of();
        return reihen.computeIfAbsent(id, r -> reihe(r, sounds.musicIds()));
    }

    /** Die Stücke einer Reihe unter den gegebenen Stücken, sonst leer (auch für Tests ohne Server). */
    public static List<String> reihe(String id, java.util.Collection<String> musikIds) {
        String praefix = id == null ? null : REIHEN.get(id);
        if (praefix == null) return List.of();
        return musikIds.stream().filter(m -> m.startsWith(praefix)).sorted().toList();
    }

    private void ausfuehren(Player p, List<Musikablauf.Schritt> schritte) {
        for (Musikablauf.Schritt s : schritte) {
            Optional<Klang> k = sounds.find(s.klang());
            if (k.isEmpty()) continue;
            if (s.spielen()) {
                p.playSound(k.get().sound(Sound.Source.MUSIC, 1f, 1f), Sound.Emitter.self());
            } else {
                p.stopSound(SoundStop.named(k.get().key()));
            }
        }
    }

    /** Musik für Orte, die das Plugin selbst kennt (vor den Orten aus places geprüft, also bitte schnell). */
    public void ortMusik(Function<Player, Optional<String>> f) {
        this.ortMusik = f == null ? p -> Optional.empty() : f;
    }

    /**
     * Unterwegs zählt für die Musik schon der Ort der Ankunft. Sonst begänne im Zug kurz das Stundenstück und
     * klänge gleich wieder aus, sobald er in die Lindengasse einfährt.
     */
    public void reiseziel(Function<Player, Optional<Location>> f) {
        this.reiseziel = f == null ? p -> Optional.empty() : f;
    }

    /** Welches Stück soll für diesen Spieler laufen? */
    public String desired(Player p) {
        Moment m = time.moment(p);
        Location l = reiseziel.apply(p).filter(z -> p.getWorld().equals(z.getWorld())).orElseGet(p::getLocation);
        String hier = ortMusik.apply(p).orElseGet(() -> places.at(p.getWorld().getName(), l.getX(), l.getY(), l.getZ(),
                m.dayOfWeek(), m.hour()).map(Place::music).orElse(null));
        long firstVisit = prefs.firstVisit(p, System.currentTimeMillis());
        boolean newcomer = System.currentTimeMillis() - firstVisit < config.arrivalMinutes() * 60_000L;
        return MusicSelector.select(new MusicSelector.Context(m, hier, config.isIslandWorld(p.getWorld().getName()), newcomer));
    }

    /** Stück erzwingen (Admin) oder mit null wieder der Automatik überlassen; wechselt mit Ausklang. */
    public void force(Player p, String track) {
        ablauf(p).erzwingen(bekannt(track), false, jetzt());
    }

    /** Spielt ein Stück einmal ganz (z. B. ein Lied am Lagerfeuer), danach geht es automatisch weiter. */
    public void playOnce(Player p, String track) {
        ablauf(p).erzwingen(bekannt(track), true, jetzt());
    }

    private String bekannt(String track) {
        return track != null && (sounds.has("musik." + track) || !reihe(track).isEmpty()) ? track : null;
    }

    /** Alle Stücke und die Reihen, die Stücke haben (für Befehle und Orte). */
    public List<String> stueckeUndReihen() {
        List<String> alle = new java.util.ArrayList<>(sounds.musicIds());
        REIHEN.keySet().stream().filter(r -> !reihe(r).isEmpty()).sorted().forEach(alle::add);
        return alle;
    }

    /** Titel eines Stücks, bei einer Reihe die Titel ihrer Stücke; leer, wenn es beides nicht gibt. */
    public Optional<String> titel(String id) {
        if (id == null) return Optional.empty();
        if (sounds.has("musik." + id)) return Optional.of(sounds.get("musik." + id).titel());
        List<String> r = reihe(id);
        if (r.isEmpty()) return Optional.empty();
        return Optional.of(String.join(", ", r.stream().map(s -> sounds.get("musik." + s).titel()).toList()));
    }

    /** Stoppt sofort alles; beim nächsten Durchlauf startet die passende Musik neu. */
    public void restart(Player p) {
        Musikablauf a = ablaeufe.get(p.getUniqueId());
        if (a != null) ausfuehren(p, a.anhalten());
    }

    /**
     * Nach einem Wechsel der Welt oder einer Wiederbelebung: Der Client hat die Musik gestoppt (sie hing
     * an der alten Spielfigur). Kurz darauf beginnt sie neu.
     */
    public void weltwechsel(Player p) {
        Musikablauf a = ablaeufe.get(p.getUniqueId());
        if (a != null) ausfuehren(p, a.weltwechsel(jetzt()));
    }

    /**
     * Wo ein Spieler gerade in seiner Musik ist.
     *
     * @param stueck  das Stück (ohne "musik.")
     * @param beginn  wann es begann, monotone Millisekunden wie {@link #jetzt()}
     * @param takteMs Anfang jedes Takts im Stück (leer, wenn das Manifest keine Takte kennt)
     */
    public record Takt(String stueck, long beginn, int[] takteMs) {
    }

    /** Das laufende Stück eines Spielers mit seinen Takten; leer ohne Musik oder während der Stundenglocke. */
    public Optional<Takt> takt(Player p) {
        Musikablauf a = ablaeufe.get(p.getUniqueId());
        if (a == null || a.laeuft() == null || a.gestartet() < 0) return Optional.empty();
        String s = a.laeuft();
        return Optional.of(new Takt(s, a.gestartet(), katalog.takteMs("musik." + s)));
    }

    public Optional<String> playing(Player p) {
        Musikablauf a = ablaeufe.get(p.getUniqueId());
        return a == null ? Optional.empty() : Optional.ofNullable(a.laeuft());
    }

    public void forget(Player p) {
        ablaeufe.remove(p.getUniqueId());
    }

    public void stopAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Musikablauf a = ablaeufe.get(p.getUniqueId());
            if (a != null) ausfuehren(p, a.anhalten());
        }
        ablaeufe.clear();
    }
}
