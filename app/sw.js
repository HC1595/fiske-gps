// Fiskeappen: gjør appen installerbar og lar den starte uten nett i båten.
// Bare de offentlige filene caches her. Dataene ligger i Firestore sin egen offline-lagring.
const C = 'fiskeapp-v1';
const SDK = 'https://www.gstatic.com/firebasejs/10.14.1/';
const FILES = ['./', 'manifest.webmanifest', 'icon-192.png', 'icon-512.png', 'relieff.jpg', 'dybde.json',
  SDK + 'firebase-app-compat.js', SDK + 'firebase-auth-compat.js', SDK + 'firebase-firestore-compat.js'];
self.addEventListener('install', e => {
  e.waitUntil(caches.open(C).then(c => Promise.all(FILES.map(f => c.add(f).catch(() => {})))).then(() => self.skipWaiting()));
});
self.addEventListener('activate', e => {
  e.waitUntil(caches.keys().then(k => Promise.all(k.filter(x => x !== C).map(x => caches.delete(x)))).then(() => self.clients.claim()));
});
self.addEventListener('fetch', e => {
  const r = e.request;
  if (r.method !== 'GET') return;
  const u = new URL(r.url);
  const own = u.origin === location.origin && u.pathname.startsWith(new URL('./', location.href).pathname);
  const sdk = r.url.startsWith(SDK);
  if (!own && !sdk) return; // Firestore, innlogging og alt annet går rett på nett
  if (r.mode === 'navigate') {
    // Siden: hent ny versjon når det er nett, ellers den lagrede.
    e.respondWith(fetch(r).then(res => { const cp = res.clone(); caches.open(C).then(c => c.put('./', cp)); return res; })
      .catch(() => caches.match('./')));
    return;
  }
  e.respondWith(caches.match(r).then(hit => hit || fetch(r).then(res => {
    if (res.ok || res.type === 'opaque') { const cp = res.clone(); caches.open(C).then(c => c.put(r, cp)); }
    return res;
  })));
});
