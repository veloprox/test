package dev.pfotenhain.stadt;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.gemeinde.Gemeinde;
import dev.pfotenhain.haus.Ausstattung;
import dev.pfotenhain.haus.Hausstufe;
import dev.pfotenhain.moebel.Einrichtung;
import dev.pfotenhain.obst.Obstgarten;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Die Stadt eines Spielers: Name, Parzelle, Freunde, Tor und was dort heute schon ausgegraben wurde. */
public final class Stadt {

    /** Wer zu Besuch kommen darf. */
    public enum Tor {
        OFFEN("offen", T.k("alle dürfen zu Besuch kommen")),
        FREUNDE("freunde", T.k("nur Freunde dürfen zu Besuch kommen")),
        ZU("zu", T.k("niemand darf zu Besuch kommen"));

        private final String id;
        private final String text;

        Tor(String id, String text) {
            this.id = id;
            this.text = text;
        }

        public String id() {
            return id;
        }

        public String text() {
            return T.t(text);
        }

        public static Tor of(String s) {
            if (s == null) return FREUNDE;
            for (Tor t : values()) {
                if (t.id.equalsIgnoreCase(s.trim())) return t;
            }
            return FREUNDE;
        }
    }

    /**
     * Ein eingezogener Nachbar: wer, auf welchem Grundstück (Index im Stadtplan) und seit wann.
     *
     * @param spruch beigebrachtes Lieblingswort, gilt in dieser Stadt (null = das eigene aus bewohner.yml)
     * @param umzug  seit diesem Tag möchte der Nachbar fragen, ob ein Umzug in Ordnung wäre (null = nein)
     * @param auszug an diesem Tag ist Auszug; gesetzt nur, wenn die Gründer:in zugestimmt hat (null = bleibt)
     * @param bleibt bis zu diesem Tag kommt keine neue Umzugsfrage (nach „Bleib doch!“; null = egal)
     * @param zimmer  Fassung des Zimmers unter dem Häuschen (0 = noch keins, nur das kleine Häuschen aus
     *                Version 1.0; siehe {@link Nachbarzimmer#FASSUNG})
     */
    public record Nachbar(String id, int grundstueck, LocalDate seit, String spruch, LocalDate umzug,
                          LocalDate auszug, LocalDate bleibt, int zimmer) {

        public Nachbar {
            zimmer = Math.max(0, zimmer);
        }

        /** Ein Nachbar ohne Besonderheiten (und noch ohne Zimmer, siehe {@link #mitZimmer(int)}). */
        public Nachbar(String id, int grundstueck, LocalDate seit) {
            this(id, grundstueck, seit, null, null, null, null, 0);
        }

        public Nachbar mitSpruch(String wort) {
            return new Nachbar(id, grundstueck, seit, wort, umzug, auszug, bleibt, zimmer);
        }

        /** Möchte fragen, ob ein Umzug in Ordnung wäre. */
        public Nachbar fragtNachUmzug(LocalDate tag) {
            return new Nachbar(id, grundstueck, seit, spruch, tag, null, bleibt, zimmer);
        }

        /** „Bleib doch!“: keine Frage mehr bis {@code bis}. */
        public Nachbar bleibtBis(LocalDate bis) {
            return new Nachbar(id, grundstueck, seit, spruch, null, null, bis, zimmer);
        }

        /** Die Gründer:in hat zugestimmt: Auszug am Tag {@code tag}. */
        public Nachbar ziehtAus(LocalDate tag) {
            return new Nachbar(id, grundstueck, seit, spruch, null, tag, bleibt, zimmer);
        }

        /** Das Häuschen hat jetzt ein Zimmer dieser Fassung. */
        public Nachbar mitZimmer(int fassung) {
            return new Nachbar(id, grundstueck, seit, spruch, umzug, auszug, bleibt, fassung);
        }

        /** Gibt es unter dem Häuschen schon ein Zimmer (sonst wohnt der Nachbar noch im kleinen Häuschen)? */
        public boolean hatZimmer() {
            return zimmer > 0;
        }

        /** Wartet auf eine Antwort zur Umzugsfrage. */
        public boolean fragt() {
            return umzug != null && auszug == null;
        }
    }

