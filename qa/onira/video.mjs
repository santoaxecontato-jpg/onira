// The built-in player on Chromium, with the same Content-Security-Policy of the app and a local server in the place of the tablet. Makes its own test videos with ffmpeg.
import { spawn, spawnSync } from 'node:child_process';
import { writeFileSync, readFileSync, mkdirSync, mkdtempSync, rmSync, existsSync, statSync } from 'node:fs';
import { createServer } from 'node:http';
import { createHash } from 'node:crypto';
import { resolve, extname } from 'node:path';import { tmpdir } from 'node:os';
const wait=ms=>new Promise(r=>setTimeout(r,ms)),chrome=['google-chrome','chromium','chromium-browser'].find(c=>spawnSync('which',[c]).status===0),profile=mkdtempSync(tmpdir()+'/onira-video-'),media=mkdtempSync(tmpdir()+'/onira-midia-'),port=+(process.env.QA_PORT||9251);
const ok=(c,m)=>{if(!c)throw Error('FAIL '+m);console.log('PASS',m)};
const ff=(...a)=>{const r=spawnSync('ffmpeg',['-loglevel','error','-y',...a],{cwd:media});if(r.status)throw Error('ffmpeg: '+r.stderr)};
const src=['-f','lavfi','-i','testsrc2=size=640x360:rate=24:duration=40','-f','lavfi','-i','sine=frequency=440:duration=40'],h264=['-c:v','libx264','-preset','ultrafast','-pix_fmt','yuv420p','-g','48','-c:a','aac','-b:a','64k'];
ff(...src,...h264,'-movflags','+faststart','a.mp4');ff(...src,'-c:v','libvpx','-deadline','realtime','-cpu-used','8','-c:a','libopus','b.webm');ff('-i','a.mp4','-c','copy','-hls_time','4','-hls_playlist_type','vod','hls.m3u8');ff('-i','a.mp4','-vn','-c','copy','som.m4a');
writeFileSync(media+'/a.vtt','WEBVTT\n\n00:00.000 --> 00:39.000\nLegenda de <b>teste</b> <img src=x onerror="window.pwned=1">\n');
writeFileSync(media+'/quebrado.mp4','isto não é um vídeo');
// a stream whose author tries to put code in the name of a subtitle and of an audio track
writeFileSync(media+'/mal.m3u8','#EXTM3U\n#EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="s",NAME="<img src=x onerror=window.pwned=1>",LANGUAGE="pt",DEFAULT=YES,AUTOSELECT=YES,URI="hls.m3u8"\n#EXT-X-STREAM-INF:BANDWIDTH=800000,SUBTITLES="s",RESOLUTION=640x360\nhls.m3u8\n');

const assets=resolve('app/src/main/assets'),java=readFileSync('app/src/main/java/com/aiuniverse/nexus/MainActivity.java','utf8'),csp=java.match(/"Content-Security-Policy", "([^"]+)"/)[1];
const types={'.html':'text/html; charset=utf-8','.js':'application/javascript','.css':'text/css','.mp4':'video/mp4','.webm':'video/webm','.m4a':'audio/mp4','.m3u8':'application/vnd.apple.mpegurl','.ts':'video/mp2t','.vtt':'text/vtt','.txt':'text/plain'};
/* like Videos.serve on the tablet: whole file, or 206 for the part asked */
const answer=(file,range)=>{const all=readFileSync(file),h={'content-type':types[extname(file)]||'application/octet-stream','accept-ranges':'bytes'};const m=/^bytes=(\d*)-(\d*)$/.exec(range||'');
 if(!m)return{status:200,h,body:all};const a=m[1]?+m[1]:Math.max(0,all.length-+m[2]),b=m[1]&&m[2]?Math.min(+m[2],all.length-1):all.length-1;h['content-range']=`bytes ${a}-${b}/${all.length}`;return{status:206,h,body:all.subarray(a,b+1)}};
const server=createServer((q,r)=>{const p=decodeURIComponent(q.url.split('?')[0]),file=p.startsWith('/assets/')?assets+p.slice(7):p.startsWith('/video/')?media+p.slice(6):'';
 if(!file||p.includes('..')||!existsSync(file)||!statSync(file).isFile()){r.writeHead(404);return r.end()}
 const x=answer(file,q.headers.range);if(p.endsWith('index.html'))x.h['content-security-policy']=csp;x.h['content-length']=x.body.length;r.writeHead(x.status,x.h);r.end(x.body)});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const base='http://127.0.0.1:'+server.address().port,LINK='https://video.teste.example/';

