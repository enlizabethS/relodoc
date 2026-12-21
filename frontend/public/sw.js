const CACHE="relodoc-public-v1";
const PUBLIC=["/offline.html","/icons/icon-192.png","/icons/icon-512.png","/icons/maskable-512.png"];
self.addEventListener("install",event=>{event.waitUntil(caches.open(CACHE).then(cache=>cache.addAll(PUBLIC)).then(()=>self.skipWaiting()));});
self.addEventListener("activate",event=>{event.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(key=>key.startsWith("relodoc-public-")&&key!==CACHE).map(key=>caches.delete(key)))).then(()=>self.clients.claim()));});
self.addEventListener("fetch",event=>{const url=new URL(event.request.url);if(url.origin!==self.location.origin||event.request.method!=="GET")return;if(event.request.mode==="navigate"){event.respondWith(fetch(event.request).catch(()=>caches.match("/offline.html")));}else if(PUBLIC.includes(url.pathname)&&!url.search){event.respondWith(caches.match(event.request).then(cached=>cached||fetch(event.request)));}});
