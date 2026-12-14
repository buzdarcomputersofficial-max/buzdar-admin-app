/* Buzdar Admin PWA service worker — cache-busted for professional navigation update */
const CACHE_NAME='buzdar-admin-pwa-v5-20261214-bottomnav';
const CORE=['/','/index.html','/manifest.webmanifest','/favicon.png','/icons/admin-icon-192.png','/icons/admin-icon-512.png'];
self.addEventListener('install',e=>e.waitUntil((async()=>{const c=await caches.open(CACHE_NAME);for(const p of CORE){try{await c.add(p)}catch(_){}}await self.skipWaiting()})()));
self.addEventListener('activate',e=>e.waitUntil((async()=>{const k=await caches.keys();await Promise.all(k.filter(x=>x.startsWith('buzdar-admin-')&&x!==CACHE_NAME).map(x=>caches.delete(x)));await self.clients.claim()})()));
self.addEventListener('fetch',e=>{const r=e.request;if(r.method!=='GET'||new URL(r.url).origin!==self.location.origin)return;if(r.mode==='navigate'){e.respondWith(fetch(r).catch(()=>caches.match('/index.html')));return;}e.respondWith(fetch(r).then(x=>{if(x.ok){const y=x.clone();caches.open(CACHE_NAME).then(c=>c.put(r,y));}return x;}).catch(()=>caches.match(r)));});
