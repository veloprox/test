package dev.pfotenhain.stadt;

import dev.pfotenhain.gui.Eingabe;
import dev.pfotenhain.obst.Sorte;
import dev.pfotenhain.schatz.KartenBild;
import dev.pfotenhain.sprache.T;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.awt.Color;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * Die Stadtwahl vor der Gründung. Mira gibt einen Stadtplan in die Hand, der eine Gegend zeigt:
 * Rechtsklick blättert zur nächsten, Linksklick zurück, Schleichen und Rechtsklick nimmt sie,
 * Wegwerfen (Q) bricht ab. Danach fragt ein kleines Fenster nach dem Namen (vorgeschlagen ist der
 * auf dem Plan), und die Stadt wird in genau dieser Gegend gegründet.
 *
 * <p>Die Gegenden sind nur gerechnet: Solange man blättert, entsteht kein einziger Chunk. Die Zelle
 * bleibt für die Dauer der Wahl vorgemerkt. Der Plan liegt in einem freien Platz der Schnellleiste
 * (ist keiner frei, rückt das Gehaltene in einen freien Platz des Inventars) und verschwindet am Ende
 * wieder: nach der Gründung, beim Abbrechen, Ausloggen, Weltwechsel oder nach zehn Minuten. Ein Plan,
 * der nach einem Absturz noch im Inventar liegt, wird beim Betreten des Servers weggeräumt.</p>
 */
public final class Stadtwahl implements Listener, Runnable {

    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final TextColor GRUEN = TextColor.color(0x6FB04A);
    private static final TextColor FEHLER = TextColor.color(0xD0605A);
    /** So lange darf man in Ruhe blättern. */
    static final long ZEIT_MS = Duration.ofMinutes(10).toMillis();
    /** Zwei Klicks so kurz hintereinander zählen als einer (Hand und Block feuern gern doppelt). */
    private static final long KLICK_MS = 250;

    private final Plugin plugin;
    private final StadtService staedte;
    private final Predicate<Player> bedrock;
    private final BiConsumer<Player, String> klang;
    private final NamespacedKey planKey;
    private final Map<UUID, Wahl> wahlen = new HashMap<>();
    /** Karten-Nummern früherer Wahlen, die wieder frei sind (so wächst die Zahl der Karten nicht mit jeder Wahl). */
    private final Deque<Integer> freieKarten = new ArrayDeque<>();

    /** Eine laufende Wahl: Zelle, angezeigte Gegend und was der Plan gerade zeigt. */
    private static final class Wahl {
        final UUID spieler;
        final Parzellen.Zelle zelle;
        final MapView karte;
        final long seit = System.currentTimeMillis();
        int variante;
        /** Wird gerade eine Gegend gerechnet? Dann zählen Klicks nicht. */
        boolean rechnet;
        long letzterKlick;
        int hinweis;
        volatile int[] bild;
        volatile String name;
        /** Was auf der Obstwiese dieser Gegend wächst. */
        volatile Sorte obst;
        volatile int stand;

        Wahl(UUID spieler, Parzellen.Zelle zelle, MapView karte) {
            this.spieler = spieler;
            this.zelle = zelle;
            this.karte = karte;
        }
    }

    public Stadtwahl(Plugin plugin, StadtService staedte, Predicate<Player> bedrock, BiConsumer<Player, String> klang) {
        this.plugin = plugin;
        this.staedte = staedte;
        this.bedrock = bedrock;
        this.klang = klang;
        this.planKey = new NamespacedKey(plugin, "stadtplan");
    }

    // ---- Ablauf ---------------------------------------------------------------------------------------

