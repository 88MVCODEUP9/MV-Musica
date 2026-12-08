const C='mvmusica-v2',A=['./','index.html','config.js','manifest.webmanifest','vendor/jsmediatags.min.js','icons/icon-192.png','icons/icon-512.png'].map(a=>new URL(a,self.location).href);
self.oninstall=e=>e.waitUntil(caches.open(C).then(c=>c.addAll(A)).then(()=>self.skipWaiting()));
self.onactivate=e=>e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x!=C).map(x=>caches.delete(x)))).then(()=>self.clients.claim()));
self.onfetch=e=>{const r=e.request;if(r.method!='GET'||!A.includes(r.url.split('?')[0]))return;
 e.respondWith(caches.open(C).then(async c=>{const m=await c.match(r,{ignoreSearch:true}),n=fetch(r).then(x=>{if(x.ok)c.put(r.url.split('?')[0],x.clone());return x}).catch(()=>m);return m||n}))};
