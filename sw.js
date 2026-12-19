// Guarda la app y el detector de manos para que abra rápido y sin internet.
const APP='manos-app-v1',DETECTOR='manos-detector-1.5.0';
const ARCHIVOS=['./','manifest.json','icono-192.png','icono-512.png'];
self.addEventListener('install',e=>e.waitUntil(caches.open(APP).then(c=>c.addAll(ARCHIVOS)).then(()=>self.skipWaiting())));
self.addEventListener('activate',e=>e.waitUntil(caches.keys()
  .then(k=>Promise.all(k.filter(n=>n.startsWith('manos-')&&n!==APP&&n!==DETECTOR).map(n=>caches.delete(n))))
  .then(()=>self.clients.claim())));
const guardar=async(nombre,req,res)=>{if(res.ok||res.type==='opaque'){const c=await caches.open(nombre);await c.put(req,res.clone())}return res};
self.addEventListener('fetch',e=>{
  const r=e.request,u=new URL(r.url);if(r.method!=='GET')return;
  if(u.origin===location.origin)   // la app: primero internet, así se actualiza sola
    e.respondWith(fetch(r).then(x=>guardar(APP,r,x)).catch(()=>caches.match(r,{ignoreSearch:true})));
  else if(u.href.includes('@mediapipe/tasks-vision@')||u.href.includes('/mediapipe-models/')) // no cambian: primero lo guardado
    e.respondWith(caches.match(r).then(x=>x||fetch(r).then(y=>guardar(DETECTOR,r,y))));
});
