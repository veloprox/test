package dev.pfotenhain.natur;

import java.util.random.RandomGenerator;

/**
 * Wie sich ein Insekt bewegt, als reine Rechnung ohne Server: Jeder Aufruf von {@link #weiter} liefert den
 * nächsten Wegpunkt mit Lage und Bewegungsbild. Das Plugin schiebt die Anzeige dorthin, der Client zeichnet
 * die Strecke weich (Teleport- und Transformations-Interpolation über {@link Schritt#ticks()}).
 *
 * <ul>
 *   <li>flattern: Falter gaukeln um ihre Blüte und setzen sich ab und zu, Nachtfalter umkreisen das Licht.</li>
 *   <li>schwirren: Hummeln brummen kurz um die Blüte und landen, Wintermücken tanzen auf und ab.</li>
 *   <li>schweben: Libellen stehen in der Luft und schießen dann ein Stück weiter.</li>
 *   <li>glimmen: Glühwürmchen treiben langsam durch die Nacht.</li>
 *   <li>krabbeln, schleichen: am Boden oder auf der Blüte umherlaufen, mit Pausen.</li>
 *   <li>klettern: am Stamm hinauf und hinunter, Bauch zur Rinde.</li>
 *   <li>huepfen: sitzen, dann im Bogen ein Stück weiter springen.</li>
 *   <li>flitzen: Wasserläufer schießen über die Wasseroberfläche.</li>
 *   <li>lauern: Fangschrecken sitzen still, wiegen sich und drehen sich langsam um.</li>
 * </ul>
 */
public final class Insektenbahn {

    /** Was die Welt an einer Stelle zulässt. */
    public interface Gelaende {
        /** Darf ein Flieger hier sein (Luft oder Pflanzen, kein Wasser, nichts Festes)? */
        boolean frei(double x, double y, double z);

        /** Oberkante des Bodens (oder der Wasseroberfläche) unter (x, z) nahe der Höhe y, NaN ohne Halt. */
        double boden(double x, double y, double z);

        /** Ist hier Rinde (ein Stamm)? */
        boolean rinde(double x, double y, double z);
    }

    /** Wo das Insekt lebt. */
    public enum Halt { LUFT, BODEN, BLUETE, STAMM, WASSER }

    public enum Modus { FLIEGT, LANDET, SITZT, LAEUFT, SPRINGT, FLIEHT }

    /**
     * Der nächste Wegpunkt.
     *
     * @param gier  Blickrichtung wie bei Minecraft (0 Süden, 90 Westen); am Stamm ohne Bedeutung
     * @param nick  Kopf hoch (positiv) oder runter
     * @param roll  zur Seite geneigt (positiv: Kurve nach rechts)
     * @param kopf  am Stamm: Richtung auf der Rinde (0 Kopf nach oben)
     * @param ticks so lange dauert der Weg dorthin, danach kommt der nächste Aufruf
     */
    public record Schritt(double x, double y, double z, float gier, float nick, float roll, float kopf,
                          String fassung, int ticks) {
    }

    /** So weit entfernt sich ein Insekt höchstens von seinem Platz (Blöcke, waagerecht). */
    public static final double LEINE = 3.5;

    private final String bewegung;
    private final Halt halt;
    private final double ax, ay, az;
    private final double nx, nz;
    private final double tx, tz;
    private final boolean licht;
    private final double tempo;
    private double x, y, z;
    private double zx, zy, zz;
    private float gier, nick, roll, kopf;
    private double u, v;
    private Modus modus;
    private int rest;
    private int takt;
    private double fx, fz;
    private double sx0, sy0, sz0, sx1, sy1, sz1, sprungHoehe;
    private int sprungTick, sprungDauer;

