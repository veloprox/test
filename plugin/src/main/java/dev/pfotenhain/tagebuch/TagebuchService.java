package dev.pfotenhain.tagebuch;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.bewohner.BewohnerService;
import dev.pfotenhain.bewohner.Freundschaft;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.plattform.Platform;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtSchutz;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.ChiseledBookshelf;
import org.bukkit.block.DecoratedPot;
import org.bukkit.block.Shelf;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Das Tagebuch im Spiel: Die Spielsysteme melden, was jemand erlebt ({@link Notiz}), der Dienst schreibt
 * es als Eintrag in den Spielstand, zählt mit und schlägt neue Kapitel auf. Das Buch selbst ist ein
 * signiertes Buch, das bei jeder Neuigkeit frisch beschrieben wird. Auf Java öffnet ein Rechtsklick
 * immer den neuesten Stand; auf Bedrock wird das Buch aufgefrischt, sobald man es in die Hand nimmt.
 */
public final class TagebuchService implements Listener, Notiz, Runnable {

    /** Notiz im Spielstand: Das Tagebuch wurde schon einmal überreicht. */
    public static final String ERHALTEN = "tagebuch.erhalten";
    /** Notiz im Spielstand: Kapitel aufgeschlagen am … ("tagebuch.kapitel.angelglueck" = "2026-12-10"). */
    public static final String KAPITEL = "tagebuch.kapitel.";
    /** Gretas Zählung der Ballonfahrten (siehe WolkeninselService), damit frühere Fahrten mitzählen. */
    static final String INSEL_FAHRTEN = "insel.fahrten";