    /** Mira zückt den Stadtplan (oder schickt nach Hause, wer schon eine Stadt hat). */
    public void starten(Player p) {
        var hindernis = staedte.hindernis(p);
        if (hindernis.isPresent()) {
            p.sendMessage(Component.text(hindernis.get(), FEHLER));
            return;
        }
        var vorhanden = staedte.stadt(p.getUniqueId());
        if (vorhanden.isPresent()) {
            staedte.reisen(p, vorhanden.get(), true);
            return;
        }
        Wahl laufend = wahlen.get(p.getUniqueId());
        if (laufend != null) {
            int slot = slot(p.getInventory());
            if (slot >= 0 && slot < 9) p.getInventory().setHeldItemSlot(slot);
            anleitung(p);
            return;
        }
        int slot = platzMachen(p.getInventory());
        if (slot < 0) {
            klang.accept(p, "ui.fehler");
            p.sendMessage(Component.text(T.t("Mach bitte erst einen Platz in deinem Inventar frei. Dann zeigt dir Mira den Stadtplan."), FEHLER));
            return;
        }
        Set<Long> vorgemerkt = new HashSet<>();
        for (Wahl w : wahlen.values()) vorgemerkt.add(w.zelle.key());
        Wahl w = new Wahl(p.getUniqueId(), staedte.freieZelle(vorgemerkt), karte(p));
        wahlen.put(p.getUniqueId(), w);
        w.karte.addRenderer(new Zeichnung(w));
        p.getInventory().setItem(slot, planItem(w));
        p.getInventory().setHeldItemSlot(slot);
        klang.accept(p, "ui.seite");
        zeigen(p, w);
        anleitung(p);
    }

    /** Zur nächsten (+1) oder vorigen (−1) Gegend blättern. */
    private void blaettern(Player p, Wahl w, int richtung) {
        if (w.rechnet) return;
        int neu = w.variante + richtung;
        if (neu < 0) return;
        w.variante = neu;
        klang.accept(p, "ui.seite");
        zeigen(p, w);
    }