    /**
     * @param bewegung wie in kreatur-modelle.json
     * @param halt     wo es lebt; am Stamm ist (nx, nz) die Außenseite der Rinde
     * @param ax       Platz: Blüte (Oberkante), Licht, Rinde, Boden, Wasseroberfläche oder ein Punkt in der Luft
     * @param licht    Nachtfalter an einer Lampe: kreisen statt landen
     * @param groesse  Größe des Tiers in Blöcken (Laufen richtet sich danach)
     */
    public Insektenbahn(String bewegung, Halt halt, double ax, double ay, double az, double nx, double nz,
                        boolean licht, double groesse, RandomGenerator r) {
        this.bewegung = bewegung;
        this.halt = halt;
        this.ax = ax;
        this.ay = ay;
        this.az = az;
        double n = Math.hypot(nx, nz);
        this.nx = n > 0 ? nx / n : 0;
        this.nz = n > 0 ? nz / n : -1;
        double[] t = Kreaturlage.tangente(this.nx, this.nz);
        this.tx = t[0];
        this.tz = t[1];
        this.licht = licht;
        this.tempo = switch (bewegung) {
            case "schleichen" -> 0.004;
            case "klettern" -> Math.max(0.008, Math.min(0.025, groesse * 0.09));
            default -> Math.max(0.008, Math.min(0.035, groesse * 0.18));
        };
        this.x = ax;
        this.y = ay;
        this.z = az;
        this.gier = (float) r.nextDouble(360);
        if (fliegt()) {
            // kommt ein Stück entfernt angeflogen
            double w = r.nextDouble(Math.PI * 2);
            this.x = ax + Math.cos(w) * r.nextDouble(0.6, 1.4);
            this.z = az + Math.sin(w) * r.nextDouble(0.6, 1.4);
            this.y = ay + (halt == Halt.BLUETE ? r.nextDouble(0.5, 1.1) : r.nextDouble(-0.2, 0.4));
            this.modus = Modus.FLIEGT;
            this.rest = r.nextInt(60, 200);
            neuesZiel(r);
        } else {
            this.modus = Modus.SITZT;
            this.rest = r.nextInt(10, 60);
        }
    }

    public Modus modus() {
        return modus;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }

    public Halt halt() {
        return halt;
    }

    /** Fliegt es (Falter, Hummeln, Mücken, Libellen, Glühwürmchen)? */
    public boolean fliegt() {
        return switch (bewegung) {
            case "flattern", "schwirren", "schweben", "glimmen" -> true;
            default -> false;
        };
    }

    /** Die Stelle, an der es jetzt ist, ohne es zu bewegen (zum Erscheinen). */
    public Schritt jetzt() {
        return schritt(fassungImFlug(), 1);
    }

    /** Jemand rennt vorbei: davonfliegen oder davonhuschen, dann ist es weg ({@link #fertig()}). */
    public void aufscheuchen(double vonX, double vonZ) {
        double dx = x - vonX, dz = z - vonZ;
        double n = Math.hypot(dx, dz);
        fx = n < 1e-3 ? 1 : dx / n;
        fz = n < 1e-3 ? 0 : dz / n;
        modus = Modus.FLIEHT;
        rest = fliegt() ? 20 : 10;
    }

    /** Nach der Flucht ist es fort. */
    public boolean fertig() {
        return modus == Modus.FLIEHT && rest <= 0;
    }

    /** Der nächste Wegpunkt. */
    public Schritt weiter(Gelaende g, RandomGenerator r) {
        takt++;
        if (modus == Modus.FLIEHT) return fliehen(g);
        return switch (bewegung) {
            case "flattern" -> flattern(g, r);
            case "schwirren" -> halt == Halt.BLUETE ? brummen(g, r) : tanzen(g, r);
            case "schweben" -> schweben(g, r);
            case "glimmen" -> gaukeln(g, r, 0.025, 25, 0.03, 6, "glimmt");
            case "klettern" -> klettern(g, r);
            case "huepfen" -> huepfen(g, r);
            case "flitzen" -> flitzen(g, r);
            case "lauern" -> lauern(r);
            default -> laufen(g, r);   // krabbeln, schleichen
        };
    }

    // ---- Flieger -------------------------------------------------------------------------------

    private Schritt flattern(Gelaende g, RandomGenerator r) {
        return switch (modus) {
            case LANDET -> landen(g, 0.09, 4, "flug", "rast", r);
            case SITZT -> sitzen(r, "rast", 0.25);
            default -> {
                rest -= 4;
                if (rest <= 0 && halt == Halt.BLUETE && !licht) {
                    modus = Modus.LANDET;
                    yield landen(g, 0.09, 4, "flug", "rast", r);
                }
                yield gaukeln(g, r, 0.07, 35, 0.07, 4, "flug");
            }
        };
    }

    private Schritt brummen(Gelaende g, RandomGenerator r) {
        return switch (modus) {
            case LANDET -> landen(g, 0.12, 3, "flug", "rast", r);
            case SITZT -> sitzen(r, "rast", 0.2);
            default -> {
                rest -= 3;
                if (rest <= 0) {
                    modus = Modus.LANDET;
                    yield landen(g, 0.12, 3, "flug", "rast", r);
                }
                yield gaukeln(g, r, 0.1, 60, 0.03, 3, "flug");
            }
        };
    }

