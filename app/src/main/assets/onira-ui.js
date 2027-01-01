/* OFOM interface: tokens of the brand kit, the official signature, the state of FOM in words, and the list that reaches
   every synapse without looking for it. Purely visual layer: identifiers, commands and data stay as they were. */
(()=>{
'use strict';
if(!document.documentElement.classList.contains('onira')){ // previous look: only the way back (the class is set in the head, before the scene loads)
 window.addEventListener('load',()=>{let off=false;try{off=localStorage.getItem('onira')==='off'}catch(_){}const fx=document.getElementById('nxFx');if(!off||!fx)return;const r=document.createElement('div');r.className='set-row';r.innerHTML='<div><b>Nova aparência</b><small>Troca o planeta pela OFOM. Nada é apagado.</small></div><button class="btn" id="oniraOn">Usar OFOM</button>';fx.closest('.set').append(r);document.getElementById('oniraOn').onclick=()=>{try{localStorage.removeItem('onira')}catch(_){}location.reload()}});return}
const B=window.ONIRA_BRAND,$=id=>document.getElementById(id),uri=s=>'url("data:image/svg+xml,'+encodeURIComponent(s)+'")';
const css=B.fonts+`
html.onira{--void:#0B1018;--graphite:#151D2A;--raised:#202B3B;--mineral:#F4F5F2;--mist:#AAB7C8;--ember:#FF6B57;--ember-dark:#B72F26;--outline:#354256;--learn:#C2B6FF;--ok:#65D9AD;--warn:#F7C76A;--info:#8CC4FF;--err:#FF9F9F;
 --bg:#0B1018;--bg2:#151D2A;--panel:#151D2Ae6;--panel2:#202B3Be6;--line:#35425699;--line2:#4a5a72;--cyan:#FF6B57;--blue:#8CC4FF;--text:#F4F5F2;--muted:#AAB7C8;--soft:#D5DCE4;--green:#65D9AD;--red:#FF9F9F;--yellow:#F7C76A;--shadow:0 14px 40px #0006;--radius:20px;
 background:#010309!important;font-family:Inter,system-ui,sans-serif}
html.onira body{background:none!important;font-family:Inter,system-ui,sans-serif}
.onira #nxScene{position:fixed;inset:0;width:100vw;height:100vh;z-index:-1;pointer-events:none}
.onira #starField,.onira .project-nodes,.onira .orbit,.onira .planet-label,.onira .orbit-hint,.onira .home-heading,.onira .planet-core,.onira .planet-texture,.onira .main:before,.onira #planetWrap:before{display:none!important}
.onira .planet,.onira .processing .planet{background:none!important;box-shadow:none!important;animation:none!important;filter:none!important;overflow:visible}.onira .planet:before,.onira .planet:after{display:none!important}
.onira .main,.onira body[data-screen] .main{background:none!important;box-shadow:none!important}
.onira body[data-screen="universe"] .planet-wrap{touch-action:none;outline:none;animation:none!important;filter:none!important;width:min(74vw,clamp(150px,calc(var(--h0,100vh) - 196px - var(--bar0,150px)),560px));margin:6px 0 34px}
/* the symbol has one place: captions, answers and the keyboard change --bar and --h, never --bar0 and --h0 */
.onira body[data-screen="universe"] .universe{height:calc(var(--h0,100vh) - 70px - var(--bar0,150px))}
.onira .planet-wrap:focus-visible .planet{outline:2px solid var(--info);outline-offset:18px;border-radius:32px}
/* open: the whole free area receives the fingers, not only the lens */
.onira body.oni-open #planetWrap::after{content:"";position:absolute;inset:-60vh -60vw;z-index:0}
.onira h1,.onira h2,.onira h3,.onira h4{font-family:Manrope,Inter,sans-serif;font-weight:700;letter-spacing:-.01em;color:var(--mineral);text-shadow:none}
.onira .topbar .brand{font-size:0;width:142px;height:36px;margin:4px 0 0 8px;background:${uri(B.sign)} left center/contain no-repeat;padding:0!important;transition:transform .3s}
.onira body.nx-live .brand,.onira body:not([data-screen="universe"]) .brand{transform:translateX(62px);padding:0!important}
.onira .clock{color:var(--mist);font-variant-numeric:tabular-nums}
.onira .btn,.onira .iconbtn,.onira #nxBell{background:var(--graphite);border:1px solid var(--outline);color:var(--mineral);box-shadow:none;border-radius:12px;text-shadow:none}
.onira .btn.primary{background:var(--ember);border-color:var(--ember);color:var(--void);font-weight:700;box-shadow:none}
.onira .btn.danger{background:#2a1a22;border-color:#7d4650;color:var(--err)}.onira .btn:focus-visible,.onira button:focus-visible{outline:2px solid var(--info);outline-offset:2px}
.onira .iconbtn,.onira #nxBell{background:#151d2acc;min-width:44px;height:44px}.onira #nxBell{top:12px;width:44px;font-size:0}.onira #nxBell::before{content:"";position:absolute;inset:11px;background:var(--mineral);-webkit-mask:${uri('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="black" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15zM10 21h4"/></svg>')} center/contain no-repeat;mask:${uri('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="black" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15zM10 21h4"/></svg>')} center/contain no-repeat}
.onira #nxBell b{background:var(--ember);color:var(--void);font-size:11px}
/* command bar */
.onira .cmd{background:linear-gradient(transparent,#070a10d9 46%)}
.onira .cmd-row{background:#151d2af2;border:1px solid var(--outline);border-radius:20px;box-shadow:0 12px 40px #0007}.onira .cmd-row:focus-within{border-color:var(--ember)}
.onira .cmd-row textarea::placeholder{color:#8493a8}
.onira .cmd-btn{border-radius:14px;background:var(--raised);border-color:transparent;color:var(--mineral)}
.onira #cmdMic{background:var(--ember);border-color:transparent;color:var(--void)}.onira #cmdMic.on{box-shadow:0 0 0 5px #ff6b5733}.onira #cmdMic:before{border-radius:16px;border-color:var(--ember)}.onira .cmd-btn.wake{box-shadow:0 0 0 2px var(--info)}
.onira .cmd-caption{color:var(--mineral)}.onira .cmd-caption.soft{color:var(--mist)}
.onira .cmd-chips button,.onira .targets button,.onira .wordlist button{background:#151d2acc;border:1px solid #35425699;color:var(--soft);border-radius:12px;min-height:44px}
.onira .cmd-chips button[aria-pressed=true],.onira .targets button[aria-pressed=true],.onira .vmode[aria-pressed=true]{background:var(--raised);border-color:var(--ember);color:var(--mineral);box-shadow:none}
.onira .ask{background:#1b2230f7;border:1px solid var(--warn);border-radius:20px}.onira .ask::before{content:"Aguardando você";position:absolute;margin-top:-46px;font-size:12px;color:var(--warn);font-weight:700}
/* surfaces */
.onira .nx-float,.onira .nx-x{background:#151d2af7;border:1px solid var(--outline);border-radius:20px;color:var(--mineral);box-shadow:0 24px 60px #000a}
.onira .nx-float.stack::before,.onira .nx-float.stack::after{background:#121925;border-color:#354256aa}
.onira .nx-float header,.onira .nx-x header,.onira .nx-col>h2,.onira .nx-card .src,.onira .nx-x h4,.onira .nx-float label{color:var(--mist);letter-spacing:.08em}.onira .nx-float header b{color:var(--ember)}.onira .nx-float header span{color:var(--mist)}
.onira .nx-float .body,.onira .nx-x .nx-long,.onira .nx-hist p{color:#dde3ea}
.onira .nx-float textarea,.onira .nx-float input,.onira .nx-float select,.onira .field,.onira .workspace input:not([type=checkbox]):not([type=color]),.onira .workspace textarea,.onira .workspace select{background:#0e141e;border:1px solid var(--outline);border-radius:12px;color:var(--mineral)}
.onira .nx-x-back{background:#05080dd9}
.onira .nx-col{background:#10161fcc;border:1px solid #35425666;border-radius:20px}.onira .nx-col>h2 i{color:var(--ember)}.onira .nx-col>h2 span{color:var(--mist)}
.onira .nx-card,.onira .nx-hist,.onira .nx-kpis div,.onira .dash-card,.onira .agent-data-card,.onira .memory-entry{background:var(--graphite);border:1px solid #35425699;border-radius:12px;box-shadow:none;color:#dde3ea}
.onira .nx-card.empty{background:none;border-style:dashed;color:var(--mist)}.onira .nx-card.alert{border-color:var(--warn);box-shadow:none}
.onira .nx-card .big{font-family:Manrope,sans-serif;font-weight:700;text-shadow:none}.onira .nx-card small,.onira .nx-src,.onira .nx-kpis small,.onira .nx-hist small{color:var(--mist)}
.onira .nx-xbtn,.onira .nx-tags i{background:var(--raised);border-color:var(--outline);color:var(--soft)}
.onira .nx-row,.onira .nx-tab td{border-color:#35425666}.onira .nx-row em,.onira .nx-tab th{color:var(--mist)}.onira .nx-tab td{color:#dde3ea}
.onira .nx-card em.up,.onira .nx-kpis .up{color:var(--ok)}.onira .nx-card em.down,.onira .nx-kpis .down{color:var(--err)}
.onira .st.ok{background:#17392f;color:var(--ok)}.onira .st.bad{background:#432630;color:var(--err)}.onira .st.warn{background:#41341d;color:var(--warn)}.onira .st.info{background:#1f3348;color:var(--info)}.onira .st.run{background:#432620;color:#ff9a8b}
.onira .workspace,.onira .dashboard-view{background:none;border:0;box-shadow:none}
.onira .set{border-color:#35425699}.onira .set h3{color:var(--mineral)}.onira .set>p,.onira .set-row small,.onira .panel-top small,.onira .file-list small{color:var(--mist)}.onira .set-row.ok b:after{color:var(--ok)}
.onira .month-day,.onira .calendar-month,.onira .calendar-layout>*,.onira .month-grid>*{background:#151d2ab8;border-color:#35425680;color:var(--soft)}
.onira .file-list button{border-color:#35425666}.onira .app-grid img,.onira .app-grid i{background:var(--raised)}
.onira .toast{background:var(--raised);border-color:var(--outline);color:var(--mineral);border-radius:12px}.onira .modal{background:var(--graphite)!important;border:1px solid var(--outline)!important;border-radius:20px;box-shadow:0 30px 80px #000c!important}
.onira .meter i,.onira .use-bar i{background:var(--ember)}.onira .meter,.onira .use-bar{background:var(--raised)}.onira .use-bar i.hot{background:var(--warn)}
.onira .direct-message{background:var(--graphite);border-color:#35425699;color:#e6eaee;border-radius:12px}
/* voice button and transition: the approved symbol instead of the small planet */
.onira #nxOrb{border-radius:18px;background:var(--graphite) ${uri(B.symbol)} center/62% no-repeat;border:1px solid var(--outline);box-shadow:0 10px 30px #0008}
.onira #nxOrb .orb-s,.onira #nxOrb .orb-r{display:none}
/* voice chat on: the button lights up, without any ring; the light is a fixed layer whose opacity changes */
.onira #nxOrb::after{content:"";position:absolute;inset:-1px;border-radius:18px;box-shadow:0 0 10px #ffd9c4aa,0 0 26px #ff6b57aa,0 0 52px #ff6b5755;opacity:0;transition:opacity .35s;pointer-events:none}.onira #nxOrb.live::after{opacity:.62}.onira #nxOrb.talking::after{opacity:1}.onira #nxOrb.busy::after{opacity:.35}
.onira .nx-ghost{background:${uri(B.symbol)} center/100% no-repeat;box-shadow:none;border-radius:0}
.onira svg stop[stop-color="#5fe2ff"]{stop-color:#ff6b57}.onira svg stop[stop-color="#1a6fae"]{stop-color:#7d2a24}
/* FOM: state in words, expansion and list */
#oniState{position:absolute;left:50%;bottom:-34px;transform:translateX(-50%);z-index:0;display:flex;align-items:center;gap:9px;white-space:nowrap;font-size:13px;color:var(--mist);pointer-events:none;transition:opacity .35s}
#mindChip{font:700 13px Manrope,sans-serif;color:var(--mineral);letter-spacing:.04em;background:none;border:0;border-bottom:1px dotted #8c97a8;padding:12px 6px 8px;margin:-12px -2px -8px;pointer-events:auto;cursor:pointer}body[data-mind=claude] #mindChip{color:#ffb08f;border-color:var(--ember)}body.oni-open #mindChip,body:not([data-screen="universe"]) #mindChip{pointer-events:none;visibility:hidden}#oniState i{font-style:normal;width:18px;text-align:center;color:var(--c,var(--ember))}#oniState span{color:var(--c,var(--mist))}
body.oni-open #oniState,body:not([data-screen="universe"]) #oniState{opacity:0}
#oniTools{position:fixed;left:18px;bottom:calc(var(--bar,150px) + 16px);display:flex;flex-direction:column;gap:10px;z-index:44}#oniTools button{width:52px;height:52px;border-radius:16px;border:1px solid var(--outline);background:#151d2ae6;color:var(--mineral);display:grid;place-items:center;padding:0}
#oniNav{display:none;flex-direction:inherit;gap:10px}body.oni-open #oniNav{display:flex}#oniTools button[aria-disabled=true]{opacity:.42}
.oni-sr{position:absolute!important;width:1px;height:1px;overflow:hidden;clip:rect(0 0 0 0);white-space:nowrap}
#oniTools svg{width:24px;height:24px;fill:none;stroke:currentColor;stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round}#oniTools button[aria-pressed=true],#oniTools button[aria-expanded=true]{border-color:var(--ember)}
body:not([data-screen="universe"]) #oniTools,body:not([data-screen="universe"]) #oniList{display:none}
#oniList{position:fixed;left:84px;top:74px;bottom:calc(var(--bar,150px) + 14px);width:min(372px,calc(100vw - 100px));z-index:57;background:#151d2af7;border:1px solid var(--outline);border-radius:20px;padding:16px 8px 8px 16px;display:flex;flex-direction:column;gap:10px;box-shadow:0 24px 60px #000a}#oniList[hidden]{display:none}
#oniList header{display:flex;align-items:center;gap:8px;padding-right:8px}#oniList h2{font-size:18px;margin:0;flex:1}#oniList header button{width:44px;height:44px;border-radius:12px;border:0;background:var(--raised);color:var(--mineral);font-size:18px}
#oniList input{margin-right:8px;min-height:46px;padding:0 14px;font-size:15px;background:#0e141e;border:1px solid var(--outline);border-radius:12px;color:var(--mineral)}#oniList input:focus-visible{outline:2px solid var(--info)}
#oniItems{overflow:auto;flex:1;min-height:0;overscroll-behavior:contain;padding-right:8px;scrollbar-width:thin;scrollbar-color:var(--outline) transparent}#oniItems h3{font-size:12px;font-family:Inter,sans-serif;margin:14px 0 4px;color:var(--c)}
#oniItems button{display:flex;align-items:center;gap:12px;width:100%;min-height:48px;padding:6px 4px;text-align:left;background:none;border:0;border-bottom:1px solid #35425655;color:var(--mineral);font-size:14.5px;line-height:1.3}#oniItems svg{width:18px;height:18px;flex:none;fill:none;stroke:var(--c);stroke-width:2.6;stroke-linecap:round;stroke-linejoin:round}#oniItems span{flex:1;min-width:0;overflow-wrap:anywhere}#oniItems small{color:var(--mist);font-size:12px;flex:none;text-align:right}
#oniItems p{color:var(--mist);font-size:14px;line-height:1.5}
@media(max-height:640px){.onira body[data-screen="universe"] .planet-wrap{width:min(66vw,clamp(150px,calc(var(--h0,100vh) - 118px - var(--bar0,150px)),560px));margin:0 0 26px}#oniState{bottom:-27px}#oniTools{flex-direction:row}#oniTools button{width:46px;height:46px}#oniList{left:18px;top:60px}}
/* the window being written in never hides: the keyboard is what shrinks the screen */
@media(max-height:429px){#oniTools,#oniState,#oniList,#nxCards:not(.nx-typing):not(:focus-within),.onira body[data-screen="universe"] #nxOrb{display:none!important}}
@media(max-width:650px){#oniList{left:12px;width:calc(100vw - 24px)}}
@media(prefers-reduced-motion:reduce){#oniState,.onira .topbar .brand{transition:none}}
`;
const st=document.createElement('style');st.textContent=css;document.head.append(st);
document.title='OFOM';
{const c=document.querySelector('.cmd-chips [data-panel=universe]');if(c)c.textContent='FOM'} // at once, not after the page has loaded

/* the size of the command bar at rest, with one line of caption; measured only when the screen itself changes */
let restW=0,restH=0,rest=0;
function atRest(){
 const cmd=$('cmd'),cap=$('caption'),ask=$('ask'),row=$('cmdInput'),typing=/^(TEXTAREA|INPUT|SELECT)$/.test(document.activeElement?.tagName||'');if(!cmd)return;
 if(innerWidth===restW&&innerHeight<restH&&typing)return;if(innerWidth!==restW||innerHeight!==restH){restW=innerWidth;restH=innerHeight;rest=0}
 const now=cmd.offsetHeight-(cap?cap.offsetHeight:0)-(ask&&!ask.hidden?ask.offsetHeight+8:0)-($('anexos')&&!$('anexos').hidden?$('anexos').offsetHeight+8:0)-(row?Math.max(0,row.offsetHeight-54):0)+24;if(rest&&now>=rest-1)return;rest=now;
 document.documentElement.style.setProperty('--h0',restH+'px');document.body.style.setProperty('--bar0',rest+'px')}
window.addEventListener('resize',atRest);if(document.fonts&&document.fonts.ready)document.fonts.ready.then(()=>{atRest();window.NXScene&&NXScene.active&&NXScene.measure()});
function begin(){
 atRest();
 const NX=window.NX,UI=window.NXui,scene=window.NXScene;if(!NX||!UI||!scene||!scene.active)return;const wrap=$('planetWrap'),esc=UI.esc;
 const brand=document.querySelector('.topbar .brand');brand.setAttribute('role','img');brand.setAttribute('aria-label','OFOM');
 wrap.setAttribute('aria-label','FOM. Arraste para girar, abra a pinça ou tecle Enter para ver a rede neural. Na rede: mais e menos aproximam e afastam, setas deslocam, zero volta à visão geral, Escape volta. A lista ao lado mostra os mesmos itens.');
 $('nxOrb').setAttribute('aria-label','Conversar por voz com a FOM');
 const chip=document.querySelector('.cmd-chips [data-panel=universe]');if(chip)chip.textContent='FOM';
 // the state, always in words and with a sign, never by colour alone
 const s=document.createElement('div');s.id='oniState';s.setAttribute('role','status');s.innerHTML='<i aria-hidden="true"></i><button type="button" id="mindChip">FOM</button><span></span>';wrap.append(s);
 // who answers through the symbol: a touch on the name changes it
 {const w=s.children[1];for(const e of ['pointerdown','pointerup','touchstart','dblclick','keydown'])w.addEventListener(e,x=>x.stopPropagation());w.onclick=e=>{e.stopPropagation();NX.setTarget(document.body.dataset.mind==='claude'?'':'claude')};NX.targetLabel()}
 const say=(k,v)=>{s.style.setProperty('--c',v.c?'rgb('+v.c.map(x=>Math.round(x*255))+')':'');s.children[0].textContent=v.i;s.children[2].textContent=v.t;s.dataset.state=k};scene.onState=(k,v)=>say(k,v);say('rest',scene.states.rest);
 // expansion and list
 const t=document.createElement('div');t.id='oniTools';t.innerHTML='<button id="oniOpen" type="button" aria-pressed="false" aria-label="Abrir a rede neural"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M9 3 3 12l6 9M15 3l6 9-6 9"/><path d="m12 9.5 2.5 2.5-2.5 2.5L9.500 12z" fill="currentColor"/></svg></button><button id="oniListBtn" type="button" aria-expanded="false" aria-controls="oniList" aria-label="Ver tudo em lista"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M9 6h11M9 12h11M9 18h11"/><path d="m4.500 4.500 1.500 1.500-1.500 1.500L3 6zM4.500 10.500 6 12l-1.500 1.500L3 12zM4.500 16.500 6 18l-1.500 1.500L3 18z"/></svg></button>';document.body.append(t);
 // exploring the net: zoom, centre and back, always reachable by touch, keyboard and screen reader (shown only with the net open)
 const nav=document.createElement('div');nav.id='oniNav';nav.setAttribute('role','group');nav.setAttribute('aria-label','Explorar a rede');
 nav.innerHTML=[['oniZoomIn','Aproximar','M12 5v14M5 12h14'],['oniZoomOut','Afastar','M5 12h14'],['oniCenter','Centralizar','M12 2v5M12 17v5M2 12h5M17 12h5M12 9.5 14.5 12 12 14.5 9.5 12Z'],['oniBack','Voltar à tela inicial','M14 6l-6 6 6 6M8 12h12']].map(([id,l,d])=>'<button id="'+id+'" type="button" aria-label="'+l+'" title="'+l+'"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="'+d+'"/></svg></button>').join('');t.append(nav);
 const said=document.createElement('div');said.id='oniSel';said.className='oni-sr';said.setAttribute('role','status');document.body.append(said);let selNow=null;
 const syncNav=()=>{const c=scene.camera,set=(id,v)=>$(id).setAttribute('aria-disabled',String(v));set('oniZoomOut',c.z<=1.004);set('oniZoomIn',c.z>=c.max-.01);set('oniCenter',Math.abs(c.x)+Math.abs(c.y)<.5);
  const b=$('oniBack'),l=c.overview?'Voltar à tela inicial':'Voltar à visão geral';if(b.getAttribute('aria-label')!==l){b.setAttribute('aria-label',l);b.title=l}
  if(c.selected!==selNow){selNow=c.selected;const p=selNow&&(window.NXenergy?.points||[]).find(p=>p.key===selNow);said.textContent=p?'Selecionado: '+scene.describe(p).text:''}};
 $('oniZoomIn').onclick=()=>scene.zoomIn();$('oniZoomOut').onclick=()=>scene.zoomOut();$('oniCenter').onclick=()=>scene.center();$('oniBack').onclick=()=>{scene.back();if(!scene.open)ob.focus()};
 for(const b of nav.children)for(const ev of['pointerdown','pointerup'])b.addEventListener(ev,x=>x.stopPropagation());
 scene.onCamera=syncNav;
 const ob=$('oniOpen'),lb=$('oniListBtn');ob.onclick=()=>scene.setOpen(!scene.open);scene.onOpen=v=>{ob.setAttribute('aria-pressed',String(v));ob.setAttribute('aria-label',v?'Fechar a rede neural':'Abrir a rede neural');syncNav()};syncNav();
 const L=document.createElement('section');L.id='oniList';L.hidden=true;L.setAttribute('aria-label','Tudo o que está na rede');L.innerHTML='<header><h2>Na rede agora</h2><button type="button" aria-label="Fechar lista">✕</button></header><input type="search" placeholder="Procurar tarefa, projeto, agente" aria-label="Procurar"><div id="oniItems"></div>';document.body.append(L);
 const find=L.querySelector('input'),items=$('oniItems'),CATS=[['alert','Atenção'],['cmd','Comandos'],['ai','Inteligências e agentes'],['project','Projetos'],['time','Agenda e tarefas'],['auto','Automações'],['app','Aplicativos e páginas'],['info','Concluídas']];let sig='';
 const fill=()=>{const k=find.value.trim().toLocaleLowerCase('pt-BR'),P=(window.NXenergy?.points||[]).filter(p=>!k||p.label.toLocaleLowerCase('pt-BR').includes(k)),now=JSON.stringify(P.map(p=>[p.key,p.label,p.live]))+k;if(now===sig)return;sig=now;
  items.replaceChildren(...CATS.flatMap(([c,name])=>{const own=new Set((window.NXcomandos?.list||[]).map(x=>'cmd:'+x.id)); /* the person's commands are already at the top of this list (onira-comandos.js) */
   const g=P.filter(p=>p.cat===c&&!own.has(p.key)).sort((a,b)=>b.live-a.live);if(c==='cmd')name='Comandos novos';if(!g.length)return[];const h=document.createElement('h3'),col='rgb('+g[0].c+')';h.style.setProperty('--c',col);h.textContent=name+' · '+g.length;return[h,...g.map(p=>{const b=document.createElement('button'),d=scene.describe(p);b.type='button';b.style.setProperty('--c',col);b.dataset.key=p.key;b.setAttribute('aria-label',d.text);b.innerHTML='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="'+scene.glyph[d.kind]+'"/></svg><span>'+esc(p.label)+'</span><small>'+esc(d.kindName)+(p.live>=1?'<br>em andamento':'')+'</small>';b.onclick=()=>{UI.flash(p,1);p.open&&p.open();if(innerWidth<900)toggle(false)};return b})]}));
  if(!P.length){const p=document.createElement('p');p.textContent=k?'Nada com esse nome na rede.':'Quando houver projetos, tarefas ou agentes ativos, eles aparecem aqui.';items.append(p)}};
 const toggle=v=>{L.hidden=!v;lb.setAttribute('aria-expanded',String(v));if(v){sig='';fill()}};lb.onclick=()=>toggle(L.hidden);L.querySelector('header button').onclick=()=>{toggle(false);lb.focus()};find.oninput=fill;L.addEventListener('keydown',e=>{if(e.key==='Escape'){toggle(false);lb.focus()}});setInterval(()=>{if(!L.hidden&&!document.hidden)fill()},1500);
 // events the app already sends; every hook hears them and none is consumed here
 UI.hooks.push((type,v)=>{
  if(type==='voice_level')scene.micLevel((v&&v.v||0)/100);
  else if(type==='voice_env')scene.speech.feed(v);else if(type==='voice_env_go')scene.speech.go(v&&v.n||0);else if(type==='speak_done')scene.speech.stop();
  else if(type==='agent_step'){scene.step=String(v||'')}
  else if(type==='agent_reply'){scene.step='';scene.signal(v&&v.ok===false?'fail':'done',2200)}
  else if(type==='agent_memory')scene.signal('learn',3200);
  return false});
 const old=window.NXonView;window.NXonView=v=>{old&&old(v);scene.wake()};
 const r=$('resetOrbit');if(r)r.addEventListener('click',()=>scene.reset());
 // the four graphics modes
 const fx=$('nxFx');if(fx){const n={auto:'Balanceado (automático)',low:'Econômico',high:'Alta qualidade'};for(const o of fx.options)if(n[o.value])o.textContent=n[o.value];const row=fx.closest('.set-row'),sm=row&&row.querySelector('small');if(sm)sm.textContent='Balanceado: busca 60 quadros por segundo e ajusta a nitidez sozinho. Econômico: metade da rede e 30 quadros. Alta qualidade: nitidez máxima sempre.';
  const m=$('motionToggle'),box=document.createElement('div');box.className='set-row';box.innerHTML='<div><b>Movimento reduzido</b><small>Para as animações decorativas. O estado da FOM continua escrito na tela.</small></div>';if(m&&row){box.append(m);row.after(box);const name=()=>{m.className='btn';m.textContent=m.getAttribute('aria-pressed')==='true'?'Desligar':'Ligar'};new MutationObserver(name).observe(m,{attributes:true,attributeFilter:['aria-pressed']});name()}
  const back=document.createElement('div');back.className='set-row';back.innerHTML='<div><b>Aparência anterior</b><small>Volta ao planeta NEXUS. Nada é apagado; dá para retornar à OFOM aqui mesmo.</small></div><button class="btn" id="oniraOff">Usar NEXUS</button>';row&&row.closest('.set').append(back);$('oniraOff').onclick=()=>{try{localStorage.setItem('onira','off')}catch(_){}location.reload()}}
 for(const h of document.querySelectorAll('#settingsView .set h3'))if(h.textContent==='Pontos de energia'){h.textContent='Sinapses';const p=h.nextElementSibling;if(p&&p.tagName==='P')p.textContent='Cada cor é um tipo de atividade na rede da FOM. O brilho pulsa quando algo está acontecendo agora.'}
 window.NXenergy&&NXenergy.sync();scene.measure();scene.wake();
}
if(document.readyState==='complete')begin();else window.addEventListener('load',begin);
})();
