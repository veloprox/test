package dev.pfotenhain.natur;

import dev.pfotenhain.stadt.Baumfaeller.Pos;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Wie ein gefällter Baum umkippt. Jeder Block des Baums wird eine Anzeige (Block- oder Item-Display),
 * und alle stehen am selben Ort: am Drehpunkt, der Vorderkante des Stumpfs. Wo ein Block im Baum sitzt,
 * steckt in seiner Transformation, wie weit der Baum schon gekippt ist, in der Neigung (pitch) der
 * Anzeige. So dreht der Client alle Blöcke gemeinsam um die Kante und gleitet zwischen zwei Schritten
 * weich hinüber (Teleport-Dauer), ohne dass der Baum auseinanderfällt.
 *
 * <p>Der Client dreht eine Anzeige mit Blickrichtung yaw und Neigung pitch um
 * {@code rotationYXZ(-yaw, pitch, 0)}. Die Transformation dreht vorher um {@code +yaw} zurück; bei
 * Neigung 0 steht damit alles genau an seinem Platz, und die Neigung kippt die Spitze in Blickrichtung,
 * also vom Spieler weg. Alles hier ist reine Rechnung und ohne Server prüfbar.
 */
public final class Baumsturz {

    /** Kleinster Winkel, den der Client unterscheidet: Drehungen kommen als ein Byte für 360 Grad an. */
    public static final float WINKELSCHRITT = 360f / 256f;
    /** Ticks zwischen zwei Schritten des Falls; so lange gleitet der Client von einem zum nächsten. */
    public static final int SCHRITT = 3;
    /** So viele Schritte dauert es, bis der Baum liegt. */
    public static final int SCHRITTE = 12;
    /** Wie stark der Fall beschleunigt: Erst knarrt der Baum und neigt sich kaum, dann kracht er hin. */
    static final double KURVE = 2.2;
    /** So weit weicht die Fallrichtung höchstens vom Blick ab; zum Spieler hin fällt nie ein Baum. */
    static final float AUSWEICHEN = 90f;
    static final float AUSWEICHSCHRITT = 22.5f;

    private static final int[][] SECHS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private Baumsturz() {
    }

    /** Die Blickrichtung, gerundet auf einen Winkel, den der Client genau so bekommt (0 bis unter 360). */
    public static float yaw(float yaw) {
        double w = ((yaw % 360.0) + 360.0) % 360.0;
        int k = (int) Math.round(w / WINKELSCHRITT) % 256;
        return k * WINKELSCHRITT;
    }

    /** Fallrichtung waagrecht {x, z}, Länge 1: dorthin schaut ein Spieler mit diesem yaw. */
    public static double[] vorn(float yaw) {
        double r = Math.toRadians(yaw);
        return new double[]{-Math.sin(r), Math.cos(r)};
    }

    /** Die Drehachse waagrecht {x, z}, quer zur Fallrichtung. */
    public static double[] quer(float yaw) {
        double r = Math.toRadians(yaw);
        return new double[]{Math.cos(r), Math.sin(r)};
    }

    /** Die Neigung nach Schritt {@code schritt} (0 bis {@link #SCHRITTE}) eines Falls bis {@code ende} Grad. */
    public static float neigung(int schritt, float ende) {
        double t = Math.max(0, Math.min(1, schritt / (double) SCHRITTE));
        return (float) (ende * Math.pow(t, KURVE));
    }

    /**
     * Die Transformation einer Anzeige am Drehpunkt mit Blickrichtung {@code yaw}: Bei Neigung 0 steht
     * ihr Block genau dort, wo seine untere Ecke {@code (dx, dy, dz)} vom Drehpunkt aus liegt.
     * Item-Anzeigen zeichnen ihr Modell um die Mitte statt ab der Ecke ({@code mitte}).
     */
    public static Transformation lage(float yaw, double dx, double dy, double dz, boolean mitte) {
        Quaternionf zurueck = new Quaternionf().rotationY((float) Math.toRadians(yaw));
        double o = mitte ? 0.5 : 0;
        Vector3f t = new Vector3f((float) (dx + o), (float) (dy + o), (float) (dz + o)).rotate(zurueck);
        return new Transformation(t, zurueck, new Vector3f(1, 1, 1), new Quaternionf());
    }

