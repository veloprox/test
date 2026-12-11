package dev.pfotenhain;

import dev.pfotenhain.sprache.T;
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;

import java.net.URL;

/**
 * Läuft vor dem Serverstart: meldet das eingebaute Datapack (Jahreszeiten-Biome ohne Vanilla-Musik) an.
 */
public final class PfotenhainBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        context.getLifecycleManager().registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY.newHandler(event -> {
            URL url = getClass().getResource("/datapack");
            if (url == null) {
                context.getLogger().warn(T.t("Eingebautes Datapack fehlt im Plugin-Jar."));
                return;
            }
            try {
                event.registrar().discoverPack(url.toURI(), "jahreszeiten", configurer -> configurer
                        .title(Component.text(T.t("Pfotenhain – Jahreszeiten")))
                        .autoEnableOnServerStart(true));
            } catch (Exception e) {
                context.getLogger().error(T.t("Datapack konnte nicht registriert werden"), e);
            }
        }));
    }
}
