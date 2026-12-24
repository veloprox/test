package dev.pfotenhain.gemeinde;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.gui.Liste;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.Beschriftung;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.Baumfaeller;
import dev.pfotenhain.stadt.Halt;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.stadt.Wiederaufbau;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import static dev.pfotenhain.gui.Feldart.SYMBOL;

/**
 * Stadtprojekte: Die Gründer:in holt sich an der Stadttafel ein Bauschild und steckt damit eine
 * Baustelle ab. An der Spendenkasse geben alle Eicheln dazu, Freunde und Gäste auch. Ist alles
 * bezahlt, baut Bruno über Nacht, und am nächsten Spieltag steht das Bauwerk samt Stiftertafel.
 * Baustellen lassen sich abbrechen (alle bekommen ihre Spende zurück), Bauwerke wieder abreißen.
 */
public final class ProjektService implements Listener, Runnable {

    static final TextColor AKZENT = TextColor.color(0xE07B39);
    static final TextColor SANFT = TextColor.color(0xC9A27E);
    static final TextColor FEHLER = TextColor.color(0xD0605A);
    static final TextColor GRUEN = TextColor.color(0x6FB04A);
    private static final TextColor HOLZ = TextColor.color(0x6A3A1A);
    private static final Particle.DustOptions PASST = new Particle.DustOptions(Color.fromRGB(0x6FB04A), 1.1f);
    private static final Particle.DustOptions PASST_NICHT = new Particle.DustOptions(Color.fromRGB(0xD0605A), 1.1f);
    private static final Particle.DustOptions BAUSTELLE = new Particle.DustOptions(Color.fromRGB(0xE0A84A), 0.9f);
    private static final long[] BETRAEGE = {100, 500, 1_000, 5_000, 10_000};
    private static final String[] RICHTUNG = {T.k("Süden"), T.k("Westen"), T.k("Norden"), T.k("Osten")};
    /** So weit reicht der Blick beim Abstecken. */
    private static final int WEITE = 48;

    private final Plugin plugin;
    private final Logger log;
    private final StadtService staedte;
    private final ItemFactory items;
    private final Geldbeutel beutel;
    private final SpielstandService staende;
    private final Supplier<LocalDate> spieltag;
    private final ProjektKatalog katalog;
    private final int hoechstens;
    private final NamespacedKey schildKey;
    private final Set<UUID> imBau = ConcurrentHashMap.newKeySet();
    /** Städte, deren Schilder seit dem Serverstart schon neu beschriftet sind. */
    private final Set<UUID> beschriftet = new HashSet<>();
    /** Geschützte Blöcke pro Stadt (Besitzer): Schlüssel → wozu sie gehören. */
    private final Map<UUID, Map<Long, String>> schutz = new HashMap<>();
    private BiConsumer<Player, Stadt> zurMappe = (p, s) -> { };
    private Consumer<Stadt> geaendert = s -> { };
    private Predicate<Block> moebelImWeg = b -> false;
    /** Wer beim Abstecken das Geisterbild sieht (Java-Spieler; Bedrock zeigt keine Anzeigen). */
    private Predicate<Player> mitGeisterbild = p -> false;
    private final Geisterbild geister;
    private long ticks;

    /** Ein Versuch, mit dem Bauschild abzustecken: wo, und wenn es nicht geht, warum. */
    record Versuch(Stadt stadt, Projekt projekt, Bauplatz.Ergebnis ergebnis, String fehler) {
    }

