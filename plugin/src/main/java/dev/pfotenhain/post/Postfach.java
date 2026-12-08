package dev.pfotenhain.post;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Die Briefe eines Empfängers: was schon im Briefkasten liegt und was Otto noch bringt. Rein
 * rechnerisch, gespeichert wird im {@link PostService}.
 */
public final class Postfach {

    /** So viele Briefe passen in einen Briefkasten (angekommen und unterwegs zusammen). */
    public static final int GROESSE = 20;

    private final List<Brief> briefe = new ArrayList<>();
    /** Anlässe, zu denen es schon einen Brief gab ("willkommen", "fest.neujahr.2026.mira"). */
    private final Set<String> erledigt = new TreeSet<>();
    /** Bis wann neue Briefe schon gemeldet wurden. */
    private Instant gemeldet;
    private boolean geaendert;

    public boolean voll() {
        return briefe.size() >= GROESSE;
    }

    /** Wirft einen Brief ein. @return false, wenn der Briefkasten voll ist */
    public boolean einwerfen(Brief b) {
        if (voll()) return false;
        briefe.add(b);
        briefe.sort(Comparator.comparing(Brief::ankunft).thenComparing(Brief::id));
        geaendert = true;
        return true;
    }

    /** Was schon im Briefkasten liegt, älteste zuerst. */
    public List<Brief> angekommen(Instant jetzt) {
        return briefe.stream().filter(b -> b.angekommen(jetzt)).toList();
    }

    /** Was Otto noch bringt. */
    public List<Brief> unterwegs(Instant jetzt) {
        return briefe.stream().filter(b -> !b.angekommen(jetzt)).toList();
    }

    public List<Brief> alle() {
        return List.copyOf(briefe);
    }

    public Optional<Brief> brief(String id) {
        return briefe.stream().filter(b -> b.id().equals(id)).findFirst();
    }

    /** Nimmt einen angekommenen Brief heraus. */
    public Optional<Brief> nehmen(String id, Instant jetzt) {
        Optional<Brief> b = brief(id).filter(x -> x.angekommen(jetzt));
        b.ifPresent(x -> {
            briefe.remove(x);
            geaendert = true;
        });
        return b;
    }

    /**
     * Briefe, die seit der letzten Meldung angekommen sind. Merkt sich, dass sie jetzt gemeldet sind.
     */
    public List<Brief> neuMelden(Instant jetzt) {
        Instant seit = gemeldet;
        List<Brief> neu = briefe.stream()
                .filter(b -> b.angekommen(jetzt) && (seit == null || b.ankunft().isAfter(seit)))
                .toList();
        if (gemeldet == null || jetzt.isAfter(gemeldet)) {
            gemeldet = jetzt;
            // nur speichern, wenn es etwas Neues gab: sonst würde jede Runde die Datei schreiben
            if (!neu.isEmpty()) geaendert = true;
        }
        return neu;
    }

    /** Für Admins: Alles, was unterwegs ist, liegt sofort im Kasten. @return wie viele Briefe */
    public int sofort(Instant jetzt) {
        int n = 0;
        for (int i = 0; i < briefe.size(); i++) {
            Brief b = briefe.get(i);
            if (b.angekommen(jetzt)) continue;
            briefe.set(i, new Brief(b.id(), b.von(), b.vonId(), b.titel(), b.seiten(), b.anhang(), b.geschickt(), jetzt, b.spaet()));
            n++;
        }
        if (n > 0) {
            briefe.sort(Comparator.comparing(Brief::ankunft).thenComparing(Brief::id));
            geaendert = true;
        }
        return n;
    }

    public Instant gemeldet() {
        return gemeldet;
    }

    public void gemeldet(Instant wann) {
        this.gemeldet = wann;
    }

    /** Liegt ein Brief mit dieser Kennung im Kasten oder ist er unterwegs? */
    public boolean hat(String id) {
        return brief(id).isPresent();
    }

    /** Gab es zu diesem Anlass schon einen Brief? */
    public boolean erledigt(String anlass) {
        return erledigt.contains(anlass);
    }

    /** Merkt sich einen Anlass. @return false, wenn er schon erledigt war */
    public boolean merken(String anlass) {
        boolean neu = erledigt.add(anlass);
        if (neu) geaendert = true;
        return neu;
    }

    public Set<String> erledigte() {
        return Set.copyOf(erledigt);
    }

    /** Vergisst Anlässe, die nicht mehr gebraucht werden (z. B. Feste aus alten Jahren). */
    public void aufraeumen(java.util.function.Predicate<String> weg) {
        if (erledigt.removeIf(weg)) geaendert = true;
    }

    public boolean geaendert() {
        return geaendert;
    }

    public void gespeichert() {
        geaendert = false;
    }
}
