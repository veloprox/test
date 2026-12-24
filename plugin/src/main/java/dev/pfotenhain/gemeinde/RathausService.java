package dev.pfotenhain.gemeinde;

import dev.pfotenhain.bewohner.BewohnerService;
import dev.pfotenhain.bewohner.Freundschaft;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.gui.Eingabe;
import dev.pfotenhain.gui.Liste;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.npc.NpcService;
import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.Baumfaeller;
import dev.pfotenhain.stadt.Schild;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.stadt.Wiederaufbau;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import static dev.pfotenhain.gui.Feldart.SYMBOL;
import static dev.pfotenhain.gui.Feldart.WAHL;

/**
 * Das Rathaus jeder Stadt: Es steht am Dorfplatz, Mira arbeitet drinnen hinter dem Tresen. Bei ihr
 * benennt die Gründer:in die Stadt um, stellt das Stadttor, trägt Freunde ein und kann einem
 * Nachbarn einen Umzug nahelegen. Gäste sehen, wer hier wohnt, und blättern in der Stadtmappe.
 * Städte von vor 1.1 bekommen ihr Rathaus bei der nächsten Ankunft (vor der Stadttafel, damit die
 * Tafel ihm Platz lässt).
 */
public final class RathausService implements Listener {

    private static final TextColor AKZENT = ProjektService.AKZENT;
    private static final TextColor SANFT = ProjektService.SANFT;
    private static final TextColor GRUEN = ProjektService.GRUEN;
    private static final TextColor FEHLER = ProjektService.FEHLER;
    /** Schlüssel der Mira-Kopie einer Stadt im NpcService. */
    private static final String KOPIE = "rathaus:";
    /** Dialoge, zu denen die Aktion rathaus:pruefen springt. */
    static final String GRUENDER = "mira.rathaus.gruender";
    static final String GAST = "mira.rathaus.gast";

    private final Plugin plugin;
    private final StadtService staedte;
    private final ProjektService projekte;
    private final TafelService tafel;
    private final BewohnerService bewohner;
    private final NpcService npcs;
    private final DialogEngine dialogs;
    private final ItemFactory items;
    private final Geldbeutel beutel;
    private final Set<UUID> imBau = ConcurrentHashMap.newKeySet();
    /** Städte, in denen sich kein Platz fand: bis zum Neustart nicht noch einmal suchen. */
    private final Set<UUID> keinPlatz = ConcurrentHashMap.newKeySet();

    public RathausService(Plugin plugin, StadtService staedte, ProjektService projekte, TafelService tafel,
                          BewohnerService bewohner, NpcService npcs, DialogEngine dialogs, ItemFactory items, Geldbeutel beutel) {
        this.plugin = plugin;
        this.staedte = staedte;
        this.projekte = projekte;
        this.tafel = tafel;
        this.bewohner = bewohner;
        this.npcs = npcs;
        this.dialogs = dialogs;
        this.items = items;
        this.beutel = beutel;
    }

    // ---- Rathaus in der Welt ------------------------------------------------------------------------

    /** Beim Start: Mira in allen Rathäusern vormerken (sie steht, sobald jemand in der Nähe ist). */
    public void start() {
        for (Stadt s : staedte.alle()) miraVormerken(s);
    }

    /**
     * Nach jeder Ankunft: Rathaus bauen (falls es noch keins gibt) oder die Schilder auffrischen.
     *
     * @return fertig, sobald das Rathaus steht oder feststeht, dass es keinen Platz gibt
     */
    public CompletableFuture<Boolean> nachAnkunft(Player p, Stadt s) {
        if (!s.gebaut()) return CompletableFuture.completedFuture(false);
        if (s.gemeinde().rathaus() == null) {
            return aufstellen(s).thenApply(gefaellt -> {
                if (gefaellt < 0) return false;
                if (p.isOnline() && !staedte.heuteGegruendet(s)) {
                    p.sendMessage(Component.text(T.t("✿ Neu am Dorfplatz: das Rathaus! Bei Mira gibt es dort Name, Tor, Freunde und Nachbarn."), AKZENT));
                    if (gefaellt == 1) p.sendMessage(Component.text(T.t("Bruno hat dafür einen Baum gefällt."), SANFT));
                    if (gefaellt > 1) p.sendMessage(Component.text(T.t("Bruno hat dafür {0} Bäume gefällt.", gefaellt), SANFT));
                }
                return true;
            });
        }
        miraVormerken(s);
        beschriften(s);
        return CompletableFuture.completedFuture(true);
    }

