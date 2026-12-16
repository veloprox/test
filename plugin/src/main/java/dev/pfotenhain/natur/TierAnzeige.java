package dev.pfotenhain.natur;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.joml.Quaternionf;

/**
 * Ein Tier in der Welt: auf Java ein Item-Display mit dem 3D-Modell aus kreatur-modelle.json, auf Bedrock
 * ein schwebender Gegenstand mit dem Bild des Tiers (Geyser zeigt keine Displays). Beide ziehen zusammen
 * weiter; den Ersatz sehen nur Bedrock-Spieler. Ohne 3D-Modelle im Ressourcenpaket zeigt die Anzeige das
 * flache Bild, das sich zum Betrachter dreht.
 */
public final class TierAnzeige {

    private final TierAnzeigen alle;
    private final String id;
    private final ItemDisplay anzeige;
    private final Kreaturmodell modell;
    private Item ersatz;
    private float skala;
    private float gesendet;
    private String fassung;
    private Quaternionf lage;

    TierAnzeige(TierAnzeigen alle, String id, ItemDisplay anzeige, Item ersatz, Kreaturmodell modell, float skala,
                String fassung, Quaternionf lage) {
        this.alle = alle;
        this.id = id;
        this.anzeige = anzeige;
        this.ersatz = ersatz;
        this.modell = modell;
        this.skala = skala;
        this.gesendet = skala;
        this.fassung = fassung;
        this.lage = lage;
    }

    public String id() {
        return id;
    }

    public ItemDisplay anzeige() {
        return anzeige;
    }

    /** Das 3D-Modell oder null (dann zeigt die Anzeige das flache Bild). */
    public Kreaturmodell modell() {
        return modell;
    }

    public Location ort() {
        return anzeige.getLocation();
    }

    public World welt() {
        return anzeige.getWorld();
    }

    public float skala() {
        return skala;
    }

    public String fassung() {
        return fassung;
    }

    public Quaternionf lage() {
        return new Quaternionf(lage);
    }

    public boolean gueltig() {
        return anzeige.isValid();
    }

    boolean hatErsatz() {
        return ersatz != null && ersatz.isValid();
    }

    void ersatz(Item neu) {
        this.ersatz = neu;
    }

    /**
     * Weiterziehen: Der Client gleitet in {@code ticks} Ticks zur neuen Stelle und dreht dabei in die neue
     * Lage (null: die bisherige). fassung: Bewegungsbild aus kreatur-modelle.json (null: das bisherige).
     * Eine mit {@link #naechsteGroesse} gemerkte Größe wächst oder schrumpft dabei mit.
     */
    public void bewegen(double x, double y, double z, Quaternionf lage, String fassung, int ticks) {
        if (!anzeige.isValid()) return;
        int dauer = Math.max(1, Math.min(59, ticks));
        if (anzeige.getTeleportDuration() != dauer) anzeige.setTeleportDuration(dauer);
        anzeige.teleport(new Location(anzeige.getWorld(), x, y, z, 0f, 0f));
        if (lage != null) this.lage = new Quaternionf(lage);
        if (modell != null) {
            if (fassung != null && !fassung.equals(this.fassung)) {
                this.fassung = modell.fassung(fassung);
                anzeige.setItemStack(alle.bild(modell, this.fassung));
            }
            senden(dauer);
        } else if (skala != gesendet) {
            senden(dauer);
        }
        if (hatErsatz()) {
            ersatz.teleport(new Location(anzeige.getWorld(), x, y - TierAnzeigen.ERSATZ_TIEFER, z));
            // Gegenstände schickt der Server sonst nur einmal in der Sekunde an die Clients: Eine geänderte
            // Eigenschaft sorgt dafür, dass die neue Stelle sofort ankommt.
            ersatz.setSilent(!ersatz.isSilent());
        }
    }

    /** Diese Größe gilt ab dem nächsten {@link #bewegen} und stellt sich in dessen Ticks ein. */
    public void naechsteGroesse(float skala) {
        this.skala = skala;
    }

    /** Größer oder kleiner werden (zum Beispiel im Kescher), in {@code ticks} Ticks. */
    public void groesse(float skala, int ticks) {
        if (!anzeige.isValid()) return;
        this.skala = skala;
        senden(ticks);
    }

    private void senden(int ticks) {
        anzeige.setInterpolationDelay(0);
        anzeige.setInterpolationDuration(Math.max(1, ticks));
        anzeige.setTransformation(modell != null ? Kreaturlage.transformation(lage, skala)
                : TierAnzeigen.flachTransformation(skala));
        gesendet = skala;
    }

    /** Anzeige und Bedrock-Ersatz verschwinden. */
    public void entfernen() {
        anzeige.remove();
        if (ersatz != null) {
            alle.vergessen(ersatz);
            ersatz.remove();
            ersatz = null;
        }
    }
}
