package dev.pfotenhain.plattform;

import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.floodgate.api.FloodgateApi;

import java.util.List;
import java.util.UUID;
import java.util.function.IntConsumer;

/** Kapselt alle Floodgate-Zugriffe; wird nur geladen, wenn Floodgate installiert ist. */
final class FloodgateBridge {

    private final FloodgateApi api = FloodgateApi.getInstance();

    boolean isBedrock(UUID uuid) {
        return api.isFloodgatePlayer(uuid);
    }

    boolean sendSimpleForm(UUID uuid, String title, String content, List<String> buttons,
                           IntConsumer onClick, Runnable onClose) {
        SimpleForm.Builder b = SimpleForm.builder().title(title).content(content);
        for (String button : buttons) {
            b.button(button);
        }
        b.validResultHandler(response -> onClick.accept(response.clickedButtonId()));
        b.closedOrInvalidResultHandler(onClose);
        return api.sendForm(uuid, b.build());
    }
}
