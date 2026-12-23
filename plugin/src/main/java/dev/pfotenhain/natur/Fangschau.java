package dev.pfotenhain.natur;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.sprache.T;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;

/**
 * Der gefangene Fisch springt in hohem Bogen aus dem Wasser, schraubt sich dabei einmal um sich selbst und
 * zeigt sich dann quer vor der Gründer:in, damit man seine ganze Länge sieht. Darunter zählt ein Maßband
 * die Zentimeter hoch (mit „Neuer Rekord!“, wenn er der größte bisher ist). Dann wandert er in die Tasche.
 * Bedrock sieht statt der Anzeige den Namen und die Länge als Titel.
 */
final class Fangschau {

    static final int SPRUNG = 14, ZAEHLEN = 16, HALTEN = 24, WEG = 6;
    private static final TextColor CREME = TextColor.color(0xFFF4DC), GOLD = TextColor.color(0xF2C14E);

    private final Plugin plugin;
    private final Player spieler;
    private final TierAnzeige fisch;
    private final Kreatur art;
    private final int cm;
    private final boolean rekord;
    private final NamespacedKey markierung;
    private final Vector start;
    private final float skala;
    private final int vorne;
    private final String ansicht;
    private final double laenge, halbeHoehe;
    private TextDisplay massband;
    private BukkitTask task;
    private int tick;
    private boolean vorbei;

    /**
     * @param fisch       die Anzeige des Fischs (wird am Ende entfernt)
     * @param laenge      Länge des Fischs in Blöcken
     * @param markierung  kennzeichnet das Maßband als Bild des Plugins
     * @param bedrock     sieht keine Anzeigen: bekommt Name und Länge als Titel
     */
    Fangschau(Plugin plugin, Player spieler, TierAnzeige fisch, Kreatur art, int cm, boolean rekord, double laenge,
              NamespacedKey markierung, boolean bedrock) {
        this.plugin = plugin;
        this.spieler = spieler;
        this.fisch = fisch;
        this.art = art;
        this.cm = cm;
        this.rekord = rekord;
        this.markierung = markierung;
        this.start = fisch.ort().toVector();
        this.skala = fisch.skala();
        Kreaturmodell m = fisch.modell();
        this.vorne = m != null ? m.vorne() : 0;
        this.ansicht = m != null ? m.ansicht() : "seite";
        this.laenge = laenge;
        this.halbeHoehe = m == null ? laenge / 2
                : "oben".equals(ansicht) ? laenge / 2 : Math.max(0.05, m.hoehe() * skala / 16);
        if (bedrock) {
            Component unten = Component.text(T.t("{0} cm", cm), CREME);
            if (rekord) unten = unten.append(Component.text(" · " + T.t("Neuer Rekord!"), GOLD));
            Titel.zeigen(spieler, Title.title(Component.text(art.name(), CREME), unten,
                    Title.Times.times(Duration.ofMillis(250), Duration.ofMillis(2200), Duration.ofMillis(500))));
        }
    }

