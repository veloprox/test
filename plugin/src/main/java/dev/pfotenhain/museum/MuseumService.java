package dev.pfotenhain.museum;

import dev.pfotenhain.inhalt.Standdatei;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.gasse.Gassenplan;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.klang.SoundCatalog;
import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.natur.Verfuegbarkeit;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.TimeService;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;

/**
 * Das Museum von Dr. Tamsin: ein gemeinsames Museum für alle Spieler. Jede Art kann einmal
 * gespendet werden, mit dem Namen der Spenderin oder des Spenders. Dazu das Sammlungsbuch
 * (Lexikon) jedes Spielers und optional Ausstellungswände in der Welt.
 */
public final class MuseumService implements Runnable {

    private static final TextColor GRAU = TextColor.color(0xA89A86);
    private static final TextColor GRUEN = TextColor.color(0x6FB04A);
    private static final TextColor GOLD = TextColor.color(0xE0A84A);
    public static final List<String> WAENDE = List.of("fische", "insekten", "fossilien");

    public record Spende(String id, UUID spieler, String name, LocalDate datum) {
    }

    /** Eine Ausstellungswand: (x, y, z) ist das erste Stück der untersten Reihe, ganz links. */
    private record Wand(String welt, double x, double y, double z, float yaw, int proReihe) {
    }

    private final Plugin plugin;
    private final ItemCatalog catalog;
    private final ItemFactory items;
    private final SpielstandService staende;
    private final DialogEngine dialogs;
    private final SoundCatalog sounds;
    private final TimeService time;
    private final boolean sued;
    private final File datei;
    private final Map<String, Spende> spenden = new LinkedHashMap<>();
    private final Map<String, Wand> waende = new HashMap<>();
    /** Die Wände im Museum der Lindengasse; sie gehen den Wänden aus museum.yml vor. */
    private final Map<String, Wand> festeWaende = new HashMap<>();
    private final Map<String, List<UUID>> wandBilder = new HashMap<>();
    private BiConsumer<Player, String> sprich = (p, id) -> { };

    public MuseumService(Plugin plugin, ItemCatalog catalog, ItemFactory items, SpielstandService staende,
                         DialogEngine dialogs, SoundCatalog sounds, TimeService time, boolean sued) {
        this.plugin = plugin;
        this.catalog = catalog;
        this.items = items;
        this.staende = staende;
        this.dialogs = dialogs;
        this.sounds = sounds;
        this.time = time;
        this.sued = sued;
        this.datei = new File(plugin.getDataFolder(), "museum.yml");
        laden();
    }

    /** Startet einen Dialog mit Tamsin (inklusive Figur), z. B. das Dankeschön nach dem Spenden. */
    public void sprich(BiConsumer<Player, String> sprich) {
        this.sprich = sprich;
    }

    // ---- Speichern ----------------------------------------------------------------------------

    private void laden() {
        YamlConfiguration y = Standdatei.lesen(datei, plugin.getLogger());
        ConfigurationSection s = y.getConfigurationSection("spenden");
        if (s != null) {
            for (String id : s.getKeys(false)) {
                try {
                    spenden.put(id, new Spende(id, UUID.fromString(s.getString(id + ".spieler", "")),
                            s.getString(id + ".name", "?"), LocalDate.parse(s.getString(id + ".datum", "2026-01-01"))));
                } catch (RuntimeException e) {
                    plugin.getLogger().warning(T.t("museum.yml: Eintrag {0} ist kaputt: {1}", id, e.getMessage()));
                    Standdatei.aufheben(datei, plugin.getLogger());
                }
            }
        }
        ConfigurationSection w = y.getConfigurationSection("waende");
        if (w != null) {
            for (String art : w.getKeys(false)) {
                waende.put(art, new Wand(w.getString(art + ".welt", "world"), w.getDouble(art + ".x"),
                        w.getDouble(art + ".y"), w.getDouble(art + ".z"), (float) w.getDouble(art + ".yaw"), 8));
            }
        }
    }

