package dev.pfotenhain.anzeige;

import dev.pfotenhain.dialog.hud.BrettComposer;
import dev.pfotenhain.dialog.hud.FrameComposer;
import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.zeit.Moment;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

/**
 * Das HUD-Brettchen oben in der Mitte: Uhrzeit und Tag auf einem kleinen hellen Schild, darunter die
 * Eicheln. Ein Streifen am Schild hat die Farbe des Himmels (morgens, am Tag, abends, nachts), und der
 * Doppelpunkt der Uhr blinkt. Es ist der Titel einer weißen Bossbar, deren Leiste das Ressourcenpaket
 * durchsichtig macht. Eine zweite, leere Bossbar hält den Platz darunter frei, damit andere Leisten
 * (Café, Wolkeninsel) nicht ins Brettchen rutschen. Ändert sich der Eichelstand, zählt die Zahl zum
 * neuen Stand hin.
 *
 * <p>Auf Bedrock und auf Servern ohne Ressourcenpaket zeigt die Bossbar dieselben Angaben als
 * schlichten Text, und ihre Leiste füllt sich über den Tag. Wer das Paket nicht geladen hat, sieht
 * nichts (die Glyphen fehlen ihm).
 */
public final class Brettchen implements Runnable, Listener {

    /** Wie das Brettchen bei einem Spieler aussieht. */
    public enum Art {
        /** Schild aus dem Ressourcenpaket */
        BILD,
        /** schlichter Text (Bedrock, Server ohne Paket) */
        TEXT,
        /** gar nicht (Paket nicht geladen) */
        KEINE
    }

    /** Ticks zwischen zwei Durchläufen (die Eicheln zählen in diesem Takt). */
    public static final int TAKT = 2;
    /** So viele Ticks ist der Doppelpunkt der Uhr zu sehen, dann genauso lange blass. */
    static final int BLINKEN = 20;
    /** So oft (in Ticks) wird die Uhrzeit neu gelesen. */
    static final int UHR = 20;

