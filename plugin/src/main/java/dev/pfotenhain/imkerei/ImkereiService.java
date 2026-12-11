package dev.pfotenhain.imkerei;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.moebel.Einrichtung;
import dev.pfotenhain.moebel.Moebel;
import dev.pfotenhain.moebel.MoebelService;
import dev.pfotenhain.moebel.Raster;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import dev.pfotenhain.zeit.GameClock;
import dev.pfotenhain.zeit.Season;
import dev.pfotenhain.zeit.TimeService;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Bisected;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;

/**
 * Wilmas Imkerei: Bienenkästen in den Städten und Wilmas Wochenbestellung in der Lindengasse.
 *
 * <p>Jeder Bienenkasten (ein Möbel mit {@code aktion: bienen}) sammelt über Nacht den Honig des
 * Vortags (Regeln in {@link Honig}). Die Blüten ringsum zählt der Kasten, wenn jemand ihn anklickt
 * und jeden Morgen, falls sein Chunk gerade geladen ist; sonst gilt die letzte Zählung. Was im
 * Kasten ist, steht in imkerei.yml.</p>
 */
public final class ImkereiService implements Runnable {

    /** Wilma bedankt sich nach so vielen Lieferungen mit einer Wabenlampe. */
    public static final int DANK_NACH = 3;
    public static final String DANK = "wabenlampe";
    /** Merkzettel im Spielstand. */
    static final String WOCHE = "imkerei.woche";
    static final String LIEFERUNGEN = "imkerei.lieferungen";
    private static final String DATEI = "imkerei.yml";
    private static final Particle.DustOptions BIENE = new Particle.DustOptions(Color.fromRGB(0xF2BE2E), 0.55f);
    private static final Particle.DustOptions STREIFEN = new Particle.DustOptions(Color.fromRGB(0x2A2220), 0.45f);

    private final Plugin plugin;
    private final Logger log;
    private final StadtService staedte;
    private final ItemFactory items;
    private final Geldbeutel beutel;
    private final SpielstandService staende;
    private final DialogEngine dialogs;
    private final TimeService time;
    private final boolean sued;
    private final File datei;
    /** Was in den Kästen ist und was die Bienen zuletzt gefunden haben, nach "uuid/nr". */
    private final Map<String, Honig.Kasten> kaesten = new HashMap<>();
    private final Map<String, Honig.Umgebung> umgebungen = new HashMap<>();
    private LocalDate heute;
    private boolean ungespeichert;
    private int takt;

