const CACHE='nobitex-v7926-shell-v1';
const SHELL=['./','./index.html','./mobile-index.html','./manifest.webmanifest','./icon.svg','./native-bridge.js','./nobitex-account.js','./vendor-lightweight-charts.js','./trading-session-core.js','./review.js','./pullback.js','./app.js','./pwa-register.js','./VERSION.txt'];
const assets=new Set(SHELL.map(path=>new URL(path,self.registration.scope).pathname));
self.addEventListener('install',event=>{
  event.waitUntil(caches.open(CACHE).then(cache=>cache.addAll(SHELL)).then(()=>self.skipWaiting()));
});
self.addEventListener('activate',event=>{
  event.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(k=>/^nobitex-v\d+-shell-v\d+$/.test(k)&&k!==CACHE).map(k=>caches.delete(k)))).then(()=>self.clients.claim()));
});
self.addEventListener('notificationclick',event=>{
  const data=event.notification.data||{};
  event.notification.close();
  event.waitUntil((async()=>{
    const symbol=typeof data.symbol==='string'&&/^[A-Z0-9]{1,24}USDT$/.test(data.symbol)?data.symbol:'';
    const scope=self.registration.scope;
    const target=new URL(data.mobile?'./mobile-index.html':'./index.html',scope);
    const pages=['./','./index.html','./mobile-index.html','./desktop-index.html'].map(name=>new URL(name,scope).pathname);
    const windows=(await self.clients.matchAll({type:'window'})).filter(w=>{
      const u=new URL(w.url);return u.origin===target.origin&&pages.includes(u.pathname);
    });
    const page=windows.find(w=>new URL(w.url).pathname===target.pathname)||windows[0];
    if(page){
      try{
        await page.focus();
        if(symbol)page.postMessage({type:'nobitex:entry',symbol});
        return;
      }catch{/* The chosen window may have been closed. */}
    }
    if(symbol)target.searchParams.set('entrySymbol',symbol);
    await self.clients.openWindow(target.href);
  })());
});
self.addEventListener('fetch',event=>{
  const req=event.request,url=new URL(req.url);
  // Only the named UI assets may be served offline. Never answer API requests with HTML.
  if(req.method!=='GET'||url.origin!==location.origin||!assets.has(url.pathname))return;
  event.respondWith((async()=>{
    const cache=await caches.open(CACHE);
    try{
      const response=await fetch(req);
      if(response.ok&&!url.search)await cache.put(req,response.clone()).catch(()=>{});
      return response;
    }catch(error){
      const stored=await cache.match(req,{ignoreSearch:true});
      if(stored)return stored;
      throw error;
    }
  })());
});
