// The "Comandos" group in the neural network and in the list, the command card, the editor and the recommended tasks,
// with data made by the real core from invented sources. Needs a JDK and Chromium. QA_PORT and QA_SHOTS are optional.
import { spawn, spawnSync } from 'node:child_process';
import { writeFileSync, readFileSync, mkdirSync, mkdtempSync, rmSync, cpSync } from 'node:fs';
import { resolve } from 'node:path'; import { tmpdir } from 'node:os'; import { pathToFileURL } from 'node:url';
const wait=ms=>new Promise(r=>setTimeout(r,ms)),chrome=['google-chrome','chromium','chromium-browser'].find(c=>spawnSync('which',[c]).status===0),work=mkdtempSync(tmpdir()+'/onira-cmd-'),port=+(process.env.QA_PORT||9249);
const env={...process.env};delete env.JAVA_TOOL_OPTIONS;delete env._JAVA_OPTIONS;
const sh=(c,a)=>{const r=spawnSync(c,a,{env,encoding:'utf8',maxBuffer:1<<24});if(r.status!==0)throw Error(c+' '+r.stderr);return r.stdout};
const J='app/src/main/java/com/aiuniverse/nexus',list=d=>spawnSync('ls',[d],{encoding:'utf8'}).stdout.split('\n').filter(f=>f.endsWith('.java')).map(f=>d+'/'+f);
sh('javac',['-encoding','UTF-8','-d',work+'/out',...list(J+'/core'),J+'/AgentLogic.java',...list('qa/core/com/aiuniverse/nexus')]);
const sample=sh('java',['-Dstdout.encoding=UTF-8','-cp',work+'/out:app/src/main/resources','com.aiuniverse.nexus.ComandosTest','amostra']).trim();
// A copy of the page with the three small changes asked of the scene (see docs/COMANDOS.md), to check the group with its own place and title.
cpSync('app/src/main/assets',work+'/assets',{recursive:true});
{const f=work+'/assets/onira-scene.js';let s=readFileSync(f,'utf8');if(!s.includes("cmd:'COMANDOS'")){const put=(a,b)=>{if(!s.includes(a))throw Error('trecho da cena mudou: '+a);s=s.replace(a,b)};put("info:[.44,.02,.74]};","info:[.44,.02,.74],cmd:[-.74,.03,.42]};");put("info:'CONCLUÍDAS'};","info:'CONCLUÍDAS',cmd:'COMANDOS'};");put("  setSurface(list){","  groups:Object.keys(CLUSTERS),\n  setSurface(list){");writeFileSync(f,s)}}
const proc=spawn(chrome,['--headless=new','--no-sandbox','--disable-dev-shm-usage','--use-angle=swiftshader','--enable-unsafe-swiftshader','--remote-debugging-port='+port,'--user-data-dir='+work+'/profile','about:blank'],{stdio:'ignore'});let code=0;
const shots=process.env.QA_SHOTS||'qa-results';mkdirSync(shots,{recursive:true});
try{
 let tab;for(let i=0;i<600&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
 const socket=new WebSocket(tab.webSocketDebuggerUrl);await new Promise((r,j)=>{socket.onopen=r;socket.onerror=j});let id=0;const pending=new Map(),errors=[];
 socket.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){const c=pending.get(m.id);pending.delete(m.id);m.error?c[1](Error(m.error.message)):c[0](m.result)}else if(m.method==='Runtime.exceptionThrown')errors.push(m.params.exceptionDetails.exception?.description)};
 const send=(method,params={})=>new Promise((r,j)=>{pending.set(++id,[r,j]);socket.send(JSON.stringify({id,method,params}))});
 const run=async x=>{const o=await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true});if(o.exceptionDetails)throw Error(o.exceptionDetails.exception?.description);return o.result.value};
 const ok=(c,m)=>{if(!c)throw Error('FAIL '+m);console.log('PASS',m)},until=async(x,m,n=100)=>{for(let i=0;i<n;i++){if(await run(x))return console.log('PASS',m);await wait(100)}throw Error('FAIL '+m)};
 const shot=async n=>writeFileSync(shots+'/comandos-'+n+'.png',Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'));
 await send('Runtime.enable');await send('Page.enable');await send('Emulation.setDeviceMetricsOverride',{width:1280,height:800,deviceScaleFactor:1,mobile:false});
 const boot=async dir=>{await send('Page.navigate',{url:pathToFileURL(resolve(dir,'index.html')).href});await wait(700);await until("!!window.NXcomandos&&!!window.NXenergy&&document.querySelector('#planet').classList.contains('globe-ready')&&document.readyState==='complete'",'tela pronta, com os comandos carregados');
  await run("(()=>{localStorage.setItem('nexus-wake','off');const ch=new MessageChannel();window.sent=[];window.native=(type,payload)=>ch.port1.postMessage(JSON.stringify({type,payload}));ch.port1.onmessage=e=>sent.push(JSON.parse(e.data));window.postMessage('NEXUS_CONNECT','*',[ch.port2])})()");await wait(300);await run("native('core_comandos',"+JSON.stringify(sample)+")");await wait(500)};
 const sent=a=>run("sent.filter(m=>m.action==='"+a+"')"),press=t=>run("(()=>{const b=[...document.querySelectorAll('#nxExpand button')].find(b=>b.textContent==="+JSON.stringify(t)+");if(!b)return false;b.click();return true})()"),card=()=>run("document.querySelector('#nxExpand').hidden?'':document.querySelector('#nxExpand').textContent");
 const KEYS="['cmd:whatsapp','cmd:relatorio','cmd:r:abrir loja','cmd:r:fechar loja']";
 // the page as it is today: the commands are already there, drawn beside the automations
 await boot('app/src/main/assets');await run('NXScene.setOpen(true)');await until('NXScene.openness>.98','rede neural abre');await wait(600);
 ok(await run(KEYS+".every(k=>NXenergy.points.some(p=>p.key===k&&p.cat==='cmd')&&NXring.surface().some(p=>p.key===k))"),'os quatro comandos são sinapses');await shot('rede-sem-ajuste');
 // with the change asked of the scene: a group of its own
 await boot(work+'/assets');await run('NXScene.setOpen(true)');await until('NXScene.openness>.98','rede neural abre');await wait(900);
 ok(await run(KEYS+".every(k=>NXring.surface().some(p=>p.key===k&&p.cat==='cmd'))"),'grupo próprio de comandos na rede');await shot('rede');
 await run("document.querySelector('#oniListBtn').click()");await wait(700);
 ok(await run("(()=>{const h=document.querySelector('#oniItems .cm-list h3');return h.textContent==='Comandos · 4'&&document.querySelectorAll('#oniItems .cm-list button').length===4&&document.querySelector('#oniItems').firstElementChild.classList.contains('cm-list')})()"),'grupo Comandos no alto da lista ao lado');await shot('lista');
 await run("(()=>{const i=document.querySelector('#oniList input');i.value='abrir';i.dispatchEvent(new Event('input',{bubbles:true}))})()");await wait(200);ok(await run("document.querySelectorAll('#oniItems .cm-list button').length===1"),'a busca da lista também vale para os comandos');
 await run("document.querySelector('#oniItems .cm-list button').click()");await wait(700);
 {const t=await card();ok(/Abrir loja/.test(t)&&/candomblé/.test(t)&&/Última vez: 05\/01/.test(t)&&['Executar','Editar','Desligar','Excluir'].every(x=>t.includes(x)),'cartão com passos, última vez e os quatro botões')}await shot('abrir-loja');
 await press('Editar');await wait(600);ok(await run("document.querySelector('#cmList').value==='candomblé'&&document.querySelector('#cmFrase').value.includes('playlist')"),'editor com a sequência, o nome e o link');await shot('editar');
 await run("document.querySelector('#cmLink').value='https://open.spotify.com/playlist/37i9dQZF1DXteste000'");await press('Salvar');await wait(300);
 {const m=(await sent('core_comando_salvar')).pop();ok(m&&m.name==='abrir loja'&&m.link.includes('37i9')&&!('frase' in m)&&!('playlist' in m),'salva só o que mudou')}
 await run("NXcomandos.open('r:abrir loja')");await wait(300);await press('Desligar');await wait(200);ok((await sent('core_routine')).pop()?.on===false,'desligar');
 await press('Excluir');await wait(300);ok(!(await sent('core_routine_delete')).length,'excluir pede confirmação');await press('Excluir mesmo');await wait(200);ok((await sent('core_routine_delete')).pop()?.name==='abrir loja','excluir depois do sim');
 await run("NXcomandos.open('whatsapp')");await wait(500);{const t=await card();ok(t.includes('Desligado')&&t.includes('Ligar')&&!t.includes('Excluir mesmo'),'WhatsApp mostra o estado real, desligado')}
 ok(!(await run("sent.some(m=>/comando whats/i.test(m.text||''))")),'nada liga o WhatsApp sozinho');await shot('whatsapp');await press('⤡ Recolher');await wait(500);
 // run and tasks
 await run("NXcomandos.open('r:abrir loja')");await wait(300);await press('Executar');await wait(400);const q=(await sent('agent_run')).pop();ok(q?.text==='abrir loja','Executar manda o nome do comando pelo mesmo caminho da voz');
 const fresh=JSON.parse(sample);fresh.tarefas.stamp='novo';fresh.tarefas.falhas=['a agenda (falta a permissão da agenda)'];
 await run("native('agent_reply',"+JSON.stringify({request_id:q.request_id,ok:true,text:'Tarefas recomendadas.',provider:'NEXUS',model:'',aloud:false})+")");await wait(400);
 ok((await sent('speak')).length>0,'quem tocou em Executar ouve a resposta');await run("native('core_comandos',"+JSON.stringify(JSON.stringify(fresh))+")");await wait(900);
 {const t=await card();ok(t.includes('Tarefas recomendadas')&&t.includes('Urgente')&&t.includes('Não consegui ler: a agenda')&&t.includes('Feita')&&t.includes('Adiar'),'lista agrupada na tela, com as fontes que falharam')}await shot('tarefas');
 await run("document.querySelector('#nxExpand [data-cm=feita]').click()");await wait(200);ok((await sent('core_tarefa')).pop()?.op==='feita','marcar como feita');
 // notifications reach the core, only the fields it needs
 await run("native('tablet_note',{key:'k1',package:'com.whatsapp.w4b',app:'WhatsApp Business',title:'Cliente Inventado',text:'Oi',at:Date.now(),icon:'x',open:true})");await wait(700);{const m=(await sent('core_notes')).pop();ok(m?.items.length===1&&!('icon' in m.items[0]),'avisos da tela vão ao núcleo, só o necessário')}
 ok(await run("!Object.keys(localStorage).some(k=>String(localStorage.getItem(k)).includes('Cliente Inventado'))"),'conteúdo de aviso não é guardado na tela');
 ok(!errors.length,'sem erros de JavaScript '+errors.join(' | '));
}catch(e){console.error(e.message);code=1}finally{proc.kill();await wait(300);try{rmSync(work,{recursive:true,force:true})}catch{}}
process.exit(code);