    /** Wintermücken: auf und ab tanzen, kaum seitwärts. */
    private Schritt tanzen(Gelaende g, RandomGenerator r) {
        double ny = ay + 0.45 * Math.sin(takt * 0.35) + r.nextDouble(-0.05, 0.05);
        double nx2 = x + r.nextDouble(-0.05, 0.05) + (ax - x) * 0.12;
        double nz2 = z + r.nextDouble(-0.05, 0.05) + (az - z) * 0.12;
        if (g.frei(nx2, ny, nz2)) {
            nick = (float) clamp((ny - y) * 60, -20, 20);
            x = nx2;
            y = ny;
            z = nz2;
        }
        gier = norm(gier + (float) r.nextDouble(-25, 25));
        roll = 0;
        return schritt("flug", 4);
    }

    /** Libellen: in der Luft stehen, dann pfeilschnell weiter. */
    private Schritt schweben(Gelaende g, RandomGenerator r) {
        if (rest > 0) {
            rest -= 6;
            double nx2 = x + r.nextDouble(-0.03, 0.03), ny = y + r.nextDouble(-0.03, 0.03), nz2 = z + r.nextDouble(-0.03, 0.03);
            if (g.frei(nx2, ny, nz2)) {
                x = nx2;
                y = ny;
                z = nz2;
            }
            nick = 0;
            roll = 0;
            return schritt("flug", 6);
        }
        for (int versuch = 0; versuch < 4; versuch++) {
            double w = r.nextDouble(Math.PI * 2), d = r.nextDouble(0.6, 3.0);
            double ziel_x = ax + Math.cos(w) * d, ziel_z = az + Math.sin(w) * d, ziel_y = ay + r.nextDouble(-0.2, 0.7);
            double mitte_x = (x + ziel_x) / 2, mitte_y = (y + ziel_y) / 2, mitte_z = (z + ziel_z) / 2;
            if (!g.frei(ziel_x, ziel_y, ziel_z) || !g.frei(mitte_x, mitte_y, mitte_z)) continue;
            gier = gierZu(ziel_x - x, ziel_z - z);
            double weg = Math.sqrt(sq(ziel_x - x) + sq(ziel_y - y) + sq(ziel_z - z));
            nick = (float) clamp(Math.toDegrees(Math.atan2(ziel_y - y, Math.max(0.01, Math.hypot(ziel_x - x, ziel_z - z)))) * 0.5, -25, 25);
            x = ziel_x;
            y = ziel_y;
            z = ziel_z;
            rest = r.nextInt(20, 70);
            return schritt("flug", (int) Math.max(2, Math.min(8, Math.round(weg / 0.4))));
        }
        rest = r.nextInt(10, 30);
        return schritt("flug", 6);
    }

    /**
     * Gaukelflug: in Richtung des Ziels, aber mit begrenzter Wendigkeit (so entstehen Bögen), leicht
     * auf und ab wippend, in Kurven geneigt.
     */
    private Schritt gaukeln(Gelaende g, RandomGenerator r, double v, double wende, double wippen, int ticks,
                            String fassung) {
        double dx = zx - x, dz = zz - z;
        if (Math.hypot(dx, dz) < 0.35 || r.nextDouble() < 0.06) {
            neuesZiel(r);
            dx = zx - x;
            dz = zz - z;
        }
        float alt = gier;
        float dreh = (float) clamp(winkel(gierZu(dx, dz), gier), -wende, wende) + (float) r.nextDouble(-8, 8);
        gier = norm(gier + dreh);
        double weg = v * ticks;
        double nx2 = x - Math.sin(Math.toRadians(gier)) * weg;
        double nz2 = z + Math.cos(Math.toRadians(gier)) * weg;
        double ny = y + clamp((zy - y) * 0.25 + (takt % 2 == 0 ? wippen : -wippen * 0.8), -0.25, 0.25);
        if (!g.frei(nx2, ny, nz2)) {
            gier = norm(gier + 180 + (float) r.nextDouble(-40, 40));
            neuesZiel(r);
            nx2 = x;
            nz2 = z;
            ny = g.frei(x, y + 0.15, z) ? y + 0.15 : y;
        }
        nick = (float) clamp(Math.toDegrees(Math.atan2(ny - y, Math.max(weg, 0.01))) * 0.6, -30, 30);
        roll = (float) clamp(winkel(gier, alt) * 0.6, -22, 22);
        x = nx2;
        y = ny;
        z = nz2;
        return schritt(fassung, ticks);
    }

