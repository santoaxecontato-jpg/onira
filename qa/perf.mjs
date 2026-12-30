// Measures the home screen: node qa/perf.mjs <assets dir> [label]. Software GPU: compare runs with each other, not with the tablet.
import { spawn, spawnSync, execSync } from 'node:child_process';
import { mkdtempSync, rmSync, appendFileSync, writeFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { tmpdir } from 'node:os';
import { pathToFileURL } from 'node:url';
const dir=process.argv[2]||'app/src/main/assets',label=process.argv[3]||'run',query=process.argv[4]||'';
const wait=ms=>new Promise(r=>setTimeout(r,ms));
const chrome=['google-chrome','chromium','chromium-browser'].find(c=>spawnSync('which',[c]).status===0);
const profile=mkdtempSync(tmpdir()+'/nexus-perf-'),port=+(process.env.QA_PORT||9241);
const proc=spawn(chrome,['--headless=new','--no-sandbox','--disable-dev-shm-usage','--use-angle=swiftshader','--enable-unsafe-swiftshader','--remote-debugging-port='+port,'--user-data-dir='+profile,'about:blank'],{stdio:'ignore'});
const cpu=()=>{const hz=100;let t=0;for(const p of execSync(`pgrep -f ${profile}`).toString().trim().split('\n'))try{const s=execSync(`cat /proc/${p}/stat 2>/dev/null`).toString().split(') ')[1].split(' ');t+=(+s[11]+ +s[12])/hz}catch{}return t};
try{
 let tab;for(let i=0;i<600&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
 const ws=new WebSocket(tab.webSocketDebuggerUrl);await new Promise(r=>ws.onopen=r);
 let id=0,trace=[],done;const pend=new Map();
 ws.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){pend.get(m.id)(m.result);pend.delete(m.id)}else if(m.method==='Tracing.dataCollected')trace.push(...m.params.value);else if(m.method==='Tracing.tracingComplete')done()};
 const send=(method,params={})=>new Promise(r=>{pend.set(++id,r);ws.send(JSON.stringify({id,method,params}))});
 const run=async x=>(await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true})).result?.value;
 await send('Page.enable');await send('Runtime.enable');
 await send('Emulation.setDeviceMetricsOverride',{width:1333,height:800,deviceScaleFactor:1.5,mobile:false}); // TL10: 2000x1200
 await send('Page.addScriptToEvaluateOnNewDocument',{source:`(()=>{const R=requestAnimationFrame.bind(window);window.__p={js:0,frames:new Set(),gl:0,c2d:0,up:0};{const W=WebGLRenderingContext.prototype;for(const k of['texImage2D','bufferData','compileShader','generateMipmap']){const d=W[k];W[k]=function(...a){__p.up++;return d.apply(this,a)}}}
  window.requestAnimationFrame=f=>R(t=>{const a=performance.now();try{f(t)}finally{__p.js+=performance.now()-a;__p.frames.add(t)}});
  for(const P of [WebGLRenderingContext.prototype]){const d=P.drawArrays,e=P.drawElements;P.drawArrays=function(...a){__p.gl++;__p.lastGl=performance.now();return d.apply(this,a)};P.drawElements=function(...a){__p.gl++;return e.apply(this,a)}}
  for(const k of ['drawImage','fill','stroke','fillText']){const P=CanvasRenderingContext2D.prototype,d=P[k];P[k]=function(...a){__p.c2d++;return d.apply(this,a)}}
 })()`});
 const t0=Date.now();await send('Page.navigate',{url:pathToFileURL(resolve(dir,'index.html')).href+query});
 let ready=0;for(let i=0;i<300;i++){if(await run("document.querySelector('#planet')?.classList.contains('globe-ready')")){ready=Date.now()-t0;break}await wait(20)}
 await run("(()=>{const s=document.querySelector('#nxFx');if(s){s.value='high';s.dispatchEvent(new Event('change'))}})()");await wait(2500);
 const phase=async(name,ms,act)=>{
  trace=[];await run("__p.js=0;__p.gl=0;__p.c2d=0;__p.up=0;__p.frames=new Set();__p.ivs=[];__p.stop=0;(()=>{let l=0;const R=t=>{if(__p.stop)return;if(l)__p.ivs.push(t-l);l=t;requestAnimationFrame(R)};requestAnimationFrame(R)})()");
  await send('Tracing.start',{transferMode:'ReportEvents',categories:'devtools.timeline'});const c0=cpu(),a=Date.now();
  await act(ms);const el=(Date.now()-a)/1000,c1=cpu();await run('__p.stop=1');const fin=new Promise(r=>done=r);await send('Tracing.end');await fin;
  const sum=n=>trace.filter(e=>e.name===n&&e.ph==='X').reduce((s,e)=>s+(e.dur||0),0)/1000,cnt=n=>trace.filter(e=>e.name===n).length;
  const p=JSON.parse(await run("JSON.stringify({js:__p.js,f:__p.frames.size,gl:__p.gl,c2d:__p.c2d,up:__p.up,iv:__p.ivs})"));const iv=p.iv.sort((x,y)=>x-y);
  const heap=await run('performance.memory.usedJSHeapSize/1048576');
  return {fase:name,fps:+(p.f/el).toFixed(1),js_ms_quadro:+(p.js/p.f).toFixed(2),p95_intervalo_ms:+(iv[Math.floor(iv.length*.95)]||0).toFixed(1),desenhos2d_quadro:+(p.c2d/p.f).toFixed(0),desenhosGL_s:+(p.gl/el).toFixed(1),envios_GPU:p.up,pinturas_s:+(cnt('Paint')/el).toFixed(1),estilos_s:+(cnt('UpdateLayoutTree')/el).toFixed(1),pintura_estilo_ms_s:+((sum('Paint')+sum('UpdateLayoutTree')+sum('Layout')+sum('PrePaint')+sum('Layerize')+sum('Commit'))/el).toFixed(1),cpu_total_pct:+((c1-c0)/el*100).toFixed(0),heap_MB:+heap.toFixed(1)}};
 // the glass cards count too: six of them with pictures, as on the tablet
 await run("(()=>{if(!window.NXvitrine)return;const c=document.createElement('canvas');c.width=352;c.height=198;const g=c.getContext('2d');NXvitrine.take({channels:[{id:'a',name:'a'}],items:[0,1,2,3,4,5].map(i=>{g.fillStyle='hsl('+i*60+' 50% 40%)';g.fillRect(0,0,352,198);return{id:'p'+i,kind:i%2?'video':'news',title:'Cartão de medição número '+i,source:'Medição',text:'',url:'https://exemplo.com',at:0,tint:'120,140,180',image:c.toDataURL('image/jpeg')}})})})()");await wait(1200);
 const out=[];
 out.push(await phase('parado',5000,wait));
 out.push(await phase('girando',4000,async ms=>{const end=Date.now()+ms;let x=560;await send('Input.dispatchMouseEvent',{type:'mousePressed',x,y:300,button:'left',buttons:1,clickCount:1});let i=0;while(Date.now()<end){i++;x=666+Math.sin(i/14)*110;await send('Input.dispatchMouseEvent',{type:'mouseMoved',x,y:300,button:'left',buttons:1});await wait(12)}await send('Input.dispatchMouseEvent',{type:'mouseReleased',x,y:300,button:'left',buttons:0,clickCount:1})}));
 // flick, then inertia with no finger on the screen: how often the planet is really redrawn
 out.push(await phase('inercia',1200,async ms=>{let x=560;await send('Input.dispatchMouseEvent',{type:'mousePressed',x,y:300,button:'left',buttons:1,clickCount:1});for(let i=0;i<8;i++){x+=22;await send('Input.dispatchMouseEvent',{type:'mouseMoved',x,y:300,button:'left',buttons:1});await wait(10)}await send('Input.dispatchMouseEvent',{type:'mouseReleased',x,y:300,button:'left',buttons:0,clickCount:1});await run('__p.gl=0');await wait(ms)}));
 const shot=await send('Page.captureScreenshot',{format:'png'});writeFileSync(`/tmp/perf-${label}.png`,Buffer.from(shot.data,'base64'));
 console.log(label,'pronto em',ready,'ms');console.table(out);
 if(process.argv.includes('--limites')){ // the permanent graphics protocol: no new version may break these
  const bad=[];for(const o of out){if(o.js_ms_quadro>1.5)bad.push(o.fase+': '+o.js_ms_quadro+' ms de JavaScript por quadro (limite 1,5)');if(o.desenhos2d_quadro>2)bad.push(o.fase+': desenha '+o.desenhos2d_quadro+' vezes em 2D por quadro (limite 2)');if(o.pinturas_s>12)bad.push(o.fase+': '+o.pinturas_s+' repinturas por segundo (limite 12)');if(o.envios_GPU>40)bad.push(o.fase+': reenviou '+o.envios_GPU+' recursos à placa de vídeo (limite 40)');if(o.heap_MB>40)bad.push(o.fase+': '+o.heap_MB+' MB de memória da página (limite 40)')}
  if(ready>6000)bad.push('planeta demorou '+ready+' ms para aparecer (limite 6000)');
  if(bad.length){console.log('FAIL protocolo gráfico\n - '+bad.join('\n - '));proc.kill('SIGKILL');process.exit(1)}console.log('PASS protocolo gráfico')}
}finally{proc.kill('SIGKILL');await wait(300);try{rmSync(profile,{recursive:true,force:true})}catch{}}
process.exit(0);