const proc=spawn(chrome,['--headless=new','--no-sandbox','--disable-dev-shm-usage','--use-angle=swiftshader','--enable-unsafe-swiftshader','--autoplay-policy=no-user-gesture-required','--mute-audio','--remote-debugging-port='+port,'--user-data-dir='+profile,'about:blank'],{stdio:'ignore'});let code=0;
try{
 let tab;for(let i=0;i<600&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
 const socket=new WebSocket(tab.webSocketDebuggerUrl);await new Promise((r,j)=>{socket.onopen=r;socket.onerror=j});let id=0;const pending=new Map(),errors=[],requests=[];
 socket.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){const c=pending.get(m.id);pending.delete(m.id);m.error?c[1](Error(m.error.message)):c[0](m.result)}
  else if(m.method==='Runtime.exceptionThrown')errors.push(m.params.exceptionDetails.exception?.description||m.params.exceptionDetails.text);
  else if(m.method==='Log.entryAdded'&&/Content Security Policy/i.test(m.params.entry.text))errors.push(m.params.entry.text);
  else if(m.method==='Network.requestWillBeSent')requests.push(m.params.request.url);
  else if(m.method==='Fetch.requestPaused'){const p=m.params,u=new URL(p.request.url),file=media+u.pathname;if(!existsSync(file))return send('Fetch.fulfillRequest',{requestId:p.requestId,responseCode:404});
   const x=answer(file,p.request.headers.Range);x.h['access-control-allow-origin']='*';send('Fetch.fulfillRequest',{requestId:p.requestId,responseCode:x.status,responseHeaders:Object.entries(x.h).map(([name,value])=>({name,value})),body:x.body.toString('base64')})}};
 const send=(method,params={})=>new Promise((r,j)=>{pending.set(++id,[r,j]);socket.send(JSON.stringify({id,method,params}))});
 const run=async x=>{const o=await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true,userGesture:true});if(o.exceptionDetails)throw Error(o.exceptionDetails.exception?.description);return o.result.value};
 const until=async(x,m,n=150)=>{for(let i=0;i<n;i++){if(await run(x))return console.log('PASS',m);await wait(100)}throw Error('FAIL '+m+' · '+await run("document.querySelector('#nxVideo')?.innerText||'(fechado)'"))};
 mkdirSync('qa-results',{recursive:true});const shot=async n=>writeFileSync('qa-results/video-'+n+'.png',Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'));
 for(const d of ['Runtime','Page','Network','Log'])await send(d+'.enable');await send('Fetch.enable',{patterns:[{urlPattern:LINK+'*'}]});
 await send('Emulation.setDeviceMetricsOverride',{width:1280,height:800,deviceScaleFactor:1,mobile:false});
 await send('Page.navigate',{url:base+'/assets/index.html'});await wait(800);await until("!!window.NXvideo&&document.readyState==='complete'",'página com a mesma política de segurança do app',300);await wait(1500);
 await run("(()=>{localStorage.setItem('nexus-wake','off');localStorage.removeItem('nx-video-pos');const ch=new MessageChannel();window.sent=[];window.native=(type,payload)=>ch.port1.postMessage(JSON.stringify({type,payload}));ch.port1.onmessage=e=>sent.push(JSON.parse(e.data));window.postMessage('NEXUS_CONNECT','*',[ch.port2])})()");await wait(400);
 ok(await run("!window.Plyr&&!window.Hls&&!document.querySelector('script[src*=vendor]')&&!document.querySelector('#nxVideo')"),'fechado, nenhuma biblioteca é carregada');
 const open=item=>run(`native('video_open',${JSON.stringify(item)})`),M="document.querySelector('#nxVideo video,#nxVideo audio')",playing=m=>until(`(()=>{const v=${M};return!!v&&v.currentTime>.6&&!v.error})()`,m),closed=async m=>{await run("window.NXvideo.close()");ok(await run("!document.querySelector('#nxVideo')&&!document.querySelector('[inert]')&&!document.body.classList.contains('nxv-open')"),m)};

 await open({id:'1',name:'a.mp4',url:'/video/a.mp4',subs:'/video/a.vtt'});await playing('toca MP4 (H.264 e AAC)');
 ok(await run("!!document.querySelector('#nxVideo .plyr__controls')&&!!window.Plyr"),'controles do Plyr');
 ok(await run("(()=>{const l=[...document.querySelectorAll('#nxVideo button,#nxVideo input[type=range]')].filter(e=>e.getClientRects().length&&getComputedStyle(e).visibility!=='hidden');const bad=l.filter(e=>{const r=e.getBoundingClientRect();return r.height<43.5||(e.tagName==='BUTTON'&&r.width<43.5)});window.__bad=bad.map(e=>e.outerHTML.slice(0,90));return l.length>8&&!bad.length})()"),'todos os controles com pelo menos 44 px '+await run('JSON.stringify(window.__bad)'));
 ok(await run("[...document.querySelectorAll('#nxVideo button,#nxVideo input[type=range]')].filter(e=>e.getClientRects().length).every(e=>(e.getAttribute('aria-label')||e.innerText||e.textContent).trim())"),'todo controle tem nome para o leitor de tela');
 ok(await run("(()=>{const d=document.querySelector('#nxVideo');return d.getAttribute('role')==='dialog'&&d.getAttribute('aria-modal')==='true'&&d.contains(document.activeElement)&&document.querySelector('#cmd').inert})()"),'janela com foco dentro e o resto fora de alcance');
 ok(await run("!!document.querySelector('#nxIcons, #nxvIcons #plyr-play')&&[...document.querySelectorAll('#nxVideo use')].every(u=>(u.getAttribute('href')||u.getAttribute('xlink:href')).startsWith('#plyr-'))"),'ícones desenhados da própria página');
 await until("(document.querySelector('#nxVideo .plyr__captions')?.textContent||'').includes('Legenda de teste')",'legenda .vtt aparece');await shot('1-mp4');
 await run("document.querySelector('#nxVideo .plyr').focus()");const key=async(k,c,vk)=>{for(const type of['keyDown','keyUp'])await send('Input.dispatchKeyEvent',{type,key:k,code:c,windowsVirtualKeyCode:vk,text:type==='keyDown'&&k.length===1?k:undefined})};
 const before=await run(M+".paused");await key('k','KeyK',75);await wait(300);ok(before!==await run(M+".paused"),'teclado: K pausa e toca');await shot('1b-controles');
 await run(M+".currentTime=12");await wait(600);await key('ArrowRight','ArrowRight',39);await wait(600);ok(await run(M+".currentTime>=20"),'teclado: seta avança 10 segundos');
 await run("document.querySelector('#nxVideo [data-plyr=settings]').click()");await wait(300);await run("[...document.querySelectorAll('#nxVideo [role=menuitem]')][0].click()");await wait(300);await run("document.querySelector('#nxVideo [data-plyr=speed][value=\"1.5\"]').click()");await wait(200);ok(await run(M+".playbackRate===1.5"),'velocidade 1,5×');
 await run("[...document.querySelectorAll('#nxVideo header button')].find(b=>b.textContent==='Tela cheia').click()");ok(await run("document.querySelector('#nxVideo').classList.contains('cheia')"),'tela cheia');await key('Escape','Escape',27);await key('Escape','Escape',27);await wait(300);
 if(await run("!!document.querySelector('#nxVideo')")){await run("document.querySelector('#nxVideo header').offsetHeight&&[...document.querySelectorAll('#nxVideo header button')].find(b=>b.textContent==='Fechar').click()")}
 ok(await run("!document.querySelector('#nxVideo')&&!document.querySelector('[inert]')"),'fecha e devolve a tela');
 ok(await run("(()=>{const s=localStorage.getItem('nx-video-pos');return Object.keys(JSON.parse(s)).length===1&&!s.includes('a.mp4')})()"),'guarda só um código e o segundo onde parou');
 await open({id:'2',name:'a.mp4',url:'/video/a.mp4'});await until(`${M}&&${M}.currentTime>=19&&document.querySelector('#nxVideo .nxv-note').textContent.includes('Retomado em')`,'retoma de onde parou');
 await run("document.querySelector('#nxVideo .nxv-note button').click()");ok(await run(M+".currentTime<3"),'começar do início');
 await run("native('video_pause','')");await wait(200);ok(await run(M+".paused"),'app em segundo plano pausa');
 await run("native('home','')");await wait(200);ok(await run("!document.querySelector('#nxVideo')"),'botão voltar do Android fecha só o reprodutor');

 await open({id:'3',name:'b.webm',url:'/video/b.webm'});await playing('toca WebM (VP8 e Opus)');await run("native('agent_confirm',{id:'k',text:'Autoriza?'})");await wait(300);ok(await run("!document.querySelector('#nxVideo')&&!document.querySelector('#ask').hidden"),'pedido de autorização passa na frente');await run("document.querySelector('#askNo').click()");
 // asked by voice: she speaks first, then it plays; the word detector alone never pauses it
 await run("native('speak_start','')");await open({id:'5',name:'a.mp4',url:'/video/a.mp4',pedido:true});await until(`${M}&&${M}.readyState>1`,'abre por pedido de voz');await wait(500);ok(await run(M+".paused"),'espera ela terminar de falar');
 await run("native('speak_done','')");await playing('toca quando ela termina de falar');await run("native('voice_start',{mode:'wake'})");await wait(400);ok(await run("!"+M+".paused"),'esperar pelo nome ONI não pausa o vídeo');await run("native('voice_stop','')");
 await run("native('speak_start','')");await wait(200);ok(await run(M+".paused"),'a voz dela pausa');await run("native('speak_done','')");await until("!"+M+".paused",'e o vídeo continua sozinho');
 await run("native('video_pause','')");await run("native('speak_start','');native('speak_done','')");await wait(1500);ok(await run(M+".paused"),'pausado a pedido fica pausado');await run("native('video_play','')");await until("!"+M+".paused",'continua a pedido');
 await run("native('video_sair','')");await wait(200);ok(await run("!document.querySelector('#nxVideo')"),'fecha a pedido');
 await open({id:'4',name:'som.m4a',url:'/video/som.m4a'});await playing('toca áudio (M4A)');await closed('fecha o áudio');

 await open({name:'hls.m3u8',url:LINK+'hls.m3u8',link:true});await playing('toca HLS de um link https com hls.js');ok(await run("!!window.Hls&&"+M+".src.startsWith('blob:')"),'foi o hls.js que tocou');await run(M+".currentTime=30");await until(M+".currentTime>31",'avança na transmissão');await shot('2-hls');
 await run("native('home','')");await wait(300);ok(await run("sent.some(m=>m.action==='video_close')"),'ao fechar um link, o tablet é avisado para fechar a rede');
 await open({name:'mal.m3u8',url:LINK+'mal.m3u8',link:true});await playing('transmissão com nomes maliciosos toca');await wait(800);
 ok(await run("!window.pwned&&!document.querySelector('#nxVideo img')&&"+M+".textTracks.length===0"),'nomes vindos da transmissão não entram na página');await closed('fecha');
 ok(await run('window.pwned===undefined'),'código dentro da legenda .vtt não roda');
 await open({name:'nao-existe.m3u8',url:LINK+'nao-existe.m3u8',link:true});await until("(document.querySelector('#nxVideo [role=alert]')?.textContent||'').includes('Não consegui baixar')",'link que falha explica');await closed('fecha');

 const fails=async(name,text,m)=>{await open({id:'x',name,url:'/video/'+name});await until(`(document.querySelector('#nxVideo [role=alert]')?.textContent||'').includes(${JSON.stringify(text)})`,m);ok(await run("!document.querySelector('#nxVideo video')&&[...document.querySelectorAll('#nxVideo [role=alert] button')].some(b=>b.textContent==='Abrir em outro app')"),m+': oferece abrir fora')};
 await fails('filme.avi','não toca arquivos .AVI','AVI avisa sem tentar');await run("document.querySelector('#nxVideo [role=alert] button').click()");await wait(200);ok(await run("sent.some(m=>m.action==='video_fora'&&m.id==='x')"),'o botão pede ao Android outro aplicativo');await shot('3-sem-suporte');
 await fails('aula.mpd','DASH','DASH avisa');await fails('quebrado.mp4','não é aceito','arquivo estragado avisa');await closed('fecha');
 ok(await run("!NXvideo.open({name:'a.mp4',url:'http://video.teste.example/a.mp4'})&&!NXvideo.open({name:'a.mp4',url:'file:///sdcard/a.mp4'})&&!document.querySelector('#nxVideo')"),'recusa http e file://');

 await run("document.querySelector('#motionToggle')");await send('Emulation.setEmulatedMedia',{features:[{name:'prefers-reduced-motion',value:'reduce'}]});await open({id:'5',name:'a.mp4',url:'/video/a.mp4'});await wait(500);ok(await run("getComputedStyle(document.querySelector('#nxVideo')).animationName==='none'"),'movimento reduzido sem animação');await closed('fecha');
 const out=requests.filter(u=>!u.startsWith(base+'/')&&!u.startsWith(LINK)&&!/^(data|blob):/.test(u));ok(!out.length,'nenhuma requisição fora do tablet e do link aberto ('+requests.length+' pedidos) '+out.join(' '));
 ok(requests.filter(u=>u.startsWith(LINK)).every(u=>/\.(m3u8|ts)$/.test(u)),'no link, só a transmissão pedida');
 ok(errors.length===0,'sem erros de JavaScript nem bloqueios da política '+errors.join(' | '));
 // the embedded files are the ones recorded in docs/onira/TERCEIROS.md
 const doc=readFileSync('docs/onira/TERCEIROS.md','utf8');for(const f of['plyr-3.8.5/plyr.min.js','plyr-3.8.5/plyr.css','plyr-3.8.5/plyr-icones.js','plyr-3.8.5/LICENSE.md','hls.js-1.7.4/hls.min.js','hls.js-1.7.4/LICENSE'])ok(doc.includes(createHash('sha256').update(readFileSync(assets+'/vendor/'+f)).digest('hex')),'sha256 confere: '+f);
}catch(e){console.error(e.message||e);code=1}finally{proc.kill();server.close();await wait(300);rmSync(profile,{recursive:true,force:true});rmSync(media,{recursive:true,force:true});process.exit(code)}
