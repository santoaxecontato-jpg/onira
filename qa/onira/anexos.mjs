// The attachments of the command bar on Chromium: the button, the strip, what goes to Android and what never leaves.
import { spawn, spawnSync } from 'node:child_process';
import { writeFileSync, mkdirSync, mkdtempSync, rmSync } from 'node:fs';
import { resolve } from 'node:path';import { tmpdir } from 'node:os';import { pathToFileURL } from 'node:url';
const wait=ms=>new Promise(r=>setTimeout(r,ms)),chrome=['google-chrome','chromium','chromium-browser'].find(c=>spawnSync('which',[c]).status===0),profile=mkdtempSync(tmpdir()+'/anexos-'),port=+(process.env.QA_PORT||9263);
const proc=spawn(chrome,['--headless=new','--no-sandbox','--disable-dev-shm-usage','--use-angle=swiftshader','--enable-unsafe-swiftshader','--remote-debugging-port='+port,'--user-data-dir='+profile,'about:blank'],{stdio:'ignore'});let code=0;
try{
 let tab;for(let i=0;i<600&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
 const socket=new WebSocket(tab.webSocketDebuggerUrl);await new Promise((r,j)=>{socket.onopen=r;socket.onerror=j});let id=0;const pending=new Map(),errors=[];
 socket.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){const c=pending.get(m.id);pending.delete(m.id);m.error?c[1](Error(m.error.message)):c[0](m.result)}else if(m.method==='Runtime.exceptionThrown')errors.push(m.params.exceptionDetails.exception?.description)};
 const send=(method,params={})=>new Promise((r,j)=>{pending.set(++id,[r,j]);socket.send(JSON.stringify({id,method,params}))});
 const run=async x=>{const o=await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true});if(o.exceptionDetails)throw Error(o.exceptionDetails.exception?.description);return o.result.value};
 const ok=(c,m)=>{if(!c)throw Error('FAIL '+m);console.log('PASS',m)},until=async(x,m,n=80)=>{for(let i=0;i<n;i++){if(await run(x))return console.log('PASS',m);await wait(100)}throw Error('FAIL '+m)};
 mkdirSync('qa-results',{recursive:true});const shot=async n=>writeFileSync('qa-results/anexos-'+n+'.png',Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'));
 const url=pathToFileURL(resolve('app/src/main/assets/index.html')).href;
 await send('Runtime.enable');await send('Page.enable');await send('Emulation.setDeviceMetricsOverride',{width:1280,height:800,deviceScaleFactor:1,mobile:false});await send('Emulation.setTouchEmulationEnabled',{enabled:true,maxTouchPoints:5});
 const boot=async u=>{await send('Page.navigate',{url:u});await wait(600);await until("!!window.NXenergy&&document.querySelector('#planet').classList.contains('globe-ready')&&document.readyState==='complete'",'cena pronta')};
 await boot(url);await run("(()=>{localStorage.setItem('nexus-wake','off');const ch=new MessageChannel();window.sent=[];window.native=(type,payload)=>ch.port1.postMessage(JSON.stringify({type,payload}));ch.port1.onmessage=e=>sent.push(JSON.parse(e.data));window.postMessage('NEXUS_CONNECT','*',[ch.port2])})()");await wait(300);
 ok(await run("NXScene.stats().engine==='onira'&&!!document.querySelector('#oniState')"),'cena ONIRA ativa');
 const core=()=>run('(()=>{const c=NXScene.core();return[c.x,c.y,c.r].map(v=>Math.round(v*10)/10).join()})()'),of=t=>run(`sent.filter(x=>x.action===${JSON.stringify(t)})`);
 const rect=s=>run(`(()=>{const r=document.querySelector('${s}').getBoundingClientRect();return{l:r.left,r:r.right,t:r.top,b:r.bottom,w:r.width,h:r.height}})()`);
 const c0=await core(),same=async m=>{await wait(600);const c=await core();ok(c===c0,m+' ('+c+')')};
 // ---- the button ----
 const a=await rect('#cmdClip'),b=await rect('#cmdSend'),t=await rect('#cmdInput');ok(a.l>=t.r-1&&b.l>=a.r-1&&b.l-a.r<14&&a.h>=48&&a.w>=44,'botão ao lado do enviar, com área de toque');await shot('0-barra');
 await run('cmdClip.click()');const m=await rect('#clipMenu');ok(m.b<=a.t&&m.r<=1280&&m.t>0&&await run("document.querySelectorAll('#clipMenu [role=menuitem]').length")===3,'menu com três caminhos, acima do botão');await shot('1-menu');
 await run("document.querySelectorAll('#clipMenu button')[0].click()");await run("cmdClip.click();document.querySelectorAll('#clipMenu button')[2].click()");await wait(100);ok(JSON.stringify((await of('anexo_pick')).map(x=>x.tipo))==='["foto","arquivo"]'&&!await run("!!document.querySelector('#clipMenu')"),'pede ao Android a foto e o arquivo');
 // ---- the strip ----
 await run("cmdSend.click()");await wait(80);ok((await of('agent_run')).length===0,'sem texto e sem anexo não envia');
 const mini=await run("(()=>{const c=document.createElement('canvas');c.width=c.height=96;const g=c.getContext('2d');g.fillStyle='#b98a5a';g.fillRect(0,0,96,96);g.fillStyle='#3a5a4a';g.fillRect(20,30,50,50);return c.toDataURL('image/jpeg')})()");
 await run("native('anexo',{id:'a1',nome:'conta de luz.pdf',estado:'lendo',tipo:'DOCUMENTO',resumo:'Documento',mini:''})");await wait(80);ok(await run("!anexos.hidden&&anexos.textContent.includes('Lendo')"),'mostra que está lendo');await same('anexo não desloca o símbolo');
 await run(`native('anexo',{id:'a1',nome:'conta de luz.pdf',estado:'pronto',tipo:'BOLETO',resumo:'Conta de R$ 189,90, vence 10/01',mini:${JSON.stringify(mini)}})`);await run(`native('anexo',{id:'a2',nome:'<img src=x onerror=window.bad=1>.docx',estado:'pronto',tipo:'DOCUMENTO',resumo:'Documento',mini:'javascript:1'})`);await run("native('anexo',{id:'a3',nome:'compactado.zip',estado:'erro',tipo:'OUTRO',resumo:'Ainda não abro este tipo de arquivo.',mini:''})");await wait(150);
 ok(await run("anexos.children.length")===3&&await run("anexos.querySelectorAll('img').length")===1&&!await run('window.bad'),'nome de arquivo é só texto');await shot('2-tira');await same('três anexos não deslocam o símbolo');
 // ---- sending ----
 await run("cmdSend.click()");await wait(200);let q=await of('agent_run');ok(q.length===1&&JSON.stringify(q[0].anexos)==='["a1","a2"]'&&q[0].text==='Veja este anexo','anexo sozinho já é um pedido; o que falhou não vai');
 ok(await run("anexos.children.length")===1&&await run("NX.data.directChats[0].messages.at(-1).files.join()")===await run("'conta de luz.pdf,<img src=x onerror=window.bad=1>.docx'"),'a tira esvazia e a conversa guarda os nomes');
 await run(`native('agent_reply',{request_id:${JSON.stringify(q[0].request_id)},ok:false,refused:true,text:'Ocupado'})`);await wait(150);ok(await run("anexos.children.length")===3&&await run('cmdInput.value')==='Veja este anexo','pedido recusado devolve texto e anexos');
 await run("document.querySelector('.anexo.erro button').click()");await wait(60);ok((await of('anexo_tira'))[0].id==='a3','tirar avisa o Android');
 await run("cmdInput.value='';NX.submitDirect('resumo do dia',true)");await wait(200);q=await of('agent_run');ok(q.length===2&&q[1].voice&&q[1].anexos.length===2,'pedido falado leva os anexos, e atalho local não o engole');
 await run(`native('agent_reply',{request_id:${JSON.stringify(q[1].request_id)},ok:true,text:'É uma conta de luz.',provider:'NEXUS',private:true})`);await wait(150);
 await run("NX.showView('direct')");await wait(700);await shot('3-conversa');ok(!await run('window.bad'),'conversa mostra o nome como texto');
 await run("NX.submitDirect('oi de novo')");await wait(150);q=await of('agent_run');ok(q.length===3&&!q[2].anexos&&!q[2].history.some(h=>/conta de luz/.test(h.text)),'pedido seguinte vai sem anexo e sem o conteúdo privado');
 await run("native('anexo_estado',{ia:true})");await run('cmdClip.click()');ok(await run("document.querySelectorAll('#clipMenu [role=menuitem]').length")===4,'dá para voltar a pedir autorização');await run("document.querySelectorAll('#clipMenu button')[3].click()");await wait(60);ok((await of('anexo_perguntar')).length===1,'autorização retirada');
 // ---- a statement opens where it is checked ----
 await run(`native('agent_reply',{request_id:${JSON.stringify(q[2].request_id)},ok:true,text:'Oi.',provider:'NEXUS'})`);await run("NX.showView('universe')");await wait(300);
 await run("native('fin',{op:'previa',nome:'extrato.pdf',abrir:true,data:{id:'p1',banco:'Banco Exemplo',formato:'pdf',linhas:[{i:0,data:'2026-12-01',descricao:'Mercado Exemplo',valor:4590,tipo:'saida',categoria:'A classificar',certeza:'certa',ja_importada:false,possivel_repetida:null}],periodo:{de:'2026-12-01',ate:'2026-12-31'},saldo:{inicial:null,final:null,lancamentos:-4590,fecha:null},problemas:[]}})");await wait(700);
 ok(await run("NX.view")==='financas'&&await run("financasView.textContent.includes('Mercado Exemplo')"),'extrato anexado abre em Finanças, na conferência');await shot('4-extrato');
 await send('Emulation.setDeviceMetricsOverride',{width:390,height:800,deviceScaleFactor:1,mobile:false});await run("NX.showView('universe')");await wait(500);const n=await rect('#cmdSend');ok(n.r<=390&&(await rect('#cmdInput')).w>120,'cabe na tela estreita');
 ok(!errors.length,'sem erro de JavaScript '+errors.join());
 console.log('ANEXOS_OK');
}catch(e){console.error(e.message);code=1}finally{proc.kill();await wait(300);try{rmSync(profile,{recursive:true,force:true})}catch{}}
process.exit(code);
