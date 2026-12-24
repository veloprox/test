package dev.pfotenhain.atelier;

import dev.pfotenhain.inhalt.Standdatei;
import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.bewohner.Bewohner;
import dev.pfotenhain.bewohner.BewohnerKatalog;
import dev.pfotenhain.bewohner.Freundschaft;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.gui.Liste;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.Beschriftung;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.post.PostService;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Logger;

import static dev.pfotenhain.gui.Feldart.SYMBOL;

/**
 * Sashas Atelier in der Lindengasse, Teil 2: Porträts. (Die Accessoires verkauft Sasha über den
 * Laden {@code sasha} in laden.yml.)
 *
 * <p>Sasha malt Nachbarn, mit denen man beste Freunde ist, auch wenn sie inzwischen woanders wohnen.
 * Ein Porträt ist eine Karte mit einem fertigen Bild aus {@code portraets/<id>.png} im Plugin (gebaut
 * von tools/pack/portraets.py); Otto bringt es mit der Post. Welche Karte wen zeigt, steht in
 * {@code portraets.yml}. Beim Start bekommen alle Karten ihr Bild zurück, auch die in Bilderrahmen.</p>
 */
public final class AtelierService {

    /** So viel kostet ein Porträt. */
    public static final long PREIS = 2_500;
    /** Bildgröße einer Karte. */
    public static final int N = 128;
    static final String DATEI = "portraets.yml";
    /** Wohin Sasha das Gespräch lenkt, wenn es (noch) niemanden zu malen gibt. */
    public static final String KEINER = "sasha.portraet.keiner";
    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final TextColor GRAU = TextColor.color(0xA89A86);

    /** Ein gemaltes Porträt: Karte, für wen, wer darauf ist und wann es gemalt wurde. */
    record Bild(int karte, UUID spieler, String bewohner, LocalDate gemalt) {
    }

    private final Plugin plugin;
    private final Logger log;
    private final SpielstandService staende;
    private final BewohnerKatalog katalog;
    private final Geldbeutel beutel;
    private final PostService post;
    private final ItemFactory items;
    private final DialogEngine dialogs;
    private final Supplier<LocalDate> spieltag;
    private final File datei;
    private final NamespacedKey key;
    private final Map<Integer, Bild> bilder = new LinkedHashMap<>();
    /** Bewohner-ID → Pixel (ARGB, 128 × 128); leer, wenn es kein Bild gibt. */
    private final Map<String, Optional<int[]>> pixel = new HashMap<>();
    private final Set<Integer> angebracht = new HashSet<>();

