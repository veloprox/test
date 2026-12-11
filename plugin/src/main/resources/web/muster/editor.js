// Sashas Muster-Leinwand: 32 × 32 Punkte in Minecraft-Kartenfarben.
// Ein Punkt ist ein Kartenbyte: Grundfarbe × 4 + Helligkeit; 0 ist durchsichtig.
'use strict';

(function () {
  const N = 32;
  const MAX_SCHRITTE = 100;
  const NAME = /^[\p{L}\p{N} .,!?'&()+:-]{1,24}$/u;
  // Helligkeiten von dunkel nach hell (Kartenfarben: 3 = 135, 0 = 180, 1 = 220, 2 = 255)
  const HELL = [3, 0, 1, 2];
  const $ = (id) => document.getElementById(id);
  // Sprache der Seite (der Server liefert index.html auf Deutsch oder Englisch): T('deutsch', 'english')
  const EN = document.documentElement.lang === 'en';
  const T = (de, en) => (EN ? en : de);

  const leinwand = $('leinwand');
  const ctx = leinwand.getContext('2d');

  let code = '';
  let musterId = -1;
  let farben = new Map();
  let px = new Uint8Array(N * N);
  let farbe = 0;
  let werkzeug = 'stift';
  let spiegeln = false;
  let raster = true;
  let geaendert = false;
  let malt = false;
  let letzter = null;
  const zurueck = [];
  const vor = [];

  // ---- Hilfen -------------------------------------------------------------------------------

  function normal(c) {
    return String(c || '').toUpperCase().replace(/[\s-]/g, '');
  }

  function hex(a) {
    let s = '';
    for (const b of a) s += b.toString(16).padStart(2, '0');
    return s;
  }

  function ausHex(s) {
    const a = new Uint8Array(N * N);
    if (typeof s !== 'string' || s.length !== 2 * N * N || !/^[0-9a-f]+$/i.test(s)) return a;
    for (let i = 0; i < a.length; i++) {
      const b = parseInt(s.substr(2 * i, 2), 16);
      a[i] = farben.has(b) ? b : 0;
    }
    return a;
  }

  function gleich(a, b) {
    if (a.length !== b.length) return false;
    for (let i = 0; i < a.length; i++) if (a[i] !== b[i]) return false;
    return true;
  }

  function meldung(text, art) {
    const s = $('status');
    s.textContent = text || '';
    s.className = 'meldung' + (art ? ' ' + art : '');
    s.hidden = !text;
  }

  function codeFehler(text) {
    const f = $('codefehler');
    f.textContent = text || '';
    f.hidden = !text;
  }

  async function api(was, daten) {
    let r;
    try {
      r = await fetch('api/' + was, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams(daten),
        cache: 'no-store',
        credentials: 'omit'
      });
    } catch (e) {
      throw new Error(T('Pfotenhain ist gerade nicht erreichbar. Versuch es gleich noch mal.', 'Pfotenhain can\'t be reached right now. Please try again in a moment.'));
    }
    let j = null;
    try {
      j = await r.json();
    } catch (e) {
      j = null;
    }
    if (!r.ok || !j || j.ok !== true) {
      throw new Error(j && typeof j.fehler === 'string' ? j.fehler : T('Da ist etwas schiefgegangen (', 'Something went wrong (') + r.status + ').');
    }
    return j;
  }

  // ---- Farben -------------------------------------------------------------------------------

  function rgb(f) {
    const n = parseInt(f.slice(1), 16);
    return [n >> 16, (n >> 8) & 255, n & 255];
  }

  function hsl(f) {
    const [r, g, b] = rgb(f).map((v) => v / 255);
    const max = Math.max(r, g, b);
    const min = Math.min(r, g, b);
    const l = (max + min) / 2;
    const d = max - min;
    if (d === 0) return [0, 0, l];
    const s = d / (1 - Math.abs(2 * l - 1));
    let h;
    if (max === r) h = ((g - b) / d) % 6;
    else if (max === g) h = (b - r) / d + 2;
    else h = (r - g) / d + 4;
    return [(h * 60 + 360) % 360, s, l];
  }

  function palette() {
    const basen = [...new Set([...farben.keys()].map((b) => b >> 2))].filter((g) => farben.has(g * 4 + 2));
    const art = (g) => {
      const [h, s, l] = hsl(farben.get(g * 4 + 2));
      // Grautöne zuerst (hell nach dunkel), dann nach Farbton in zwölf Stufen, darin hell nach dunkel
      return s < 0.15 ? [-1, -l] : [Math.floor(((h + 15) % 360) / 30), -l];
    };
    basen.sort((a, b) => {
      const [x1, y1] = art(a);
      const [x2, y2] = art(b);
      return x1 - x2 || y1 - y2;
    });
    const p = $('palette');
    p.replaceChildren(feld(0));
    for (const g of basen) p.append(feld(g * 4 + 2));
  }

  function feld(byte) {
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'feld';
    b.dataset.byte = String(byte);
    const titel = byte === 0 ? T('Durchsichtig', 'Transparent') : farben.get(byte);
    b.title = titel;
    b.setAttribute('aria-label', titel);
    if (byte === 0) b.classList.add('durchsichtig');
    else b.style.backgroundColor = farben.get(byte);
    b.addEventListener('click', () => waehlen(byte));
    return b;
  }

  function waehlen(byte) {
    farbe = byte;
    if (werkzeug === 'radierer' || werkzeug === 'pipette') setzeWerkzeug('stift');
    farbwahl();
  }

  function farbwahl() {
    const basis = farbe === 0 ? -1 : farbe >> 2;
    const t = $('toene');
    t.replaceChildren();
    if (basis >= 0) {
      for (const h of HELL) {
        const b = basis * 4 + h;
        if (farben.has(b)) t.append(feld(b));
      }
    }
    for (const el of document.querySelectorAll('.feld[data-byte]')) {
      const b = Number(el.dataset.byte);
      const inPalette = el.parentElement && el.parentElement.id === 'palette';
      el.classList.toggle('gewaehlt', inPalette ? (b === 0 ? farbe === 0 : (b >> 2) === basis) : b === farbe);
    }
    const a = $('aktuell');
    a.classList.toggle('durchsichtig', farbe === 0);
    a.style.backgroundColor = farbe === 0 ? '' : farben.get(farbe);
    $('aktuellname').textContent = farbe === 0 ? T('Durchsichtig', 'Transparent') : T('Farbe ', 'Color ') + farben.get(farbe);
  }

  // ---- Zeichnen -----------------------------------------------------------------------------

  function zeichnen() {
    const s = leinwand.width / N;
    const h = s / 2;
    for (let y = 0; y < N; y++) {
      for (let x = 0; x < N; x++) {
        const b = px[y * N + x];
        if (b === 0) {
          ctx.fillStyle = '#f4ead9';
          ctx.fillRect(x * s, y * s, s, s);
          ctx.fillStyle = '#e4d2b6';
          ctx.fillRect(x * s, y * s, h, h);
          ctx.fillRect(x * s + h, y * s + h, h, h);
        } else {
          ctx.fillStyle = farben.get(b) || '#000000';
          ctx.fillRect(x * s, y * s, s, s);
        }
      }
    }
    if (raster) {
      // Jede Linie doppelt, dunkel und hell daneben: so sieht man sie auf hellen und dunklen Farben
      ctx.save();
      ctx.lineWidth = 1;
      const linien = [
        [1, 0.5, 'rgba(40,30,22,0.20)'], [1, 1.5, 'rgba(255,255,255,0.14)'],
        [8, 0.5, 'rgba(40,30,22,0.45)'], [8, 1.5, 'rgba(255,255,255,0.32)']
      ];
      for (const [abstand, versatz, farbeLinie] of linien) {
        ctx.strokeStyle = farbeLinie;
        ctx.beginPath();
        for (let i = abstand; i < N; i += abstand) {
          const p = Math.round(i * s) + versatz;
          ctx.moveTo(p, 0);
          ctx.lineTo(p, leinwand.height);
          ctx.moveTo(0, p);
          ctx.lineTo(leinwand.width, p);
        }
        ctx.stroke();
      }
      ctx.restore();
    }
    if (spiegeln) {
      ctx.save();
      ctx.strokeStyle = 'rgba(217,115,58,0.9)';
      ctx.lineWidth = 2;
      ctx.setLineDash([8, 6]);
      ctx.beginPath();
      ctx.moveTo(leinwand.width / 2, 0);
      ctx.lineTo(leinwand.width / 2, leinwand.height);
      ctx.stroke();
      ctx.restore();
    }
  }

  function punktBei(ev) {
    const r = leinwand.getBoundingClientRect();
    const x = Math.floor(((ev.clientX - r.left) / r.width) * N);
    const y = Math.floor(((ev.clientY - r.top) / r.height) * N);
    return x < 0 || y < 0 || x >= N || y >= N ? null : [x, y];
  }

  function setzen(x, y) {
    const b = werkzeug === 'radierer' ? 0 : farbe;
    px[y * N + x] = b;
    if (spiegeln) px[y * N + (N - 1 - x)] = b;
  }

  function linie(a, b) {
    let [x0, y0] = a;
    const [x1, y1] = b;
    const dx = Math.abs(x1 - x0);
    const dy = -Math.abs(y1 - y0);
    const sx = x0 < x1 ? 1 : -1;
    const sy = y0 < y1 ? 1 : -1;
    let fehler = dx + dy;
    for (;;) {
      setzen(x0, y0);
      if (x0 === x1 && y0 === y1) break;
      const e2 = 2 * fehler;
      if (e2 >= dy) {
        fehler += dy;
        x0 += sx;
      }
      if (e2 <= dx) {
        fehler += dx;
        y0 += sy;
      }
    }
  }

  function fuellen(x0, y0, neu) {
    const alt = px[y0 * N + x0];
    if (alt === neu) return;
    const stapel = [[x0, y0]];
    while (stapel.length) {
      const [x, y] = stapel.pop();
      if (x < 0 || y < 0 || x >= N || y >= N || px[y * N + x] !== alt) continue;
      px[y * N + x] = neu;
      stapel.push([x + 1, y], [x - 1, y], [x, y + 1], [x, y - 1]);
    }
  }

  function merken() {
    zurueck.push(px.slice());
    if (zurueck.length > MAX_SCHRITTE) zurueck.shift();
    vor.length = 0;
  }

  function fertig() {
    const vorher = zurueck[zurueck.length - 1];
    if (vorher && gleich(vorher, px)) {
      zurueck.pop();
    } else {
      geaendert = true;
      entwurfMerken();
    }
    zeichnen();
    knoepfe();
  }

  function rueckgaengig() {
    if (!zurueck.length) return;
    vor.push(px.slice());
    px = zurueck.pop();
    geaendert = true;
    entwurfMerken();
    zeichnen();
    knoepfe();
  }

  function wiederholen() {
    if (!vor.length) return;
    zurueck.push(px.slice());
    px = vor.pop();
    geaendert = true;
    entwurfMerken();
    zeichnen();
    knoepfe();
  }

  function knoepfe() {
    $('rueckgaengig').disabled = !zurueck.length;
    $('wiederholen').disabled = !vor.length;
  }

  function setzeWerkzeug(w) {
    werkzeug = w;
    for (const k of document.querySelectorAll('.werkzeug')) k.classList.toggle('aktiv', k.dataset.werkzeug === w);
  }

  function schalteSpiegeln() {
    spiegeln = !spiegeln;
    $('spiegeln').setAttribute('aria-pressed', String(spiegeln));
    zeichnen();
  }

  function schalteRaster() {
    raster = !raster;
    $('raster').setAttribute('aria-pressed', String(raster));
    zeichnen();
  }

  leinwand.addEventListener('pointerdown', (ev) => {
    if (!farben.size || ev.button > 0) return;
    const p = punktBei(ev);
    if (!p) return;
    ev.preventDefault();
    if (werkzeug === 'pipette') {
      waehlen(px[p[1] * N + p[0]]);
      return;
    }
    merken();
    if (werkzeug === 'fuellen') {
      fuellen(p[0], p[1], farbe);
      if (spiegeln) fuellen(N - 1 - p[0], p[1], farbe);
      fertig();
      return;
    }
    malt = true;
    letzter = p;
    leinwand.setPointerCapture(ev.pointerId);
    setzen(p[0], p[1]);
    zeichnen();
  });

  leinwand.addEventListener('pointermove', (ev) => {
    if (!malt) return;
    const p = punktBei(ev);
    if (!p) return;
    linie(letzter, p);
    letzter = p;
    zeichnen();
  });

  function strichEnde() {
    if (!malt) return;
    malt = false;
    letzter = null;
    fertig();
  }

  leinwand.addEventListener('pointerup', strichEnde);
  leinwand.addEventListener('pointercancel', strichEnde);
  leinwand.addEventListener('contextmenu', (ev) => ev.preventDefault());

  for (const k of document.querySelectorAll('.werkzeug')) {
    k.addEventListener('click', () => setzeWerkzeug(k.dataset.werkzeug));
  }
  $('rueckgaengig').addEventListener('click', rueckgaengig);
  $('wiederholen').addEventListener('click', wiederholen);
  $('spiegeln').addEventListener('click', schalteSpiegeln);
  $('raster').addEventListener('click', schalteRaster);
  $('leeren').addEventListener('click', () => {
    merken();
    px.fill(0);
    fertig();
  });

  document.addEventListener('keydown', (ev) => {
    const taste = ev.key.toLowerCase();
    if ((ev.ctrlKey || ev.metaKey) && taste === 's') {
      ev.preventDefault();
      if (code) speichern();
      return;
    }
    if (ev.target instanceof HTMLInputElement || !code) return;
    if ((ev.ctrlKey || ev.metaKey) && taste === 'z') {
      ev.preventDefault();
      if (ev.shiftKey) wiederholen();
      else rueckgaengig();
      return;
    }
    if ((ev.ctrlKey || ev.metaKey) && taste === 'y') {
      ev.preventDefault();
      wiederholen();
      return;
    }
    if (ev.ctrlKey || ev.metaKey || ev.altKey) return;
    const werkzeuge = { b: 'stift', f: 'fuellen', e: 'radierer', i: 'pipette' };
    if (werkzeuge[taste]) setzeWerkzeug(werkzeuge[taste]);
    else if (taste === 'm') schalteSpiegeln();
    else if (taste === 'g') schalteRaster();
  });

  // ---- Entwurf im Browser -------------------------------------------------------------------

  function entwurfSchluessel() {
    return 'pfotenhain.muster.entwurf.' + (musterId >= 0 ? musterId : 'neu');
  }

  function entwurfMerken() {
    try {
      localStorage.setItem(entwurfSchluessel(), JSON.stringify({ punkte: hex(px), name: $('name').value, zeit: Date.now() }));
    } catch (e) {
      // Kein Speicher im Browser: dann eben ohne Entwurf.
    }
  }

  function entwurfLesen() {
    try {
      const j = JSON.parse(localStorage.getItem(entwurfSchluessel()) || 'null');
      if (j && typeof j.punkte === 'string' && j.punkte.length === 2 * N * N && typeof j.zeit === 'number') return j;
    } catch (e) {
      return null;
    }
    return null;
  }

  function entwurfWeg(schluessel) {
    try {
      localStorage.removeItem(schluessel);
    } catch (e) {
      // egal
    }
  }

  $('entwurfladen').addEventListener('click', () => {
    const j = entwurfLesen();
    $('entwurf').hidden = true;
    if (!j) return;
    merken();
    px = ausHex(j.punkte);
    if (typeof j.name === 'string' && j.name) $('name').value = j.name.slice(0, 24);
    fertig();
    meldung(T('Der Entwurf ist geladen. Vergiss das Speichern nicht.', 'The draft is loaded. Don\'t forget to save.'), '');
  });

  $('name').addEventListener('input', () => {
    geaendert = true;
    entwurfMerken();
  });

  // ---- Speichern ----------------------------------------------------------------------------

  async function speichern() {
    const name = $('name').value.trim().replace(/\s+/g, ' ');
    if (!name) {
      meldung(T('Gib deinem Muster noch einen Namen.', 'Give your pattern a name first.'), 'fehler');
      $('name').focus();
      return;
    }
    if (!NAME.test(name)) {
      meldung(T('Im Namen gehen 1 bis 24 Zeichen: Buchstaben, Ziffern, Leerzeichen und . , ! ? \' & ( ) + : -',
        'A name has 1 to 24 characters: letters, digits, spaces and . , ! ? \' & ( ) + : -'), 'fehler');
      $('name').focus();
      return;
    }
    if (px.every((b) => b === 0)) {
      meldung(T('Die Leinwand ist noch leer.', 'The canvas is still empty.'), 'fehler');
      return;
    }
    const knopf = $('speichern');
    knopf.disabled = true;
    meldung(T('Speichere …', 'Saving …'), '');
    const alterSchluessel = entwurfSchluessel();
    try {
      const j = await api('speichern', { code: code, name: name, punkte: hex(px) });
      entwurfWeg(alterSchluessel);
      musterId = j.id;
      entwurfWeg(entwurfSchluessel());
      geaendert = false;
      $('entwurf').hidden = true;
      $('titel').textContent = T('Muster bearbeiten', 'Edit pattern');
      let text = j.neu
        ? T('„' + j.name + '“ ist gespeichert! Drucken kannst du es bei Sasha unter „Meine Muster“.',
          '“' + j.name + '” is saved! You can print it at Sasha\'s under “My patterns”.')
        : T('„' + j.name + '“ ist gespeichert. Gedruckte Karten zeigen jetzt diese Fassung.',
          '“' + j.name + '” is saved. Printed maps now show this version.');
      if (j.geteilt) text += T(' Im Musterbuch bleibt die geprüfte Fassung, bis du die neue bei Sasha teilst.',
        ' The pattern book keeps the reviewed version until you share the new one at Sasha\'s.');
      meldung(text, 'gut');
    } catch (e) {
      meldung(e.message, 'fehler');
    } finally {
      knopf.disabled = false;
    }
  }

  $('speichern').addEventListener('click', speichern);

  window.addEventListener('beforeunload', (ev) => {
    if (geaendert) {
      ev.preventDefault();
      ev.returnValue = '';
    }
  });

  // ---- Öffnen -------------------------------------------------------------------------------

  async function oeffnen(eingabe) {
    const c = normal(eingabe);
    codeFehler('');
    if (c.length < 6) {
      codeFehler(T('Der Code von Sasha hat sechs Zeichen.', 'Sasha\'s code has six characters.'));
      return;
    }
    try {
      const j = await api('oeffnen', { code: c });
      code = c;
      try {
        sessionStorage.setItem('pfotenhain.muster.code', c);
      } catch (e) {
        // egal
      }
      history.replaceState(null, '', location.pathname);
      farben = new Map(j.farben.map((f) => [f[0], f[1]]));
      musterId = j.id;
      px = ausHex(j.punkte);
      $('name').value = j.name || '';
      $('titel').textContent = j.id >= 0 ? T('Muster bearbeiten', 'Edit pattern') : T('Neues Muster', 'New pattern');
      $('fuer').textContent = T('Für ' + j.spieler + '. Der Code hält ' + j.minuten + ' Minuten nach dem letzten Speichern.',
        'For ' + j.spieler + '. The code lasts ' + j.minuten + ' minutes after the last save.');
      palette();
      waehlen(farben.has(29 * 4 + 2) ? 29 * 4 + 2 : farben.keys().next().value);
      zeichnen();
      knoepfe();
      $('anmelden').hidden = true;
      $('werkstatt').hidden = false;
      const e = entwurfLesen();
      if (e && e.punkte !== hex(px)) {
        $('entwurfzeit').textContent = new Date(e.zeit).toLocaleString(T('de-DE', 'en-US'), { dateStyle: 'medium', timeStyle: 'short' });
        $('entwurf').hidden = false;
      }
    } catch (e) {
      codeFehler(e.message);
      try {
        sessionStorage.removeItem('pfotenhain.muster.code');
      } catch (x) {
        // egal
      }
    }
  }

  $('codeform').addEventListener('submit', (ev) => {
    ev.preventDefault();
    oeffnen($('code').value);
  });

  let ausAdresse = '';
  try {
    ausAdresse = normal(decodeURIComponent(location.hash.slice(1)));
  } catch (e) {
    ausAdresse = '';
  }
  let gemerkt = '';
  try {
    gemerkt = sessionStorage.getItem('pfotenhain.muster.code') || '';
  } catch (e) {
    gemerkt = '';
  }
  const start = ausAdresse || gemerkt;
  if (start) {
    $('code').value = start;
    oeffnen(start);
  }
})();
