// The keyboard over a window with a field: the height shrinks, news arrives, and what is being written stays. Invented data. QA_PORT, QA_SHOTS and QA_ASSETS are optional.
import { spawn, spawnSync } from 'node:child_process';
import { writeFileSync, mkdirSync, mkdtempSync, rmSync } from 'node:fs';
import { resolve } from 'node:path'; import { tmpdir } from 'node:os'; import { pathToFileURL } from 'node:url';
const wait=ms=>new Promise(r=>setTimeout(r,ms)),chrome=['google-chrome','chromium','chromium-browser'].find(c=>spawnSync('which',[c]).status===0),work=mkdtempSync(tmpdir()+'/fom-tec-'),port=+(process.env.QA_PORT||9271);
const proc=spawn(chrome,['--headless=new','--no-sandbox','--disable-dev-shm-usage','--use-angle=swiftshader','--enable-unsafe-swiftshader','--remote-debugging-port='+port,'--user-data-dir='+work+'/profile','about:blank'],{stdio:'ignore'});let code=0,fails=0;
const shots=process.env.QA_SHOTS||'qa-results';mkdirSync(shots,{recursive:true});
try{
 let tab;for(let i=0;i<600&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
 const socket=new WebSocket(tab.webSocketDebuggerUrl);await new Promise((r,j)=>{socket.onopen=r;socket.onerror=j});let id=0;const pending=new Map(),errors=[];
 socket.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){const c=pending.get(m.id);pending.delete(m.id);m.error?c[1](Error(m.error.message)):c[0](m.result)}else if(m.method==='Runtime.exceptionThrown')errors.push(m.params.exceptionDetails.exception?.description)};
 const send=(method,params={})=>new Promise((r,j)=>{pending.set(++id,[r,j]);socket.send(JSON.stringify({id,method,params}))});
 const run=async x=>{const o=await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true});if(o.exceptionDetails)throw Error(o.exceptionDetails.exception?.description);return o.result.value};
 const ok=(c,m)=>{if(c)console.log('PASS',m);else{fails++;console.log('FAIL',m)}},until=async(x,m)=>{for(let i=0;i<100;i++){if(await run(x))return;await wait(100)}throw Error('FAIL '+m)};
 const shot=async n=>writeFileSync(shots+'/teclado-'+n+'.png',Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'));
 const size=async(h)=>{await send('Emulation.setDeviceMetricsOverride',{width:1333,height:h,deviceScaleFactor:1,mobile:false});await wait(700)};
 // a real finger: focus, blur and click happen in the order the tablet does them
 const tap=async sel=>{const r=await run(`(()=>{const e=${sel};e.scrollIntoView({block:'nearest'});const r=e.getBoundingClientRect();return{x:r.left+r.width/2,y:r.top+r.height/2}})()`);await send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[r]});await wait(60);await send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]});await wait(250)};
 await send('Runtime.enable');await send('Page.enable');await size(800);await send('Emulation.setTouchEmulationEnabled',{enabled:true,maxTouchPoints:5});
 const index=resolve(process.env.QA_ASSETS||'app/src/main/assets','index.html');
 await send('Page.navigate',{url:pathToFileURL(index).href});await wait(900);await until("!!window.NXzap&&document.readyState==='complete'",'tela pronta');
 await run("(()=>{localStorage.setItem('nexus-wake','off');const ch=new MessageChannel();window.sent=[];window.native=(type,payload)=>ch.port1.postMessage(JSON.stringify({type,payload}));ch.port1.onmessage=e=>sent.push(JSON.parse(e.data));window.postMessage('NEXUS_CONNECT','*',[ch.port2])})()");await wait(600);await run("NXcards.clear()");
 const native=async(t,v)=>{await run('native('+JSON.stringify(t)+','+JSON.stringify(v)+')');await wait(350)};
 const zap=o=>native('zap_resposta',{id:'1',chat:'a',nome:'Ana',mensagem:'Oi, tem cupom para a semana que vem?',resposta:'O cupom TESTE dá 10%.',fonte:'base da empresa',pergunta:'',...o});
 const F="document.querySelector('.nx-float')",T="document.querySelector('.nx-float textarea')",acts=()=>run("sent.filter(m=>m.action==='zap_acao')");
 const alive=()=>run(`(()=>{const t=${T};if(!t||document.activeElement!==t||t!==window.kept)return false;const r=t.getBoundingClientRect();return r.height>30&&r.top>=0&&r.bottom<=innerHeight&&document.elementFromPoint(r.left+r.width/2,r.top+r.height/2)===t&&document.elementFromPoint(r.left+r.width/2,r.bottom-6)===t})()`);
 for(const h of [400,300,230]){
  await zap({});await tap(T);await run(`window.kept=${T};kept.value='Texto que estou escrevendo'`);ok(await run("document.activeElement===kept"),h+': o toque entra no campo');
  await size(h);ok(await alive(),h+': teclado aberto, campo na tela e com o foco');ok(await run("!!kept.offsetParent||kept.getClientRects().length>0"),h+': janela não some');
  await shot('aberto-'+h);
  await native('tablet_note',{key:'n'+h,app:'Agenda',package:'p.a',title:'Aviso novo '+h,text:'reunião'});
  ok(await alive(),h+': aviso novo não tira o foco nem troca a janela');
  await run("NXcards.answer('pergunta','resposta longa da assistente para aparecer como cartão novo','FOM',true)");await wait(300);ok(await alive(),h+': resposta da assistente espera a vez');
  await zap({resposta:'Resposta melhor que chegou depois.'});ok(await alive()&&await run("kept.value==='Texto que estou escrevendo'"),h+': resposta melhor não apaga o digitado');
  await zap({id:'2',mensagem:'e tem frete?',resposta:'Vou ver.'});ok(await alive()&&await run("kept.value==='Texto que estou escrevendo'"),h+': mensagem nova espera');
  await native('zap_fora','a');await wait(500);ok(await alive(),h+': conversa respondida fora não fecha no meio da digitação');
  await zap({id:'2',mensagem:'e tem frete?',resposta:'Vou ver.'});
  await run("kept.blur()");await size(800);await wait(700);
  ok(await run(`!!${F}&&${F}.textContent.includes('e tem frete?')&&${T}.value==='Texto que estou escrevendo'`),h+': depois de sair do campo a atualização entra e o texto fica');
  await run("NXcards.clear()");await run("native('zap_fora','a')");await wait(300);await run("NXcards.clear()");
 }
 // Enviar with the keyboard open: one tap sends what is on screen, and what was waiting does not bring the card back
 await zap({id:'5'});await tap(T);await run(`window.kept=${T};kept.value='Pode vir sim'`);await size(400);await zap({id:'5',resposta:'Outra sugestão.'});
 const n=(await acts()).length;await tap(`[...document.querySelectorAll('.nx-float button')].find(b=>b.textContent==='Enviar')`);await wait(900);
 {const a=await acts();ok(a.length===n+1&&a.at(-1).op==='enviar'&&a.at(-1).texto==='Pode vir sim','Enviar com o teclado aberto manda o que está escrito, uma vez')}
 ok(await run("!document.querySelector('.nx-float textarea')"),'enviado não volta com a sugestão que esperava');await size(800);
 // Ações recomendadas: "Responder" on the Painel
 await run("NXcards.clear();NX.showView('dashboard')");await wait(900);
 const item={id:'x1',origem:'agente',remetente:'Agente teste',assunto:'Pedido de teste',tipos:['RESPONDER'],categoria:'ATENDIMENTO',estado:'PENDENTE',prioridade:50,botoes:{responder:true},revisao:'1'};
 await native('acoes',{itens:[item]});await until("!!document.querySelector('#nxAcoes [data-k=responder]')",'card de ação');await tap("document.querySelector('#nxAcoes [data-k=responder]')");await tap("document.querySelector('#nxAcoes textarea')");
 await run("window.kept=document.querySelector('#nxAcoes textarea');kept.value='Minha resposta';kept.dispatchEvent(new Event('input'))");await size(400);
 const held=()=>run("(()=>{const r=kept.getBoundingClientRect();return kept.isConnected&&document.activeElement===kept&&kept.value==='Minha resposta'&&r.top>=0&&r.bottom<=innerHeight})()");
 ok(await held(),'Responder: campo visível e com foco com o teclado aberto');await shot('responder');
 await run("window.blurs=0;kept.addEventListener('blur',()=>blurs++)");await native('acoes',{itens:[{...item,prioridade:90},{...item,id:'x2',assunto:'Outro pedido',prioridade:99}]});
 ok(await held()&&await run("blurs===0"),'Responder: lista nova não tira o foco do campo');
 await run("kept.blur()");await size(800);await wait(700);ok(await run("document.querySelectorAll('#nxAcoes .ac-card').length===2&&document.querySelector('#nxAcoes textarea').value==='Minha resposta'"),'Responder: depois a lista atualiza e o texto fica');
 ok(!errors.length,'sem erro na página '+errors.join(' '));if(fails){console.log(fails+' falha(s)');code=1}
}catch(e){console.error(e.message);code=1}finally{proc.kill();await wait(300);try{rmSync(work,{recursive:true,force:true})}catch{}process.exit(code)}