    /**
     * Sucht am Platz den besten Ort und baut das Rathaus; Bäume, die zu nah stehen, fällt Bruno vorher.
     *
     * @return wie viele Bäume dafür gefallen sind, oder -1, wenn kein Rathaus gebaut wurde
     */
    public CompletableFuture<Integer> aufstellen(Stadt s) {
        if (s.gemeinde().rathaus() != null) return CompletableFuture.completedFuture(-1);
        World w = staedte.welt();
        if (w == null || keinPlatz.contains(s.besitzer()) || !imBau.add(s.besitzer())) return CompletableFuture.completedFuture(-1);
        StadtLayout l = staedte.layout(s);
        int pz = l.platz().z();
        Bauplan p = Rathaus.bauplan();
        // das Haus samt allem, was Bruno fällt: Äste und das Laub, das an ihnen hängt
        int weit = Rathaus.NAEHE + Rathaus.WEITESTE + Math.max(p.breite(), p.tiefe()) + Rathaus.BAUMABSTAND + 20;
        return chunks(w, s, new int[]{-weit, pz - weit, weit, pz + weit}).thenApply(geladen -> {
            geladen.forEach(c -> c.addPluginChunkTicket(plugin));
            try {
                List<int[]> belegt = projekte.belegt(s);
                Baumfaeller.Sicht sicht = Baumfaeller.sicht(w);
                for (int[] k : Rathaus.rangfolge(l, belegt)) {
                    List<StadtLayout.Baum> imWeg = Rathaus.baeumeImWeg(l, k);
                    Baumfaeller.Faellung weg = faellung(s, l, sicht, imWeg);
                    if (!weltFrei(w, s, k, weg)) continue;
                    Baumfaeller.ausfuehren(w, weg);
                    bauen(w, s, k);
                    int gefaellt = (int) imWeg.stream().filter(b -> weg.holz().contains(fuss(s, l, b))).count();
                    if (gefaellt > 0) plugin.getLogger().info(T.t("Stadt {0}: Für das Rathaus gefällte Bäume: {1}.", s.name(), gefaellt));
                    return gefaellt;
                }
                keinPlatz.add(s.besitzer());
                plugin.getLogger().info(T.t("Stadt {0}: Am Platz ist kein Raum für das Rathaus. Name, Tor und Freunde gibt es dann in der Stadtmappe.", s.name()));
                return -1;
            } finally {
                geladen.forEach(c -> c.removePluginChunkTicket(plugin));
                imBau.remove(s.besitzer());
            }
        });
    }

    /** Wird gerade irgendwo ein Rathaus gebaut? */
    public boolean arbeitet() {
        return !imBau.isEmpty();
    }

    /** Wo der Stamm eines Baums aus dem Stadtplan in der Welt steht. */
    private static Baumfaeller.Pos fuss(Stadt s, StadtLayout l, StadtLayout.Baum b) {
        return new Baumfaeller.Pos(s.zelle().mitteX() + b.x(), l.hoehe(b.x(), b.z()) + 1, s.zelle().mitteZ() + b.z());
    }

    /** Was Bruno für diese Bäume fällt. Holz gehört dabei zu dem Baum, dessen Stamm am nächsten steht. */
    static Baumfaeller.Faellung faellung(Stadt s, StadtLayout l, Baumfaeller.Sicht sicht, List<StadtLayout.Baum> baeume) {
        if (baeume.isEmpty()) return Baumfaeller.Faellung.NICHTS;
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        List<Baumfaeller.Pos> fuesse = baeume.stream().map(b -> fuss(s, l, b)).toList();
        List<StadtLayout.Baum> alle = l.baeume();
        return Baumfaeller.baeume(sicht, fuesse, (f, p) -> {
            long eigen = abstand2(f.x() - mx, f.z() - mz, p.x() - mx, p.z() - mz);
            for (StadtLayout.Baum b : alle) {
                if (abstand2(b.x(), b.z(), p.x() - mx, p.z() - mz) < eigen) return false;
            }
            return true;
        });
    }

    private static long abstand2(int x1, int z1, int x2, int z2) {
        long dx = x1 - x2;
        long dz = z1 - z2;
        return dx * dx + dz * dz;
    }

