// FOM INTERRUPT and the sounds: her name, or a touch, over the answer, in the three modes; and the settings of the sounds.
import { spawn, spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync, mkdirSync, writeFileSync } from 'node:fs';
import { resolve } from 'node:path';import { tmpdir } from 'node:os';import { pathToFileURL } from 'node:url';
const wait=ms=>new Promise(r=>setTimeout(r,ms)),chrome=['google-chrome','chromium','chromium-browser'].find(c=>spawnSync('which',[c]).status===0),profile=mkdtempSync(tmpdir()+'/corta-'),port=+(process.env.QA_PORT||9267);
const proc=spawn(chrome,['--headless=new','--no-sandbox','--disable-dev-shm-usage','--use-angle=swiftshader','--enable-unsafe-swiftshader','--remote-debugging-port='+port,'--user-data-dir='+profile,'about:blank'],{stdio:'ignore'});let code=0,count=0;
const ROBOT=`(()=>{const ch=new MessageChannel(),R=window.R={sent:[],runs:[],says:[],hear:[],dropAck:0,mute:false,slow:40,talkMs:60,answer:t=>'Resposta para '+t,late:0,starts:0};
const emit=(type,payload,turn)=>ch.port1.postMessage(JSON.stringify(turn?{type,payload,turn}:{type,payload}));R.emit=emit;let live=0,speaking=0,job=null;
const say=(t)=>{R.says.push(t);const n=++speaking;emit('speak_start','');setTimeout(()=>{if(n===speaking)emit('speak_done','')},R.talkMs)};
const reply=(m,ok=true,text)=>{const out={request_id:m.request_id,ok,text:text||R.answer(m.text),provider:'NEXUS',model:''};R.last=out;emit('agent_reply',out);if(m.voice&&!R.noTts)say(out.text)};R.reply=reply;
ch.port1.onmessage=e=>{const m=JSON.parse(e.data);R.sent.push(m);
 if(m.action==='voice_start'){R.starts++;live=m.turn;R.turn=m.turn;speaking++;const h=m.mode==='wake'?R.wake&&R.wake.shift():R.hear.shift(),t=m.turn,on=(f,ms)=>setTimeout(()=>{if(live===t)f()},ms);
  on(()=>emit('voice_start',{mode:m.mode,sid:t},t),5);if(!h)return;
  if(h.err)return on(()=>{live=0;emit('voice_error',h.err,t)},15);if(h.quiet)return on(()=>{live=0;emit('voice_silence','Não ouvi nada.',t)},h.quiet);
  if(m.mode==='wake')on(()=>emit('voice_awake','',t),8);on(()=>emit('voice_level',{v:70},t),10);on(()=>emit('voice_partial',{text:h.say.slice(0,9),sid:t},t),14);if(h.hold)return;
  on(()=>emit('voice_processing','',t),22);if(h.stall)return;R.finish=()=>{};on(()=>{live=0;emit('voice_result',{text:h.say,raw:h.say,sid:t,engine:'Android',conf:88,changes:[],alts:[],doubt:false,doubts:[],mode:m.mode},t)},34)}
 else if(m.action==='voice_finish'){const t=live;setTimeout(()=>{if(live===t&&t){live=0;emit('voice_result',{text:'fala concluída no toque',raw:'x',sid:t,engine:'Android',conf:88,changes:[],alts:[],doubt:false,doubts:[],mode:'cmd'},t)}},15)}
 else if(m.action==='voice_stop'){const t=live;live=0;if(!m.quiet)emit('voice_stop','',t)}
 else if(m.action==='agent_run'){speaking++;if(R.mute)return;if(R.dropAck>0){R.dropAck--;return}if(m.request_id===R.id){emit('agent_ack',m.request_id);return}R.id=m.request_id;R.runs.push(m);emit('agent_ack',m.request_id);emit('agent_step','Pensando…');if(R.did)emit('agent_step','Abrindo o YouTube');if(R.freeze)return;
  if(R.loseReply){R.loseReply=false;R.last={request_id:m.request_id,ok:true,text:'Resposta recuperada',provider:'NEXUS',model:''};return}
  job=setTimeout(()=>{emit('agent_partial',{request_id:m.request_id,text:'Resp'});reply(m,!R.down,R.down)},R.slow)}
 else if(m.action==='agent_sync'){if(R.last&&R.last.request_id===m.request_id)emit('agent_reply',R.last)}
 else if(m.action==='agent_stop'){clearTimeout(job);speaking++;emit('speak_done','');const id=R.id;if(R.late)setTimeout(()=>{emit('agent_partial',{request_id:id,text:'resposta velha'});emit('agent_reply',{request_id:id,ok:true,text:'resposta velha',provider:'NEXUS'})},R.late)}
 else if(m.action==='speak_stop'){speaking++;emit('speak_done','')}
 else if(m.action==='speak')say(m.text)};
window.postMessage('NEXUS_CONNECT','*',[ch.port2])})()`;
try{
 let tab;for(let i=0;i<600&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
 const socket=new WebSocket(tab.webSocketDebuggerUrl);await new Promise((r,j)=>{socket.onopen=r;socket.onerror=j});let id=0;const pending=new Map(),errors=[];
 socket.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){const c=pending.get(m.id);pending.delete(m.id);m.error?c[1](Error(m.error.message)):c[0](m.result)}else if(m.method==='Runtime.exceptionThrown')errors.push(m.params.exceptionDetails.exception?.description)};
 const send=(method,params={})=>new Promise((r,j)=>{pending.set(++id,[r,j]);socket.send(JSON.stringify({id,method,params}))});
 const run=async x=>{const o=await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true});if(o.exceptionDetails)throw Error(o.exceptionDetails.exception?.description);return o.result.value};
 const ok=async(x,m)=>{if(!(typeof x==='string'?await run(x):x))throw Error('FAIL '+m+' · '+await run("NXtalk.state+' · '+NXtalk.trail.slice(-14).join(' ')+' · '+document.querySelector('#caption').textContent"));count++;console.log('PASS',m)},until=async(x,m,n=90)=>{for(let i=0;i<n;i++){if(await run(x)){count++;return console.log('PASS',m)}await wait(60)}await ok(false,m)};
 const mic="document.querySelector('#cmdMic').click()",sq="document.querySelector('#cmdSend').click()",label=t=>`document.querySelector('#cmdSend').getAttribute('aria-label')==='${t}'`;
 await send('Runtime.enable');await send('Page.enable');await send('Emulation.setDeviceMetricsOverride',{width:1280,height:800,deviceScaleFactor:1,mobile:false});
 const boot=async(mode='single')=>{await send('Page.navigate',{url:pathToFileURL(resolve('app/src/main/assets/index.html')).href});await wait(400);for(let i=0;i<100&&!await run("!!window.NXvoice&&!!window.NXtalk&&document.readyState==='complete'");i++)await wait(100);await run(`localStorage.clear();localStorage.setItem('nexus-wake','${mode==='name'?'on':'off'}');localStorage.setItem('nx-voice','${mode==='cont'?'cont':'single'}')`);await run(ROBOT);await wait(150);if(mode==='name')await run("R.emit('status',{home:true,perms:{mic:true},voice:true,model:'t',android:'13'});NXvoice.cfg={wake:{ready:true,modelo:true},words:[],mine:[],learned:{},log:[],review:'auto'}")};
 const shot=async n=>{mkdirSync('qa-results',{recursive:true});writeFileSync('qa-results/voz-'+n+'.png',Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'))};

 for(const mode of['single','cont','name']){
  await boot(mode);await run("R.talkMs=6000;R.answer=()=>'Resposta bem comprida que não acaba logo.'");
  if(mode==='name')await run("R.wake=[{say:'Oni, relatório de vendas'}];R.emit('resumed','')");else await run("R.hear.push({say:'relatório de vendas'})"),await run(mic);
  await until("NX.speaking&&R.runs.length===1",mode+': respondendo em voz alta');const st=await run("R.starts");await run("R.hear.push({say:'e amanhã'});R.emit('speak_cut','nome')");
  await until("R.starts===${st}+1".replace('${st}',st),mode+': nome por cima da resposta reabre o microfone');await until("R.runs.length===2&&R.runs[1].text.toLowerCase()==='e amanhã'",mode+': o novo pedido segue');await ok("R.runs[1].history.length>=2&&R.runs[1].history.some(h=>h.text.includes('comprida'))",mode+': com o contexto da conversa');}
 // the name while the answer is still being written
 await boot('cont');await run("R.freeze=true;R.hear.push({say:'conte uma história'})");await run(mic);await until("R.runs.length===1&&!!NX.pending",'resposta ainda sendo escrita');await run("R.emit('agent_partial',{request_id:R.id,text:'Era uma vez'});R.emit('speak_start','')");await wait(100);await run("R.freeze=false;R.late=200;R.hear.push({say:'na verdade, que horas são'});R.emit('speak_cut','nome')");
 await until("R.sent.some(m=>m.action==='agent_stop')",'o resto da resposta é cancelado');await until("R.runs.length===2&&R.runs[1].text.includes('que horas')",'e o pedido novo entra');await wait(500);await ok("!document.body.textContent.includes('resposta velha')",'nada da resposta antiga aparece');
 // a touch while she speaks, in the mode of one command
 await boot('single');await run("R.talkMs=6000;R.hear.push({say:'leia a lista'})");await run(mic);await until("NX.speaking",'falando');const n=await run('R.starts');await run(mic);await until("R.starts==="+(n+1),'um toque no microfone interrompe e volta a ouvir');await ok("R.sent.some(m=>m.action==='speak_stop'&&!m.end)",'a fala para na hora');
 // the end of the talk is told apart from a pause of the microphone
 await boot('cont');await run(mic);await until("NX.listening",'conversa aberta');await run("document.querySelector('#talkEnd').click()");await until("R.sent.some(m=>m.action==='voice_stop'&&m.end===true)",'encerrar a conversa avisa que é o fim');
 // settings
 await run(`NXvoice.cfg={wake:{ready:true,modelo:true},cut:true,words:[],mine:[],learned:{},log:[],review:'auto',sons:{on:true,nivel:'equilibrado',volume:60,ready:11,list:[{id:'OPEN',name:'Microfone ligado',on:true},{id:'FAIL',name:'Algo falhou',on:false}]}};NX.showView('settings')`);await wait(1400);
 await run("[...document.querySelectorAll('#sBox button')][0].click();document.querySelector('.sons-vol').value=30;document.querySelector('.sons-vol').onchange();document.querySelector('#sBox select').value='completo';document.querySelector('#sBox select').onchange();document.querySelectorAll('#sList button')[3].click()");await wait(200);
 await ok("(()=>{const s=R.sent.filter(m=>m.action==='sound_set').map(m=>m.key+'='+m.value).join();return s==='on=false,volume=30,nivel=completo,um=FAIL'&&R.sent.some(m=>m.action==='sound_try')})()",'sons: ligar, volume, quantidade e som por som');await ok("document.querySelector('#vEngine').textContent.includes('Interromper dizendo')",'interrupção pelo nome tem o próprio ajuste');await run("[...document.querySelectorAll('#sBox button')].slice(-2).forEach(b=>b.click())");await wait(150);await ok("R.sent.some(m=>m.action==='sound_try'&&m.id==='INICIO')&&R.sent.some(m=>m.action==='sound_set'&&m.key==='abertura'&&m.value===false)",'som de abertura: ouvir e desligar');await run("document.querySelector('#sBox').scrollIntoView()");await shot('sons');
 await ok(!errors.length,'sem erros de página '+errors.join(' | '));console.log('INTERRUPCAO_OK '+count);
}catch(e){console.error(e.message);code=1}finally{proc.kill();await wait(300);try{rmSync(profile,{recursive:true,force:true})}catch{}}
process.exit(code);
