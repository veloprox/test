package dev.pfotenhain.gemeinde;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.stadt.Wiederaufbau;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import static dev.pfotenhain.gui.Feldart.FELD;
import static dev.pfotenhain.gui.Feldart.SYMBOL;
import static dev.pfotenhain.gui.Feldart.WAHL;

/**
 * Die Stadttafel am Dorfplatz jeder Stadt und die Stadtmappe dahinter: Stadtbericht, Bauprojekte,
 * Charta und Bauwerke. Alle, die die Stadt besuchen, dürfen hineinschauen und spenden; abstecken,
 * abreißen und die Charta wählen darf nur die Gründer:in. Städte von vor 0.6 bekommen ihre Tafel
 * bei der nächsten Ankunft.
 */
public final class TafelService implements Listener {

    private static final TextColor AKZENT = ProjektService.AKZENT;
    private static final TextColor SANFT = ProjektService.SANFT;
    private static final TextColor GRUEN = ProjektService.GRUEN;
    private static final TextColor FEHLER = ProjektService.FEHLER;
    private static final TextColor HOLZ = TextColor.color(0x6A3A1A);
    /** Die drei Schilder im ungedrehten Plan der Tafel: {x, Schicht, z}. */
    private static final int[][] SCHILDER = {{1, 2, 1}, {2, 2, 1}, {3, 2, 1}};
    /** Die Tafel steht in der Schicht über dem Boden bis unters Dach. */
    private static final int OBEN = 4;

    private final Plugin plugin;
    private final StadtService staedte;
    private final ItemFactory items;
    private final Geldbeutel beutel;
    private final ProjektService projekte;
    private final Supplier<LocalDate> spieltag;
    private final Set<UUID> imBau = ConcurrentHashMap.newKeySet();
    /** Städte, in denen am Platz kein Raum für die Tafel war (nur einmal ins Log schreiben). */
    private final Set<UUID> keinPlatz = new HashSet<>();
    /** Die Stadtverwaltung des Rathauses (für Städte, in denen kein Rathaus Platz fand). */
    private java.util.function.BiConsumer<Player, Stadt> verwaltung;

    public TafelService(Plugin plugin, StadtService staedte, ItemFactory items, Geldbeutel beutel, ProjektService projekte,
                        Supplier<LocalDate> spieltag) {
        this.plugin = plugin;
        this.staedte = staedte;
        this.items = items;
        this.beutel = beutel;
        this.projekte = projekte;
        this.spieltag = spieltag;
    }

    /** Wo Name, Tor, Freunde und Nachbarn verwaltet werden, falls die Stadt kein Rathaus hat. */
    public void verwaltung(java.util.function.BiConsumer<Player, Stadt> v) {
        this.verwaltung = v;
    }

    // ---- Tafel in der Welt --------------------------------------------------------------------------

    /**
     * Nach jeder Ankunft: Tafel aufstellen (falls es noch keine gibt) oder ihre Schilder auffrischen.
     *
     * @return fertig, sobald die Tafel steht oder feststeht, dass es keinen Platz gibt
     */
    public CompletableFuture<Boolean> nachAnkunft(Player p, Stadt s) {
        if (!s.gebaut()) return CompletableFuture.completedFuture(false);
        if (s.gemeinde().tafel() == null) return aufstellen(s);
        beschriften(s);
        return CompletableFuture.completedFuture(true);
    }

    /** Die Stadttafel, wie sie stehen soll (für den Wiederaufbau). */
    public List<Wiederaufbau.Bau> bauten(Stadt s) {
        int[] k = s.gemeinde().tafel();
        if (k == null) return List.of();
        Bauplan plan = Tafel.plan(k[2]);
        int x0 = s.zelle().mitteX() + k[0];
        int z0 = s.zelle().mitteZ() + k[1];
        return List.of(new Wiederaufbau.Bau(T.t("Stadttafel"), Wiederaufbau.stellen(plan, x0, StadtLayout.BODEN, z0, Map.of()), fehlt -> {
            plan.bauen(staedte.welt(), x0, StadtLayout.BODEN, z0, Map.of());
            beschriften(s);
        }));
    }

