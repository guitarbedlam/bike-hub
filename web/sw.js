// Network first, so changes pushed to the site reach the bike on the next load.
// The cached copy is only used when the bike is offline.
const CACHE = 'bike-hub-v2';
const SHELL = ['./', 'index.html', 'style.css', 'icons.js', 'app.js', 'tiles.json',
  'art/inter.woff2', 'art/background.jpg'];

self.addEventListener('install', e => {
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(SHELL)).then(() => self.skipWaiting()));
});

self.addEventListener('activate', e => {
  e.waitUntil(
    caches.keys()
      .then(keys => Promise.all(keys.filter(k => k !== CACHE).map(k => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', e => {
  const url = new URL(e.request.url);
  if (e.request.method !== 'GET' || url.origin !== self.location.origin) return;
  if (url.pathname.endsWith('/version.txt')) return; // Only meaningful live, never from cache.
  e.respondWith(
    fetch(e.request, { cache: 'no-cache' }) // Revalidate, or GitHub's 10-minute cache hides a deploy.
      .then(res => {
        if (res.ok) {
          const copy = res.clone();
          caches.open(CACHE).then(c => c.put(e.request, copy));
        }
        return res;
      })
      .catch(() => caches.match(e.request).then(r => r || caches.match('index.html')))
  );
});
