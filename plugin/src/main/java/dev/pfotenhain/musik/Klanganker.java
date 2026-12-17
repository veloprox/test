package dev.pfotenhain.musik;

import dev.pfotenhain.klang.Klang;
import dev.pfotenhain.klang.SoundCatalog;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Meer und Fluss aus der Richtung des Wassers (nur Java): Je Person und Wasserart zwei unsichtbare
 * Anker, die nur diese Person kennt. An ihnen hängen die beiden Kanäle des Wasserklangs als
 * Mono-Klänge, die Minecraft ortet und mit dem Abstand leiser macht. Die Anker gleiten zu ihrem Ziel
 * am Ufer; einblenden heißt, vom Rand der Hörweite heranzugleiten, ausblenden, dorthin zurück.
 */
final class Klanganker {

    /** So weit hört man das Wasser (muss zu "attenuation" im Klang-Manifest passen). */
    static final Map<String, Double> REICHWEITE = Map.of("meer", 40.0, "fluss", 24.0);
    /** Versatz der beiden Anker nach links und rechts. */
    static final Map<String, Double> BREITE = Map.of("meer", 5.0, "fluss", 2.0);
    /** Nie näher als so viele Blöcke, sonst springt der Klang beim Drehen von Ohr zu Ohr. */
    static final double MINDESTENS = 2.5;
    /** Blöcke je Durchlauf (alle 2 Ticks): 12 Blöcke in der Sekunde, schneller als ein Boot. */
    static final double SCHRITT = 1.2;
    /** Erst spielen, wenn der Client die neuen Anker kennt. */
    static final long ANKOMMEN_MS = 200;
    /** Weiter weg (Teleport): neu ansetzen. */
    static final double ZU_WEIT = 12;
    static final String MARKE = "pfotenhain_klanganker";

    private static final class Paar {
        final String art;
        final ItemDisplay[] anker = new ItemDisplay[2];
        final double[][] ziel = new double[2][];
        boolean weg;
        long startAb;
        /** Nächster Start der Schleife (ms), -1 = noch nicht gestartet. */
        long naechste = -1;

        Paar(String art) {
            this.art = art;
        }
    }

    private final Plugin plugin;
    private final SoundCatalog sounds;
    private final Map<UUID, Map<String, Paar>> paare = new HashMap<>();

    Klanganker(Plugin plugin, SoundCatalog sounds) {
        this.plugin = plugin;
        this.sounds = sounds;
    }

    static double[] ohr(Player p) {
        Location l = p.getEyeLocation();
        return new double[]{l.getX(), l.getY(), l.getZ()};
    }

    /**
     * Ein Durchlauf für eine Person.
     *
     * @param soll Wasserart → die beiden Ankerziele (leer: kein Wasser, laufende Anker gleiten weg)
     * @param laut Lautstärke je Wasserart
     */
    void weiter(Player p, long jetzt, Map<String, double[][]> soll, java.util.function.ToDoubleFunction<String> laut) {
        Map<String, Paar> meine = paare.get(p.getUniqueId());
        if (meine == null) {
            if (soll.isEmpty()) return;
            meine = new HashMap<>();
            paare.put(p.getUniqueId(), meine);
        }
        double[] ohr = ohr(p);
        for (Map.Entry<String, double[][]> e : soll.entrySet()) {
            Paar pa = meine.get(e.getKey());
            if (pa == null) {
                pa = neu(p, e.getKey(), ohr, e.getValue(), jetzt);
                if (pa == null) continue;
                meine.put(e.getKey(), pa);
            }
            pa.weg = false;
            pa.ziel[0] = e.getValue()[0];
            pa.ziel[1] = e.getValue()[1];
        }
        for (Iterator<Paar> it = meine.values().iterator(); it.hasNext(); ) {
            Paar pa = it.next();
            double reichweite = REICHWEITE.getOrDefault(pa.art, 24.0);
            if (!soll.containsKey(pa.art)) pa.weg = true;
            if (!gueltig(pa, p) || weiterAls(pa, ohr, reichweite + ZU_WEIT)) {
                entfernen(p, pa); // beim nächsten Mal (falls noch gewünscht) neu vom Rand
                it.remove();
                continue;
            }
            boolean draussen = true;
            for (int i = 0; i < 2; i++) {
                double[] jetztPos = pos(pa.anker[i]);
                double[] ziel = pa.weg ? Wasserlage.rand(ohr, jetztPos, reichweite + 2) : pa.ziel[i];
                double[] neuPos = Wasserlage.gleite(jetztPos, ziel, SCHRITT);
                if (!p.getWorld().isChunkLoaded((int) Math.floor(neuPos[0]) >> 4, (int) Math.floor(neuPos[2]) >> 4)) {
                    neuPos = jetztPos; // nicht in ungeladenes Land gleiten (dort wäre der Anker weg)
                    if (pa.weg) continue; // am Rand der Sichtweite: still genug, gleich weg
                }
                if (Wasserlage.abstand(neuPos, jetztPos) > 0.02) {
                    pa.anker[i].teleport(new Location(pa.anker[i].getWorld(), neuPos[0], neuPos[1], neuPos[2]));
                }
                if (Wasserlage.abstand(neuPos, ohr) < reichweite + 1) draussen = false;
            }
            if (pa.weg && draussen) {
                entfernen(p, pa);
                it.remove();
                continue;
            }
            if (jetzt >= pa.startAb && (pa.naechste < 0 || jetzt >= pa.naechste)) {
                long dauer = 0;
                for (int i = 0; i < 2; i++) {
                    Optional<Klang> k = sounds.find(klang(pa.art, i));
                    if (k.isEmpty()) continue;
                    p.playSound(k.get().sound(Sound.Source.AMBIENT, (float) laut.applyAsDouble(pa.art), 1f), pa.anker[i]);
                    dauer = Math.max(dauer, k.get().durationMs());
                }
                pa.naechste = jetzt + Math.max(1000, dauer) - Ambienteablauf.UEBERLAPPUNG_MS;
            }
        }
        if (meine.isEmpty()) paare.remove(p.getUniqueId());
    }