    /**
     * Sucht am Platz einen freien Ort und baut die Tafel. @return true, wenn sie jetzt steht
     * (oder schon stand)
     */
    public CompletableFuture<Boolean> aufstellen(Stadt s) {
        if (s.gemeinde().tafel() != null) return CompletableFuture.completedFuture(true);
        World w = staedte.welt();
        if (w == null || !imBau.add(s.besitzer())) return CompletableFuture.completedFuture(false);
        StadtLayout l = staedte.layout(s);
        int pz = l.platz().z();
        return chunks(w, s, new int[]{-16, pz - 16, 16, pz + 16}).thenApply(geladen -> {
            geladen.forEach(c -> c.addPluginChunkTicket(plugin));
            try {
                List<int[]> belegt = projekte.belegt(s);
                for (int[] k : Tafel.kandidaten(l)) {
                    if (!Tafel.passt(l, k, belegt) || !weltFrei(w, s, k)) continue;
                    Tafel.plan(k[2]).bauen(w, s.zelle().mitteX() + k[0], StadtLayout.BODEN, s.zelle().mitteZ() + k[1], Map.of());
                    s.gemeinde().tafel(k[0], k[1], k[2]);
                    staedte.speichern();
                    staedte.weltSichern();
                    projekte.schutzNeu(s);
                    beschriften(s);
                    return true;
                }
                if (keinPlatz.add(s.besitzer())) {
                    plugin.getLogger().info(T.t("Stadt {0}: Am Platz ist kein Raum für die Stadttafel. Die Stadtmappe gibt es trotzdem: /pfote stadt mappe", s.name()));
                }
                return false;
            } finally {
                geladen.forEach(c -> c.removePluginChunkTicket(plugin));
                imBau.remove(s.besitzer());
            }
        });
    }

    /** Wird gerade irgendwo eine Stadttafel aufgestellt? */
    public boolean arbeitet() {
        return !imBau.isEmpty();
    }

    /** Ist in der Welt Platz für die Tafel an {x, z, drehung}? */
    private static boolean weltFrei(World w, Stadt s, int[] k) {
        Bauplan g = Tafel.plan(k[2]);
        int x0 = s.zelle().mitteX() + k[0];
        int z0 = s.zelle().mitteZ() + k[1];
        for (int z = 0; z < g.tiefe(); z++) {
            for (int x = 0; x < g.breite(); x++) {
                if (!w.getBlockAt(x0 + x, StadtLayout.BODEN, z0 + z).getType().isSolid()) return false;
                for (int y = 1; y < g.hoehe(); y++) {
                    if (!ProjektService.frei(w.getBlockAt(x0 + x, StadtLayout.BODEN + y, z0 + z))) return false;
                }
            }
        }
        return true;
    }

    /** Die drei Schilder neu beschriften (nur wenn der Chunk geladen ist). */
    public void beschriften(Stadt s) {
        int[] t = s.gemeinde().tafel();
        World w = staedte.welt();
        if (t == null || w == null) return;
        List<List<String>> texte = schildTexte(s);
        Bauplan plan = Bauplan.tafel();
        for (int i = 0; i < SCHILDER.length; i++) {
            int[] d = Bauplan.drehen(SCHILDER[i][0], SCHILDER[i][2], plan.breite(), plan.tiefe(), t[2]);
            int x = s.zelle().mitteX() + t[0] + d[0];
            int z = s.zelle().mitteZ() + t[1] + d[1];
            if (!w.isChunkLoaded(x >> 4, z >> 4)) return;
            if (!(w.getBlockAt(x, StadtLayout.BODEN + SCHILDER[i][1], z).getState() instanceof Sign sign)) continue;
            dev.pfotenhain.stadt.Schild.schreiben(sign, texte.get(i));
        }
    }

    /** Links Stadt und Gründer:in, in der Mitte der Stadtbericht, rechts Charta und Baustelle. */
    List<List<String>> schildTexte(Stadt s) {
        Gemeinde g = s.gemeinde();
        Stadtbericht b = g.bericht();
        Charta regel = g.regel(spieltag.get());
        List<String> links = List.of(T.t("Stadttafel"), kurz(s.name()), T.t("von {0}", kurz(s.besitzerName())), T.t("Klick: Mappe"));
        List<String> mitte = b == null
                ? List.of(T.t("Stadtbericht"), T.t("kommt bald"), "", T.t("Klick: Mappe"))
                : List.of(T.t("Stadtbericht"), Stadtbericht.pfotenText(b.pfoten()), T.t("{0} von {1} Pfoten", b.pfoten(), Stadtbericht.MAX_PFOTEN),
                T.t("Klick: Mappe"));
        Optional<Bauwerk> offen = g.baustelle();
        String bau = offen.map(x -> T.t("Bau: {0}", kurz(projekte.katalog().projekt(x.projekt()).map(Projekt::name).orElse(x.projekt()))))
                .orElse(T.t("Bauwerke: {0}", g.fertige().size()));
        List<String> rechts = List.of(T.t("Charta"), regel == null ? T.t("noch frei") : kurz(regel.anzeigename()), "", bau);
        return List.of(links, mitte, rechts);
    }

