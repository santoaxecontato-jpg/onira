// Comando WhatsApp: the card with the answer ready to go. Invented customers. QA_PORT and QA_SHOTS are optional.
import { spawn, spawnSync } from 'node:child_process';
import { writeFileSync, mkdirSync, mkdtempSync, rmSync } from 'node:fs';
import { resolve } from 'node:path'; import { tmpdir } from 'node:os'; import { pathToFileURL } from 'node:url';
const wait=ms=>new Promise(r=>setTimeout(r,ms)),chrome=['google-chrome','chromium','chromium-browser'].find(c=>spawnSync('which',[c]).status===0),work=mkdtempSync(tmpdir()+'/fom-zap-'),port=+(process.env.QA_PORT||9263);
const proc=spawn(chrome,['--headless=new','--no-sandbox','--disable-dev-shm-usage','--use-angle=swiftshader','--enable-unsafe-swiftshader','--remote-debugging-port='+port,'--user-data-dir='+work+'/profile','about:blank'],{stdio:'ignore'});let code=0;
const shots=process.env.QA_SHOTS||'qa-results';mkdirSync(shots,{recursive:true});
try{
 let tab;for(let i=0;i<600&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
 const socket=new WebSocket(tab.webSocketDebuggerUrl);await new Promise((r,j)=>{socket.onopen=r;socket.onerror=j});let id=0;const pending=new Map(),errors=[];
 socket.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){const c=pending.get(m.id);pending.delete(m.id);m.error?c[1](Error(m.error.message)):c[0](m.result)}else if(m.method==='Runtime.exceptionThrown')errors.push(m.params.exceptionDetails.exception?.description)};
 const send=(method,params={})=>new Promise((r,j)=>{pending.set(++id,[r,j]);socket.send(JSON.stringify({id,method,params}))});
 const run=async x=>{const o=await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true});if(o.exceptionDetails)throw Error(o.exceptionDetails.exception?.description);return o.result.value};
 const ok=(c,m)=>{if(!c)throw Error('FAIL '+m);console.log('PASS',m)},until=async(x,m)=>{for(let i=0;i<100;i++){if(await run(x))return;await wait(100)}throw Error('FAIL '+m)};
 const shot=async n=>writeFileSync(shots+'/zap-'+n+'.png',Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'));
 await send('Runtime.enable');await send('Page.enable');await send('Emulation.setDeviceMetricsOverride',{width:1333,height:800,deviceScaleFactor:1,mobile:false});
 await send('Page.navigate',{url:pathToFileURL(resolve('app/src/main/assets/index.html')).href});await wait(700);await until("!!window.NXzap&&document.readyState==='complete'",'tela pronta');
 await run("(()=>{localStorage.setItem('nexus-wake','off');const ch=new MessageChannel();window.sent=[];window.native=(type,payload)=>ch.port1.postMessage(JSON.stringify({type,payload}));ch.port1.onmessage=e=>sent.push(JSON.parse(e.data));window.postMessage('NEXUS_CONNECT','*',[ch.port2])})()");await wait(400);
 const msg=o=>run('native("zap_resposta",'+JSON.stringify({id:'1',chat:'a',nome:'Ana',mensagem:'tem cupom?',resposta:'O cupom TESTE dá 10%.',fonte:'base da empresa',pergunta:'',...o})+')').then(()=>wait(250));
 const F="document.querySelector('.nx-float')",press=t=>run(`[...document.querySelectorAll('.nx-float button')].find(b=>b.textContent==='${t}').click()`),acts=()=>run("sent.filter(m=>m.action==='zap_acao')");
 await msg({});ok(await run(F+".textContent.includes('Resposta pronta: Ana')&&"+F+".textContent.includes('tem cupom?')&&"+F+".querySelector('textarea').value.includes('TESTE')"),'cartão com a mensagem e a resposta pronta');ok((await acts()).length===0,'nada sai sem o toque');await shot('pronta');
 ok(await run("[...document.querySelectorAll('.nx-float button')].every(b=>b.getBoundingClientRect().height>=44&&b.getBoundingClientRect().bottom<=innerHeight)"),'botões grandes e dentro da tela');
 await run(F+".querySelector('textarea').value='Mudei o texto'");await msg({});ok(await run(F+".querySelector('textarea').value==='Mudei o texto'"),'repetir o aviso não apaga o que foi digitado');
 await press('Enviar');await wait(600);{const a=await acts();ok(a.length===1&&a[0].op==='enviar'&&a[0].id==='1'&&a[0].texto==='Mudei o texto','Enviar manda o texto corrigido, uma vez')}
 await msg({id:'2',chat:'b',nome:'Caio',mensagem:'tem a azul?\nde 30 cm',resposta:'Oi! Vou confirmar.',pergunta:'É sobre a empresa e a base não tem essa informação. O que eu respondo?'});ok(await run(F+".textContent.includes('Me ajuda com Caio')&&"+F+".textContent.includes('O que eu respondo?')"),'pergunta ao dono');await shot('pergunta');
 await msg({id:'2',chat:'b',nome:'Caio',mensagem:'tem a azul?',resposta:'Temos sim.',fonte:'Claude, com a base da empresa'});ok(await run(F+".querySelector('textarea').value==='Temos sim.'"),'resposta melhor toma o lugar da pergunta');
 await msg({id:'3',chat:'b',nome:'Caio',mensagem:'e a verde?',resposta:'Vou ver.'});ok(await run("document.querySelectorAll('.nx-float').length===1&&"+F+".textContent.includes('e a verde?')"),'mensagem nova da mesma conversa troca o cartão');
 await run(F+".querySelector('textarea').value='  '");await press('Enviar');await wait(300);ok((await acts()).length===1&&await run("!!"+F),'resposta vazia não é enviada');
 // while the field still has the focus the card stays; it leaves once the person is out of it
 await run("native('zap_fora','b')");await wait(500);ok(await run("!!"+F),'não fecha com o campo em uso');await run("document.activeElement.blur()");await wait(1500);ok(await run("!"+F),'some quando a conversa foi respondida em outro lugar');
 await msg({id:'4',chat:'c',nome:'<img src=x onerror="window.pwned=1">',mensagem:'<script>window.pwned=1</script>',resposta:'ok'});ok(!(await run('window.pwned')),'texto de cliente nunca vira código');await press('Descartar');await wait(600);ok((await acts()).pop().op==='descartar'&&await run("!"+F),'descartar');
 ok(!(await run("JSON.stringify(Object.entries(localStorage))")).includes('tem cupom'),'mensagem do cliente não fica guardada');ok(!errors.length,'sem erro na página '+errors.join(' '));
}catch(e){console.error(e.message);code=1}finally{proc.kill();await wait(300);try{rmSync(work,{recursive:true,force:true})}catch{}process.exit(code)}