    private void bauen(World w, Stadt s, int[] k) {
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        Rathaus.plan(k[2]).bauen(w, mx + k[0], StadtLayout.BODEN, mz + k[1], Map.of());
        vorDieTuer(w, mx, mz, k);
        // Blumen und Gras vor der Tür weg, damit man bequem hineinkommt
        for (int[] v : Rathaus.vorplatz(k)) {
            for (int y = 1; y <= 2; y++) {
                Block b = w.getBlockAt(mx + v[0], StadtLayout.BODEN + y, mz + v[1]);
                if (!b.getType().isAir() && ProjektService.frei(b)) b.setType(Material.AIR, false);
            }
        }
        s.gemeinde().rathaus(k[0], k[1], k[2]);
        staedte.speichern();
        staedte.weltSichern();
        projekte.schutzNeu(s);
        beschriften(s);
        miraVormerken(s);
    }

    /** Das Rathaus, wie es stehen soll (für den Wiederaufbau). */
    public List<Wiederaufbau.Bau> bauten(Stadt s) {
        int[] k = s.gemeinde().rathaus();
        if (k == null) return List.of();
        World w = staedte.welt();
        return List.of(new Wiederaufbau.Bau(T.t("Rathaus"), Wiederaufbau.stellen(Rathaus.plan(k[2]), s.zelle().mitteX() + k[0],
                StadtLayout.BODEN, s.zelle().mitteZ() + k[1], Map.of()), fehlt -> {
            StadtLayout l = staedte.layout(s);
            Baumfaeller.ausfuehren(w, faellung(s, l, Baumfaeller.sicht(w), Rathaus.baeumeImWeg(l, k)));
            bauen(w, s, k);
        }));
    }

    /** Wer gerade auf dem Bauplatz steht, kommt vor die Tür statt in eine Wand. */
    private static void vorDieTuer(World w, int mx, int mz, int[] k) {
        int[] f = Rathaus.flaeche(k);
        int[] vor = Rathaus.vorplatz(k).get(2); // mitten vor der Tür
        for (Player p : w.getPlayers()) {
            Location l = p.getLocation();
            int x = l.getBlockX() - mx;
            int z = l.getBlockZ() - mz;
            if (x < f[0] || x > f[2] || z < f[1] || z > f[3] || l.getY() < StadtLayout.BODEN
                    || l.getY() > StadtLayout.BODEN + Rathaus.bauplan().hoehe()) continue;
            p.teleportAsync(new Location(w, mx + vor[0] + 0.5, StadtLayout.BODEN + 1, mz + vor[1] + 0.5, l.getYaw(), l.getPitch()));
        }
    }

    /**
     * Ist in der Welt Platz für das Rathaus an {x, z, drehung}? Boden fest, darüber nur Luft, Gras,
     * Laub oder was Bruno ohnehin fällt.
     */
    private static boolean weltFrei(World w, Stadt s, int[] k, Baumfaeller.Faellung weg) {
        Bauplan g = Rathaus.plan(k[2]);
        int x0 = s.zelle().mitteX() + k[0];
        int z0 = s.zelle().mitteZ() + k[1];
        for (int z = 0; z < g.tiefe(); z++) {
            for (int x = 0; x < g.breite(); x++) {
                if (!w.getBlockAt(x0 + x, StadtLayout.BODEN, z0 + z).getType().isSolid()) return false;
                for (int y = 1; y < g.hoehe(); y++) {
                    if (g.zeichen(x, y, z) == ' ' || weg.enthaelt(x0 + x, StadtLayout.BODEN + y, z0 + z)) continue;
                    if (!ProjektService.frei(w.getBlockAt(x0 + x, StadtLayout.BODEN + y, z0 + z))) return false;
                }
            }
        }
        for (int[] v : Rathaus.vorplatz(k)) {
            int x = s.zelle().mitteX() + v[0];
            int z = s.zelle().mitteZ() + v[1];
            if (!w.getBlockAt(x, StadtLayout.BODEN, z).getType().isSolid()) return false;
            for (int y = 1; y <= 2; y++) {
                if (!weg.enthaelt(x, StadtLayout.BODEN + y, z) && !ProjektService.frei(w.getBlockAt(x, StadtLayout.BODEN + y, z))) return false;
            }
        }
        return true;
    }

    /** Mira im Rathaus der Stadt vormerken (nur wenn es steht). */
    private void miraVormerken(Stadt s) {
        int[] k = s.gemeinde().rathaus();
        World w = staedte.welt();
        if (k == null || w == null) return;
        double[] f = Rathaus.figur(k);
        Location ort = new Location(w, s.zelle().mitteX() + f[0], f[1], s.zelle().mitteZ() + f[2], (float) f[3], 0f);
        npcs.vormerken(KOPIE + s.besitzer(), Rathaus.figurId(), ort);
    }

