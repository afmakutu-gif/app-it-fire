/* APP IT FIRE service worker: works offline, updates itself.
   The build id below is replaced on every deploy, so a new deploy means a new worker. */
const V='aif-__BUILD__';
const SHELL=['./','index.html','manifest.webmanifest','icons/icon-192.png','icons/icon-512.png'];
self.addEventListener('install',e=>{e.waitUntil(caches.open(V).then(c=>c.addAll(SHELL)).then(()=>self.skipWaiting()))});
self.addEventListener('activate',e=>{e.waitUntil(caches.keys().then(ks=>Promise.all(ks.filter(k=>k!==V).map(k=>caches.delete(k)))).then(()=>self.clients.claim()))});
self.addEventListener('fetch',e=>{
  const r=e.request;if(r.method!=='GET')return;
  const u=new URL(r.url);if(u.origin!==location.origin)return; /* weather and other sites go straight to the network */
  e.respondWith((async()=>{
    const c=await caches.open(V);
    try{
      const res=await Promise.race([fetch(r),new Promise((_,j)=>setTimeout(()=>j(new Error('slow')),4000))]);
      if(res&&res.ok)c.put(r,res.clone());
      return res;
    }catch(_){
      const m=await c.match(r,{ignoreSearch:true})||(r.mode==='navigate'?(await c.match('index.html')||await c.match('./')):null);
      return m||Response.error();
    }
  })());
});