    /** Die Klang-ID für einen Kanal ("ambiente.meer_l", "ambiente.meer_r"). */
    static String klang(String art, int kanal) {
        return "ambiente." + art + (kanal == 0 ? "_l" : "_r");
    }

    /** Hat die Person gerade Anker (auch solche, die noch wegleiten)? */
    boolean hat(Player p) {
        Map<String, Paar> m = paare.get(p.getUniqueId());
        return m != null && !m.isEmpty();
    }

    private Paar neu(Player p, String art, double[] ohr, double[][] ziele, long jetzt) {
        double reichweite = REICHWEITE.getOrDefault(art, 24.0);
        Paar pa = new Paar(art);
        World w = p.getWorld();
        for (int i = 0; i < 2; i++) {
            double[] start = Wasserlage.rand(ohr, ziele[i], reichweite + 1);
            if (!w.isChunkLoaded((int) Math.floor(start[0]) >> 4, (int) Math.floor(start[2]) >> 4)) start = ziele[i];
            Location l = new Location(w, start[0], start[1], start[2]);
            pa.anker[i] = w.spawn(l, ItemDisplay.class, d -> {
                d.setVisibleByDefault(false); // nur die eine Person kennt ihn
                d.setPersistent(false);
                d.setSilent(false); // an stummen Objekten spielt der Client keine Klänge
                d.setInvulnerable(true);
                d.setTeleportDuration(2);
                d.addScoreboardTag(MARKE);
            });
            p.showEntity(plugin, pa.anker[i]);
        }
        pa.startAb = jetzt + ANKOMMEN_MS;
        return pa;
    }

    private static boolean gueltig(Paar pa, Player p) {
        for (ItemDisplay d : pa.anker) {
            if (d == null || !d.isValid() || !d.getWorld().equals(p.getWorld())) return false;
        }
        return true;
    }

    private static boolean weiterAls(Paar pa, double[] ohr, double grenze) {
        for (ItemDisplay d : pa.anker) {
            if (Wasserlage.abstand(pos(d), ohr) > grenze) return true;
        }
        return false;
    }

    private static double[] pos(ItemDisplay d) {
        Location l = d.getLocation();
        return new double[]{l.getX(), l.getY(), l.getZ()};
    }

    private void entfernen(Player p, Paar pa) {
        for (int i = 0; i < 2; i++) {
            sounds.find(klang(pa.art, i)).ifPresent(k -> p.stopSound(SoundStop.named(k.key())));
            if (pa.anker[i] != null) pa.anker[i].remove();
        }
    }

    /** Alle Anker einer Person sofort weg (Weltwechsel, Ambiente aus, Abmelden). */
    void entfernen(Player p) {
        Map<String, Paar> m = paare.remove(p.getUniqueId());
        if (m != null) m.values().forEach(pa -> entfernen(p, pa));
    }

    /** Beim Abmelden: die Person ist schon weg, nur die Anker entfernen. */
    void vergessen(UUID id) {
        Map<String, Paar> m = paare.remove(id);
        if (m == null) return;
        for (Paar pa : m.values()) {
            for (ItemDisplay d : pa.anker) {
                if (d != null) d.remove();
            }
        }
    }

    void alleEntfernen() {
        for (UUID id : java.util.List.copyOf(paare.keySet())) vergessen(id);
    }
}