    /** Die drei Schilder neu beschriften (nur wenn der Chunk geladen ist). */
    public void beschriften(Stadt s) {
        int[] k = s.gemeinde().rathaus();
        World w = staedte.welt();
        if (k == null || w == null) return;
        List<List<String>> texte = schildTexte(s);
        List<int[]> schilder = Rathaus.schilder(k);
        for (int i = 0; i < schilder.size(); i++) {
            int[] o = schilder.get(i);
            int x = s.zelle().mitteX() + o[0];
            int z = s.zelle().mitteZ() + o[2];
            if (!w.isChunkLoaded(x >> 4, z >> 4)) return;
            if (w.getBlockAt(x, o[1], z).getState() instanceof Sign sign) Schild.schreiben(sign, texte.get(i));
        }
    }

    /** Über der Tür der Name, drinnen links der Aushang (Nachbarn, Freunde, Tor), rechts die Gründer:in. */
    List<List<String>> schildTexte(Stadt s) {
        Stadtbericht b = s.gemeinde().bericht();
        List<String> tuer = List.of("", T.t("Rathaus"), kurz(s.name()), "");
        List<String> aushang = List.of(T.t("Aushang"), T.t("Nachbarn: {0}", s.nachbarn().size()),
                T.t("Freunde: {0}", s.freunde().size()), torKurz(s.tor()));
        List<String> gruender = List.of(T.t("Gründer:in"), kurz(s.besitzerName()), T.t("seit {0}", Formate.datumKurz(s.gegruendet())),
                b == null ? "" : Stadtbericht.pfotenText(b.pfoten()));
        return List.of(tuer, aushang, gruender);
    }

    private static String torKurz(Stadt.Tor t) {
        return switch (t) {
            case OFFEN -> T.t("Tor: offen");
            case FREUNDE -> T.t("Tor: Freunde");
            case ZU -> T.t("Tor: zu");
        };
    }

    private static String kurz(String s) {
        return s.length() <= 15 ? s : s.substring(0, 14) + "…";
    }

    // ---- Wo bin ich? --------------------------------------------------------------------------------

    /** Die Stadt, in deren Rathaus der Ort liegt (drinnen, zwischen Boden und Decke). */
    public Optional<Stadt> rathausBei(Location l) {
        if (l.getWorld() == null || !staedte.istStadtwelt(l.getWorld())) return Optional.empty();
        Optional<Stadt> st = staedte.stadtBei(l);
        if (st.isEmpty()) return Optional.empty();
        int[] k = st.get().gemeinde().rathaus();
        if (k == null) return Optional.empty();
        if (l.getY() < StadtLayout.BODEN || l.getY() >= StadtLayout.BODEN + Rathaus.decke()) return Optional.empty();
        int[] f = Rathaus.innen(k);
        int x = l.getBlockX() - st.get().zelle().mitteX();
        int z = l.getBlockZ() - st.get().zelle().mitteZ();
        return x >= f[0] && x <= f[2] && z >= f[1] && z <= f[3] ? st : Optional.empty();
    }

    /** Steht der Spieler gerade in einem Rathaus? (für Begrüßung und Musik, also schnell) */
    public boolean imRathaus(Player p) {
        return rathausBei(p.getLocation()).isPresent();
    }

    /** Die Stadt, in deren Rathaus der Spieler steht, sonst die, in der er gerade ist. */
    private Optional<Stadt> hier(Player p) {
        Optional<Stadt> r = rathausBei(p.getLocation());
        return r.isPresent() ? r : staedte.stadtBei(p.getLocation());
    }

    /** {diese_stadt} und {gruender}: die Stadt, in der man gerade ist, und wer sie gegründet hat. */
    public Map<String, String> platzhalter(Player p) {
        Map<String, String> v = new HashMap<>();
        Optional<Stadt> s = hier(p);
        v.put("diese_stadt", s.map(Stadt::name).orElse(T.t("dieser Stadt")));
        v.put("gruender", s.map(Stadt::besitzerName).orElse(T.t("jemand Nettes")));
        return v;
    }

    private boolean gruender(Player p, Stadt s) {
        return s.besitzer().equals(p.getUniqueId()) || staedte.baumodus(p);
    }

    // ---- Dialog-Aktionen ----------------------------------------------------------------------------

