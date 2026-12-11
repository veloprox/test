package dev.pfotenhain.befehl;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.sprache.T;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.pfotenhain.PfotenhainPlugin;
import dev.pfotenhain.gemeinde.Charta;
import dev.pfotenhain.haus.Hausstufe;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.klang.Klang;
import dev.pfotenhain.moebel.Moebel;
import dev.pfotenhain.muster.Muster;
import dev.pfotenhain.museum.MuseumService;
import dev.pfotenhain.npc.NpcDefinition;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.WeatherForecast;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiPredicate;

/** /pfote – alles rund um Pfotenhain. */
public final class PfoteCommand {

    private static final TextColor ACCENT = TextColor.color(0xE07B39);
    private static final TextColor SOFT = TextColor.color(0xC9A27E);
    private static final List<String> ZONES = List.of("Europe/Berlin", "Europe/Vienna", "Europe/Zurich", "Europe/London",
            "America/New_York", "America/Los_Angeles", "Asia/Tokyo", "Australia/Sydney", "UTC");

    private PfoteCommand() {
    }

    public static LiteralCommandNode<CommandSourceStack> build(PfotenhainPlugin plugin) {
        LiteralArgumentBuilder<CommandSourceStack> root = w("pfote", "paw")
                .executes(ctx -> help(ctx.getSource()));

        root.then(w("zeit", "time").executes(ctx -> player(ctx).map(p -> {
            Moment m = plugin.time().moment(p);
            WeatherForecast f = plugin.time().forecast();
            int change = f.nextChange(m.time().toLocalDate(), m.hour(), m.season());
            String wetter = m.weather() == WeatherForecast.Weather.KLAR ? "trocken" : m.weather().displayName();
            p.sendMessage(Component.text("✿ ", ACCENT)
                    .append(Component.text(Formate.uhr(m.hour(), m.minute()), NamedTextColor.WHITE))
                    .append(Component.text(" · " + Formate.wochentag(m.time().getDayOfWeek())
                            + " · " + m.season().displayName() + (m.cherryBlossom() ? T.t(" (Kirschblüte!)") : ""), SOFT)));
            p.sendMessage(Component.text(T.t("  Wetter: {0}{1}", wetter, (change >= 0 ? T.t(" – ändert sich gegen {0} Uhr", Formate.stunde(change)) : T.t(" – bleibt so"))), SOFT));
            p.sendMessage(Component.text(T.t("  Zeitzone: {0}", plugin.time().zone(p).getId()), SOFT));
            if (plugin.cafe() != null) {
                plugin.cafe().stand(p).ifPresent(s -> p.sendMessage(Component.text("  ☕ " + s, SOFT)));
            }
            return 1;
        }).orElse(0)));

        root.then(w("musik", "music")
                .executes(ctx -> player(ctx).map(p -> {
                    String now = plugin.music().playing(p).orElse(null);
                    String title = now == null ? "–" : plugin.sounds().find("musik." + now).map(Klang::title).orElse(now);
                    p.sendMessage(Component.text(T.t("♪ Es läuft: "), ACCENT).append(Component.text(title, NamedTextColor.WHITE)));
                    p.sendMessage(Component.text(T.t("  /pfote musik an|aus"), SOFT));
                    return 1;
                }).orElse(0))
                .then(w("an", "on").executes(ctx -> toggleMusic(plugin, ctx, true)))
                .then(w("aus", "off").executes(ctx -> toggleMusic(plugin, ctx, false)))
                .then(w("liste", "list").requires(PfoteCommand::admin).executes(ctx -> {
                    ctx.getSource().getSender().sendMessage(Component.text(T.t("Stücke: {0}", String.join(", ", plugin.sounds().musicIds())), SOFT));
                    return 1;
                }))
                .then(w("auto", "auto").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
                    plugin.music().force(p, null);
                    return 1;
                }).orElse(0)))
                .then(w("spiele", "play").requires(PfoteCommand::admin)
                        .then(Commands.argument("stueck", StringArgumentType.word())
                                .suggests((c, b) -> suggest(b, plugin.sounds().musicIds()))
                                .executes(ctx -> player(ctx).map(p -> {
                                    String id = StringArgumentType.getString(ctx, "stueck");
                                    if (!plugin.sounds().has("musik." + id)) {
                                        p.sendMessage(Component.text(T.t("Unbekanntes Stück: {0}", id), NamedTextColor.RED));
                                        return 0;
                                    }
                                    plugin.music().force(p, id);
                                    p.sendMessage(Component.text(T.t("♪ {0} (zurück mit /pfote musik auto)", plugin.sounds().get("musik." + id).title()), ACCENT));
                                    return 1;
                                }).orElse(0)))));

        root.then(w("ambiente", "ambience")
                .then(w("an", "on").executes(ctx -> toggleAmbience(plugin, ctx, true)))
                .then(w("aus", "off").executes(ctx -> toggleAmbience(plugin, ctx, false))));

        root.then(w("zeitzone", "timezone")
                .then(w("zuruecksetzen", "reset").executes(ctx -> player(ctx).map(p -> {
                    plugin.prefs().zone(p, null);
                    p.sendMessage(Component.text(T.t("Zeitzone zurückgesetzt auf {0}", plugin.config().zone().getId()), ACCENT));
                    return 1;
                }).orElse(0)))
                .then(Commands.argument("zone", StringArgumentType.greedyString())
                        .suggests((c, b) -> suggest(b, ZONES))
                        .executes(ctx -> player(ctx).map(p -> {
                            try {
                                ZoneId z = ZoneId.of(StringArgumentType.getString(ctx, "zone").trim());
                                plugin.prefs().zone(p, z);
                                plugin.clockService().apply(p);
                                p.sendMessage(Component.text(T.t("Deine Zeitzone ist jetzt {0}", z.getId()), ACCENT));
                                return 1;
                            } catch (DateTimeException e) {
                                p.sendMessage(Component.text(T.t("Unbekannte Zeitzone. Beispiel: Europe/Berlin"), NamedTextColor.RED));
                                return 0;
                            }
                        }).orElse(0))));

        root.then(w("pack", "pack").executes(ctx -> player(ctx).map(p -> {
            plugin.packs().send(p);
            return 1;
        }).orElse(0)));

        root.then(w("dialog", "dialog").requires(PfoteCommand::admin)
                .then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, plugin.dialogs().dialogs().keySet()))
                        .executes(ctx -> player(ctx).map(p -> plugin.dialogs().start(p,
                                StringArgumentType.getString(ctx, "id"), null, null) ? 1 : 0).orElse(0))));

        root.then(w("npc", "npc").requires(PfoteCommand::admin)
                .then(w("liste", "list").executes(ctx -> {
                    for (NpcDefinition d : plugin.npcs().registry().all()) {
                        ctx.getSource().getSender().sendMessage(Component.text("• " + d.id() + " – " + d.name() + " ("
                                + d.species() + ")" + (d.position() == null ? T.t(" – noch nicht platziert") : ""), SOFT));
                    }
                    return 1;
                }))
                .then(w("setzen", "set").then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, plugin.npcs().registry().all().stream().map(NpcDefinition::id).toList()))
                        .executes(ctx -> player(ctx).map(p -> {
                            String id = StringArgumentType.getString(ctx, "id");
                            if (plugin.npcs().registry().get(id).isEmpty()) {
                                p.sendMessage(Component.text(T.t("Unbekannter NPC: {0} (siehe npcs.yml)", id), NamedTextColor.RED));
                                return 0;
                            }
                            if (plugin.npcs().registry().hatFestenPlatz(id)) {
                                p.sendMessage(Component.text(T.t("{0} hat einen festen Platz in der Lindengasse. Verschieben geht dort über das Zeichen der Figur im Bauplan (figur oder figuren in lindengasse.yml).", id), NamedTextColor.RED));
                                return 0;
                            }
                            Location l = p.getLocation();
                            try {
                                plugin.npcs().registry().savePosition(id, new NpcDefinition.NpcPosition(l.getWorld().getName(),
                                        l.getX(), l.getY(), l.getZ(), l.getYaw()));
                            } catch (java.io.IOException e) {
                                p.sendMessage(Component.text(T.t("Konnte npcs.yml nicht speichern: {0}", e.getMessage()), NamedTextColor.RED));
                                return 0;
                            }
                            plugin.npcs().respawn(id);
                            p.sendMessage(Component.text(T.t("✿ {0} wohnt jetzt hier.", id), ACCENT));
                            return 1;
                        }).orElse(0)))));

        root.then(w("ort", "place").requires(PfoteCommand::admin)
                .then(w("setzen", "set").then(Commands.argument("id", StringArgumentType.word())
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
                                .then(Commands.argument("musik", StringArgumentType.word())
                                        .suggests((c, b) -> suggest(b, plugin.sounds().musicIds()))
                                        .executes(ctx -> player(ctx).map(p -> {
                                            plugin.savePlace(StringArgumentType.getString(ctx, "id"), p.getLocation(),
                                                    IntegerArgumentType.getInteger(ctx, "radius"),
                                                    StringArgumentType.getString(ctx, "musik"));
                                            p.sendMessage(Component.text(T.t("✿ Ort gespeichert."), ACCENT));
                                            return 1;
                                        }).orElse(0)))))));

        root.then(w("jahreszeiten", "seasons").requires(PfoteCommand::admin)
                .executes(ctx -> {
                    var seasons = plugin.seasons();
                    var cfg = plugin.config().seasons();
                    ctx.getSource().getSender().sendMessage(Component.text(T.t("✿ Jahreszeiten-Farben: {0}", (cfg.active() ? T.t("Welt {0}, Bereich {1}, Biom pfotenhain:{2}, {3} Chunks in Arbeit", cfg.world(), java.util.Arrays.toString(cfg.area()), seasons.current(), seasons.pending())
                            : T.t("aus (kein Bereich gesetzt)"))), ACCENT));
                    ctx.getSource().getSender().sendMessage(Component.text(
                            T.t("  /pfote jahreszeiten bereich <radius> – Bereich um dich herum färben"), SOFT));
                    return 1;
                })
                .then(w("bereich", "area").then(Commands.argument("radius", IntegerArgumentType.integer(16, 2048))
                        .executes(ctx -> player(ctx).map(p -> {
                            int r = IntegerArgumentType.getInteger(ctx, "radius");
                            Location l = p.getLocation();
                            plugin.saveSeasonArea(l.getWorld().getName(), List.of(l.getBlockX() - r, l.getBlockZ() - r,
                                    l.getBlockX() + r, l.getBlockZ() + r));
                            p.sendMessage(Component.text(T.t("✿ Jahreszeiten-Farben gelten jetzt in {0}×{1} Blöcken um dich herum. Die Chunks werden nach und nach umgefärbt.", (2 * r + 1), (2 * r + 1)), ACCENT));
                            return 1;
                        }).orElse(0)))));

        stadtBefehle(plugin, root);
        bewohnerBefehle(plugin, root);
        hausBefehle(plugin, root);
        postUndFeste(plugin, root);
        sammelBefehle(plugin, root);

        root.then(w("baumodus", "buildmode").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
            boolean an = plugin.staedte().baumodusUmschalten(p);
            p.sendMessage(Component.text(an
                    ? T.t("✿ Baumodus an: Du kannst überall alles verändern, auch Nachbarhäuser und die Lindengasse.")
                    : T.t("✿ Baumodus aus: Für dich gelten wieder dieselben Regeln wie für alle."), ACCENT));
            return 1;
        }).orElse(0)));

        root.then(w("neuladen", "reload").requires(PfoteCommand::admin).executes(ctx -> {
            plugin.reloadEverything();
            ctx.getSource().getSender().sendMessage(Component.text(T.t("✿ Pfotenhain neu geladen."), ACCENT));
            return 1;
        }));

        return root.build();
    }

    // ---- Eigene Stadt ---------------------------------------------------------------------------------

    private static void stadtBefehle(PfotenhainPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(w("stadt", "town")
                .executes(ctx -> player(ctx).map(p -> stadtInfo(plugin, p)).orElse(0))
                .then(w("gruenden", "found").executes(ctx -> player(ctx).map(p -> {
                    plugin.staedte().gruenden(p);
                    return 1;
                }).orElse(0)))
                .then(w("name", "name").then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(ctx -> player(ctx).map(p -> eigeneStadt(plugin, p).map(s -> {
                            String name = StringArgumentType.getString(ctx, "name");
                            if (!plugin.staedte().umbenennen(s, name)) {
                                p.sendMessage(Component.text(T.t("Der Name braucht 3 bis 20 Buchstaben (Leerzeichen und Bindestriche gehen auch)."), NamedTextColor.RED));
                                return 0;
                            }
                            p.sendMessage(Component.text(T.t("✿ Deine Stadt heißt jetzt {0}!", s.name()), ACCENT));
                            return 1;
                        }).orElse(0)).orElse(0))))
                .then(w("freund", "friend").then(Commands.argument("spieler", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, freundVorschlaege(plugin, c.getSource())))
                        .executes(ctx -> player(ctx).map(p -> eigeneStadt(plugin, p).map(s -> {
                            String name = StringArgumentType.getString(ctx, "spieler");
                            OfflinePlayer o = Bukkit.getOfflinePlayerIfCached(name);
                            if (o == null || o.getUniqueId().equals(p.getUniqueId())) {
                                p.sendMessage(Component.text(T.t("Unbekannter Spieler: {0}", name), NamedTextColor.RED));
                                return 0;
                            }
                            boolean jetzt = s.freundUmschalten(o.getUniqueId());
                            plugin.staedte().speichern();
                            String wer = o.getName() == null ? name : o.getName();
                            p.sendMessage(Component.text(jetzt ? T.t("✿ {0} ist jetzt dein Freund und darf in {1} bauen und graben.", wer, s.name())
                                    : T.t("✿ {0} ist nicht mehr auf deiner Freundesliste.", wer), ACCENT));
                            Player f = o.getPlayer();
                            if (f != null && jetzt) f.sendMessage(Component.text(T.t("✿ {0} hat dich zum Freund gemacht! Besuch: /pfote besuchen {1}", p.getName(), p.getName()), ACCENT));
                            return 1;
                        }).orElse(0)).orElse(0))))
                .then(w("tor", "gate").then(Commands.argument("zustand", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, TOR.keySet().stream()
                                .filter(z -> Sprache.englisch() != List.of("offen", "freunde", "zu").contains(z)).toList()))
                        .executes(ctx -> player(ctx).map(p -> eigeneStadt(plugin, p).map(s -> {
                            String z = TOR.get(StringArgumentType.getString(ctx, "zustand").toLowerCase(Locale.ROOT));
                            if (z == null) {
                                p.sendMessage(Component.text(T.t("Tor: offen, freunde oder zu"), NamedTextColor.RED));
                                return 0;
                            }
                            s.tor(Stadt.Tor.of(z));
                            plugin.staedte().speichern();
                            p.sendMessage(Component.text(T.t("✿ Tor von {0}: {1}.", s.name(), s.tor().text()), ACCENT));
                            return 1;
                        }).orElse(0)).orElse(0))))
                // Stadtmappe: Bericht, Bauprojekte, Charta, Bauwerke (die Stadt, in der man steht, sonst die eigene)
                .then(w("mappe", "folder").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> plugin.tafel().mappe(p, s))).orElse(0)))
                .then(w("projekte", "projects").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> plugin.projekte().katalogMenue(p, s))).orElse(0)))
                .then(w("charta", "charter").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> plugin.tafel().charta(p, s))).orElse(0)))
                .then(w("bericht", "report").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> plugin.tafel().bericht(p, s))).orElse(0)))
                .then(w("bauwerke", "structures").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s ->
                        plugin.projekte().stand(s).forEach(z -> p.sendMessage(z)))).orElse(0)))
                // Für Admins zum Ausprobieren
                .then(w("bauen", "build").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> {
                    var b = s.gemeinde().baustelle();
                    if (b.isEmpty()) {
                        p.sendMessage(Component.text(T.t("In {0} gibt es keine Baustelle.", s.name()), NamedTextColor.RED));
                        return;
                    }
                    plugin.projekte().errichten(s, b.get().nr()).thenAccept(ok -> p.sendMessage(ok
                            ? Component.text(T.t("✿ Bruno hat sofort gebaut."), ACCENT)
                            : Component.text(T.t("Das ging nicht, siehe Server-Log."), NamedTextColor.RED)));
                })).orElse(0)))
                .then(w("zaehlen", "count").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> {
                    p.sendMessage(Component.text(T.t("✿ Mira zählt nach …"), SOFT));
                    plugin.berichte().jetztZaehlen(s).thenAccept(b -> {
                        if (b == null) {
                            p.sendMessage(Component.text(T.t("Mira zählt dort gerade schon."), NamedTextColor.RED));
                        } else {
                            p.sendMessage(Component.text(T.t("✿ {0}: {1} Bäume, {2} Blumen, {3} Treibgut, {4} Bauwerke = {5} Punkte, {6} Pfoten", s.name(), b.baeume(), b.blumen(), b.treibgut(), b.bauwerke(), b.summe(), b.pfoten()), ACCENT));
                        }
                    });
                })).orElse(0)))
                .then(w("treibgut", "flotsam").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> {
                    int n = plugin.berichte().treibgutJetzt(s);
                    p.sendMessage(Component.text(T.t("✿ {0} Stück Treibgut angespült (zusammen {1}).", n, s.gemeinde().treibgut().size()), ACCENT));
                })).orElse(0)))
                .then(w("tafel", "board").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s ->
                        plugin.tafel().aufstellen(s).thenAccept(ok -> {
                            if (ok) plugin.tafel().beschriften(s);
                            p.sendMessage(ok ? Component.text(T.t("✿ Die Stadttafel steht."), ACCENT)
                                    : Component.text(T.t("Am Platz ist kein Raum für die Stadttafel."), NamedTextColor.RED));
                        }))).orElse(0)))
                .then(w("regel", "rule").requires(PfoteCommand::admin).then(Commands.argument("regel", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, java.util.Arrays.stream(Charta.values()).map(Charta::id).toList()))
                        .executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> {
                            var c = Charta.von(StringArgumentType.getString(ctx, "regel"));
                            if (c.isEmpty()) {
                                p.sendMessage(Component.text(T.t("Regeln: fundgrube, anglerglueck, nachbarschaft, fleiss, wildblumen"), NamedTextColor.RED));
                                return;
                            }
                            s.gemeinde().regelSofort(c.get());
                            plugin.staedte().speichern();
                            plugin.tafel().beschriften(s);
                            p.sendMessage(Component.text(T.t("✿ In {0} gilt ab sofort „{1}“.", s.name(), c.get().anzeigename()), ACCENT));
                        })).orElse(0)))));

        root.then(w("heim", "home").executes(ctx -> player(ctx).map(p -> {
            plugin.staedte().heim(p);
            return 1;
        }).orElse(0)));

        root.then(w("dorf", "village")
                .executes(ctx -> player(ctx).map(p -> {
                    plugin.staedte().insDorf(p);
                    return 1;
                }).orElse(0))
                .then(w("setzen", "set").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
                    plugin.staedte().dorfSetzen(p.getLocation());
                    p.sendMessage(Component.text(T.t("✿ Hier kommt man jetzt im Dorf an. Eine Glocke in der Nähe öffnet das Reisemenü."), ACCENT));
                    return 1;
                }).orElse(0))));

        root.then(w("lindengasse", "lane")
                .executes(ctx -> player(ctx).map(p -> {
                    plugin.gasse().reisen(p);
                    return 1;
                }).orElse(0))
                .then(w("liste", "list").requires(PfoteCommand::admin).executes(ctx -> {
                    var sender = ctx.getSource().getSender();
                    sender.sendMessage(Component.text(T.t("✿ Häuser der Lindengasse:"), ACCENT));
                    for (String zeile : plugin.gasse().uebersicht()) sender.sendMessage(Component.text("• " + zeile, SOFT));
                    return 1;
                }))
                .then(w("bauen", "build").requires(PfoteCommand::admin)
                        .executes(ctx -> gasseBauen(plugin, ctx.getSource(), null))
                        .then(Commands.argument("haus", StringArgumentType.word())
                                .suggests((c, b) -> suggest(b, plugin.gasse().hausIds()))
                                .executes(ctx -> gasseBauen(plugin, ctx.getSource(), StringArgumentType.getString(ctx, "haus"))))));

        root.then(w("wolkeninsel", "cloudisland").requires(PfoteCommand::admin)
                .executes(ctx -> {
                    var sender = ctx.getSource().getSender();
                    var insel = plugin.insel();
                    if (insel == null || !insel.aktiv()) {
                        sender.sendMessage(Component.text(T.t("Die Wolkeninsel ist aus (wolkeninsel.aktiv) oder die Lindengasse fehlt."),
                                NamedTextColor.RED));
                        return 0;
                    }
                    List<String> zeilen = insel.uebersicht();
                    sender.sendMessage(Component.text(T.t("✿ Ausflüge zur Wolkeninsel:"), ACCENT));
                    if (zeilen.isEmpty()) sender.sendMessage(Component.text(T.t("  Gerade ist niemand unterwegs."), SOFT));
                    zeilen.forEach(z -> sender.sendMessage(Component.text("• " + z, SOFT)));
                    return 1;
                })
                .then(w("probeflug", "testflight").executes(ctx -> player(ctx).map(p -> {
                    if (plugin.insel() == null || !plugin.insel().probeflug(p)) {
                        p.sendMessage(Component.text(T.t("Gerade geht kein Probeflug (Insel aus, schon unterwegs oder alle Inseln besucht)."),
                                NamedTextColor.RED));
                        return 0;
                    }
                    p.sendMessage(Component.text(T.t("✿ Probeflug zur Wolkeninsel, ohne Preis und ohne Tagesgrenze."), ACCENT));
                    return 1;
                }).orElse(0))));

        root.then(w("besuchen", "visit").then(Commands.argument("wen", StringArgumentType.greedyString())
                .suggests((c, b) -> suggest(b, besuchsziele(plugin, c.getSource())))
                .executes(ctx -> player(ctx).map(p -> {
                    String wen = StringArgumentType.getString(ctx, "wen");
                    var s = plugin.staedte().suchen(wen);
                    if (s.isEmpty()) {
                        p.sendMessage(Component.text(T.t("Keine Stadt gefunden: {0}", wen), NamedTextColor.RED));
                        return 0;
                    }
                    plugin.staedte().besuchen(p, s.get());
                    return 1;
                }).orElse(0))));
    }

    private static void bewohnerBefehle(PfotenhainPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(w("bewohner", "neighbors")
                .executes(ctx -> player(ctx).map(p -> {
                    var s = hierOderEigene(plugin, p);
                    if (s.isEmpty()) {
                        p.sendMessage(Component.text(T.t("✿ Hier wohnt niemand. Gründe eine Stadt mit /pfote stadt gruenden"), ACCENT));
                        return 0;
                    }
                    List<String> zeilen = plugin.bewohner().liste(s.get(), p);
                    p.sendMessage(Component.text(T.t("✿ Nachbarn in {0} ({1})", s.get().name(), zeilen.size()), ACCENT));
                    if (zeilen.isEmpty()) p.sendMessage(Component.text(T.t("  Noch niemand. Bald zieht jemand ein!"), SOFT));
                    zeilen.forEach(z -> p.sendMessage(Component.text("  " + z, SOFT)));
                    return 1;
                }).orElse(0))
                .then(w("liste", "list").requires(PfoteCommand::admin).executes(ctx -> {
                    var k = plugin.bewohner().katalog();
                    ctx.getSource().getSender().sendMessage(Component.text(T.t("✿ Alle {0} Nachbarn:", k.alle().size()), ACCENT));
                    k.alle().forEach(b -> ctx.getSource().getSender().sendMessage(
                            Component.text("  " + b.id() + " – " + dev.pfotenhain.bewohner.BewohnerKatalog.kurz(b), SOFT)));
                    return 1;
                }))
                .then(w("einziehen", "movein").requires(PfoteCommand::admin)
                        .executes(ctx -> player(ctx).map(p -> einziehen(plugin, p, null)).orElse(0))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> suggest(b, plugin.bewohner().katalog().ids()))
                                .executes(ctx -> player(ctx).map(p -> einziehen(plugin, p, StringArgumentType.getString(ctx, "id"))).orElse(0))))
                .then(w("ausziehen", "moveout").requires(PfoteCommand::admin)
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> suggest(b, c.getSource().getExecutor() instanceof Player p
                                        ? hierOderEigene(plugin, p).map(s -> s.nachbarn().stream().map(Stadt.Nachbar::id).toList()).orElse(List.of())
                                        : List.of()))
                                .executes(ctx -> player(ctx).map(p -> hierOderEigene(plugin, p).map(s -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    if (!plugin.bewohner().ausziehen(s, id)) {
                                        p.sendMessage(Component.text(T.t("{0} wohnt nicht in {1}.", id, s.name()), NamedTextColor.RED));
                                        return 0;
                                    }
                                    p.sendMessage(Component.text(T.t("✿ {0} ist aus {1} ausgezogen.", id, s.name()), ACCENT));
                                    return 1;
                                }).orElse(0)).orElse(0))))
                .then(w("umzug", "relocate").requires(PfoteCommand::admin)
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> suggest(b, c.getSource().getExecutor() instanceof Player p
                                        ? hierOderEigene(plugin, p).map(s -> s.nachbarn().stream().map(Stadt.Nachbar::id).toList()).orElse(List.of())
                                        : List.of()))
                                .executes(ctx -> player(ctx).map(p -> hierOderEigene(plugin, p).map(s -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    if (!plugin.bewohner().umzugFragen(s, id)) {
                                        p.sendMessage(Component.text(T.t("{0} wohnt nicht in {1}.", id, s.name()), NamedTextColor.RED));
                                        return 0;
                                    }
                                    p.sendMessage(Component.text(T.t("✿ {0} möchte jetzt mit der Gründer:in von {1} über einen Umzug sprechen. Ohne Ja zieht niemand aus.", id, s.name()), ACCENT));
                                    return 1;
                                }).orElse(0)).orElse(0)))));
    }

    // ---- Post, Feste, Geburtstag ------------------------------------------------------------------------


    private static void postUndFeste(PfotenhainPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(w("post", "mail")
                .executes(ctx -> player(ctx).map(p -> {
                    p.sendMessage(Component.text(T.t("✉ Deine Post"), ACCENT));
                    plugin.post().stand(p).forEach(z -> p.sendMessage(Component.text("  " + z, SOFT)));
                    p.sendMessage(Component.text(T.t("  Briefe schreibst du in ein Buch mit Feder und gibst sie bei Otto im Dorf ab."), SOFT));
                    return 1;
                }).orElse(0))
                .then(w("zustellen", "deliver").requires(PfoteCommand::admin).executes(ctx -> {
                    int n = plugin.post().sofortZustellen();
                    ctx.getSource().getSender().sendMessage(Component.text(T.t("✉ {0} Briefe sofort zugestellt.", n), ACCENT));
                    return 1;
                }))
                .then(w("briefkasten", "mailbox").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
                    plugin.post().oeffnen(p);
                    return 1;
                }).orElse(0))));

        root.then(w("fest", "festivals")
                .executes(ctx -> player(ctx).map(p -> {
                    var laufend = plugin.feste().laufend(p).stream().map(l -> l.fest().id()).toList();
                    p.sendMessage(Component.text(T.t("✿ Feste im Jahr"), ACCENT));
                    for (var f : plugin.feste().kalender().feste()) {
                        p.sendMessage(Component.text("  " + f.name() + " – " + festZeit(f) + (laufend.contains(f.id()) ? T.t("  (jetzt!)") : ""),
                                laufend.contains(f.id()) ? ACCENT : SOFT));
                    }
                    return 1;
                }).orElse(0))
                .then(w("test", "test").requires(PfoteCommand::admin)
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> suggest(b, plugin.feste().kalender().feste().stream().map(f -> f.id()).toList()))
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    var f = plugin.feste().ausprobieren(id, java.time.Duration.ofMinutes(10));
                                    if (f.isEmpty()) {
                                        ctx.getSource().getSender().sendMessage(Component.text(T.t("Unbekanntes Fest: {0}", id), NamedTextColor.RED));
                                        return 0;
                                    }
                                    ctx.getSource().getSender().sendMessage(Component.text(T.t("✿ {0} läuft jetzt 10 Minuten lang zum Ausprobieren (Briefe dazu einmal im Jahr).", f.get().name()), ACCENT));
                                    return 1;
                                }))));

        root.then(w("geburtstag", "birthday")
                .executes(ctx -> player(ctx).map(p -> {
                    String g = plugin.staende().get(p).geburtstag();
                    if (g == null) {
                        p.sendMessage(Component.text(T.t("✿ Trag deinen Geburtstag ein, dann wird an dem Tag im Dorf gefeiert: "), ACCENT)
                                .append(Component.text(T.t("/pfote geburtstag TT.MM. (z. B. 24.12.)"), SOFT)));
                    } else {
                        p.sendMessage(Component.text(T.t("✿ Dein Geburtstag: {0}", Formate.tagMonat(java.time.MonthDay.parse("--" + g))), ACCENT));
                    }
                    return 1;
                }).orElse(0))
                .then(Commands.argument("datum", StringArgumentType.word())
                        .executes(ctx -> player(ctx).map(p -> geburtstag(plugin, p, p, StringArgumentType.getString(ctx, "datum"))).orElse(0))
                        .then(Commands.argument("spieler", io.papermc.paper.command.brigadier.argument.ArgumentTypes.player())
                                .requires(PfoteCommand::admin)
                                .executes(ctx -> {
                                    Player ziel = ctx.getArgument("spieler", io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver.class)
                                            .resolve(ctx.getSource()).getFirst();
                                    return geburtstag(plugin, ctx.getSource().getSender(), ziel, StringArgumentType.getString(ctx, "datum"));
                                }))));
    }

    /** "am 11. November ab 16 Uhr", "1. April bis 10. April" (ein Abend über Mitternacht zählt als ein Tag). */
    static String festZeit(dev.pfotenhain.fest.Fest f) {
        java.time.LocalDateTime b = f.beginn(2001);
        java.time.LocalDateTime e = f.ende(2001);
        java.time.LocalTime fuenf = java.time.LocalTime.of(5, 0);
        java.time.LocalDate letzter = e.toLocalTime().isAfter(fuenf) ? e.toLocalDate() : e.toLocalDate().minusDays(1);
        if (!letzter.isAfter(b.toLocalDate())) {
            java.time.LocalTime ab = b.toLocalTime();
            String zeit = ab.equals(fuenf) ? "" : T.t(" ab {0} Uhr", Formate.stunde(ab.getHour(), ab.getMinute()));
            return T.t("am {0}{1}", Formate.tagMonat(b), zeit);
        }
        return T.t("{0} bis {1}", Formate.tagMonat(b), Formate.tagMonat(letzter));
    }

    /** "24.12." oder "24.12" (Tag.Monat) oder "12/24" (Monat/Tag) als Tag im Jahr, sonst leer. */
    static java.util.Optional<java.time.MonthDay> geburtstag(String eingabe) {
        String e = eingabe.trim();
        java.util.regex.Matcher de = java.util.regex.Pattern.compile("(\\d{1,2})\\.(\\d{1,2})\\.?").matcher(e);
        java.util.regex.Matcher en = java.util.regex.Pattern.compile("(\\d{1,2})/(\\d{1,2})").matcher(e);
        try {
            if (de.matches()) return java.util.Optional.of(java.time.MonthDay.of(Integer.parseInt(de.group(2)), Integer.parseInt(de.group(1))));
            if (en.matches()) return java.util.Optional.of(java.time.MonthDay.of(Integer.parseInt(en.group(1)), Integer.parseInt(en.group(2))));
        } catch (DateTimeException ex) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.empty();
    }

    /** Geburtstag von p eintragen; nur einmal, Admins dürfen ändern (auch für andere). */
    private static int geburtstag(PfotenhainPlugin plugin, org.bukkit.command.CommandSender wer, Player p, String eingabe) {
        java.util.Optional<java.time.MonthDay> gelesen = geburtstag(eingabe);
        if (gelesen.isEmpty()) {
            wer.sendMessage(Component.text(T.t("Bitte so: /pfote geburtstag 24.12."), NamedTextColor.RED));
            return 0;
        }
        java.time.MonthDay tag = gelesen.get();
        var st = plugin.staende().get(p);
        if (st.geburtstag() != null && !wer.hasPermission("pfotenhain.admin")) {
            wer.sendMessage(Component.text(T.t("Dein Geburtstag steht schon fest: {0}. Falls er nicht stimmt, kann ein Admin ihn ändern.", Formate.tagMonat(java.time.MonthDay.parse("--" + st.geburtstag()))), NamedTextColor.RED));
            return 0;
        }
        st.geburtstag(String.format("%02d-%02d", tag.getMonthValue(), tag.getDayOfMonth()));
        String datum = Formate.tagMonat(tag);
        if (wer != p) wer.sendMessage(Component.text(T.t("✿ Geburtstag von {0}: {1}", p.getName(), datum), ACCENT));
        p.sendMessage(Component.text(T.t("✿ Gemerkt! Am {0} wird im Dorf an dich gedacht.", datum), ACCENT));
        return 1;
    }

    // ---- Haus -----------------------------------------------------------------------------------------

    private static void hausBefehle(PfotenhainPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(w("haus", "house")
                .executes(ctx -> player(ctx).map(p -> {
                    var s = plugin.staedte().stadt(p.getUniqueId());
                    if (s.isEmpty()) {
                        p.sendMessage(Component.text(T.t("✿ Du hast noch kein Haus. Gründe eine Stadt mit /pfote stadt gruenden"), ACCENT));
                        return 0;
                    }
                    p.sendMessage(Component.text(T.t("✿ Dein Zuhause in {0}", s.get().name()), ACCENT));
                    plugin.haus().stand(s.get()).forEach(z -> p.sendMessage(Component.text("  ").append(z)));
                    plugin.bank().stand(p).forEach(z -> p.sendMessage(Component.text("  ").append(z)));
                    p.sendMessage(Component.text(T.t("  Tapezieren: Schleichen + Rechtsklick mit einem Block auf Wand, Boden oder Decke"), SOFT));
                    return 1;
                }).orElse(0))
                .then(w("stufe", "stage").requires(PfoteCommand::admin)
                        .then(Commands.argument("stufe", IntegerArgumentType.integer(1, Hausstufe.values().length))
                                .executes(ctx -> player(ctx).map(p -> {
                                    Hausstufe ziel = Hausstufe.von(IntegerArgumentType.getInteger(ctx, "stufe") - 1);
                                    return hausBauen(plugin, p, ziel);
                                }).orElse(0))))
                .then(w("fertig", "finish").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
                    var s = hierOderEigene(plugin, p);
                    if (s.isEmpty() || s.get().ausbau() == null) {
                        p.sendMessage(Component.text(T.t("Hier baut Bruno gerade nichts."), NamedTextColor.RED));
                        return 0;
                    }
                    return hausBauen(plugin, p, s.get().ausbau());
                }).orElse(0)))
                .then(w("rein", "enter").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
                    var s = hierOderEigene(plugin, p);
                    if (s.isEmpty() || !s.get().gebaut()) {
                        p.sendMessage(Component.text(T.t("Stell dich in eine Stadt mit Haus."), NamedTextColor.RED));
                        return 0;
                    }
                    plugin.haus().herein(p, s.get());
                    return 1;
                }).orElse(0))));
    }

    /** Admin: Haus der Stadt hier (oder der eigenen) sofort auf eine Stufe bringen. */
    private static int hausBauen(PfotenhainPlugin plugin, Player p, Hausstufe ziel) {
        var st = hierOderEigene(plugin, p);
        if (st.isEmpty() || !st.get().gebaut()) {
            p.sendMessage(Component.text(T.t("Stell dich in eine Stadt mit Haus (oder gründe eine)."), NamedTextColor.RED));
            return 0;
        }
        Stadt s = st.get();
        p.sendMessage(Component.text(T.t("✿ Bruno baut das Haus in {0} um: {1} …", s.name(), ziel.anzeigename()), SOFT));
        plugin.haus().ausbauen(s, ziel).thenAccept(ok -> {
            if (!p.isOnline()) return;
            p.sendMessage(ok ? Component.text(T.t("✿ Fertig: {0}", ziel.anzeigename()), ACCENT)
                    : Component.text(T.t("Das ging nicht (wird gerade schon gebaut?). Mehr steht im Server-Log."), NamedTextColor.RED));
        });
        return 1;
    }

    private static int einziehen(PfotenhainPlugin plugin, Player p, String id) {
        var s = hierOderEigene(plugin, p);
        if (s.isEmpty()) {
            p.sendMessage(Component.text(T.t("Stell dich in eine Stadt (oder gründe eine)."), NamedTextColor.RED));
            return 0;
        }
        dev.pfotenhain.bewohner.Bewohner wunsch = null;
        if (id != null) {
            var b = plugin.bewohner().katalog().bewohner(id);
            if (b.isEmpty()) {
                p.sendMessage(Component.text(T.t("Unbekannt: {0} (siehe /pfote bewohner liste)", id), NamedTextColor.RED));
                return 0;
            }
            wunsch = b.get();
        }
        var neu = plugin.bewohner().einziehen(s.get(), 1, wunsch);
        if (neu.isEmpty()) {
            p.sendMessage(Component.text(T.t("Niemand ist eingezogen: kein Grundstück frei oder schon da."), NamedTextColor.RED));
            return 0;
        }
        p.sendMessage(Component.text(T.t("✿ {0} zieht nach {1}.", dev.pfotenhain.bewohner.BewohnerKatalog.kurz(neu.getFirst()), s.get().name()), ACCENT));
        return 1;
    }

    /** Die Stadt, in der man steht, sonst die eigene. */
    private static java.util.Optional<Stadt> hierOderEigene(PfotenhainPlugin plugin, Player p) {
        var hier = plugin.staedte().stadtBei(p.getLocation());
        return hier.isPresent() ? hier : plugin.staedte().stadt(p.getUniqueId());
    }

    private static int stadtInfo(PfotenhainPlugin plugin, Player p) {
        var s = plugin.staedte().stadt(p.getUniqueId());
        if (s.isEmpty()) {
            p.sendMessage(Component.text(T.t("✿ Du hast noch keine eigene Stadt."), ACCENT));
            p.sendMessage(Component.text(T.t("  Sprich mit Mira im Rathaus oder nutze /pfote stadt gruenden"), SOFT));
            return 1;
        }
        Stadt st = s.get();
        List<String> freunde = new ArrayList<>();
        for (UUID id : st.freunde()) {
            String n = Bukkit.getOfflinePlayer(id).getName();
            freunde.add(n == null ? id.toString().substring(0, 8) : n);
        }
        p.sendMessage(Component.text("✿ " + st.name(), ACCENT).append(Component.text(T.t(" · gegründet am {0}", Formate.datumKurz(st.gegruendet())), SOFT)));
        p.sendMessage(Component.text(T.t("  Tor: {0}", st.tor().text()), SOFT));
        p.sendMessage(Component.text(T.t("  Freunde: {0}", (freunde.isEmpty() ? T.t("noch keine") : String.join(", ", freunde))), SOFT));
        var bericht = st.gemeinde().bericht();
        var regel = st.gemeinde().regel(plugin.spieltag());
        p.sendMessage(Component.text(T.t("  Stadtbericht: {0}", (bericht == null ? T.t("noch keiner")
                : T.t("{0} ({1} von 5 Pfoten)", dev.pfotenhain.gemeinde.Stadtbericht.pfotenText(bericht.pfoten()), bericht.pfoten()))), SOFT));
        p.sendMessage(Component.text(T.t("  Charta: {0} · Bauwerke: {1}", (regel == null ? T.t("noch keine Regel") : regel.anzeigename()), st.gemeinde().fertige().size()), SOFT));
        p.sendMessage(Component.text(T.t("  /pfote stadt name <Name> · freund <Spieler> · tor offen|freunde|zu"), SOFT));
        p.sendMessage(Component.text(T.t("  /pfote stadt mappe · projekte · charta · bericht · bauwerke"), SOFT));
        return 1;
    }

    /** Für die Stadt, in der man gerade steht (sonst die eigene), etwas tun. */
    /** Baut ein Haus der Lindengasse (oder alle) neu, auch wenn sich der Plan nicht geändert hat. */
    private static int gasseBauen(PfotenhainPlugin plugin, CommandSourceStack src, String haus) {
        var sender = src.getSender();
        if (!plugin.gasse().aktiv()) {
            sender.sendMessage(Component.text(T.t("Die Lindengasse ist ausgeschaltet (lindengasse.aktiv)."), NamedTextColor.RED));
            return 0;
        }
        if (haus != null && !plugin.gasse().hausIds().contains(haus)) {
            sender.sendMessage(Component.text(T.t("Kein Haus mit der ID {0} (siehe /pfote lindengasse liste).", haus), NamedTextColor.RED));
            return 0;
        }
        sender.sendMessage(Component.text(T.t("✿ Baue {0} neu …", (haus == null ? T.t("alle Häuser") : haus)), SOFT));
        plugin.gasse().bauen(haus, true).thenAccept(n -> sender.sendMessage(Component.text(T.t("✿ Fertig: {0}{1} neu gebaut.", n, (n == 1 ? T.t(" Haus") : T.t(" Häuser"))), ACCENT)));
        return 1;
    }

    private static int mitStadt(PfotenhainPlugin plugin, Player p, java.util.function.Consumer<Stadt> was) {
        var s = hierOderEigene(plugin, p);
        if (s.isEmpty()) {
            p.sendMessage(Component.text(T.t("✿ Du hast noch keine eigene Stadt. Gründe eine mit /pfote stadt gruenden"), ACCENT));
            return 0;
        }
        was.accept(s.get());
        return 1;
    }

    private static java.util.Optional<Stadt> eigeneStadt(PfotenhainPlugin plugin, Player p) {
        var s = plugin.staedte().stadt(p.getUniqueId());
        if (s.isEmpty()) p.sendMessage(Component.text(T.t("Du hast noch keine eigene Stadt (/pfote stadt gruenden)."), NamedTextColor.RED));
        return s;
    }

    private static List<String> freundVorschlaege(PfotenhainPlugin plugin, CommandSourceStack src) {
        List<String> namen = new ArrayList<>();
        Bukkit.getOnlinePlayers().forEach(o -> namen.add(o.getName()));
        if (src.getExecutor() instanceof Player p) {
            plugin.staedte().stadt(p.getUniqueId()).ifPresent(s -> s.freunde().forEach(id -> {
                String n = Bukkit.getOfflinePlayer(id).getName();
                if (n != null && !namen.contains(n)) namen.add(n);
            }));
            namen.remove(p.getName());
        }
        return namen;
    }

    private static List<String> besuchsziele(PfotenhainPlugin plugin, CommandSourceStack src) {
        UUID ich = src.getExecutor() instanceof Player p ? p.getUniqueId() : null;
        List<String> ziele = new ArrayList<>();
        for (Stadt s : plugin.staedte().alle()) {
            if (ich != null && (s.besitzer().equals(ich) || !s.darfBesuchen(ich)) && !src.getSender().hasPermission(StadtService.ADMIN)) continue;
            ziele.add(s.besitzerName());
        }
        return ziele;
    }

    // ---- Geld, Sammlung, Verwaltung ------------------------------------------------------------------

    private static void sammelBefehle(PfotenhainPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(w("geldbeutel", "wallet").executes(ctx -> player(ctx).map(p -> {
            p.sendMessage(Component.text(T.t("✿ Im Geldbeutel: "), ACCENT)
                    .append(Component.text(Eicheln.text(plugin.geldbeutel().stand(p)), Geldbeutel.FARBE)));
            plugin.bank().stand(p).forEach(z -> p.sendMessage(Component.text("  ").append(z)));
            return 1;
        }).orElse(0)));

        root.then(w("sammlung", "collection").executes(ctx -> player(ctx).map(p -> {
            plugin.museum().sammlung(p, ItemDef.Gruppe.FISCH);
            return 1;
        }).orElse(0)));

        root.then(w("wettbewerb", "contest")
                .executes(ctx -> player(ctx).map(p -> {
                    plugin.wettbewerbe().stand(p).forEach(p::sendMessage);
                    return 1;
                }).orElse(0))
                .then(w("wachsen", "grow").requires(PfoteCommand::admin)
                        .then(Commands.argument("tage", IntegerArgumentType.integer(1, 60)).executes(ctx -> player(ctx).map(p -> {
                            int tage = IntegerArgumentType.getInteger(ctx, "tage");
                            p.sendMessage(plugin.wettbewerbe().wachsen(p, tage)
                                    .map(kg -> Component.text(T.t("✿ Dein Riesenkürbis wiegt jetzt etwa {0}.", kg), ACCENT))
                                    .orElse(Component.text(T.t("Du hast gerade keinen wachsenden Riesenkürbis."), NamedTextColor.RED)));
                            return 1;
                        }).orElse(0))))
                .then(w("probe", "trial").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
                    p.sendMessage(plugin.wettbewerbe().probe(p)
                            ? Component.text(T.t("✿ Probe-Samen: In der eigenen Stadt säen, mit /pfote wettbewerb wachsen <tage> wachsen lassen, /pfote fest test kuerbiswiegen starten und bei Wilma wiegen. /pfote wettbewerb auswerten schickt danach die Briefe. Zählt nicht für den echten Wettbewerb."), ACCENT)
                            : Component.text(T.t("Es wächst schon ein Riesenkürbis von dir, oder in feste.yml steht kein Kürbiswiegen."),
                            NamedTextColor.RED));
                    return 1;
                }).orElse(0)))
                .then(w("auswerten", "evaluate").requires(PfoteCommand::admin).executes(ctx -> {
                    List<String> erledigt = plugin.wettbewerbe().auswertenSofort();
                    ctx.getSource().getSender().sendMessage(Component.text(erledigt.isEmpty()
                            ? T.t("Nichts auszuwerten: Die Wettbewerbe sind schon ausgewertet oder noch nicht dran, und es läuft keine Probe.")
                            : T.t("Ausgewertet: {0}. Die Briefe kommen mit der nächsten Post.", String.join(", ", erledigt)), ACCENT));
                    return 1;
                })));

        root.then(w("muster", "patterns")
                .executes(ctx -> player(ctx).map(p -> {
                    plugin.muster().meine(p);
                    return 1;
                }).orElse(0))
                .then(w("pruefen", "review").requires(PfoteCommand::admin).executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    s.sendMessage(plugin.muster().pruefLink(s).orElse(Component.text(
                            T.t("Die Muster-Leinwand läuft nicht (muster.aktiv oder der Webserver). Prüfen geht trotzdem: /pfote muster liste, ansehen, freigeben, ablehnen."), NamedTextColor.RED)));
                    return 1;
                }))
                .then(w("liste", "list").requires(PfoteCommand::admin).executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    List<Muster> wartend = plugin.muster().wartende();
                    s.sendMessage(Component.text(T.t("✿ Muster: {0} warten auf Prüfung, {1} im Musterbuch.", wartend.size(), plugin.muster().imBuch()), ACCENT));
                    for (Muster m : wartend) {
                        String name = m.pruefung().map(Muster.Fassung::name).orElse(m.name());
                        s.sendMessage(Component.text(T.t("  #{0} „{1}“ von {2} ", m.id(), name, m.besitzerName()), NamedTextColor.WHITE)
                                .append(Component.text(T.t("[ansehen]"), ACCENT)
                                        .clickEvent(ClickEvent.runCommand(T.t("/pfote muster ansehen {0}", m.id()))))
                                .append(Component.text(T.t(" [freigeben]"), NamedTextColor.GREEN)
                                        .clickEvent(ClickEvent.suggestCommand(T.t("/pfote muster freigeben {0}", m.id()))))
                                .append(Component.text(T.t(" [ablehnen]"), NamedTextColor.RED)
                                        .clickEvent(ClickEvent.suggestCommand(T.t("/pfote muster ablehnen {0}", m.id())))));
                    }
                    return 1;
                }))
                .then(w("ansehen", "view").requires(PfoteCommand::admin)
                        .then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(ctx -> player(ctx).map(p -> {
                            int id = IntegerArgumentType.getInteger(ctx, "id");
                            plugin.muster().vorschau(id).ifPresentOrElse(
                                    karte -> {
                                        p.getInventory().addItem(karte).values()
                                                .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
                                        p.sendMessage(Component.text(T.t("✿ Vorschau von Muster #{0} ist in deinem Inventar (in die Hand nehmen zum Ansehen).", id), ACCENT));
                                    },
                                    () -> p.sendMessage(Component.text(T.t("Muster #{0} gibt es nicht.", id), NamedTextColor.RED)));
                            return 1;
                        }).orElse(0))))
                .then(musterEntscheidung("freigeben", "approve", T.t("ist freigegeben und steht im Musterbuch."),
                        T.t("wartet nicht auf Prüfung (oder gibt es nicht)."), (id, von) -> plugin.muster().freigeben(id, von)))
                .then(musterEntscheidung("ablehnen", "reject", T.t("ist abgelehnt. Sasha schreibt der Person."),
                        T.t("wartet nicht auf Prüfung (oder gibt es nicht)."), (id, von) -> plugin.muster().ablehnen(id, von)))
                .then(musterEntscheidung("entfernen", "remove", T.t("ist entfernt, alle Karten davon sind jetzt leer."),
                        T.t("gibt es nicht."), (id, von) -> plugin.muster().entfernen(id, von))));

        root.then(w("melden", "report")
                .executes(ctx -> player(ctx).map(p -> {
                    plugin.melden().menue(p, 0);
                    return 1;
                }).orElse(0))
                .then(Commands.argument("spieler", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, Bukkit.getOnlinePlayers().stream().map(Player::getName).toList()))
                        .executes(ctx -> player(ctx).map(p -> {
                            plugin.melden().melden(p, StringArgumentType.getString(ctx, "spieler"), "");
                            return 1;
                        }).orElse(0))
                        .then(Commands.argument("was", StringArgumentType.greedyString()).executes(ctx -> player(ctx).map(p -> {
                            plugin.melden().melden(p, StringArgumentType.getString(ctx, "spieler"),
                                    StringArgumentType.getString(ctx, "was"));
                            return 1;
                        }).orElse(0)))));

        root.then(w("meldungen", "reports").requires(PfoteCommand::admin)
                .executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    if (s instanceof Player p) plugin.melden().uebersicht(p, false, 0);
                    else plugin.melden().liste(s);
                    return 1;
                })
                .then(w("liste", "list").executes(ctx -> {
                    plugin.melden().liste(ctx.getSource().getSender());
                    return 1;
                }))
                .then(w("erledigt", "done").then(Commands.argument("nummer", IntegerArgumentType.integer(1)).executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    int id = IntegerArgumentType.getInteger(ctx, "nummer");
                    boolean ok = plugin.melden().erledigen(id, s.getName());
                    s.sendMessage(Component.text(T.t("Meldung #{0}{1}", id, (ok ? T.t(" ist erledigt. Mira bedankt sich per Brief.")
                            : T.t(" gibt es nicht oder ist schon erledigt."))), ok ? ACCENT : NamedTextColor.RED));
                    return ok ? 1 : 0;
                }))));

        root.then(w("tagebuch", "diary").executes(ctx -> player(ctx).map(p -> {
            plugin.tagebuch().oeffnen(p);
            return 1;
        }).orElse(0)));

        root.then(w("katalog", "catalog").executes(ctx -> player(ctx).map(p -> {
            plugin.moebelMenue().oeffnen(p);
            return 1;
        }).orElse(0)));

        root.then(w("moebel", "furniture").requires(PfoteCommand::admin)
                .then(w("geben", "give").then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, plugin.moebel().katalog().alle().stream().map(Moebel::id).toList()))
                        .executes(ctx -> gibMoebel(plugin, ctx, 1))
                        .then(Commands.argument("anzahl", IntegerArgumentType.integer(1, 16))
                                .executes(ctx -> gibMoebel(plugin, ctx, IntegerArgumentType.getInteger(ctx, "anzahl"))))))
                .then(w("alle", "all").executes(ctx -> player(ctx).map(p -> {
                    var stand = plugin.staende().get(p);
                    for (Moebel m : plugin.moebel().katalog().alle()) {
                        plugin.geben(p, plugin.items().create(m.id(), 1));
                        stand.moebelEntdecken(m.id());
                    }
                    p.sendMessage(Component.text(T.t("✿ Je ein Stück von allen {0} Möbeln, und alle stehen jetzt in deinem Katalog.", plugin.moebel().katalog().groesse()), ACCENT));
                    return 1;
                }).orElse(0)))
                .then(w("zaehlen", "count").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> {
                    var n = plugin.moebel().zaehlen(s);
                    p.sendMessage(Component.text(T.t("✿ {0}: {1} von höchstens {2} Möbeln", s.name(), s.einrichtung().anzahl(), plugin.moebel().hoechstens()), ACCENT));
                    n.forEach((id, k) -> p.sendMessage(Component.text("  " + k + "× " + plugin.moebel().katalog().moebel(id)
                            .map(Moebel::name).orElse(T.t("{0} (unbekannt)", id)), SOFT)));
                })).orElse(0)))
                .then(w("pruefen", "check").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> {
                    int weg = plugin.moebel().pruefen(s);
                    p.sendMessage(Component.text(weg == 0 ? T.t("✿ {0}: Alle Möbel stehen richtig.", s.name())
                            : T.t("✿ {0}: {1} Möbel standen falsch und liegen jetzt im Lager.", s.name(), weg), ACCENT));
                })).orElse(0))));

        root.then(w("eicheln", "acorns").requires(PfoteCommand::admin)
                .then(Commands.argument("spieler", io.papermc.paper.command.brigadier.argument.ArgumentTypes.player())
                        .then(Commands.argument("betrag", com.mojang.brigadier.arguments.LongArgumentType.longArg(-1_000_000_000L, 1_000_000_000L))
                                .executes(ctx -> {
                                    Player ziel = ctx.getArgument("spieler", io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver.class)
                                            .resolve(ctx.getSource()).getFirst();
                                    long betrag = com.mojang.brigadier.arguments.LongArgumentType.getLong(ctx, "betrag");
                                    if (betrag >= 0) plugin.geldbeutel().geben(ziel, betrag);
                                    else plugin.geldbeutel().bezahlen(ziel, -betrag);
                                    ctx.getSource().getSender().sendMessage(Component.text(T.t("✿ {0} hat jetzt {1}.", ziel.getName(), Eicheln.text(plugin.geldbeutel().stand(ziel))), ACCENT));
                                    return 1;
                                }))));

        root.then(w("item", "item").requires(PfoteCommand::admin)
                .then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, plugin.catalog().items().keySet()))
                        .executes(ctx -> gibItem(plugin, ctx, 1))
                        .then(Commands.argument("anzahl", IntegerArgumentType.integer(1, 64))
                                .executes(ctx -> gibItem(plugin, ctx, IntegerArgumentType.getInteger(ctx, "anzahl"))))));

        root.then(w("museum", "museum").requires(PfoteCommand::admin)
                .then(w("wand", "wall").then(Commands.argument("art", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, MuseumService.WAENDE))
                        .executes(ctx -> player(ctx).map(p -> {
                            String art = StringArgumentType.getString(ctx, "art");
                            if (!MuseumService.gueltigeWand(art)) {
                                p.sendMessage(Component.text(T.t("Wände: {0}", String.join(", ", MuseumService.WAENDE)), NamedTextColor.RED));
                                return 0;
                            }
                            plugin.museum().wandSetzen(art, p);
                            if (plugin.museum().festeWand(art)) {
                                p.sendMessage(Component.text(T.t("✿ Gespeichert. Solange die Lindengasse an ist, hängt die Wand \"{0}\" aber fest im Museum dort.", art), ACCENT));
                                return 1;
                            }
                            p.sendMessage(Component.text(T.t("✿ Die Ausstellungswand \"{0}\" steht jetzt einen Block vor dir: 8 Stücke pro Reihe nach rechts, die Reihen stapeln sich nach oben.", art), ACCENT));
                            return 1;
                        }).orElse(0)))));

        root.then(w("laden", "shop").requires(PfoteCommand::admin)
                .then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, plugin.laeden().katalog().laeden().keySet()))
                        .executes(ctx -> player(ctx).map(p -> plugin.laeden().kaufen(p, StringArgumentType.getString(ctx, "id")) ? 1 : 0).orElse(0))));

        root.then(w("verkaufen", "sell").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
            plugin.laeden().verkaufen(p);
            return 1;
        }).orElse(0)));
    }

    private static int gibItem(PfotenhainPlugin plugin, CommandContext<CommandSourceStack> ctx, int anzahl) {
        return player(ctx).map(p -> {
            String id = StringArgumentType.getString(ctx, "id");
            if (plugin.catalog().item(id).isEmpty()) {
                p.sendMessage(Component.text(T.t("Unbekannter Gegenstand: {0}", id), NamedTextColor.RED));
                return 0;
            }
            plugin.geben(p, plugin.items().create(id, anzahl));
            return 1;
        }).orElse(0);
    }

    private static int gibMoebel(PfotenhainPlugin plugin, CommandContext<CommandSourceStack> ctx, int anzahl) {
        return player(ctx).map(p -> {
            String id = StringArgumentType.getString(ctx, "id");
            var m = plugin.moebel().katalog().moebel(id);
            if (m.isEmpty()) {
                p.sendMessage(Component.text(T.t("Unbekanntes Möbel: {0}", id), NamedTextColor.RED));
                return 0;
            }
            plugin.geben(p, plugin.items().create(id, anzahl));
            return 1;
        }).orElse(0);
    }

    private static int help(CommandSourceStack src) {
        src.getSender().sendMessage(Component.text(T.t("✿ Pfotenhain"), ACCENT));
        for (String line : List.of(T.t("/pfote stadt – deine Stadt (Name, Freunde, Tor)"),
                T.t("/pfote stadt mappe – Stadtbericht, Bauprojekte, Charta, Bauwerke"),
                T.t("/pfote bewohner – deine Nachbarn und eure Freundschaft"),
                T.t("/pfote haus – dein Haus, dein Konto und der Kredit"),
                T.t("/pfote post – deine Post · /pfote fest – Feste im Jahr"),
                T.t("/pfote geburtstag TT.MM. – deinen Geburtstag eintragen"),
                T.t("/pfote heim · /pfote dorf · /pfote besuchen <Spieler>"),
                T.t("/pfote geldbeutel – deine Eicheln"), T.t("/pfote sammlung – dein Sammlungsbuch"),
                T.t("/pfote katalog – dein Möbelkatalog: bei Momo nachbestellen"),
                T.t("/pfote zeit – Uhrzeit, Jahreszeit, Wetter"),
                T.t("/pfote musik [an|aus] – Musik"), T.t("/pfote ambiente an|aus – Naturgeräusche"),
                T.t("/pfote zeitzone <Zone> – eigene Zeitzone"), T.t("/pfote pack – Ressourcenpaket neu laden"))) {
            src.getSender().sendMessage(Component.text("  " + line, SOFT));
        }
        return 1;
    }

    private static int toggleMusic(PfotenhainPlugin plugin, CommandContext<CommandSourceStack> ctx, boolean on) {
        return player(ctx).map(p -> {
            plugin.prefs().music(p, on);
            if (!on) plugin.music().restart(p);
            p.sendMessage(Component.text(on ? T.t("♪ Musik an") : T.t("♪ Musik aus"), ACCENT));
            return 1;
        }).orElse(0);
    }

    private static int toggleAmbience(PfotenhainPlugin plugin, CommandContext<CommandSourceStack> ctx, boolean on) {
        return player(ctx).map(p -> {
            plugin.prefs().ambience(p, on);
            p.sendMessage(Component.text(on ? T.t("Naturgeräusche an") : T.t("Naturgeräusche aus"), ACCENT));
            return 1;
        }).orElse(0);
    }

    private static java.util.Optional<Player> player(CommandContext<CommandSourceStack> ctx) {
        if (ctx.getSource().getExecutor() instanceof Player p) return java.util.Optional.of(p);
        ctx.getSource().getSender().sendMessage(Component.text(T.t("Nur für Spieler."), NamedTextColor.RED));
        return java.util.Optional.empty();
    }

    private static LiteralArgumentBuilder<CommandSourceStack> musterEntscheidung(String wort, String word, String gut,
                                                                                String schlecht,
                                                                                BiPredicate<Integer, String> tun) {
        return w(wort, word).requires(PfoteCommand::admin)
                .then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    int id = IntegerArgumentType.getInteger(ctx, "id");
                    boolean ok = tun.test(id, s.getName());
                    s.sendMessage(Component.text(T.t("Muster #{0} {1}", id, (ok ? gut : schlecht)), ok ? ACCENT : NamedTextColor.RED));
                    return ok ? 1 : 0;
                }));
    }

    /**
     * Ein Befehlswort in der eingestellten Sprache. Die Befehle werden beim Start gebaut; wer die Sprache
     * wechselt, startet den Server neu.
     */
    static LiteralArgumentBuilder<CommandSourceStack> w(String deutsch, String englisch) {
        return Commands.literal(Sprache.englisch() ? englisch : deutsch);
    }

    /** Wie das Stadttor stehen kann (Eingabe in beiden Sprachen → Wert in stadte.yml). */
    private static final Map<String, String> TOR = Map.of("offen", "offen", "freunde", "freunde", "zu", "zu",
            "open", "offen", "friends", "freunde", "closed", "zu");

    private static boolean admin(CommandSourceStack s) {
        return s.getSender().hasPermission("pfotenhain.admin");
    }

    private static CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggest(SuggestionsBuilder b,
                                                                                         java.util.Collection<String> values) {
        String rem = b.getRemaining().toLowerCase(Locale.ROOT);
        values.stream().filter(v -> v.toLowerCase(Locale.ROOT).startsWith(rem)).sorted().forEach(b::suggest);
        return b.buildFuture();
    }
}