    /**
     * Ein Auszug: an welchem Tag, in welcher Stadt das neue Zuhause ist (null = noch unterwegs) und welches
     * Lieblingswort hier beigebracht war (null = keins). Das Wort nimmt der Nachbar mit ins neue Zuhause.
     */
    public record Ehemalig(LocalDate tag, String neueStadt, String spruch) {
        public Ehemalig(LocalDate tag, String neueStadt) {
            this(tag, neueStadt, null);
        }
    }

    private final UUID besitzer;
    private final Parzellen.Zelle zelle;
    /** Welche der Gegenden der Zelle bei der Gründung gewählt wurde (0 vor Version 1.1). */
    private final int variante;
    /** Fassung des Stadtplans, siehe {@link StadtLayout#FASSUNG}. */
    private final int fassung;
    private final LocalDate gegruendet;
    private final Set<UUID> freunde = new LinkedHashSet<>();
    private final Set<Integer> gegraben = new HashSet<>();
    private volatile String besitzerName;
    private volatile String name;
    private volatile Tor tor;
    private volatile boolean gebaut;
    private String dach;
    private String wand;
    private LocalDate grabTag;
    private final List<Nachbar> nachbarn = new ArrayList<>();
    private LocalDate letzterEinzug;
    private LocalDate letzterAuszug;
    private LocalDate umzugGeprueft;
    private final Map<String, Ehemalig> ehemalige = new LinkedHashMap<>();
    private Hausstufe hausStufe = Hausstufe.HAEUSCHEN;
    private Hausstufe innenStufe;
    private Hausstufe ausbau;
    private LocalDate ausbauTag;
    private boolean altesHaus;
    private boolean hausNeuigkeit;
    private Ausstattung ausstattung = new Ausstattung();
    private final Gemeinde gemeinde = new Gemeinde();
    /** Gründungsbaum (ab Fassung 2): Stufe (−1 = noch nicht gepflanzt), Tage mit Gießen, zuletzt gegossen. */
    private int baumStufe = -1;
    private int baumPflege;
    private LocalDate baumGegossen;
    private final Einrichtung einrichtung = new Einrichtung();
    private final Obstgarten obstgarten = new Obstgarten();

    public Stadt(UUID besitzer, String besitzerName, String name, Parzellen.Zelle zelle, LocalDate gegruendet,
                 Tor tor, String dach, String wand) {
        this(besitzer, besitzerName, name, zelle, 0, StadtLayout.ALTE_FASSUNG, gegruendet, tor, dach, wand);
    }

    public Stadt(UUID besitzer, String besitzerName, String name, Parzellen.Zelle zelle, int variante, int fassung,
                 LocalDate gegruendet, Tor tor, String dach, String wand) {
        this.besitzer = besitzer;
        this.besitzerName = besitzerName;
        this.name = name;
        this.zelle = zelle;
        this.variante = variante;
        this.fassung = fassung;
        this.gegruendet = gegruendet;
        this.tor = tor;
        this.dach = dach;
        this.wand = wand;
    }

    public UUID besitzer() {
        return besitzer;
    }

    public String besitzerName() {
        return besitzerName;
    }

    public void besitzerName(String n) {
        this.besitzerName = n;
    }

    public String name() {
        return name;
    }

    public void name(String n) {
        this.name = n;
    }

    public Parzellen.Zelle zelle() {
        return zelle;
    }

    public int variante() {
        return variante;
    }

    public int fassung() {
        return fassung;
    }

    /** Hat die Stadt einen Gründungsbaum? (Städte ab Fassung 2; ältere haben dort ihre große Eiche.) */
    public boolean hatGruendungsbaum() {
        return fassung >= 2;
    }

    public synchronized int baumStufe() {
        return baumStufe;
    }

    public synchronized void baumStufe(int stufe) {
        this.baumStufe = stufe;
    }

    public synchronized int baumPflege() {
        return baumPflege;
    }

    public synchronized LocalDate baumGegossen() {
        return baumGegossen;
    }