    private void neuesZiel(RandomGenerator r) {
        double w = r.nextDouble(Math.PI * 2);
        if (licht) {
            double rad = r.nextDouble(0.6, 1.1);
            zx = ax + Math.cos(w) * rad;
            zz = az + Math.sin(w) * rad;
            zy = ay + r.nextDouble(-0.4, 0.6);
            return;
        }
        double weite = switch (bewegung) {
            case "schwirren" -> 1.2;
            case "glimmen" -> 2.5;
            default -> 2.0;
        };
        double d = r.nextDouble(0.3, weite);
        zx = ax + Math.cos(w) * d;
        zz = az + Math.sin(w) * d;
        zy = switch (halt) {
            case BLUETE -> ay + r.nextDouble(0.25, "schwirren".equals(bewegung) ? 0.9 : 1.6);
            default -> ay + r.nextDouble(-0.3, 1.0);
        };
    }

    /** Auf den Platz (die Blüte) zufliegen und dort niedersetzen. */
    private Schritt landen(Gelaende g, double v, int ticks, String flug, String rast, RandomGenerator r) {
        double dx = ax - x, dy = ay - y, dz = az - z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d <= v * ticks + 0.05) {
            x = ax;
            y = ay;
            z = az;
            nick = 0;
            roll = 0;
            modus = Modus.SITZT;
            rest = r.nextInt(60, 200);
            return schritt(rast, ticks);
        }
        if (Math.hypot(dx, dz) > 0.05) gier = gierZu(dx, dz);
        double k = v * ticks / d;
        double nx2 = x + dx * k, ny = y + dy * k, nz2 = z + dz * k;
        if (!g.frei(nx2, ny, nz2) && d > 0.6) {
            // der Weg ist versperrt: weiterfliegen und später noch einmal versuchen
            modus = Modus.FLIEGT;
            rest = r.nextInt(40, 100);
            neuesZiel(r);
            return gaukeln(g, r, v, 40, 0.05, ticks, flug);
        }
        nick = (float) clamp(Math.toDegrees(Math.atan2(ny - y, Math.max(0.01, Math.hypot(nx2 - x, nz2 - z)))) * 0.5, -30, 30);
        roll = 0;
        x = nx2;
        y = ny;
        z = nz2;
        return schritt(flug, ticks);
    }

    /** Auf der Blüte sitzen, sich ab und zu umdrehen, dann wieder auffliegen. */
    private Schritt sitzen(RandomGenerator r, String rast, double drehen) {
        rest -= 20;
        if (rest <= 0) {
            modus = Modus.FLIEGT;
            rest = r.nextInt(80, 220);
            neuesZiel(r);
            y += 0.25;
            nick = 20;
            return schritt("flug", 4);
        }
        if (r.nextDouble() < drehen) gier = norm(gier + (float) r.nextDouble(-50, 50));
        return schritt(rast, 20);
    }

    // ---- am Boden, auf der Blüte, am Stamm ------------------------------------------------------

    /** Krabbeln und Schleichen: vorwärts mit leichten Schlenkern, Pausen, nie weit weg. */
    private Schritt laufen(Gelaende g, RandomGenerator r) {
        boolean schnecke = "schleichen".equals(bewegung);
        int ticks = schnecke ? 10 : 4;
        if (modus != Modus.LAEUFT) {
            rest -= 10;
            if (rest > 0) {
                if (r.nextDouble() < 0.15) gier = norm(gier + (float) r.nextDouble(-35, 35));
                return schritt("ruhe", 10);
            }
            modus = Modus.LAEUFT;
            rest = schnecke ? r.nextInt(100, 300) : r.nextInt(40, 160);
        }
        rest -= ticks;
        if (rest <= 0) {
            modus = Modus.SITZT;
            rest = schnecke ? r.nextInt(100, 300) : r.nextInt(20, 90);
            return schritt("ruhe", ticks);
        }
        double leine = halt == Halt.BLUETE ? 0.14 : 2.0;
        gier = norm(gier + (float) r.nextDouble(schnecke ? -10 : -22, schnecke ? 10 : 22));
        if (Math.hypot(x - ax, z - az) > leine) {
            gier = norm(gierZu(ax - x, az - z) + (float) r.nextDouble(-30, 30));
        }
        double weg = (halt == Halt.BLUETE ? 0.006 : tempo) * ticks;
        double nx2 = x - Math.sin(Math.toRadians(gier)) * weg;
        double nz2 = z + Math.cos(Math.toRadians(gier)) * weg;
        double ny = halt == Halt.BLUETE ? ay : g.boden(nx2, y, nz2);
        if (Double.isNaN(ny) || Math.abs(ny - y) > 0.55) {
            gier = norm(gier + 150 + (float) r.nextDouble(60));
            return schritt("ruhe", ticks);
        }
        x = nx2;
        y = ny;
        z = nz2;
        return schritt("ruhe", ticks);
    }

    /** Am Stamm: Bauch zur Rinde, langsam hinauf, hinunter und seitwärts, oft still. */
    private Schritt klettern(Gelaende g, RandomGenerator r) {
        if (modus != Modus.LAEUFT) {
            rest -= 10;
            roll = 0;
            if (rest > 0) return stammSchritt("ruhe", 10);
            if (r.nextDouble() < 0.35) {
                rest = r.nextInt(40, 160);
                return stammSchritt("ruhe", 10);
            }
            modus = Modus.LAEUFT;
            rest = r.nextInt(30, 110);
        }
        rest -= 5;
        if (rest <= 0) {
            modus = Modus.SITZT;
            rest = r.nextInt(40, 200);
            return stammSchritt("ruhe", 5);
        }
        kopf = norm(kopf + (float) r.nextDouble(-25, 25));
        double weg = tempo * 5;
        double du = Math.sin(Math.toRadians(kopf)) * weg, dv = Math.cos(Math.toRadians(kopf)) * weg;
        if (Math.abs(u + du) > 0.3) {
            kopf = norm(-kopf);
            du = -du;
        }
        if (v + dv > 0.45 || v + dv < -0.35) {
            kopf = norm(180 - kopf);
            dv = -dv;
        }
        double nu = u + du, nv = v + dv;
        double px = ax + tx * nu - nx * 0.1, py = ay + nv, pz = az + tz * nu - nz * 0.1;
        if (!g.rinde(px, py, pz)) {
            kopf = norm(kopf + 180);
            return stammSchritt("ruhe", 5);
        }
        u = nu;
        v = nv;
        return stammSchritt("ruhe", 5);
    }

    private Schritt stammSchritt(String fassung, int ticks) {
        x = ax + tx * u;
        y = ay + v;
        z = az + tz * u;
        return schritt(fassung, ticks);
    }

    /** Sitzen, sich umsehen, dann im Bogen ein Stück weiter springen. */
    private Schritt huepfen(Gelaende g, RandomGenerator r) {
        boolean floh = bewegungKlein();
        if (modus == Modus.SPRINGT) {
            sprungTick += 2;
            double t = Math.min(1.0, sprungTick / (double) sprungDauer);
            x = sx0 + (sx1 - sx0) * t;
            z = sz0 + (sz1 - sz0) * t;
            y = sy0 + (sy1 - sy0) * t + sprungHoehe * 4 * t * (1 - t);
            nick = (float) (35 * (1 - 2 * t));
            if (t >= 1) {
                modus = Modus.SITZT;
                rest = r.nextInt(30, 120);
                nick = 0;
                x = sx1;
                y = sy1;
                z = sz1;
            }
            return schritt("ruhe", 2);
        }
        rest -= 10;
        if (rest > 0) {
            if (r.nextDouble() < 0.15) gier = norm(gier + (float) r.nextDouble(-30, 30));
            return schritt("ruhe", 10);
        }
        for (int versuch = 0; versuch < 4; versuch++) {
            float g2 = norm(gier + (float) r.nextDouble(-70, 70));
            if (Math.hypot(x - ax, z - az) > 2.5) g2 = norm(gierZu(ax - x, az - z) + (float) r.nextDouble(-30, 30));
            double w = floh ? r.nextDouble(0.4, 0.9) : r.nextDouble(0.6, 1.5);
            double zx2 = x - Math.sin(Math.toRadians(g2)) * w, zz2 = z + Math.cos(Math.toRadians(g2)) * w;
            double zy2 = g.boden(zx2, y, zz2);
            if (Double.isNaN(zy2) || Math.abs(zy2 - y) > 1.1) continue;
            double hoehe = floh ? 0.35 : 0.55;
            if (!g.frei((x + zx2) / 2, Math.max(y, zy2) + hoehe * 0.8, (z + zz2) / 2)) continue;
            gier = g2;
            sx0 = x;
            sy0 = y;
            sz0 = z;
            sx1 = zx2;
            sy1 = zy2;
            sz1 = zz2;
            sprungHoehe = hoehe;
            sprungTick = 0;
            sprungDauer = floh ? 6 : 10;
            modus = Modus.SPRINGT;
            return huepfen(g, r);
        }
        rest = 20;
        gier = norm(gier + 90);
        return schritt("ruhe", 10);
    }

    private boolean bewegungKlein() {
        return tempo <= 0.02;
    }

    /** Wasserläufer: still liegen, dann ruckartig ein Stück über das Wasser. */
    private Schritt flitzen(Gelaende g, RandomGenerator r) {
        rest -= 6;
        if (rest > 0) return schritt("ruhe", 6);
        for (int versuch = 0; versuch < 4; versuch++) {
            float g2 = norm(gier + (float) r.nextDouble(-100, 100));
            if (Math.hypot(x - ax, z - az) > 2.2) g2 = norm(gierZu(ax - x, az - z) + (float) r.nextDouble(-30, 30));
            double w = r.nextDouble(0.5, 1.3);
            double zx2 = x - Math.sin(Math.toRadians(g2)) * w, zz2 = z + Math.cos(Math.toRadians(g2)) * w;
            double zy2 = g.boden(zx2, y, zz2);
            if (Double.isNaN(zy2) || Math.abs(zy2 - y) > 0.2) continue;
            gier = g2;
            x = zx2;
            y = zy2;
            z = zz2;
            rest = r.nextInt(10, 40);
            return schritt("ruhe", 4);
        }
        rest = r.nextInt(10, 20);
        return schritt("ruhe", 6);
    }

    /** Fangschrecken: still auf der Blüte, sanft wiegen, ab und zu umdrehen. */
    private Schritt lauern(RandomGenerator r) {
        rest -= 20;
        if (rest <= 0) {
            gier = norm(gier + (float) r.nextDouble(-45, 45));
            rest = r.nextInt(40, 140);
        }
        roll = takt % 2 == 0 ? 4 : -4;
        return schritt("ruhe", 20);
    }

    // ---- Flucht --------------------------------------------------------------------------------

    private Schritt fliehen(Gelaende g) {
        rest -= 4;
        if (halt == Halt.STAMM) {
            v += 0.08;
            return stammSchritt("ruhe", 4);
        }
        if (fliegt()) {
            // schräg nach oben davon; ist der Weg versperrt, steil nach oben, unter einer Decke geradeaus
            double nx2 = x + fx * 1.0, ny = y + 0.45, nz2 = z + fz * 1.0;
            if (!g.frei(nx2, ny, nz2)) {
                nx2 = x;
                nz2 = z;
                if (!g.frei(x, ny, z)) {
                    ny = y;
                    if (g.frei(x + fx * 0.5, y, z + fz * 0.5)) {
                        nx2 = x + fx * 0.5;
                        nz2 = z + fz * 0.5;
                    }
                }
            }
            gier = gierZu(fx, fz);
            nick = 25;
            roll = 0;
            x = nx2;
            y = ny;
            z = nz2;
            return schritt(fassungImFlug(), 4);
        }
        double nx2 = x + fx * 0.35, nz2 = z + fz * 0.35;
        double ny = halt == Halt.BLUETE ? y : g.boden(nx2, y, nz2);
        gier = gierZu(fx, fz);
        if (!Double.isNaN(ny) && Math.abs(ny - y) <= 0.55) {
            x = nx2;
            y = ny;
            z = nz2;
        }
        return schritt("ruhe", 4);
    }

    // ---- Hilfen --------------------------------------------------------------------------------

    private String fassungImFlug() {
        return switch (bewegung) {
            case "flattern", "schwirren", "schweben" -> modus == Modus.SITZT ? "rast" : "flug";
            case "glimmen" -> "glimmt";
            default -> "ruhe";
        };
    }

    private Schritt schritt(String fassung, int ticks) {
        return new Schritt(x, y, z, gier, nick, roll, kopf, fassung, Math.max(1, ticks));
    }

    /** Minecraft-Gierung, die in Richtung (dx, dz) blickt. */
    static float gierZu(double dx, double dz) {
        return norm((float) Math.toDegrees(Math.atan2(-dx, dz)));
    }

    /** Kleinster Winkel von b nach a (-180..180). */
    static double winkel(double a, double b) {
        double d = (a - b) % 360;
        if (d > 180) d -= 360;
        if (d < -180) d += 360;
        return d;
    }

    static float norm(float w) {
        float n = w % 360;
        return n < 0 ? n + 360 : n;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double sq(double v) {
        return v * v;
    }
}