    private void speichern() {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of(T.t("Das Museum von Pfotenhain: Spenden und Ausstellungswände")));
        spenden.forEach((id, sp) -> {
            y.set("spenden." + id + ".spieler", sp.spieler().toString());
            y.set("spenden." + id + ".name", sp.name());
            y.set("spenden." + id + ".datum", sp.datum().toString());
        });
        waende.forEach((art, w) -> {
            y.set("waende." + art + ".welt", w.welt());
            y.set("waende." + art + ".x", w.x());
            y.set("waende." + art + ".y", w.y());
            y.set("waende." + art + ".z", w.z());
            y.set("waende." + art + ".yaw", w.yaw());
        });
        try {
            Standdatei.schreiben(datei, y);
        } catch (IOException e) {
            plugin.getLogger().severe(T.t("Konnte museum.yml nicht speichern: {0}", e.getMessage()));
        }
    }

    public Optional<Spende> spende(String id) {
        return Optional.ofNullable(spenden.get(id));
    }

    // ---- Spenden ------------------------------------------------------------------------------

    /** Dialog-Aktion museum:spenden */
    public void spenden(Player p) {
        if (spendbar(p).isEmpty()) {
            dialogs.redirect(p, "tamsin.spenden.nichts");
            return;
        }
        dialogs.end(p, true);
        Bukkit.getScheduler().runTask(plugin, () -> spendenMenue(p));
    }

    private Map<String, ItemDef> spendbar(Player p) {
        Map<String, ItemDef> out = new LinkedHashMap<>();
        for (ItemStack st : p.getInventory().getStorageContents()) {
            items.def(st).filter(d -> d.gruppe().museal() && !spenden.containsKey(d.id()))
                    .ifPresent(d -> out.putIfAbsent(d.id(), d));
        }
        return out;
    }

    private void spendenMenue(Player p) {
        Map<String, ItemDef> moeglich = spendbar(p);
        Menue m = new Menue(Math.max(2, Math.min(6, (moeglich.size() + 8) / 9 + 1)), Component.text(T.t("Ans Museum spenden")));
        boolean[] kaefer = {false};
        int[] anzahl = {0};
        int slot = 0;
        for (ItemDef d : moeglich.values()) {
            if (slot >= m.getInventory().getSize() - 9) break;
            ItemStack bild = items.icon(d.id(), Component.text(d.name()),
                    List.of(Component.text(d.gruppe().anzeige(), GRAU), Component.text(T.t("Klicken zum Spenden"), GRUEN)));
            int s = slot++;
            m.set(s, bild, e -> {
                if (spenden.containsKey(d.id()) || !entnehmen(p, d.id())) return;
                spenden.put(d.id(), new Spende(d.id(), p.getUniqueId(), p.getName(), LocalDate.now(time.zone(p))));
                speichern();
                anzahl[0]++;
                if (d.gruppe() == ItemDef.Gruppe.INSEKT) kaefer[0] = true;
                jingle(p, "jingle.museum");
                m.set(s, items.icon("knopf_ok", Component.text(T.t("{0} – gespendet!", d.name()), GRUEN), List.of()));
                wandAktualisieren(gruppeZuWand(d.gruppe()));
            });
        }
        int unten = m.getInventory().getSize() - 9;
        m.set(unten + 8, items.icon("knopf_nein", Component.text(T.t("Fertig")), List.of()), e -> p.closeInventory());
        m.set(unten + 4, items.icon("unbekannt", Component.text(T.t("Ausstellungsstücke im Museum: {0}", spenden.size())),
                List.of(Component.text(T.t("Jede Art wird nur einmal ausgestellt."), GRAU))));
        m.beimSchliessen(() -> {
            if (anzahl[0] > 0) {
                Bukkit.getScheduler().runTask(plugin, () -> sprich.accept(p,
                        kaefer[0] ? "tamsin.spenden.danke.kaefer" : "tamsin.spenden.danke"));
            }
        });
        m.oeffnen(p);
    }

    private boolean entnehmen(Player p, String id) {
        ItemStack[] inhalt = p.getInventory().getStorageContents();
        for (int i = 0; i < inhalt.length; i++) {
            if (items.is(inhalt[i], id)) {
                ItemStack st = inhalt[i];
                st.setAmount(st.getAmount() - 1);
                p.getInventory().setItem(i, st.getAmount() <= 0 ? null : st);
                return true;
            }
        }
        return false;
    }

    // ---- Fossilien bestimmen ------------------------------------------------------------------

    /** Dialog-Aktion museum:bestimmen */
    public void bestimmen(Player p) {
        int anzahl = 0;
        ItemStack[] inhalt = p.getInventory().getStorageContents();
        for (int i = 0; i < inhalt.length; i++) {
            if (items.is(inhalt[i], "fossil_unbestimmt")) {
                anzahl += inhalt[i].getAmount();
                p.getInventory().setItem(i, null);
            }
        }
        if (anzahl == 0) {
            dialogs.redirect(p, "tamsin.bestimmen.nichts");
            return;
        }
        Spielstand s = staende.get(p);
        List<ItemDef> alle = catalog.gruppe(ItemDef.Gruppe.FOSSIL);
        var r = ThreadLocalRandom.current();
        List<ItemDef> ergebnis = new ArrayList<>();
        for (int i = 0; i < anzahl; i++) {
            List<ItemDef> neu = alle.stream().filter(d -> !s.kennt(d.id()) && ergebnis.stream().noneMatch(e -> e == d)).toList();
            ItemDef d = !neu.isEmpty() && r.nextDouble() < 0.6 ? neu.get(r.nextInt(neu.size())) : alle.get(r.nextInt(alle.size()));
            ergebnis.add(d);
            s.sammeln(d.id());
            var rest = p.getInventory().addItem(items.create(d.id(), 1));
            rest.values().forEach(st -> p.getWorld().dropItemNaturally(p.getLocation(), st));
        }
        dialogs.setVar(p, "fossilien", aufzaehlung(ergebnis));
        dialogs.setVar(p, "fossil_text", ergebnis.getFirst().text());
        dialogs.redirect(p, ergebnis.size() == 1 ? "tamsin.bestimmen.eins" : "tamsin.bestimmen.viele");
    }

    /** "einen Ammonit", "einen Ammonit und eine Urvogelfeder", "einen A, einen B und noch 3 weitere" */
    static String aufzaehlung(List<ItemDef> liste) {
        List<String> namen = liste.stream().map(ItemDef::mitArtikelAkk).toList();
        if (namen.size() == 1) return namen.getFirst();
        if (namen.size() == 2) return T.t("{0} und {1}", namen.get(0), namen.get(1));
        if (namen.size() == 3) return T.t("{0}, {1} und {2}", namen.get(0), namen.get(1), namen.get(2));
        return T.t("{0}, {1} und noch {2} weitere", namen.get(0), namen.get(1), (namen.size() - 2));
    }

    // ---- Stand --------------------------------------------------------------------------------

    /** Dialog-Aktion museum:stand – Platzhalter für Tamsins Bericht setzen. */
    public void stand(Player p) {
        int gesamt = 0;
        int moeglich = 0;
        for (var g : List.of(ItemDef.Gruppe.FISCH, ItemDef.Gruppe.INSEKT, ItemDef.Gruppe.FOSSIL)) {
            List<ItemDef> alle = catalog.gruppe(g);
            long da = alle.stream().filter(d -> spenden.containsKey(d.id())).count();
            gesamt += (int) da;
            moeglich += alle.size();
            String key = switch (g) {
                case FISCH -> "museum_fische";
                case INSEKT -> "museum_insekten";
                default -> "museum_fossilien";
            };
            dialogs.setVar(p, key, T.t("{0} von {1}", da, alle.size()));
        }
        dialogs.setVar(p, "museum_gesamt", String.valueOf(gesamt));
        dialogs.setVar(p, "museum_fehlt", String.valueOf(moeglich - gesamt));
        dialogs.redirect(p, gesamt == 0 ? "tamsin.stand.leer" : gesamt >= moeglich ? "tamsin.stand.komplett" : "tamsin.stand");
    }

    // ---- Sammlungsbuch ------------------------------------------------------------------------

    public void sammlung(Player p, ItemDef.Gruppe gruppe) {
        Spielstand s = staende.get(p);
        String titel = switch (gruppe) {
            case FISCH -> T.t("Sammlung: Fische");
            case INSEKT -> T.t("Sammlung: Insekten");
            default -> T.t("Sammlung: Fossilien");
        };
        Menue m = new Menue(6, Component.text(titel));
        List<ItemDef> alle = catalog.gruppe(gruppe);
        Moment jetzt = time.moment(p);
        int gefunden = 0;
        for (int i = 0; i < Math.min(45, alle.size()); i++) {
            ItemDef d = alle.get(i);
            Optional<Kreatur> k = catalog.kreatur(d.id());
            boolean bekannt = s.kennt(d.id());
            if (bekannt) gefunden++;
            List<Component> lore = new ArrayList<>();
            if (bekannt) {
                lore.add(Component.text((gruppe == ItemDef.Gruppe.FOSSIL ? T.t("Gefunden: ") : T.t("Gefangen: ")) + s.anzahl(d.id()) + "×",
                        NamedTextColor.WHITE));
                if (s.rekord(d.id()) > 0) lore.add(Component.text(T.t("Rekord: {0} cm", s.rekord(d.id())), NamedTextColor.WHITE));
                k.ifPresent(kr -> {
                    lore.add(Component.text(T.t("Ort: {0}", kr.ortText()), GRAU));
                    lore.add(Component.text(T.t("Monate: {0}", Verfuegbarkeit.monate(kr, sued)), GRAU));
                    lore.add(Component.text(T.t("Zeit: {0}{1}", Verfuegbarkeit.zeiten(kr), (kr.wetter() == Kreatur.Wetter.REGEN ? T.t(" · nur bei Regen") : "")), GRAU));
                });
                if (d.preis() > 0) lore.add(Component.text(T.t("Wert: {0}", Eicheln.text(d.preis())), GOLD));
            } else {
                lore.add(Component.text(gruppe == ItemDef.Gruppe.FOSSIL ? T.t("Noch nicht gefunden") : T.t("Noch nicht gefangen"), GRAU));
                if (k.isPresent() && Verfuegbarkeit.jetzt(k.get(), jetzt, sued)) {
                    lore.add(Component.text(k.get().insel() ? T.t("Gerade auf der Wolkeninsel unterwegs!") : T.t("Gerade unterwegs!"), GRUEN));
                }
            }
            Spende sp = spenden.get(d.id());
            lore.add(sp != null ? Component.text(T.t("Im Museum, gespendet von {0}", sp.name()), GRUEN)
                    : Component.text(T.t("Noch nicht im Museum"), GRAU));
            m.set(i, bekannt ? items.icon(d.id(), Component.text(d.name()), lore)
                    : items.icon("unbekannt", Component.text("???"), lore));
        }
        m.set(45, items.icon("eichelbeutel", Component.text(T.t("{0} von {1} entdeckt", gefunden, alle.size()), GOLD), List.of()));
        reiter(p, m, 48, ItemDef.Gruppe.FISCH, "rotfeder", T.t("Fische"), gruppe);
        reiter(p, m, 49, ItemDef.Gruppe.INSEKT, "tagpfauenauge", T.t("Insekten"), gruppe);
        reiter(p, m, 50, ItemDef.Gruppe.FOSSIL, "ammonit", T.t("Fossilien"), gruppe);
        m.set(53, items.icon("knopf_nein", Component.text(T.t("Schließen")), List.of()), e -> p.closeInventory());
        m.oeffnen(p);
    }

    private void reiter(Player p, Menue m, int slot, ItemDef.Gruppe g, String bild, String name, ItemDef.Gruppe aktiv) {
        m.set(slot, items.icon(bild, Component.text(name, g == aktiv ? GOLD : NamedTextColor.WHITE),
                List.of(Component.text(g == aktiv ? T.t("Du bist hier") : T.t("Klicken zum Blättern"), GRAU))), e -> {
            if (g != aktiv) {
                jingle(p, "ui.seite");
                sammlung(p, g);
            }
        });
    }

    private void jingle(Player p, String id) {
        sounds.find(id).ifPresent(k -> p.playSound(k.sound(Sound.Source.RECORD, 0.9f, 1f), Sound.Emitter.self()));
    }

    // ---- Ausstellungswände --------------------------------------------------------------------

    private static String gruppeZuWand(ItemDef.Gruppe g) {
        return switch (g) {
            case FISCH -> "fische";
            case INSEKT -> "insekten";
            default -> "fossilien";
        };
    }

    private static ItemDef.Gruppe wandZuGruppe(String w) {
        return switch (w) {
            case "fische" -> ItemDef.Gruppe.FISCH;
            case "insekten" -> ItemDef.Gruppe.INSEKT;
            default -> ItemDef.Gruppe.FOSSIL;
        };
    }

    /**
     * Die festen Wände im Museum der Lindengasse (Welt und Wände aus dem Bauplan). Für diese Arten gelten
     * die Wände aus museum.yml nicht mehr; ohne Lindengasse (leere Karte) gelten sie wieder.
     */
    public void festeWaende(String welt, Map<String, Gassenplan.WeltWand> neu) {
        for (String art : List.copyOf(festeWaende.keySet())) wandAktualisieren(art);
        festeWaende.clear();
        neu.forEach((art, w) -> {
            festeWaende.put(art, new Wand(welt, w.x(), w.y(), w.z(), w.yaw(), w.proReihe()));
            wandAktualisieren(art);
        });
    }

    /** Steht diese Wand fest im Museum der Lindengasse? */
    public boolean festeWand(String art) {
        return festeWaende.containsKey(art);
    }

    /** Alle Wände, die gelten: die festen, sonst die aus museum.yml. */
    private Map<String, Wand> geltendeWaende() {
        Map<String, Wand> alle = new HashMap<>(waende);
        alle.putAll(festeWaende);
        return alle;
    }

    /**
     * Setzt eine Ausstellungswand: Raster einen Block vor dem Spieler, 8 Stücke pro Reihe nach rechts.
     * Die unterste Reihe schwebt einen Block über dem Boden, darüber stapeln sich die übrigen Reihen
     * (die erste Reihe oben, wie beim Lesen). Steht die Wand fest im Museum der Lindengasse, wird sie
     * nur gespeichert und gilt erst, wenn die Lindengasse aus ist.
     */
    public void wandSetzen(String art, Player p) {
        Location fuss = p.getLocation();
        Vector vor = p.getEyeLocation().getDirection().setY(0);
        if (vor.lengthSquared() < 1e-6) vor = new Vector(0, 0, 1);
        Location o = fuss.clone().add(vor.normalize()).add(0, 1.0, 0);
        waende.put(art, new Wand(o.getWorld().getName(), o.getX(), o.getY(), o.getZ(), fuss.getYaw(), 8));
        speichern();
        wandAktualisieren(art);
    }

    public void wandAktualisieren(String art) {
        for (UUID id : wandBilder.getOrDefault(art, List.of())) {
            Entity e = Bukkit.getEntity(id);
            if (e != null) e.remove();
        }
        wandBilder.remove(art);
    }

    /** Läuft alle 5 Sekunden: Wände in der Nähe von Spielern aufbauen. */
    @Override
    public void run() {
        for (var e : geltendeWaende().entrySet()) {
            Wand w = e.getValue();
            World welt = Bukkit.getWorld(w.welt());
            if (welt == null) continue;
            Location o = new Location(welt, w.x(), w.y(), w.z());
            boolean nah = welt.getPlayers().stream().anyMatch(p -> p.getLocation().distanceSquared(o) < 48 * 48);
            List<UUID> bilder = wandBilder.get(e.getKey());
            boolean vollstaendig = bilder != null && bilder.stream().allMatch(id -> {
                Entity en = Bukkit.getEntity(id);
                return en != null && en.isValid();
            });
            if (!nah) {
                if (bilder != null) wandAktualisieren(e.getKey());
                continue;
            }
            if (!vollstaendig && welt.isChunkLoaded(o.getBlockX() >> 4, o.getBlockZ() >> 4)) {
                wandAktualisieren(e.getKey());
                wandBilder.put(e.getKey(), aufbauen(e.getKey(), w, o));
            }
        }
    }

    private List<UUID> aufbauen(String art, Wand w, Location o) {
        List<UUID> ids = new ArrayList<>();
        double yaw = Math.toRadians(w.yaw());
        Vector rechts = new Vector(-Math.cos(yaw), 0, -Math.sin(yaw));
        List<ItemDef> alle = catalog.gruppe(wandZuGruppe(art));
        int pro = Math.max(1, w.proReihe());
        int reihen = (alle.size() + pro - 1) / pro;
        for (int i = 0; i < alle.size(); i++) {
            ItemDef d = alle.get(i);
            Location l = o.clone().add(rechts.clone().multiply((i % pro) * 1.3)).add(0, (reihen - 1 - i / pro) * 1.45, 0);
            Spende sp = spenden.get(d.id());
            ItemStack bild = sp != null ? items.create(d.id(), 1) : items.icon("unbekannt", Component.text("?"), List.of());
            float groesse = sp != null ? 0.9f : 0.45f;
            ItemDisplay id = l.getWorld().spawn(l, ItemDisplay.class, e -> {
                e.setItemStack(bild);
                e.setBillboard(Display.Billboard.VERTICAL);
                // wieGezeichnet: sonst zeigt der Client die Rückseite, also das Bild gespiegelt
                e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(groesse),
                        ItemFactory.wieGezeichnet()));
                e.setPersistent(false);
                e.setBrightness(new Display.Brightness(13, 13));
            });
            ids.add(id.getUniqueId());
            if (sp != null) {
                Component text = Component.text(d.name(), NamedTextColor.WHITE).appendNewline()
                        .append(Component.text(T.t("gespendet von {0}", sp.name()), GRAU));
                TextDisplay td = l.getWorld().spawn(l.clone().add(0, -0.62, 0), TextDisplay.class, e -> {
                    e.text(text);
                    e.setBillboard(Display.Billboard.VERTICAL);
                    e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.4f),
                            new AxisAngle4f()));
                    e.setBackgroundColor(Color.fromARGB(110, 60, 40, 24));
                    e.setPersistent(false);
                });
                ids.add(td.getUniqueId());
            }
        }
        return ids;
    }

    public void entfernenAlle() {
        for (String art : List.copyOf(wandBilder.keySet())) wandAktualisieren(art);
    }

    public static boolean gueltigeWand(String art) {
        return WAENDE.contains(art.toLowerCase(Locale.ROOT));
    }
}