    /** rathaus:pruefen | menue | mappe | nachbarn (aus Miras Gesprächen im Rathaus). */
    public void aktion(Player p, String arg) {
        Optional<Stadt> st = hier(p);
        if (st.isEmpty()) return;
        Stadt s = st.get();
        switch (arg.strip()) {
            case "pruefen" -> dialogs.redirect(p, gruender(p, s) ? GRUENDER : GAST);
            case "menue" -> spaeter(p, () -> menue(p, s));
            case "mappe" -> spaeter(p, () -> tafel.mappe(p, s));
            case "nachbarn" -> spaeter(p, () -> nachbarn(p, s));
            default -> plugin.getLogger().warning(T.t("Dialog-Aktion rathaus: unbekannt: {0}", arg));
        }
    }

    /** Erst den Dialog schließen, dann (im nächsten Tick) das Menü öffnen. */
    private void spaeter(Player p, Runnable r) {
        dialogs.end(p, true);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) r.run();
        });
    }

    /** Ist der Block eines der drei Rathaus-Schilder? (Gäste dürfen sie anklicken.) */
    public boolean istSchild(Block b) {
        if (!staedte.istStadtwelt(b.getWorld()) || !Tag.WALL_SIGNS.isTagged(b.getType())) return false;
        Optional<Stadt> st = staedte.stadtBei(b.getLocation());
        if (st.isEmpty() || st.get().gemeinde().rathaus() == null) return false;
        int x = b.getX() - st.get().zelle().mitteX();
        int z = b.getZ() - st.get().zelle().mitteZ();
        for (int[] o : Rathaus.schilder(st.get().gemeinde().rathaus())) {
            if (o[0] == x && o[1] == b.getY() && o[2] == z) return true;
        }
        return false;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onSchild(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null || !istSchild(b)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        staedte.stadtBei(b.getLocation()).ifPresent(s -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) menue(p, s);
        }));
    }

    // ---- Menüs --------------------------------------------------------------------------------------

    /** Die Stadtverwaltung: Name, Tor, Freunde, Nachbarn und Stadtmappe (Gäste: nur ansehen). */
    public void menue(Player p, Stadt s) {
        boolean darf = gruender(p, s);
        Menue m = new Menue(darf ? 4 : 3, T.t("Rathaus von {0}", s.name()), "mira");
        List<Component> info = new ArrayList<>();
        info.add(Component.text(T.t("Gründer:in: {0}", s.besitzerName()), SANFT));
        info.add(Component.text(T.t("Gegründet am {0}", Formate.datum(s.gegruendet())), SANFT));
        info.add(Component.text(T.t("Nachbarn: {0}", s.nachbarn().size()), SANFT));
        info.add(Component.text(T.t("Tor: {0}", s.tor().text()), SANFT));
        m.set(4, items.icon("haus", Component.text(s.name(), AKZENT), info));
        ItemStack nachbarn = items.icon("haustuer", Component.text(T.t("Nachbarn"), AKZENT), List.of(
                Component.text(s.nachbarn().isEmpty() ? T.t("Noch wohnt hier niemand.") : T.t("Bewohnte Grundstücke: {0}", s.nachbarn().size()), SANFT),
                Component.text(T.t("Klick: ansehen"), GRUEN)));
        ItemStack mappe = items.icon("stadtbericht", Component.text(T.t("Stadtmappe"), AKZENT), List.of(
                Component.text(T.t("Bericht, Bauprojekte, Charta, Bauwerke"), SANFT),
                Component.text(T.t("Klick: aufschlagen"), GRUEN)));
        if (!darf) {
            m.set(WAHL, 11, nachbarn, k -> nachbarn(p, s));
            m.set(WAHL, 15, mappe, k -> tafel.mappe(p, s));
            m.set(22, items.icon("knopf_nein", Component.text(T.t("Schließen"), SANFT), List.of()), k -> p.closeInventory());
            m.oeffnen(p);
            beutel.klang(p, "ui.seite");
            return;
        }
        m.set(WAHL, 10, items.icon("ortsschild", Component.text(T.t("Stadt umbenennen"), AKZENT), List.of(
                Component.text(T.t("Jetzt: {0}", s.name()), SANFT),
                Component.text(T.t("Klick: neuen Namen eintragen"), GRUEN))), k -> umbenennen(p, s));
        m.set(WAHL, 12, items.icon(tor(s.tor()), Component.text(T.t("Stadttor"), AKZENT), List.of(
                Component.text(T.t("Jetzt: {0}", s.tor().text()), SANFT),
                Component.text(T.t("Klick: umstellen"), GRUEN))), k -> torUmstellen(p, s));
        m.set(WAHL, 14, items.icon("freunde", Component.text(T.t("Freundesliste"), AKZENT), List.of(
                Component.text(T.t("Freunde dürfen hier bauen und graben."), SANFT),
                Component.text(s.freunde().isEmpty() ? T.t("Noch niemand eingetragen.") : T.t("Eingetragen: {0}", s.freunde().size()), SANFT),
                Component.text(T.t("Klick: eintragen oder austragen"), GRUEN))), k -> freunde(p, s));
        m.set(WAHL, 16, nachbarn, k -> nachbarn(p, s));
        m.set(WAHL, 31, mappe, k -> tafel.mappe(p, s));
        m.set(35, items.icon("knopf_nein", Component.text(T.t("Schließen"), SANFT), List.of()), k -> p.closeInventory());
        m.oeffnen(p);
        beutel.klang(p, "ui.seite");
    }

    private static String tor(Stadt.Tor t) {
        return switch (t) {
            case OFFEN -> "tor_offen";
            case FREUNDE -> "tor_freunde";
            case ZU -> "tor_zu";
        };
    }

    /** Mira zückt den Stempel: neuer Name über ein kleines Eingabefenster. */
    private void umbenennen(Player p, Stadt s) {
        p.closeInventory();
        Eingabe.text(plugin, p, Component.text(T.t("Neuer Name für {0}", s.name())),
                Component.text(T.t("Mira zückt ihren Stempel. Der Name braucht 3 bis 20 Buchstaben; Leerzeichen und Bindestriche gehen auch.")),
                Component.text(T.t("Stadtname")), s.name(), 20,
                Component.text(T.t("Stempeln!")), Component.text(T.t("Doch nicht")), name -> {
                    if (!gruender(p, s)) return;
                    if (name.equals(s.name())) {
                        menue(p, s);
                        return;
                    }
                    if (!staedte.umbenennen(s, name)) {
                        beutel.klang(p, "ui.fehler");
                        p.sendMessage(Component.text(T.t("Der Name braucht 3 bis 20 Buchstaben (Leerzeichen und Bindestriche gehen auch)."), FEHLER));
                        menue(p, s);
                        return;
                    }
                    beutel.klang(p, "ui.bestaetigen");
                    p.sendMessage(Component.text(T.t("✿ Mira stempelt die Urkunde: Deine Stadt heißt jetzt {0}!", s.name()), AKZENT));
                    beschriften(s);
                    tafel.beschriften(s);
                    menue(p, s);
                });
    }

    /** Offen → nur Freunde → zu → offen. */
    private void torUmstellen(Player p, Stadt s) {
        Stadt.Tor neu = switch (s.tor()) {
            case OFFEN -> Stadt.Tor.FREUNDE;
            case FREUNDE -> Stadt.Tor.ZU;
            case ZU -> Stadt.Tor.OFFEN;
        };
        s.tor(neu);
        staedte.speichern();
        beutel.klang(p, "ui.auswahl");
        p.sendActionBar(Component.text(T.t("✿ Tor von {0}: {1}.", s.name(), neu.text()), AKZENT));
        beschriften(s);
        menue(p, s);
    }

    /** Freunde eintragen (alle, die gerade online sind) und austragen. */
    public void freunde(Player p, Stadt s) {
        if (!gruender(p, s)) {
            menue(p, s);
            return;
        }
        List<UUID> eingetragen = new ArrayList<>(s.freunde());
        Set<UUID> schon = new HashSet<>(eingetragen);
        List<Player> online = Bukkit.getOnlinePlayers().stream()
                .filter(o -> !o.getUniqueId().equals(s.besitzer()) && !schon.contains(o.getUniqueId()))
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .map(o -> (Player) o).toList();
        Liste l = Liste.von(Math.min(Liste.MIT_KOPF, eingetragen.size() + online.size()));
        Menue m = new Menue(l.reihen(), T.t("Freunde von {0}", s.name()), "mira");
        m.set(Liste.KOPF, items.icon("freunde", Component.text(T.t("Freundesliste"), AKZENT), List.of(
                Component.text(T.t("Freunde dürfen in {0} bauen und graben.", s.name()), SANFT),
                Component.text(T.t("Steht das Tor auf „Freunde“, dürfen nur sie zu Besuch."), SANFT))));
        int i = 0;
        for (UUID u : eingetragen) {
            if (i == l.anzahl()) break;
            OfflinePlayer o = Bukkit.getOfflinePlayer(u);
            String name = o.getName() == null ? "?" : o.getName();
            m.set(l.feld(i++), kopf(o, Component.text(name, GRUEN), List.of(Component.text(T.t("Ist eingetragen."), SANFT),
                    Component.text(T.t("Klick: austragen"), SANFT))), k -> freundUmschalten(p, s, u, name));
        }
        for (Player o : online) {
            if (i == l.anzahl()) break;
            String name = o.getName();
            m.set(l.feld(i++), kopf(o, Component.text(name, AKZENT), List.of(Component.text(T.t("Gerade online."), SANFT),
                    Component.text(T.t("Klick: auf die Freundesliste setzen"), GRUEN))), k -> freundUmschalten(p, s, o.getUniqueId(), name));
        }
        if (i == 0) {
            m.set(SYMBOL, Liste.HINWEIS, items.icon("unbekannt", Component.text(T.t("Gerade ist niemand sonst da."), SANFT), List.of(
                    Component.text(T.t("Wen du kennst, trägst du unten mit Namen ein."), SANFT))));
        }
        m.set(l.unten(), items.icon("pfeil_links", Component.text(T.t("Zum Rathaus"), SANFT), List.of()), k -> menue(p, s));
        m.set(l.unten() + 4, items.icon("knopf_nein", Component.text(T.t("Schließen"), SANFT), List.of()), k -> p.closeInventory());
        m.set(l.unten() + 8, items.symbol(Material.WRITABLE_BOOK, Component.text(T.t("Mit Namen eintragen"), AKZENT), List.of(
                Component.text(T.t("Auch wer gerade nicht da ist."), SANFT),
                Component.text(T.t("Klick: Namen eingeben"), GRUEN))), k -> freundEingeben(p, s));
        m.oeffnen(p);
        beutel.klang(p, "ui.seite");
    }

    /** Einen Namen eintippen: Wer schon einmal hier war, kommt auf die Liste (oder wieder herunter). */
    private void freundEingeben(Player p, Stadt s) {
        p.closeInventory();
        Eingabe.text(plugin, p, Component.text(T.t("Freundesliste")),
                Component.text(T.t("Mira schlägt die Freundesliste von {0} auf. Wie heißt die Person im Spiel?", s.name())),
                Component.text(T.t("Name")), "", 16, Component.text(T.t("Eintragen")), Component.text(T.t("Doch nicht")), name -> {
                    if (!gruender(p, s)) return;
                    OfflinePlayer o = name.isBlank() ? null : Bukkit.getOfflinePlayerIfCached(name);
                    if (o == null) {
                        beutel.klang(p, "ui.fehler");
                        p.sendMessage(Component.text(T.t("Mira findet niemanden, der {0} heißt. Die Person muss schon einmal hier gewesen sein.", name), FEHLER));
                        freunde(p, s);
                        return;
                    }
                    String wer = o.getName() == null ? name : o.getName();
                    if (o.getUniqueId().equals(s.besitzer())) {
                        p.sendMessage(Component.text(T.t("Die Gründer:in darf in {0} sowieso alles.", s.name()), SANFT));
                        freunde(p, s);
                    } else if (s.freunde().contains(o.getUniqueId())) {
                        p.sendMessage(Component.text(T.t("{0} steht schon auf der Liste.", wer), SANFT));
                        freunde(p, s);
                    } else {
                        freundUmschalten(p, s, o.getUniqueId(), wer);
                    }
                });
    }

    private ItemStack kopf(OfflinePlayer o, Component name, List<Component> lore) {
        ItemStack st = items.symbol(Material.PLAYER_HEAD, name, lore);
        st.editMeta(SkullMeta.class, meta -> {
            meta.setOwningPlayer(o);
            meta.displayName(name.decoration(TextDecoration.ITALIC, false)); // sonst stünde dort „Kopf von …“
        });
        return st;
    }

    private void freundUmschalten(Player p, Stadt s, UUID wer, String name) {
        if (!gruender(p, s)) return;
        boolean jetzt = s.freundUmschalten(wer);
        staedte.speichern();
        beutel.klang(p, "ui.auswahl");
        p.sendMessage(Component.text(jetzt ? T.t("✿ {0} steht jetzt auf deiner Freundesliste und darf in {1} bauen und graben.", name, s.name())
                : T.t("✿ {0} ist nicht mehr auf deiner Freundesliste.", name), AKZENT));
        Player f = Bukkit.getPlayer(wer);
        if (f != null && jetzt && !f.equals(p)) {
            f.sendMessage(Component.text(T.t("✿ Du stehst jetzt bei {0} auf der Freundesliste und darfst in {1} bauen und graben.", p.getName(), s.name()), AKZENT));
        }
        beschriften(s);
        freunde(p, s);
    }

    /** Wer hier wohnt, wie gut man sich kennt; die Gründer:in kann einen Umzug anregen. */
    public void nachbarn(Player p, Stadt s) {
        boolean darf = gruender(p, s);
        List<BewohnerService.Eintrag> liste = bewohner.eintraege(s, p);
        Menue m = new Menue(3, T.t("Nachbarn in {0}", s.name()), "mira");
        List<Component> kopf = new ArrayList<>();
        kopf.add(Component.text(liste.isEmpty() ? T.t("Noch wohnt hier niemand. Bald zieht jemand ein!")
                : T.t("{0} von {1} Grundstücken sind bewohnt.", liste.size(), StadtLayout.GRUNDSTUECKE), SANFT));
        if (darf && !liste.isEmpty()) {
            kopf.add(Component.text(T.t("Mira kann auch einen Umzug anregen."), SANFT));
        }
        if (liste.stream().anyMatch(BewohnerService.Eintrag::geburtstagGeheim)) {
            kopf.add(Component.text(T.t("Wann jemand Geburtstag hat, erfährst du beim Plaudern."), SANFT));
        }
        m.set(4, items.icon("haustuer", Component.text(T.t("Nachbarn"), AKZENT), kopf));
        int zeigen = Math.min(liste.size(), 7);
        for (int i = 0; i < zeigen; i++) {
            BewohnerService.Eintrag e = liste.get(i);
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text(e.beschreibung(), SANFT));
            lore.add(Component.text(Freundschaft.herzen(e.punkte()) + "  " + Freundschaft.name(e.punkte()), Geldbeutel.FARBE));
            if (!e.geburtstag().isEmpty()) lore.add(Component.text(e.geburtstag(), SANFT));
            if (e.packt()) lore.add(Component.text(T.t("Packt gerade die Kisten."), SANFT));
            else if (e.fragt()) lore.add(Component.text(T.t("Möchte mit dir über einen Umzug sprechen."), SANFT));
            else if (darf) lore.add(Component.text(T.t("Klick: Umzug anregen"), GRUEN));
            boolean klickbar = darf && !e.packt() && !e.fragt();
            m.set(9 + Menue.spalte(i, zeigen), items.gesicht(e.id(), Component.text(e.name(), AKZENT), lore), k -> {
                if (klickbar) umzugAnregen(p, s, e);
            });
        }
        m.set(18, items.icon("pfeil_links", Component.text(T.t("Zum Rathaus"), SANFT), List.of()), k -> menue(p, s));
        m.set(22, items.icon("knopf_nein", Component.text(T.t("Schließen"), SANFT), List.of()), k -> p.closeInventory());
        m.oeffnen(p);
        beutel.klang(p, "ui.seite");
    }

    /** Nachfrage, bevor Mira einem Nachbarn Wohnungsanzeigen hinlegt. */
    private void umzugAnregen(Player p, Stadt s, BewohnerService.Eintrag e) {
        Menue m = new Menue(3, T.t("Umzug anregen?"), "mira");
        m.set(SYMBOL, 13, items.gesicht(e.id(), Component.text(e.name(), AKZENT), List.of(
                Component.text(T.t("Mira legt {0} ein paar Wohnungsanzeigen hin.", e.name()), SANFT),
                Component.text(T.t("Beim nächsten Plausch fragt {0} dich, ob ein Umzug in Ordnung wäre.", e.name()), SANFT),
                Component.text(T.t("Dann kannst du immer noch Nein sagen."), SANFT))));
        m.set(11, items.icon("knopf_ok", Component.text(T.t("Ja, anregen"), GRUEN), List.of()), k -> {
            if (!gruender(p, s)) return;
            if (bewohner.umzugFragen(s, e.id())) {
                beutel.klang(p, "ui.bestaetigen");
                p.sendMessage(Component.text(T.t("✿ Mira legt {0} ein paar Wohnungsanzeigen in den Briefkasten. Beim nächsten Plausch spricht {0} dich darauf an.", e.name()), AKZENT));
            }
            nachbarn(p, s);
        });
        m.set(15, items.icon("knopf_nein", Component.text(T.t("Lieber nicht"), SANFT), List.of()), k -> nachbarn(p, s));
        m.oeffnen(p);
        beutel.klang(p, "ui.seite");
    }

    // ---- Chunks -------------------------------------------------------------------------------------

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
}