    public ImkereiService(Plugin plugin, StadtService staedte, ItemFactory items, Geldbeutel beutel,
                          SpielstandService staende, DialogEngine dialogs, TimeService time, boolean sued) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.staedte = staedte;
        this.items = items;
        this.beutel = beutel;
        this.staende = staende;
        this.dialogs = dialogs;
        this.time = time;
        this.sued = sued;
        this.datei = new File(plugin.getDataFolder(), DATEI);
        laden();
        heute = spieltag();
    }

    /** Hängt die Imkerei an die Möbel: Klick auf den Bienenkasten, Einpacken mit Honig darin. */
    public void anMoebel(MoebelService moebel) {
        moebel.handgriff(Moebel.Aktion.BIENEN, this::klick);
        moebel.beimEinpacken(this::einpacken);
    }

    // ---- Zeit und Wetter ----------------------------------------------------------------------------

    public LocalDate spieltag() {
        return GameClock.gameDay(time.clock().now());
    }

    Season jahreszeit(LocalDate tag) {
        return Season.of(tag, sued);
    }

    /** Flugstunden (6 bis 20 Uhr) mit Regen oder Schnee an einem Tag. */
    int regenStunden(LocalDate tag) {
        Season s = jahreszeit(tag);
        int n = 0;
        for (int h = Honig.FLUG_VON; h < Honig.FLUG_BIS; h++) {
            if (time.forecast().at(tag, h, s).precipitation()) n++;
        }
        return n;
    }

    // ---- Bienenkasten -------------------------------------------------------------------------------

    private static String schluessel(Stadt s, Einrichtung.Stueck st) {
        return s.besitzer() + "/" + st.nr();
    }

    /** Zählt neu (wenn der Chunk geladen ist) und sammelt die vergangenen Tage nach. */
    private Honig.Kasten aktualisieren(Stadt s, Einrichtung.Stueck st, boolean neuZaehlen) {
        String k = schluessel(s, st);
        LocalDate tag = spieltag();
        if (neuZaehlen || !umgebungen.containsKey(k)) {
            zaehlen(st).ifPresent(u -> {
                if (!u.equals(umgebungen.put(k, u))) ungespeichert = true;
            });
        }
        Honig.Umgebung u = umgebungen.getOrDefault(k, Honig.Umgebung.LEER);
        Honig.Kasten alt = kaesten.get(k);
        if (alt == null) {
            alt = Honig.Kasten.neu(tag);
            kaesten.put(k, alt);
            ungespeichert = true;
        }
        Honig.Kasten neu = alt.nachholen(tag, u, this::regenStunden, this::jahreszeit);
        if (!neu.equals(alt)) {
            kaesten.put(k, neu);
            ungespeichert = true;
        }
        return neu;
    }

    /** Was die Bienen rings um den Kasten finden; leer, wenn ein Chunk der Umgebung nicht geladen ist. */
    private Optional<Honig.Umgebung> zaehlen(Einrichtung.Stueck st) {
        World w = staedte.welt();
        if (w == null) return Optional.empty();
        int r = Honig.REICHWEITE;
        for (int cx = (st.x() - r) >> 4; cx <= (st.x() + r) >> 4; cx++) {
            for (int cz = (st.z() - r) >> 4; cz <= (st.z() + r) >> 4; cz++) {
                if (!w.isChunkLoaded(cx, cz)) return Optional.empty();
            }
        }
        Honig.Zaehler z = new Honig.Zaehler(jahreszeit(spieltag()));
        int unten = Math.max(w.getMinHeight(), st.y() - Honig.REICHWEITE_HOCH);
        int oben = Math.min(w.getMaxHeight() - 1, st.y() + Honig.REICHWEITE_HOCH);
        for (int x = st.x() - r; x <= st.x() + r; x++) {
            for (int zz = st.z() - r; zz <= st.z() + r; zz++) {
                for (int y = unten; y <= oben; y++) {
                    Block b = w.getBlockAt(x, y, zz);
                    if (b.getType().isAir()) continue;
                    // hohe Blumen (Sonnenblume, Flieder …) nur einmal zählen
                    if (b.getBlockData() instanceof Bisected bi && bi.getHalf() == Bisected.Half.TOP) continue;
                    z.zaehlen(b.getType().getKey().getKey());
                }
            }
        }
        return Optional.of(z.umgebung());
    }

    private void klick(Player p, Stadt s, Einrichtung.Stueck st, Moebel m, boolean darf) {
        Honig.Kasten k = aktualisieren(s, st, true);
        Honig.Umgebung u = umgebungen.getOrDefault(schluessel(s, st), Honig.Umgebung.LEER);
        Location ort = new Location(staedte.welt(), st.x() + 0.5, st.y() + 0.5, st.z() + 0.5);
        if (darf && k.glaeser() > 0) {
            Honig.Sorte sorte = k.sorte() != null ? k.sorte() : Honig.Sorte.WIESE;
            int n = k.glaeser();
            geben(p, items.create(sorte.id(), n));
            kaesten.put(schluessel(s, st), k.geerntet());
            ungespeichert = true;
            p.playSound(ort, Sound.BLOCK_BEEHIVE_SHEAR, SoundCategory.BLOCKS, 0.8f, 1.1f);
            p.playSound(ort, Sound.ITEM_BOTTLE_FILL, SoundCategory.BLOCKS, 0.6f, 0.9f);
            beutel.toast(p, T.t("{0} {1} geerntet. Danke, ihr Bienen!", glaeser(n), sorte.anzeige()));
            return;
        }
        p.playSound(ort, Sound.BLOCK_BEEHIVE_WORK, SoundCategory.BLOCKS, 0.7f, 1f);
        beutel.toast(p, stand(k, u, darf ? null : s.besitzerName()));
    }

    /** Was man am Kasten liest. @param besitzer Name der Besitzer:in, wenn man zu Besuch ist (sonst null) */
    String stand(Honig.Kasten k, Honig.Umgebung u, String besitzer) {
        Season jetzt = jahreszeit(spieltag());
        String sorte = u.sorte().map(Honig.Sorte::anzeige).orElse(null);
        if (besitzer != null) {
            return T.t("Die Bienen von {0}{1}", besitzer, (jetzt == Season.WINTER ? T.t(" halten Winterruhe.")
                    : sorte == null ? T.t(" suchen noch nach Blüten.") : T.t(" sammeln hier {0}.", sorte)));
        }
        if (jetzt == Season.WINTER) return T.t("Winterruhe. Im Frühling summt es hier wieder.");
        if (sorte == null) {
            return T.t("Die Bienen finden kaum Blüten. Pflanz Blumen in die Nähe ({0} Blöcke).", Honig.REICHWEITE);
        }
        int blueten = u.anzahl();
        String ringsum = u.sorte().orElseThrow() == Honig.Sorte.WALD ? T.t("viel Laub ringsum")
                : blueten == 1 ? T.t("eine Blüte ringsum") : T.t("{0} Blüten ringsum", blueten);
        if (k.voll()) {
            return T.t("Der Kasten ist voll: {0} {1}!", glaeser(k.glaeser()), (k.sorte() != null ? k.sorte().anzeige() : sorte));
        }
        if (k.sorte() == null && k.glaeser() == 0 && k.angefangen() == 0) {
            return T.t("{0} · {1} · morgen früh gibt es den ersten Honig.", sorte, ringsum);
        }
        return T.t("{0} · {1} · das nächste Glas ist zu {2} % voll.", sorte, ringsum, (int) (k.angefangen() * 100));
    }

    private void einpacken(Player p, Stadt s, Einrichtung.Stueck st, Moebel m) {
        if (m.aktion() != Moebel.Aktion.BIENEN) return;
        Honig.Kasten k = aktualisieren(s, st, false);
        if (k.glaeser() > 0) {
            Honig.Sorte sorte = k.sorte() != null ? k.sorte() : Honig.Sorte.WIESE;
            geben(p, items.create(sorte.id(), k.glaeser()));
            beutel.toast(p, T.t("Der Honig kommt mit: {0} {1}.", glaeser(k.glaeser()), sorte.anzeige()));
        }
        String key = schluessel(s, st);
        kaesten.remove(key);
        umgebungen.remove(key);
        ungespeichert = true;
    }

    private static String glaeser(int n) {
        return n == 1 ? T.t("1 Glas") : T.t("{0} Gläser", n);
    }

    private static void geben(Player p, ItemStack st) {
        p.getInventory().addItem(st).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
    }

    /** Alle Bienenkästen in allen Städten. */
    private List<Map.Entry<Stadt, Einrichtung.Stueck>> alleKaesten() {
        List<Map.Entry<Stadt, Einrichtung.Stueck>> out = new ArrayList<>();
        for (Stadt s : staedte.alle()) {
            for (Einrichtung.Stueck st : s.einrichtung().alle()) {
                if (istKasten(st)) out.add(Map.entry(s, st));
            }
        }
        return out;
    }

    private boolean istKasten(Einrichtung.Stueck st) {
        return st.moebel().equals("bienenkasten") && !st.vonNachbar();
    }

    /** Morgens: Alle Kästen sammeln nach; was es nicht mehr gibt, wird vergessen. */
    private void tagesanbruch() {
        Set<String> da = new HashSet<>();
        for (Map.Entry<Stadt, Einrichtung.Stueck> e : alleKaesten()) {
            da.add(schluessel(e.getKey(), e.getValue()));
            aktualisieren(e.getKey(), e.getValue(), true);
        }
        if (kaesten.keySet().retainAll(da) | umgebungen.keySet().retainAll(da)) ungespeichert = true;
        speichern();
    }

    /** Jede Sekunde: neuer Tag? Alle zwei Sekunden summen die Bienen um ihre Kästen. */
    @Override
    public void run() {
        takt++;
        LocalDate t = spieltag();
        if (!t.equals(heute)) {
            heute = t;
            tagesanbruch();
        }
        if (takt % 2 == 0) summen();
        if (ungespeichert && takt % 120 == 0) speichern();
    }

    /** Bienen fliegen, wenn es hell, trocken und kein Winter ist, und nur, wo sie Blüten finden. */
    private void summen() {
        World w = staedte.welt();
        if (w == null || w.getPlayers().isEmpty()) return;
        ZonedDateTime jetzt = time.clock().now();
        Season s = jahreszeit(jetzt.toLocalDate());
        int h = jetzt.getHour();
        if (Honig.jahreszeit(s) <= 0 || h < Honig.FLUG_VON || h >= Honig.FLUG_BIS) return;
        if (time.forecast().at(jetzt.toLocalDate(), h, s).precipitation()) return;
        Set<UUID> staedteMitLeuten = new HashSet<>();
        for (Player p : w.getPlayers()) staedte.stadtBei(p.getLocation()).ifPresent(x -> staedteMitLeuten.add(x.besitzer()));
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (UUID id : staedteMitLeuten) {
            Optional<Stadt> stadt = staedte.stadt(id);
            if (stadt.isEmpty()) continue;
            for (Einrichtung.Stueck st : stadt.get().einrichtung().alle()) {
                if (!istKasten(st) || !w.isChunkLoaded(st.x() >> 4, st.z() >> 4)) continue;
                Honig.Umgebung u = umgebungen.get(schluessel(stadt.get(), st));
                if (u == null || u.kraft() <= 0) continue;
                Location mitte = new Location(w, st.x() + 0.5, st.y() + 0.45, st.z() + 0.5);
                if (!jemandNah(w, mitte)) continue;
                int[] v = Raster.vorne(st.drehung());
                int anzahl = 1 + (int) Math.round(2 * u.kraft());
                for (int i = 0; i < anzahl; i++) {
                    Location l = mitte.clone().add(v[0] * (0.6 + r.nextDouble() * 0.9) + r.nextGaussian() * 0.35,
                            r.nextDouble() * 0.9 - 0.2, v[1] * (0.6 + r.nextDouble() * 0.9) + r.nextGaussian() * 0.35);
                    w.spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, BIENE);
                    w.spawnParticle(Particle.DUST, l.add(0.04, 0, 0.04), 1, 0, 0, 0, 0, STREIFEN);
                }
                if (r.nextInt(5) == 0) w.playSound(mitte, Sound.BLOCK_BEEHIVE_WORK, SoundCategory.BLOCKS, 0.35f, 1f);
            }
        }
    }

    private static boolean jemandNah(World w, Location l) {
        for (Player p : w.getPlayers()) {
            if (p.getLocation().distanceSquared(l) < 24 * 24) return true;
        }
        return false;
    }

    // ---- Wilmas Wochenbestellung --------------------------------------------------------------------

    public Honig.Bestellung bestellung() {
        return Honig.bestellung(spieltag(), this::jahreszeit);
    }

    /** Der Aushang am Schwarzen Brett der Lindengasse. */
    public List<String> aushang() {
        return bestellung().aushang();
    }

    private int preis(Honig.Sorte s) {
        return items.catalog().item(s.id()).map(ItemDef::preis).orElse(0);
    }

    /** Was Wilma für die Bestellung zahlt (im Winter: mindestens, je nach Sorte mehr). */
    public int lohn(Honig.Bestellung b) {
        return b.lohn(preis(b.sorte() != null ? b.sorte() : Honig.Sorte.WIESE));
    }

    /** Platzhalter für Wilmas Dialoge. */
    public Map<String, String> platzhalter(Player p) {
        Honig.Bestellung b = bestellung();
        return Map.of("honig_bestellung", b.text(), "honig_lohn", Eicheln.format(lohn(b)),
                "honig_gesamt", String.valueOf(staende.get(p).notizZahl(LIEFERUNGEN)));
    }

    /**
     * Dialog-Aktionen: imkerei:bestellung (zeigt, was Wilma sucht, oder dass schon geliefert ist),
     * imkerei:liefern (nimmt die Gläser und zahlt).
     */
    public void aktion(Player p, String arg) {
        String was = arg.isBlank() ? "" : arg.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        Honig.Bestellung b = bestellung();
        Spielstand s = staende.get(p);
        platzhalter(p).forEach((k, v) -> dialogs.setVar(p, k, v));
        switch (was) {
            case "bestellung" -> {
                if (b.woche().equals(s.notiz(WOCHE))) dialogs.redirect(p, "wilma.bestellung.schon");
            }
            case "liefern" -> liefern(p, b, s);
            default -> log.warning(T.t("Dialog-Aktion imkerei: unbekannt: {0}", arg));
        }
    }

    private void liefern(Player p, Honig.Bestellung b, Spielstand s) {
        if (b.woche().equals(s.notiz(WOCHE))) {
            dialogs.redirect(p, "wilma.bestellung.schon");
            return;
        }
        // passende Gläser im Inventar suchen
        ItemStack[] inhalt = p.getInventory().getStorageContents();
        int da = 0;
        for (ItemStack st : inhalt) {
            Optional<Honig.Sorte> so = items.id(st).flatMap(Honig.Sorte::von);
            if (so.isPresent() && b.passt(so.get())) da += st.getAmount();
        }
        if (da < b.menge()) {
            dialogs.setVar(p, "honig_dabei", glaeser(da));
            dialogs.redirect(p, da == 0 ? "wilma.bestellung.fehlt" : "wilma.bestellung.zuwenig");
            return;
        }
        int offen = b.menge();
        int wert = 0;
        for (int i = 0; i < inhalt.length && offen > 0; i++) {
            ItemStack st = inhalt[i];
            Optional<Honig.Sorte> so = items.id(st).flatMap(Honig.Sorte::von);
            if (so.isEmpty() || !b.passt(so.get())) continue;
            int n = Math.min(offen, st.getAmount());
            wert += n * preis(so.get());
            offen -= n;
            st.setAmount(st.getAmount() - n);
            p.getInventory().setItem(i, st.getAmount() <= 0 ? null : st);
        }
        int lohn = (int) Math.round(wert * 1.5 / 10.0) * 10;
        beutel.geben(p, lohn);
        s.notiz(WOCHE, b.woche());
        int gesamt = s.notizZahl(LIEFERUNGEN) + 1;
        s.notiz(LIEFERUNGEN, String.valueOf(gesamt));
        dialogs.setVar(p, "honig_lohn", Eicheln.format(lohn));
        dialogs.setVar(p, "honig_gesamt", String.valueOf(gesamt));
        if (gesamt == DANK_NACH && items.catalog().item(DANK).isPresent()) {
            geben(p, items.create(DANK, 1));
            dialogs.redirect(p, "wilma.bestellung.dank");
        } else {
            dialogs.redirect(p, "wilma.bestellung.danke");
        }
    }

    // ---- Speichern ----------------------------------------------------------------------------------

    private void laden() {
        if (!datei.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(datei);
        ConfigurationSection ks = y.getConfigurationSection("kaesten");
        if (ks == null) return;
        int kaputt = 0;
        for (String stadt : ks.getKeys(false)) {
            ConfigurationSection sc = ks.getConfigurationSection(stadt);
            if (sc == null) continue;
            for (String nr : sc.getKeys(false)) {
                ConfigurationSection c = sc.getConfigurationSection(nr);
                if (c == null) continue;
                try {
                    String k = UUID.fromString(stadt) + "/" + Integer.parseInt(nr);
                    LocalDate tag = LocalDate.parse(c.getString("tag", ""));
                    Honig.Sorte sorte = Honig.Sorte.von(c.getString("sorte")).orElse(null);
                    kaesten.put(k, new Honig.Kasten(c.getInt("glaeser"), c.getDouble("angefangen"), sorte, tag));
                    Map<Honig.Sorte, Integer> b = new EnumMap<>(Honig.Sorte.class);
                    ConfigurationSection bs = c.getConfigurationSection("blueten");
                    if (bs != null) {
                        for (String id : bs.getKeys(false)) Honig.Sorte.von(id).ifPresent(so -> b.put(so, bs.getInt(id)));
                    }
                    if (c.contains("blueten") || c.contains("blaetter")) umgebungen.put(k, new Honig.Umgebung(b, c.getInt("blaetter")));
                } catch (IllegalArgumentException | DateTimeParseException e) {
                    kaputt++;
                }
            }
        }
        if (kaputt > 0) log.warning(T.t("{0}: {1} kaputte Einträge übersprungen", DATEI, kaputt));
    }

    public void speichern() {
        if (!ungespeichert) return;
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of(T.t("Bienenkästen in den Städten (Wilmas Imkerei). Wird vom Plugin geschrieben."),
                T.t("kaesten.<Stadt-Besitzer>.<Möbel-Nr>: Gläser, angefangenes Glas, Sorte, gesammelt bis vor Tag,"),
                T.t("dazu die Blüten und Blätter ringsum bei der letzten Zählung.")));
        kaesten.forEach((k, kasten) -> {
            int t = k.indexOf('/');
            String p = "kaesten." + k.substring(0, t) + "." + k.substring(t + 1) + ".";
            y.set(p + "glaeser", kasten.glaeser());
            y.set(p + "angefangen", Math.round(kasten.angefangen() * 1000) / 1000.0);
            if (kasten.sorte() != null) y.set(p + "sorte", kasten.sorte().id());
            y.set(p + "tag", kasten.tag().toString());
            Honig.Umgebung u = umgebungen.get(k);
            if (u != null) {
                u.blueten().forEach((so, n) -> y.set(p + "blueten." + so.id(), n));
                y.set(p + "blaetter", u.blaetter());
            }
        });
        try {
            File tmp = new File(datei.getParentFile(), DATEI + ".tmp");
            y.save(tmp);
            Files.move(tmp.toPath(), datei.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            ungespeichert = false;
        } catch (IOException e) {
            log.severe(T.t("Konnte {0} nicht speichern: {1}", DATEI, e.getMessage()));
        }
    }

    public void stop() {
        speichern();
    }
}
