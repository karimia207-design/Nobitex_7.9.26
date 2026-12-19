import {readFileSync} from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';
const read=p=>readFileSync(new URL('../'+p,import.meta.url),'utf8');
const source=read('web/app.js');
const end=source.indexOf("if(document.readyState==='loading')");
assert.ok(end>0);
let now=1800000000000,gets=0,starts=0,update=0,late;
const events=new Map(),store=new Map(),timers=new Set();
const on=(key,fn)=>events.set(key,fn);
const document={hidden:true,addEventListener:on,getElementById:()=>({classList:{toggle(){}},setAttribute(){},addEventListener(){}})};
const bridge={isAndroid:true,getBackgroundMonitorStatus(){gets++;return new Promise(r=>late=r)},
  async startBackgroundMonitor(){starts++},async updateBackgroundMonitorStatus(){update++}};
const window={addEventListener:on,NobitexNativeBridge:bridge,Capacitor:{Plugins:{LocalNotifications:{checkPermissions:async()=>({display:'granted'})}}}};
const ctx=vm.createContext({window,document,URL,AbortController,console,navigator:{onLine:true},
  Date:class extends Date{static now(){return now}},localStorage:{getItem:k=>store.get(k)??null,setItem:(k,v)=>store.set(k,v)},
  // Deliberately never run browser timers. Only a pulse or resume can expire them.
  setTimeout:f=>{timers.add(f);return f},clearTimeout:f=>timers.delete(f),
  fetch:(_,opts)=>new Promise((_,reject)=>opts.signal.addEventListener('abort',()=>reject(opts.signal.reason)))});
vm.runInContext(source.slice(0,end)+`\nwindow.run=code=>eval(code);})();`,ctx);
const run=window.run,flush=()=>new Promise(r=>setImmediate(r));
run(`monitorInitialized=true; backgroundMonitorEnabled=true;window.scan=0;eventLog=()=>{};
  wsStop=wsConnect=refreshData=scheduleRender=()=>{};startAnalysis=()=>window.scan++;runOpportunityRefresh=async()=>{};
  installMonitorLifecycle()`);
const pulse=window.nobitexMonitorPulse;
const stalled=run('syncBackgroundMonitor()');
const fetchTimeout=assert.rejects(run("fetchJSON('/never',{},12000)"),e=>e.kind==='timeout'&&e.limitMs===12000);
assert.equal(pulse().running,true);assert.equal(gets,1);assert.ok(run('nativeSyncBusy'));
now+=11999;assert.ok(pulse().status);assert.equal(run('monitorWaits.size'),2);
now+=1;assert.ok(pulse().running);await Promise.all([stalled,fetchTimeout]);
assert.equal(run('nativeSyncBusy'),false);assert.equal(run('monitorHealth.bridgeTimeouts'),1);
assert.equal(timers.size,0);assert.equal(run('monitorWaits.size'),0);
bridge.getBackgroundMonitorStatus=async()=>{gets++;return {active:true}};
now+=4000;assert.ok(pulse().running);await flush();assert.equal(gets,2);assert.equal(run('monitorHealth.lastSyncAt'),now);
late({active:false,userStopped:true});await flush();assert.equal(run('backgroundMonitorEnabled'),true);
now+=16000;bridge.updateBackgroundMonitorStatus=()=>{update++;return new Promise(()=>{})};
const stuckUpdate=run('syncBackgroundMonitor()');await flush();assert.equal(update,1);
now+=12001;pulse();await stuckUpdate;assert.equal(run('nativeSyncBusy'),false);
run('analysisPaused=true');const scans=window.scan;assert.equal(pulse(),null);assert.equal(window.scan,scans);
run('analysisPaused=false');events.get('pagehide')();assert.equal(pulse(),null);assert.equal(window.scan,scans);
events.get('pageshow')({persisted:true});await flush();assert.ok(pulse().running);await flush();
bridge.getBackgroundMonitorStatus=()=>new Promise(r=>late=r);
now+=16000;const pending=run('syncBackgroundMonitor()');events.get('nobitex:monitorStopped')();
late({active:true});await pending;assert.equal(pulse(),null);assert.equal(run('nativeSyncBusy'),false);
document.hidden=false;events.get('visibilitychange')();await flush();assert.equal(starts,0);
assert.equal(run('LS(BACKGROUND_MONITOR_PREF)'),'0');
run("LS(BACKGROUND_MONITOR_PREF,'1')");const restore=run('restoreBackgroundMonitor()');
now+=12001;events.get('resume')();await restore;assert.equal(run('nativeSyncBusy'),false);
bridge.getBackgroundMonitorStatus=async()=>({active:false,userStopped:false});now+=31000;
events.get('resume')();await flush();assert.equal(starts,1);assert.ok(pulse().running);await flush();
late({active:false,userStopped:true});await flush();assert.equal(run('backgroundMonitorEnabled'),true);
assert.equal(timers.size,0);
const service=read('native/android/MarketMonitorService.java');
for(const token of ['window.nobitexMonitorPulse()', 'id != pulseId','engine.get() != view','now >= PULSE_TIMEOUT','age > STALE_AFTER','releaseWakeLock();','view.onResume();','START_NOT_STICKY'])assert.ok(service.includes(token),token);
assert.doesNotMatch(service,/\.reload\(|\.resumeTimers\(/);
console.log('Android monitor JS (simulated bridge/frozen timers) passed: hung read/update/restore, fetch abort, direct pulse, retry, late reply, manual stop, pause, page lifecycle. Java wiring checked statically only.');
