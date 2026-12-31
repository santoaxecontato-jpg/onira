// The neural net on Chromium, with real fingers: zoom, pan, select, names without overlap, kinds and marks, decorative stars
// without touch, the way back home from anywhere, and the cost on the card. Data: invented companies only.
// QA_PORT=9351 node qa/onira/sinapses.mjs   ·   QA_SHOTS=<dir> saves the screens as smart-sinapses-*.png
import { spawn, spawnSync } from 'node:child_process';
import { writeFileSync, mkdirSync, mkdtempSync, rmSync } from 'node:fs';
import { resolve } from 'node:path';import { tmpdir } from 'node:os';import { pathToFileURL } from 'node:url';
const wait=ms=>new Promise(r=>setTimeout(r,ms)),chrome=['google-chrome','chromium','chromium-browser'].find(c=>spawnSync('which',[c]).status===0),profile=mkdtempSync(tmpdir()+'/sinapses-'),port=+(process.env.QA_PORT||9351);
const proc=spawn(chrome,['--headless=new','--no-sandbox','--disable-dev-shm-usage','--use-angle=swiftshader','--enable-unsafe-swiftshader','--remote-debugging-port='+port,'--user-data-dir='+profile,'about:blank'],{stdio:'ignore'});let code=0;
const SHOTS=process.env.QA_SHOTS||'qa-results';
try{
 let tab;for(let i=0;i<600&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
 const socket=new WebSocket(tab.webSocketDebuggerUrl);await new Promise((r,j)=>{socket.onopen=r;socket.onerror=j});let id=0;const pending=new Map(),errors=[];
 socket.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){const c=pending.get(m.id);pending.delete(m.id);m.error?c[1](Error(m.error.message)):c[0](m.result)}else if(m.method==='Runtime.exceptionThrown')errors.push(m.params.exceptionDetails.exception?.description)};
 const send=(method,params={})=>new Promise((r,j)=>{pending.set(++id,[r,j]);socket.send(JSON.stringify({id,method,params}))});
 const run=async x=>{const o=await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true});if(o.exceptionDetails)throw Error(o.exceptionDetails.exception?.description);return o.result.value};
 const ok=(c,m)=>{if(!c)throw Error('FAIL '+m);console.log('PASS',m)},until=async(x,m,n=80)=>{for(let i=0;i<n;i++){if(await run(x))return console.log('PASS',m);await wait(100)}throw Error('FAIL '+m)};
 mkdirSync(SHOTS,{recursive:true});const shot=async n=>writeFileSync(SHOTS+'/smart-sinapses-'+n+'.png',Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'));
 await send('Runtime.enable');await send('Page.enable');await send('Emulation.setDeviceMetricsOverride',{width:1280,height:800,deviceScaleFactor:1,mobile:false});await send('Emulation.setTouchEmulationEnabled',{enabled:true,maxTouchPoints:5});
 await send('Page.navigate',{url:pathToFileURL(resolve('app/src/main/assets/index.html')).href});await wait(600);
 await until("!!window.NXenergy&&document.querySelector('#planet').classList.contains('globe-ready')&&document.readyState==='complete'",'cena pronta',200);ok(await run("NXScene.stats().engine==='onira'"),'cena ONIRA ativa');
 await run("(()=>{localStorage.setItem('nexus-wake','off');const ch=new MessageChannel();window.sent=[];window.native=(type,payload)=>ch.port1.postMessage(JSON.stringify({type,payload}));ch.port1.onmessage=e=>sent.push(JSON.parse(e.data));window.postMessage('NEXUS_CONNECT','*',[ch.port2])})()");await wait(300);
 // invented data, enough to fill every group
 await run(`(()=>{native('running',{granted:true,apps:[{package:'com.exemplo.musica',label:'Música Exemplo',category:'música',system:false,last:Date.now(),minutes:12},{package:'com.exemplo.notas',label:'Notas Rápidas',system:false,last:Date.now()},{package:'com.exemplo.mapa',label:'Mapa Exemplo',system:true,last:Date.now()}]});
  native('ai_list',{providers:[{id:'gemini',name:'Gemini',ready:true,on:true},{id:'groq',name:'Groq',ready:true,on:true},{id:'mistral',name:'Mistral',ready:true,on:true}],caps:[],lat:{}});
  native('sched',{items:[{id:'1',time:'07:30',text:'Resumo do dia',enabled:true},{id:'2',time:'18:00',text:'Fechar caixa da Padaria Aurora',enabled:true},{id:'3',time:'09:00',text:'Conferir estoque da Loja Horizonte',enabled:false}],results:[]})})()`);
 await wait(900);
 const cats={project:'#8cc4ff',ai:'#ff6b57',auto:'#c2b6ff',time:'#f7c76a',app:'#b9c6d6',alert:'#ff9f9f',info:'#65d9ad',cmd:'#5ee0c1'};
 const C=await run('NXScene.core()'),fingers=async(from,to,n=10,at=C)=>{const P=d=>[{x:at.x-d,y:at.y,id:1},{x:at.x+d,y:at.y,id:2}];await send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:P(from)});for(let i=1;i<=n;i++){await send('Input.dispatchTouchEvent',{type:'touchMove',touchPoints:P(from+(to-from)*i/n)});await wait(24)}await send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]})};
 const tap=async(x,y)=>{await send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[{x,y,id:1}]});await wait(40);await send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]});await wait(400)};
 const drag=async(x,y,dx,dy,n=10)=>{await send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[{x,y,id:1}]});for(let i=1;i<=n;i++){await send('Input.dispatchTouchEvent',{type:'touchMove',touchPoints:[{x:x+dx*i/n,y:y+dy*i/n,id:1}]});await wait(24)}await send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]})};
 const closeCards=()=>run("document.querySelectorAll('#nxCards footer .btn:last-child').forEach(b=>b.click())");
 const cam=()=>run('NXScene.camera');
 await shot('home');

 // ---- 2. every interactive star: name, kind, mark, state, action, accessible text; colours of the groups kept ----
 const inv=await run(`(()=>{const K=NXScene.kinds.map(k=>k[0]);return NXenergy.points.map(p=>{const d=NXScene.describe(p);return{key:p.key,cat:p.cat,c:p.c,name:d.name,kind:d.kind,ok:K.includes(d.kind),group:d.group,state:d.state,action:d.action,text:d.text,glyph:!!NXScene.glyph[d.kind]}})})()`);
 ok(inv.length>=15,'inventário: '+inv.length+' estrelas interativas com dados inventados');
 ok(inv.every(s=>s.name&&s.ok&&s.group&&s.state&&/^Toque para /.test(s.action)&&s.glyph&&s.text.includes(s.name)),'cada estrela interativa tem nome, categoria, marca, estado, ação e descrição');
 ok(inv.every(s=>'#'+s.c.map(x=>x.toString(16).padStart(2,'0')).join('')===cats[s.cat]),'as cores de cada grupo continuam as de antes');
 ok(await run("NXScene.kinds.length===10&&new Set(NXScene.kinds.map(k=>NXScene.glyph[k[0]])).size===10"),'dez categorias, cada uma com marca própria');
 {const k=await run(`(()=>{const f=(cat,key,label)=>NXScene.kindOf({cat,key:cat+':'+key,label});return[f('cmd','x','Abrir loja'),f('project','p1','Loja Horizonte'),f('ai','gemini','Gemini'),f('ai','mistral','Mistral'),f('ai','agora','ONI trabalhando'),f('ai','m9','Claude · Loja Horizonte'),f('ai','x5','Imagem: vitrine'),f('auto','n8n','Agente'),f('time','s1','07:30'),f('app','pfinancas','Finanças'),f('app','com.x','App'),f('app','uso','Apps em uso'),f('alert','tela','Controle de tela'),NXScene.kindOf({cat:'ai',key:'ai:z',kind:'skill'}),NXScene.kindOf({cat:'info',key:'info:q',kind:'memoria'})]})()`);
  ok(JSON.stringify(k)===JSON.stringify(['comando','projeto','modelo','modelo','processo','agente','processo','processo','tarefa','ferramenta','ferramenta','integracao','integracao','skill','memoria']),'categoria certa por origem, e a fonte pode dizer a própria (skill, memória)')}
 // list: the alternative to the net, with every element and its description
 await run("document.querySelector('#oniListBtn').click()");await wait(300);
 {const r=await run("(()=>{const b=[...document.querySelectorAll('#oniItems button')];return{n:b.length,keys:b.map(x=>x.dataset.key),aria:b.every(x=>(x.getAttribute('aria-label')||'').length>20&&x.querySelector('svg')),h:Math.min(...b.map(x=>x.getBoundingClientRect().height))}})()");
  ok(r.n===inv.length&&inv.every(s=>r.keys.includes(s.key)),'a lista mostra todos os '+r.n+' elementos da rede, inclusive os comandos');ok(r.aria,'cada item da lista tem a marca e a descrição acessível');ok(r.h>=44,'itens da lista com 44 px ou mais ('+r.h+')')}
 await shot('lista');await run("document.querySelector('#oniList header button').click()");await wait(200);

 // ---- 1. opening, zoom, pan, select ----
 await fingers(50,150);await until('NXScene.open&&NXScene.openness>.98','abrir a pinça na tela inicial mostra a rede');await wait(700);
 {const b=await run("JSON.stringify({d:getComputedStyle(document.querySelector('#oniNav')).display,b:['oniZoomIn','oniZoomOut','oniCenter','oniBack'].map(i=>{const b=document.getElementById(i),r=b.getBoundingClientRect();return[b.getAttribute('aria-label'),r.width,r.height]})})");
  ok(/"d":"flex"/.test(b)&&JSON.parse(b).b.every(x=>x[0]&&x[1]>=44&&x[2]>=44),'botões aproximar, afastar, centralizar e voltar, com nome e 44 px '+b)}
 ok(await run("document.querySelector('#oniBack').getAttribute('aria-label')==='Voltar à tela inicial'&&document.querySelector('#oniZoomOut').getAttribute('aria-disabled')==='true'"),'na visão geral: afastar desligado, voltar leva à tela inicial');
 await run('NXScene.relayout()');const L0=await run('NXScene.labels()');await shot('visao-geral');
 const F=await run("(()=>{const S=NXring.surface().filter(p=>p.front&&p.key.startsWith('app:')&&p.x>300&&p.x<1000&&p.y>200&&p.y<560);const x=S.reduce((a,p)=>a+p.x,0)/S.length,y=S.reduce((a,p)=>a+p.y,0)/S.length;return{x,y}})()");
 await fingers(60,150,10,F);await wait(300);{const c=await cam();ok(c.z>1.6&&c.locked&&await run('NXScene.open'),'abrir a pinça dentro da rede aproxima ('+c.z.toFixed(2)+'x) e a rede para de girar')}
 await fingers(60,140,10,F);await wait(300);{const c=await cam();ok(c.z>2.5&&c.z<=3.2,'aproxima de novo até o limite ('+c.z.toFixed(2)+'x)')}
 await wait(700);await run('NXScene.relayout()');const L1=await run('NXScene.labels()');await shot('zoom');
 ok(L1.filter(l=>!l.title).length>=L0.filter(l=>!l.title).length&&L1.every(l=>!l.title),'nomes aparecem conforme o zoom ('+L0.length+' na visão geral, '+L1.length+' de perto) e os títulos dos grupos saem');
 // pan: what is under the finger follows it
 {const a=await run("(()=>{const p=NXring.surface().find(p=>p.front&&p.x>200&&p.x<1080&&p.y>120&&p.y<600);return p&&{key:p.key,x:p.x,y:p.y}})()");ok(!!a,'há estrela visível para arrastar');
  await drag(640,400,-140,-60);await wait(250);const b=await run(`NXring.surface().find(p=>p.key===${JSON.stringify(a.key)})`);ok(Math.abs(b.x-a.x+140)<14&&Math.abs(b.y-a.y+60)<14,'arrastar com um dedo desloca a rede junto com o dedo ('+(b.x-a.x).toFixed(0)+', '+(b.y-a.y).toFixed(0)+')');await shot('deslocado')}
 ok(await run("document.querySelector('#oniCenter').getAttribute('aria-disabled')==='false'"),'centralizar fica disponível depois de deslocar');
 await run("document.querySelector('#oniCenter').click()");await until('(()=>{const c=NXScene.camera;return Math.abs(c.x)+Math.abs(c.y)<.5&&c.z>2})()','centralizar volta o meio sem mudar o zoom');
 // closing the fingers from a zoom stops at the overview: the net does not close by accident
 await fingers(190,40,12);await wait(500);{const c=await cam();ok(c.overview&&c.z===1&&await run('NXScene.open'),'pinça de fechar começando com zoom para na visão geral; a rede continua aberta')}
 // a short pinch from the overview gives the net back
 await fingers(170,140);await wait(1400);ok(await run('NXScene.open&&NXScene.openness>.95'),'pinça curta (menos de 42%) na visão geral devolve a rede');
 // select: a touch on a star selects, brings it closer and opens its card
 await wait(500);{const s=await run("(()=>{const c=NXScene.core();return NXring.surface().filter(p=>p.front&&p.key.startsWith('ai:')&&p.x>120&&p.x<1160&&p.y>100&&p.y<600).map(p=>({key:p.key,x:p.x,y:p.y}))[0]})()");ok(!!s,'há uma IA visível para tocar');
  await tap(s.x,s.y);const c=await cam();ok(c.selected===s.key&&c.z>=1.8,'tocar na estrela seleciona e aproxima ('+c.z.toFixed(2)+'x)');
  ok(await run("document.querySelector('#nxCards').textContent.includes('Inteligência artificial')"),'e expande o card dela');await wait(900);
  const p=await run(`NXring.surface().find(p=>p.key===${JSON.stringify(s.key)})`),core=await run('NXScene.core()');ok(p.x>40&&p.x<1240&&p.y>60&&p.y<640&&Math.hypot(p.x-core.x,p.y-core.y)>50,'a selecionada fica na tela e fora do símbolo ('+Math.round(p.x)+', '+Math.round(p.y)+')');
  ok((await run('NXScene.labels()')).some(l=>l.key===s.key),'o nome da selecionada sempre aparece');
  ok(await run("document.querySelector('#oniSel').textContent.startsWith('Selecionado: ')"),'leitor de tela ouve o que foi selecionado');
  ok(await run("document.querySelector('#oniBack').getAttribute('aria-label')==='Voltar à visão geral'"),'com seleção, voltar leva à visão geral');await shot('selecionado');await closeCards();await wait(500)}
 // the name is a touch target too, 44 px tall
 {const l=await run("NXScene.labels().find(l=>!l.title&&l.rect[0]>80&&l.rect[2]<1200&&l.rect[1]>70&&l.rect[3]<640)");if(l){const n=await run('sent.length');await tap((l.rect[0]+l.rect[2])/2,(l.rect[1]+l.rect[3])/2+19);ok((await cam()).selected===l.key,'tocar no nome (até 22 px acima ou abaixo do meio) seleciona a estrela');await closeCards();await wait(400)}else ok(false,'há um nome visível para tocar')}
 // ---- never trapped: back goes to the overview, then home ----
 await run("document.querySelector('#oniBack').click()");await until('NXScene.camera.overview&&NXScene.camera.z===1&&NXScene.open','voltar: da seleção para a visão geral, rede aberta');
 await run("document.querySelector('#oniBack').click()");await until('!NXScene.open&&NXScene.openness<.02','voltar de novo: tela inicial');
 // keyboard: the same way back
 await run("NXScene.setOpen(true)");await wait(1200);await run("(()=>{const w=document.querySelector('#planetWrap');w.focus();for(const k of['+','+','ArrowRight'])w.dispatchEvent(new KeyboardEvent('keydown',{key:k,bubbles:true}))})()");await wait(600);{const c=await cam();ok(c.z>1.5&&c.x<-40,'teclado: mais aproxima e setas deslocam')}
 await run("document.querySelector('#planetWrap').dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',bubbles:true}))");await until('NXScene.camera.overview&&NXScene.open','Escape volta à visão geral');
 await run("document.querySelector('#planetWrap').dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',bubbles:true}))");await until('!NXScene.open','Escape de novo volta à tela inicial');
 // mouse wheel: a turn that started zoomed in stops at the overview, a new one closes
 await run("NXScene.setOpen(true)");await wait(1200);
 const wheel=async(dy,n)=>{for(let i=0;i<n;i++){await send('Input.dispatchMouseEvent',{type:'mouseWheel',x:640,y:360,deltaX:0,deltaY:dy});await wait(40)}};
 await wheel(-100,3);await wait(200);ok((await cam()).z>1.9,'roda para cima aproxima');await wheel(100,12);await wait(300);ok((await cam()).overview&&await run('NXScene.open'),'roda para baixo afasta e para na visão geral');
 await wait(500);await wheel(100,1);await until('!NXScene.open','uma nova volta da roda na visão geral fecha a rede');
 // closing the fingers from the overview: back home, as before
 await fingers(50,150);await until('NXScene.openness>.98','abre de novo');await wait(600);await fingers(170,50);await until('!NXScene.open&&NXScene.openness<.02','pinça de fechar na visão geral volta à tela inicial');

 // ---- 2. names: no overlap, inside the screen, away from the interface, AA contrast ----
 await fingers(50,150);await until('NXScene.openness>.98','rede aberta para medir os nomes');await wait(800);
 const rects=await run("['.topbar','#oniTools','#cmd','#nxOrb'].map(q=>{const r=document.querySelector(q).getBoundingClientRect();return[r.left,r.top,r.right,r.bottom]})");
 const meet=(a,b)=>a[0]<b[2]&&b[0]<a[2]&&a[1]<b[3]&&b[1]<a[3];
 // labels and stars read in the same instant: at the overview the net keeps turning
 const clean=async name=>{const{L,stars}=await run("(()=>{NXScene.relayout();return{L:NXScene.labels(),stars:NXring.surface().filter(p=>p.front).map(p=>({key:p.key,r:[p.x-9,p.y-9,p.x+9,p.y+9]}))}})()");let bad=0;
  for(let i=0;i<L.length;i++){const a=L[i].rect;if(a[0]<0||a[2]>1280||a[1]<0||a[3]>800)bad++;for(let j=i+1;j<L.length;j++)if(meet(a,L[j].rect))bad++;if(rects.some(r=>meet(r,a)))bad++;if(stars.some(s=>s.key!==L[i].key&&meet(s.r,a)))bad++}
  ok(L.length>0&&bad===0,name+': '+L.length+' nomes sem sobreposição entre si, com estrelas ou com a interface');return L};
 await clean('visão geral');for(const z of[1.5,2.2,3.2]){await run(`(()=>{NXScene.overview();const F=${JSON.stringify(F)};let n=0;while(NXScene.camera.z<${z}-.01&&n++<9)NXScene.zoomIn(F)})()`);await wait(1000);await clean('zoom '+(await cam()).z.toFixed(2)+'x perto dos aplicativos')}
 await run('NXScene.overview()');await wait(900);
 {const k=await run(`(()=>{const I=NXScene.ink,lum=c=>{const f=v=>{v/=255;return v<=.03928?v/12.92:Math.pow((v+.055)/1.055,2.4)};return .2126*f(c[0])+.7152*f(c[1])+.0722*f(c[2])},hex=h=>[1,3,5].map(i=>parseInt(h.slice(i,i+2),16)),
   worst=I.plate.map(x=>x*I.plateAlpha+255*(1-I.plateAlpha)),ratio=(a,b)=>{const x=lum(a),y=lum(b);return(Math.max(x,y)+.05)/(Math.min(x,y)+.05)};
   return{text:ratio(I.text,worst),marks:Math.min(...NXenergy.points.map(p=>ratio(p.c,worst)))}})()`);
  ok(k.text>=4.5,'contraste do nome no pior fundo possível: '+k.text.toFixed(1)+':1 (AA pede 4,5)');ok(k.marks>=3,'contraste da marca colorida no pior fundo: '+k.marks.toFixed(1)+':1 (pede 3)')}
 // every interactive star: when selected, its name shows; its touch target is 44 px
 {const keys=await run("NXring.surface().map(p=>p.key)");let named=0,hit=0;const miss=[],bad=[];
  for(const k of keys){await run(`NXScene.select(${JSON.stringify(k)})`);await wait(300);for(let i=0;i<40&&await run('NXScene.camera.moving');i++)await wait(100);await wait(150);await run('NXScene.relayout()');
   // at 21 px in four directions the touch is this star, unless another star is even closer to that point
   const r=await run(`(()=>{const p=NXring.surface().find(p=>p.key===${JSON.stringify(k)});return{shown:NXScene.labels().some(l=>l.key===${JSON.stringify(k)}),hit:[[21,0],[-21,0],[0,21],[0,-21]].every(([dx,dy])=>{const Q={x:p.x+dx,y:p.y+dy},h=NXScene.hit(Q.x,Q.y);return!!h&&(h.key===p.key||Math.hypot(h.x-Q.x,h.y-Q.y)<=Math.hypot(p.x-Q.x,p.y-Q.y)+.5)})}})()`);
   if(r.shown)named++;else miss.push(k);if(r.hit)hit++;else bad.push(k)}
  ok(named===keys.length,'todas as '+keys.length+' estrelas interativas mostram o nome quando selecionadas'+(miss.length?' (faltou '+miss.join(', ')+')':''));ok(hit===keys.length,'cada estrela aceita o toque a 21 px do centro (alvo de 44 px)'+(bad.length?' (falhou '+bad.join(', ')+')':''))}
 await run('NXScene.overview()');await wait(900);

 // ---- decorative stars: different, and no touch ----
 ok(await run("NXring.surface().length===NXenergy.points.length"),'só as estrelas interativas entram no toque; poeira e céu não estão na lista');
 {const d=await run("(()=>{const S=NXring.surface(),L=NXScene.labels(),c=NXScene.core();return NXScene._lab.dust(600).filter(p=>p.front&&p.x>140&&p.x<1140&&p.y>110&&p.y<600&&S.every(s=>Math.hypot(s.x-p.x,s.y-p.y)>48)&&L.every(l=>p.x<l.rect[0]-30||p.x>l.rect[2]+30||p.y<l.rect[1]-30||p.y>l.rect[3]+30)&&Math.hypot(p.x-c.x,p.y-c.y)>60).slice(0,5)})()");
  ok(d.length>=3,'há poeira decorativa longe das estrelas para tocar');const n=await run('sent.length'),c0=await cam();for(const p of d)await tap(p.x,p.y);
  ok(await run("!document.querySelector('#nxCards .nx-float')")&&(await cam()).selected===null&&!(await run(`sent.slice(${n}).some(m=>/run|sched|open/.test(m.action))`)),'tocar na poeira decorativa não seleciona, não abre e não inicia nada')}

 // ---- 3. cost on the card: zoom and pan only change numbers ----
 {await run('NXScene.zoomIn()');await wait(800);const a=await run('NXScene._lab.cost().uploads');
  for(let i=0;i<3;i++){await drag(640,380,-120,40);await drag(520,420,120,-40)}await fingers(80,140,8);await fingers(140,80,8);await run('NXScene.zoomIn();NXScene.center()');await wait(900);
  const b=await run('NXScene._lab.cost().uploads');ok(b-a<=1,'zoom, deslocamento e nomes não reenviam nada à placa ('+(b-a)+' envios em 8 gestos)')}
 {await run("NXScene.setMode('high');NXScene.overview()");await wait(4200);const p=await run('NXScene._lab.pace');ok(p===2,'rede aberta e parada (3 s sem dedo) desenha um quadro sim, um não: 30 por segundo (divisor '+p+')');
  await drag(640,380,-30,0,4);ok(await run('NXScene._lab.pace')===1,'com o dedo volta a desenhar todos os quadros');await run("NXScene.setMode('auto')")}
 {await run('NXScene.bench(true)');await drag(640,380,-200,0,20);await run('NXScene.zoomIn()');await drag(500,380,200,0,20);const b=await run('NXScene.bench()');const js=b.map(x=>x[1]).sort((x,y)=>x-y);const mid=js[js.length>>1]||0;
  ok(b.length>5&&mid<1.5,'JavaScript por quadro ao explorar: mediana '+mid.toFixed(2)+' ms (limite 1,5)')}

 // ---- reduced motion: no animation, same way back ----
 await run("NXScene.overview();NXScene.setOpen(false)");await wait(1200);
 await send('Emulation.setEmulatedMedia',{features:[{name:'prefers-reduced-motion',value:'reduce'}]});await wait(600);
 await run('NXScene.setOpen(true)');await wait(400);await run('NXScene.zoomIn()');await wait(250);{const c=await cam();ok(Math.abs(c.zNow-c.z)<.01&&c.z>1.2,'movimento reduzido: o zoom vai direto, sem animação')}
 await run("document.querySelector('#oniBack').click();document.querySelector('#oniBack').click()");await until('!NXScene.open&&NXScene.openness<.02','movimento reduzido: voltar duas vezes chega à tela inicial');
 await send('Emulation.setEmulatedMedia',{features:[{name:'prefers-reduced-motion',value:'no-preference'}]});
 // ---- new functions as command stars: in the net, in the list, and a touch opens them ----
 await run("NXScene.setOpen(false);NX.showView('universe');NXenergy.sync()");await wait(800);
 ok(await run("['Buscar concorrentes','Ações recomendadas','Academia','Catálogo de ferramentas'].every(n=>NXenergy.points.some(p=>p.cat==='cmd'&&p.label===n&&NXScene.describe(p).kind==='comando'))"),'funções novas são estrelas de comando na rede');
 await run('NXScene.setOpen(true)');await until("NXScene.openness>.98&&NXring.surface().some(p=>p.key==='cmd:fn-rivais')",'"Buscar concorrentes" está na rede aberta');
 const item=n=>run(`(()=>{document.querySelector('#oniListBtn').getAttribute('aria-expanded')==='true'||document.querySelector('#oniListBtn').click();const b=[...document.querySelectorAll('#oniItems button')].find(b=>b.querySelector('span')?.textContent===${JSON.stringify(n)});if(!b)return false;b.click();return true})()`);
 {const before=await run('sent.length');ok(await item('Buscar concorrentes'),'"Buscar concorrentes" está na lista alternativa');await wait(600);
  ok(await run("NX.view==='business'"),'tocar abre a tela da empresa');ok(await run(`(()=>{const l=sent.slice(${before}).map(m=>m.action);return l.includes('biz_open')&&!l.includes('biz_rivals')&&!l.includes('agent_run')})()`),'só abre: nenhuma busca começa sozinha');
  await run(`native('biz_panel',{empresas:[{id:'e',nome:'Padaria Aurora'}],empresa:'e',nome:'Padaria Aurora',cadastro:50,cartoes:[],perguntas:[],perfil:[]})`);await wait(600);
  ok(await run("(()=>{const h=document.querySelector('#businessView .rv h3'),b=h&&h.parentElement.querySelector('.row button.p'),r=h&&h.getBoundingClientRect();return!!b&&b.textContent==='Buscar concorrentes'&&r.top>=0&&r.top<innerHeight})()"),'a parte de concorrentes aparece na tela, com o botão de buscar')}
 await run("NX.showView('universe')");await wait(600);await item('Ações recomendadas');await wait(500);ok(await run("NX.view==='dashboard'"),'"Ações recomendadas" abre o Painel');
 await run("NX.showView('universe')");await wait(600);await item('Academia');await wait(600);ok(await run("document.querySelector('#nxCards').textContent.includes('analise o caixa')"),'"Academia" abre o cartão com exemplos');await run("[...document.querySelectorAll('#nxCards button')].find(b=>b.textContent.trim()==='Ligar').click()");await wait(300);ok(await run("sent.some(m=>m.action==='agent_run'&&JSON.stringify(m).includes('ligue a academia'))"),'o botão Ligar executa o comando Academia');
 ok(errors.length===0,'nenhum erro na página'+(errors.length?': '+errors.join(' | '):''));
}catch(e){console.log(e.message);code=1}finally{proc.kill('SIGKILL');await wait(300);try{rmSync(profile,{recursive:true,force:true})}catch{}}
process.exit(code);
