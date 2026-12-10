package dev.pfotenhain.befehl;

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
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("pfote")
                .executes(ctx -> help(ctx.getSource()));

        root.then(Commands.literal("zeit").executes(ctx -> player(ctx).map(p -> {
            Moment m = plugin.time().moment(p);
            WeatherForecast f = plugin.time().forecast();
            int change = f.nextChange(m.time().toLocalDate(), m.hour(), m.season());
            String wetter = m.weather() == WeatherForecast.Weather.KLAR ? "trocken" : m.weather().displayName();
            p.sendMessage(Component.text("✿ ", ACCENT)
                    .append(Component.text(String.format("%02d:%02d Uhr", m.hour(), m.minute()), NamedTextColor.WHITE))
                    .append(Component.text(" · " + m.time().getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, Locale.GERMAN)
                            + " · " + m.season().displayName() + (m.cherryBlossom() ? " (Kirschblüte!)" : ""), SOFT)));
            p.sendMessage(Component.text("  Wetter: " + wetter
                    + (change >= 0 ? " – ändert sich gegen " + change + " Uhr" : " – bleibt so"), SOFT));
            p.sendMessage(Component.text("  Zeitzone: " + plugin.time().zone(p).getId(), SOFT));
            if (plugin.cafe() != null) {
                plugin.cafe().stand(p).ifPresent(s -> p.sendMessage(Component.text("  ☕ " + s, SOFT)));
            }
            return 1;
        }).orElse(0)));

        root.then(Commands.literal("musik")
                .executes(ctx -> player(ctx).map(p -> {
                    String now = plugin.music().playing(p).orElse(null);
                    String title = now == null ? "–" : plugin.sounds().find("musik." + now).map(Klang::title).orElse(now);
                    p.sendMessage(Component.text("♪ Es läuft: ", ACCENT).append(Component.text(title, NamedTextColor.WHITE)));
                    p.sendMessage(Component.text("  /pfote musik an|aus", SOFT));
                    return 1;
                }).orElse(0))
                .then(Commands.literal("an").executes(ctx -> toggleMusic(plugin, ctx, true)))
                .then(Commands.literal("aus").executes(ctx -> toggleMusic(plugin, ctx, false)))
                .then(Commands.literal("liste").requires(PfoteCommand::admin).executes(ctx -> {
                    ctx.getSource().getSender().sendMessage(Component.text("Stücke: " + String.join(", ", plugin.sounds().musicIds()), SOFT));
                    return 1;
                }))
                .then(Commands.literal("auto").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
                    plugin.music().force(p, null);
                    return 1;
                }).orElse(0)))
                .then(Commands.literal("spiele").requires(PfoteCommand::admin)
                        .then(Commands.argument("stueck", StringArgumentType.word())
                                .suggests((c, b) -> suggest(b, plugin.sounds().musicIds()))
                                .executes(ctx -> player(ctx).map(p -> {
                                    String id = StringArgumentType.getString(ctx, "stueck");
                                    if (!plugin.sounds().has("musik." + id)) {
                                        p.sendMessage(Component.text("Unbekanntes Stück: " + id, NamedTextColor.RED));
                                        return 0;
                                    }
                                    plugin.music().force(p, id);
                                    p.sendMessage(Component.text("♪ " + plugin.sounds().get("musik." + id).title()
                                            + " (zurück mit /pfote musik auto)", ACCENT));
                                    return 1;
                                }).orElse(0)))));

        root.then(Commands.literal("ambiente")
                .then(Commands.literal("an").executes(ctx -> toggleAmbience(plugin, ctx, true)))
                .then(Commands.literal("aus").executes(ctx -> toggleAmbience(plugin, ctx, false))));

        root.then(Commands.literal("zeitzone")
                .then(Commands.literal("zuruecksetzen").executes(ctx -> player(ctx).map(p -> {
                    plugin.prefs().zone(p, null);
                    p.sendMessage(Component.text("Zeitzone zurückgesetzt auf " + plugin.config().zone().getId(), ACCENT));
                    return 1;
                }).orElse(0)))
                .then(Commands.argument("zone", StringArgumentType.greedyString())
                        .suggests((c, b) -> suggest(b, ZONES))
                        .executes(ctx -> player(ctx).map(p -> {
                            try {
                                ZoneId z = ZoneId.of(StringArgumentType.getString(ctx, "zone").trim());
                                plugin.prefs().zone(p, z);
                                plugin.clockService().apply(p);
                                p.sendMessage(Component.text("Deine Zeitzone ist jetzt " + z.getId(), ACCENT));
                                return 1;
                            } catch (DateTimeException e) {
                                p.sendMessage(Component.text("Unbekannte Zeitzone. Beispiel: Europe/Berlin", NamedTextColor.RED));
                                return 0;
                            }
                        }).orElse(0))));

        root.then(Commands.literal("pack").executes(ctx -> player(ctx).map(p -> {
            plugin.packs().send(p);
            return 1;
        }).orElse(0)));

        root.then(Commands.literal("dialog").requires(PfoteCommand::admin)
                .then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, plugin.dialogs().dialogs().keySet()))
                        .executes(ctx -> player(ctx).map(p -> plugin.dialogs().start(p,
                                StringArgumentType.getString(ctx, "id"), null, null) ? 1 : 0).orElse(0))));

        root.then(Commands.literal("npc").requires(PfoteCommand::admin)
                .then(Commands.literal("liste").executes(ctx -> {
                    for (NpcDefinition d : plugin.npcs().registry().all()) {
                        ctx.getSource().getSender().sendMessage(Component.text("• " + d.id() + " – " + d.name() + " ("
                                + d.species() + ")" + (d.position() == null ? " – noch nicht platziert" : ""), SOFT));
                    }
                    return 1;
                }))
                .then(Commands.literal("setzen").then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, plugin.npcs().registry().all().stream().map(NpcDefinition::id).toList()))
                        .executes(ctx -> player(ctx).map(p -> {
                            String id = StringArgumentType.getString(ctx, "id");
                            if (plugin.npcs().registry().get(id).isEmpty()) {
                                p.sendMessage(Component.text("Unbekannter NPC: " + id + " (siehe npcs.yml)", NamedTextColor.RED));
                                return 0;
                            }
                            if (plugin.npcs().registry().hatFestenPlatz(id)) {
                                p.sendMessage(Component.text(id + " hat einen festen Platz in der Lindengasse. Verschieben geht dort "
                                        + "über das @ im Bauplan (lindengasse.yml).", NamedTextColor.RED));
                                return 0;
                            }
                            Location l = p.getLocation();
                            try {
                                plugin.npcs().registry().savePosition(id, new NpcDefinition.NpcPosition(l.getWorld().getName(),
                                        l.getX(), l.getY(), l.getZ(), l.getYaw()));
                            } catch (java.io.IOException e) {
                                p.sendMessage(Component.text("Konnte npcs.yml nicht speichern: " + e.getMessage(), NamedTextColor.RED));
                                return 0;
                            }
                            plugin.npcs().respawn(id);
                            p.sendMessage(Component.text("✿ " + id + " wohnt jetzt hier.", ACCENT));
                            return 1;
                        }).orElse(0)))));

        root.then(Commands.literal("ort").requires(PfoteCommand::admin)
                .then(Commands.literal("setzen").then(Commands.argument("id", StringArgumentType.word())
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
                                .then(Commands.argument("musik", StringArgumentType.word())
                                        .suggests((c, b) -> suggest(b, plugin.sounds().musicIds()))
                                        .executes(ctx -> player(ctx).map(p -> {
                                            plugin.savePlace(StringArgumentType.getString(ctx, "id"), p.getLocation(),
                                                    IntegerArgumentType.getInteger(ctx, "radius"),
                                                    StringArgumentType.getString(ctx, "musik"));
                                            p.sendMessage(Component.text("✿ Ort gespeichert.", ACCENT));
                                            return 1;
                                        }).orElse(0)))))));

        root.then(Commands.literal("jahreszeiten").requires(PfoteCommand::admin)
                .executes(ctx -> {
                    var seasons = plugin.seasons();
                    var cfg = plugin.config().seasons();
                    ctx.getSource().getSender().sendMessage(Component.text("✿ Jahreszeiten-Farben: "
                            + (cfg.active() ? "Welt " + cfg.world() + ", Bereich " + java.util.Arrays.toString(cfg.area())
                            + ", Biom pfotenhain:" + seasons.current() + ", " + seasons.pending() + " Chunks in Arbeit"
                            : "aus (kein Bereich gesetzt)"), ACCENT));
                    ctx.getSource().getSender().sendMessage(Component.text(
                            "  /pfote jahreszeiten bereich <radius> – Bereich um dich herum färben", SOFT));
                    return 1;
                })
                .then(Commands.literal("bereich").then(Commands.argument("radius", IntegerArgumentType.integer(16, 2048))
                        .executes(ctx -> player(ctx).map(p -> {
                            int r = IntegerArgumentType.getInteger(ctx, "radius");
                            Location l = p.getLocation();
                            plugin.saveSeasonArea(l.getWorld().getName(), List.of(l.getBlockX() - r, l.getBlockZ() - r,
                                    l.getBlockX() + r, l.getBlockZ() + r));
                            p.sendMessage(Component.text("✿ Jahreszeiten-Farben gelten jetzt in " + (2 * r + 1) + "×"
                                    + (2 * r + 1) + " Blöcken um dich herum. Die Chunks werden nach und nach umgefärbt.", ACCENT));
                            return 1;
                        }).orElse(0)))));

        stadtBefehle(plugin, root);
        bewohnerBefehle(plugin, root);
        hausBefehle(plugin, root);
        postUndFeste(plugin, root);
        sammelBefehle(plugin, root);

        root.then(Commands.literal("baumodus").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
            boolean an = plugin.staedte().baumodusUmschalten(p);
            p.sendMessage(Component.text(an
                    ? "✿ Baumodus an: Du kannst überall alles verändern, auch Nachbarhäuser und die Lindengasse."
                    : "✿ Baumodus aus: Für dich gelten wieder dieselben Regeln wie für alle.", ACCENT));
            return 1;
        }).orElse(0)));

        root.then(Commands.literal("neuladen").requires(PfoteCommand::admin).executes(ctx -> {
            plugin.reloadEverything();
            ctx.getSource().getSender().sendMessage(Component.text("✿ Pfotenhain neu geladen.", ACCENT));
            return 1;
        }));

        return root.build();
    }

    // ---- Eigene Stadt ---------------------------------------------------------------------------------

    private static void stadtBefehle(PfotenhainPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("stadt")
                .executes(ctx -> player(ctx).map(p -> stadtInfo(plugin, p)).orElse(0))
                .then(Commands.literal("gruenden").executes(ctx -> player(ctx).map(p -> {
                    plugin.staedte().gruenden(p);
                    return 1;
                }).orElse(0)))
                .then(Commands.literal("name").then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(ctx -> player(ctx).map(p -> eigeneStadt(plugin, p).map(s -> {
                            String name = StringArgumentType.getString(ctx, "name");
                            if (!plugin.staedte().umbenennen(s, name)) {
                                p.sendMessage(Component.text("Der Name braucht 3 bis 20 Buchstaben (Leerzeichen und Bindestriche gehen auch).", NamedTextColor.RED));
                                return 0;
                            }
                            p.sendMessage(Component.text("✿ Deine Stadt heißt jetzt " + s.name() + "!", ACCENT));
                            return 1;
                        }).orElse(0)).orElse(0))))
                .then(Commands.literal("freund").then(Commands.argument("spieler", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, freundVorschlaege(plugin, c.getSource())))
                        .executes(ctx -> player(ctx).map(p -> eigeneStadt(plugin, p).map(s -> {
                            String name = StringArgumentType.getString(ctx, "spieler");
                            OfflinePlayer o = Bukkit.getOfflinePlayerIfCached(name);
                            if (o == null || o.getUniqueId().equals(p.getUniqueId())) {
                                p.sendMessage(Component.text("Unbekannter Spieler: " + name, NamedTextColor.RED));
                                return 0;
                            }
                            boolean jetzt = s.freundUmschalten(o.getUniqueId());
                            plugin.staedte().speichern();
                            String wer = o.getName() == null ? name : o.getName();
                            p.sendMessage(Component.text(jetzt ? "✿ " + wer + " ist jetzt dein Freund und darf in " + s.name() + " bauen und graben."
                                    : "✿ " + wer + " ist nicht mehr auf deiner Freundesliste.", ACCENT));
                            Player f = o.getPlayer();
                            if (f != null && jetzt) f.sendMessage(Component.text("✿ " + p.getName() + " hat dich zum Freund gemacht! Besuch: /pfote besuchen " + p.getName(), ACCENT));
                            return 1;
                        }).orElse(0)).orElse(0))))
                .then(Commands.literal("tor").then(Commands.argument("zustand", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, List.of("offen", "freunde", "zu")))
                        .executes(ctx -> player(ctx).map(p -> eigeneStadt(plugin, p).map(s -> {
                            String z = StringArgumentType.getString(ctx, "zustand").toLowerCase(Locale.ROOT);
                            if (!List.of("offen", "freunde", "zu").contains(z)) {
                                p.sendMessage(Component.text("Tor: offen, freunde oder zu", NamedTextColor.RED));
                                return 0;
                            }
                            s.tor(Stadt.Tor.of(z));
                            plugin.staedte().speichern();
                            p.sendMessage(Component.text("✿ Tor von " + s.name() + ": " + s.tor().text() + ".", ACCENT));
                            return 1;
                        }).orElse(0)).orElse(0))))
                // Stadtmappe: Bericht, Bauprojekte, Charta, Bauwerke (die Stadt, in der man steht, sonst die eigene)
                .then(Commands.literal("mappe").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> plugin.tafel().mappe(p, s))).orElse(0)))
                .then(Commands.literal("projekte").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> plugin.projekte().katalogMenue(p, s))).orElse(0)))
                .then(Commands.literal("charta").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> plugin.tafel().charta(p, s))).orElse(0)))
                .then(Commands.literal("bericht").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> plugin.tafel().bericht(p, s))).orElse(0)))
                .then(Commands.literal("bauwerke").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s ->
                        plugin.projekte().stand(s).forEach(z -> p.sendMessage(z)))).orElse(0)))
                // Für Admins zum Ausprobieren
                .then(Commands.literal("bauen").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> {
                    var b = s.gemeinde().baustelle();
                    if (b.isEmpty()) {
                        p.sendMessage(Component.text("In " + s.name() + " gibt es keine Baustelle.", NamedTextColor.RED));
                        return;
                    }
                    plugin.projekte().errichten(s, b.get().nr()).thenAccept(ok -> p.sendMessage(ok
                            ? Component.text("✿ Bruno hat sofort gebaut.", ACCENT)
                            : Component.text("Das ging nicht, siehe Server-Log.", NamedTextColor.RED)));
                })).orElse(0)))
                .then(Commands.literal("zaehlen").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> {
                    p.sendMessage(Component.text("✿ Mira zählt nach …", SOFT));
                    plugin.berichte().jetztZaehlen(s).thenAccept(b -> {
                        if (b == null) {
                            p.sendMessage(Component.text("Mira zählt dort gerade schon.", NamedTextColor.RED));
                        } else {
                            p.sendMessage(Component.text("✿ " + s.name() + ": " + b.baeume() + " Bäume, " + b.blumen() + " Blumen, "
                                    + b.treibgut() + " Treibgut, " + b.bauwerke() + " Bauwerke = " + b.summe() + " Punkte, "
                                    + b.pfoten() + " Pfoten", ACCENT));
                        }
                    });
                })).orElse(0)))
                .then(Commands.literal("treibgut").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> {
                    int n = plugin.berichte().treibgutJetzt(s);
                    p.sendMessage(Component.text("✿ " + n + " Stück Treibgut angespült (zusammen " + s.gemeinde().treibgut().size() + ").", ACCENT));
                })).orElse(0)))
                .then(Commands.literal("tafel").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s ->
                        plugin.tafel().aufstellen(s).thenAccept(ok -> {
                            if (ok) plugin.tafel().beschriften(s);
                            p.sendMessage(ok ? Component.text("✿ Die Stadttafel steht.", ACCENT)
                                    : Component.text("Am Platz ist kein Raum für die Stadttafel.", NamedTextColor.RED));
                        }))).orElse(0)))
                .then(Commands.literal("regel").requires(PfoteCommand::admin).then(Commands.argument("regel", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, java.util.Arrays.stream(Charta.values()).map(Charta::id).toList()))
                        .executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> {
                            var c = Charta.von(StringArgumentType.getString(ctx, "regel"));
                            if (c.isEmpty()) {
                                p.sendMessage(Component.text("Regeln: fundgrube, anglerglueck, nachbarschaft, fleiss, wildblumen", NamedTextColor.RED));
                                return;
                            }
                            s.gemeinde().regelSofort(c.get());
                            plugin.staedte().speichern();
                            plugin.tafel().beschriften(s);
                            p.sendMessage(Component.text("✿ In " + s.name() + " gilt ab sofort „" + c.get().anzeigename() + "“.", ACCENT));
                        })).orElse(0)))));

        root.then(Commands.literal("heim").executes(ctx -> player(ctx).map(p -> {
            plugin.staedte().heim(p);
            return 1;
        }).orElse(0)));

        root.then(Commands.literal("dorf")
                .executes(ctx -> player(ctx).map(p -> {
                    plugin.staedte().insDorf(p);
                    return 1;
                }).orElse(0))
                .then(Commands.literal("setzen").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
                    plugin.staedte().dorfSetzen(p.getLocation());
                    p.sendMessage(Component.text("✿ Hier kommt man jetzt im Dorf an. Eine Glocke in der Nähe öffnet das Reisemenü.", ACCENT));
                    return 1;
                }).orElse(0))));

        root.then(Commands.literal("lindengasse")
                .executes(ctx -> player(ctx).map(p -> {
                    plugin.gasse().reisen(p);
                    return 1;
                }).orElse(0))
                .then(Commands.literal("liste").requires(PfoteCommand::admin).executes(ctx -> {
                    var sender = ctx.getSource().getSender();
                    sender.sendMessage(Component.text("✿ Häuser der Lindengasse:", ACCENT));
                    for (String zeile : plugin.gasse().uebersicht()) sender.sendMessage(Component.text("• " + zeile, SOFT));
                    return 1;
                }))
                .then(Commands.literal("bauen").requires(PfoteCommand::admin)
                        .executes(ctx -> gasseBauen(plugin, ctx.getSource(), null))
                        .then(Commands.argument("haus", StringArgumentType.word())
                                .suggests((c, b) -> suggest(b, plugin.gasse().hausIds()))
                                .executes(ctx -> gasseBauen(plugin, ctx.getSource(), StringArgumentType.getString(ctx, "haus"))))));

        root.then(Commands.literal("wolkeninsel").requires(PfoteCommand::admin)
                .executes(ctx -> {
                    var sender = ctx.getSource().getSender();
                    var insel = plugin.insel();
                    if (insel == null || !insel.aktiv()) {
                        sender.sendMessage(Component.text("Die Wolkeninsel ist aus (wolkeninsel.aktiv) oder die Lindengasse fehlt.",
                                NamedTextColor.RED));
                        return 0;
                    }
                    List<String> zeilen = insel.uebersicht();
                    sender.sendMessage(Component.text("✿ Ausflüge zur Wolkeninsel:", ACCENT));
                    if (zeilen.isEmpty()) sender.sendMessage(Component.text("  Gerade ist niemand unterwegs.", SOFT));
                    zeilen.forEach(z -> sender.sendMessage(Component.text("• " + z, SOFT)));
                    return 1;
                })
                .then(Commands.literal("probeflug").executes(ctx -> player(ctx).map(p -> {
                    if (plugin.insel() == null || !plugin.insel().probeflug(p)) {
                        p.sendMessage(Component.text("Gerade geht kein Probeflug (Insel aus, schon unterwegs oder alle Inseln besucht).",
                                NamedTextColor.RED));
                        return 0;
                    }
                    p.sendMessage(Component.text("✿ Probeflug zur Wolkeninsel, ohne Preis und ohne Tagesgrenze.", ACCENT));
                    return 1;
                }).orElse(0))));

        root.then(Commands.literal("besuchen").then(Commands.argument("wen", StringArgumentType.greedyString())
                .suggests((c, b) -> suggest(b, besuchsziele(plugin, c.getSource())))
                .executes(ctx -> player(ctx).map(p -> {
                    String wen = StringArgumentType.getString(ctx, "wen");
                    var s = plugin.staedte().suchen(wen);
                    if (s.isEmpty()) {
                        p.sendMessage(Component.text("Keine Stadt gefunden: " + wen, NamedTextColor.RED));
                        return 0;
                    }
                    plugin.staedte().besuchen(p, s.get());
                    return 1;
                }).orElse(0))));
    }

    private static void bewohnerBefehle(PfotenhainPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("bewohner")
                .executes(ctx -> player(ctx).map(p -> {
                    var s = hierOderEigene(plugin, p);
                    if (s.isEmpty()) {
                        p.sendMessage(Component.text("✿ Hier wohnt niemand. Gründe eine Stadt mit /pfote stadt gruenden", ACCENT));
                        return 0;
                    }
                    List<String> zeilen = plugin.bewohner().liste(s.get(), p);
                    p.sendMessage(Component.text("✿ Nachbarn in " + s.get().name() + " (" + zeilen.size() + ")", ACCENT));
                    if (zeilen.isEmpty()) p.sendMessage(Component.text("  Noch niemand. Bald zieht jemand ein!", SOFT));
                    zeilen.forEach(z -> p.sendMessage(Component.text("  " + z, SOFT)));
                    return 1;
                }).orElse(0))
                .then(Commands.literal("liste").requires(PfoteCommand::admin).executes(ctx -> {
                    var k = plugin.bewohner().katalog();
                    ctx.getSource().getSender().sendMessage(Component.text("✿ Alle " + k.alle().size() + " Nachbarn:", ACCENT));
                    k.alle().forEach(b -> ctx.getSource().getSender().sendMessage(
                            Component.text("  " + b.id() + " – " + dev.pfotenhain.bewohner.BewohnerKatalog.kurz(b), SOFT)));
                    return 1;
                }))
                .then(Commands.literal("einziehen").requires(PfoteCommand::admin)
                        .executes(ctx -> player(ctx).map(p -> einziehen(plugin, p, null)).orElse(0))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> suggest(b, plugin.bewohner().katalog().ids()))
                                .executes(ctx -> player(ctx).map(p -> einziehen(plugin, p, StringArgumentType.getString(ctx, "id"))).orElse(0))))
                .then(Commands.literal("ausziehen").requires(PfoteCommand::admin)
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> suggest(b, c.getSource().getExecutor() instanceof Player p
                                        ? hierOderEigene(plugin, p).map(s -> s.nachbarn().stream().map(Stadt.Nachbar::id).toList()).orElse(List.of())
                                        : List.of()))
                                .executes(ctx -> player(ctx).map(p -> hierOderEigene(plugin, p).map(s -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    if (!plugin.bewohner().ausziehen(s, id)) {
                                        p.sendMessage(Component.text(id + " wohnt nicht in " + s.name() + ".", NamedTextColor.RED));
                                        return 0;
                                    }
                                    p.sendMessage(Component.text("✿ " + id + " ist aus " + s.name() + " ausgezogen.", ACCENT));
                                    return 1;
                                }).orElse(0)).orElse(0))))
                .then(Commands.literal("umzug").requires(PfoteCommand::admin)
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> suggest(b, c.getSource().getExecutor() instanceof Player p
                                        ? hierOderEigene(plugin, p).map(s -> s.nachbarn().stream().map(Stadt.Nachbar::id).toList()).orElse(List.of())
                                        : List.of()))
                                .executes(ctx -> player(ctx).map(p -> hierOderEigene(plugin, p).map(s -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    if (!plugin.bewohner().umzugFragen(s, id)) {
                                        p.sendMessage(Component.text(id + " wohnt nicht in " + s.name() + ".", NamedTextColor.RED));
                                        return 0;
                                    }
                                    p.sendMessage(Component.text("✿ " + id + " möchte jetzt mit der Gründer:in von "
                                            + s.name() + " über einen Umzug sprechen. Ohne Ja zieht niemand aus.", ACCENT));
                                    return 1;
                                }).orElse(0)).orElse(0)))));
    }

    // ---- Post, Feste, Geburtstag ------------------------------------------------------------------------

    private static final DateTimeFormatter TAG_MONAT = DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN);

    private static void postUndFeste(PfotenhainPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("post")
                .executes(ctx -> player(ctx).map(p -> {
                    p.sendMessage(Component.text("✉ Deine Post", ACCENT));
                    plugin.post().stand(p).forEach(z -> p.sendMessage(Component.text("  " + z, SOFT)));
                    p.sendMessage(Component.text("  Briefe schreibst du in ein Buch mit Feder und gibst sie bei Otto im Dorf ab.", SOFT));
                    return 1;
                }).orElse(0))
                .then(Commands.literal("zustellen").requires(PfoteCommand::admin).executes(ctx -> {
                    int n = plugin.post().sofortZustellen();
                    ctx.getSource().getSender().sendMessage(Component.text("✉ " + n + " Briefe sofort zugestellt.", ACCENT));
                    return 1;
                }))
                .then(Commands.literal("briefkasten").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
                    plugin.post().oeffnen(p);
                    return 1;
                }).orElse(0))));

        root.then(Commands.literal("fest")
                .executes(ctx -> player(ctx).map(p -> {
                    var laufend = plugin.feste().laufend(p).stream().map(l -> l.fest().id()).toList();
                    p.sendMessage(Component.text("✿ Feste im Jahr", ACCENT));
                    for (var f : plugin.feste().kalender().feste()) {
                        p.sendMessage(Component.text("  " + f.name() + " – " + festZeit(f) + (laufend.contains(f.id()) ? "  (jetzt!)" : ""),
                                laufend.contains(f.id()) ? ACCENT : SOFT));
                    }
                    return 1;
                }).orElse(0))
                .then(Commands.literal("test").requires(PfoteCommand::admin)
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> suggest(b, plugin.feste().kalender().feste().stream().map(f -> f.id()).toList()))
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    var f = plugin.feste().ausprobieren(id, java.time.Duration.ofMinutes(10));
                                    if (f.isEmpty()) {
                                        ctx.getSource().getSender().sendMessage(Component.text("Unbekanntes Fest: " + id, NamedTextColor.RED));
                                        return 0;
                                    }
                                    ctx.getSource().getSender().sendMessage(Component.text("✿ " + f.get().name()
                                            + " läuft jetzt 10 Minuten lang zum Ausprobieren (Briefe dazu einmal im Jahr).", ACCENT));
                                    return 1;
                                }))));

        root.then(Commands.literal("geburtstag")
                .executes(ctx -> player(ctx).map(p -> {
                    String g = plugin.staende().get(p).geburtstag();
                    if (g == null) {
                        p.sendMessage(Component.text("✿ Trag deinen Geburtstag ein, dann wird an dem Tag im Dorf gefeiert: ", ACCENT)
                                .append(Component.text("/pfote geburtstag TT.MM. (z. B. 24.12.)", SOFT)));
                    } else {
                        p.sendMessage(Component.text("✿ Dein Geburtstag: " + java.time.MonthDay.parse("--" + g).atYear(2000).format(TAG_MONAT), ACCENT));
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
            String zeit = ab.equals(fuenf) ? "" : " ab " + ab.getHour() + (ab.getMinute() == 0 ? "" : String.format(":%02d", ab.getMinute())) + " Uhr";
            return "am " + b.format(TAG_MONAT) + zeit;
        }
        return b.format(TAG_MONAT) + " bis " + letzter.format(TAG_MONAT);
    }

    /** "24.12." oder "24.12" → Geburtstag von p; nur einmal, Admins dürfen ändern (auch für andere). */
    private static int geburtstag(PfotenhainPlugin plugin, org.bukkit.command.CommandSender wer, Player p, String eingabe) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2})\\.(\\d{1,2})\\.?").matcher(eingabe.trim());
        if (!m.matches()) {
            wer.sendMessage(Component.text("Bitte so: /pfote geburtstag 24.12.", NamedTextColor.RED));
            return 0;
        }
        java.time.MonthDay tag;
        try {
            tag = java.time.MonthDay.of(Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1)));
        } catch (DateTimeException e) {
            wer.sendMessage(Component.text("Dieses Datum gibt es nicht.", NamedTextColor.RED));
            return 0;
        }
        var st = plugin.staende().get(p);
        if (st.geburtstag() != null && !wer.hasPermission("pfotenhain.admin")) {
            wer.sendMessage(Component.text("Dein Geburtstag steht schon fest: "
                    + java.time.MonthDay.parse("--" + st.geburtstag()).atYear(2000).format(TAG_MONAT)
                    + ". Falls er nicht stimmt, kann ein Admin ihn ändern.", NamedTextColor.RED));
            return 0;
        }
        st.geburtstag(String.format("%02d-%02d", tag.getMonthValue(), tag.getDayOfMonth()));
        String datum = tag.atYear(2000).format(TAG_MONAT);
        if (wer != p) wer.sendMessage(Component.text("✿ Geburtstag von " + p.getName() + ": " + datum, ACCENT));
        p.sendMessage(Component.text("✿ Gemerkt! Am " + datum + " wird im Dorf an dich gedacht.", ACCENT));
        return 1;
    }

    // ---- Haus -----------------------------------------------------------------------------------------

    private static void hausBefehle(PfotenhainPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("haus")
                .executes(ctx -> player(ctx).map(p -> {
                    var s = plugin.staedte().stadt(p.getUniqueId());
                    if (s.isEmpty()) {
                        p.sendMessage(Component.text("✿ Du hast noch kein Haus. Gründe eine Stadt mit /pfote stadt gruenden", ACCENT));
                        return 0;
                    }
                    p.sendMessage(Component.text("✿ Dein Zuhause in " + s.get().name(), ACCENT));
                    plugin.haus().stand(s.get()).forEach(z -> p.sendMessage(Component.text("  ").append(z)));
                    plugin.bank().stand(p).forEach(z -> p.sendMessage(Component.text("  ").append(z)));
                    p.sendMessage(Component.text("  Tapezieren: Schleichen + Rechtsklick mit einem Block auf Wand, Boden oder Decke", SOFT));
                    return 1;
                }).orElse(0))
                .then(Commands.literal("stufe").requires(PfoteCommand::admin)
                        .then(Commands.argument("stufe", IntegerArgumentType.integer(1, Hausstufe.values().length))
                                .executes(ctx -> player(ctx).map(p -> {
                                    Hausstufe ziel = Hausstufe.von(IntegerArgumentType.getInteger(ctx, "stufe") - 1);
                                    return hausBauen(plugin, p, ziel);
                                }).orElse(0))))
                .then(Commands.literal("fertig").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
                    var s = hierOderEigene(plugin, p);
                    if (s.isEmpty() || s.get().ausbau() == null) {
                        p.sendMessage(Component.text("Hier baut Bruno gerade nichts.", NamedTextColor.RED));
                        return 0;
                    }
                    return hausBauen(plugin, p, s.get().ausbau());
                }).orElse(0)))
                .then(Commands.literal("rein").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
                    var s = hierOderEigene(plugin, p);
                    if (s.isEmpty() || !s.get().gebaut()) {
                        p.sendMessage(Component.text("Stell dich in eine Stadt mit Haus.", NamedTextColor.RED));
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
            p.sendMessage(Component.text("Stell dich in eine Stadt mit Haus (oder gründe eine).", NamedTextColor.RED));
            return 0;
        }
        Stadt s = st.get();
        p.sendMessage(Component.text("✿ Bruno baut das Haus in " + s.name() + " um: " + ziel.anzeigename() + " …", SOFT));
        plugin.haus().ausbauen(s, ziel).thenAccept(ok -> {
            if (!p.isOnline()) return;
            p.sendMessage(ok ? Component.text("✿ Fertig: " + ziel.anzeigename(), ACCENT)
                    : Component.text("Das ging nicht (wird gerade schon gebaut?). Mehr steht im Server-Log.", NamedTextColor.RED));
        });
        return 1;
    }

    private static int einziehen(PfotenhainPlugin plugin, Player p, String id) {
        var s = hierOderEigene(plugin, p);
        if (s.isEmpty()) {
            p.sendMessage(Component.text("Stell dich in eine Stadt (oder gründe eine).", NamedTextColor.RED));
            return 0;
        }
        dev.pfotenhain.bewohner.Bewohner wunsch = null;
        if (id != null) {
            var b = plugin.bewohner().katalog().bewohner(id);
            if (b.isEmpty()) {
                p.sendMessage(Component.text("Unbekannt: " + id + " (siehe /pfote bewohner liste)", NamedTextColor.RED));
                return 0;
            }
            wunsch = b.get();
        }
        var neu = plugin.bewohner().einziehen(s.get(), 1, wunsch);
        if (neu.isEmpty()) {
            p.sendMessage(Component.text("Niemand ist eingezogen: kein Grundstück frei oder schon da.", NamedTextColor.RED));
            return 0;
        }
        p.sendMessage(Component.text("✿ " + dev.pfotenhain.bewohner.BewohnerKatalog.kurz(neu.getFirst()) + " zieht nach "
                + s.get().name() + ".", ACCENT));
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
            p.sendMessage(Component.text("✿ Du hast noch keine eigene Stadt.", ACCENT));
            p.sendMessage(Component.text("  Sprich mit Mira im Rathaus oder nutze /pfote stadt gruenden", SOFT));
            return 1;
        }
        Stadt st = s.get();
        List<String> freunde = new ArrayList<>();
        for (UUID id : st.freunde()) {
            String n = Bukkit.getOfflinePlayer(id).getName();
            freunde.add(n == null ? id.toString().substring(0, 8) : n);
        }
        p.sendMessage(Component.text("✿ " + st.name(), ACCENT).append(Component.text(" · gegründet am "
                + st.gegruendet().format(DateTimeFormatter.ofPattern("d.M.yyyy")), SOFT)));
        p.sendMessage(Component.text("  Tor: " + st.tor().text(), SOFT));
        p.sendMessage(Component.text("  Freunde: " + (freunde.isEmpty() ? "noch keine" : String.join(", ", freunde)), SOFT));
        var bericht = st.gemeinde().bericht();
        var regel = st.gemeinde().regel(plugin.spieltag());
        p.sendMessage(Component.text("  Stadtbericht: " + (bericht == null ? "noch keiner"
                : dev.pfotenhain.gemeinde.Stadtbericht.pfotenText(bericht.pfoten()) + " (" + bericht.pfoten() + " von 5 Pfoten)"), SOFT));
        p.sendMessage(Component.text("  Charta: " + (regel == null ? "noch keine Regel" : regel.anzeigename())
                + " · Bauwerke: " + st.gemeinde().fertige().size(), SOFT));
        p.sendMessage(Component.text("  /pfote stadt name <Name> · freund <Spieler> · tor offen|freunde|zu", SOFT));
        p.sendMessage(Component.text("  /pfote stadt mappe · projekte · charta · bericht · bauwerke", SOFT));
        return 1;
    }

    /** Für die Stadt, in der man gerade steht (sonst die eigene), etwas tun. */
    /** Baut ein Haus der Lindengasse (oder alle) neu, auch wenn sich der Plan nicht geändert hat. */
    private static int gasseBauen(PfotenhainPlugin plugin, CommandSourceStack src, String haus) {
        var sender = src.getSender();
        if (!plugin.gasse().aktiv()) {
            sender.sendMessage(Component.text("Die Lindengasse ist ausgeschaltet (lindengasse.aktiv).", NamedTextColor.RED));
            return 0;
        }
        if (haus != null && !plugin.gasse().hausIds().contains(haus)) {
            sender.sendMessage(Component.text("Kein Haus mit der ID " + haus + " (siehe /pfote lindengasse liste).", NamedTextColor.RED));
            return 0;
        }
        sender.sendMessage(Component.text("✿ Baue " + (haus == null ? "alle Häuser" : haus) + " neu …", SOFT));
        plugin.gasse().bauen(haus, true).thenAccept(n -> sender.sendMessage(Component.text("✿ Fertig: " + n
                + (n == 1 ? " Haus" : " Häuser") + " neu gebaut.", ACCENT)));
        return 1;
    }

    private static int mitStadt(PfotenhainPlugin plugin, Player p, java.util.function.Consumer<Stadt> was) {
        var s = hierOderEigene(plugin, p);
        if (s.isEmpty()) {
            p.sendMessage(Component.text("✿ Du hast noch keine eigene Stadt. Gründe eine mit /pfote stadt gruenden", ACCENT));
            return 0;
        }
        was.accept(s.get());
        return 1;
    }

    private static java.util.Optional<Stadt> eigeneStadt(PfotenhainPlugin plugin, Player p) {
        var s = plugin.staedte().stadt(p.getUniqueId());
        if (s.isEmpty()) p.sendMessage(Component.text("Du hast noch keine eigene Stadt (/pfote stadt gruenden).", NamedTextColor.RED));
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
        root.then(Commands.literal("geldbeutel").executes(ctx -> player(ctx).map(p -> {
            p.sendMessage(Component.text("✿ Im Geldbeutel: ", ACCENT)
                    .append(Component.text(Eicheln.text(plugin.geldbeutel().stand(p)), Geldbeutel.FARBE)));
            plugin.bank().stand(p).forEach(z -> p.sendMessage(Component.text("  ").append(z)));
            return 1;
        }).orElse(0)));

        root.then(Commands.literal("sammlung").executes(ctx -> player(ctx).map(p -> {
            plugin.museum().sammlung(p, ItemDef.Gruppe.FISCH);
            return 1;
        }).orElse(0)));

        root.then(Commands.literal("wettbewerb")
                .executes(ctx -> player(ctx).map(p -> {
                    plugin.wettbewerbe().stand(p).forEach(p::sendMessage);
                    return 1;
                }).orElse(0))
                .then(Commands.literal("wachsen").requires(PfoteCommand::admin)
                        .then(Commands.argument("tage", IntegerArgumentType.integer(1, 60)).executes(ctx -> player(ctx).map(p -> {
                            int tage = IntegerArgumentType.getInteger(ctx, "tage");
                            p.sendMessage(plugin.wettbewerbe().wachsen(p, tage)
                                    .map(kg -> Component.text("✿ Dein Riesenkürbis wiegt jetzt etwa " + kg + ".", ACCENT))
                                    .orElse(Component.text("Du hast gerade keinen wachsenden Riesenkürbis.", NamedTextColor.RED)));
                            return 1;
                        }).orElse(0))))
                .then(Commands.literal("probe").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
                    p.sendMessage(plugin.wettbewerbe().probe(p)
                            ? Component.text("✿ Probe-Samen: In der eigenen Stadt säen, mit /pfote wettbewerb wachsen <tage> "
                            + "wachsen lassen, /pfote fest test kuerbiswiegen starten und bei Wilma wiegen. "
                            + "/pfote wettbewerb auswerten schickt danach die Briefe. Zählt nicht für den echten Wettbewerb.", ACCENT)
                            : Component.text("Es wächst schon ein Riesenkürbis von dir, oder in feste.yml steht kein Kürbiswiegen.",
                            NamedTextColor.RED));
                    return 1;
                }).orElse(0)))
                .then(Commands.literal("auswerten").requires(PfoteCommand::admin).executes(ctx -> {
                    List<String> erledigt = plugin.wettbewerbe().auswertenSofort();
                    ctx.getSource().getSender().sendMessage(Component.text(erledigt.isEmpty()
                            ? "Nichts auszuwerten: Die Wettbewerbe sind schon ausgewertet oder noch nicht dran, und es läuft keine Probe."
                            : "Ausgewertet: " + String.join(", ", erledigt) + ". Die Briefe kommen mit der nächsten Post.", ACCENT));
                    return 1;
                })));

        root.then(Commands.literal("muster")
                .executes(ctx -> player(ctx).map(p -> {
                    plugin.muster().meine(p);
                    return 1;
                }).orElse(0))
                .then(Commands.literal("pruefen").requires(PfoteCommand::admin).executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    s.sendMessage(plugin.muster().pruefLink(s).orElse(Component.text(
                            "Die Muster-Leinwand läuft nicht (muster.aktiv oder der Webserver). Prüfen geht trotzdem: "
                                    + "/pfote muster liste, ansehen, freigeben, ablehnen.", NamedTextColor.RED)));
                    return 1;
                }))
                .then(Commands.literal("liste").requires(PfoteCommand::admin).executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    List<Muster> wartend = plugin.muster().wartende();
                    s.sendMessage(Component.text("✿ Muster: " + wartend.size() + " warten auf Prüfung, "
                            + plugin.muster().imBuch() + " im Musterbuch.", ACCENT));
                    for (Muster m : wartend) {
                        String name = m.pruefung().map(Muster.Fassung::name).orElse(m.name());
                        s.sendMessage(Component.text("  #" + m.id() + " „" + name + "“ von " + m.besitzerName() + " ", NamedTextColor.WHITE)
                                .append(Component.text("[ansehen]", ACCENT)
                                        .clickEvent(ClickEvent.runCommand("/pfote muster ansehen " + m.id())))
                                .append(Component.text(" [freigeben]", NamedTextColor.GREEN)
                                        .clickEvent(ClickEvent.suggestCommand("/pfote muster freigeben " + m.id())))
                                .append(Component.text(" [ablehnen]", NamedTextColor.RED)
                                        .clickEvent(ClickEvent.suggestCommand("/pfote muster ablehnen " + m.id()))));
                    }
                    return 1;
                }))
                .then(Commands.literal("ansehen").requires(PfoteCommand::admin)
                        .then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(ctx -> player(ctx).map(p -> {
                            int id = IntegerArgumentType.getInteger(ctx, "id");
                            plugin.muster().vorschau(id).ifPresentOrElse(
                                    karte -> {
                                        p.getInventory().addItem(karte).values()
                                                .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
                                        p.sendMessage(Component.text("✿ Vorschau von Muster #" + id
                                                + " ist in deinem Inventar (in die Hand nehmen zum Ansehen).", ACCENT));
                                    },
                                    () -> p.sendMessage(Component.text("Muster #" + id + " gibt es nicht.", NamedTextColor.RED)));
                            return 1;
                        }).orElse(0))))
                .then(musterEntscheidung("freigeben", "ist freigegeben und steht im Musterbuch.",
                        "wartet nicht auf Prüfung (oder gibt es nicht).", (id, von) -> plugin.muster().freigeben(id, von)))
                .then(musterEntscheidung("ablehnen", "ist abgelehnt. Sasha schreibt der Person.",
                        "wartet nicht auf Prüfung (oder gibt es nicht).", (id, von) -> plugin.muster().ablehnen(id, von)))
                .then(musterEntscheidung("entfernen", "ist entfernt, alle Karten davon sind jetzt leer.",
                        "gibt es nicht.", (id, von) -> plugin.muster().entfernen(id, von))));

        root.then(Commands.literal("melden")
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

        root.then(Commands.literal("meldungen").requires(PfoteCommand::admin)
                .executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    if (s instanceof Player p) plugin.melden().uebersicht(p, false, 0);
                    else plugin.melden().liste(s);
                    return 1;
                })
                .then(Commands.literal("liste").executes(ctx -> {
                    plugin.melden().liste(ctx.getSource().getSender());
                    return 1;
                }))
                .then(Commands.literal("erledigt").then(Commands.argument("nummer", IntegerArgumentType.integer(1)).executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    int id = IntegerArgumentType.getInteger(ctx, "nummer");
                    boolean ok = plugin.melden().erledigen(id, s.getName());
                    s.sendMessage(Component.text("Meldung #" + id + (ok ? " ist erledigt. Mira bedankt sich per Brief."
                            : " gibt es nicht oder ist schon erledigt."), ok ? ACCENT : NamedTextColor.RED));
                    return ok ? 1 : 0;
                }))));

        root.then(Commands.literal("tagebuch").executes(ctx -> player(ctx).map(p -> {
            plugin.tagebuch().oeffnen(p);
            return 1;
        }).orElse(0)));

        root.then(Commands.literal("katalog").executes(ctx -> player(ctx).map(p -> {
            plugin.moebelMenue().oeffnen(p);
            return 1;
        }).orElse(0)));

        root.then(Commands.literal("moebel").requires(PfoteCommand::admin)
                .then(Commands.literal("geben").then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, plugin.moebel().katalog().alle().stream().map(Moebel::id).toList()))
                        .executes(ctx -> gibMoebel(plugin, ctx, 1))
                        .then(Commands.argument("anzahl", IntegerArgumentType.integer(1, 16))
                                .executes(ctx -> gibMoebel(plugin, ctx, IntegerArgumentType.getInteger(ctx, "anzahl"))))))
                .then(Commands.literal("alle").executes(ctx -> player(ctx).map(p -> {
                    var stand = plugin.staende().get(p);
                    for (Moebel m : plugin.moebel().katalog().alle()) {
                        plugin.geben(p, plugin.items().create(m.id(), 1));
                        stand.moebelEntdecken(m.id());
                    }
                    p.sendMessage(Component.text("✿ Je ein Stück von allen " + plugin.moebel().katalog().groesse()
                            + " Möbeln, und alle stehen jetzt in deinem Katalog.", ACCENT));
                    return 1;
                }).orElse(0)))
                .then(Commands.literal("zaehlen").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> {
                    var n = plugin.moebel().zaehlen(s);
                    p.sendMessage(Component.text("✿ " + s.name() + ": " + s.einrichtung().anzahl() + " von höchstens "
                            + plugin.moebel().hoechstens() + " Möbeln", ACCENT));
                    n.forEach((id, k) -> p.sendMessage(Component.text("  " + k + "× " + plugin.moebel().katalog().moebel(id)
                            .map(Moebel::name).orElse(id + " (unbekannt)"), SOFT)));
                })).orElse(0)))
                .then(Commands.literal("pruefen").executes(ctx -> player(ctx).map(p -> mitStadt(plugin, p, s -> {
                    int weg = plugin.moebel().pruefen(s);
                    p.sendMessage(Component.text(weg == 0 ? "✿ " + s.name() + ": Alle Möbel stehen richtig."
                            : "✿ " + s.name() + ": " + weg + " Möbel standen falsch und liegen jetzt im Lager.", ACCENT));
                })).orElse(0))));

        root.then(Commands.literal("eicheln").requires(PfoteCommand::admin)
                .then(Commands.argument("spieler", io.papermc.paper.command.brigadier.argument.ArgumentTypes.player())
                        .then(Commands.argument("betrag", com.mojang.brigadier.arguments.LongArgumentType.longArg(-1_000_000_000L, 1_000_000_000L))
                                .executes(ctx -> {
                                    Player ziel = ctx.getArgument("spieler", io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver.class)
                                            .resolve(ctx.getSource()).getFirst();
                                    long betrag = com.mojang.brigadier.arguments.LongArgumentType.getLong(ctx, "betrag");
                                    if (betrag >= 0) plugin.geldbeutel().geben(ziel, betrag);
                                    else plugin.geldbeutel().bezahlen(ziel, -betrag);
                                    ctx.getSource().getSender().sendMessage(Component.text("✿ " + ziel.getName() + " hat jetzt "
                                            + Eicheln.text(plugin.geldbeutel().stand(ziel)) + ".", ACCENT));
                                    return 1;
                                }))));

        root.then(Commands.literal("item").requires(PfoteCommand::admin)
                .then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, plugin.catalog().items().keySet()))
                        .executes(ctx -> gibItem(plugin, ctx, 1))
                        .then(Commands.argument("anzahl", IntegerArgumentType.integer(1, 64))
                                .executes(ctx -> gibItem(plugin, ctx, IntegerArgumentType.getInteger(ctx, "anzahl"))))));

        root.then(Commands.literal("museum").requires(PfoteCommand::admin)
                .then(Commands.literal("wand").then(Commands.argument("art", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, MuseumService.WAENDE))
                        .executes(ctx -> player(ctx).map(p -> {
                            String art = StringArgumentType.getString(ctx, "art");
                            if (!MuseumService.gueltigeWand(art)) {
                                p.sendMessage(Component.text("Wände: " + String.join(", ", MuseumService.WAENDE), NamedTextColor.RED));
                                return 0;
                            }
                            plugin.museum().wandSetzen(art, p);
                            p.sendMessage(Component.text("✿ Die Ausstellungswand \"" + art + "\" steht jetzt einen Block vor dir: 8 Stücke pro Reihe nach rechts, die Reihen stapeln sich nach oben.", ACCENT));
                            return 1;
                        }).orElse(0)))));

        root.then(Commands.literal("laden").requires(PfoteCommand::admin)
                .then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> suggest(b, plugin.laeden().katalog().laeden().keySet()))
                        .executes(ctx -> player(ctx).map(p -> plugin.laeden().kaufen(p, StringArgumentType.getString(ctx, "id")) ? 1 : 0).orElse(0))));

        root.then(Commands.literal("verkaufen").requires(PfoteCommand::admin).executes(ctx -> player(ctx).map(p -> {
            plugin.laeden().verkaufen(p);
            return 1;
        }).orElse(0)));
    }

    private static int gibItem(PfotenhainPlugin plugin, CommandContext<CommandSourceStack> ctx, int anzahl) {
        return player(ctx).map(p -> {
            String id = StringArgumentType.getString(ctx, "id");
            if (plugin.catalog().item(id).isEmpty()) {
                p.sendMessage(Component.text("Unbekannter Gegenstand: " + id, NamedTextColor.RED));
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
                p.sendMessage(Component.text("Unbekanntes Möbel: " + id, NamedTextColor.RED));
                return 0;
            }
            plugin.geben(p, plugin.items().create(id, anzahl));
            return 1;
        }).orElse(0);
    }

    private static int help(CommandSourceStack src) {
        src.getSender().sendMessage(Component.text("✿ Pfotenhain", ACCENT));
        for (String line : List.of("/pfote stadt – deine Stadt (Name, Freunde, Tor)",
                "/pfote stadt mappe – Stadtbericht, Bauprojekte, Charta, Bauwerke",
                "/pfote bewohner – deine Nachbarn und eure Freundschaft",
                "/pfote haus – dein Haus, dein Konto und der Kredit",
                "/pfote post – deine Post · /pfote fest – Feste im Jahr",
                "/pfote geburtstag TT.MM. – deinen Geburtstag eintragen",
                "/pfote heim · /pfote dorf · /pfote besuchen <Spieler>",
                "/pfote geldbeutel – deine Eicheln", "/pfote sammlung – dein Sammlungsbuch",
                "/pfote katalog – dein Möbelkatalog: bei Momo nachbestellen",
                "/pfote zeit – Uhrzeit, Jahreszeit, Wetter",
                "/pfote musik [an|aus] – Musik", "/pfote ambiente an|aus – Naturgeräusche",
                "/pfote zeitzone <Zone> – eigene Zeitzone", "/pfote pack – Ressourcenpaket neu laden")) {
            src.getSender().sendMessage(Component.text("  " + line, SOFT));
        }
        return 1;
    }

    private static int toggleMusic(PfotenhainPlugin plugin, CommandContext<CommandSourceStack> ctx, boolean on) {
        return player(ctx).map(p -> {
            plugin.prefs().music(p, on);
            if (!on) plugin.music().restart(p);
            p.sendMessage(Component.text(on ? "♪ Musik an" : "♪ Musik aus", ACCENT));
            return 1;
        }).orElse(0);
    }

    private static int toggleAmbience(PfotenhainPlugin plugin, CommandContext<CommandSourceStack> ctx, boolean on) {
        return player(ctx).map(p -> {
            plugin.prefs().ambience(p, on);
            p.sendMessage(Component.text(on ? "Naturgeräusche an" : "Naturgeräusche aus", ACCENT));
            return 1;
        }).orElse(0);
    }

    private static java.util.Optional<Player> player(CommandContext<CommandSourceStack> ctx) {
        if (ctx.getSource().getExecutor() instanceof Player p) return java.util.Optional.of(p);
        ctx.getSource().getSender().sendMessage(Component.text("Nur für Spieler.", NamedTextColor.RED));
        return java.util.Optional.empty();
    }

    private static LiteralArgumentBuilder<CommandSourceStack> musterEntscheidung(String wort, String gut, String schlecht,
                                                                                BiPredicate<Integer, String> tun) {
        return Commands.literal(wort).requires(PfoteCommand::admin)
                .then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    int id = IntegerArgumentType.getInteger(ctx, "id");
                    boolean ok = tun.test(id, s.getName());
                    s.sendMessage(Component.text("Muster #" + id + " " + (ok ? gut : schlecht), ok ? ACCENT : NamedTextColor.RED));
                    return ok ? 1 : 0;
                }));
    }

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
