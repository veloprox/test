package dev.pfotenhain.befehl;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.pfotenhain.PfotenhainPlugin;
import dev.pfotenhain.klang.Klang;
import dev.pfotenhain.npc.NpcDefinition;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.WeatherForecast;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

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

        root.then(Commands.literal("neuladen").requires(PfoteCommand::admin).executes(ctx -> {
            plugin.reloadEverything();
            ctx.getSource().getSender().sendMessage(Component.text("✿ Pfotenhain neu geladen.", ACCENT));
            return 1;
        }));

        return root.build();
    }

    private static int help(CommandSourceStack src) {
        src.getSender().sendMessage(Component.text("✿ Pfotenhain", ACCENT));
        for (String line : List.of("/pfote zeit – Uhrzeit, Jahreszeit, Wetter",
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
