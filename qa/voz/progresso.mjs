// Progress of a task (core/Etapa → card and short spoken notices), in Chromium against a simulated Android.
// The simulated Android sends the same steps as AgentEngine and says, after each one, exactly what core/Progresso decides: the JVM writes that
// trail first (ProgressoTest --trilha), so the page is tested against the real rules, not a copy. What runs only on the tablet (TextToSpeech,
// the name detector, the real interruption of the worker) is not measured here; see docs/VOZ.md.
// node qa/voz/progresso.mjs
import { spawn, spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync, mkdirSync, writeFileSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';import { tmpdir } from 'node:os';import { pathToFileURL } from 'node:url';
const wait=ms=>new Promise(r=>setTimeout(r,ms)),chrome=['google-chrome','chromium','chromium-browser'].find(c=>spawnSync('which',[c]).status===0);if(!chrome)throw Error('No Chromium');
const SHOTS=process.env.QA_TELAS||'/home/claude/base/telas';
// 1. The rules, on the JVM: the trail of what Android says after each event, per case and mode.
const jv=mkdtempSync(tmpdir()+'/prog-'),J='app/src/main/java/com/aiuniverse/nexus';
const jc=spawnSync('bash',['-c',`javac -nowarn -encoding UTF-8 -d ${jv} ${J}/core/*.java ${J}/AgentLogic.java qa/core/com/aiuniverse/nexus/*.java && java -Dstdout.encoding=UTF-8 -cp ${jv} com.aiuniverse.nexus.ProgressoTest --trilha ${jv}/trilha.json`],{encoding:'utf8'});
if(jc.status!==0){console.error(jc.stdout,jc.stderr);process.exit(1)}
const TRILHA=readFileSync(jv+'/trilha.json','utf8'),CASOS=readFileSync('qa/voz/progresso-casos.json','utf8');console.log('PASS regras no JVM ('+jc.stdout.trim().split('\n').pop()+')');
const profile=mkdtempSync(tmpdir()+'/prog-c-'),port=+(process.env.QA_PORT||9273);
const proc=spawn(chrome,['--headless=new','--no-sandbox','--disable-dev-shm-usage','--use-angle=swiftshader','--enable-unsafe-swiftshader','--remote-debugging-port='+port,'--user-data-dir='+profile,'about:blank'],{stdio:'ignore'});let code=0,count=0;
/* The simulated Android. Like the real one: numbered listening, receipt, one run per request, steps of the task with "task_step" (Etapa.json),
   the notice decided by core/Progresso said through the one voice (speak_start/speak_done), never while it listens or answers, and cut by the answer.
   R.misbehave sends steps and an answer after a stop anyway, to prove the page takes nothing after it. */
const ROBOT=`(()=>{const ch=new MessageChannel(),R=window.R={sent:[],runs:[],says:[],notices:[],sounds:[],hear:[],talkMs:60,noticeMs:150,gap:110,answer:t=>'Resposta para '+t,starts:0,trilha:${TRILHA},casos:${CASOS}.casos,caso:'q2',misbehave:false};
const emit=(type,payload,turn)=>ch.port1.postMessage(JSON.stringify(turn?{type,payload,turn}:{type,payload}));R.emit=emit;let live=0,speaking=0,noticing=0,answering=false,jobs=[],paused=null;
const say=(t)=>{R.says.push(t);noticing=0;answering=true;const n=++speaking;emit('speak_start','');setTimeout(()=>{if(n===speaking){answering=false;emit('speak_done','')}},R.talkMs)};
const notice=(t)=>{if(live||answering)return R.dropped=(R.dropped||0)+1;if(t.startsWith('♪'))return R.sounds.push(t);R.notices.push(t);const n=++speaking;noticing=n;emit('speak_start','');setTimeout(()=>{if(n===speaking&&noticing===n){noticing=0;emit('speak_done','')}},R.noticeMs)};
const modo=()=>{const m=R.sent.filter(x=>x.action==='progress_mode').pop();return m?m.value:'auto'};
const play=(m)=>{const c=R.casos.find(x=>x.tarefa===R.caso),all=c.eventos.slice(1),said=R.trilha[R.caso][modo()];R.mode=modo();let i=0,j=0,stopped=false;R.cut=()=>{stopped=true;if(R.misbehave)jobs.push(setTimeout(next,R.gap))};
 const next=()=>{while(all[j]&&all[j].cancela){j++;if(!stopped)return} // where the case cancels, the task waits for the person to stop it
  const evs=all;if(j>=evs.length){const out={request_id:m.request_id,ok:true,text:R.answer(m.text),provider:'NEXUS',model:''};R.last=out;emit('agent_partial',{request_id:m.request_id,text:'Resp'});emit('agent_reply',out);if(m.voice)say(out.text);return}
  const e=Object.assign({ferramenta:'',tentativa:0,restantes:-1,falha:null},evs[j++]),k=++i;if(e.tarefa)return jobs.push(setTimeout(next,5)); // another task's event: the real Progresso never lets it out
  if(stopped&&!R.misbehave)return;if(c.aceitas[k]===false)return jobs.push(setTimeout(next,5)); // the real Progresso refuses it; after a stop, misbehave sends its own
  e.tarefa=m.request_id;e.quando=Date.now();emit('task_step',e);if(['etapa','ferramenta','troca'].includes(e.tipo))emit('agent_step',e.texto);
  if(e.tipo==='autorizacao'){emit('agent_confirm',{id:'k'+k,text:e.texto});paused=()=>{emit('agent_confirm_done','k'+k);jobs.push(setTimeout(next,R.gap))}}
  if(!stopped&&said[k])notice(said[k]);if(e.tipo!=='autorizacao')jobs.push(setTimeout(next,R.gap))};
 if(said[0])notice(said[0]);next()};
ch.port1.onmessage=e=>{const m=JSON.parse(e.data);R.sent.push(m);
 if(m.action==='voice_start'){R.starts++;live=m.turn;R.turn=m.turn;const h=R.hear.shift(),t=m.turn,on=(f,ms)=>setTimeout(()=>{if(live===t)f()},ms);
  on(()=>emit('voice_start',{mode:m.mode,sid:t},t),5);if(!h)return;on(()=>emit('voice_level',{v:70},t),10);on(()=>emit('voice_partial',{text:h.say.slice(0,9),sid:t},t),14);
  on(()=>emit('voice_processing','',t),22);on(()=>{live=0;emit('voice_result',{text:h.say,raw:h.say,sid:t,engine:'Android',conf:88,changes:[],alts:[],doubt:false,doubts:[],mode:m.mode},t)},34)}
 else if(m.action==='voice_stop'){live=0;if(!m.quiet)emit('voice_stop','',m.turn)}
 else if(m.action==='voice_finish'){const t=live;setTimeout(()=>{if(live===t&&t){live=0;emit('voice_result',{text:'fala concluída no toque',raw:'x',sid:t,engine:'Android',conf:88,changes:[],alts:[],doubt:false,doubts:[],mode:'cmd'},t)}},15)}
 else if(m.action==='agent_run'){if(m.request_id===R.id){emit('agent_ack',m.request_id);return}R.id=m.request_id;R.runs.push(m);emit('agent_ack',m.request_id);
  emit('task_step',{tarefa:m.request_id,tipo:'inicio',texto:m.text,ferramenta:'',tentativa:0,restantes:-1,falha:null,quando:Date.now()});emit('agent_step','Pensando…');jobs.push(setTimeout(()=>play(m),R.gap))}
 else if(m.action==='agent_confirm_reply'){const p=paused;paused=null;if(p)p()}
 // AgentEngine.stop: the card hears CANCELADO at once; Mouth.stop drops the notice. With misbehave, the old task goes on talking anyway.
 else if(m.action==='agent_stop'){R.stops=(R.stops||0)+1;const id=R.id;if(!R.misbehave){jobs.forEach(clearTimeout);jobs=[]}R.cut&&R.cut();speaking++;noticing=0;answering=false;emit('task_step',{tarefa:id,tipo:'cancelado',texto:'Parei.',ferramenta:'',tentativa:0,restantes:-1,falha:null,quando:Date.now()});emit('speak_done','');
  if(R.misbehave)setTimeout(()=>{emit('task_step',{tarefa:id,tipo:'ferramenta',texto:'Passo velho',ferramenta:'velho',tentativa:1,restantes:-1,falha:null,quando:Date.now()});emit('agent_partial',{request_id:id,text:'resposta velha'});emit('agent_reply',{request_id:id,ok:true,text:'resposta velha',provider:'NEXUS'})},120)}
 else if(m.action==='speak_stop'){speaking++;noticing=0;answering=false;emit('speak_done','')}
 else if(m.action==='speak')say(m.text)};
 /* Mouth.called: the name FOM over a notice. MainActivity stops the agent and tells the page "speak_cut". */
 R.oni=()=>{if(!noticing&&!answering)return false;speaking++;noticing=0;answering=false;R.cut&&R.cut();jobs.forEach(clearTimeout);jobs=[];emit('task_step',{tarefa:R.id,tipo:'cancelado',texto:'Parei.',ferramenta:'',tentativa:0,restantes:-1,falha:null,quando:Date.now()});emit('speak_cut','nome');return true};
 R.noticing=()=>!!noticing;
window.postMessage('NEXUS_CONNECT','*',[ch.port2])})()`;
try{
 let tab;for(let i=0;i<600&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
 const socket=new WebSocket(tab.webSocketDebuggerUrl);await new Promise((r,j)=>{socket.onopen=r;socket.onerror=j});let id=0;const pending=new Map(),errors=[];
 socket.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){const c=pending.get(m.id);pending.delete(m.id);m.error?c[1](Error(m.error.message)):c[0](m.result)}else if(m.method==='Runtime.exceptionThrown')errors.push(m.params.exceptionDetails.exception?.description)};
 const send=(method,params={})=>new Promise((r,j)=>{pending.set(++id,[r,j]);socket.send(JSON.stringify({id,method,params}))});
 const run=async x=>{const o=await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true});if(o.exceptionDetails)throw Error(o.exceptionDetails.exception?.description);return o.result.value};
 const ok=async(x,m)=>{if(!(typeof x==='string'?await run(x):x))throw Error('FAIL '+m+' · '+await run("NXtalk.state+' · '+NXtalk.trail.slice(-12).join(' ')+' · '+JSON.stringify(NXprogresso.atual)+' · shown='+NXprogresso.shown"));count++;console.log('PASS',m)};
 const until=async(x,m,n=90)=>{for(let i=0;i<n;i++){if(await run(x)){count++;return console.log('PASS',m)}await wait(60)}await ok(false,m)};
 const mic="document.querySelector('#cmdMic').click()",sq="document.querySelector('#cmdSend').click()",card="document.querySelector('#nxProg')",txt=s=>`document.querySelector('#nxProg ${s}').textContent`,visible=`(!${card}.hidden&&${card}.classList.contains('on'))`;
 await send('Runtime.enable');await send('Page.enable');
 const size=async(w,h)=>send('Emulation.setDeviceMetricsOverride',{width:w,height:h,deviceScaleFactor:1,mobile:false});await size(1280,800);
 const boot=async(mode='single',prog='auto')=>{await send('Page.navigate',{url:pathToFileURL(resolve('app/src/main/assets/index.html')).href});await wait(400);for(let i=0;i<100&&!await run("!!window.NXvoice&&!!window.NXtalk&&!!window.NXprogresso&&document.readyState==='complete'");i++)await wait(100);
  await run(`localStorage.clear();localStorage.setItem('nexus-wake','off');localStorage.setItem('nx-voice','${mode==='cont'?'cont':'single'}');NXprogresso.setModo('${prog}')`);await run(ROBOT);await wait(150);await run(`NXprogresso.setModo('${prog}')`)};
 const shot=async n=>{mkdirSync(SHOTS,{recursive:true});writeFileSync(SHOTS+'/smart-progresso-'+n+'.png',Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'))};
 const typed=async t=>run(`document.querySelector('#cmdInput').value=${JSON.stringify(t)};${sq}`);

 // 2. The card rules of the page = the expected cases = core/Progresso (checked on the JVM above).
 await boot();
 const bad=await run(`(()=>{const out=[];for(const c of R.casos){const s=NXprogresso.novo();let i=0;for(const e0 of c.eventos){if(e0.cancela){s.cancelando=true;continue}const e=Object.assign({tarefa:c.tarefa},e0),took=NXprogresso.aceita(s,e);if(took!==c.aceitas[i])out.push(c.nome+' aceita '+i);if(s.feitas!==c.feitas[i])out.push(c.nome+' feitas '+i+'='+s.feitas);i++}const v=NXprogresso.vista(s);for(const k in c.fim)if(String(v[k])!==String(c.fim[k]))out.push(c.nome+' '+k+'='+v[k]);if(!v.fim)out.push(c.nome+' fim')}return out})()`);
 await ok(bad.length===0,'card da tela segue as mesmas regras que core/Progresso nos 7 casos '+bad.join('; '));

 // 3. The preference: Ajustes › Voz e áudio, by voice with the yes that already exists, and sent to Android.
 await ok("NXprogresso.modo==='auto'&&R.sent.some(m=>m.action==='progress_mode'&&m.value==='auto')",'padrão automático, avisado ao Android');
 await ok("[...document.querySelectorAll('#progMode option')].map(o=>o.value).join()==='auto,silencioso,visual,som,resumida,detalhada'",'cinco modos e o automático');
 await run("NX.showView('settings')");await wait(300);await run("NXajustes&&NXajustes.go('#progMode')");await wait(400);
 await ok("(()=>{const s=document.querySelector('#progMode').closest('.set');return s.querySelector('h3').textContent==='Avisos de progresso'&&s.closest('.aj-cat')?.dataset.cat==='voz'})()",'em Ajustes, Voz e áudio, Avisos de progresso');
 await ok("NXajustes.pathOf(document.querySelector('#progMode'))==='Voz e áudio › Avisos de progresso'",'caminho dito pela própria tela');
 await wait(1500);await shot('ajuste');
 await run("(()=>{const s=document.querySelector('#progMode');s.value='detalhada';s.dispatchEvent(new Event('change'))})()");
 await ok("localStorage.getItem('onira-progresso')==='detalhada'&&R.sent.filter(m=>m.action==='progress_mode').pop().value==='detalhada'&&document.querySelector('#progHint').textContent.includes('cada passo')",'trocar no ajuste grava e avisa o Android');
 await ok("(()=>{const c=NXsistema.seen().find(x=>x.id==='avisos_progresso');return c&&c.valor==='detalhada'&&c.onde==='Ajustes › Voz e áudio › Avisos de progresso'&&Object.keys(c.opcoes).length===6})()",'a OFOM conhece o ajuste (catálogo para mudar por voz)');
 await run("R.emit('sys_set',{req:'r1',id:'avisos_progresso',value:'resumida'})");await until("R.sent.some(m=>m.action==='sys_set_done'&&m.req==='r1'&&m.value==='resumida')&&NXprogresso.modo==='resumida'&&document.querySelector('#progMode').value==='resumida'",'mudança por voz (depois do sim) troca o modo e confirma');
 await run("NX.showView('universe')");await wait(300);

 // 4. Each mode, in a voice conversation, with a tool that fails and is swapped (case q2): the card, the notices and the answer.
 for(const m of ['silencioso','visual','som','resumida','detalhada','auto']){
  await boot('cont',m);await run("R.gap="+(m==='detalhada'?700:110));await run("R.caso='q2';R.hear.push({say:'pesquise o preço do frete'})");await run(mic);
  await until("R.runs.length===1",m+': pedido falado enviado');
  if(m==='silencioso'){await until("R.says.length===1",m+': resposta');await ok("!NXprogresso.shown&&"+card+".hidden&&R.notices.length===0&&R.sounds.length===0",m+': sem card e sem voz')}
  else{
   await until(visible+"&&"+txt('.np-st')+"==='Trocando de ferramenta'",m+': card mostra a troca de ferramenta');
   await ok(txt('.np-m')+".includes('Ferramenta: busca reserva')&&"+txt('.np-m')+".includes('Sem outras alternativas')&&"+txt('.np-n')+"==='1 falha'&&"+txt('.np-t')+"==='pesquise o preço do frete'",m+': ferramenta, alternativas e falhas reais');
   if(m==='detalhada')await shot('troca');
   await until(txt('.np-st')+"==='Concluído'&&"+txt('.np-n')+"==='1 etapa feita · 1 falha'&&"+txt('.np-r')+"===''&&"+card+".querySelector('.np-x').hidden&&!NXprogresso.shown&&!document.querySelector('#nxCards .nx-float')&&NX.data.directChats.some(c=>c.messages.some(x=>x.text==='Resposta para pesquise o preço do frete'))",m+': a resposta sai só na legenda e no chat; o card some sem repetir',150);
   await until("R.says.length===1",m+': a resposta é falada');
  }
  const want=await run(`R.trilha.q2['${m}'].filter(Boolean)`),got=await run("R.notices.concat(R.sounds)");
  await ok(JSON.stringify(got)===JSON.stringify(want),m+': falou '+JSON.stringify(got)+' (core/Progresso decidiu '+JSON.stringify(want)+')');
  await ok("R.notices.every((t,i,a)=>i===0||t!==a[i-1])&&R.notices.every(t=>t.length<=60)",m+': avisos curtos, nunca dois iguais seguidos');
  await until("NXtalk.state==='LISTENING'&&R.starts===2",m+': a conversa segue e volta a ouvir');
  if(m==='resumida'){await until(card+".hidden&&!NXprogresso.shown",m+': o card some sozinho depois de concluir',110)}
 }

 // 5. Authorization in a typed request (case q3, short narration): the card waits with the person, then goes on.
 await boot('single','resumida');await run("R.caso='q3'");await typed('mande o resumo para o grupo');
 await until("!document.querySelector('#ask').hidden&&"+txt('.np-st')+"==='Aguardando você'&&"+visible,'autorização: card em Aguardando você junto com o pedido');
 await ok("R.notices.includes('Preciso da sua autorização.')",'pedido digitado: avisa em voz curta que precisa de autorização');await shot('autorizacao');
 await run("document.querySelector('#askYes').click()");await until(txt('.np-st')+"==='Concluído'&&"+txt('.np-n')+"==='1 etapa feita'",'autorizado: continua e conclui com a etapa contada');
 await shot('concluido');
 await ok("JSON.stringify(R.notices)===JSON.stringify(R.trilha.q3.resumida.filter(Boolean))",'falas da autorização iguais às de core/Progresso');

 // 6. Cancel in the middle, from the card (case q5), with an Android that keeps talking after the stop.
 await boot('single','detalhada');await run("R.caso='q5';R.gap=500;R.misbehave=true");await typed('baixe o relatório do mês');
 await until(visible+"&&"+txt('.np-e')+"==='Baixando o relatório'",'tarefa em andamento');await shot('andamento');
 await ok("(()=>{const b=document.querySelector('#nxProg .np-x').getBoundingClientRect();return b.height>=44&&b.width>=44})()",'botão Cancelar com 44 px');
 await send('Input.dispatchKeyEvent',{type:'keyDown',key:'Shift',code:'ShiftLeft'});await send('Input.dispatchKeyEvent',{type:'keyUp',key:'Shift',code:'ShiftLeft'});await run("document.querySelector('#nxProg .np-x').focus()");await ok("document.activeElement===document.querySelector('#nxProg .np-x')&&document.activeElement.matches(':focus-visible')&&getComputedStyle(document.activeElement).outlineStyle!=='none'",'foco visível no Cancelar');
 const n0=await run('R.notices.length');await run("document.querySelector('#nxProg .np-x').click()");
 await ok("R.stops===1&&R.sent.filter(m=>m.action==='agent_stop').length===1&&"+txt('.np-st')+"==='Cancelado'&&!NX.pending",'Cancelar usa o parar que já existe, uma vez, e o card diz Cancelado na hora');
 await shot('cancelado');await wait(1400);
 await ok(txt('.np-st')+"==='Cancelado'&&!"+txt('.np-e')+"&&NXprogresso.atual.feitas===0&&R.notices.length==="+n0+"&&!document.querySelector('#caption').textContent.includes('velha')&&!NX.data.directChats.some(c=>c.messages.some(x=>x.text==='resposta velha'))",'depois do cancelar nada continua: nem passo, nem fala, nem resposta velha');
 await until(card+".hidden",'card some sozinho depois de cancelar',110);
 await run("R.misbehave=false;R.gap=110;R.caso='q1'");await typed('abra o app de vídeos');await until("R.runs.length===2&&"+txt('.np-st')+"==='Concluído'&&"+txt('.np-n')+"==='2 etapas feitas'",'a próxima tarefa funciona e conta do zero');

 // 7. FOM during a notice: the notice stops, the task is cancelled, the microphone opens and the next request goes.
 await boot('cont','detalhada');await run("R.caso='q5';R.gap=600;R.noticeMs=2500;R.hear.push({say:'baixe o relatório'})");await run(mic);
 await until("R.noticing()&&NX.speaking&&NXtalk.state==='SPEAKING'",'aviso sendo falado');await shot('aviso');
 await ok("R.oni()",'FOM dito por cima do aviso');await until("NXtalk.trail.includes('INTERRUPTED')&&R.sent.some(m=>m.action==='agent_stop')&&"+txt('.np-st')+"==='Cancelado'&&!NX.speaking",'o aviso para, a tarefa é cancelada e o card diz Cancelado');
 await run("R.caso='q1';R.gap=60;R.noticeMs=150;R.hear.push({say:'abra o app de vídeos'})");await until("R.starts>=2&&R.runs.length===2&&R.runs[1].text==='abra o app de vídeos'",'o microfone abre e o próximo pedido vai');

 // 8. The square ("Parar") and the microphone button during a notice.
 await boot('single','detalhada');await run("R.caso='q5';R.gap=600;R.noticeMs=2500");await typed('baixe o relatório');
 await until("R.noticing()&&NX.speaking",'aviso sendo falado');await ok("document.querySelector('#cmdSend').getAttribute('aria-label')==='Parar'",'quadrado de parar durante o aviso');await run(sq);
 await ok("R.sent.some(m=>m.action==='agent_stop')&&!NX.speaking&&!R.noticing()&&"+txt('.np-st')+"==='Cancelado'",'o quadrado para o aviso e a tarefa');
 await boot('cont','detalhada');await run("R.caso='q5';R.gap=600;R.noticeMs=2500;R.hear.push({say:'baixe o relatório'})");await run(mic);await until("R.noticing()&&NX.speaking",'aviso na conversa');await run(mic);
 await ok("R.sent.some(m=>m.action==='agent_stop')&&!R.noticing()&&"+txt('.np-st')+"==='Cancelado'",'o botão do microfone também interrompe durante o aviso');

 // 9. A short request is answered, not narrated: no card flash.
 await boot('single','resumida');await run("R.caso='q4'");await run("R.casos.find(c=>c.tarefa==='q4').eventos=[{tipo:'inicio',texto:'x',quando:0},{tipo:'concluido',texto:'São três horas.',quando:200}];R.casos.find(c=>c.tarefa==='q4').aceitas=[true,true];R.gap=40");
 await run("window.flash=0;new MutationObserver(()=>{if(!document.querySelector('#nxProg').hidden)flash++}).observe(document.querySelector('#nxProg'),{attributes:true})");await typed('que horas são');await until("R.runs.length===1&&!NX.pending",'pedido rápido respondido');await wait(800);
 await ok("flash===0&&document.querySelector('#nxProg').hidden",'pedido rápido: o card nem aparece');

 // 9b. Work that goes on after the answer (core/Pendencias): the card says what is being done, cannot be "cancelled" from here, and the end reaches the chat, is said and is acknowledged once.
 await boot('single','visual');await run("NX.submitDirect('faça o vídeo do farol')");await until("R.runs.length===1&&!NX.pending",'pedido do vídeo respondido');
 const chat=await run("R.runs[0].chat||NX.data.directChats[0].id");
 await run(`R.emit('task_step',{tarefa:'fundo-v1',tipo:'inicio',texto:'um farol',quando:Date.now()});R.emit('task_step',{tarefa:'fundo-v1',tipo:'ferramenta',texto:'Criando o vídeo…',ferramenta:'criar_video',tentativa:1,quando:Date.now()})`);
 await until(visible+"&&"+txt('.np-e')+"==='Criando o vídeo…'&&document.querySelector('#nxProg .np-x').hidden",'segundo plano: o card diz o que está sendo feito');
 const end=`R.emit('tarefa_fim',{id:'v1',chat:${JSON.stringify(chat)},voz:true,ok:false,text:'Não consegui fazer o vídeo porque o limite grátis acabou.'})`;
 await run(`R.emit('task_step',{tarefa:'fundo-v1',tipo:'desistencia',texto:'Não consegui fazer o vídeo.',quando:Date.now()});`+end);
 await until("NX.data.directChats.find(c=>c.id==="+JSON.stringify(chat)+").messages.some(m=>m.text.includes('limite grátis'))&&R.says.some(t=>t.includes('limite grátis'))&&R.sent.some(m=>m.action==='late_ack'&&m.id==='v1')",'o fim entra na conversa que pediu, é falado e confirmado');
 await run(end);await wait(300);await ok("NX.data.directChats.find(c=>c.id==="+JSON.stringify(chat)+").messages.filter(m=>m.text.includes('limite grátis')).length===1",'repetido pelo Android, não duplica');
 await ok("R.sent.some(m=>m.action==='late_sync')",'ao abrir, a tela pede o que terminou enquanto estava fechada');

 // 10. Never over the 3D symbol, in landscape tablet sizes; contrast of every line.
 for(const [w,h] of [[1280,800],[1920,1200],[1024,768],[800,1280]]){
  await size(w,h);await boot('single','visual');await run("R.caso='q3'");await typed('mande o resumo para o grupo');await until(visible+"&&"+txt('.np-st')+"==='Aguardando você'",w+'×'+h+': card visível');await wait(300);
  const hit=await run("(()=>{const a=document.querySelector('#planetWrap').getBoundingClientRect(),b=document.querySelector('#nxProg').getBoundingClientRect();return a.width>0&&b.left<a.right&&b.right>a.left&&b.top<a.bottom&&b.bottom>a.top})()");
  await ok(!hit,w+'×'+h+': o card não cobre o símbolo');await shot('tela-'+w+'x'+h);
  await run("document.querySelector('#askNo').click()");await wait(200);
 }
 await size(1280,800);
 const low=await run(`(()=>{const L=c=>{const m=c.match(/\\d+(\\.\\d+)?/g).map(Number),f=x=>{x/=255;return x<=.03928?x/12.92:((x+.055)/1.055)**2.4};return .2126*f(m[0])+.7152*f(m[1])+.0722*f(m[2])},bg=L('rgb(21,29,42)'),out=[];for(const s of ['.np-st','.np-n','.np-t','.np-e','.np-m','.np-r','.np-x']){const c=getComputedStyle(document.querySelector('#nxProg '+s)).color,l=L(c),r=(Math.max(l,bg)+.05)/(Math.min(l,bg)+.05);if(r<4.5)out.push(s+' '+r.toFixed(2))}return out})()`);
 await ok(low.length===0,'contraste de todas as linhas acima de 4,5:1 '+low.join(' '));
 await ok("document.querySelector('#nxProg').getAttribute('aria-label')==='Andamento da tarefa'&&document.querySelector('#nxProg .np-st').getAttribute('role')==='status'&&document.querySelector('#nxProg .np-x').getAttribute('aria-label')==='Cancelar a tarefa'",'TalkBack: região com nome, estado anunciado e botão com nome');
 const anim=await run("[...document.styleSheets].flatMap(s=>{try{return[...s.cssRules]}catch(_){return[]}}).filter(r=>r.cssText.includes('nx-prog')||r.cssText.includes('npPulse')).map(r=>r.cssText).join(' ')");
 await ok(!/transition:[^;]*(top|left|width|height|margin)/.test(anim)&&/@keyframes npPulse \{[^}]*opacity[^}]*\}/.test(anim.replace(/\s+/g,' '))&&!/@keyframes npPulse[^@]*(width|height|top|left)/.test(anim),'só transform e opacity se movem');
 await ok(!errors.length,'sem erros de página '+errors.join(' | '));console.log('PROGRESSO_OK '+count);
}catch(e){console.error(e.message);code=1}finally{proc.kill();await wait(300);try{rmSync(profile,{recursive:true,force:true});rmSync(jv,{recursive:true,force:true})}catch{}}
process.exit(code);
