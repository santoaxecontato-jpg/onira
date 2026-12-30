// The home symbol on the tablet: moves by the clock, builds nothing per frame, closes for the voice and fits every screen.
// Contract of the scene (NXScene._lab): dock 0 closed..1 loose · halvesNow -> two {p:[x,y,z]} in units of the symbol · cost() -> {baked,uploads,draws}.
// QA_PORT=9422 node qa/onira/fluidez.mjs        PARTES=movimento,custo,voz,tela,quadros picks parts · ASSETS=<dir> · BASE=<git ref>
import { spawn, spawnSync, execFileSync } from 'node:child_process';
import { writeFileSync, mkdirSync, mkdtempSync, rmSync } from 'node:fs';
import { resolve, join } from 'node:path';import { tmpdir } from 'node:os';import { pathToFileURL } from 'node:url';
const wait=ms=>new Promise(r=>setTimeout(r,ms)),chrome=['google-chrome','chromium','chromium-browser'].find(c=>spawnSync('which',[c]).status===0),profile=mkdtempSync(tmpdir()+'/fluidez-'),port=+(process.env.QA_PORT||9422);
const parts=(process.env.PARTES||'movimento,custo,voz,tela,quadros').split(','),assets=resolve(process.env.ASSETS||'app/src/main/assets'),temp=[profile];
const proc=spawn(chrome,['--headless=new','--no-sandbox','--disable-dev-shm-usage','--use-angle=swiftshader','--enable-unsafe-swiftshader','--remote-debugging-port='+port,'--user-data-dir='+profile,'about:blank'],{stdio:'ignore'});
let fails=0;const ok=(c,m)=>{console.log(c?'PASS':'FAIL',m);if(!c)fails++;return c},n1=x=>Number(x).toFixed(1),n0=x=>Math.round(x);
// counts what reaches the graphics card without trusting the scene; __only leaves just the big meshes (the symbol) on screen
const HOOKS=`(()=>{const q=window.__q={up:0,draw:0,only:false};const P=WebGLRenderingContext.prototype;
let tex=null;{const b=P.bindTexture,f=P.framebufferTexture2D;P.bindTexture=function(t,x){tex=x;return b.call(this,t,x)};P.framebufferTexture2D=function(...a){if(a[3])a[3].__fbo=1;return f.apply(this,a)}}
for(const k of['texImage2D','texSubImage2D','bufferData','bufferSubData']){const d=P[k];P[k]=function(...a){q.up++;return d.apply(this,a)}}
for(const k of['drawArrays','drawElements']){const d=P[k];P[k]=function(...a){q.draw++;const n=k==='drawArrays'?a[2]:a[1];if(q.only&&!(a[0]===4&&n>=300)&&!(n===4&&tex&&tex.__fbo))return;return d.apply(this,a)}}
const G=P.getExtension;P.getExtension=function(n){const e=G.call(this,n);if(e&&e.drawArraysInstancedANGLE&&!e.__q){e.__q=1;for(const k of['drawArraysInstancedANGLE','drawElementsInstancedANGLE']){const d=e[k].bind(e);e[k]=(...a)=>{q.draw++;if(!q.only)d(...a)}}}return e}})()`;
try{
 let tab;for(let i=0;i<600&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
 const socket=new WebSocket(tab.webSocketDebuggerUrl);await new Promise((r,j)=>{socket.onopen=r;socket.onerror=j});let id=0;const pending=new Map(),errors=[];
 socket.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){const c=pending.get(m.id);pending.delete(m.id);m.error?c[1](Error(m.error.message)):c[0](m.result)}else if(m.method==='Runtime.exceptionThrown')errors.push(m.params.exceptionDetails.exception?.description)};
 const send=(method,params={})=>new Promise((r,j)=>{pending.set(++id,[r,j]);socket.send(JSON.stringify({id,method,params}))});
 const run=async x=>{const o=await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true});if(o.exceptionDetails)throw Error(o.exceptionDetails.exception?.description);return o.result.value};
 const until=async(x,ms)=>{const end=Date.now()+ms;do{if(await run(x))return true;await wait(100)}while(Date.now()<end);return false};
 const screen=async(w,h)=>{await send('Emulation.setDeviceMetricsOverride',{width:w,height:h,deviceScaleFactor:1,mobile:false});await wait(900)};
 const cpu=rate=>send('Emulation.setCPUThrottlingRate',{rate});
 await send('Runtime.enable');await send('Page.enable');await send('Page.addScriptToEvaluateOnNewDocument',{source:HOOKS});await send('Emulation.setTouchEmulationEnabled',{enabled:true,maxTouchPoints:5});
 const boot=async dir=>{await send('Page.navigate',{url:pathToFileURL(join(dir,'index.html')).href});await wait(600);
  if(!await until("!!window.NXScene&&NXScene.active&&document.querySelector('#planet').classList.contains('globe-ready')&&document.readyState==='complete'",30000))throw Error('FAIL a cena não ficou pronta em 30 s ('+dir+') '+errors.join('|'));
  await run("(()=>{localStorage.setItem('nexus-wake','off');const ch=new MessageChannel();window.sent=[];window.native=(type,payload)=>ch.port1.postMessage(JSON.stringify({type,payload}));ch.port1.onmessage=e=>sent.push(JSON.parse(e.data));window.postMessage('NEXUS_CONNECT','*',[ch.port2]);NX.showView('universe')})()");await wait(300)};
 const rest=ms=>until("NXScene._lab.dock>=.99",ms||20000);
 // one sample per screen frame: time, the two halves, how loose, and the running counts
 const record=()=>run("(()=>{window.__s=[];const mine=window.__run=(window.__run||0)+1;const f=t=>{if(mine!==__run)return;const L=NXScene._lab;__s.push({t,h:L.halvesNow.map(x=>x.p.slice()),l:L.dock,d:__q.draw,u:__q.up,w:performance.now()});requestAnimationFrame(f)};requestAnimationFrame(f)})()");
 const stop=()=>run("(()=>{__run++;return __s})()");
 const cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2],len=a=>Math.hypot(...a),dist=(a,b)=>Math.hypot(a[0]-b[0],a[1]-b[1],a[2]-b[2]);
 // net turn of half k around the centre of the symbol, in degrees per second of real time
 const speed=(S,k)=>{const n=[0,0,0];for(let i=1;i<S.length;i++)cross(S[i-1].h[k],S[i].h[k]).forEach((v,j)=>n[j]+=v);const l=len(n)||1,u=n.map(v=>v/l);let a=0;for(let i=1;i<S.length;i++){const p=S[i-1].h[k],q=S[i].h[k];a+=Math.atan2(dot(cross(p,q),u),dot(p,q))}return Math.abs(a)*180/Math.PI/((S.at(-1).t-S[0].t)/1000)};
 const fps=S=>{let n=0;for(let i=1;i<S.length;i++)if(S[i].d>S[i-1].d)n++;return n/((S.at(-1).t-S[0].t)/1000)};
 const perFrame=S=>Math.max(...S.slice(1).map((s,i)=>s.d-S[i].d));
 mkdirSync('qa-results',{recursive:true});
 await screen(1280,800);await boot(assets);
 const has=await run("(()=>{const L=NXScene._lab;return{halvesNow:Array.isArray(L.halvesNow)&&Array.isArray(L.halvesNow[0]?.p),dock:typeof L.dock==='number',cost:typeof L.cost==='function'}})()");
 ok(has.halvesNow&&has.dock&&has.cost,'a cena expõe halvesNow, dock e cost() '+JSON.stringify(has));
 const moves=has.halvesNow&&has.dock;
 if(parts.includes('movimento')&&moves){
  if(ok(await rest(),'em repouso o símbolo se solta em até 20 s')){
   const runs=[];
   for(const[name,rate,busy]of[['processador normal',1,0],['processador 6x mais lento',6,0],['quadro travado em 120 ms',1,120]]){
    await cpu(rate);if(busy)await run(`(()=>{window.__busy=1;const f=()=>{if(!__busy)return;const e=performance.now()+${busy};while(performance.now()<e);requestAnimationFrame(f)};requestAnimationFrame(f)})()`);
    await wait(1500);await record();await wait(15000);const S=await stop();await cpu(1);await run('window.__busy=0');
    const v=[speed(S,0),speed(S,1)],loose=S.filter(s=>s.l>=.99).length/S.length;runs.push({name,v,S});
    ok(loose>.98,name+': continuou solto ('+n0(loose*100)+'% das amostras)');
    for(const k of[0,1])ok(v[k]>=25&&360/v[k]>=7&&360/v[k]<=14,name+': metade '+(k+1)+' anda '+n1(v[k])+' graus/s, volta em '+n1(360/v[k])+' s (pede 25 graus/s ou mais, volta de 7 a 14 s, alvo 10) com '+n1(fps(S))+' quadros/s');
   }
   const base=runs[0];
   for(const k of[0,1])for(const r of runs.slice(1)){const d=Math.abs(r.v[k]-base.v[k])/(base.v[k]||1);ok(base.v[k]>1&&d<.2,'metade '+(k+1)+', '+r.name+': velocidade muda '+n0(d*100)+'% ('+n1(base.v[k])+' -> '+n1(r.v[k])+' graus/s; limite 20%)')}
   // no jump at rest: every step is what the mean speed allows for the time it took
   let worst=0,at='';const S=base.S;for(let i=1;i<S.length;i++)for(const k of[0,1]){const a=S[i-1].h[k],b=S[i].h[k],dt=Math.max(1/60,(S[i].t-S[i-1].t)/1000),v=Math.max(base.v[k],25),ang=Math.acos(Math.max(-1,Math.min(1,dot(a,b)/(len(a)*len(b)||1))))*180/Math.PI,x=Math.max(ang/(v*dt*2.5+3),dist(a,b)/(len(a)*v*Math.PI/180*dt*2.5+4));if(x>worst){worst=x;at=n1(ang)+' graus e '+n1(dist(a,b))+' unidades em '+n0(dt*1000)+' ms'}}
   ok(worst<=1,'sem salto em repouso (maior passo: '+at+', '+n1(worst)+'x o permitido)');
  }
 }
 if(parts.includes('custo')&&has.cost){
  await rest();await wait(1500);const a=await run('NXScene._lab.cost()');await record();const seen=[];for(let i=0;i<10;i++){await wait(500);seen.push((await run('NXScene._lab.cost()')).draws)}const S=await stop(),b=await run('NXScene._lab.cost()');
  ok(b.baked===true,'cost().baked é true (veio '+b.baked+')');
  ok(b.uploads-a.uploads<=2,'em 5 s de repouso cost().uploads cresce '+(b.uploads-a.uploads)+' (limite 2)');
  ok(S.at(-1).u-S[0].u<=2,'contado por fora: '+(S.at(-1).u-S[0].u)+' envios de textura ou malha à placa em 5 s (limite 2)');
  ok(Math.max(...seen)<=14,'cost().draws por quadro: '+Math.max(...seen)+' (limite 14)');ok(perFrame(S)>0&&perFrame(S)<=14,'contado por fora: até '+perFrame(S)+' chamadas de desenho por quadro (limite 14)');
 }
 if(parts.includes('voz')&&moves){
  ok(await rest(),'solto antes de tocar no microfone');
  const p=await run("(()=>{const r=document.querySelector('#cmdMic').getBoundingClientRect();return{x:r.x+r.width/2,y:r.y+r.height/2}})()");
  const tap=async()=>{await send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[{...p,id:1}]});await wait(30);await send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]})};
  await record();await wait(500);await run("window.__mic=1e12;addEventListener('pointerup',()=>{window.__mic=performance.now()},{once:true,capture:true})");
  await tap();await run("native('voice_start',{mode:'cmd'})");
  await wait(3000);const mic=await run('__mic'),C=await run('__s.slice()'),end=C.at(-1);
  const closed=C.find((s,i)=>s.w>=mic&&C.slice(i).every(x=>x.l<=.01&&x.h.every((h,k)=>dist(h,end.h[k])<1.5)));
  ok(end.l<=.01,'com o microfone ouvindo o logo fecha (dock '+end.l.toFixed(3)+')');
  ok(closed&&closed.w-mic<1100,'fecha em '+(closed?n0(closed.w-mic)+' ms':'mais de 3 s')+' depois do toque (limite 1100 ms)');
  await run("native('voice_stop','')");await wait(300);if(await run('!!NX.talk')){await tap();await run("native('voice_stop','')")} // the mic starts a conversation: a second touch, out of listening, ends it
  ok(await rest(12000),'ao acalmar volta a soltar em até 12 s');await wait(1500);
  const S=await stop();let worst=0,at='';for(let i=1;i<S.length;i++)for(const k of[0,1]){const dt=Math.max(1/30,(S[i].t-S[i-1].t)/1000),d=dist(S[i-1].h[k],S[i].h[k]),x=d/(260*dt+2);if(x>worst){worst=x;at=n1(d)+' unidades em '+n0(dt*1000)+' ms'}}
  ok(worst<=1,'fechar e soltar sem pulo (maior passo: '+at+', limite 260 unidades/s)');
 }
 if(parts.includes('tela')&&moves){
  // only the meshes of the symbol are left on screen; the box of the lit pixels is its real size
  const box=async()=>{await run("(()=>{__q.only=true;const s=document.createElement('style');s.id='__only';s.textContent='body *{visibility:hidden!important;transition:none!important}#nxScene{visibility:visible!important}';document.head.append(s)})()");await wait(350);
   const im=(await send('Page.captureScreenshot',{format:'png'})).data;
   const b=await run(`(async()=>{const i=new Image();i.src='data:image/png;base64,${im}';await i.decode();const c=document.createElement('canvas');c.width=i.width;c.height=i.height;const g=c.getContext('2d');g.drawImage(i,0,0);const d=g.getImageData(0,0,c.width,c.height).data;let l=1e9,t=1e9,r=-1,b=-1;for(let y=0;y<c.height;y++)for(let x=0;x<c.width;x++){const k=(y*c.width+x)*4;if(Math.max(Math.abs(d[k]-d[0]),Math.abs(d[k+1]-d[1]),Math.abs(d[k+2]-d[2]))>18){if(x<l)l=x;if(x>r)r=x;if(y<t)t=y;if(y>b)b=y}}return r<0?null:{l,t,r,b}})()`);
   await run("(()=>{__q.only=false;document.getElementById('__only')?.remove()})()");return b};
  const around=()=>run("(()=>{const r=q=>{const e=document.querySelector(q);if(!e||getComputedStyle(e).display==='none')return null;const b=e.getBoundingClientRect();return b.width&&b.height?{l:b.left,t:b.top,r:b.right,b:b.bottom}:null};const c=NXScene.core();return{W:innerWidth,H:innerHeight,cx:c.x,cy:c.y,r:c.r,el:[['a barra de comando',r('.cmd-row')],['a legenda',r('#caption')],['o nome da ONI',r('#oniState')],['o topo',r('.topbar .brand')],['os botões da rede',r('#oniTools')]]}})()");
  const union=(a,b)=>!a?b:!b?a:{l:Math.min(a.l,b.l),t:Math.min(a.t,b.t),r:Math.max(a.r,b.r),b:Math.max(a.b,b.b)};
  const check=async(label,state,b)=>{const m=await around();writeFileSync('qa-results/fluidez-'+label.replace(/\W+/g,'-')+'-'+state+'.png',Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'));
   if(!ok(!!b,label+' '+state+': achei a malha do símbolo na tela'+(b?'':' (nenhum desenho de triângulos com 300 vértices ou mais apareceu)')))return;
   const where='ocupa x '+b.l+' a '+b.r+', y '+b.t+' a '+b.b;
   ok(b.l>1&&b.t>1&&b.r<m.W-2&&b.b<m.H-2,label+' '+state+': cabe inteiro na tela de '+m.W+'x'+m.H+' ('+where+')');
   const hit=m.el.filter(([,e])=>e&&b.l<e.r&&b.r>e.l&&b.t<e.b&&b.b>e.t).map(([n,e])=>n+' (x '+n0(e.l)+' a '+n0(e.r)+', y '+n0(e.t)+' a '+n0(e.b)+')');ok(!hit.length,label+' '+state+': não cobre nada ('+where+')'+(hit.length?'; cobre '+hit.join(', '):''));
   const off=state==='fechado'?(b.l+b.r)/2-m.W/2:m.cx-m.W/2;ok(Math.abs(off)<=Math.max(6,m.W*.015),label+' '+state+': centralizado (desvio de '+n0(off)+' px)');};
  const measure=async label=>{
   ok(await rest(),label+': solto');let all=null;for(let i=0;i<12;i++){all=union(all,await box());await wait(650)}await check(label,'solto',all);
   await run("native('voice_start',{mode:'cmd'})");await until('NXScene._lab.dock<=.01',6000);await wait(900);await check(label,'fechado',await box());await run("native('voice_stop','')")};
  const fresh={};for(const[w,h]of[[800,1280],[600,960]]){await screen(w,h);await boot(assets);fresh[w+'x'+h]=await run('NXScene.core()')}
  await screen(1280,800);await boot(assets);
  for(const[w,h]of[[1280,800],[1920,1200],[1024,600],[800,1280],[600,960]]){await screen(w,h);const label=w+'x'+h;await measure(label);const f=fresh[label];
   if(f){const c=await run('NXScene.core()');ok(Math.hypot(c.x-f.x,c.y-f.y)<=4&&Math.abs(c.r-f.r)<=3,label+' girada com a página aberta: centro '+n0(c.x)+','+n0(c.y)+' raio '+n0(c.r)+'; aberta já assim: '+n0(f.x)+','+n0(f.y)+' raio '+n0(f.r))}}
  await screen(1280,800);await measure('1280x800 de volta');
 }
 if(parts.includes('quadros')){
  const ref=[process.env.BASE,'nexus-22','origin/nexus-22','base-308'].find(r=>r&&spawnSync('git',['rev-parse','--verify','-q',r+'^{commit}']).status===0);
  if(!ref)console.log('AVISO sem a nexus-22 neste clone: comparação de quadros não feita');
  else{const old=mkdtempSync(tmpdir()+'/base-');temp.push(old);execFileSync('tar',['-x','-C',old],{input:execFileSync('git',['archive',ref,'app/src/main/assets'],{maxBuffer:1<<28})});
   await screen(1280,800);const rows=[];
   for(let round=1;round<=2;round++)for(const[name,dir]of[[ref,join(old,'app/src/main/assets')],['atual',assets]]){await boot(dir);await rest();await wait(2000);
    for(const rate of[1,6]){await cpu(rate);await wait(1000);await record();await wait(5000);const S=await stop();await cpu(1);
     rows.push({rodada:round,versao:name,processador:rate===1?'normal':'6x mais lento','quadros/s':+n1(fps(S)),'graus/s':+n1((speed(S,0)+speed(S,1))/2),'desenhos/quadro':perFrame(S),'envios em 5 s':S.at(-1).u-S[0].u})}}
   console.log('Em repouso, placa simulada por software (vale para comparar; não é o número do tablet):');console.table(rows)}
 }
 ok(errors.length===0,'sem erros de JavaScript '+errors.join('|'));
}catch(e){console.log(String(e&&e.message||e));fails++}finally{proc.kill('SIGKILL');await wait(300);for(const d of temp)try{rmSync(d,{recursive:true,force:true})}catch{}}
console.log(fails?'FALHOU: '+fails+' verificação(ões)':'TUDO PASSOU');process.exit(fails?1:0);
