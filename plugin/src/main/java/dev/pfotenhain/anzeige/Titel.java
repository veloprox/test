package dev.pfotenhain.anzeige;

import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Alle großen Titel gehen hier durch, damit sie sich nicht gegenseitig überblenden. Ankünfte, Fänge und
 * Rundflüge kommen {@link #zeigen sofort}, Neuigkeiten {@link #danach danach}: wenn kein Titel mehr steht
 * und gerade weder ein Gespräch noch eine Fahrt läuft. Nur im Hauptthread.
 */
public final class Titel {

    /** Alle so viele Ticks schaut {@link #takt} nach wartenden Titeln. */
    public static final long TAKT = 5L;

    private record Wartend(Title titel, Runnable dazu) {
    }

    private static final Map<UUID, Titelfolge<Wartend>> FOLGEN = new HashMap<>();
    private static Predicate<Player> beschaeftigt = p -> false;

    private Titel() {
    }

    /** Beim Start und nach dem Neuladen. @param beschaeftigt läuft gerade ein Gespräch oder eine Fahrt? */
    public static void einrichten(Predicate<Player> beschaeftigt) {
        Titel.beschaeftigt = beschaeftigt;
    }

    /** Zeigt den Titel sofort, auch wenn noch einer steht. */
    public static void zeigen(Player p, Title t) {
        folge(p).gezeigt(System.currentTimeMillis(), dauer(t));
        p.showTitle(t);
    }

    /**
     * Zeigt den Titel, sobald Platz ist.
     *
     * @param dazu was mit dem Titel zusammen passiert (Klang, Nachricht im Chat)
     */
    public static void danach(Player p, Title t, Runnable dazu) {
        folge(p).anstellen(new Wartend(t, dazu));
        weiter(p);
    }

    /** Nimmt den Titel weg, der gerade steht (übersprungener Rundflug). */
    public static void weg(Player p) {
        folge(p).weg(System.currentTimeMillis());
        p.clearTitle();
    }

    /** Wer geht, bekommt keine wartenden Titel mehr. */
    public static void vergessen(Player p) {
        FOLGEN.remove(p.getUniqueId());
    }

    /** Zeigt wartende Titel, für die jetzt Platz ist. */
    public static void takt() {
        if (FOLGEN.isEmpty()) return;
        long jetzt = System.currentTimeMillis();
        for (UUID id : List.copyOf(FOLGEN.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || FOLGEN.get(id).fertig(jetzt)) FOLGEN.remove(id);
            else weiter(p);
        }
    }

    private static void weiter(Player p) {
        if (beschaeftigt.test(p)) return;
        folge(p).naechster(System.currentTimeMillis()).ifPresent(w -> {
            zeigen(p, w.titel());
            w.dazu().run();
        });
    }

    private static Titelfolge<Wartend> folge(Player p) {
        return FOLGEN.computeIfAbsent(p.getUniqueId(), id -> new Titelfolge<>());
    }

    /** Einblenden, Stehen und Ausblenden zusammen, in Millisekunden. */
    private static long dauer(Title t) {
        Title.Times z = t.times() == null ? Title.DEFAULT_TIMES : t.times();
        return z.fadeIn().toMillis() + z.stay().toMillis() + z.fadeOut().toMillis();
    }
}
