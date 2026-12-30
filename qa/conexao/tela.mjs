// The link card on Chromium: every state, its words, its buttons, the search, no script while still.
import { spawn, spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync, readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { resolve } from 'node:path';import { tmpdir } from 'node:os';import { pathToFileURL } from 'node:url';
const wait=ms=>new Promise(r=>setTimeout(r,ms)),chrome=['google-chrome','chromium','chromium-browser'].find(c=>spawnSync('which',[c]).status===0),profile=mkdtempSync(tmpdir()+'/conexao-'),port=+(process.env.QA_PORT||9267);
const proc=spawn(chrome,['--headless=new','--no-sandbox','--disable-dev-shm-usage','--use-angle=swiftshader','--enable-unsafe-swiftshader','--remote-debugging-port='+port,'--user-data-dir='+profile,'about:blank'],{stdio:'ignore'});let code=0;
try{
 let tab;for(let i=0;i<600&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
 const socket=new WebSocket(tab.webSocketDebuggerUrl);await new Promise((r,j)=>{socket.onopen=r;socket.onerror=j});let id=0;const pending=new Map(),errors=[];
 socket.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){const c=pending.get(m.id);pending.delete(m.id);m.error?c[1](Error(m.error.message)):c[0](m.result)}else if(m.method==='Runtime.exceptionThrown')errors.push(m.params.exceptionDetails.exception?.description)};
 const send=(method,params={})=>new Promise((r,j)=>{pending.set(++id,[r,j]);socket.send(JSON.stringify({id,method,params}))});
 const run=async x=>{const o=await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true});if(o.exceptionDetails)throw Error(o.exceptionDetails.exception?.description);return o.result.value};
 const ok=(c,m)=>{if(!c)throw Error('FAIL '+m);console.log('PASS',m)};
 mkdirSync('qa-results',{recursive:true});await send('Runtime.enable');await send('Page.enable');await send('Emulation.setDeviceMetricsOverride',{width:1280,height:800,deviceScaleFactor:1,mobile:false});
 await send('Page.navigate',{url:pathToFileURL(resolve('app/src/main/assets/index.html')).href});for(let i=0;i<100&&!await run("!!window.NXui&&document.readyState==='complete'").catch(()=>0);i++)await wait(100);await wait(500);
 if(!await run('!!window.NXconexao'))await run(readFileSync('app/src/main/assets/onira-conexao.js','utf8')+';1'); // until index.html includes it
 await run("(()=>{const ch=new MessageChannel();window.sent=[];window.native=(type,payload)=>ch.port1.postMessage(JSON.stringify({type,payload}));ch.port1.onmessage=e=>sent.push(JSON.parse(e.data));window.postMessage('NEXUS_CONNECT','*',[ch.port2])})()");await wait(500);
 ok(await run("(document.querySelector('#oniraConexaoCard')?.hidden??true)"),'sem notícia do aplicativo, nada aparece');
 await run("NXajustes.go('dispositivos')");await wait(900);
 const src=readFileSync('app/src/main/java/com/aiuniverse/nexus/core/Enlace.java','utf8'),E=[...src.matchAll(/^ {8}([A-Z_]+)\("([^"]*)", "([^"]*)", "([^"]*)"\)[,;]/gm)].map(m=>({estado:m[1].toLowerCase(),titulo:m[2],explica:m[3],fazer:m[4]}));ok(E.length===7,'os sete estados vêm do Java');
 const box="document.querySelector('#oniraConexaoCard')",txt=()=>run(box+'.innerText'),bt=()=>run(`[...${box}.querySelectorAll('.cx-botoes .btn')].map(b=>b.textContent).join('|')`),tons=new Set();
 const B={sem_par:'Importar pareamento',conectado:'',reconectando:'Procurar o PC agora',indisponivel:'Procurar o PC agora',interrompido:'Procurar o PC agora',autenticacao:'Importar pareamento|Procurar o PC agora',sem_rede:''};
 for(const e of E){await run(`native('bridge_link',${JSON.stringify({...e,visto:Date.now()-180000})})`);await wait(120);const t=await txt();ok(t.includes(e.titulo)&&t.includes(e.explica)&&(!e.fazer||t.includes(e.fazer))&&await bt()===B[e.estado],e.estado+': explica, diz o que fazer e oferece só o que ajuda');tons.add(await run(box+'.dataset.tom'));if(['conectado','indisponivel','autenticacao'].includes(e.estado))writeFileSync('qa-results/conexao-'+e.estado+'.png',Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'))}
 ok(tons.size===5,'a luz distingue os casos');ok(!(await run(`(()=>{const c=${box}.getBoundingClientRect();return c.width<300||c.right>innerWidth||${box}.scrollWidth>${box}.clientWidth+1})()`)),'cabe na tela');
 await run(`native('bridge_link',${JSON.stringify({...E.find(e=>e.estado==='indisponivel'),visto:0})})`);await wait(100);await run(`${box}.querySelector('.cx-botoes .btn').click()`);await wait(100);const s=await run("sent.at(-1)");ok(s.action==='bridge_status'&&s.procurar===true,'Procurar pede ao tablet');
 await run("window.b0=1;native('bridge_link',{estado:'indisponivel',procurando:true})");await wait(100);ok((await txt()).includes('Procurando o computador')&&await bt()==='','procurando: diz que está e não deixa pedir duas vezes');
 await run(`native('bridge_link',${JSON.stringify(E.find(e=>e.estado==='autenticacao'))})`);await wait(100);await run(`${box}.querySelector('.btn.primary').click()`);await wait(100);ok((await run("sent.at(-1).action"))==='bridge_pair_file','Importar abre a escolha do arquivo');
 await run(`native('bridge_link',{estado:'conectado',titulo:'<img src=x onerror=window.mal=1>',explica:'<b>x</b>',fazer:''})`);await wait(150);ok(await run("!window.mal&&!document.querySelector('#oniraConexaoCard img')"),'texto é texto, nunca código');
 await run(`window.__m=0;new MutationObserver(l=>__m+=l.length).observe(${box},{subtree:true,attributes:true,childList:true,characterData:true})`);await wait(2500);ok(await run('__m')===0,'parado, não mexe em nada');
 ok(!errors.length,'sem erros na página '+errors.join());
}catch(e){console.error(e.message);code=1}finally{proc.kill();await wait(300);rmSync(profile,{recursive:true,force:true})}process.exit(code);