    /** Rechnet die Gegend im Hintergrund und zeigt sie auf dem Plan. */
    private void zeigen(Player p, Wahl w) {
        w.rechnet = true;
        int variante = w.variante;
        List<String> vergeben = new ArrayList<>();
        for (Stadt s : staedte.alle()) vergeben.add(s.name());
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            int[] bild = null;
            String name = null;
            Sorte obst = null;
            try {
                StadtLayout l = staedte.vorschau(w.zelle, variante);
                name = Stadtnamen.vorschlag(l.seed(), vergeben);
                obst = Sorte.heimat(l.seed());
                bild = KartenBild.stadtplan(l, name);
            } catch (RuntimeException e) {
                plugin.getLogger().warning(T.t("Stadtwahl: Die Gegend {0} ließ sich nicht zeichnen: {1}", variante, e.getMessage()));
            }
            int[] fertig = bild;
            String fertigName = name;
            Sorte fertigObst = obst;
            Bukkit.getScheduler().runTask(plugin, () -> {
                w.rechnet = false;
                if (wahlen.get(w.spieler) != w || fertig == null) return;
                w.bild = fertig;
                w.name = fertigName;
                w.obst = fertigObst;
                w.stand++;
                // zuerst, was dort wächst; danach wechselt die Leiste mit der Anleitung ab
                w.hinweis = 0;
                if (p.isOnline()) leiste(p, w);
            });
        });
    }

    /** Diese Gegend nehmen: Name eintragen, dann gründen. Abbrechen führt zurück zum Plan. */
    private void nehmen(Player p, Wahl w) {
        if (w.rechnet || w.name == null) return;
        klang.accept(p, "ui.bestaetigen");
        Eingabe.text(plugin, p, Component.text(T.t("Deine neue Stadt")),
                Component.text(T.t("Mira hält den Stempel bereit. Wie soll deine Stadt heißen? 3 bis 20 Buchstaben, Leerzeichen und Bindestriche gehen auch.")),
                Component.text(T.t("Stadtname")), w.name, 20,
                Component.text(T.t("Gründen!")), Component.text(T.t("Noch mal schauen")), roh -> {
                    if (wahlen.get(p.getUniqueId()) != w) return;
                    String name = roh.strip().replaceAll("\\s+", " ");
                    if (!Stadt.gueltigerName(name)) {
                        klang.accept(p, "ui.fehler");
                        p.sendMessage(Component.text(T.t("Der Name braucht 3 bis 20 Buchstaben (Leerzeichen und Bindestriche gehen auch)."), FEHLER));
                        return;
                    }
                    if (staedte.alle().stream().anyMatch(s -> s.name().equalsIgnoreCase(name))) {
                        klang.accept(p, "ui.fehler");
                        p.sendMessage(Component.text(T.t("Eine Stadt namens {0} gibt es schon. Wie wäre es mit einem anderen Namen?", name), FEHLER));
                        return;
                    }
                    beenden(p, w);
                    p.sendMessage(Component.text(T.t("✿ Mira stempelt die Urkunde: {0} ist gegründet!", name), AKZENT));
                    staedte.gruenden(p, w.zelle, w.variante, name);
                });
    }

    /** Abbrechen: Mira steckt den Plan wieder ein. */
    private void abbrechen(Player p, Wahl w) {
        beenden(p, w);
        klang.accept(p, "ui.seite");
        p.sendMessage(Component.text(T.t("Mira steckt den Stadtplan wieder ein. Wenn du so weit bist, sprich sie einfach wieder an."), SANFT));
    }

    /** Räumt eine Wahl ab: Plan aus dem Inventar, Karte zurück in den Vorrat. */
    private void beenden(Player p, Wahl w) {
        if (wahlen.remove(w.spieler) != w) return;
        if (p != null) wegraeumen(p.getInventory());
        for (MapRenderer r : new ArrayList<>(w.karte.getRenderers())) w.karte.removeRenderer(r);
        freieKarten.add(w.karte.getId());
    }

    /** Beim Abschalten oder Neuladen: alle Wahlen beenden. */
    public void stop() {
        for (Wahl w : List.copyOf(wahlen.values())) beenden(Bukkit.getPlayer(w.spieler), w);
    }

    public boolean waehlt(Player p) {
        return wahlen.containsKey(p.getUniqueId());
    }

    /** Jede Sekunde: Zeit abgelaufen? Sonst ab und zu die Steuerung über der Schnellleiste. */
    @Override
    public void run() {
        long jetzt = System.currentTimeMillis();
        for (Wahl w : List.copyOf(wahlen.values())) {
            Player p = Bukkit.getPlayer(w.spieler);
            if (p == null || !p.isOnline()) {
                beenden(null, w);
            } else if (jetzt - w.seit > ZEIT_MS) {
                abbrechen(p, w);
            } else if (++w.hinweis % 2 == 0 && istPlan(p.getInventory().getItemInMainHand())) {
                leiste(p, w);
            }
        }
    }

    // ---- Texte ---------------------------------------------------------------------------------------

    private void anleitung(Player p) {
        p.sendMessage(Component.text(T.t("✿ Miras Stadtplan zeigt dir eine Gegend für deine Stadt."), AKZENT));
        if (bedrock.test(p)) {
            p.sendMessage(Component.text(T.t("Benutzen: nächste Gegend · Schleichen und benutzen: diese nehmen · Fallen lassen: abbrechen"), SANFT));
            return;
        }
        p.sendMessage(Component.text(T.t("Rechtsklick: nächste Gegend · Linksklick: zurück · Schleichen und Rechtsklick: diese nehmen · Q: abbrechen"), SANFT));
        p.sendMessage(Component.text()
                .append(knopf(T.t("[Nächste Gegend]"), GRUEN, (q, w) -> blaettern(q, w, +1)))
                .append(Component.text("  "))
                .append(knopf(T.t("[Zurück]"), SANFT, (q, w) -> blaettern(q, w, -1)))
                .append(Component.text("  "))
                .append(knopf(T.t("[Diese nehmen!]"), AKZENT, this::nehmen))
                .append(Component.text("  "))
                .append(knopf(T.t("[Abbrechen]"), FEHLER, this::abbrechen))
                .build());
    }

    private interface Knopf {
        void klick(Player p, Wahl w);
    }

    private Component knopf(String text, TextColor farbe, Knopf k) {
        ClickCallback.Options oft = ClickCallback.Options.builder().uses(ClickCallback.UNLIMITED_USES)
                .lifetime(Duration.ofMillis(ZEIT_MS)).build();
        return Component.text(text, farbe)
                .hoverEvent(HoverEvent.showText(Component.text(T.t("Klick"), SANFT)))
                .clickEvent(ClickEvent.callback(a -> {
                    if (!(a instanceof Player p)) return;
                    Wahl w = wahlen.get(p.getUniqueId());
                    if (w != null) k.klick(p, w);
                }, oft));
    }

    /** Über der Schnellleiste: welche Gegend, welcher Name, was dort wächst und wie es weitergeht. */
    private void leiste(Player p, Wahl w) {
        String name = w.name == null ? "…" : w.name;
        Sorte obst = w.obst;
        if (obst != null && (w.hinweis / 4) % 2 == 0) {
            p.sendActionBar(Component.text(T.t("Gegend {0}: {1} · mit einer Obstwiese voller {2}", w.variante + 1, name,
                    obst.mehrzahl()), SANFT));
            return;
        }
        String text = bedrock.test(p)
                ? T.t("Gegend {0}: {1} · Benutzen: nächste · Schleichen und benutzen: nehmen", w.variante + 1, name)
                : T.t("Gegend {0}: {1} · Rechtsklick: nächste · Schleichen und Rechtsklick: nehmen", w.variante + 1, name);
        p.sendActionBar(Component.text(text, SANFT));
    }

    // ---- Der Plan als Gegenstand ----------------------------------------------------------------------

    private MapView karte(Player p) {
        MapView v = null;
        while (v == null && !freieKarten.isEmpty()) v = Bukkit.getMap(freieKarten.poll());
        if (v == null) v = Bukkit.createMap(p.getWorld());
        for (MapRenderer r : new ArrayList<>(v.getRenderers())) v.removeRenderer(r);
        v.setTrackingPosition(false);
        v.setUnlimitedTracking(false);
        v.setLocked(true);
        return v;
    }

    private ItemStack planItem(Wahl w) {
        ItemStack st = ItemStack.of(Material.FILLED_MAP);
        st.editMeta(MapMeta.class, meta -> {
            meta.setMapView(w.karte);
            meta.itemName(Component.text(T.t("Miras Stadtplan")));
            meta.lore(List.of(
                    Component.text(T.t("Rechtsklick: nächste Gegend"), SANFT),
                    Component.text(T.t("Linksklick: vorige Gegend"), SANFT),
                    Component.text(T.t("Schleichen + Rechtsklick: diese nehmen"), SANFT),
                    Component.text(T.t("Wegwerfen (Q): abbrechen"), SANFT)));
            meta.getPersistentDataContainer().set(planKey, PersistentDataType.INTEGER, w.karte.getId());
        });
        return st;
    }

    boolean istPlan(ItemStack st) {
        return st != null && st.getType() == Material.FILLED_MAP && !st.isEmpty()
                && st.getPersistentDataContainer().has(planKey, PersistentDataType.INTEGER);
    }

    private int slot(PlayerInventory inv) {
        for (int i = 0; i < inv.getSize(); i++) {
            if (istPlan(inv.getItem(i))) return i;
        }
        return -1;
    }

    /**
     * Ein Platz in der Schnellleiste für den Plan: ein freier, sonst rückt das Gehaltene in einen
     * freien Platz des Inventars. −1, wenn alles voll ist.
     */
    static int platzMachen(PlayerInventory inv) {
        int gehalten = inv.getHeldItemSlot();
        if (leer(inv.getItem(gehalten))) return gehalten;
        for (int i = 0; i < 9; i++) {
            if (leer(inv.getItem(i))) return i;
        }
        for (int i = 9; i < 36; i++) {
            if (leer(inv.getItem(i))) {
                inv.setItem(i, inv.getItem(gehalten));
                inv.setItem(gehalten, null);
                return gehalten;
            }
        }
        return -1;
    }

    private static boolean leer(ItemStack st) {
        return st == null || st.getType().isAir() || st.isEmpty();
    }

    private void wegraeumen(PlayerInventory inv) {
        for (int i = 0; i < inv.getSize(); i++) {
            if (istPlan(inv.getItem(i))) inv.setItem(i, null);
        }
        if (istPlan(inv.getItemInOffHand())) inv.setItemInOffHand(null);
    }

    /** Zeichnet die gerade gezeigte Gegend, nur wenn sie neu ist. */
    private static final class Zeichnung extends MapRenderer {
        private final Wahl w;
        private int gezeichnet = -1;

        Zeichnung(Wahl w) {
            super(false);
            this.w = w;
        }

        @Override
        public void render(MapView view, MapCanvas canvas, Player player) {
            int stand = w.stand;
            int[] px = w.bild;
            if (px == null || stand == gezeichnet) return;
            Map<Integer, Color> farben = new HashMap<>();
            for (int y = 0; y < KartenBild.N; y++) {
                for (int x = 0; x < KartenBild.N; x++) {
                    int c = px[y * KartenBild.N + x];
                    canvas.setPixelColor(x, y, (c >>> 24) == 0 ? null : farben.computeIfAbsent(c, v -> new Color(v)));
                }
            }
            gezeichnet = stand;
        }
    }

    // ---- Ereignisse -----------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.LOW)
    public void klick(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !istPlan(e.getItem())) return;
        e.setUseItemInHand(Event.Result.DENY);
        e.setUseInteractedBlock(Event.Result.DENY);
        Player p = e.getPlayer();
        Wahl w = wahlen.get(p.getUniqueId());
        if (w == null) {
            wegraeumen(p.getInventory());
            return;
        }
        long jetzt = System.currentTimeMillis();
        if (jetzt - w.letzterKlick < KLICK_MS) return;
        w.letzterKlick = jetzt;
        Action a = e.getAction();
        if (a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK) {
            if (p.isSneaking()) nehmen(p, w);
            else blaettern(p, w, +1);
        } else if (a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK) {
            blaettern(p, w, -1);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void anFigurOderRahmen(PlayerInteractEntityEvent e) {
        ItemStack st = e.getPlayer().getInventory().getItem(e.getHand());
        if (istPlan(st)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void wegwerfen(PlayerDropItemEvent e) {
        if (!istPlan(e.getItemDrop().getItemStack())) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        Wahl w = wahlen.get(p.getUniqueId());
        // erst nach dem Ereignis wegräumen: Sonst legt Minecraft den Plan gleich wieder zurück
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (w != null) abbrechen(p, w);
            else wegraeumen(p.getInventory());
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void verschieben(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !waehlt(p)) return;
        boolean plan = istPlan(e.getCurrentItem()) || istPlan(e.getCursor());
        if (!plan && e.getHotbarButton() >= 0) plan = istPlan(p.getInventory().getItem(e.getHotbarButton()));
        if (!plan && e.getClick() == org.bukkit.event.inventory.ClickType.SWAP_OFFHAND) {
            plan = istPlan(p.getInventory().getItemInOffHand());
        }
        if (plan) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void ziehen(InventoryDragEvent e) {
        if (istPlan(e.getOldCursor())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void tauschen(PlayerSwapHandItemsEvent e) {
        if (istPlan(e.getMainHandItem()) || istPlan(e.getOffHandItem())) e.setCancelled(true);
    }

    @EventHandler
    public void tot(PlayerDeathEvent e) {
        e.getDrops().removeIf(this::istPlan);
        Wahl w = wahlen.get(e.getPlayer().getUniqueId());
        if (w != null) beenden(e.getPlayer(), w);
    }

    @EventHandler
    public void weltwechsel(PlayerChangedWorldEvent e) {
        Wahl w = wahlen.get(e.getPlayer().getUniqueId());
        if (w != null) abbrechen(e.getPlayer(), w);
    }

    @EventHandler
    public void weg(PlayerQuitEvent e) {
        Wahl w = wahlen.get(e.getPlayer().getUniqueId());
        if (w != null) beenden(e.getPlayer(), w);
    }

    @EventHandler
    public void da(PlayerJoinEvent e) {
        if (!waehlt(e.getPlayer())) wegraeumen(e.getPlayer().getInventory());
    }
}
