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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Spielt jedem Spieler seine Musik: Stundenstücke mit Glockenspiel zur vollen Stunde, Wetter- und
 * Ortsvarianten. Der Client wiederholt Server-Sounds nicht selbst, deshalb startet der Director
 * jedes Stück nach seinem Ende neu (Länge aus dem Klang-Manifest).
 */
public final class MusicDirector implements Runnable {

    private static final class State {
        String playing;
        long endsAt;
        String pending;
        long pendingAt;
        String forced;
        /** Erzwungenes Stück nur einmal spielen, danach wieder automatisch. */
        boolean once;
    }

    private final SoundCatalog sounds;
    private final PlaceRegistry places;
    private final PlayerPrefs prefs;
    private final TimeService time;
    private final PfotenhainConfig config;
    private final Predicate<Player> ready;
    /** Orte, die nicht in places stehen, weil es sie in jeder Stadt gibt (z. B. das Rathaus). */
    private Function<Player, Optional<String>> ortMusik = p -> Optional.empty();
    private final Map<UUID, State> states = new HashMap<>();

    public MusicDirector(SoundCatalog sounds, PlaceRegistry places, PlayerPrefs prefs, TimeService time,
                         PfotenhainConfig config, Predicate<Player> ready) {
        this.sounds = sounds;
        this.places = places;
        this.prefs = prefs;
        this.time = time;
        this.config = config;
        this.ready = ready;
    }

    @Override
    public void run() {
        long now = Bukkit.getCurrentTick();
        for (Player p : Bukkit.getOnlinePlayers()) {
            update(p, now);
        }
    }

    public void update(Player p, long now) {
        State s = states.computeIfAbsent(p.getUniqueId(), u -> new State());
        if (!config.musicEnabled() || !prefs.music(p) || !ready.test(p)
                || !(config.isTownWorld(p.getWorld().getName()) || config.isIslandWorld(p.getWorld().getName()))) {
            stop(p, s);
            return;
        }
        String desired = s.forced != null ? s.forced : desired(p);
        if (!sounds.has("musik." + desired)) {
            desired = MusicSelector.hourly(time.moment(p).hour());
        }
        if (s.pending != null) {
            if (!s.pending.equals(desired) && !"jingle".equals(s.playing)) {
                s.pending = desired;
            }
            if (now >= s.pendingAt) {
                start(p, s, s.pending, now);
                s.pending = null;
            }
            return;
        }
        if (s.playing == null) {
            start(p, s, desired, now);
            return;
        }
        if (!s.playing.equals(desired)) {
            boolean chime = config.hourChime() && MusicSelector.isHourly(s.playing) && MusicSelector.isHourly(desired);
            p.stopSound(SoundStop.named(sounds.get("musik." + s.playing).key()));
            if (chime && sounds.has("jingle.stunde")) {
                Klang jingle = sounds.get("jingle.stunde");
                p.playSound(jingle.sound(Sound.Source.MUSIC, 1f, 1f), Sound.Emitter.self());
                s.playing = "jingle";
                s.pending = desired;
                s.pendingAt = now + jingle.durationTicks() + 10;
            } else {
                s.playing = null;
                s.pending = desired;
                s.pendingAt = now + 10;
            }
            return;
        }
        long gap = Math.round(config.musicGapSeconds() * 20);
        if (now >= s.endsAt + gap) {
            if (s.once && s.playing.equals(s.forced)) {
                s.forced = null;
                s.once = false;
                return; // nächster Durchlauf wechselt zurück zur Automatik
            }
            start(p, s, s.playing, now);
        }
    }

    /** Musik für Orte, die das Plugin selbst kennt (vor den Orten aus places geprüft, also bitte schnell). */
    public void ortMusik(Function<Player, Optional<String>> f) {
        this.ortMusik = f == null ? p -> Optional.empty() : f;
    }

    /** Welches Stück soll für diesen Spieler laufen? */
    public String desired(Player p) {
        Moment m = time.moment(p);
        Location l = p.getLocation();
        String hier = ortMusik.apply(p).orElseGet(() -> places.at(p.getWorld().getName(), l.getX(), l.getY(), l.getZ(),
                m.dayOfWeek(), m.hour()).map(Place::music).orElse(null));
        long firstVisit = prefs.firstVisit(p, System.currentTimeMillis());
        boolean newcomer = System.currentTimeMillis() - firstVisit < config.arrivalMinutes() * 60_000L;
        return MusicSelector.select(new MusicSelector.Context(m, hier, config.isIslandWorld(p.getWorld().getName()), newcomer));
    }

    private void start(Player p, State s, String track, long now) {
        Klang k = sounds.get("musik." + track);
        p.playSound(k.sound(Sound.Source.MUSIC, 1f, 1f), Sound.Emitter.self());
        s.playing = track;
        s.endsAt = now + k.durationTicks();
    }

    private void stop(Player p, State s) {
        if (s.playing != null) {
            if (!"jingle".equals(s.playing)) {
                p.stopSound(SoundStop.named(sounds.get("musik." + s.playing).key()));
            }
            s.playing = null;
            s.pending = null;
        }
    }

    /** Stück erzwingen (Admin) oder mit null wieder der Automatik überlassen. */
    public void force(Player p, String track) {
        State s = states.computeIfAbsent(p.getUniqueId(), u -> new State());
        s.forced = track;
        s.once = false;
        restart(p);
    }

    /** Spielt ein Stück einmal ganz (z. B. ein Lied am Lagerfeuer), danach geht es automatisch weiter. */
    public void playOnce(Player p, String track) {
        State s = states.computeIfAbsent(p.getUniqueId(), u -> new State());
        s.forced = track;
        s.once = true;
        restart(p);
    }

    /** Stoppt das aktuelle Stück; beim nächsten Durchlauf startet die passende Musik neu. */
    public void restart(Player p) {
        State s = states.get(p.getUniqueId());
        if (s != null) {
            stop(p, s);
        }
    }

    public Optional<String> playing(Player p) {
        State s = states.get(p.getUniqueId());
        return s == null ? Optional.empty() : Optional.ofNullable(s.playing);
    }

    public void forget(Player p) {
        states.remove(p.getUniqueId());
    }

    public void stopAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            State s = states.get(p.getUniqueId());
            if (s != null) stop(p, s);
        }
        states.clear();
    }
}
