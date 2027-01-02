'use strict';
{
  const $ = id => document.getElementById(id);
  const toastEl = $('toast');
  let toastTimer;
  const toast = msg => {
    toastEl.textContent = msg;
    toastEl.classList.add('on');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.remove('on'), 2200);
  };

  /* ---- Bridge to the Bike Hub app ----
     The app hands this page a private MessagePort. Without it (a normal browser),
     the page still works: the stopwatch runs locally and tiles explain what they do. */
  let port = null;
  const send = msg => { if (port) port.postMessage(JSON.stringify(msg)); };
  window.addEventListener('message', e => {
    // The app posts with no source window. Never accept a port from the embedded video frame.
    if (e.source && e.source === $('frame').contentWindow) return;
    if (e.data !== 'bikehub:connect' || !e.ports || !e.ports[0]) return;
    port = e.ports[0];
    port.onmessage = ev => { try { receive(JSON.parse(ev.data)); } catch (_) {} };
    send({ type: 'hello' });
  });

  /* ---- Clock ---- */
  const tickClock = () => {
    const now = new Date();
    const parts = new Intl.DateTimeFormat([], { hour: 'numeric', minute: '2-digit' }).formatToParts(now);
    const half = parts.find(x => x.type === 'dayPeriod');
    const time = parts.filter(x => x !== half).map(x => x.value).join('').trim();
    document.querySelectorAll('[data-clock]').forEach(el => {
      el.textContent = time;
      if (!half) return;
      const small = document.createElement('small');
      small.textContent = half.value;
      el.append(small);
    });
    $('date').textContent = now.toLocaleDateString([], { weekday: 'long', month: 'long', day: 'numeric' });
  };

  /* ---- Stopwatch: owned by the app when connected, local otherwise ---- */
  let ride = { running: false, elapsed: 0, at: Date.now() };
  const LOCAL = 'bikehub-ride';
  try { const saved = JSON.parse(localStorage.getItem(LOCAL)); if (saved && typeof saved.elapsed === 'number') ride = saved; } catch (_) {}
  const elapsedNow = () => ride.elapsed + (ride.running ? Math.max(0, Date.now() - ride.at) : 0);
  const fmt = ms => {
    const s = Math.floor(Math.max(0, ms) / 1000), h = Math.floor(s / 3600), m = Math.floor(s / 60) % 60, sec = s % 60;
    const two = n => String(n).padStart(2, '0');
    return h > 0 ? `${h}:${two(m)}:${two(sec)}` : `${two(m)}:${two(sec)}`;
  };
  const drawRide = () => {
    const v = fmt(elapsedNow());
    document.querySelectorAll('[data-t]').forEach(el => { el.textContent = v; });
    document.querySelectorAll('[data-go]').forEach(el => {
      el.textContent = ride.running ? 'Pause' : 'Start';
      el.classList.toggle('running', ride.running);
    });
  };
  const saveLocal = () => { try { localStorage.setItem(LOCAL, JSON.stringify(ride)); } catch (_) {} };
  const toggleRide = () => {
    if (port) return send({ type: 'stopwatch', action: 'toggle' });
    ride = ride.running
      ? { running: false, elapsed: elapsedNow(), at: Date.now() }
      : { running: true, elapsed: ride.elapsed, at: Date.now() };
    saveLocal(); drawRide();
  };
  const resetRide = () => {
    if (port) return send({ type: 'stopwatch', action: 'reset' });
    ride = { running: false, elapsed: 0, at: Date.now() };
    saveLocal(); drawRide();
  };
  document.querySelectorAll('[data-go]').forEach(b => b.addEventListener('click', toggleRide));
  document.querySelectorAll('[data-reset]').forEach(b => b.addEventListener('click', resetRide));

  /* ---- Messages from the app ---- */
  let names = {};
  function receive(m) {
    if (m.type === 'stopwatch') {
      ride = { running: !!m.running, elapsed: Number(m.elapsedMs) || 0, at: Date.now() };
      drawRide();
    } else if (m.type === 'update') {
      const btn = $('update');
      btn.hidden = !m.version;
      if (m.version) btn.textContent = `Update ${m.version} ready`;
    } else if (m.type === 'openFailed') {
      toast(`${names[m.package] || 'That app'} isn't installed on this bike yet`);
    } else if (m.type === 'back') {
      closeViewer();
    }
  }
  $('update').addEventListener('click', () => send({ type: 'native', action: 'updates' }));

  /* ---- Video inside the page, under the ride bar ---- */
  const openViewer = url => {
    $('frame').src = url;
    $('viewer').hidden = false;
    $('home').hidden = true;
  };
  function closeViewer() {
    $('frame').src = 'about:blank';
    $('viewer').hidden = true;
    $('home').hidden = false;
  }
  $('close').addEventListener('click', closeViewer);

  /* ---- Tiles from tiles.json ---- */
  const COLOR = /^#[0-9a-fA-F]{6}$/;
  const PKG = /^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$/;
  const https = u => { try { return new URL(u).protocol === 'https:'; } catch (_) { return false; } };
  const valid = t => t && typeof t.name === 'string' && t.name.length > 0 && t.name.length <= 40 && (
    (t.kind === 'app' && PKG.test(t.package || '')) ||
    ((t.kind === 'web' || t.kind === 'embed') && https(t.url)) ||
    (t.kind === 'native' && ['apps', 'controls', 'settings', 'updates'].includes(t.action)) ||
    t.kind === 'reload');

  const activate = t => {
    if (t.kind === 'app') {
      if (port) send({ type: 'open', package: t.package });
      else toast(`On the bike, this opens the ${t.name} app`);
    } else if (t.kind === 'web') {
      if (port) send({ type: 'browse', url: t.url });
      else window.open(t.url, '_blank', 'noopener');
    } else if (t.kind === 'embed') {
      openViewer(t.url);
    } else if (t.kind === 'native') {
      if (port) send({ type: 'native', action: t.action });
      else toast(`${t.name} is only available on the bike`);
    } else if (t.kind === 'reload') {
      location.reload();
    }
  };

  const SVG = 'http://www.w3.org/2000/svg';
  const iconEl = t => {
    const art = (window.BIKE_ICONS || {})[t.name] || {};
    const box = document.createElement('span');
    box.className = 'icon';
    box.style.background = art.bg || (COLOR.test(t.color || '') ? t.color : '#727884');
    if (art.ink) box.style.color = art.ink;
    if (!art.fill && !art.line) {
      const text = document.createElement('span');
      text.textContent = art.text || t.name.slice(0, 1);
      text.style.fontSize = `calc(var(--i) * ${(art.size || 110) / 208})`;
      if (!art.bg) text.style.color = '#111820'; // tiles.json colors are light
      box.append(text);
      return box;
    }
    const svg = document.createElementNS(SVG, 'svg');
    svg.setAttribute('viewBox', '0 0 24 24');
    const path = (d, fill, stroke) => {
      if (!d) return;
      const el = document.createElementNS(SVG, 'path');
      el.setAttribute('d', d);
      el.setAttribute('fill', fill);
      if (stroke) {
        el.setAttribute('stroke', stroke);
        el.setAttribute('stroke-width', '2');
        el.setAttribute('stroke-linecap', 'round');
        el.setAttribute('stroke-linejoin', 'round');
      }
      svg.append(el);
    };
    path(art.fill, 'currentColor');
    path(art.fill2, '#fff');
    path(art.line, 'none', 'currentColor');
    box.append(svg);
    return box;
  };

  const tileEl = t => {
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'tile';
    const icon = iconEl(t);
    icon.setAttribute('aria-hidden', 'true');
    const name = document.createElement('span');
    name.className = 'name';
    name.textContent = t.name;
    b.append(icon, name);
    b.addEventListener('click', () => activate(t));
    return b;
  };

  const render = cfg => {
    const tiles = (cfg.tiles || []).filter(valid).slice(0, 8);
    const extras = (cfg.extras || []).filter(valid).slice(0, 4);
    names = {};
    tiles.forEach(t => { if (t.package) names[t.package] = t.name; });
    $('grid').textContent = '';
    $('grid').append(...tiles.map(tileEl));
    $('strip').textContent = '';
    $('strip').append(...extras.map(tileEl));
    $('grid').style.gridTemplateRows = `repeat(${Math.max(1, Math.ceil(tiles.length / 4))}, minmax(0, 1fr))`;
  };

  fetch('tiles.json', { cache: 'no-cache' })
    .then(r => { if (!r.ok) throw new Error(r.status); return r.json(); })
    .then(render)
    .catch(() => toast("Couldn't load tiles.json"));

  /* ---- Connection status ---- */
  const net = () => {
    const on = navigator.onLine;
    $('net').classList.toggle('off', !on);
    $('net').querySelector('span').textContent = on ? 'Connected' : 'Offline';
  };
  window.addEventListener('online', net);
  window.addEventListener('offline', net);

  tickClock(); drawRide(); net();
  setInterval(tickClock, 5000);
  setInterval(drawRide, 500);

  if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});
}