    /**
     * Ein Punkt des Baums, um {@code winkel} Grad gekippt, relativ zum Drehpunkt als {vorn, quer, oben}:
     * vorn in Fallrichtung, quer entlang der Drehachse, oben senkrecht.
     */
    public static double[] gekippt(double vorn, double quer, double oben, double winkel) {
        double r = Math.toRadians(winkel);
        double s = Math.sin(r);
        double c = Math.cos(r);
        return new double[]{vorn * c + oben * s, quer, oben * c - vorn * s};
    }

    /** Wie hoch der Boden (seine Oberkante) relativ zum Drehpunkt ist, so weit vor ihm in Fallrichtung. */
    @FunctionalInterface
    public interface Boden {
        double hoehe(double vorn);
    }

    /**
     * Wie weit der Stamm kippt, höchstens 90 Grad: Seine Vorderkante, die am Drehpunkt beginnt und
     * {@code laenge} lang ist, darf nirgends unter den Boden geraten. Steht etwas im Weg, lehnt er sich an.
     */
    public static float landewinkel(double laenge, Boden boden) {
        for (int k = Math.round(90f / WINKELSCHRITT); k > 0; k--) {
            float w = k * WINKELSCHRITT;
            if (frei(laenge, boden, w)) return w;
        }
        return 0;
    }

    static boolean frei(double laenge, Boden boden, float winkel) {
        double r = Math.toRadians(winkel);
        double s = Math.sin(r);
        double c = Math.cos(r);
        int n = (int) Math.ceil(laenge * 4);
        for (int i = 1; i <= n; i++) {
            double h = Math.min(laenge, i / 4.0);
            if (h * c + 1e-6 < boden.hoehe(h * s)) return false;
        }
        return true;
    }

    /** Wie weit der flach liegende Stamm danach vom Stumpf auf den Boden rutscht (höchstens einen Block). */
    public static double absenken(double laenge, Boden boden) {
        double hoechster = Double.NEGATIVE_INFINITY;
        int n = (int) Math.ceil(laenge * 4);
        for (int i = 1; i <= n; i++) hoechster = Math.max(hoechster, boden.hoehe(Math.min(laenge, i / 4.0)));
        return Math.max(0, Math.min(1, -hoechster));
    }

    /** Die Richtungen, in die der Baum fallen darf: erst der Blick, dann abwechselnd daneben. */
    public static List<Float> richtungen(float blick) {
        List<Float> r = new ArrayList<>();
        r.add(yaw(blick));
        for (float a = AUSWEICHSCHRITT; a <= AUSWEICHEN + 1e-3f; a += AUSWEICHSCHRITT) {
            r.add(yaw(blick + a));
            r.add(yaw(blick - a));
        }
        return r;
    }

    /** Ein möglicher Fall: Richtung, wie weit er kippt, wie tief er danach rutscht, wie viel im Weg steht. */
    public record Fall(float yaw, float winkel, double absenken, int imWeg) {
        public boolean flach() {
            return winkel >= 90f - 1e-3f;
        }
    }

    /** Ganz umfallen geht vor, dann wenig im Weg; sonst bleibt es bei der früheren Richtung (näher am Blick). */
    public static Fall waehlen(List<Fall> moeglich) {
        Fall best = null;
        for (Fall f : moeglich) {
            if (best == null || f.winkel() > best.winkel() + 1e-3f
                    || (Math.abs(f.winkel() - best.winkel()) <= 1e-3f && f.imWeg() < best.imWeg())) best = f;
        }
        return best;
    }

    /**
     * Welche Blöcke eine eigene Anzeige brauchen. Ein Block, der auf allen sechs Seiten von anderen
     * fallenden Blöcken umgeben ist, ist nie zu sehen, solange keiner davon beim Aufprall verschwindet
     * ({@code weg}); verschwindet er selbst dabei, bleibt er ohnehin verdeckt.
     */
    public static Set<Pos> sichtbar(Set<Pos> alle, Set<Pos> weg) {
        Set<Pos> sicht = new LinkedHashSet<>();
        for (Pos p : alle) {
            boolean innen = true;
            boolean nebenWeg = false;
            for (int[] d : SECHS) {
                Pos n = new Pos(p.x() + d[0], p.y() + d[1], p.z() + d[2]);
                if (!alle.contains(n)) {
                    innen = false;
                    break;
                }
                if (weg.contains(n)) nebenWeg = true;
            }
            if (!innen || (nebenWeg && !weg.contains(p))) sicht.add(p);
        }
        return sicht;
    }
}
