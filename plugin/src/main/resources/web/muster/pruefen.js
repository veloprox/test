// Prüfliste fürs Musterbuch: wartende Muster freigeben oder ablehnen, Muster entfernen.
'use strict';

(function () {
  const N = 32;
  const $ = (id) => document.getElementById(id);

  let code = '';
  let farben = new Map();

  function normal(c) {
    return String(c || '').toUpperCase().replace(/[\s-]/g, '');
  }

  function meldung(text, art) {
    const s = $('status');
    s.textContent = text || '';
    s.className = 'meldung' + (art ? ' ' + art : '');
    s.hidden = !text;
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
      throw new Error('Pfotenhain ist gerade nicht erreichbar.');
    }
    let j = null;
    try {
      j = await r.json();
    } catch (e) {
      j = null;
    }
    if (!r.ok || !j || j.ok !== true) {
      throw new Error(j && typeof j.fehler === 'string' ? j.fehler : 'Da ist etwas schiefgegangen (' + r.status + ').');
    }
    return j;
  }

  function bild(punkte) {
    const c = document.createElement('canvas');
    c.width = N;
    c.height = N;
    c.className = 'vorschau';
    const g = c.getContext('2d');
    const img = g.createImageData(N, N);
    for (let i = 0; i < N * N; i++) {
      const b = parseInt(punkte.substr(2 * i, 2), 16);
      const f = farben.get(b);
      if (!f) continue;
      const n = parseInt(f.slice(1), 16);
      img.data[4 * i] = n >> 16;
      img.data[4 * i + 1] = (n >> 8) & 255;
      img.data[4 * i + 2] = n & 255;
      img.data[4 * i + 3] = 255;
    }
    g.putImageData(img, 0, 0);
    return c;
  }

  function knopf(text, art, wenn) {
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'knopf' + (art ? ' ' + art : '');
    b.textContent = text;
    b.addEventListener('click', wenn);
    return b;
  }

  function eintrag(e, wartet) {
    const li = document.createElement('li');
    li.className = 'eintrag';
    const text = document.createElement('div');
    const h = document.createElement('h3');
    h.textContent = e.name;
    const p = document.createElement('p');
    p.className = 'klein';
    const teile = ['#' + e.id, 'von ' + e.von, e.zeit];
    if (wartet && e.imBuch) teile.push('ersetzt eine ältere Fassung im Buch');
    if (!wartet) teile.push(e.drucke + '× gedruckt');
    if (!wartet && e.sichtbar === false) teile.push('nicht mehr geteilt');
    p.textContent = teile.join(' · ');
    text.append(h, p);
    const k = document.createElement('div');
    k.className = 'knoepfe';
    if (wartet) {
      k.append(knopf('Freigeben', 'gut', () => entscheiden(e, 'frei')));
      k.append(knopf('Ablehnen', '', () => entscheiden(e, 'ab')));
    }
    k.append(knopf('Entfernen', 'gefahr', () => {
      if (window.confirm('„' + e.name + '“ ganz entfernen? Alle gedruckten Karten davon werden leer.')) entscheiden(e, 'weg');
    }));
    li.append(bild(e.punkte), text, k);
    return li;
  }

  async function laden() {
    const j = await api('pruefliste', { code: code });
    farben = new Map(j.farben.map((f) => [f[0], f[1]]));
    $('fuer').textContent = 'Angemeldet als ' + j.admin + '.';
    $('anzahlWartet').textContent = String(j.wartet.length);
    $('anzahlBuch').textContent = String(j.buch.length);
    $('wartet').replaceChildren(...j.wartet.map((e) => eintrag(e, true)));
    $('buch').replaceChildren(...j.buch.map((e) => eintrag(e, false)));
    $('keine').hidden = j.wartet.length > 0;
  }

  async function entscheiden(e, was) {
    try {
      await api('entscheiden', { code: code, id: String(e.id), was: was });
      const text = { frei: 'freigegeben', ab: 'abgelehnt', weg: 'entfernt' }[was];
      meldung('„' + e.name + '“ ist ' + text + '. Sasha schreibt der Person.', 'gut');
    } catch (x) {
      meldung(x.message, 'fehler');
    }
    try {
      await laden();
    } catch (x) {
      meldung(x.message, 'fehler');
    }
  }

  async function oeffnen(eingabe) {
    const c = normal(eingabe);
    const f = $('codefehler');
    f.hidden = true;
    try {
      code = c;
      await laden();
      try {
        sessionStorage.setItem('pfotenhain.muster.pruefcode', c);
      } catch (e) {
        // egal
      }
      history.replaceState(null, '', location.pathname);
      $('anmelden').hidden = true;
      $('liste').hidden = false;
    } catch (e) {
      code = '';
      f.textContent = e.message;
      f.hidden = false;
      try {
        sessionStorage.removeItem('pfotenhain.muster.pruefcode');
      } catch (x) {
        // egal
      }
    }
  }

  $('codeform').addEventListener('submit', (ev) => {
    ev.preventDefault();
    oeffnen($('code').value);
  });

  $('neuladen').addEventListener('click', async () => {
    meldung('', '');
    try {
      await laden();
    } catch (e) {
      meldung(e.message, 'fehler');
    }
  });

  let start = '';
  try {
    start = normal(decodeURIComponent(location.hash.slice(1)));
  } catch (e) {
    start = '';
  }
  if (!start) {
    try {
      start = sessionStorage.getItem('pfotenhain.muster.pruefcode') || '';
    } catch (e) {
      start = '';
    }
  }
  if (start) {
    $('code').value = start;
    oeffnen(start);
  }
})();