    public ProjektService(Plugin plugin, StadtService staedte, ItemFactory items, Geldbeutel beutel,
                          SpielstandService staende, Supplier<LocalDate> spieltag, ProjektKatalog katalog, int hoechstens) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.staedte = staedte;
        this.items = items;
        this.beutel = beutel;
        this.staende = staende;
        this.spieltag = spieltag;
        this.katalog = katalog;
        this.hoechstens = Math.max(1, hoechstens);
        this.schildKey = new NamespacedKey(plugin, "bauschild");
        this.geister = new Geisterbild(plugin);
    }

    /** Wer beim Abstecken das Bauwerk als Geisterbild sieht (sonst nur die Funken am Rand). */
    public void geisterbild(Predicate<Player> wer) {
        this.mitGeisterbild = wer == null ? p -> false : wer;
    }

    /** Beim Abschalten: alle Geisterbilder weg. */
    public void stop() {
        geister.alleWeg();
    }

    /** Baut Bruno gerade irgendwo ein Bauwerk? */
    public boolean arbeitet() {
        return !imBau.isEmpty();
    }

    /**
     * Wirft Projekte heraus, deren Blöcke Minecraft nicht kennt (Tippfehler in projekte.yml). Nur im
     * Hauptthread, wenn der Server läuft.
     */
    public static ProjektKatalog pruefen(ProjektKatalog k, Logger log) {
        Set<String> kaputt = new HashSet<>();
        for (Projekt p : k.alle()) {
            for (int v = 0; v < 4 && !kaputt.contains(p.id()); v++) {
                for (String id : p.plan().gedreht(v).palette().values()) {
                    try {
                        Bukkit.createBlockData(id);
                    } catch (IllegalArgumentException e) {
                        log.warning(T.t("projekte.yml: {0}: Minecraft kennt den Block \"{1}\" nicht, das Projekt fehlt deshalb.", p.id(), id));
                        kaputt.add(p.id());
                        break;
                    }
                }
            }
        }
        return k.ohne(kaputt);
    }

    public ProjektKatalog katalog() {
        return katalog;
    }

    /** Wohin "Zurück" in den Menüs führt (zur Stadtmappe). */
    public void zurMappe(BiConsumer<Player, Stadt> r) {
        this.zurMappe = r;
    }

    /** Wird aufgerufen, wenn sich Baustelle oder Bauwerke einer Stadt ändern (z. B. für die Tafel). */
    /** Steht an diesem Block ein Möbel (oder hängt eines daran)? Dann geht dort keine Baustelle hin. */
    public void moebelImWeg(Predicate<Block> p) {
        this.moebelImWeg = p;
    }

    /** Gehört der Block zu einem Bauwerk, zur Tafel oder zur Baustelle, auf der Bruno bald baut? */
    public boolean baustelleOderBauwerk(Block b) {
        return staedte.istStadtwelt(b.getWorld()) && (geschuetzt(b) != null || aufBaustelle(b));
    }

    public void beiAenderung(Consumer<Stadt> r) {
        this.geaendert = r;
    }

    // ---- Bauschild ----------------------------------------------------------------------------------

    /** Das Bauschild für ein Projekt: Rechtsklick auf den Boden steckt die Baustelle ab. */
    public ItemStack bauschild(Projekt pr) {
        ItemStack st = items.create("bauschild", 1);
        st.editMeta(m -> {
            schildText(pr).schreiben(m);
            m.getPersistentDataContainer().set(schildKey, PersistentDataType.STRING, pr.id());
        });
        return st;
    }

    private static Beschriftung schildText(Projekt pr) {
        return new Beschriftung(Component.text(T.t("Bauschild: {0}", pr.name())), List.of(
                plain(Component.text(T.t("Rechtsklick auf den Boden: Hier soll {0} hin.", pr.bestimmt()), SANFT)),
                plain(Component.text(T.t("Die Vorderseite zeigt dann zu dir."), SANFT)),
                plain(Component.text(T.t("Wegwerfen gibt das Schild an Bruno zurück."), NamedTextColor.GRAY))));
    }

    /** Name und Tooltip eines Bauschilds (leer bei allem anderen). */
    public Optional<Beschriftung> beschriftung(ItemStack st) {
        return schild(st).map(ProjektService::schildText);
    }

    private Optional<Projekt> schild(ItemStack st) {
        if (st == null || !items.is(st, "bauschild")) return Optional.empty();
        return katalog.projekt(st.getPersistentDataContainer().get(schildKey, PersistentDataType.STRING));
    }

    /** Gibt der Gründer:in das Bauschild (ein altes wird ersetzt). */
    public void schildGeben(Player p, Stadt s, Projekt pr) {
        if (s.gemeinde().baustelle().isPresent()) {
            fehler(p, T.t("In {0} gibt es schon eine Baustelle. Erst wenn sie fertig ist, geht die nächste.", s.name()));
            return;
        }
        if (s.gemeinde().bauwerke().size() >= hoechstens) {
            fehler(p, T.t("In {0} stehen schon {1} Bauwerke. Mehr passen nicht hinein.", s.name(), hoechstens));
            return;
        }
        schilderWeg(p);
        Map<Integer, ItemStack> rest = p.getInventory().addItem(bauschild(pr));
        if (!rest.isEmpty()) {
            fehler(p, T.t("Dein Inventar ist voll. Mach einen Platz frei, dann gibt Bruno dir das Bauschild."));
            return;
        }
        p.closeInventory();
        beutel.klang(p, "jingle.gegenstand");
        p.sendMessage(Component.text(T.t("✿ Bruno gibt dir ein Bauschild für {0}.", pr.mitArtikelAkk()), AKZENT));
        p.sendMessage(Component.text(T.t("  Nimm es in die Hand und zeig auf eine freie Stelle: grün heißt, es passt. Rechtsklick steckt ab."), SANFT));
        if (pr.platz() == Projekt.Platz.BRUECKE) {
            p.sendMessage(Component.text(T.t("  Stell dich für eine Brücke ans Ufer und zeig auf den Boden direkt am Wasser."), SANFT));
        }
    }

    private void schilderWeg(Player p) {
        ItemStack[] inhalt = p.getInventory().getContents();
        for (int i = 0; i < inhalt.length; i++) {
            if (schild(inhalt[i]).isPresent() || items.is(inhalt[i], "bauschild")) p.getInventory().setItem(i, null);
        }
    }

    /** Blickrichtung → Drehung: Wer nach Norden schaut, sieht die Vorderseite (0). */
    static int drehung(float yaw) {
        int richtung = Math.floorMod(Math.round(yaw / 90f), 4); // 0 Süden, 1 Westen, 2 Norden, 3 Osten
        return (richtung + 2) % 4;
    }

    /** Wohin die Vorderseite nach dieser Drehung zeigt. */
    static String vorne(int drehung) {
        return T.t(RICHTUNG[Math.floorMod(drehung, 4)]);
    }

    private Versuch versuch(Player p, Projekt pr) {
        Block ziel = p.getTargetBlockExact(WEITE, FluidCollisionMode.NEVER);
        if (ziel == null) return new Versuch(null, pr, null, T.t("Zeig auf eine Stelle am Boden."));
        Optional<StadtService.Lage> lage = staedte.lage(ziel.getLocation());
        if (lage.isEmpty() || lage.get().stadt() == null || !lage.get().imBereich()) {
            return new Versuch(null, pr, null, T.t("Abstecken geht nur in deiner Stadt."));
        }
        Stadt s = lage.get().stadt();
        if (!s.besitzer().equals(p.getUniqueId()) && !staedte.baumodus(p)) {
            return new Versuch(s, pr, null, T.t("Abstecken darf nur {0}, die Gründer:in dieser Stadt.", s.besitzerName()));
        }
        if (s.gemeinde().baustelle().isPresent()) {
            return new Versuch(s, pr, null, T.t("In {0} gibt es schon eine Baustelle.", s.name()));
        }
        Bauplatz.Ergebnis e = Bauplatz.suchen(lage.get().layout(), pr, lage.get().x(), lage.get().z(),
                drehung(p.getLocation().getYaw()), belegt(s));
        if (!e.ok()) return new Versuch(s, pr, e, e.grund().text());
        String welt = weltFrei(s, lage.get().layout(), pr, e);
        return new Versuch(s, pr, e, welt);
    }

    /** Steht in der Welt etwas im Weg? null = alles frei. */
    private String weltFrei(Stadt s, StadtLayout l, Projekt pr, Bauplatz.Ergebnis e) {
        World w = staedte.welt();
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        Bauplan g = e.plan();
        for (int[] c : g.zellen()) {
            int rx = e.x() + c[0];
            int rz = e.z() + c[2];
            int wx = mx + rx;
            int wz = mz + rz;
            if (!w.isChunkLoaded(wx >> 4, wz >> 4)) return T.t("Komm etwas näher heran.");
            Block b = w.getBlockAt(wx, e.y() + c[1], wz);
            if (b.getState(false) instanceof TileState) return T.t("Da steht etwas im Weg.");
            if (moebelImWeg.test(b)) return T.t("Da steht ein Möbelstück im Weg.");
            if (c[1] == 0) {
                boolean fluss = l.feld(rx, rz) == StadtLayout.Feld.FLUSS;
                if (!fluss && !b.getType().isSolid()) return T.t("Der Boden ist dort nicht eben.");
                if (fluss && !frei(b) && b.getType() != Material.WATER) return T.t("Da steht etwas im Weg.");
            } else if (!frei(b)) {
                return Tag.LOGS.isTagged(b.getType()) || Tag.SAPLINGS.isTagged(b.getType())
                        ? T.t("Da steht ein Baum im Weg.") : T.t("Da steht etwas im Weg.");
            }
        }
        return null;
    }

    /** Was in neuen Städten am Boden wächst und nicht ohnehin zu den ersetzbaren Blöcken zählt. */
    private static final java.util.Set<Material> BODENPFLANZEN = java.util.EnumSet.of(Material.LEAF_LITTER, Material.BUSH,
            Material.FIREFLY_BUSH, Material.BROWN_MUSHROOM, Material.RED_MUSHROOM, Material.SHORT_DRY_GRASS,
            Material.TALL_DRY_GRASS, Material.PINK_PETALS, Material.WILDFLOWERS);

    /** Darf Bruno hier einfach drüberbauen? Luft, Gras, Blumen, Laubstreu, Pilze, Schnee und Laub von Bäumen. */
    static boolean frei(Block b) {
        Material t = b.getType();
        if (t.isAir() || Tag.REPLACEABLE.isTagged(t) || Tag.SMALL_FLOWERS.isTagged(t) || t == Material.SNOW) return true;
        if (BODENPFLANZEN.contains(t)) return true;
        if (Tag.FLOWERS.isTagged(t) && !Tag.LEAVES.isTagged(t)) return true;
        return b.getBlockData() instanceof Leaves leaves && !leaves.isPersistent();
    }

    /**
     * Grundflächen aller Bauwerke, der Baustelle, der Tafel und des Rathauses mit dem Platz vor seiner
     * Tür [x1, z1, x2, z2] (relativ zur Stadtmitte).
     */
    public List<int[]> belegt(Stadt s) {
        List<int[]> out = new ArrayList<>();
        for (Bauwerk b : s.gemeinde().bauwerke()) {
            katalog.projekt(b.projekt()).ifPresent(p -> out.add(Bauplatz.flaeche(b, p)));
        }
        int[] t = s.gemeinde().tafel();
        if (t != null) out.add(Tafel.flaeche(t));
        int[] r = s.gemeinde().rathaus();
        if (r != null) out.addAll(Rathaus.belegung(r));
        return out;
    }

    /**
     * Wie {@link #belegt}, dazu Rathaus und Tafel an dem Platz, den sie laut Stadtplan bekommen werden,
     * solange sie noch nicht stehen. So kommt ihnen die Obstwiese einer neuen Stadt nicht zuvor.
     */
    public List<int[]> belegtUndGeplant(Stadt s) {
        List<int[]> out = new ArrayList<>(belegt(s));
        StadtLayout l = staedte.layout(s);
        if (s.gemeinde().rathaus() == null) {
            int[] r = Rathaus.suchen(l, out);
            if (r != null) out.addAll(Rathaus.belegung(r));
        }
        if (s.gemeinde().tafel() == null) {
            for (int[] k : Tafel.kandidaten(l)) {
                if (Tafel.passt(l, k, out)) {
                    out.add(Tafel.flaeche(k));
                    break;
                }
            }
        }
        return out;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSchild(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.RIGHT_CLICK_AIR) return;
        Optional<Projekt> pr = schild(e.getItem());
        if (pr.isEmpty()) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!staedte.istStadtwelt(p.getWorld())) {
            fehler(p, T.t("Mit dem Bauschild steckst du in deiner Stadt eine Baustelle ab."));
            return;
        }
        Versuch v = versuch(p, pr.get());
        if (v.fehler() != null) {
            p.sendActionBar(Component.text(v.fehler(), FEHLER));
            beutel.klang(p, "ui.fehler");
            return;
        }
        bestaetigen(p, v);
    }

    @EventHandler(ignoreCancelled = true)
    public void onWegwerfen(PlayerDropItemEvent e) {
        if (!items.is(e.getItemDrop().getItemStack(), "bauschild")) return;
        e.getItemDrop().remove();
        e.getPlayer().sendActionBar(Component.text(T.t("Das Bauschild ist wieder bei Bruno."), SANFT));
    }

    private void bestaetigen(Player p, Versuch v) {
        Projekt pr = v.projekt();
        Stadt s = v.stadt();
        long preis = Charta.preis(pr.preis(), s.gemeinde().regel(spieltag.get()));
        Bauplatz.Ergebnis e = v.ergebnis();
        Menue m = new Menue(3, T.t("{0} abstecken?", pr.name()), "bruno");
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(T.t("Preis: {0}", Eicheln.text(preis)), Geldbeutel.FARBE));
        if (preis < pr.preis()) lore.add(Component.text(T.t("(mit „Fleißige Hände“ {0} % weniger)", Charta.RABATT), SANFT));
        lore.add(Component.text(T.t("Größe: {0} × {1} Blöcke", e.plan().breite(), e.plan().tiefe()), SANFT));
        lore.add(Component.text(T.t("Vorderseite nach {0}", vorne(e.drehung())), SANFT));
        lore.add(Component.text(T.t("Gespendet wird an der Spendenkasse."), SANFT));
        m.set(SYMBOL, 13, symbol(pr, Component.text(pr.name(), AKZENT), lore));
        m.set(11, items.icon("knopf_ok", Component.text(T.t("Ja, hier abstecken!"), GRUEN), List.of()), k -> {
            p.closeInventory();
            abstecken(p, v);
        });
        m.set(15, items.icon("knopf_nein", Component.text(T.t("Lieber woanders"), SANFT), List.of()), k -> p.closeInventory());
        m.oeffnen(p);
    }

    private void abstecken(Player p, Versuch v) {
        Stadt s = v.stadt();
        Projekt pr = v.projekt();
        Gemeinde g = s.gemeinde();
        if (g.baustelle().isPresent()) {
            fehler(p, T.t("In {0} gibt es inzwischen schon eine Baustelle.", s.name()));
            return;
        }
        if (schild(p.getInventory().getItemInMainHand()).filter(x -> x.id().equals(pr.id())).isEmpty()) return;
        LocalDate heute = spieltag.get();
        Bauplatz.Ergebnis e = v.ergebnis();
        long preis = Charta.preis(pr.preis(), g.regel(heute));
        Bauwerk b = Bauwerk.baustelle(g.naechsteNr(), pr.id(), e.x(), e.y(), e.z(), e.drehung(), preis, heute);
        g.setzen(b);
        staedte.speichern();
        p.getInventory().setItemInMainHand(null);
        baustelleAufstellen(s, b, pr);
        schutz.remove(s.besitzer());
        geaendert.accept(s);
        beutel.klang(p, "jingle.ausbau");
        p.sendMessage(Component.text(T.t("✿ Abgesteckt! Bruno hat einen Bauzaun und eine Spendenkasse aufgestellt."), AKZENT));
        p.sendMessage(Component.text(T.t("  Für {0} fehlen {1}. Alle, die {2} besuchen dürfen, können an der Kasse etwas dazugeben.", pr.bestimmtAkk(), Eicheln.text(preis), s.name()), SANFT));
    }

    // ---- Baustelle in der Welt -----------------------------------------------------------------------

    /** Wo die Spendenkasse steht: {x, y, z} in der Welt (das Fass; das Schild steht darauf). */
    int[] kasse(Stadt s, Bauwerk b, Projekt pr) {
        int[] a = Bauplan.drehen(pr.anker()[0], pr.anker()[1], pr.plan().breite(), pr.plan().tiefe(), b.drehung());
        return new int[]{s.zelle().mitteX() + b.x() + a[0], b.y() + 1, s.zelle().mitteZ() + b.z() + a[1]};
    }

    /** Die Ecken des Bauzauns (nur bei Bauwerken ab 3 × 3), als {x, z} in der Welt. */
    private List<int[]> zaunEcken(Stadt s, Bauwerk b, Projekt pr) {
        Bauplan g = pr.plan().gedreht(b.drehung());
        List<int[]> out = new ArrayList<>();
        if (g.breite() < 3 || g.tiefe() < 3) return out;
        int x0 = s.zelle().mitteX() + b.x();
        int z0 = s.zelle().mitteZ() + b.z();
        out.add(new int[]{x0, z0});
        out.add(new int[]{x0 + g.breite() - 1, z0});
        out.add(new int[]{x0, z0 + g.tiefe() - 1});
        out.add(new int[]{x0 + g.breite() - 1, z0 + g.tiefe() - 1});
        return out;
    }

    private void baustelleAufstellen(Stadt s, Bauwerk b, Projekt pr) {
        chunks(s, Bauplatz.flaeche(b, pr)).thenAccept(geladen -> {
            World w = staedte.welt();
            int[] k = kasse(s, b, pr);
            Block fass = w.getBlockAt(k[0], k[1], k[2]);
            if (frei(fass)) {
                fass.setBlockData(Bukkit.createBlockData("minecraft:barrel[facing=up]"), false);
                Halt.nachbessern(fass);
            }
            Block oben = fass.getRelative(BlockFace.UP);
            if (frei(oben)) {
                oben.setBlockData(Bukkit.createBlockData("minecraft:spruce_sign[rotation=" + (4 * b.drehung()) % 16 + "]"), false);
            }
            for (int[] ecke : zaunEcken(s, b, pr)) {
                for (int y = 1; y <= 2; y++) {
                    Block z = w.getBlockAt(ecke[0], b.y() + y, ecke[1]);
                    if (!z.getType().isAir()) break;
                    z.setBlockData(Bukkit.createBlockData("minecraft:scaffolding[bottom=false,distance=0]"), false);
                }
            }
            kasseBeschriften(s, b, pr);
        });
    }

    /** Räumt Kasse, Schild und Bauzaun weg. Nur im Hauptthread mit geladenen Chunks. */
    private void baustelleAbbauen(Stadt s, Bauwerk b, Projekt pr) {
        World w = staedte.welt();
        int[] k = kasse(s, b, pr);
        Block fass = w.getBlockAt(k[0], k[1], k[2]);
        Block oben = fass.getRelative(BlockFace.UP);
        if (Tag.STANDING_SIGNS.isTagged(oben.getType())) oben.setType(Material.AIR, false);
        if (fass.getType() == Material.BARREL) fass.setType(Material.AIR, false);
        for (int[] ecke : zaunEcken(s, b, pr)) {
            for (int y = 1; y <= 2; y++) {
                Block z = w.getBlockAt(ecke[0], b.y() + y, ecke[1]);
                if (z.getType() == Material.SCAFFOLDING) z.setType(Material.AIR, false);
            }
        }
    }

    /** Schreibt den Stand auf das Schild der Spendenkasse (wenn der Chunk geladen ist). */
    void kasseBeschriften(Stadt s, Bauwerk b, Projekt pr) {
        World w = staedte.welt();
        int[] k = kasse(s, b, pr);
        if (w == null || !w.isChunkLoaded(k[0] >> 4, k[2] >> 4)) return;
        if (!(w.getBlockAt(k[0], k[1] + 1, k[2]).getState() instanceof Sign sign)) return;
        boolean bezahlt = b.status() != Bauwerk.Status.BAUSTELLE;
        dev.pfotenhain.stadt.Schild.schreiben(sign,
                Component.text(T.t("Spendenkasse"), dev.pfotenhain.stadt.Schild.TITEL),
                Component.text(pr.name(), dev.pfotenhain.stadt.Schild.TEXT),
                Component.text(Eicheln.format(b.gespendet()) + " / " + Eicheln.format(b.preis()), dev.pfotenhain.stadt.Schild.TEXT),
                Component.text(bezahlt ? T.t("Bezahlt! Danke!") : T.t("Klick: spenden"), dev.pfotenhain.stadt.Schild.LEISE));
    }

    /** Lädt alle Chunks einer Fläche [x1, z1, x2, z2] (relativ) plus Rand; fertig im Hauptthread. */
    private CompletableFuture<List<Chunk>> chunks(Stadt s, int[] f) {
        World w = staedte.welt();
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        Set<Long> schluessel = new HashSet<>();
        for (int x = f[0] - 1; x <= f[2] + 1 + 15; x += 16) {
            for (int z = f[1] - 1; z <= f[3] + 1 + 15; z += 16) {
                int cx = (mx + Math.min(x, f[2] + 1)) >> 4;
                int cz = (mz + Math.min(z, f[3] + 1)) >> 4;
                schluessel.add(((long) cx << 32) | (cz & 0xFFFFFFFFL));
            }
        }
        List<CompletableFuture<Chunk>> laden = new ArrayList<>();
        for (long k : schluessel) laden.add(w.getChunkAtAsync((int) (k >> 32), (int) k, true));
        return CompletableFuture.allOf(laden.toArray(CompletableFuture[]::new))
                .thenApplyAsync(v -> laden.stream().map(CompletableFuture::join).toList(),
                        Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    // ---- Spenden ------------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.NORMAL)
    public void onKasse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null || (b.getType() != Material.BARREL && !Tag.STANDING_SIGNS.isTagged(b.getType()))) return;
        if (!staedte.istStadtwelt(b.getWorld()) || schild(e.getItem()).isPresent()) return;
        Optional<Stadt> st = staedte.stadtBei(b.getLocation());
        if (st.isEmpty()) return;
        Stadt s = st.get();
        Optional<Bauwerk> baustelle = s.gemeinde().baustelle();
        if (baustelle.isEmpty()) return;
        Projekt pr = katalog.projekt(baustelle.get().projekt()).orElse(null);
        if (pr == null) return;
        int[] k = kasse(s, baustelle.get(), pr);
        if (b.getX() != k[0] || b.getZ() != k[2] || (b.getY() != k[1] && b.getY() != k[1] + 1)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) spendenMenue(p, s);
        });
    }

    /** Ist das die Spendenkasse einer Baustelle (Fass oder Schild)? Gäste dürfen sie anklicken. */
    public boolean istKasse(Block b) {
        if (b.getType() != Material.BARREL && !Tag.STANDING_SIGNS.isTagged(b.getType())) return false;
        Optional<Stadt> st = staedte.stadtBei(b.getLocation());
        if (st.isEmpty()) return false;
        Optional<Bauwerk> baustelle = st.get().gemeinde().baustelle();
        if (baustelle.isEmpty()) return false;
        Optional<Projekt> pr = katalog.projekt(baustelle.get().projekt());
        if (pr.isEmpty()) return false;
        int[] k = kasse(st.get(), baustelle.get(), pr.get());
        return b.getX() == k[0] && b.getZ() == k[2] && (b.getY() == k[1] || b.getY() == k[1] + 1);
    }

    /** Das Spendenmenü der Baustelle einer Stadt. */
    public void spendenMenue(Player p, Stadt s) {
        Optional<Bauwerk> ob = s.gemeinde().baustelle();
        if (ob.isEmpty()) {
            p.closeInventory();
            p.sendActionBar(Component.text(T.t("In {0} gibt es gerade keine Baustelle.", s.name()), SANFT));
            return;
        }
        Bauwerk b = ob.get();
        Projekt pr = katalog.projekt(b.projekt()).orElse(null);
        if (pr == null) return;
        Menue m = new Menue(3, T.t("Spendenkasse: {0}", pr.name()), "bruno");
        m.set(SYMBOL, 4, symbol(pr, Component.text(pr.name(), AKZENT), stand(b, p.getUniqueId())));
        if (b.status() == Bauwerk.Status.BAUSTELLE) {
            long fehlt = b.fehlt();
            long beutelStand = beutel.stand(p);
            int slot = 10;
            for (long betrag : BETRAEGE) {
                if (betrag >= fehlt) break;
                m.set(slot++, spendenKnopf(betrag, beutelStand), k -> spenden(p, s, b.nr(), betrag));
            }
            m.set(16, items.icon("eichelbeutel", Component.text(T.t("Den Rest: {0}", Eicheln.text(fehlt)), Geldbeutel.FARBE),
                    List.of(Component.text(T.t("Dann ist alles bezahlt!"), SANFT),
                            Component.text(T.t("Im Beutel: {0}", Eicheln.text(beutelStand)), SANFT))), k -> spenden(p, s, b.nr(), fehlt));
        } else {
            m.set(13, items.icon("knopf_ok", Component.text(T.t("Alles bezahlt!"), GRUEN),
                    List.of(Component.text(T.t("Bruno baut heute Nacht."), SANFT))));
        }
        m.set(18, items.icon("pfeil_links", Component.text(T.t("Zur Stadtmappe"), SANFT), List.of()), k -> zurMappe.accept(p, s));
        m.set(22, items.icon("knopf_nein", Component.text(T.t("Schließen"), SANFT), List.of()), k -> p.closeInventory());
        m.oeffnen(p);
    }

    private ItemStack spendenKnopf(long betrag, long beutelStand) {
        return items.icon(Eicheln.symbol(betrag), Component.text("+ " + Eicheln.text(betrag), Geldbeutel.FARBE),
                List.of(Component.text(T.t("Im Beutel: {0}", Eicheln.text(beutelStand)), SANFT)));
    }

    private List<Component> stand(Bauwerk b, UUID wer) {
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(T.t("{0} von {1} gespendet", Eicheln.format(b.gespendet()), Eicheln.text(b.preis())), Geldbeutel.FARBE));
        lore.add(Component.text(balken(b.gespendet(), b.preis()), GRUEN));
        if (b.fehlt() > 0) lore.add(Component.text(T.t("Es fehlen noch {0}.", Eicheln.text(b.fehlt())), SANFT));
        int anzahl = b.spenden().size();
        lore.add(Component.text(anzahl == 0 ? T.t("Noch hat niemand gespendet.") : anzahl == 1 ? T.t("1 Spender:in") : T.t("{0} Spender:innen", anzahl), SANFT));
        long eigene = b.spenden().stream().filter(sp -> sp.wer().equals(wer)).mapToLong(Bauwerk.Spende::betrag).sum();
        if (eigene > 0) lore.add(Component.text(T.t("Von dir: {0}. Danke!", Eicheln.text(eigene)), SANFT));
        return lore;
    }

    /** "■■■■□□□□□□" für den Fortschritt. */
    static String balken(long wert, long ziel) {
        int voll = ziel <= 0 ? 10 : (int) Math.min(10, wert * 10 / ziel);
        return "■".repeat(voll) + "□".repeat(10 - voll);
    }

    private void spenden(Player p, Stadt s, int nr, long betrag) {
        Gemeinde g = s.gemeinde();
        Optional<Bauwerk> ob = g.bauwerk(nr);
        if (ob.isEmpty() || ob.get().status() != Bauwerk.Status.BAUSTELLE) {
            spendenMenue(p, s);
            return;
        }
        Bauwerk b = ob.get();
        Projekt pr = katalog.projekt(b.projekt()).orElse(null);
        long echt = Math.min(betrag, b.fehlt());
        if (pr == null || echt <= 0) return;
        if (!beutel.bezahlen(p, echt)) {
            p.sendActionBar(Component.text(T.t("Dafür reichen deine Eicheln nicht."), FEHLER));
            return;
        }
        Bauwerk neu = b.mitSpende(p.getUniqueId(), p.getName(), echt, spieltag.get());
        g.setzen(neu);
        staedte.speichern();
        kasseBeschriften(s, neu, pr);
        geaendert.accept(s);
        if (neu.status() == Bauwerk.Status.BEZAHLT) {
            p.closeInventory();
            bezahlt(s, neu, pr);
        } else {
            spendenMenue(p, s);
        }
    }

    private void bezahlt(Stadt s, Bauwerk b, Projekt pr) {
        Component text = Component.text(T.t("✿ {0} für {1} ist bezahlt! Bruno baut heute Nacht, morgen steht {2}.", capitalize(pr.bestimmt()), s.name(),
                T.de(pr.genus() == dev.pfotenhain.item.Genus.F ? "sie" : pr.genus() == dev.pfotenhain.item.Genus.N ? "es" : "er", "it")), AKZENT);
        Set<UUID> gesagt = new HashSet<>();
        for (Bauwerk.Spende sp : b.spenden()) {
            Player q = Bukkit.getPlayer(sp.wer());
            if (q != null && gesagt.add(q.getUniqueId())) {
                q.sendMessage(text);
                beutel.klang(q, "jingle.erfolg");
            }
        }
        Player besitzer = Bukkit.getPlayer(s.besitzer());
        if (besitzer != null && gesagt.add(besitzer.getUniqueId())) {
            besitzer.sendMessage(text);
            beutel.klang(besitzer, "jingle.erfolg");
        }
    }

    // ---- Bruno baut ---------------------------------------------------------------------------------

    /** Alle paar Ticks: Vorschau fürs Bauschild, Baustellen markieren, fällige Bauwerke bauen. */
    @Override
    public void run() {
        World w = staedte.welt();
        if (w == null || !staedte.aktiv()) return;
        ticks += 4;
        Set<UUID> mitBild = new HashSet<>();
        for (Player p : w.getPlayers()) {
            Optional<Projekt> pr = schild(p.getInventory().getItemInMainHand());
            if (pr.isPresent() && vorschau(p, pr.get())) mitBild.add(p.getUniqueId());
        }
        geister.nurFuer(mitBild);
        if (ticks % 40 == 0) baustellenZeigen(w);
        if (ticks % 200 == 0) faelligeBauen();
    }

    /** @return ob der Spieler ein Geisterbild sieht */
    private boolean vorschau(Player p, Projekt pr) {
        Versuch v = versuch(p, pr);
        if (v.ergebnis() == null) {
            if (ticks % 20 == 0) p.sendActionBar(Component.text(v.fehler(), FEHLER));
            return false;
        }
        Bauplatz.Ergebnis e = v.ergebnis();
        Stadt s = v.stadt();
        boolean ok = v.fehler() == null;
        int y = ok ? e.y() : staedte.layout(s).oberflaeche(Math.max(-StadtLayout.R, Math.min(StadtLayout.R - 1, e.x())),
                Math.max(-StadtLayout.R, Math.min(StadtLayout.R - 1, e.z())));
        umriss(p, s, e.flaeche(), y + 1.15, ok ? PASST : PASST_NICHT);
        if (ticks % 8 == 0) {
            p.sendActionBar(ok
                    ? Component.text(T.t("Rechtsklick: {0} hier abstecken · Vorderseite nach {1}", pr.name(), vorne(e.drehung())), GRUEN)
                    : Component.text(v.fehler(), FEHLER));
        }
        if (!mitGeisterbild.test(p)) return false;
        // die unterste Schicht liegt auf Bodenhöhe, wie beim Bauen
        geister.zeigen(p, pr.id(), e.drehung(), e.plan(), staedte.welt(), s.zelle().mitteX() + e.x(), y,
                s.zelle().mitteZ() + e.z(), ok);
        return true;
    }

    /** Partikel an den Rändern einer Fläche [x1, z1, x2, z2] (relativ), nur für einen Spieler. */
    private void umriss(Player p, Stadt s, int[] f, double y, Particle.DustOptions farbe) {
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        for (int x = f[0]; x <= f[2]; x++) {
            for (int z = f[1]; z <= f[3]; z++) {
                if (x != f[0] && x != f[2] && z != f[1] && z != f[3]) continue;
                p.spawnParticle(Particle.DUST, mx + x + 0.5, y, mz + z + 0.5, 1, 0.15, 0, 0.15, 0, farbe);
            }
        }
    }

    private void baustellenZeigen(World w) {
        for (Player p : w.getPlayers()) {
            Optional<Stadt> st = staedte.stadtBei(p.getLocation());
            if (st.isEmpty()) continue;
            Stadt s = st.get();
            Optional<Bauwerk> b = s.gemeinde().baustelle();
            if (b.isEmpty()) continue;
            Optional<Projekt> pr = katalog.projekt(b.get().projekt());
            if (pr.isEmpty()) continue;
            int[] k = kasse(s, b.get(), pr.get());
            if (p.getLocation().distanceSquared(new Location(w, k[0], k[1], k[2])) > 40 * 40) continue;
            umriss(p, s, Bauplatz.flaeche(b.get(), pr.get()), b.get().y() + 1.1, BAUSTELLE);
        }
    }

    private void faelligeBauen() {
        LocalDate heute = spieltag.get();
        for (Stadt s : staedte.alle()) {
            Optional<Bauwerk> b = s.gemeinde().baustelle();
            if (b.isEmpty() || !b.get().faellig(heute) || imBau.contains(s.besitzer())) continue;
            errichten(s, b.get().nr());
            return;
        }
    }

    /**
     * Bruno baut: Baustelle abräumen, Bauwerk setzen, Stiftertafel und Wegweiser beschriften. Admins
     * können damit auch eine unbezahlte Baustelle sofort fertig bauen.
     */
    public CompletableFuture<Boolean> errichten(Stadt s, int nr) {
        Optional<Bauwerk> ob = s.gemeinde().bauwerk(nr);
        if (ob.isEmpty() || ob.get().status() == Bauwerk.Status.FERTIG) return CompletableFuture.completedFuture(false);
        Bauwerk b = ob.get();
        Optional<Projekt> opr = katalog.projekt(b.projekt());
        if (opr.isEmpty()) {
            log.warning(T.t("Stadt {0}: Das Projekt \"{1}\" gibt es in projekte.yml nicht mehr. Die Baustelle wird aufgelöst, alle bekommen ihre Spende zurück.", s.name(), b.projekt()));
            aufloesen(s, b, null);
            return CompletableFuture.completedFuture(false);
        }
        Projekt pr = opr.get();
        if (!imBau.add(s.besitzer())) return CompletableFuture.completedFuture(false);
        return chunks(s, Bauplatz.flaeche(b, pr)).thenApply(geladen -> {
            geladen.forEach(c -> c.addPluginChunkTicket(plugin));
            try {
                World w = staedte.welt();
                LocalDate heute = spieltag.get();
                baustelleAbbauen(s, b, pr);
                Bauplan g = pr.plan().gedreht(b.drehung());
                int x0 = s.zelle().mitteX() + b.x();
                int z0 = s.zelle().mitteZ() + b.z();
                g.bauen(w, x0, b.y(), z0, Map.of());
                wasserAnstossen(w, g, x0, b.y(), z0);
                Bauwerk fertig = b.gebaut(heute);
                beschriften(s, fertig, pr);
                Gemeinde gem = s.gemeinde();
                gem.setzen(fertig);
                Player besitzer = Bukkit.getPlayer(s.besitzer());
                boolean da = besitzer != null && staedte.istStadtwelt(besitzer.getWorld());
                gem.neuigkeit(da ? 0 : fertig.nr());
                staedte.speichern();
                staedte.weltSichern();
                schutz.remove(s.besitzer());
                geaendert.accept(s);
                if (da) melden(besitzer, s, pr);
                for (Bauwerk.Spende sp : fertig.spenden()) {
                    Player q = Bukkit.getPlayer(sp.wer());
                    if (q != null && !q.getUniqueId().equals(s.besitzer())) {
                        q.sendMessage(Component.text(T.t("✿ {0} in {1} steht jetzt. Danke für deine Spende!", capitalize(pr.bestimmt()), s.name()), AKZENT));
                    }
                }
                return true;
            } catch (RuntimeException ex) {
                log.log(Level.SEVERE, T.t("Das Bauwerk {0} in {1} ließ sich nicht bauen", pr.id(), s.name()), ex);
                return false;
            } finally {
                geladen.forEach(c -> c.removePluginChunkTicket(plugin));
                imBau.remove(s.besitzer());
            }
        });
    }

    /** Wasser aus dem Plan neu setzen, damit es fließt (Springbrunnen). */
    private static void wasserAnstossen(World w, Bauplan g, int x0, int y0, int z0) {
        for (int[] c : g.zellen()) {
            char z = g.zeichen(c);
            if (z == '.' || !g.block(z, Map.of()).startsWith("minecraft:water")) continue;
            Block b = w.getBlockAt(x0 + c[0], y0 + c[1], z0 + c[2]);
            BlockData wasser = b.getBlockData();
            b.setType(Material.AIR, false);
            b.setBlockData(wasser, true);
        }
    }

    /** Stiftertafel und Wegweiser eines fertigen Bauwerks beschriften. Nur mit geladenen Chunks. */
    void beschriften(Stadt s, Bauwerk b, Projekt pr) {
        World w = staedte.welt();
        Bauplan g = pr.plan().gedreht(b.drehung());
        int x0 = s.zelle().mitteX() + b.x();
        int z0 = s.zelle().mitteZ() + b.z();
        StadtLayout l = staedte.layout(s);
        for (int[] c : g.zellen()) {
            char z = g.zeichen(c);
            if (z == '.' || !g.block(z, Map.of()).contains("_sign")) continue;
            Block blk = w.getBlockAt(x0 + c[0], b.y() + c[1], z0 + c[2]);
            if (!(blk.getState() instanceof Sign sign)) continue;
            List<String> zeilen = z == ProjektKatalog.STIFTERTAFEL ? stifter(s, b)
                    : wegweiser(l, b.x() + c[0], b.z() + c[2], richtung(blk.getBlockData()), s);
            dev.pfotenhain.stadt.Schild.schreiben(sign, zeilen);
        }
    }

    /** Die Zeilen der Stiftertafel: die drei größten Spender:innen, bei mehr ein "und N weitere". */
    static List<String> stifter(Stadt s, Bauwerk b) {
        List<Bauwerk.Spende> spender = b.spenderNachBetrag();
        List<String> z = new ArrayList<>();
        z.add(T.t("✿ Gestiftet von"));
        if (spender.isEmpty()) {
            z.add(T.t("allen aus"));
            z.add(s.name());
        } else if (spender.size() <= 3) {
            spender.forEach(sp -> z.add(sp.name()));
        } else {
            z.add(spender.get(0).name());
            z.add(spender.get(1).name());
            z.add(T.t("und {0} weiteren", (spender.size() - 2)));
        }
        return z;
    }

    /** Blickrichtung eines Schilds (wohin seine Vorderseite zeigt) als {dx, dz}. */
    private static int[] richtung(BlockData d) {
        BlockFace f = BlockFace.SOUTH;
        if (d instanceof WallSign ws) f = ws.getFacing();
        else if (d instanceof org.bukkit.block.data.type.Sign ss) f = ss.getRotation();
        return new int[]{Integer.signum(f.getModX()), Integer.signum(f.getModZ())};
    }

    /**
     * Ein Wegweiser: Bahnhof, Platz, Strand und Haus mit Pfeil und Entfernung, gesehen von jemandem,
     * der vor dem Schild steht und es liest.
     */
    static List<String> wegweiser(StadtLayout l, int x, int z, int[] schildBlick, Stadt s) {
        // wer liest, schaut gegen die Blickrichtung des Schilds
        int fx = -schildBlick[0];
        int fz = -schildBlick[1];
        if (fx == 0 && fz == 0) fz = -1;
        List<String> z0 = new ArrayList<>();
        z0.add(ziel(T.t("Bahnhof"), 0 - x, StadtLayout.GLEIS + 6 - z, fx, fz));
        z0.add(ziel(T.t("Platz"), l.platz().x() - x, l.platz().z() - z, fx, fz));
        StadtLayout.Punkt strand = strand(l, x, z);
        z0.add(ziel(T.t("Strand"), strand.x() - x, strand.z() - z, fx, fz));
        z0.add(ziel(T.t("Haus"), l.haus().x() - x, l.haus().z() - z, fx, fz));
        return z0;
    }

    /** Das nächste Stück trockener Strand von (x, z) aus (auch neben der Flussmündung). */
    static StadtLayout.Punkt strand(StadtLayout l, int x, int z) {
        StadtLayout.Punkt naechster = new StadtLayout.Punkt(x, StadtLayout.GRENZE - 30);
        long weit = Long.MAX_VALUE;
        for (int zz = StadtLayout.NORD; zz < StadtLayout.GRENZE; zz++) {
            for (int xx = -StadtLayout.HALB; xx <= StadtLayout.HALB; xx++) {
                if (l.feld(xx, zz) != StadtLayout.Feld.SAND || l.wasser(xx, zz) != 0) continue;
                long d = (long) (xx - x) * (xx - x) + (long) (zz - z) * (zz - z);
                if (d < weit) {
                    weit = d;
                    naechster = new StadtLayout.Punkt(xx, zz);
                }
            }
        }
        return naechster;
    }

    /** "Platz ← 18 m" aus Sicht von jemandem, der in Richtung (fx, fz) schaut. */
    static String ziel(String name, int dx, int dz, int fx, int fz) {
        long weit = Math.round(Math.hypot(dx, dz));
        if (weit <= 2) return T.t("{0} · hier", name);
        int vor = dx * fx + dz * fz;
        int rechts = dx * -fz + dz * fx;
        String pfeil = Math.abs(vor) >= Math.abs(rechts) ? (vor >= 0 ? "↑" : "↓") : (rechts >= 0 ? "→" : "←");
        return name + " " + pfeil + " " + weit + " m";
    }

    private void melden(Player p, Stadt s, Projekt pr) {
        Titel.danach(p, Title.title(Component.text(T.t("Bruno ist fertig!"), AKZENT),
                Component.text(T.t("{0} steht jetzt in {1}", capitalize(pr.bestimmt()), s.name()), SANFT),
                Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(3), Duration.ofMillis(800))),
                () -> beutel.klang(p, "jingle.ausbau"));
    }

    /** Nach der Ankunft in der eigenen Stadt: Bruno ist fertig geworden, während man weg war. */
    public void nachAnkunft(Player p, Stadt s) {
        Gemeinde g = s.gemeinde();
        if (s.besitzer().equals(p.getUniqueId()) && g.neuigkeit() > 0) {
            Optional<Projekt> pr = g.bauwerk(g.neuigkeit()).flatMap(b -> katalog.projekt(b.projekt()));
            g.neuigkeit(0);
            staedte.speichern();
            pr.ifPresent(x -> Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline()) melden(p, s, x);
            }, 70L));
        }
        g.baustelle().ifPresent(b -> katalog.projekt(b.projekt()).ifPresent(pr -> kasseBeschriften(s, b, pr)));
        if (beschriftet.add(s.besitzer())) schilderAuffrischen(s);
    }

    /**
     * Stiftertafeln und Wegweiser aller fertigen Bauwerke neu beschriften, einmal je Stadt und Serverstart:
     * Sonst stünde darauf nach einem Sprachwechsel weiter, was beim Bau galt.
     */
    private void schilderAuffrischen(Stadt s) {
        for (Bauwerk b : s.gemeinde().fertige()) {
            Projekt pr = katalog.projekt(b.projekt()).orElse(null);
            if (pr == null || !pr.hatSchilder()) continue;
            chunks(s, Bauplatz.flaeche(b, pr)).thenAccept(geladen -> beschriften(s, b, pr)).exceptionally(ex -> {
                log.log(Level.WARNING, T.t("Die Schilder am Bauwerk {0} in {1} ließen sich nicht beschriften", pr.id(), s.name()), ex);
                return null;
            });
        }
    }

    /** Alle fertigen Bauwerke und die Spendenkasse der Baustelle, wie sie stehen sollen (für den Wiederaufbau). */
    public List<Wiederaufbau.Bau> bauten(Stadt s) {
        List<Wiederaufbau.Bau> out = new ArrayList<>();
        StadtLayout l = staedte.layout(s);
        for (Bauwerk b : s.gemeinde().fertige()) {
            Projekt pr = katalog.projekt(b.projekt()).orElse(null);
            if (pr == null) continue;
            Bauplan g = pr.plan().gedreht(b.drehung());
            int x0 = s.zelle().mitteX() + b.x();
            int z0 = s.zelle().mitteZ() + b.z();
            out.add(new Wiederaufbau.Bau(pr.name(), Wiederaufbau.stellen(g, x0, b.y(), z0, Map.of()), fehlt -> {
                World w = staedte.welt();
                // In neu erzeugten Chunks steht auch ein Baum wieder, der für das Bauwerk gefällt wurde
                int[] f = Bauplatz.flaeche(b, pr);
                List<StadtLayout.Baum> imWeg = l.baeume().stream()
                        .filter(t -> t.x() >= f[0] && t.x() <= f[2] && t.z() >= f[1] && t.z() <= f[3]).toList();
                Baumfaeller.ausfuehren(w, RathausService.faellung(s, l, Baumfaeller.sicht(w), imWeg));
                g.bauen(w, x0, b.y(), z0, Map.of());
                wasserAnstossen(w, g, x0, b.y(), z0);
                beschriften(s, b, pr);
            }));
        }
        s.gemeinde().baustelle().ifPresent(b -> katalog.projekt(b.projekt()).ifPresent(pr -> {
            int[] k = kasse(s, b, pr);
            out.add(new Wiederaufbau.Bau(T.t("Spendenkasse"), List.of(new Wiederaufbau.Stelle(k[0], k[1], k[2], Material.BARREL)),
                    fehlt -> baustelleAufstellen(s, b, pr)));
        }));
        return out;
    }

    // ---- Abbrechen und Abreißen ----------------------------------------------------------------------

    private void abbrechenFragen(Player p, Stadt s) {
        Optional<Bauwerk> ob = s.gemeinde().baustelle();
        if (ob.isEmpty()) return;
        Bauwerk b = ob.get();
        Projekt pr = katalog.projekt(b.projekt()).orElse(null);
        String name = pr == null ? b.projekt() : pr.name();
        Menue m = new Menue(3, T.t("Baustelle abbrechen?"), "bruno");
        m.set(SYMBOL, 13, symbol(pr, Component.text(name, AKZENT), List.of(
                Component.text(T.t("Bruno räumt die Baustelle weg."), SANFT),
                Component.text(T.t("Alle bekommen ihre Spende zurück"), SANFT),
                Component.text(T.t("(zusammen {0}).", Eicheln.text(b.gespendet())), SANFT))));
        m.set(11, items.icon("knopf_ok", Component.text(T.t("Ja, abbrechen"), FEHLER), List.of()), k -> {
            p.closeInventory();
            aufloesen(s, b, pr);
            p.sendMessage(Component.text(T.t("✿ Die Baustelle ist abgebaut. Alle Spenden sind zurück bei ihren Leuten."), AKZENT));
        });
        m.set(15, items.icon("knopf_nein", Component.text(T.t("Nein, weiterbauen"), GRUEN), List.of()), k -> katalogMenue(p, s));
        m.oeffnen(p);
    }

    /** Baustelle auflösen: Spenden zurück, Kasse und Zaun weg. */
    private void aufloesen(Stadt s, Bauwerk b, Projekt pr) {
        String name = pr == null ? b.projekt() : pr.name();
        for (Bauwerk.Spende sp : b.spenden()) {
            Player q = Bukkit.getPlayer(sp.wer());
            if (q != null) {
                beutel.geben(q, sp.betrag());
                if (!q.getUniqueId().equals(s.besitzer())) {
                    q.sendMessage(Component.text(T.t("✿ Die Baustelle für {0} in {1} wurde abgebrochen. Deine Spende ({2}) ist zurück in deinem Beutel.", name, s.name(), Eicheln.text(sp.betrag())), SANFT));
                }
            } else {
                staende.offline(sp.wer()).ifPresent(st -> {
                    st.eicheln(st.eicheln() + sp.betrag());
                    staende.save(st);
                });
            }
        }
        s.gemeinde().entfernen(b.nr());
        staedte.speichern();
        schutz.remove(s.besitzer());
        geaendert.accept(s);
        if (pr != null) chunks(s, Bauplatz.flaeche(b, pr)).thenAccept(c -> baustelleAbbauen(s, b, pr));
    }

    private void abreissenFragen(Player p, Stadt s, Bauwerk b) {
        Projekt pr = katalog.projekt(b.projekt()).orElse(null);
        String name = pr == null ? b.projekt() : pr.name();
        Menue m = new Menue(3, T.t("{0} abreißen?", name), "bruno");
        m.set(SYMBOL, 13, symbol(pr, Component.text(name, AKZENT), pr == null ? List.of() : List.of(
                Component.text(T.t("Bruno reißt es ab, der Boden wird wieder wie vorher."), SANFT),
                Component.text(T.t("Eicheln gibt es dafür nicht zurück."), SANFT))));
        m.set(11, items.icon("knopf_ok", Component.text(T.t("Ja, abreißen"), FEHLER), List.of()), k -> {
            p.closeInventory();
            abreissen(s, b.nr()).thenAccept(ok -> {
                if (ok && p.isOnline()) p.sendMessage(Component.text(T.t("✿ Bruno hat {0} abgerissen.", name), AKZENT));
            });
        });
        m.set(15, items.icon("knopf_nein", Component.text(T.t("Nein, stehen lassen"), GRUEN), List.of()), k -> bauwerkeMenue(p, s));
        m.oeffnen(p);
    }

    /** Reißt ein fertiges Bauwerk ab und stellt den Boden aus dem Stadtplan wieder her. */
    public CompletableFuture<Boolean> abreissen(Stadt s, int nr) {
        Optional<Bauwerk> ob = s.gemeinde().bauwerk(nr);
        if (ob.isEmpty()) return CompletableFuture.completedFuture(false);
        Bauwerk b = ob.get();
        Optional<Projekt> opr = katalog.projekt(b.projekt());
        if (b.status() != Bauwerk.Status.FERTIG) {
            aufloesen(s, b, opr.orElse(null));
            return CompletableFuture.completedFuture(true);
        }
        if (opr.isEmpty()) {
            s.gemeinde().entfernen(nr);
            staedte.speichern();
            return CompletableFuture.completedFuture(true);
        }
        Projekt pr = opr.get();
        return chunks(s, Bauplatz.flaeche(b, pr)).thenApply(geladen -> {
            World w = staedte.welt();
            StadtLayout l = staedte.layout(s);
            Bauplan g = pr.plan().gedreht(b.drehung());
            int mx = s.zelle().mitteX();
            int mz = s.zelle().mitteZ();
            for (int y = g.hoehe() - 1; y >= 0; y--) {
                for (int z = 0; z < g.tiefe(); z++) {
                    for (int x = 0; x < g.breite(); x++) {
                        int rx = b.x() + x;
                        int rz = b.z() + z;
                        Block blk = w.getBlockAt(mx + rx, b.y() + y, mz + rz);
                        char c = g.zeichen(x, y, z);
                        if (c == ' ') {
                            // Wasser, das aus dem Bauwerk geflossen ist, versiegt mit ihm
                            if (blk.getType() == Material.WATER && y > 0 && l.feld(rx, rz) != StadtLayout.Feld.FLUSS) {
                                blk.setType(Material.AIR, false);
                            }
                            continue;
                        }
                        if (y > 0 || l.feld(rx, rz).nass() || l.hoehe(rx, rz) != b.y()) {
                            blk.setType(Material.AIR, false);
                        } else {
                            blk.setBlockData(Bukkit.createBlockData(l.oben(rx, rz).id), false);
                        }
                    }
                }
            }
            s.gemeinde().entfernen(nr);
            staedte.speichern();
            schutz.remove(s.besitzer());
            geaendert.accept(s);
            return true;
        });
    }

    // ---- Menüs --------------------------------------------------------------------------------------

    /** Die Seite "Bauprojekte": die offene Baustelle und alles, was man bauen kann. */
    public void katalogMenue(Player p, Stadt s) {
        boolean gruender = s.besitzer().equals(p.getUniqueId()) || staedte.baumodus(p);
        Gemeinde g = s.gemeinde();
        LocalDate heute = spieltag.get();
        Charta regel = g.regel(heute);
        int note = Math.max(1, g.bestePfoten());
        List<Projekt> auswahl = katalog.alle().stream().limit(Liste.MIT_KOPF).toList();
        Liste l = Liste.von(auswahl.size());
        Menue m = new Menue(l.reihen(), T.t("Bauprojekte: {0}", s.name()), "bruno");
        Optional<Bauwerk> offen = g.baustelle();
        if (offen.isPresent()) {
            Bauwerk b = offen.get();
            Projekt pr = katalog.projekt(b.projekt()).orElse(null);
            List<Component> lore = new ArrayList<>(stand(b, p.getUniqueId()));
            lore.add(Component.text(b.status() == Bauwerk.Status.BEZAHLT ? T.t("Bruno baut heute Nacht.") : T.t("Klick: spenden"), GRUEN));
            m.set(Liste.KOPF, symbol(pr, Component.text(pr == null ? b.projekt() : T.t("Baustelle: {0}", pr.name()), AKZENT), lore),
                    k -> spendenMenue(p, s));
            if (gruender) {
                m.set(8, items.icon("knopf_nein", Component.text(T.t("Baustelle abbrechen"), FEHLER),
                        List.of(Component.text(T.t("Alle bekommen ihre Spende zurück."), SANFT))), k -> abbrechenFragen(p, s));
            }
        } else {
            m.set(Liste.KOPF, items.icon("bauplan", Component.text(T.t("Noch keine Baustelle"), AKZENT), List.of(
                    Component.text(gruender ? T.t("Such dir unten ein Bauwerk aus.") : T.t("Nur {0} kann ein Bauwerk abstecken.", s.besitzerName()), SANFT),
                    Component.text(gruender ? T.t("Bruno gibt dir dann ein Bauschild.") : T.t("Spenden können dann alle."), SANFT))));
        }
        for (int i = 0; i < auswahl.size(); i++) {
            Projekt pr = auswahl.get(i);
            if (pr.note() > note) {
                m.set(l.feld(i), items.icon("unbekannt", Component.text(pr.name(), SANFT), List.of(
                        Component.text(T.t("Gibt es ab {0} Pfoten im Stadtbericht.", pr.note()), NamedTextColor.GRAY))));
                continue;
            }
            long preis = Charta.preis(pr.preis(), regel);
            List<Component> lore = new ArrayList<>();
            if (!pr.text().isBlank()) lore.add(Component.text(pr.text(), SANFT));
            lore.add(Component.text(T.t("Preis: {0}", Eicheln.text(preis)), Geldbeutel.FARBE));
            lore.add(Component.text(T.t("Größe: {0} × {1}, {2}", pr.plan().breite(), pr.plan().tiefe(), pr.platz().anzeige()), SANFT));
            long anzahl = g.fertige().stream().filter(b -> b.projekt().equals(pr.id())).count();
            if (anzahl > 0) lore.add(Component.text(T.t("Steht schon {0} in der Stadt.",
                    anzahl == 1 ? T.t("einmal") : T.t("{0}-mal", anzahl)), SANFT));
            if (gruender && offen.isEmpty()) lore.add(Component.text(T.t("Klick: Bauschild holen"), GRUEN));
            m.set(l.feld(i), symbol(pr, Component.text(pr.name(), AKZENT), lore), k -> {
                if (gruender && offen.isEmpty()) schildGeben(p, s, pr);
            });
        }
        m.set(l.unten(), items.icon("pfeil_links", Component.text(T.t("Zur Stadtmappe"), SANFT), List.of()), k -> zurMappe.accept(p, s));
        m.set(l.unten() + 4, items.icon("knopf_nein", Component.text(T.t("Schließen"), SANFT), List.of()), k -> p.closeInventory());
        m.oeffnen(p);
    }

    /** Die Seite "Bauwerke": was schon steht; die Gründer:in kann von hier abreißen lassen. */
    public void bauwerkeMenue(Player p, Stadt s) {
        boolean gruender = s.besitzer().equals(p.getUniqueId()) || staedte.baumodus(p);
        List<Bauwerk> fertige = s.gemeinde().fertige();
        Liste l = Liste.von(fertige.size());
        Menue m = new Menue(l.reihen(), T.t("Bauwerke in {0}", s.name()), "bruno");
        if (l.kopf()) m.set(Liste.KOPF, items.icon("bauwerke", Component.text(T.t("Bauwerke"), AKZENT), List.of()));
        for (int i = 0; i < Math.min(fertige.size(), Liste.JE_SEITE); i++) {
            Bauwerk b = fertige.get(i);
            Projekt pr = katalog.projekt(b.projekt()).orElse(null);
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text(T.t("Fertig seit dem {0}", Formate.datum(b.fertig())), SANFT));
            List<String> namen = b.spenderNachBetrag().stream().map(Bauwerk.Spende::name).limit(4).toList();
            if (!namen.isEmpty()) {
                lore.add(Component.text(T.t("Gestiftet von {0}{1}", String.join(", ", namen), (b.spenden().size() > namen.size() ? T.t(" und weiteren") : "")), SANFT));
            }
            if (gruender) lore.add(Component.text(T.t("Klick: abreißen lassen"), NamedTextColor.GRAY));
            String name = pr == null ? b.projekt() : pr.name();
            m.set(l.feld(i), symbol(pr, Component.text(name, AKZENT), lore), k -> {
                if (gruender) abreissenFragen(p, s, b);
            });
        }
        if (fertige.isEmpty()) {
            m.set(Liste.HINWEIS, items.icon("bauplan", Component.text(T.t("Noch nichts gebaut"), SANFT), List.of(
                    Component.text(T.t("Unter „Bauprojekte“ geht es los."), SANFT))));
        }
        m.set(l.unten(), items.icon("pfeil_links", Component.text(T.t("Zur Stadtmappe"), SANFT), List.of()), k -> zurMappe.accept(p, s));
        m.set(l.unten() + 4, items.icon("knopf_nein", Component.text(T.t("Schließen"), SANFT), List.of()), k -> p.closeInventory());
        m.oeffnen(p);
    }

    /** Kurzer Stand fürs Befehlsfenster. */
    public List<Component> stand(Stadt s) {
        List<Component> out = new ArrayList<>();
        Gemeinde g = s.gemeinde();
        out.add(Component.text(T.t("Bauwerke in {0}: {1}", s.name(), g.fertige().size()), AKZENT));
        for (Bauwerk b : g.bauwerke()) {
            String name = katalog.projekt(b.projekt()).map(Projekt::name).orElse(b.projekt());
            String zustand = switch (b.status()) {
                case BAUSTELLE -> T.t("Baustelle, {0} / {1}", Eicheln.format(b.gespendet()), Eicheln.text(b.preis()));
                case BEZAHLT -> T.t("bezahlt, Bruno baut heute Nacht");
                case FERTIG -> T.t("fertig seit {0}", b.fertig());
            };
            out.add(Component.text("  #" + b.nr() + " " + name + " (" + zustand + ")", SANFT));
        }
        return out;
    }

    // ---- Schutz -------------------------------------------------------------------------------------

    /** Wozu ein Block gehört (Stadttafel, Bauwerk, Spendenkasse), sonst null. */
    public String geschuetzt(Block b) {
        Optional<Stadt> st = staedte.stadtBei(b.getLocation());
        if (st.isEmpty()) return null;
        Map<Long, String> m = schutz.computeIfAbsent(st.get().besitzer(), k -> schutzBerechnen(st.get()));
        return m.get(schluessel(b.getX(), b.getY(), b.getZ()));
    }

    /** Nach einer Änderung von außen (Tafel neu gebaut, Admin-Befehl): Schutz neu berechnen. */
    public void schutzNeu(Stadt s) {
        schutz.remove(s.besitzer());
    }

    private Map<Long, String> schutzBerechnen(Stadt s) {
        Map<Long, String> m = new HashMap<>();
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        Gemeinde g = s.gemeinde();
        for (Bauwerk b : g.bauwerke()) {
            Optional<Projekt> opr = katalog.projekt(b.projekt());
            if (opr.isEmpty()) continue;
            Projekt pr = opr.get();
            if (b.status() == Bauwerk.Status.FERTIG) {
                Bauplan gp = pr.plan().gedreht(b.drehung());
                String was = capitalize(pr.bestimmt());
                for (int[] c : gp.zellen()) {
                    if (gp.zeichen(c) != '.') m.put(schluessel(mx + b.x() + c[0], b.y() + c[1], mz + b.z() + c[2]), was);
                }
            } else {
                int[] k = kasse(s, b, pr);
                m.put(schluessel(k[0], k[1], k[2]), T.t("Die Spendenkasse"));
                m.put(schluessel(k[0], k[1] + 1, k[2]), T.t("Die Spendenkasse"));
                for (int[] e : zaunEcken(s, b, pr)) {
                    m.put(schluessel(e[0], b.y() + 1, e[1]), T.t("Der Bauzaun"));
                    m.put(schluessel(e[0], b.y() + 2, e[1]), T.t("Der Bauzaun"));
                }
            }
        }
        int[] t = g.tafel();
        if (t != null) {
            Bauplan tp = Tafel.plan(t[2]);
            for (int[] c : tp.zellen()) {
                if (tp.zeichen(c) != '.') m.put(schluessel(mx + t[0] + c[0], StadtLayout.BODEN + c[1], mz + t[1] + c[2]), T.t("Die Stadttafel"));
            }
        }
        int[] r = g.rathaus();
        if (r != null) {
            Bauplan rp = Rathaus.plan(r[2]);
            for (int[] c : rp.zellen()) {
                char z = rp.zeichen(c);
                if (z != '.' && z != Rathaus.FIGUR) m.put(schluessel(mx + r[0] + c[0], StadtLayout.BODEN + c[1], mz + r[1] + c[2]), T.t("Das Rathaus"));
            }
        }
        return m;
    }

    /** Liegt (x, z) in der Welt auf einer Baustelle? */
    private boolean aufBaustelle(Block b) {
        Optional<Stadt> st = staedte.stadtBei(b.getLocation());
        if (st.isEmpty()) return false;
        Optional<Bauwerk> bs = st.get().gemeinde().baustelle();
        if (bs.isEmpty()) return false;
        Optional<Projekt> pr = katalog.projekt(bs.get().projekt());
        if (pr.isEmpty()) return false;
        int[] f = Bauplatz.flaeche(bs.get(), pr.get());
        int rx = b.getX() - st.get().zelle().mitteX();
        int rz = b.getZ() - st.get().zelle().mitteZ();
        return rx >= f[0] && rx <= f[2] && rz >= f[1] && rz <= f[3] && b.getY() > bs.get().y();
    }

    private static long schluessel(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onAbbauen(BlockBreakEvent e) {
        if (!staedte.istStadtwelt(e.getBlock().getWorld())) return;
        String was = geschuetzt(e.getBlock());
        if (was == null) return;
        e.setCancelled(true);
        e.getPlayer().sendActionBar(Component.text(was.equals(T.t("Das Rathaus"))
                ? T.t("Das Rathaus bleibt stehen. Mira arbeitet doch noch darin!")
                : T.t("{0} bleibt stehen. Abreißen geht über die Stadttafel.", was), SANFT));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSetzen(BlockPlaceEvent e) {
        if (!staedte.istStadtwelt(e.getBlock().getWorld())) return;
        if (geschuetzt(e.getBlockReplacedState().getBlock()) != null || aufBaustelle(e.getBlock())) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text(T.t("Hier ist eine Baustelle. Bruno braucht den Platz."), SANFT));
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEimerLeeren(PlayerBucketEmptyEvent e) {
        if (staedte.istStadtwelt(e.getBlock().getWorld()) && (geschuetzt(e.getBlock()) != null || aufBaustelle(e.getBlock()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEimerFuellen(PlayerBucketFillEvent e) {
        if (staedte.istStadtwelt(e.getBlock().getWorld())
                && (geschuetzt(e.getBlock()) != null || geschuetzt(e.getBlockClicked()) != null)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onKolbenAus(BlockPistonExtendEvent e) {
        if (!staedte.istStadtwelt(e.getBlock().getWorld())) return;
        for (Block b : e.getBlocks()) {
            if (geschuetzt(b) != null) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onKolbenEin(BlockPistonRetractEvent e) {
        if (!staedte.istStadtwelt(e.getBlock().getWorld())) return;
        for (Block b : e.getBlocks()) {
            if (geschuetzt(b) != null) {
                e.setCancelled(true);
                return;
            }
        }
    }

    // ---- Hilfen -------------------------------------------------------------------------------------

    /** @param pr null, wenn es das Projekt nicht mehr gibt */
    ItemStack symbol(Projekt pr, Component name, List<Component> lore) {
        if (pr == null) return items.icon("unbekannt", name, lore);
        Material m = Material.matchMaterial(pr.symbol());
        return items.symbol(m == null ? Material.BRICKS : m, name, lore);
    }

    static Component plain(Component c) {
        return c.decoration(TextDecoration.ITALIC, false);
    }

    static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static void fehler(Player p, String text) {
        p.sendMessage(Component.text(text, FEHLER));
    }
}
