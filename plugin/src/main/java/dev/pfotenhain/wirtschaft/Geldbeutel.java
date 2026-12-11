package dev.pfotenhain.wirtschaft;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.klang.SoundCatalog;
import dev.pfotenhain.spieler.SpielstandService;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;

import java.util.function.Predicate;

/** Eicheln geben und nehmen, mit Klimpern und einer kleinen Anzeige. */
public final class Geldbeutel {

    public static final TextColor FARBE = TextColor.color(0xE0A84A);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);

    private final SpielstandService staende;
    private final SoundCatalog sounds;
    private final Predicate<Player> imDialog;

    public Geldbeutel(SpielstandService staende, SoundCatalog sounds, Predicate<Player> imDialog) {
        this.staende = staende;
        this.sounds = sounds;
        this.imDialog = imDialog;
    }

    public long stand(Player p) {
        return staende.get(p).eicheln();
    }

    public void geben(Player p, long n) {
        if (n == 0) return;
        var s = staende.get(p);
        s.eicheln(s.eicheln() + n);
        klang(p, "ui.muenze");
        toast(p, T.t("{0}  ·  {1} im Beutel", ((n > 0 ? "+" : "−") + Eicheln.text(Math.abs(n))), Eicheln.text(s.eicheln())));
    }

    /** Zieht Eicheln ab, wenn genug da sind. */
    public boolean bezahlen(Player p, long n) {
        var s = staende.get(p);
        if (s.eicheln() < n) {
            klang(p, "ui.fehler");
            return false;
        }
        s.eicheln(s.eicheln() - n);
        klang(p, "ui.kaufen");
        toast(p, T.t("−{0}  ·  {1} im Beutel", Eicheln.text(n), Eicheln.text(s.eicheln())));
        return true;
    }

    public void toast(Player p, String text) {
        Component c = Component.text("✿ ", FARBE).append(Component.text(text, SANFT));
        if (imDialog.test(p)) p.sendMessage(c);
        else p.sendActionBar(c);
    }

    public void klang(Player p, String id) {
        sounds.find(id).ifPresent(k -> p.playSound(k.sound(Sound.Source.MASTER, 0.8f, 1f), Sound.Emitter.self()));
    }
}