    public AtelierService(Plugin plugin, SpielstandService staende, BewohnerKatalog katalog, Geldbeutel beutel,
                          PostService post, ItemFactory items, DialogEngine dialogs, Supplier<LocalDate> spieltag) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.staende = staende;
        this.katalog = katalog;
        this.beutel = beutel;
        this.post = post;
        this.items = items;
        this.dialogs = dialogs;
        this.spieltag = spieltag;
        this.datei = new File(plugin.getDataFolder(), DATEI);
        this.key = new NamespacedKey(plugin, "portraet");
        laden();
    }

    /** Gibt allen gemalten Karten ihr Bild zurück (nach dem Laden der Welten aufrufen). */
    public void start() {
        int n = 0;
        for (int id : List.copyOf(bilder.keySet())) {
            if (anbringen(id)) n++;
        }
        if (n > 0) log.info(T.t("Atelier, aufgehängte Porträts: {0}.", n));
    }

    public void stop() {
        for (int id : angebracht) {
            MapView v = Bukkit.getMap(id);
            if (v == null) continue;
            for (MapRenderer r : new ArrayList<>(v.getRenderers())) {
                if (r instanceof Malerei) v.removeRenderer(r);
            }
        }
        angebracht.clear();
    }

    // ---- Dialog ----------------------------------------------------------------------------------

    public Map<String, String> platzhalter(Player p) {
        return Map.of("portraet_preis", Eicheln.format(PREIS));
    }

    /**
     * Dialog-Aktion atelier:portraet: Ist man mit jemandem beste Freunde, öffnet sich nach dem
     * Gespräch die Auswahl, sonst geht es zu {@value #KEINER}.
     */
    public void aktion(Player p, String arg) {
        String was = arg.isBlank() ? "" : arg.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        platzhalter(p).forEach((k, v) -> dialogs.setVar(p, k, v));
        if (!was.equals("portraet")) {
            log.warning(T.t("Dialog-Aktion atelier: unbekannt: {0}", arg));
            return;
        }
        if (besteFreunde(p).isEmpty()) {
            dialogs.redirect(p, KEINER);
            return;
        }
        dialogs.end(p, true);
        Bukkit.getScheduler().runTask(plugin, () -> auswahl(p));
    }

    /** Nachbarn, mit denen dieser Spieler beste Freunde ist und von denen es ein Bild gibt (nach Namen). */
    public List<Bewohner> besteFreunde(Player p) {
        Spielstand st = staende.get(p);
        List<Bewohner> out = new ArrayList<>();
        for (Bewohner b : katalog.alle()) {
            if (!st.beziehungen().containsKey(b.id())) continue;
            if (Freundschaft.stufe(st.beziehung(b.id()).punkte()) < Freundschaft.MAX) continue;
            if (pixel(b.id()).isPresent()) out.add(b);
        }
        out.sort(Comparator.comparing(Bewohner::name));
        return out;
    }

    // ---- Menü ------------------------------------------------------------------------------------

    private void auswahl(Player p) {
        List<Bewohner> freunde = besteFreunde(p);
        int zeigen = Math.min(freunde.size(), Liste.MIT_KOPF);
        Liste l = Liste.von(zeigen);
        Menue m = new Menue(l.reihen(), T.t("Sashas Atelier: Porträts"), "sasha");
        m.set(Liste.KOPF, items.icon("staffelei", Component.text(T.t("Ein Porträt von Sasha"), Geldbeutel.FARBE), List.of(
                Component.text(T.t("Sasha malt Nachbarn, mit denen"), GRAU),
                Component.text(T.t("du beste Freunde bist."), GRAU),
                Component.text(T.t("Preis: {0}", Eicheln.text(PREIS)), Geldbeutel.FARBE),
                Component.text(T.t("Otto bringt das Bild mit der Post."), GRAU))));
        for (int i = 0; i < zeigen; i++) {
            Bewohner b = freunde.get(i);
            m.set(l.feld(i), symbol(p, b, T.t("Klick: Porträt bestellen")), e -> bestaetigen(p, b));
        }
        geldbeutel(p, m, l.unten());
        m.set(l.unten() + 8, items.icon("knopf_nein", Component.text(T.t("Schließen")), List.of()), e -> p.closeInventory());
        beutel.klang(p, "ui.seite");
        m.oeffnen(p);
    }

    private void bestaetigen(Player p, Bewohner b) {
        Menue m = new Menue(3, T.t("Porträt von {0}", b.name()), b.id());
        m.set(SYMBOL, 13, symbol(p, b, null));
        m.set(11, items.icon("knopf_ok", Component.text(T.t("Ja, bitte malen!"), NamedTextColor.GREEN), List.of(
                Component.text(T.t("Kostet {0}.", Eicheln.text(PREIS)), Geldbeutel.FARBE),
                Component.text(T.t("Otto bringt das Bild mit der Post."), GRAU))), e -> bestellen(p, b));
        m.set(15, items.icon("knopf_nein", Component.text(T.t("Lieber nicht")), List.of(Component.text(T.t("Zurück zur Auswahl"), GRAU))),
                e -> auswahl(p));
        geldbeutel(p, m, 18);
        beutel.klang(p, "ui.auswahl");
        m.oeffnen(p);
    }

    private void bestellen(Player p, Bewohner b) {
        if (beutel.stand(p) < PREIS) {
            beutel.klang(p, "ui.fehler");
            beutel.toast(p, T.t("Dafür reichen deine Eicheln nicht. Es fehlen {0}.", Eicheln.text(PREIS - beutel.stand(p))));
            return;
        }
        if (post.aktiv() && !post.nimmtAn(p.getUniqueId())) {
            beutel.klang(p, "ui.fehler");
            beutel.toast(p, T.t("Dein Briefkasten ist voll. Hol erst deine Post ab, dann passt das Bild hinein."));
            return;
        }
        if (!beutel.bezahlen(p, PREIS)) return;
        p.closeInventory();
        MapView view = Bukkit.createMap(p.getWorld());
        Bild bild = new Bild(view.getId(), p.getUniqueId(), b.id(), spieltag.get());
        bilder.put(bild.karte(), bild);
        anbringen(bild.karte());
        speichern();
        ItemStack karte = kartenItem(view, b, bild);
        beutel.klang(p, "ui.kaufen");
        if (post.aktiv()) {
            Optional<ZonedDateTime> an = post.paket(p, "sasha", "portraet", Map.of("nachbar", b.name()), karte);
            if (an.isPresent()) {
                p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(T.t("Sasha malt {0}. Otto bringt das Bild {1}.", b.name(), post.wann(p, an.get())), SANFT)));
                return;
            }
        }
        p.getInventory().addItem(karte).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
        p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(T.t("Sasha reicht dir das Porträt von {0}. Die Farbe ist noch ein bisschen feucht.", b.name()), SANFT)));
    }

    private ItemStack symbol(Player p, Bewohner b, String klick) {
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(b.art() + " · " + b.charakter().name(), GRAU));
        lore.add(Component.text(T.t("{0} beste Freunde", Freundschaft.herzen(staende.get(p).beziehung(b.id()).punkte())),
                TextColor.color(0xE88AA2)));
        zuletzt(p.getUniqueId(), b.id()).ifPresent(d -> lore.add(Component.text(T.t("Zuletzt gemalt am {0}", Formate.datum(d)), GRAU)));
        if (klick != null) lore.add(Component.text(klick, Geldbeutel.FARBE));
        return items.gesicht(b.id(), Component.text(b.name(), farbe(b)), lore);
    }

    private void geldbeutel(Player p, Menue m, int slot) {
        m.set(slot, items.icon("eichelbeutel", Component.text(T.t("Dein Geldbeutel"), Geldbeutel.FARBE),
                List.of(Component.text(Eicheln.text(beutel.stand(p)), NamedTextColor.WHITE))));
    }

    private static TextColor farbe(Bewohner b) {
        TextColor c = b.farbe() == null ? null : TextColor.fromHexString(b.farbe());
        return c == null ? SANFT : c;
    }

    Optional<LocalDate> zuletzt(UUID spieler, String bewohner) {
        return bilder.values().stream().filter(b -> b.spieler().equals(spieler) && b.bewohner().equals(bewohner))
                .map(Bild::gemalt).max(Comparator.naturalOrder());
    }

    // ---- Karte -----------------------------------------------------------------------------------

    private ItemStack kartenItem(MapView view, Bewohner b, Bild bild) {
        ItemStack st = ItemStack.of(Material.FILLED_MAP);
        st.editMeta(MapMeta.class, meta -> {
            meta.setMapView(view);
            text(b, bild).schreiben(meta);
            TextColor c = farbe(b);
            meta.setColor(org.bukkit.Color.fromRGB(c.red(), c.green(), c.blue()));
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, b.id());
        });
        return st;
    }

    private static Beschriftung text(Bewohner b, Bild bild) {
        return new Beschriftung(Component.text(T.t("Porträt von {0}", b.name())), List.of(
                zeile(T.t("Gemalt von Sasha am {0}.", Formate.datum(bild.gemalt()))),
                zeile(b.art() + " · " + b.charakter().name()), zeile(T.t("Am schönsten im Rahmen an der Wand."))));
    }

    /** Name und Tooltip eines Porträts (leer bei allem anderen). */
    public Optional<Beschriftung> beschriftung(ItemStack st) {
        if (st.getType() != Material.FILLED_MAP || !st.getPersistentDataContainer().has(key, PersistentDataType.STRING)
                || !(st.getItemMeta() instanceof MapMeta m) || !m.hasMapView() || m.getMapView() == null) return Optional.empty();
        Bild bild = bilder.get(m.getMapView().getId());
        return bild == null ? Optional.empty() : katalog.bewohner(bild.bewohner()).map(b -> text(b, bild));
    }

    private static Component zeile(String text) {
        return Component.text(text, GRAU).decoration(TextDecoration.ITALIC, false);
    }

    private boolean anbringen(int id) {
        MapView v = Bukkit.getMap(id);
        if (v == null) return false;
        for (MapRenderer r : new ArrayList<>(v.getRenderers())) v.removeRenderer(r);
        v.setTrackingPosition(false);
        v.setUnlimitedTracking(false);
        v.setLocked(true);
        v.addRenderer(new Malerei(id));
        angebracht.add(id);
        return true;
    }

    /** Malt das Bild einmal auf die Karte; danach bleibt es, wie es ist. */
    private final class Malerei extends MapRenderer {
        private final int id;
        private boolean gemalt;

        Malerei(int id) {
            super(false);
            this.id = id;
        }

        @Override
        public void render(MapView view, MapCanvas canvas, Player player) {
            if (gemalt) return;
            Bild b = bilder.get(id);
            if (b == null) return;
            Optional<int[]> px = pixel(b.bewohner());
            if (px.isEmpty()) return;
            Map<Integer, java.awt.Color> farben = new HashMap<>();
            int[] p = px.get();
            for (int y = 0; y < N; y++) {
                for (int x = 0; x < N; x++) {
                    int c = p[y * N + x];
                    canvas.setPixelColor(x, y, (c >>> 24) == 0 ? null : farben.computeIfAbsent(c, v -> new java.awt.Color(v)));
                }
            }
            gemalt = true;
        }
    }

    private Optional<int[]> pixel(String bewohner) {
        return pixel.computeIfAbsent(bewohner, id -> {
            try (InputStream in = plugin.getResource("portraets/" + id + ".png")) {
                return in == null ? Optional.empty() : lesen(in);
            } catch (IOException e) {
                log.warning(T.t("Porträt {0}: {1}", id, e.getMessage()));
                return Optional.empty();
            }
        });
    }

    /** Ein Porträt aus einer PNG-Datei: genau 128 × 128 Pixel, sonst leer. */
    public static Optional<int[]> lesen(InputStream in) throws IOException {
        BufferedImage img = ImageIO.read(in);
        if (img == null || img.getWidth() != N || img.getHeight() != N) return Optional.empty();
        return Optional.of(img.getRGB(0, 0, N, N, null, 0, N));
    }

    // ---- Speichern -------------------------------------------------------------------------------

    private void laden() {
        ConfigurationSection bs = Standdatei.lesen(datei, log).getConfigurationSection("bilder");
        if (bs == null) return;
        int kaputt = 0;
        for (String k : bs.getKeys(false)) {
            ConfigurationSection c = bs.getConfigurationSection(k);
            if (c == null) continue;
            try {
                int id = Integer.parseInt(k);
                bilder.put(id, new Bild(id, UUID.fromString(c.getString("spieler", "")), c.getString("bewohner", ""),
                        LocalDate.parse(c.getString("gemalt", ""))));
            } catch (RuntimeException e) {
                kaputt++;
            }
        }
        if (kaputt > 0) {
            log.warning(T.t("{0}: {1} Porträts konnten nicht gelesen werden.", DATEI, kaputt));
            Standdatei.aufheben(datei, log);
        }
    }

    private void speichern() {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of(T.t("Sashas Porträts: welche Karte wen zeigt. Vom Plugin verwaltet."),
                T.t("Einen Eintrag löschen = die Karte bleibt nach dem nächsten Start leer.")));
        for (Bild b : bilder.values()) {
            String p = "bilder." + b.karte() + ".";
            y.set(p + "spieler", b.spieler().toString());
            y.set(p + "bewohner", b.bewohner());
            y.set(p + "gemalt", b.gemalt().toString());
        }
        try {
            Standdatei.schreiben(datei, y);
        } catch (IOException e) {
            log.warning(T.t("{0} nicht gespeichert: {1}", DATEI, e.getMessage()));
        }
    }
}
