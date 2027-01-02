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

  /* ---- Background photo and glass ----
     setBackground(url) is all it takes to change the photo. It blurs a small copy once, and
     alignGlass() lines each pane up with the photo behind it. A photo from another site has
     to allow cross-origin use; otherwise the panes fall back to a plain tint. */
  let photo = null;
  const alignGlass = () => {
    if (!photo) return;
    const scale = Math.max(innerWidth / photo.width, innerHeight / photo.height);
    const w = photo.width * scale, h = photo.height * scale;
    document.querySelectorAll('.glass').forEach(el => {
      const at = el.getBoundingClientRect();
      if (!at.width) return;
      el.style.setProperty('--bw', `${w}px`);
      el.style.setProperty('--bh', `${h}px`);
      el.style.setProperty('--x', `${(innerWidth - w) / 2 - at.left}px`);
      el.style.setProperty('--y', `${(innerHeight - h) / 2 - at.top}px`);
    });
  };
  const blurred = img => {
    const c = document.createElement('canvas'), g = c.getContext('2d');
    c.width = 320; c.height = 180;
    g.filter = 'blur(7px) saturate(1.25)';
    g.drawImage(img, -16, -9, 352, 198); // Overdrawn, so the edges don't fade out.
    return c.toDataURL('image/jpeg', 0.9);
  };
  const setBackground = async url => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.src = url;
    try { await img.decode(); } catch (_) { return; } // Keep the current one.
    photo = { width: img.naturalWidth, height: img.naturalHeight };
    document.body.style.backgroundImage = `url("${url}")`;
    document.documentElement.style.setProperty('--blur', `url("${blurred(img)}")`);
    alignGlass();
  };
  window.addEventListener('resize', alignGlass);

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
    document.querySelectorAll('[data-t]').forEach(el => {
      el.textContent = v;
      el.classList.toggle('long', v.length > 5);
    });
    document.querySelectorAll('[data-go]').forEach(el => {
      el.textContent = ride.running ? 'Pause' : 'Start';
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

  /* ---- Power meter: only the app can read it, so nothing shows until the app reports one ---- */
  const drawMeter = m => {
    const all = (name, fn) => document.querySelectorAll(`[data-${name}]`).forEach(fn);
    const text = (name, v) => all(name, el => { if (el.textContent !== v) el.textContent = v; });
    const hide = (name, v) => all(name, el => { if (el.hidden !== v) el.hidden = v; });
    const paired = m.state === 'connected' || m.state === 'searching';
    const number = v => (typeof v === 'number' ? String(v) : '--');
    text('watts', number(m.watts));
    text('cadence', number(m.cadence));
    text('meter-status', m.state === 'connected' ? 'Connected' : m.problem || 'Pedal to connect');
    hide('meter-stats', !paired);
    hide('meter-connect', paired);
  };
  document.querySelectorAll('[data-meter-connect]').forEach(b =>
    b.addEventListener('click', () => send({ type: 'native', action: 'meter' })));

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
      alignGlass();
    } else if (m.type === 'meter') {
      drawMeter(m);
    } else if (m.type === 'openFailed') {
      toast(`${names[m.package] || 'That app'} isn't installed on this bike yet`);
      forget(names[m.package]);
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
    drawCards();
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

  /* ---- Recently opened services, kept on this tablet only ---- */
  const RECENT = 'bikehub-recent';
  let recent = {};
  try { recent = JSON.parse(localStorage.getItem(RECENT)) || {}; } catch (_) {}
  const saveRecent = () => { try { localStorage.setItem(RECENT, JSON.stringify(recent)); } catch (_) {} };
  const openedText = at => {
    if (!at) return 'Tap to open';
    const then = new Date(at), midnight = new Date();
    midnight.setHours(0, 0, 0, 0);
    if (then >= midnight) return `Opened today, ${then.toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' })}`;
    midnight.setDate(midnight.getDate() - 1);
    if (then >= midnight) return 'Opened yesterday';
    return `Opened ${then.toLocaleDateString([], { month: 'short', day: 'numeric' })}`;
  };
  function forget(name) {
    delete recent[name];
    saveRecent();
    drawCards();
  }

  const activate = t => {
    if (t.kind === 'app' || t.kind === 'web' || t.kind === 'embed') {
      recent[t.name] = Date.now();
      saveRecent();
      setTimeout(drawCards, 1000); // Once the service covers the page, not under the finger.
    }
    if (t.kind === 'app') {
      if (port) send({ type: 'open', package: t.package });
      else toast(`On the bike, this opens the ${t.name} app`);
    } else if (t.kind === 'web') {
      if (port) send({ type: 'browse', url: t.url, tabs: t.tabs === true });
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
    box.style.background = art.bg || (art.line && 'rgba(255,255,255,.22)') || (COLOR.test(t.color || '') ? t.color : '#727884');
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

  /* Four cards: the fixed ones in index.html, then the services opened last. Another fixed
     card, such as live ride stats, takes the place of one service. */
  let tiles = [];
  function drawCards() {
    document.querySelectorAll('#cards .open').forEach(el => el.remove());
    const room = Math.max(0, 4 - document.querySelectorAll('#cards > :not([hidden])').length);
    const at = t => Number(recent[t.name]) || 0;
    const top = tiles.map((t, i) => ({ t, i })).sort((a, b) => at(b.t) - at(a.t) || a.i - b.i).slice(0, room);
    $('cards').append(...top.map(({ t }) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'card glass open';
      const head = document.createElement('div'), title = document.createElement('div'), sub = document.createElement('div');
      title.className = 'title';
      title.textContent = t.name;
      sub.className = 'sub';
      sub.textContent = openedText(at(t));
      head.append(title, sub);
      const icon = iconEl(t);
      icon.setAttribute('aria-hidden', 'true');
      b.append(head, icon);
      b.addEventListener('click', () => activate(t));
      return b;
    }));
    alignGlass();
  }

  // Showing or hiding a card or pill moves the others.
  const moved = new MutationObserver(drawCards);
  document.querySelectorAll('#cards, .status').forEach(el =>
    moved.observe(el, { subtree: true, attributes: true, attributeFilter: ['hidden'] }));

  const render = cfg => {
    tiles = (cfg.tiles || []).filter(valid).slice(0, 8);
    const extras = (cfg.extras || []).filter(valid).slice(0, 4);
    names = {};
    tiles.forEach(t => { if (t.package) names[t.package] = t.name; });
    const split = document.createElement('span');
    split.className = 'split';
    $('dock').textContent = '';
    $('dock').append(...tiles.map(tileEl), ...(extras.length ? [split] : []), ...extras.map(tileEl));
    drawCards();
  };

  fetch('tiles.json', { cache: 'no-cache' })
    .then(r => { if (!r.ok) throw new Error(r.status); return r.json(); })
    .then(render)
    .catch(() => toast("Couldn't load tiles.json"));

  /* ---- Pick up new deployments without a reboot ----
     The deploy stamps this page and version.txt with the same commit. If they differ when
     the rider comes back to the start page, a newer page is live. Never interrupts a video. */
  const build = document.querySelector('meta[name="build"]').content;
  const checkBuild = async () => {
    if (build === 'dev' || document.hidden || !$('viewer').hidden) return;
    try {
      const r = await fetch('version.txt', { cache: 'no-store' });
      const live = r.ok ? (await r.text()).trim() : '';
      if (/^[0-9a-f]{40}$/.test(live) && live !== build && !document.hidden && $('viewer').hidden) location.reload();
    } catch (_) {}
  };
  document.addEventListener('visibilitychange', checkBuild);
  setInterval(checkBuild, 10 * 60 * 1000);

  /* ---- Connection status ---- */
  const net = () => {
    const on = navigator.onLine;
    $('net').classList.toggle('off', !on);
    $('net').querySelector('span').textContent = on ? 'Connected' : 'Offline';
    alignGlass();
  };
  window.addEventListener('online', net);
  window.addEventListener('offline', net);

  setBackground('art/background.jpg');
  tickClock(); drawRide(); net();
  setInterval(tickClock, 5000);
  setInterval(drawRide, 500);

  if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});
}