    void starten() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::weiter, 1L, 1L);
    }

    boolean vorbei() {
        return vorbei;
    }

    /** Wo er sich zeigt: ein Stück vor den Augen, etwas tiefer, so weit weg, dass er nicht im Gesicht hängt. */
    private Vector vorDenAugen(Location auge, Vector blick) {
        return auge.toVector().add(blick.clone().multiply(1.0 + laenge * 0.5)).add(new Vector(0, -0.25, 0));
    }

    private static Vector waagerecht(Location auge) {
        Vector b = auge.getDirection().setY(0);
        return b.lengthSquared() < 1e-6 ? new Vector(0, 0, 1) : b.normalize();
    }

    /** Quer vor dem Betrachter: Die gezeichnete Seite (bei Plattfischen der Rücken) zeigt zu ihm. */
    private Quaternionf quer(Vector blick, float wackeln) {
        return switch (ansicht) {
            case "oben" -> Kreaturlage.frei(Insektenbahn.gierZu(blick.getX(), blick.getZ()), 90, wackeln, vorne);
            case "vorn" -> Kreaturlage.frei(Insektenbahn.gierZu(-blick.getX(), -blick.getZ()), 0, wackeln, vorne);
            default -> Kreaturlage.frei(Insektenbahn.gierZu(blick.getZ(), -blick.getX()), wackeln, 0, vorne);
        };
    }

    private void weiter() {
        tick++;
        if (!spieler.isOnline() || !fisch.gueltig() || spieler.getWorld() != fisch.welt()) {
            ende();
            return;
        }
        Location auge = spieler.getEyeLocation();
        Vector blick = waagerecht(auge);
        Vector ziel = vorDenAugen(auge, blick);
        if (tick == 1) {
            spieler.getWorld().spawnParticle(Particle.SPLASH, start.getX(), start.getY() + 0.4, start.getZ(), 24, 0.3, 0.1, 0.3, 0.2);
            spieler.getWorld().playSound(start.toLocation(spieler.getWorld()), Sound.ENTITY_GENERIC_SPLASH,
                    SoundCategory.NEUTRAL, 0.5f, 1.3f);
        }
        if (tick <= SPRUNG) {
            if (tick % 2 == 1) {
                // Bogen aus dem Wasser: Nase erst hoch, dann runter, dabei einmal um sich selbst geschraubt
                double t = Math.min(1, (tick + 1) / (double) SPRUNG);
                Vector p = start.clone().add(ziel.clone().subtract(start).multiply(t)).add(new Vector(0, 1.4 * 4 * t * (1 - t), 0));
                Vector d = ziel.clone().subtract(start);
                float gier = Insektenbahn.gierZu(d.getX(), d.getZ());
                Quaternionf lage = Kreaturlage.frei(gier, (float) (55 * (1 - 2 * t)), (float) (360 * t), vorne);
                fisch.bewegen(p.getX(), p.getY(), p.getZ(), lage, "zappelt", 2);
                if (tick > 2 && tick < SPRUNG - 2) {
                    spieler.getWorld().spawnParticle(Particle.FALLING_WATER, p.getX(), p.getY(), p.getZ(), 2, 0.1, 0.05, 0.1, 0);
                }
            }
            return;
        }
        int zeigen = tick - SPRUNG;
        if (zeigen <= ZAEHLEN + HALTEN) {
            if (zeigen == 1) massband = massband(ziel);
            if (zeigen % 2 == 1) {
                float wackeln = (float) (Math.sin(tick * 0.9) * 7);
                fisch.bewegen(ziel.getX(), ziel.getY(), ziel.getZ(), quer(blick, wackeln), "zappelt", zeigen == 1 ? 4 : 2);
                if (massband != null && massband.isValid()) {
                    massband.teleport(new Location(spieler.getWorld(), ziel.getX(), ziel.getY() - halbeHoehe - 0.32, ziel.getZ()));
                }
            }
            if (zeigen <= ZAEHLEN && zeigen % 2 == 0 && massband != null) {
                double s = zeigen / (double) ZAEHLEN;
                int bisher = (int) Math.round(cm * (1 - (1 - s) * (1 - s)));
                massband.text(text(bisher, false));
                spieler.playSound(spieler.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.PLAYERS, 0.25f,
                        (float) (0.8 + 0.8 * s));
            }
            if (zeigen == ZAEHLEN && massband != null) {
                massband.text(text(cm, rekord));
                spieler.playSound(spieler.getLocation(), rekord ? Sound.ENTITY_PLAYER_LEVELUP : Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        SoundCategory.PLAYERS, rekord ? 0.35f : 0.4f, rekord ? 1.5f : 1.2f);
            }
            return;
        }
        if (zeigen == ZAEHLEN + HALTEN + 1) {
            // in die Tasche
            if (massband != null) massband.remove();
            Location brust = spieler.getLocation().add(0, 1.0, 0);
            fisch.naechsteGroesse(skala * 0.05f);
            fisch.bewegen(brust.getX(), brust.getY(), brust.getZ(), null, null, WEG);
            return;
        }
        if (zeigen > ZAEHLEN + HALTEN + WEG) ende();
    }

    private Component text(int bisher, boolean mitRekord) {
        Component c = Component.text("↔ " + T.t("{0} cm", bisher), CREME);
        if (mitRekord) c = c.appendNewline().append(Component.text(T.t("Neuer Rekord!"), GOLD));
        return c;
    }

    private TextDisplay massband(Vector ziel) {
        Location l = new Location(spieler.getWorld(), ziel.getX(), ziel.getY() - halbeHoehe - 0.32, ziel.getZ());
        return spieler.getWorld().spawn(l, TextDisplay.class, e -> {
            e.setPersistent(false);
            e.setTeleportDuration(2);   // gleitet mit, wenn man sich bewegt
            e.text(text(0, false));
            e.setBillboard(Display.Billboard.CENTER);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.55f), new Quaternionf()));
            e.setBackgroundColor(Color.fromARGB(120, 60, 40, 24));
            e.setShadowed(true);
            e.setViewRange(0.3f);
            e.setBrightness(new Display.Brightness(15, 15));
            e.getPersistentDataContainer().set(markierung, PersistentDataType.STRING, art.id());
        });
    }

    /** Sofort aufräumen (Ende, Abmelden, Plugin aus). */
    void ende() {
        if (vorbei) return;
        vorbei = true;
        if (task != null) task.cancel();
        if (massband != null) massband.remove();
        fisch.entfernen();
    }
}