    private static final DateTimeFormatter TAG_DE = DateTimeFormatter.ofPattern("EEE d. MMM", Locale.GERMANY);
    private static final DateTimeFormatter TAG_EN = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US);
    private static final TextColor CREME = TextColor.color(0xFFF1D6);

    private final BrettComposer composer;
    private final Function<Player, Moment> zeit;
    private final ToLongFunction<Player> eicheln;
    private final Function<Player, Art> art;
    private final Predicate<Player> ausgeblendet;
    private final BooleanSupplier an;
    private final String eichelIcon;
    private final Map<UUID, Stand> staende = new HashMap<>();
    private long tick;

    private static final class Stand {
        final Art art;
        final BossBar brett = BossBar.bossBar(Component.empty(), 0f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
        final BossBar luecke = BossBar.bossBar(Component.empty(), 0f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
        boolean sichtbar;
        long gezeigt = -1;
        Moment moment;
        long momentTick = Long.MIN_VALUE;
        Object zuletzt;

        Stand(Art art) {
            this.art = art;
        }
    }

    /**
     * @param composer     setzt das Schild; null, wenn das Layout kein Brettchen kennt (dann nur Text)
     * @param zeit         Uhrzeit, Tag und Wetter eines Spielers (seine Zeitzone)
     * @param eicheln      Eicheln im Beutel
     * @param art          Schild, Text oder nichts (Paket, Bedrock)
     * @param ausgeblendet von der Gründer:in ausgeschaltet oder gerade auf einer Kamerafahrt
     * @param an           anzeige.brettchen in der config.yml
     * @param eichelIcon   das Eichel-Zeichen der Schrift
     */
    public Brettchen(BrettComposer composer, Function<Player, Moment> zeit, ToLongFunction<Player> eicheln,
                     Function<Player, Art> art, Predicate<Player> ausgeblendet, BooleanSupplier an, String eichelIcon) {
        this.composer = composer;
        this.zeit = zeit;
        this.eicheln = eicheln;
        this.art = art;
        this.ausgeblendet = ausgeblendet;
        this.an = an;
        this.eichelIcon = eichelIcon == null ? "" : eichelIcon;
    }

    @Override
    public void run() {
        tick += TAKT;
        boolean ein = an.getAsBoolean();
        for (Player p : Bukkit.getOnlinePlayers()) {
            aktualisieren(p, ein);
        }
    }

    /** Sofort neu zeichnen (etwa nach /pfote hud an). */
    public void aktualisieren(Player p) {
        aktualisieren(p, an.getAsBoolean());
    }

    private void aktualisieren(Player p, boolean ein) {
        Stand s = staende.get(p.getUniqueId());
        Art a = ein && !ausgeblendet.test(p) ? art.apply(p) : Art.KEINE;
        if (a == Art.BILD && composer == null) a = Art.TEXT;
        if (s != null && s.art != a) {
            verbergen(p, s);
            staende.remove(p.getUniqueId());
            s = null;
        }
        if (a == Art.KEINE) return;
        if (s == null) {
            s = new Stand(a);
            staende.put(p.getUniqueId(), s);
        }
        long ziel = eicheln.applyAsLong(p);
        s.gezeigt = s.gezeigt < 0 ? ziel : naeher(s.gezeigt, ziel);
        if (s.moment == null || tick - s.momentTick >= UHR) {
            s.moment = zeit.apply(p);
            s.momentTick = tick;
        }
        if (a == Art.BILD) {
            BrettComposer.Inhalt i = inhalt(s.moment, s.gezeigt, eichelIcon, (int) ((tick / BLINKEN) % 2));
            if (!i.equals(s.zuletzt)) {
                s.brett.name(FrameComposer.toComponent(composer.compose(i)));
                s.zuletzt = i;
            }
        } else {
            String text = text(s.moment, s.gezeigt);
            if (!text.equals(s.zuletzt)) {
                s.brett.name(Component.text(text, CREME));
                s.zuletzt = text;
            }
            float anteil = tagesanteil(s.moment);
            if (Math.abs(s.brett.progress() - anteil) > 1e-4f) s.brett.progress(anteil);
        }
        if (!s.sichtbar) zeigen(p, s);
    }

    /**
     * Zeigt das Brettchen als erste Bossbar: Andere Leisten, die schon zu sehen sind, kommen danach
     * wieder dazu, damit sie unter dem Brettchen stehen.
     */
    private void zeigen(Player p, Stand s) {
        List<BossBar> andere = new ArrayList<>();
        for (BossBar b : p.activeBossBars()) {
            if (b != s.brett && b != s.luecke) andere.add(b);
        }
        andere.forEach(p::hideBossBar);
        p.showBossBar(s.brett);
        if (s.art == Art.BILD) p.showBossBar(s.luecke);
        andere.forEach(p::showBossBar);
        s.sichtbar = true;
    }

    private static void verbergen(Player p, Stand s) {
        p.hideBossBar(s.brett);
        p.hideBossBar(s.luecke);
        s.sichtbar = false;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        staende.remove(e.getPlayer().getUniqueId());
    }

    /** Beim Abschalten des Plugins: alle Brettchen weg. */
    public void stop() {
        for (Map.Entry<UUID, Stand> e : staende.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null) verbergen(p, e.getValue());
        }
        staende.clear();
    }

    // ---- reine Hilfen (getestet) ----------------------------------------------------------------

    /** Der angezeigte Eichelstand rückt mit jedem Takt die Hälfte (mindestens 1) zum echten Stand vor. */
    static long naeher(long gezeigt, long ziel) {
        long d = ziel - gezeigt;
        if (d == 0) return ziel;
        long schritt = Math.max(1, Math.abs(d) / 2);
        return gezeigt + Long.signum(d) * Math.min(Math.abs(d), schritt);
    }

    /** Was das Schild zeigt: Wetterbild, Uhrzeit (Deutsch 24 Stunden, Englisch mit AM/PM), Tag, Eicheln. */
    public static BrettComposer.Inhalt inhalt(Moment m, long eicheln, String eichelIcon, int phase) {
        String wetter = switch (m.weather()) {
            case REGEN -> "regen";
            case SCHNEE -> "schnee";
            case KLAR -> m.night() ? "mond" : "sonne";
        };
        int h = m.hour();
        String zeit;
        String ampm;
        String tag;
        if (Sprache.englisch()) {
            int zw = Math.floorMod(h, 12) == 0 ? 12 : Math.floorMod(h, 12);
            zeit = String.format(Locale.ROOT, "%d:%02d", zw, m.minute());
            ampm = h < 12 ? "AM" : "PM";
            tag = TAG_EN.format(m.time());
        } else {
            zeit = String.format(Locale.ROOT, "%02d:%02d", h, m.minute());
            ampm = "";
            tag = TAG_DE.format(m.time());
        }
        String beutel = (eichelIcon.isEmpty() ? "" : eichelIcon + " ") + Formate.zahl(Math.max(0, eicheln));
        return new BrettComposer.Inhalt(wetter, zeit, ampm, tag, beutel, phase, m.phase().id());
    }

    /** Die schlichte Fassung: "14:30 Uhr · Mi. 17. Dez. · 1.234 Eicheln". */
    public static String text(Moment m, long eicheln) {
        String tag = (Sprache.englisch() ? TAG_EN : TAG_DE).format(m.time());
        return Formate.uhr(m.hour(), m.minute()) + "  ·  " + tag + "  ·  " + Eicheln.text(Math.max(0, eicheln));
    }

    /** Wie weit der Tag schon ist (0 um Mitternacht, fast 1 kurz davor). */
    static float tagesanteil(Moment m) {
        return Math.min(1f, (m.hour() * 60 + m.minute()) / 1440f);
    }
}