    /** Gießen: zählt nur einmal am Tag. true, wenn es heute das erste Mal war. */
    public synchronized boolean baumGiessen(LocalDate heute) {
        if (heute.equals(baumGegossen)) return false;
        baumGegossen = heute;
        baumPflege++;
        return true;
    }

    /** Stand aus staedte.yml. */
    public synchronized void baumLaden(int stufe, int pflege, LocalDate gegossen) {
        this.baumStufe = stufe;
        this.baumPflege = Math.max(0, pflege);
        this.baumGegossen = gegossen;
    }

    public LocalDate gegruendet() {
        return gegruendet;
    }

    public Tor tor() {
        return tor;
    }

    public void tor(Tor t) {
        this.tor = t;
    }

    public boolean gebaut() {
        return gebaut;
    }

    public void gebaut(boolean b) {
        this.gebaut = b;
    }

    public String dach() {
        return dach;
    }

    public String wand() {
        return wand;
    }

    public synchronized Set<UUID> freunde() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(freunde));
    }

    /** Fügt hinzu oder entfernt; true = ist jetzt Freund. */
    public synchronized boolean freundUmschalten(UUID id) {
        if (freunde.remove(id)) return false;
        freunde.add(id);
        return true;
    }

    public synchronized void freundHinzu(UUID id) {
        freunde.add(id);
    }

    public synchronized boolean istFreund(UUID id) {
        return freunde.contains(id);
    }

    /** Besitzer und Freunde dürfen bauen, graben und Truhen öffnen. */
    public boolean darfBauen(UUID id) {
        return besitzer.equals(id) || istFreund(id);
    }

    /** Bauwerke, Charta, Stadtbericht, Treibgut und Stadttafel (seit 0.6). */
    public Gemeinde gemeinde() {
        return gemeinde;
    }

    /** Die aufgestellten Möbel, drinnen und draußen (seit 0.7). */
    public Einrichtung einrichtung() {
        return einrichtung;
    }

    /** Die Obstbäume (seit 1.1): die Obstwiese der Gründung und alles, was später gepflanzt wurde. */
    public Obstgarten obstgarten() {
        return obstgarten;
    }

    public boolean darfBesuchen(UUID id) {
        return darfBauen(id) || tor == Tor.OFFEN;
    }

    /** Welche Grabstellen (Index in der Tagesliste) heute schon ausgegraben sind. */
    public synchronized Set<Integer> gegraben(LocalDate heute) {
        if (!heute.equals(grabTag)) return Set.of();
        return Set.copyOf(gegraben);
    }

    public synchronized void graben(LocalDate heute, int index) {
        if (!heute.equals(grabTag)) {
            grabTag = heute;
            gegraben.clear();
        }
        gegraben.add(index);
    }

    public synchronized LocalDate grabTag() {
        return grabTag;
    }

    synchronized void grabStand(LocalDate tag, Set<Integer> stellen) {
        grabTag = tag;
        gegraben.clear();
        gegraben.addAll(stellen);
    }

    public synchronized List<Nachbar> nachbarn() {
        return List.copyOf(nachbarn);
    }

    public synchronized Optional<Nachbar> nachbar(String id) {
        return nachbarn.stream().filter(n -> n.id().equals(id)).findFirst();
    }

    /** Das erste freie Grundstück unter {@code anzahl} vorhandenen, sonst -1. */
    public synchronized int freiesGrundstueck(int anzahl) {
        for (int i = 0; i < anzahl; i++) {
            int g = i;
            if (nachbarn.stream().noneMatch(n -> n.grundstueck() == g)) return i;
        }
        return -1;
    }

    public synchronized void einziehen(Nachbar n) {
        nachbarn.removeIf(alt -> alt.id().equals(n.id()) || alt.grundstueck() == n.grundstueck());
        nachbarn.add(n);
        letzterEinzug = n.seit();
    }

    public synchronized boolean ausziehen(String id) {
        return nachbarn.removeIf(n -> n.id().equals(id));
    }

    /** Ändert einen Nachbarn (beigebrachtes Wort, Umzug); false, wenn er hier nicht wohnt. */
    public synchronized boolean aendern(String id, java.util.function.UnaryOperator<Nachbar> f) {
        for (int i = 0; i < nachbarn.size(); i++) {
            if (nachbarn.get(i).id().equals(id)) {
                nachbarn.set(i, f.apply(nachbarn.get(i)));
                return true;
            }
        }
        return false;
    }

    /** Wann zuletzt jemand ausgezogen ist (null = noch nie). */
    public synchronized LocalDate letzterAuszug() {
        return letzterAuszug;
    }

    /** Merkt sich einen Auszug (für die Pause bis zum nächsten Einzug und gegen ein schnelles Wiederkommen). */
    public synchronized void ausgezogen(String id, LocalDate tag) {
        ausgezogen(id, tag, null);
    }

    /** Wie {@link #ausgezogen(String, LocalDate)}, mit dem Lieblingswort, das hier beigebracht war (oder null). */
    public synchronized void ausgezogen(String id, LocalDate tag, String spruch) {
        letzterAuszug = tag;
        ehemalige.put(id, new Ehemalig(tag, null, spruch));
    }

    /** Wer hier einmal gewohnt hat. */
    public synchronized Map<String, Ehemalig> ehemalige() {
        return Map.copyOf(ehemalige);
    }

    /** Ein ehemaliger Nachbar hat ein neues Zuhause gefunden. */
    public synchronized void neuesZuhause(String id, String stadtName) {
        Ehemalig e = ehemalige.get(id);
        if (e != null) ehemalige.put(id, new Ehemalig(e.tag(), stadtName, e.spruch()));
    }

    /** Vergisst Auszüge, die länger als {@code tage} her sind. */
    public synchronized void ehemaligeAufraeumen(LocalDate heute, int tage) {
        ehemalige.values().removeIf(e -> e.tag().plusDays(tage).isBefore(heute));
    }

    /** An welchem Tag zuletzt geschaut wurde, ob jemand weiterziehen möchte. */
    public synchronized LocalDate umzugGeprueft() {
        return umzugGeprueft;
    }

    public synchronized void umzugGeprueft(LocalDate tag) {
        umzugGeprueft = tag;
    }

    /** Für staedte.yml: auszug, geprueft, ehemalige: {id: {tag, stadt, spruch}}. Leer, wenn es nichts gibt. */
    public synchronized Map<String, Object> umzuegeAlsMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        if (letzterAuszug != null) m.put("auszug", letzterAuszug.toString());
        if (umzugGeprueft != null) m.put("geprueft", umzugGeprueft.toString());
        if (!ehemalige.isEmpty()) {
            Map<String, Object> e = new LinkedHashMap<>();
            ehemalige.forEach((id, x) -> {
                Map<String, Object> eintrag = new LinkedHashMap<>();
                eintrag.put("tag", x.tag().toString());
                if (x.neueStadt() != null) eintrag.put("stadt", x.neueStadt());
                if (x.spruch() != null) eintrag.put("spruch", x.spruch());
                e.put(id, eintrag);
            });
            m.put("ehemalige", e);
        }
        return m;
    }

    /** Liest den Abschnitt aus {@link #umzuegeAlsMap()}; Kaputtes wird übersprungen. */
    public synchronized void umzuegeLaden(Map<?, ?> m) {
        letzterAuszug = null;
        umzugGeprueft = null;
        ehemalige.clear();
        if (m == null) return;
        letzterAuszug = datum(m.get("auszug") == null ? null : m.get("auszug").toString());
        umzugGeprueft = datum(m.get("geprueft") == null ? null : m.get("geprueft").toString());
        if (m.get("ehemalige") instanceof Map<?, ?> e) {
            e.forEach((id, x) -> {
                if (!(x instanceof Map<?, ?> eintrag)) return;
                LocalDate tag = datum(eintrag.get("tag") == null ? null : eintrag.get("tag").toString());
                if (tag == null || id == null || id.toString().isBlank()) return;
                Object stadt = eintrag.get("stadt");
                Object spruch = eintrag.get("spruch");
                ehemalige.put(id.toString(), new Ehemalig(tag, stadt == null ? null : stadt.toString(),
                        spruch == null || spruch.toString().isBlank() ? null : spruch.toString()));
            });
        }
    }

    /** Wann zuletzt jemand eingezogen ist (null = noch nie). */
    public synchronized LocalDate letzterEinzug() {
        return letzterEinzug;
    }

    /** Für staedte.yml: [{id, grundstueck, seit, spruch?, umzug?, auszug?, bleibt?, zimmer}, …]. */
    public synchronized List<Map<String, Object>> nachbarnAlsListe() {
        List<Map<String, Object>> liste = new ArrayList<>();
        for (Nachbar n : nachbarn) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", n.id());
            m.put("grundstueck", n.grundstueck());
            m.put("seit", n.seit().toString());
            if (n.spruch() != null) m.put("spruch", n.spruch());
            if (n.umzug() != null) m.put("umzug", n.umzug().toString());
            if (n.auszug() != null) m.put("auszug", n.auszug().toString());
            if (n.bleibt() != null) m.put("bleibt", n.bleibt().toString());
            m.put("zimmer", n.zimmer());
            liste.add(m);
        }
        return liste;
    }

    /**
     * Liest die Nachbarn aus staedte.yml. Kaputte Einträge werden übersprungen, ein kaputtes Datum ersetzt.
     * Ohne {@code zimmer} (gespeichert vor Version 1.1) wohnt der Nachbar noch im kleinen Häuschen.
     */
    public static List<Nachbar> nachbarnAusListe(List<Map<?, ?>> liste, LocalDate ersatzDatum) {
        List<Nachbar> out = new ArrayList<>();
        for (Map<?, ?> m : liste) {
            Object wer = m.get("id");
            Object g = m.get("grundstueck");
            if (wer == null || wer.toString().isBlank() || !(g instanceof Number n) || n.intValue() < 0) continue;
            LocalDate seit = datum(m.get("seit") == null ? null : m.get("seit").toString());
            Object spruch = m.get("spruch");
            out.add(new Nachbar(wer.toString(), n.intValue(), seit == null ? ersatzDatum : seit,
                    spruch == null || spruch.toString().isBlank() ? null : spruch.toString(), datumAus(m, "umzug"),
                    datumAus(m, "auszug"), datumAus(m, "bleibt"), m.get("zimmer") instanceof Number z ? z.intValue() : 0));
        }
        return out;
    }

    private static LocalDate datumAus(Map<?, ?> m, String schluessel) {
        Object o = m.get(schluessel);
        return o == null ? null : datum(o.toString());
    }

    /** "2026-12-08" oder null bei leer oder kaputt. */
    public static LocalDate datum(String s) {
        try {
            return s == null ? null : LocalDate.parse(s);
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }

    synchronized void nachbarnLaden(List<Nachbar> liste, LocalDate letzter) {
        nachbarn.clear();
        nachbarn.addAll(liste);
        letzterEinzug = letzter;
    }

    // ---- Haus --------------------------------------------------------------------------------------

    /** Wie weit das Haus ausgebaut ist (außen). */
    public synchronized Hausstufe hausStufe() {
        return hausStufe;
    }

    /** Stufe der gebauten Innenräume; null, solange es noch keine gibt. */
    public synchronized Hausstufe innenStufe() {
        return innenStufe;
    }

    public synchronized void innenStufe(Hausstufe s) {
        innenStufe = s;
    }

    /** Der bestellte Ausbau (null = keiner) und an welchem Spieltag er bestellt wurde. */
    public synchronized Hausstufe ausbau() {
        return ausbau;
    }

    public synchronized LocalDate ausbauTag() {
        return ausbauTag;
    }

    /** Bruno soll ausbauen: Fertig ist es am nächsten Spieltag. */
    public synchronized boolean ausbauBestellen(LocalDate heute) {
        if (ausbau != null || hausStufe.letzte()) return false;
        ausbau = hausStufe.naechste();
        ausbauTag = heute;
        return true;
    }

    /** Ist der bestellte Ausbau heute fällig (bestellt an einem früheren Spieltag)? */
    public synchronized boolean ausbauFaellig(LocalDate heute) {
        return ausbau != null && ausbauTag != null && heute.isAfter(ausbauTag);
    }

    /** Der Ausbau steht: neue Stufe außen und innen. */
    public synchronized void ausgebaut(Hausstufe neu) {
        hausStufe = neu;
        innenStufe = neu;
        ausbau = null;
        ausbauTag = null;
        altesHaus = false;
    }

    /** Für Admins: Stufe setzen, ohne zu bauen (das erledigt der Aufrufer). */
    public synchronized void hausStufe(Hausstufe s) {
        hausStufe = s;
    }

    /** Das Häuschen stammt noch aus Version 0.2/0.3 (mit Möbeln drin, ohne Innenräume). */
    public synchronized boolean altesHaus() {
        return altesHaus;
    }

    /** Das alte Häuschen ist umgebaut (Möbel im Lager, neue Fassade). */
    public synchronized void altesHausErledigt() {
        altesHaus = false;
    }

    public synchronized boolean hausNeuigkeit() {
        return hausNeuigkeit;
    }

    public synchronized void hausNeuigkeit(boolean b) {
        hausNeuigkeit = b;
    }

    public synchronized Ausstattung ausstattung() {
        return ausstattung;
    }

    /**
     * Für staedte.yml: stufe, innen, ausbau, tag, alt, neu und ausstattung (eine flache Map mit
     * Schlüsseln wie "haupt.wand"; im YAML werden daraus verschachtelte Abschnitte).
     */
    public synchronized Map<String, Object> hausAlsMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("stufe", hausStufe.nummer());
        if (innenStufe != null) m.put("innen", innenStufe.nummer());
        if (ausbau != null) {
            m.put("ausbau", ausbau.nummer());
            m.put("tag", ausbauTag.toString());
        }
        if (altesHaus) m.put("alt", true);
        if (hausNeuigkeit) m.put("neu", true);
        Map<String, String> a = ausstattung.alsMap();
        if (!a.isEmpty()) m.put("ausstattung", new java.util.TreeMap<>(a));
        return m;
    }

    /**
     * Liest das Haus aus staedte.yml (Aufbau wie {@link #hausAlsMap()}). Ohne Eintrag (null) stammt die
     * Stadt aus einer Version vor 0.4: Steht ihr Häuschen schon, ist es das alte mit Möbeln drin.
     * Muss nach {@link #gebaut(boolean)} aufgerufen werden.
     */
    public synchronized void hausLaden(Map<?, ?> m) {
        if (m == null) {
            hausStufe = Hausstufe.HAEUSCHEN;
            innenStufe = null;
            altesHaus = gebaut;
            return;
        }
        hausStufe = Hausstufe.von(zahl(m.get("stufe"), 0));
        int innen = zahl(m.get("innen"), -1);
        // innen darf größer sein als außen: Admins können ein Haus außen zurückbauen, die Zimmer bleiben
        innenStufe = innen < 0 ? null : Hausstufe.von(innen);
        int geplant = zahl(m.get("ausbau"), -1);
        ausbauTag = m.get("tag") == null ? null : datum(m.get("tag").toString());
        ausbau = geplant > hausStufe.nummer() && ausbauTag != null ? Hausstufe.von(geplant) : null;
        if (ausbau == null) ausbauTag = null;
        altesHaus = Boolean.TRUE.equals(m.get("alt"));
        hausNeuigkeit = Boolean.TRUE.equals(m.get("neu"));
        Map<String, String> a = new LinkedHashMap<>();
        if (m.get("ausstattung") instanceof Map<?, ?> am) {
            am.forEach((k, v) -> {
                if (k != null && v instanceof String text) a.put(k.toString(), text);
            });
        }
        ausstattung = new Ausstattung(a);
    }

    private static int zahl(Object o, int sonst) {
        return o instanceof Number n ? n.intValue() : sonst;
    }

    /** Erlaubte Stadtnamen: 3 bis 20 Zeichen, Buchstaben (auch Umlaute), Leerzeichen und Bindestriche. */
    public static boolean gueltigerName(String name) {
        if (name == null) return false;
        String n = name.trim();
        return n.length() >= 3 && n.length() <= 20 && n.matches("[\\p{L}][\\p{L} \\-]*[\\p{L}]");
    }
}
