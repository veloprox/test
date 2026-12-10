package dev.pfotenhain.muster;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Zählt Ereignisse je Absender (z. B. falsche Codes je IP) in einem gleitenden Zeitfenster. Wer zu
 * viele hat, muss warten. Für mehrere Threads gedacht (der Webserver hat mehrere).
 */
public final class Bremse {

    private final int hoechstens;
    private final long fensterMs;
    private final Map<String, ArrayDeque<Long>> spuren = new HashMap<>();

    public Bremse(int hoechstens, long fensterMs) {
        this.hoechstens = hoechstens;
        this.fensterMs = fensterMs;
    }

    /** Hat dieser Absender sein Maß im Fenster schon voll? */
    public synchronized boolean voll(String wer, long jetztMs) {
        ArrayDeque<Long> s = spuren.get(wer);
        if (s == null) return false;
        kuerzen(s, jetztMs);
        if (s.isEmpty()) {
            spuren.remove(wer);
            return false;
        }
        return s.size() >= hoechstens;
    }

    /** Ein Ereignis zählen. */
    public synchronized void zaehlen(String wer, long jetztMs) {
        ArrayDeque<Long> s = spuren.computeIfAbsent(wer, k -> new ArrayDeque<>());
        kuerzen(s, jetztMs);
        s.addLast(jetztMs);
        while (s.size() > hoechstens) s.removeFirst();
        if (spuren.size() > 10_000) aufraeumen(jetztMs);
    }

    /** Zählen und sagen, ob das Maß jetzt (schon vorher) voll ist. */
    public synchronized boolean zaehlenUndVoll(String wer, long jetztMs) {
        boolean schon = voll(wer, jetztMs);
        if (!schon) zaehlen(wer, jetztMs);
        return schon;
    }

    public synchronized void aufraeumen(long jetztMs) {
        for (Iterator<ArrayDeque<Long>> it = spuren.values().iterator(); it.hasNext(); ) {
            ArrayDeque<Long> s = it.next();
            kuerzen(s, jetztMs);
            if (s.isEmpty()) it.remove();
        }
    }

    private void kuerzen(ArrayDeque<Long> s, long jetztMs) {
        while (!s.isEmpty() && s.peekFirst() <= jetztMs - fensterMs) s.removeFirst();
    }
}
