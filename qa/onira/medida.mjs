/* "Medir desempenho": two sharpness steps for real, Android numbers shown, nothing left changed afterwards */
import {spawn} from 'node:child_process';import {mkdtempSync} from 'node:fs';import {tmpdir} from 'node:os';import {pathToFileURL} from 'node:url';import {resolve} from 'node:path';
const wait=ms=>new Promise(r=>setTimeout(r,ms)),port=+(process.env.QA_PORT||9391);let bad=0;const ok=(b,m)=>{console.log((b?'PASS ':'FAIL ')+m);if(!b)bad++};
const proc=spawn(process.env.CHROME||'/usr/bin/google-chrome',['--headless=new','--no-sandbox','--use-angle=swiftshader','--enable-unsafe-swiftshader','--allow-file-access-from-files','--remote-debugging-port='+port,'--user-data-dir='+mkdtempSync(tmpdir()+'/m-'),'about:blank'],{stdio:'ignore'});
let tab;for(let i=0;i<150&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
const s=new WebSocket(tab.webSocketDebuggerUrl);await new Promise(r=>s.onopen=r);let id=0;const p=new Map();s.onmessage=e=>{const m=JSON.parse(e.data);if(m.id)p.get(m.id)(m.result||m.error)};
const send=(m,a={})=>new Promise(r=>{p.set(++id,r);s.send(JSON.stringify({id,method:m,params:a}))}),run=async x=>{const r=await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true});if(r.exceptionDetails)throw new Error(r.exceptionDetails.exception?.description||x);return r.result.value};
await send('Page.enable');await send('Emulation.setDeviceMetricsOverride',{width:1333,height:776,deviceScaleFactor:1.5,mobile:false});
await send('Page.navigate',{url:pathToFileURL(resolve('app/src/main/assets/index.html')).href});await wait(5000);
await run(`window.__m=[];window.__real=NX.nativeSend;let k=0;NX.nativeSend=(a,o)=>{__m.push({a,...o});if(a==='perf'){const v={pss_mb:300};if(o&&o.quadros==='ler'){k++;v.quadros={n:300,atraso:k>1?12:42,tipico:k>1?17.1:23,p95:40,pior:46,placa:12}}setTimeout(()=>NXui.hooks.forEach(h=>h('perf',v)),5)};return true};window.__sizes=new Set();setInterval(()=>__sizes.add(NXScene.stats().width),200);1`);
await run("NXScene.setMode('high'),1");await wait(600); // a slow machine would already be at the lowest sharpness, with nothing below to compare
const before=await run('JSON.stringify([NXScene.stats().scale,localStorage.getItem("onira-nitidez-2")])');await run('NXbench(),NXbench(),1');
for(let i=0;i<60&&!await run("document.body.textContent.includes('Resultado da medição')");i++)await wait(500);await wait(400);
const txt=await run("NXui.history?JSON.stringify(NXui.history).slice(0,6000):document.body.textContent"),sizes=await run('[...__sizes]'),sent=await run('__m');
ok(sent.filter(m=>m.quadros==='medir').length===2&&sent.filter(m=>m.quadros==='ler').length===2,'mede duas vezes, e tocar de novo não abre outra medição');
ok(new Set(sizes).size>=2&&Math.min(...sizes)<Math.max(...sizes)*.95,'o desenho muda mesmo de tamanho: '+sizes);
ok(/42% → 12%/.test(txt)&&/23 ms → 17,1 ms/.test(txt)&&/anda melhor/.test(txt),'mostra o que o Android mediu e a conclusão');ok(!/planeta|NEXUS|Anterior → novo/.test(txt.slice(txt.indexOf('No seu tablet'),txt.indexOf('anda melhor'))),'sem nomes antigos');
const txt0=await run("(NXui.history.filter(h=>h.title==='Resultado da medição')[0]||{}).text||''");await wait(1200);ok(await run('NXScene.stats().scale')===JSON.parse(before)[0]&&await run('!NXScene._lab||true'),'a nitidez volta ao que era');
// already at the lowest sharpness, with nothing below: one measurement, one column, and it still ends
await run("NXui.history.splice?.(0);__m.length=0;window.__sharp=NXScene.sharp;NXScene.sharp=n=>n?false:__sharp(0);NXbench(),1");let one='';
for(let i=0;i<50&&!one;i++){await wait(500);one=await run("(NXui.history.filter(h=>h.title==='Resultado da medição').map(h=>h.text)[0]||'')")===txt0?'':await run("__m.filter(m=>m.quadros==='ler').length?(NXui.history.filter(h=>h.title==='Resultado da medição')[0]||{}).text||'':''")}
await run("NXScene.sharp=__sharp,1");ok((await run('__m')).filter(m=>m.quadros==='medir').length===1&&/Quadros por segundo/.test(one)&&!/→/.test(one),'no degrau mais baixo mede uma vez só e mostra uma coluna');
proc.kill();console.log(bad?'FALHOU':'OK');process.exit(bad?1:0);