    private static final TextColor AKZENT = TextColor.color(0xE8A0BF);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);

    private final Plugin plugin;
    private final SpielstandService staende;
    private final StadtService staedte;
    private final ItemCatalog catalog;
    private final Platform platform;
    private final Geldbeutel beutel;
    private final Supplier<LocalDate> spieltag;
    private final Predicate<Player> imDialog;
    /** Name der Welt (config.yml: stadt.name), für alle, die noch keine Stadt haben. */
    private final String welt;
    private final NamespacedKey key;
    /** Neue Kapitel, die noch angekündigt werden (sobald kein Dialog mehr offen ist). */
    private final Map<UUID, List<Kapitel>> ankuendigen = new HashMap<>();
    /** Die Liste „Erste Schritte“ fürs Buch (leer = keine Seite). */
    private Function<Spielstand, List<String>> ersteSchritte = s -> List.of();

    public TagebuchService(Plugin plugin, SpielstandService staende, StadtService staedte, ItemCatalog catalog,
                           Platform platform, Geldbeutel beutel, Supplier<LocalDate> spieltag, Predicate<Player> imDialog,
                           String welt) {
        this.plugin = plugin;
        this.staende = staende;
        this.staedte = staedte;
        this.catalog = catalog;
        this.platform = platform;
        this.beutel = beutel;
        this.spieltag = spieltag;
        this.welt = welt;
        this.imDialog = imDialog == null ? p -> false : imDialog;
        this.key = new NamespacedKey(plugin, "tagebuch");
    }

    /** Woher die Liste „Erste Schritte“ kommt (siehe ErsteSchritteService). */
    public void ersteSchritte(Function<Spielstand, List<String>> liste) {
        this.ersteSchritte = liste == null ? s -> List.of() : liste;
    }

    // ---- Was jemand erlebt --------------------------------------------------------------------------

    @Override
    public void erlebt(Player p, Erlebnis art, String text) {
        if (p == null || art == null) return;
        Spielstand s = staende.get(p);
        s.notiz(art.zaehler(), Integer.toString(s.notizZahl(art.zaehler()) + 1));
        schreiben(s, text);
        pruefen(p, s, true);
        auffrischen(p);
    }

    private void schreiben(Spielstand s, String text) {
        if (text == null || text.isBlank()) return;
        s.tagebuch(new Tagebuch.Eintrag(spieltag.get(), text.strip()).zeile(), Tagebuch.EINTRAEGE_HOECHSTENS);
    }

    /** Gleich nach der Gründung: das erste Kapitel und das Buch. */
    public void gruendung(Player p, Stadt stadt) {
        Spielstand s = staende.get(p);
        schreiben(s, T.t("{0} gegründet!", stadt.name()));
        ueberreichen(p, s, stadt);
    }

    /**
     * Gibt das Tagebuch einmal (bei der Gründung, ältere Städte beim nächsten Betreten). Was jemand
     * vorher schon geschafft hat, steht dann gleich als aufgeschlagenes Kapitel drin, ohne Fanfare.
     */
    private void ueberreichen(Player p, Spielstand s, Stadt stadt) {
        if (s.notiz(ERHALTEN) != null) return;
        LocalDate heute = spieltag.get();
        LocalDate anfang = stadt.gegruendet() == null || stadt.gegruendet().isAfter(heute) ? heute : stadt.gegruendet();
        s.notiz(KAPITEL + Kapitel.ANFANG.id(), anfang.toString());
        pruefen(p, s, false);
        s.notiz(ERHALTEN, heute.toString());
        if (!hatBuch(p)) geben(p, buch(p, s));
        p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(
                T.t("Ein Tagebuch für dich! Darin steht, was du in deiner Stadt erlebst. Mit /pfote tagebuch schlägst du es auf."),
                SANFT)));
    }

    /** Neue Kapitel aufschlagen (mit Eintrag und, wenn gewünscht, Titel und Klang). */
    private void pruefen(Player p, Spielstand s, boolean feiern) {
        if (s.notiz(ERHALTEN) == null && feiern) return; // vor dem ersten Buch wird nur gezählt
        List<Kapitel> neu = Tagebuch.neueKapitel(stand(s), frei(s));
        if (neu.isEmpty()) return;
        LocalDate heute = spieltag.get();
        for (Kapitel k : neu) {
            s.notiz(KAPITEL + k.id(), heute.toString());
            if (feiern) schreiben(s, T.t("Neues Kapitel: {0}", k.titel()));
        }
        if (feiern) ankuendigen.computeIfAbsent(p.getUniqueId(), x -> new ArrayList<>()).addAll(neu);
    }

    /** Jede Sekunde: Neue Kapitel ankündigen, wenn gerade kein Dialog offen ist. */
    @Override
    public void run() {
        if (ankuendigen.isEmpty()) return;
        var it = ankuendigen.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null) {
                it.remove();
                continue;
            }
            if (imDialog.test(p)) continue;
            List<Kapitel> neu = e.getValue();
            it.remove();
            Kapitel k = neu.getLast();
            Titel.danach(p, Title.title(Component.text(T.t("Neues Kapitel"), AKZENT), Component.text("✿ " + k.titel() + " ✿", SANFT),
                    Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(800))), () -> {
                for (Kapitel x : neu) {
                    p.sendMessage(Component.text(T.t("✿ Neues Kapitel im Tagebuch: "), AKZENT).append(Component.text(x.titel(), SANFT)));
                }
                beutel.klang(p, "jingle.erfolg");
            });
        }
    }

    // ---- Stand und Seiten ---------------------------------------------------------------------------

    /** Was jemand bisher erlebt hat (aus Sammlung, Rekorden, Freundschaften und Zählern). */
    public Tagebuch.Stand stand(Spielstand s) {
        int fische = 0;
        int insekten = 0;
        int gross = 0;
        for (String id : s.sammlung().keySet()) {
            Optional<Kreatur> k = catalog.kreatur(id);
            if (k.isEmpty()) continue;
            if (k.get().art() == Kreatur.Art.FISCH) {
                fische++;
                gross = Math.max(gross, s.rekord(id));
            } else {
                insekten++;
            }
        }
        int freunde = 0;
        int beste = 0;
        for (Spielstand.Beziehung b : s.beziehungen().values()) {
            int stufe = Freundschaft.stufe(b.punkte());
            if (stufe >= 2) freunde++;
            if (stufe >= Freundschaft.MAX) beste++;
        }
        return new Tagebuch.Stand(fische, insekten, gross, freunde, beste,
                s.notizZahl(BewohnerService.BESUCH_BESTE), s.notizZahl(BewohnerService.BESUCH_ANZAHL),
                Math.max(s.notizZahl(Erlebnis.BALLON.zaehler()), s.notizZahl(INSEL_FAHRTEN)),
                s.notizZahl(Erlebnis.FEST.zaehler()), s.notizZahl(Erlebnis.BRIEF.zaehler()), s.moebelKatalog().size());
    }

    /** Aufgeschlagene Kapitel mit Datum. */
    static Map<Kapitel, LocalDate> frei(Spielstand s) {
        Map<Kapitel, LocalDate> frei = new EnumMap<>(Kapitel.class);
        for (Kapitel k : Kapitel.values()) {
            String v = s.notiz(KAPITEL + k.id());
            if (v == null) continue;
            try {
                frei.put(k, LocalDate.parse(v));
            } catch (DateTimeParseException e) {
                frei.put(k, LocalDate.of(2026, 1, 1));
            }
        }
        return frei;
    }

    /** Die Seiten des Buchs für diesen Spielstand. */
    public List<String> seiten(Spielstand s, String name, String stadt) {
        List<Tagebuch.Eintrag> eintraege = new ArrayList<>();
        for (String z : s.tagebuch()) Tagebuch.Eintrag.von(z).ifPresent(eintraege::add);
        return Tagebuch.seiten(name, stadt, stand(s), frei(s), eintraege, ersteSchritte.apply(s));
    }

    private String stadtName(Player p) {
        return staedte.stadt(p.getUniqueId()).map(Stadt::name).orElse(welt);
    }

    // ---- Das Buch -----------------------------------------------------------------------------------

    /** Ein frisch beschriebenes Tagebuch. */
    public ItemStack buch(Player p, Spielstand s) {
        ItemStack st = new ItemStack(Material.WRITTEN_BOOK);
        beschreiben(st, p, s);
        return st;
    }

    private void beschreiben(ItemStack st, Player p, Spielstand s) {
        List<String> seiten = seiten(s, p.getName(), stadtName(p));
        st.editMeta(BookMeta.class, meta -> {
            meta.title(Component.text(T.t("Tagebuch")));
            meta.author(Component.text(p.getName()));
            meta.setGeneration(BookMeta.Generation.ORIGINAL);
            List<Component> inhalt = new ArrayList<>();
            for (String seite : seiten) inhalt.add(Component.text(seite));
            if (inhalt.isEmpty()) inhalt.add(Component.empty());
            meta.pages(inhalt);
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, p.getUniqueId().toString());
        });
    }

    /** Irgendein Tagebuch (auch das von jemand anderem)? */
    public boolean istTagebuch(ItemStack st) {
        return st != null && st.getType() == Material.WRITTEN_BOOK && st.hasItemMeta()
                && st.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.STRING);
    }

    /** Das Tagebuch dieses Spielers? (Fremde Tagebücher bleiben, wie sie sind.) */
    private boolean eigenes(ItemStack st, Player p) {
        if (st == null || st.getType() != Material.WRITTEN_BOOK || !st.hasItemMeta()) return false;
        String wem = st.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return p.getUniqueId().toString().equals(wem);
    }

    private boolean hatBuch(Player p) {
        PlayerInventory inv = p.getInventory();
        for (ItemStack st : inv.getContents()) {
            if (eigenes(st, p)) return true;
        }
        return false;
    }

    /** Schreibt alle eigenen Tagebücher im Inventar neu (auch das in der Nebenhand). */
    public void auffrischen(Player p) {
        PlayerInventory inv = p.getInventory();
        ItemStack[] inhalt = inv.getContents();
        Spielstand s = null;
        for (int i = 0; i < inhalt.length; i++) {
            if (!eigenes(inhalt[i], p)) continue;
            if (s == null) s = staende.get(p);
            ItemStack neu = inhalt[i].clone();
            beschreiben(neu, p, s);
            inv.setItem(i, neu);
        }
    }

    private void geben(Player p, ItemStack st) {
        var rest = p.getInventory().addItem(st);
        rest.values().forEach(x -> p.getWorld().dropItemNaturally(p.getLocation(), x));
    }

    /** /pfote tagebuch: aufschlagen (Java) bzw. auffrischen; fehlt das Buch, gibt es ein neues. */
    public void oeffnen(Player p) {
        Spielstand s = staende.get(p);
        Optional<Stadt> stadt = staedte.stadt(p.getUniqueId());
        if (s.notiz(ERHALTEN) == null) {
            if (stadt.isEmpty()) {
                p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(
                        T.t("Dein Tagebuch bekommst du, sobald du eine eigene Stadt gegründet hast (/pfote stadt gruenden)."), SANFT)));
                return;
            }
            ueberreichen(p, s, stadt.get());
        }
        pruefen(p, s, true);
        if (!hatBuch(p)) {
            geben(p, buch(p, s));
            p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(T.t("Hier ist dein Tagebuch."), SANFT)));
        } else {
            auffrischen(p);
        }
        if (platform.isBedrock(p)) {
            p.sendMessage(Component.text("✿ ", AKZENT).append(Component.text(
                    T.t("Dein Tagebuch ist auf dem neuesten Stand. Nimm es in die Hand, um darin zu lesen."), SANFT)));
        } else {
            p.openBook(buch(p, s));
        }
    }

    // ---- Ereignisse ---------------------------------------------------------------------------------

    /**
     * Java: Ein Rechtsklick auf das eigene Tagebuch schlägt immer den neuesten Stand auf. Als Letztes an der Reihe:
     * Hat eine Tür, eine Klingel oder ein Obstbaum schon auf den Klick reagiert, bleibt das Buch zu.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        ItemStack st = e.getItem();
        if (!eigenes(st, p)) return;
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null) {
            Block b = e.getClickedBlock();
            if (e.useItemInHand() == Event.Result.DENY) return;
            if (b.getType() == Material.LECTERN) return; // aufs Lesepult legen darf man es
            // Truhen, Türen und Betten gehen vor. In Töpfe und Regale kommt es nicht: Da wäre es schnell vergessen
            if (!p.isSneaking() && e.useInteractedBlock() != Event.Result.DENY && StadtSchutz.reagiert(b) && !schluckt(b)) return;
        }
        Spielstand s = staende.get(p);
        pruefen(p, s, true);
        auffrischen(p);
        if (platform.isBedrock(p)) return; // Bedrock liest das (gerade aufgefrischte) Buch selbst
        e.setCancelled(true);
        ItemStack frisch = e.getHand() == EquipmentSlot.OFF_HAND ? p.getInventory().getItemInOffHand()
                : p.getInventory().getItemInMainHand();
        p.openBook(eigenes(frisch, p) ? frisch : buch(p, s));
    }

    /** Verziertes Tongefäß, Bücherregal mit Fächern und Wandregal nehmen jedes Buch auf, das man davor in der Hand hält. */
    private static boolean schluckt(Block b) {
        var zustand = b.getState(false);
        return zustand instanceof DecoratedPot || zustand instanceof ChiseledBookshelf || zustand instanceof Shelf;
    }

    /** Wer das Tagebuch in die Hand nimmt, bekommt es frisch beschrieben (wichtig für Bedrock). */
    @EventHandler
    public void onHeld(PlayerItemHeldEvent e) {
        Player p = e.getPlayer();
        if (eigenes(p.getInventory().getItem(e.getNewSlot()), p)) auffrischen(p);
    }

    /** Ältere Städte bekommen ihr Tagebuch beim nächsten Betreten, alle anderen ein frisches Buch. */
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            Spielstand s = staende.get(p);
            if (s.notiz(ERHALTEN) == null) {
                staedte.stadt(p.getUniqueId()).ifPresent(stadt -> ueberreichen(p, s, stadt));
            } else {
                pruefen(p, s, true);
                auffrischen(p);
            }
        }, 100L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        ankuendigen.remove(e.getPlayer().getUniqueId());
    }

    /** Das Tagebuch bleibt bei einem: Fallenlassen geht nicht. */
    @EventHandler(ignoreCancelled = true)
    public void onDrop(org.bukkit.event.player.PlayerDropItemEvent e) {
        if (!istTagebuch(e.getItemDrop().getItemStack())) return;
        e.setCancelled(true);
        e.getPlayer().sendActionBar(Component.text(T.t("Dein Tagebuch bleibt bei dir."), SANFT));
    }
}