    private static String kurz(String s) {
        return s.length() <= 15 ? s : s.substring(0, 14) + "…";
    }

    /** Gehört der Block zur Stadttafel? */
    public boolean istTafel(Block b) {
        if (b.getY() <= StadtLayout.BODEN || b.getY() > StadtLayout.BODEN + OBEN) return false;
        Optional<Stadt> st = staedte.stadtBei(b.getLocation());
        if (st.isEmpty()) return false;
        int[] t = st.get().gemeinde().tafel();
        if (t == null) return false;
        int[] f = Tafel.flaeche(t);
        int x = b.getX() - st.get().zelle().mitteX();
        int z = b.getZ() - st.get().zelle().mitteZ();
        return x >= f[0] && x <= f[2] && z >= f[1] && z <= f[3] && b.getType() != Material.AIR;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onTafel(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null || !staedte.istStadtwelt(b.getWorld()) || items.is(e.getItem(), "bauschild") || !istTafel(b)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        staedte.stadtBei(b.getLocation()).ifPresent(s -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) mappe(p, s);
        }));
    }

    private CompletableFuture<List<Chunk>> chunks(World w, Stadt s, int[] f) {
        Set<Long> schluessel = new HashSet<>();
        for (int x = f[0]; x <= f[2] + 15; x += 16) {
            for (int z = f[1]; z <= f[3] + 15; z += 16) {
                int cx = (s.zelle().mitteX() + Math.min(x, f[2])) >> 4;
                int cz = (s.zelle().mitteZ() + Math.min(z, f[3])) >> 4;
                schluessel.add(((long) cx << 32) | (cz & 0xFFFFFFFFL));
            }
        }
        List<CompletableFuture<Chunk>> laden = new ArrayList<>();
        for (long k : schluessel) laden.add(w.getChunkAtAsync((int) (k >> 32), (int) k, true));
        return CompletableFuture.allOf(laden.toArray(CompletableFuture[]::new))
                .thenApplyAsync(v -> laden.stream().map(CompletableFuture::join).toList(),
                        Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    // ---- Stadtmappe ---------------------------------------------------------------------------------

    private boolean gruender(Player p, Stadt s) {
        return s.besitzer().equals(p.getUniqueId()) || staedte.baumodus(p);
    }

    /** Die Stadtmappe: vier Seiten zum Aufklappen. */
    public void mappe(Player p, Stadt s) {
        Gemeinde g = s.gemeinde();
        LocalDate heute = spieltag.get();
        Menue m = new Menue(3, T.t("Stadtmappe: {0}", s.name()), "mira");
        List<Component> info = new ArrayList<>();
        info.add(Component.text(T.t("Gründer:in: {0}", s.besitzerName()), SANFT));
        info.add(Component.text(T.t("Gegründet am {0}", Formate.datum(s.gegruendet())), SANFT));
        info.add(Component.text(T.t("Nachbarn: {0}", s.nachbarn().size()), SANFT));
        m.set(4, items.icon("haus", Component.text(s.name(), AKZENT), info));

        Stadtbericht b = g.bericht();
        m.set(WAHL, 10, items.icon("stadtbericht", Component.text(T.t("Stadtbericht"), AKZENT), b == null
                ? List.of(Component.text(T.t("Mira kommt bald vorbei und zählt."), SANFT))
                : List.of(Component.text(T.t("{0}  {1} von 5 Pfoten", Stadtbericht.pfotenText(b.pfoten()), b.pfoten()), Geldbeutel.FARBE),
                Component.text(T.t("Klick: aufschlagen"), GRUEN))), k -> bericht(p, s));

        Optional<Bauwerk> offen = g.baustelle();
        List<Component> bau = new ArrayList<>();
        bau.add(Component.text(offen.isPresent() ? T.t("Gerade wird gebaut. Hilf mit!") : T.t("Was soll Bruno als Nächstes bauen?"), SANFT));
        bau.add(Component.text(T.t("Klick: aufschlagen"), GRUEN));
        m.set(WAHL, 12, items.icon("bauplan", Component.text(T.t("Bauprojekte"), AKZENT), bau), k -> projekte.katalogMenue(p, s));

        Charta regel = g.regel(heute);
        m.set(WAHL, 14, items.icon("charta", Component.text(T.t("Stadt-Charta"), AKZENT), List.of(
                Component.text(regel == null ? T.t("Noch gilt keine Regel.") : T.t("Es gilt: {0}", regel.anzeigename()), SANFT),
                Component.text(T.t("Klick: aufschlagen"), GRUEN))), k -> charta(p, s));

        m.set(WAHL, 16, items.icon("bauwerke", Component.text(T.t("Bauwerke"), AKZENT), List.of(
                Component.text(g.fertige().isEmpty() ? T.t("Noch steht keins.") : T.t("Es stehen {0}.", g.fertige().size()), SANFT),
                Component.text(T.t("Klick: aufschlagen"), GRUEN))), k -> projekte.bauwerkeMenue(p, s));
        if (g.rathaus() == null && verwaltung != null) {
            // ohne Rathaus (kein Platz am Dorfplatz) gibt es Name, Tor, Freunde und Nachbarn hier
            m.set(SYMBOL, 26, items.icon("ortsschild", Component.text(T.t("Stadtverwaltung"), AKZENT), List.of(
                    Component.text(T.t("Name, Tor, Freunde und Nachbarn"), SANFT),
                    Component.text(T.t("Klick: aufschlagen"), GRUEN))), k -> verwaltung.accept(p, s));
        }
        m.set(22, items.icon("knopf_nein", Component.text(T.t("Schließen"), SANFT), List.of()), k -> p.closeInventory());
        m.oeffnen(p);
        beutel.klang(p, "ui.seite");
    }

    /** Die Seite "Stadtbericht": Pfoten und die vier Kategorien. */
    public void bericht(Player p, Stadt s) {
        Gemeinde g = s.gemeinde();
        Stadtbericht b = g.bericht();
        Menue m = new Menue(3, T.t("Stadtbericht: {0}", s.name()), "mira");
        if (b == null) {
            m.set(13, items.icon("stadtbericht", Component.text(T.t("Noch kein Bericht"), AKZENT), List.of(
                    Component.text(T.t("Mira schaut jeden Morgen vorbei, wenn jemand"), SANFT),
                    Component.text(T.t("in der Stadt ist, und zählt nach."), SANFT))));
        } else {
            List<Component> kopf = new ArrayList<>();
            kopf.add(Component.text(T.t("{0} von {1} Pfoten", b.pfoten(), Stadtbericht.MAX_PFOTEN), Geldbeutel.FARBE));
            kopf.add(Component.text(T.t("Gezählt am {0}", Formate.datum(b.tag())), SANFT));
            if (g.bestePfoten() > b.pfoten()) kopf.add(Component.text(T.t("Bisher am besten: {0} Pfoten", g.bestePfoten()), SANFT));
            Stadtbericht.Kategorie k = b.schwaechste();
            if (b.pfoten() < Stadtbericht.MAX_PFOTEN) kopf.add(Component.text(T.t("Miras Tipp: {0}", tipp(k)), GRUEN));
            else kopf.add(Component.text(T.t("Mira ist begeistert!"), GRUEN));
            m.set(4, items.icon("stadtbericht", Component.text(T.t("Stadtbericht {0}", Stadtbericht.pfotenText(b.pfoten())), AKZENT), kopf));
            m.set(10, items.symbol(Material.OAK_SAPLING, titel(b, Stadtbericht.Kategorie.BAEUME),
                    zeilen(b, Stadtbericht.Kategorie.BAEUME, T.t("Gezählt: {0}", b.baeume()), T.t("Baum"), T.t("Bäume"))));
            m.set(12, items.symbol(Material.PINK_TULIP, titel(b, Stadtbericht.Kategorie.BLUMEN),
                    zeilen(b, Stadtbericht.Kategorie.BLUMEN, T.t("Gezählt: {0}", b.blumen()), T.t("Blume"), T.t("Blumen"))));
            m.set(14, items.icon("seetang", titel(b, Stadtbericht.Kategorie.ORDNUNG), List.of(
                    Component.text(b.treibgut() == 0 ? T.t("Kein Treibgut liegen geblieben") : b.treibgut() == 1
                            ? T.t("1 Stück Treibgut liegt seit gestern") : T.t("{0} Stück Treibgut liegen seit gestern", b.treibgut()), SANFT),
                    Component.text(T.t("Strand und Ufer sauber halten!"), SANFT))));
            m.set(FELD, 16, items.icon("bauwerke", titel(b, Stadtbericht.Kategorie.BAUWERKE),
                    zeilen(b, Stadtbericht.Kategorie.BAUWERKE, T.t("Fertig: {0}", b.bauwerke()), T.t("Bauwerk"), T.t("Bauwerke"))));
        }
        m.set(18, items.icon("pfeil_links", Component.text(T.t("Zur Stadtmappe"), SANFT), List.of()), k -> mappe(p, s));
        m.set(22, items.icon("knopf_nein", Component.text(T.t("Schließen"), SANFT), List.of()), k -> p.closeInventory());
        m.oeffnen(p);
    }

    private static Component titel(Stadtbericht b, Stadtbericht.Kategorie k) {
        int punkte = b.punkte(k);
        return Component.text(k.anzeige() + ": " + "●".repeat(punkte) + "○".repeat(Stadtbericht.MAX_PUNKTE - punkte), AKZENT);
    }

    private static List<Component> zeilen(Stadtbericht b, Stadtbericht.Kategorie k, String gezaehlt, String eins, String mehr) {
        List<Component> out = new ArrayList<>();
        out.add(Component.text(gezaehlt, SANFT));
        int fehlt = b.bisNaechsterPunkt(k);
        if (fehlt > 0) out.add(Component.text(T.t("Bis zum nächsten Punkt: noch {0} {1}", fehlt, (fehlt == 1 ? eins : mehr)), SANFT));
        else out.add(Component.text(T.t("Mehr geht nicht!"), GRUEN));
        return out;
    }

    /** Miras kurzer Tipp für die schwächste Kategorie. */
    public static String tipp(Stadtbericht.Kategorie k) {
        return switch (k) {
            case BAEUME -> T.t("Setzlinge pflanzen!");
            case BLUMEN -> T.t("Mehr Blumen pflanzen!");
            case ORDNUNG -> T.t("Treibgut einsammeln!");
            case BAUWERKE -> T.t("Ein Bauprojekt abstecken!");
        };
    }

    /** Die Seite "Stadt-Charta": eine Regel für die ganze Stadt. */
    public void charta(Player p, Stadt s) {
        Gemeinde g = s.gemeinde();
        LocalDate heute = spieltag.get();
        Charta jetzt = g.regel(heute);
        Charta morgen = g.beantragt(heute);
        boolean gruender = gruender(p, s);
        Menue m = new Menue(3, T.t("Stadt-Charta: {0}", s.name()), "mira");
        List<Component> kopf = new ArrayList<>();
        kopf.add(Component.text(T.t("In jeder Stadt gilt genau eine Regel."), SANFT));
        kopf.add(Component.text(jetzt == null ? T.t("Noch gilt keine.") : T.t("Es gilt: {0}", jetzt.anzeigename()), SANFT));
        if (morgen != null) kopf.add(Component.text(T.t("Ab morgen: {0}", morgen.anzeigename()), GRUEN));
        kopf.add(Component.text(gruender ? T.t("Eine neue Regel gilt ab dem nächsten Tag.") : T.t("Die Regel wählt {0}.", s.besitzerName()), SANFT));
        m.set(4, items.icon("charta", Component.text(T.t("Stadt-Charta"), AKZENT), kopf));
        int slot = 11;
        for (Charta c : Charta.values()) {
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text(c.wirkung(), SANFT));
            if (c == jetzt) lore.add(Component.text(T.t("Gilt gerade."), GRUEN));
            if (c == morgen) lore.add(Component.text(T.t("Gilt ab morgen."), GRUEN));
            if (gruender && c != jetzt && morgen == null) lore.add(Component.text(T.t("Klick: ab morgen diese Regel"), GRUEN));
            Material symbol = Material.matchMaterial(c.symbol());
            m.set(slot++, items.symbol(symbol == null ? Material.PAPER : symbol,
                    Component.text(c.anzeigename(), c == jetzt ? GRUEN : AKZENT), lore), k -> {
                if (gruender) waehlen(p, s, c);
            });
        }
        m.set(18, items.icon("pfeil_links", Component.text(T.t("Zur Stadtmappe"), SANFT), List.of()), k -> mappe(p, s));
        m.set(22, items.icon("knopf_nein", Component.text(T.t("Schließen"), SANFT), List.of()), k -> p.closeInventory());
        m.oeffnen(p);
    }

    private void waehlen(Player p, Stadt s, Charta c) {
        switch (s.gemeinde().waehlen(c, spieltag.get())) {
            case OK -> {
                staedte.speichern();
                beutel.klang(p, "ui.bestaetigen");
                p.sendMessage(Component.text(T.t("✿ Mira stempelt die Akte: Ab morgen gilt in {0} „{1}“.", s.name(), c.anzeigename()), AKZENT));
                beschriften(s);
                charta(p, s);
            }
            case SCHON_HEUTE -> {
                beutel.klang(p, "ui.fehler");
                p.sendActionBar(Component.text(T.t("Heute hast du schon gewählt. Morgen geht es wieder."), FEHLER));
            }
            case GILT_SCHON -> p.sendActionBar(Component.text(T.t("„{0}“ gilt schon.", c.anzeigename()), SANFT));
        }
    }
}
