/* NEXUS 13: ring of stars, voice orb, floating cards, particle transitions and the card board. */
(()=>{
'use strict';
const NX=window.NX;if(!NX)return;
const $=id=>document.getElementById(id);
const reduced=matchMedia('(prefers-reduced-motion: reduce)');
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const clamp=(x,a,b)=>Math.max(a,Math.min(b,x));
const MARS=window.NEXUS_MARS_TEXTURE||'';
const scene=window.NXScene&&NXScene.active?NXScene:null;
/* performance: "auto" measures the tablet and switches to the light mode when frames get slow */
let fxPref='auto';try{fxPref=localStorage.getItem('nx-fx')||'auto'}catch(_){}
const weak=(navigator.deviceMemory&&navigator.deviceMemory<=4)||(navigator.hardwareConcurrency||8)<=4;
function setLow(on){window.NXlow=!!on;window.NXfps=on?30:60;document.body.classList.toggle('lowfx',!!on);if(window.bandCacheReady)bandCache.k=''}
const applyFx=()=>{if(scene){setLow(fxPref==='low');scene.setMode(fxPref)}else setLow(fxPref==='low'||(fxPref==='auto'&&weak))};
applyFx();

/* ---------- styles ---------- */
const css=`
.project-nodes,.orbit,.home-legend,.hint,.orbit-hint{display:none!important}
#planet{z-index:2}
.ring-c{position:absolute;left:-52%;top:-12%;width:204%;height:124%;pointer-events:none}
#ringBack{z-index:0}#ringFront{z-index:5}
body:not([data-screen="universe"]) #planetWrap{opacity:0;pointer-events:none}
#nxOrb{position:fixed;right:18px;bottom:calc(var(--bar,150px) + 16px);width:60px;height:60px;border-radius:50%;border:0;padding:0;background:none;z-index:62;cursor:pointer;transition:top .65s cubic-bezier(.22,.8,.2,1),left .65s cubic-bezier(.22,.8,.2,1),right .55s,bottom .55s,width .4s,height .4s;-webkit-tap-highlight-color:transparent}
#nxOrb .orb-s{position:absolute;inset:0;border-radius:50%;overflow:hidden;box-shadow:inset -11px -9px 17px #000d,inset 5px 4px 9px #ffd6b166,0 0 16px #ff6a3d77,0 0 34px #ff4a2a33}
#nxOrb .orb-s::before{content:"";position:absolute;left:0;top:0;height:100%;width:480%;background-image:var(--mars-mini,var(--mars));background-size:50% 100%;background-repeat:repeat-x;animation:orbSpin 26s linear infinite;will-change:transform}
#nxOrb .orb-s::after{content:"";position:absolute;inset:0;border-radius:50%;box-shadow:inset -11px -9px 17px #000d,inset 5px 4px 9px #ffd6b166}
#nxOrb .orb-r{position:absolute;inset:-7px;border-radius:50%;border:1px solid #6fe7ff55;opacity:0;transition:opacity .3s}
#nxOrb.live,body:not([data-screen="universe"]) #nxOrb{top:14px;left:14px;right:auto;bottom:auto;width:54px;height:54px}
#nxOrb.live .orb-r{opacity:1;animation:orbRing 2.4s ease-in-out infinite}
#nxOrb.live .orb-s{box-shadow:inset -11px -9px 17px #000c,inset 5px 4px 9px #ffe3c477,0 0 22px #3fe6ff99,0 0 46px #18bfff55}
#nxOrb.talking .orb-s{animation:orbTalk .42s ease-in-out infinite alternate}
#nxOrb.busy .orb-r{opacity:1;border-color:#ffb27a88;animation:orbRing 1.1s linear infinite}
@keyframes orbSpin{to{transform:translateX(-50%)}}
#nxOrb.talking .orb-s{box-shadow:0 0 30px #5ef0ff,0 0 70px #20c8ffaa}
@keyframes orbTalk{from{opacity:.82;transform:scale(1)}to{opacity:1;transform:scale(1.07)}}
@keyframes orbRing{0%,100%{transform:scale(1);opacity:.55}50%{transform:scale(1.13);opacity:1}}
body.nx-live .brand,body:not([data-screen="universe"]) .brand{padding-left:64px}
body[data-screen="universe"] *,.nx-float,.nx-x-back{backdrop-filter:none!important;-webkit-backdrop-filter:none!important}
body.lowfx *{backdrop-filter:none!important;-webkit-backdrop-filter:none!important}
body.lowfx .planet-wrap{animation:none!important;filter:none!important}
body.lowfx #nxOrb .orb-s::before{animation:none!important}
body.lowfx .nx-float,body.lowfx .nx-x{background:#0b1f38}
body.lowfx .nx-x-back{background:#01040cdd}
/* while a page is pinched away it is a single layer: no touch, no animation of its own */
body.nx-fold .workspace.active,body.nx-fold .dashboard-view.active{pointer-events:none;animation:none!important;transition:none!important}
body.nx-home-in :is(#vit,#vitTab,#oniTools,#oniState){animation:homeIn .3s ease-out}@keyframes homeIn{from{opacity:0}}
#nxMorph{position:fixed;inset:0;width:100vw;height:var(--h,100vh);pointer-events:none;z-index:40}
.nx-ghost{position:fixed;border-radius:50%;background-image:var(--mars);background-size:200% 100%;pointer-events:none;z-index:39;box-shadow:inset -30px -24px 50px #000d}
#nxCards{position:fixed;left:50%;top:76px;transform:translateX(-50%);width:min(470px,92vw);z-index:58;pointer-events:none}
@media(max-height:640px){#nxCards.nx-typing{top:6px}#nxCards.nx-typing .nx-float{max-height:calc(100vh - 12px);overflow-y:auto;overscroll-behavior:contain;box-sizing:border-box;scroll-padding-bottom:70px}#nxCards.nx-typing .nx-float footer{position:sticky;bottom:-16px;margin:8px -18px -16px;padding:8px 18px 16px;background:var(--graphite,#071224)}#nxCards.nx-typing textarea{min-height:64px}}
@media(max-height:429px){#nxCards.nx-typing .nx-float footer{flex-wrap:nowrap;overflow-x:auto}#nxCards.nx-typing .nx-float footer .btn{flex:none;padding:0 11px;min-height:44px}#nxCards.nx-typing .nx-float h3{margin:4px 0}}
.nx-float{position:relative;pointer-events:auto;background:linear-gradient(160deg,#0d2440f2,#071224f5);border:1px solid #3a8fc077;border-radius:20px;padding:16px 18px 14px;color:#e9f7ff;box-shadow:0 24px 60px #000b,0 0 0 1px #ffffff08 inset,0 0 40px #1aa7ff22;backdrop-filter:blur(18px);animation:cardIn .55s cubic-bezier(.2,.9,.25,1.15);touch-action:pan-y;user-select:text}
.nx-float.stack::before,.nx-float.stack::after{content:"";position:absolute;left:14px;right:14px;bottom:-8px;height:14px;border-radius:0 0 18px 18px;background:#0b1d35d0;border:1px solid #3a8fc044;border-top:0;z-index:-1}
.nx-float.stack::after{left:28px;right:28px;bottom:-15px;opacity:.6}
.nx-float header{display:flex;align-items:center;gap:8px;font-size:10px;letter-spacing:.16em;color:#79c9ef;text-transform:uppercase}
.nx-float header img{width:20px;height:20px;border-radius:6px}
.nx-float.push{padding:13px 16px 15px;overflow:hidden;cursor:pointer;touch-action:none;animation:pushIn .42s cubic-bezier(.2,.9,.25,1.08)}.nx-float.push h3{margin:6px 0 3px;font-size:16px}.nx-float.push .body{max-height:none;overflow:hidden;display:-webkit-box;-webkit-box-orient:vertical;-webkit-line-clamp:3;white-space:pre-line}
.nx-float.push footer{justify-content:center;margin-top:10px}.nx-float.push footer .btn{min-width:58px;min-height:44px}
.nx-float footer svg{width:20px;height:20px;display:block;margin:auto;fill:currentColor;stroke:currentColor;stroke-width:2.4;stroke-linecap:round;stroke-linejoin:round}
.nx-time{position:absolute;left:18px;right:18px;bottom:5px;height:2px;border-radius:2px;background:#ff6b57;opacity:.75;transform-origin:0 50%;pointer-events:none}
@keyframes pushIn{from{opacity:0;transform:translateY(-130%)}to{opacity:1;transform:none}}
.nx-float header b{font-weight:600}.nx-float header span{margin-left:auto;color:#8fb3cf;letter-spacing:.08em}
.nx-float h3{margin:8px 0 6px;font-size:17px;line-height:1.3;color:#fff}
.nx-float .body{font-size:14px;line-height:1.55;color:#d6ecfb;max-height:min(52vh,430px);overflow:auto;white-space:pre-wrap;overscroll-behavior:contain}
.nx-float footer{display:flex;gap:8px;justify-content:flex-end;margin-top:12px;flex-wrap:wrap}
.nx-float footer .btn{padding:8px 14px}
.nx-float label{display:block;font-size:11px;color:#8fc2e2;margin:10px 0 4px;letter-spacing:.05em}
.nx-float textarea,.nx-float input,.nx-float select{width:100%;box-sizing:border-box;background:#04101f;border:1px solid #2c6b97;border-radius:10px;color:#eaf7ff;padding:9px 10px;font:inherit;font-size:14px}
.nx-float .row{display:flex;gap:10px}.nx-float .row>div{flex:1}
@keyframes cardIn{from{opacity:0;transform:translateY(-18px) scale(.96)}to{opacity:1;transform:none}}
.nx-board{display:grid;grid-template-columns:repeat(auto-fit,minmax(205px,1fr));gap:12px;padding:4px 0 18px;align-items:start}
.nx-col{min-width:0;background:#06142699;border:1px solid #1e4a6d88;border-radius:18px;padding:10px;display:flex;flex-direction:column;gap:10px}
.nx-col>h2{margin:4px 6px 2px;font-size:12px;letter-spacing:.18em;color:#7fc6ea;display:flex;justify-content:space-between;text-transform:uppercase}
.nx-col>h2 span{color:#5f86a5}
.nx-card{background:linear-gradient(155deg,#0d2645,#081628);border:1px solid #2a6a9555;border-radius:14px;padding:12px 13px;color:#dcefff;font-size:13px;line-height:1.45;box-shadow:0 8px 20px #0006}
.nx-card b{color:#fff;font-size:13.5px}.nx-card small{display:block;color:#86a9c4;font-size:11px;margin-top:3px}
.nx-card .big{font-size:30px;color:#fff;font-weight:600;letter-spacing:-.02em;text-shadow:0 0 18px #2bbce955}
.nx-card .src{font-size:9px;letter-spacing:.14em;color:#6fb6dc;text-transform:uppercase}
.nx-card svg{display:block;width:100%;height:auto;margin-top:8px}
.nx-card.empty{color:#7d9cb6;border-style:dashed;background:none;box-shadow:none}
.nx-tags{display:flex;gap:6px;flex-wrap:wrap;margin-top:6px}.nx-tags i{font-style:normal;font-size:11px;background:#0a2b48;border:1px solid #2b6c96;border-radius:20px;padding:2px 8px;color:#bfe6ff}
#dashboardView .exec-metrics,#dashboardView .exec-cards{display:none}
.nx-col>h2 i{font-style:normal;color:#ff9a66;margin-right:6px}
.nx-card{position:relative;touch-action:pan-y}.nx-card[data-x]{padding-right:30px}
.nx-xbtn{position:absolute;top:7px;right:7px;width:24px;height:24px;border-radius:8px;border:1px solid #2f6f9a66;background:#0a2038;color:#8fd3f5;font-size:12px;line-height:1;cursor:pointer;padding:0}
.nx-src{margin-top:8px;font-size:10px;color:#6f93ae;letter-spacing:.02em}
.nx-card.alert{border-color:#ff7a5a88;box-shadow:0 0 0 1px #ff7a5a33,0 8px 20px #0006}
.nx-card em.up,.nx-kpis .up{color:#59e6a8;font-style:normal}.nx-card em.down,.nx-kpis .down{color:#ff8a6b;font-style:normal}
.nx-row{display:flex;gap:8px;font-size:12.5px;padding:4px 0;border-bottom:1px solid #1b3f5f55}.nx-row em{font-style:normal;color:#8fd3f5;min-width:70px}
.nx-float header em.st,.nx-hist em.st{font-style:normal;padding:1px 7px;border-radius:9px;font-size:9px;letter-spacing:.08em}
.st.ok{background:#0f4d3a;color:#7ff0c3}.st.bad{background:#5a1c18;color:#ffb3a3}.st.warn{background:#5a4210;color:#ffd98a}.st.info{background:#0f3557;color:#9fdcff}.st.run{background:#2c2a66;color:#c9c3ff}
.nx-float{border-color:#47b8ff66;box-shadow:0 24px 60px #000b,0 0 0 1px #9fe6ff14 inset,0 0 46px #1aa7ff2e,inset 0 1px 0 #bff0ff22}
.nx-float::selection{background:#1a6fae}
#nxBell{position:fixed;top:14px;right:150px;width:40px;height:40px;border-radius:12px;border:1px solid #2f6f9a88;background:#0a1d33cc;color:#dff4ff;z-index:61;cursor:pointer;font-size:16px}
#nxBell b{position:absolute;top:-5px;right:-5px;min-width:18px;height:18px;border-radius:9px;background:#ff6a3d;color:#fff;font-size:10px;line-height:18px;padding:0 4px}
#nxExpand{position:fixed;inset:0;z-index:70}#nxExpand[hidden]{display:none}
.nx-x-back{position:absolute;inset:0;background:#01040cb8;backdrop-filter:blur(6px)}
.nx-x{position:absolute;left:max(4vw,16px);right:max(4vw,16px);top:max(5vh,16px);bottom:max(5vh,16px);max-width:1100px;margin:0 auto;background:linear-gradient(160deg,#0e2747f5,#061224f8);border:1px solid #4fc3ff66;border-radius:24px;padding:20px 24px;color:#e6f6ff;overflow:auto;box-shadow:0 30px 90px #000c,0 0 60px #19a6ff33,inset 0 1px 0 #c6f2ff22;transform-origin:0 0;touch-action:pan-y}
.nx-x header{display:flex;align-items:center;gap:10px;font-size:11px;letter-spacing:.16em;color:#79c9ef;text-transform:uppercase}.nx-x header span{flex:1}
.nx-x h2{font-size:22px;margin:10px 0 14px;color:#fff}.nx-x footer{display:flex;gap:8px;margin-top:16px;flex-wrap:wrap}
.nx-x .nx-long{white-space:pre-wrap;font-size:16px;line-height:1.6;color:#d9eefc}
.nx-x h4{margin:16px 0 6px;font-size:11px;letter-spacing:.14em;color:#7fc6ea;text-transform:uppercase}
.nx-kpis{display:grid;grid-template-columns:repeat(auto-fit,minmax(130px,1fr));gap:10px;margin-bottom:12px}.nx-kpis div{background:#0a2138;border:1px solid #2a6a9555;border-radius:12px;padding:10px 12px}.nx-kpis small{display:block;color:#86a9c4;font-size:11px}.nx-kpis b{font-size:20px;color:#fff}
.nx-tab{width:100%;border-collapse:collapse;margin-top:12px;font-size:13px}.nx-tab th{text-align:left;color:#7fc6ea;font-weight:600;font-size:11px;letter-spacing:.06em;padding:6px 8px;border-bottom:1px solid #2a6a9577}.nx-tab td{padding:6px 8px;border-bottom:1px solid #1b3f5f55;color:#dcefff}
svg.nx-big{max-height:260px}
.nx-hist{background:#0a1f36;border:1px solid #23557c55;border-radius:12px;padding:10px 12px;margin-bottom:8px}.nx-hist small{display:block;color:#86a9c4;font-size:11px}.nx-hist b{display:block;margin:3px 0;color:#fff}.nx-hist p{margin:0 0 6px;white-space:pre-wrap;color:#d3e9f8;font-size:13px}

`;
const st=document.createElement('style');st.textContent=css;document.head.append(st);
document.documentElement.style.setProperty('--mars','url("'+MARS+'")');

/* ---------- native glue ---------- */
let sched={items:[],results:[]};
const hooks=[];
/* A broken module must never swallow the messages of the others: each one is isolated and its error recorded on the tablet. */
const report=(where,e)=>{try{window.NX?.nativeSend('js_error',{text:where+': '+String(e&&e.stack||e).slice(0,500)})}catch(_){}};
window.addEventListener('error',e=>report('erro',e.error||e.message));window.addEventListener('unhandledrejection',e=>report('promessa',e.reason));
window.NXhook=(type,v)=>{let used=false;for(const h of hooks){try{used=h(type,v)||used}catch(e){report('módulo em '+type,e)}}return used};

/* ---------- ring of stars ---------- */
const wrap=$('planetWrap'),planet=$('planet');
const back=document.createElement('canvas'),front=document.createElement('canvas');
back.id='ringBack';front.id='ringFront';back.className=front.className='ring-c';back.setAttribute('aria-hidden','true');front.setAttribute('aria-hidden','true');
if(!scene){wrap.insertBefore(back,planet);wrap.append(front)}
let seed=91731;const rnd=()=>{seed=(seed*1664525+1013904223)>>>0;return seed/4294967296};
const LAYERS=[{n:80,r:[1.16,1.36],s:[.7,1.5],v:.085,c:[255,214,184]},{n:120,r:[1.40,1.66],s:[.5,1.15],v:.06,c:[206,230,255]},{n:170,r:[1.70,1.96],s:[.3,.8],v:.042,c:[150,198,255]},{n:420,r:[1.14,1.98],s:[.18,.45],v:.055,c:[255,226,205]}];
const stars=[];
LAYERS.forEach((L,li)=>{for(let i=0;i<L.n;i++)stars.push({a:rnd()*6.2832,r:L.r[0]+rnd()*(L.r[1]-L.r[0]),dy:(rnd()-.5)*.05,s:L.s[0]+rnd()*(L.s[1]-L.s[0]),v:L.v,c:L.c,ph:rnd()*6.28,tw:.6+rnd()*2.2,layer:li,flare:0})});
for(let i=0;i<16;i++)stars.push({a:rnd()*6.2832,r:1.3+rnd()*.55,dy:(rnd()-.5)*.03,s:1.6+rnd()*1.1,v:.06,c:[255,244,226],ph:rnd()*6.28,tw:.5+rnd(),layer:1,hero:true,flare:0});
stars.forEach((s,i)=>{s.lite=s.layer===3||(!s.hero&&i%2===1)});
if(scene)scene.setStars(stars);
const syncLive=()=>{if(scene&&window.NXenergy)NXenergy.sync()};
const sprites=new Map(),spikes=new Map();
function spike(c){const k=c.join?c.join():String(c);if(spikes.has(k))return spikes.get(k);const s=document.createElement('canvas');s.width=s.height=96;const g=s.getContext('2d');
 for(const [x1,y1,x2,y2,w] of [[0,48,96,48,1.4],[48,12,48,84,1.2]]){const gr=g.createLinearGradient(x1,y1,x2,y2);gr.addColorStop(0,`rgba(${c},0)`);gr.addColorStop(.5,`rgba(${c},1)`);gr.addColorStop(1,`rgba(${c},0)`);g.strokeStyle=gr;g.lineWidth=w;g.beginPath();g.moveTo(x1,y1);g.lineTo(x2,y2);g.stroke()}
 spikes.set(k,s);return s}
function sprite(c){const k=c.join();if(sprites.has(k))return sprites.get(k);const s=document.createElement('canvas');s.width=s.height=64;const g=s.getContext('2d'),gr=g.createRadialGradient(32,32,0,32,32,32);
 gr.addColorStop(0,`rgba(${c},1)`);gr.addColorStop(.18,`rgba(${c},.55)`);gr.addColorStop(.45,`rgba(${c},.12)`);gr.addColorStop(1,`rgba(${c},0)`);g.fillStyle=gr;g.fillRect(0,0,64,64);sprites.set(k,s);return s}
let actionStars=[],pageStars=[],appStars=[];
function syncActionStars(){
 const items=sched.items||[],n=items.length+1;actionStars=items.map((it,i)=>({a:-1.2+i*(6.2832/n),r:1.53,dy:0,s:3.1,v:.05,c:it.enabled===false?[150,160,175]:[86,240,224],ph:i,tw:1.3,layer:1,flare:0,item:it}));
 actionStars.push({a:-1.2+items.length*(6.2832/n),r:1.53,dy:0,s:2.8,v:.05,c:[255,205,110],ph:2,tw:1.6,layer:1,flare:0,add:true});syncLive();
}
syncActionStars();
/* stars for NEXUS pages and for the apps in use */
const PAGES=[['calendar','Agenda','Seus compromissos do Google Agenda e as ações agendadas.'],['dashboard','Painel','Vendas, visitas, campanhas e as novidades que os agentes mandam.'],['missions','Missões','O que o Claude está fazendo no seu computador, com aprovações e resultados.'],['chat','Conversa','O histórico do que você pediu à OFOM.'],['apps','Aplicativos','Todos os apps do tablet, para abrir ou esconder.'],['financas','Finanças','Entradas, saídas, contas a receber e a pagar, extrato e relatório.'],['files','Arquivos','Pastas e documentos guardados no tablet.'],['settings','Ajustes','Permissões, inteligências, voz e atualizações.']];
let running={granted:true,apps:[]};
pageStars=PAGES.map((p,i)=>({a:.4+i*(6.2832/PAGES.length),r:1.8,dy:0,s:2.2,v:.03,c:[150,214,255],ph:i*1.7,tw:1,layer:2,flare:0,page:p,label:p[1]}));
function syncAppStars(){const apps=running.apps||[];
 appStars=running.granted?apps.map((a,i)=>({a:2.1+i*(6.2832/Math.max(apps.length,1)),r:1.27,dy:0,s:2.4,v:.075,c:[197,155,255],ph:i,tw:1.4,layer:0,flare:0,app:a,label:a.label})):
  [{a:2.6,r:1.27,dy:0,s:2,v:.075,c:[140,150,170],ph:0,tw:1,layer:0,flare:0,usage:true,label:'Apps em uso'}];syncLive()}
syncAppStars();
const TILT=.30,ROT=-.21;let ringT=0,ringLast=0,ringRun=0,placed=[];const spots=()=>scene?scene.placed():placed,flash=(s,f)=>{s.flare=Math.max(s.flare||0,f);if(scene)scene.flash(s,f)};
function sizeRing(){const dpr=Math.min(devicePixelRatio||1,window.NXlow?.75:1);for(const c of[back,front]){const w=Math.round(c.clientWidth*dpr),h=Math.round(c.clientHeight*dpr);if(w&&h&&(c.width!==w||c.height!==h)){c.width=w;c.height=h}}return dpr}
let lastDraw=0,probe=[];
function drawRing(now){
 ringRun=0;if(document.hidden)return;
 if(fxPref==='auto'&&!window.NXlow&&probe.length<90&&NX.view==='universe'){probe.push(now);if(probe.length===90){const span=(probe[89]-probe[0])/89;if(span>27)setLow(true)}}
 if(lastDraw&&now-lastDraw<1000/(window.NXfps||60)-8&&NX.view==='universe'){ringRun=requestAnimationFrame(drawRing);return}lastDraw=now;
 if(NX.view!=='universe'){ringRun=setTimeout(()=>requestAnimationFrame(drawRing),600);return}
 const dt=ringLast?Math.min(.05,(now-ringLast)/1000):0;ringLast=now;const paused=wrap.dataset.paused==='true'||reduced.matches;if(!paused)ringT+=dt;
 const dpr=sizeRing(),W=back.width,H=back.height;if(!W||!H){ringRun=requestAnimationFrame(drawRing);return}
 const gb=back.getContext('2d'),gf=front.getContext('2d');gb.clearRect(0,0,W,H);gf.clearRect(0,0,W,H);
 const R=planet.clientWidth/2*dpr,cx=W/2,cy=H/2,cr=Math.cos(ROT),sr=Math.sin(ROT),t=now/1000;
 const box=front.getBoundingClientRect();placed=[];
 for(const g of[gb,gf])g.globalCompositeOperation='lighter';
 drawBands(gb,gf,W,H,cx,cy,R,dpr);
 const all=(window.NXlow?stars.filter(s=>!s.lite):stars).concat(actionStars,pageStars,appStars);
 for(const s of all){
  const a=s.a+s.v*ringT,ca=Math.cos(a),sa=Math.sin(a),x0=ca*s.r*R,y0=sa*s.r*R*TILT+s.dy*R,x=cx+x0*cr-y0*sr,y=cy+x0*sr+y0*cr,front_=sa>=0;
  const g=front_?gf:gb,depth=front_?1:.5,tw=.62+.38*Math.sin(t*s.tw+s.ph);
  if(s.flare>0)s.flare=Math.max(0,s.flare-dt*.8);
  const fl=s.flare,size=s.s*dpr*(1+fl*1.6),alpha=clamp(depth*tw*(s.item||s.add?1.15:1),0,1);
  // layer 1: halo
  const halo=size*(s.hero||s.item||s.add||s.page||s.app?9:6)*(1+fl*2.2);g.globalAlpha=alpha*(s.hero?.85:.7);g.drawImage(sprite(s.c),x-halo/2,y-halo/2,halo,halo);
  // layer 2: diffraction spikes on bright stars
  if(s.hero||s.item||s.add||s.page||s.app||fl>0){const L=size*(s.hero?11:8)*(1+fl*2.5);g.globalAlpha=alpha*(.55+fl*.45);g.drawImage(spike(s.c),x-L,y-L,L*2,L*2)}
  // layer 3: core
  g.globalAlpha=Math.min(1,alpha*1.1);g.fillStyle=s.item||s.add?`rgb(${s.c})`:'#fff';g.beginPath();g.arc(x,y,Math.max(.5,size*.55),0,6.2832);g.fill();
  if(s.add&&alpha>.3){g.globalAlpha=alpha;g.fillStyle='#2a1600';g.font=`700 ${Math.round(9*dpr)}px system-ui`;g.textAlign='center';g.textBaseline='middle';g.fillText('+',x,y+.5)}
  if(s.label&&!s.item){g.globalAlpha=.8*depth;g.fillStyle=`rgb(${s.c})`;g.font=`600 ${Math.round(10*dpr)}px system-ui`;g.textAlign='left';g.textBaseline='middle';g.fillText(s.label,x+size*2.4,y)}
  if(s.item){g.globalAlpha=.85*depth;g.fillStyle='#bff7ef';g.font=`600 ${Math.round(10*dpr)}px system-ui`;g.textAlign='left';g.textBaseline='middle';g.fillText(s.item.time,x+size*2.6,y)}
  // layer 4: shock ring when touched
  if(fl>0){g.globalAlpha=fl*.8;g.strokeStyle=`rgba(${s.c},1)`;g.lineWidth=dpr*1.2;g.beginPath();g.arc(x,y,size*(2+(1-fl)*16),0,6.2832);g.stroke()}
  placed.push({s,x:box.left+x/dpr,y:box.top+y/dpr,front:front_});
 }
 for(const g of[gb,gf]){g.globalAlpha=1;g.globalCompositeOperation='source-over'}
 ringRun=requestAnimationFrame(drawRing);
}
/* the band is static: drawn once per size into two bitmaps */
var bandCache={k:''};window.bandCacheReady=1;
function drawBands(gb,gf,W,H,cx,cy,R,dpr){const k=W+'x'+H+'x'+Math.round(R);
 if(bandCache.k!==k){bandCache.k=k;for(const [n,a0,a1,f] of [['b',Math.PI,2*Math.PI,.75],['f',0,Math.PI,1]]){const c=document.createElement('canvas');c.width=W;c.height=H;const g=c.getContext('2d');g.globalCompositeOperation='lighter';bands(g,cx,cy,R,dpr,a0,a1,f);bandCache[n]=c}}
 gb.globalAlpha=1;gb.drawImage(bandCache.b,0,0);gf.globalAlpha=1;gf.drawImage(bandCache.f,0,0)}
/* the faint continuous band that makes the stars read as a ring */
function bands(g,cx,cy,R,dpr,a0,a1,k){
 for(let r=1.14;r<=1.98;r+=.035){const gap=r>1.66&&r<1.72,dense=r<1.4?.9:r<1.66?.7:.45;if(gap)continue;
  g.globalAlpha=.045*dense*k*(.8+.2*Math.sin(r*37));g.strokeStyle=r<1.4?'#ffcfaa':r<1.66?'#cfe6ff':'#9fc3ff';g.lineWidth=Math.max(1,R*.03);
  g.beginPath();g.ellipse(cx,cy,r*R,r*R*TILT,ROT,a0,a1);g.stroke()}
}
function wakeRing(){if(scene){scene.wake();return}if(!ringRun){ringLast=0;ringRun=requestAnimationFrame(drawRing)}}
wakeRing();document.addEventListener('visibilitychange',()=>{if(!document.hidden)wakeRing()});
let down=null,moved=false;document.addEventListener('pointerdown',e=>{down={x:e.clientX,y:e.clientY};moved=false},{capture:true,passive:true});document.addEventListener('pointermove',e=>{if(down&&Math.hypot(e.clientX-down.x,e.clientY-down.y)>12)moved=true},{capture:true,passive:true});
document.addEventListener('click',e=>{
 if(NX.view!=='universe'||!e.target.closest('#universeView')||e.target.closest('button:not(#planetWrap),a,input,textarea,select,.nx-float'))return;
 if(moved)return;const placed=scene?scene.surface().filter(p=>p.front).concat(spots()):spots();let best=scene&&scene.hit?scene.hit(e.clientX,e.clientY):null,bd=best?-1:1e9;if(!best)for(const p of(scene&&scene.hit?spots():placed)){const d=Math.hypot(p.x-e.clientX,p.y-e.clientY),big=p.s.open||p.s.item||p.s.add||p.s.page||p.s.app||p.s.usage,lim=big?32:20;if(d<lim&&d-(big?14:0)<bd){bd=d-(big?14:0);best=p}}
 if(!best)return;e.stopPropagation();e.preventDefault();flash(best.s,1);
 for(const p of placed)if(p!==best&&Math.hypot(p.x-best.x,p.y-best.y)<70)flash(p.s,.35);
 if(best.s.open)best.s.open();else if(best.s.item)editSched(best.s.item);else if(best.s.add)editSched(null);else if(best.s.page||best.s.app||best.s.usage)starCard(best.s);
},true);

/* ---------- voice orb ---------- */
const orb=document.createElement('button');orb.id='nxOrb';orb.type='button';orb.setAttribute('aria-label','Conversar por voz com a OFOM');orb.innerHTML='<span class="orb-r"></span><span class="orb-s"></span>';document.body.append(orb);
let pressT=0,longDone=false;
orb.addEventListener('pointerdown',()=>{longDone=false;pressT=setTimeout(()=>{longDone=true;if(NX.view!=='universe')NX.showView('universe')},650)});
['pointerup','pointerleave','pointercancel'].forEach(k=>orb.addEventListener(k,()=>clearTimeout(pressT)));
orb.addEventListener('click',()=>{if(longDone)return;const mic=$('cmdMic');if(mic)mic.click()});
setInterval(()=>{const live=!!(NX.talk||NX.listening);orb.classList.toggle('live',live);orb.classList.toggle('talking',!!NX.speaking);orb.classList.toggle('busy',!!NX.pending&&!NX.speaking);document.body.classList.toggle('nx-live',live);orb.setAttribute('aria-pressed',String(live))},250);

/* ---------- floating holographic cards, history and expansion ---------- */
const deck=document.createElement('div');deck.id='nxCards';deck.setAttribute('aria-live','polite');document.body.append(deck);
let queue=[];
const HKEY='nx-history';let history=[];try{history=JSON.parse(localStorage.getItem(HKEY)||'[]')}catch(_){history=[]}
const hhmm=t=>new Date(t).toLocaleTimeString('pt-BR',{hour:'2-digit',minute:'2-digit'});
const STATUS={done:['Concluída','ok'],fail:['Falhou','bad'],wait:['Aguardando você','warn'],info:['Aviso','info'],run:['Em execução','run']};
/* who speaks: the assistant is FOM; "NEXUS" stays only as an internal name */
const who=s=>!s||s==='NEXUS'||s==='NEXUS local'?'FOM':s;
/* What is read aloud. The title of an answer (and of anything marked "ask") is the owner's own request: only the answer is read.
   In a notification, news or warning the title is content, read once even when the text already starts with it. */
const bare=s=>String(s||'').normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase().replace(/[^a-z0-9]+/g,' ').trim();
const spoken=c=>{const t=String(c.title||'').trim(),x=String(c.text||'').trim();if(!x)return t;if(!t||c.kind==='answer'||c.ask||(' '+bare(x)+' ').startsWith(' '+bare(t)+' '))return x;return t+(/[.!?…:]$/.test(t)?' ':'. ')+x};
/* These come and go by themselves, like a notification of the phone. Whatever waits for a decision stays until it gets one. */
const PUSH=new Set(['notify','app','media','sched','pix']),TIMED=new Set([...PUSH,'answer']);
const life=c=>{const n=String(c.text||'').length;return c.kind==='media'?6000:c.kind==='answer'?clamp(6000+n*45,8000,30000):clamp(5500+n*28,6500,c.status==='fail'?16000:12000)};
function remember(c){if(c.efemero||['edit','star','history','approve','media'].includes(c.kind))return;history.unshift({source:c.source,title:c.title,text:c.text||'',status:c.status||'info',time:c.time,kind:c.kind,ask:!!c.ask});history=history.slice(0,80);
 /* notifications of other apps, and money, are kept only while OFOM is open: Finanças has its own encrypted book */
 try{localStorage.setItem(HKEY,JSON.stringify(history.filter(h=>h.kind!=='app'&&h.kind!=='pix')))}catch(_){}unread++;syncBell()}
let clock=null,finger=false;
/* ---------- someone is writing: nothing behind their back redraws, hides or closes the window with the field ----------
   What arrives meanwhile waits (the latest of each kind) and is applied after the field loses the focus. */
const FIELD='textarea,input:not([type=checkbox]):not([type=radio]):not([type=button]):not([type=submit]):not([type=range]):not([type=color]):not([type=file])';
const typingIn=box=>{const a=document.activeElement;return!!box&&!!a&&a.matches(FIELD)&&box.contains(a)&&a.getClientRects().length>0};
const waiting=new Map();let flushT=0;
function later(box,key,fn,mid){if(!typingIn(box))return false;const other=key.replace(/^(push|drop):/,(_,k)=>k==='push'?'drop:':'push:');if(other!==key)waiting.delete(other);waiting.delete(key);waiting.set(key,{box,fn,mid});return true}
// the wait after the blur lets the touch that caused it (Enviar) reach its button first
function flush(ms=300){clearTimeout(flushT);flushT=setTimeout(()=>{if(finger)return flush();if(!typingIn(deck))deck.classList.remove('nx-typing');for(const[k,w]of[...waiting]){if(waiting.get(k)!==w||typingIn(w.box))continue;waiting.delete(k);w.fn()}},ms)}
document.addEventListener('focusin',e=>{if(e.target.matches&&e.target.matches(FIELD)&&deck.contains(e.target))deck.classList.add('nx-typing')});
document.addEventListener('focusout',()=>flush());
// a field that goes away without the event never leaves news stuck
setInterval(()=>{if(waiting.size&&[...waiting.values()].some(w=>!typingIn(w.box)))flush()},500);
// the keyboard only makes the screen shorter: bring the field back into what is left of it
addEventListener('resize',()=>{const a=document.activeElement;if(a&&a.matches(FIELD)&&a.id!=='cmdInput')requestAnimationFrame(()=>a.scrollIntoView({block:'nearest'}))});
const held=()=>finger||document.hidden||!ov.hidden||(queue[0]?.kind==='answer'&&(NX.speaking||NX.pending));
setInterval(()=>{if(!clock)return;const h=held();if(h&&clock.playState==='running')clock.pause();else if(!h&&clock.playState==='paused')clock.play()},200);
function renderDeck(){
 if(later(deck,'deck',renderDeck)){const el=deck.firstElementChild,s=el.querySelector('header span');el.classList.toggle('stack',queue.length>1);if(s)s.innerHTML=s.innerHTML.replace(/ · 1 de \d+$/,'')+(queue.length>1?' · 1 de '+queue.length:'');return}
 clock?.cancel();clock=null;finger=false;deck.replaceChildren();const c=queue[0];if(!c)return;const slim=PUSH.has(c.kind);
 const el=document.createElement('article');el.className='nx-float'+(slim?' push':'')+(queue.length>1?' stack':'');el.setAttribute('role',TIMED.has(c.kind)?'status':'dialog');el.setAttribute('aria-label',c.title||'Aviso');el.dataset.x='float';
 const head=document.createElement('header'),src=document.createElement('b'),cnt=document.createElement('span');src.textContent=(c.icon?'':'✧ ')+who(c.source);if(c.icon){const im=document.createElement('img');im.alt='';im.src=c.icon;head.append(im)}
 const meta=[];if(c.status&&STATUS[c.status]&&!(slim&&c.status==='info'))meta.push(`<em class="st ${STATUS[c.status][1]}">${STATUS[c.status][0]}</em>`);meta.push(hhmm(c.time));if(queue.length>1)meta.push('1 de '+queue.length);cnt.innerHTML=meta.join(' · ');head.append(src,cnt);
 const h=document.createElement('h3');h.textContent=c.title||'';
 const body=document.createElement('div');body.className='body';if(c.node)body.append(c.node);else body.textContent=c.text||'';
 const foot=document.createElement('footer');
 const btn=(label,fn,cls='')=>{const b=document.createElement('button');b.className='btn '+cls;b.textContent=label;b.onclick=fn;foot.append(b);return b};
 const more=()=>expand(el,who(c.source),c.title,`<p class="nx-long">${esc(c.text)}</p>`,[...(c.actions||[]),{label:'🔊 Ler',fn:()=>NX.speak(spoken(c))}]);
 for(const a of(!slim||c.kind==='media'||c.status==='fail'?c.actions||[]:[])){const b=btn(a.label,()=>{if(a.sure&&!b.dataset.sure){b.dataset.sure='1';b.textContent=a.sure;setTimeout(()=>{delete b.dataset.sure;b.textContent=a.label},4000);return}/* a form that refuses (returns false) stays open with what was typed */if(a.form){if(a.fn()!==false)close();return}if(a.keep!==true)close();a.fn&&a.fn()},a.primary?'primary':'');if(a.aria)b.setAttribute('aria-label',a.aria);if(a.svg)b.innerHTML=`<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${a.svg}"/></svg>`}
 if(!slim){if(c.text&&c.kind!=='edit'){btn('🔊 Ler',()=>NX.speak(spoken(c)));btn('⤢ Detalhes',more)}btn(queue.length>1?'Próximo':'Fechar',close)}
 el.append(head);if(c.title)el.append(h);if(c.node||c.text)el.append(body);if(foot.children.length)el.append(foot);
 if(c.text&&c.kind!=='edit')el._detail=more;
 /* touch opens, swipe to the side or up sends it away */
 let from=null,dx=0,dy=0;const tap=c.kind==='app'?()=>{close();c.open&&c.open()}:slim&&c.text?more:null;
 el.addEventListener('pointerdown',e=>{finger=true;if(e.target.closest('button,input,textarea,select'+(slim?'':',.body'))||pinch.size>1)return;from={x:e.clientX,y:e.clientY};dx=dy=0;try{el.setPointerCapture(e.pointerId)}catch(_){}});
 el.addEventListener('pointermove',e=>{if(!from||pinch.size>1)return;dx=e.clientX-from.x;dy=slim?Math.min(0,e.clientY-from.y):0;const far=Math.max(Math.abs(dx),-dy);el.style.transform=`translate(${dx}px,${dy}px)`;el.style.opacity=String(1-Math.min(.8,far/320))});
 const up=e=>{finger=false;if(!from)return;from=null;if(e.type==='pointerup'&&pinch.size<2){if(Math.abs(dx)>100||dy<-46)return close();if(tap&&Math.abs(dx)<9&&dy>-9){el.style.transform=el.style.opacity='';return tap()}}el.style.transform='';el.style.opacity=''};
 el.addEventListener('pointerup',up);el.addEventListener('pointercancel',up);
 deck.append(el);
 if(TIMED.has(c.kind)&&el.animate){const bar=document.createElement('i');bar.className='nx-time';el.append(bar);clock=bar.animate([{transform:'scaleX(1)'},{transform:'scaleX(0)'}],{duration:life(c),fill:'forwards'});const mine=clock;mine.onfinish=()=>{if(clock===mine)close()};if(held())mine.pause()}
}
function close(){const el=deck.firstElementChild;if(el&&el._out)return;
 // closed by the person: the field lets go, and what was only a new version of this same card goes with it
 if(typingIn(deck))document.activeElement.blur();const c=queue[0];if(c&&c.key){waiting.delete('drop:'+c.key);const w=waiting.get('push:'+c.key);if(w&&w.mid===c.mid)waiting.delete('push:'+c.key)}clock?.cancel();clock=null;finger=false;queue.shift();if(el&&el.animate&&!reduced.matches){el._out=true;const push=el.classList.contains('push');el.animate([{opacity:1},{opacity:0,transform:push?'translateY(-130%)':'translateY(-14px) scale(.97)'}],{duration:push?340:280,easing:'ease-in',fill:'forwards'}).onfinish=()=>{if(deck.firstElementChild===el)renderDeck()}}else renderDeck()}
function push(card,first){card.time=card.time||Date.now();
 const old=card.key?queue.findIndex(q=>q.key===card.key):-1;if(old===0&&later(deck,'push:'+card.key,()=>push(card,first),card.mid))return;
 if(old>=0){queue[old]=card;remember(card);if(PLOP.has(card.kind))plop();if(old===0)renderDeck();return}
 // the card being written in stays in front
 remember(card);if(first&&!(queue[0]&&!TIMED.has(queue[0].kind)&&TIMED.has(card.kind)))queue.splice(typingIn(deck)?1:0,0,card);else queue.push(card);
 while(queue.length>12){const i=queue.findIndex((q,k)=>k>0&&TIMED.has(q.kind));queue.splice(i>0?i:queue.length-1,1)}if(PLOP.has(card.kind))plop();renderDeck()}

/* ---------- the soft "plop" of a drop, made here: no file, no network ---------- */
const PLOP=new Set(['notify','app','sched','approve']);let audio=null,plopAt=0,plopOn=true;try{plopOn=localStorage.getItem('nx-plop')!=='off'}catch(_){}
function plop(test){
 const now=Date.now();if(!test){if(!plopOn||document.hidden||now-plopAt<700)return false;const mic=$('cmdMic').classList;if(NX.listening&&!(mic.contains('wake')&&!mic.contains('on')))return false} // never over a request being recorded
 plopAt=now;window.NXplop.n++;
 try{audio=audio||new(window.AudioContext||window.webkitAudioContext)();if(audio.state==='suspended')audio.resume();
  const t=audio.currentTime+.01,o=audio.createOscillator(),g=audio.createGain(),f=audio.createBiquadFilter();f.type='lowpass';f.frequency.value=1500;o.type='sine';
  o.frequency.setValueAtTime(230,t);o.frequency.exponentialRampToValueAtTime(690,t+.075);o.frequency.exponentialRampToValueAtTime(560,t+.2);
  g.gain.setValueAtTime(.0001,t);g.gain.exponentialRampToValueAtTime(.34,t+.012);g.gain.exponentialRampToValueAtTime(.0001,t+.22);
  o.connect(f);f.connect(g);g.connect(audio.destination);o.start(t);o.stop(t+.25)}catch(_){}
 return true}
window.NXplop={n:0,play:()=>plop(true),get on(){return plopOn},set on(v){plopOn=!!v;try{localStorage.setItem('nx-plop',v?'on':'off')}catch(_){}}};

/* ---------- notifications of the tablet's own apps ---------- */
function note(v){const app=v.app||'Aplicativo',base={key:'note:'+v.key,source:app,icon:/^data:image\//.test(v.icon||'')?v.icon:'',title:v.title||app,text:v.text||''};
 if(v.media){const op=o=>()=>NX.nativeSend('note_media',{key:v.key,op:o});return{...base,key:'media:'+v.package,kind:'media',actions:[{label:'',svg:'M6 5v14M19 5 9 12l10 7z',aria:'Anterior',keep:true,fn:op('prev')},{label:'',svg:'M8 5v14M16 5v14',aria:'Pausar',fn:op('pause')},{label:'',svg:'M18 5v14M5 5l10 7-10 7z',aria:'Próxima',keep:true,fn:op('next')}]}}
 return{...base,kind:'app',time:v.at,open:()=>NX.nativeSend('note_open',{key:v.key,package:v.package})}}
hooks.push((type,v)=>{
 if(type==='tablet_note'){if(v&&v.key)push(note(v));return true}
 if(type==='tablet_notes'){const by=new Map();for(const x of Array.isArray(v)?v:[]){if(!by.has(x.package))by.set(x.package,[]);by.get(x.package).push(x)}
  for(const l of by.values())if(l.length===1)push(note(l[0]));else push({...note(l[l.length-1]),title:l.length+' notificações enquanto você estava fora',text:l.map(x=>'• '+x.title+(x.text?': '+x.text:'')).join('\n')});return true}
 if(type==='status'||type==='resumed')NX.nativeSend('notes_waiting');return false});
window.NXcards={
 notify(list){const groups=new Map();for(const n of(list||[]).slice(0,20)){const k=n.source||'Agentes';if(!groups.has(k))groups.set(k,[]);groups.get(k).push(n)}
  for(const [src,items] of groups){const go=[{label:'Abrir painel',fn:()=>NX.showView('dashboard')}];
   if(items.length===1)push({kind:'notify',source:src,title:items[0].title,text:items[0].text,status:items[0].status||'info',actions:[{label:'Abrir origem',primary:true,fn:()=>whence(items[0])},...go]});
   else push({kind:'notify',source:src,title:items.length+' novidades',text:items.map(n=>'• '+n.title+(n.text?' — '+n.text:'')).join('\n'),status:'info',actions:go})}},
 answer(question,text,provider,ok,efemero){text=String(text||'').trim();if(!text)return;if(provider==='NEXUS'&&text.length<90&&ok!==false)return;
  push({kind:'answer',source:provider||'NEXUS',title:String(question||'').slice(0,140),text,status:ok===false?'fail':'done',efemero},true)},
 push,clear(){if(typingIn(deck))document.activeElement.blur();waiting.delete('deck');for(const q of queue)if(q.key){waiting.delete('push:'+q.key);waiting.delete('drop:'+q.key)}queue=[];renderDeck()},close,get size(){return queue.length},get history(){return history}
};
/* bell with the history */
const bell=document.createElement('button');bell.id='nxBell';bell.type='button';bell.setAttribute('aria-label','Histórico de notificações');bell.innerHTML='<span>🔔</span><b hidden></b>';document.body.append(bell);
let unread=0;function syncBell(){const b=bell.querySelector('b');b.hidden=!unread;b.textContent=unread>9?'9+':String(unread)}
bell.onclick=()=>{unread=0;syncBell();const groups=new Map();for(const h of history){const k=new Date(h.time).toLocaleDateString('pt-BR');if(!groups.has(k))groups.set(k,[]);groups.get(k).push(h)}
 const html=history.length?[...groups].map(([d,items])=>`<h4>${esc(d)}</h4>`+items.map((h,i)=>`<div class="nx-hist" data-h="${history.indexOf(h)}"><small>${esc(hhmm(h.time))} · ${esc(who(h.source))}${h.status&&STATUS[h.status]?` · <em class="st ${STATUS[h.status][1]}">${STATUS[h.status][0]}</em>`:''}</small><b>${esc(h.title||'')}</b><p>${esc(h.text||'')}</p><button class="btn small" data-say="${history.indexOf(h)}">🔊 Ler</button></div>`).join('')).join(''):'<p class="nx-long">Nenhuma notificação ainda.</p>';
 const box=expand(bell,'Histórico','Notificações recebidas',html,[{label:'Ler todas',fn:()=>NX.speak(history.slice(0,10).map(h=>who(h.source)+'. '+spoken(h)).join(' '))},{label:'Limpar histórico',fn:()=>{history=[];try{localStorage.setItem(HKEY,'[]')}catch(_){}collapse()}}]);
 box.querySelectorAll('[data-say]').forEach(b=>b.onclick=()=>{const h=history[+b.dataset.say];if(h)NX.speak(spoken(h))});};
syncBell();
/* universal expansion: pinch out on a card, pinch in or ⤡ to return */
const ov=document.createElement('div');ov.id='nxExpand';ov.hidden=true;ov.innerHTML='<div class="nx-x-back"></div><section class="nx-x" role="dialog" aria-modal="true"><header><b></b><span></span><button class="btn small nx-x-close" aria-label="Recolher">⤡ Recolher</button></header><h2></h2><div class="nx-x-body"></div><footer></footer></section>';document.body.append(ov);
let origin=null,scrollKeep=null;
function expand(fromEl,source,title,html,actions){
 const box=ov.querySelector('.nx-x');ov.querySelector('header b').textContent='✧ '+who(source);ov.querySelector('h2').textContent=title||'';ov.querySelector('.nx-x-body').innerHTML=html;
 const f=ov.querySelector('footer');f.replaceChildren();for(const a of(actions||[])){const b=document.createElement('button');b.className='btn'+(a.primary?' primary':'');b.textContent=a.label;b.onclick=()=>{a.fn&&a.fn()};f.append(b)}
 origin=fromEl;const sc=fromEl?.closest('.workspace,.dashboard-view');scrollKeep=sc?[sc,sc.scrollTop]:null;ov.hidden=false;
 if(fromEl&&box.animate&&!reduced.matches){const a=fromEl.getBoundingClientRect(),b=box.getBoundingClientRect();
  box.animate([{transform:`translate(${a.left-b.left}px,${a.top-b.top}px) scale(${a.width/b.width},${a.height/b.height})`,opacity:.6,filter:'brightness(1.6)'},{transform:'none',opacity:1,filter:'none'}],{duration:460,easing:'cubic-bezier(.2,.85,.2,1)'});
  ov.querySelector('.nx-x-back').animate([{opacity:0},{opacity:1}],{duration:400})}
 return box}
function collapse(){if(ov.hidden)return;if(typingIn(ov))document.activeElement.blur();const box=ov.querySelector('.nx-x'),done=()=>{ov.hidden=true;if(scrollKeep)scrollKeep[0].scrollTop=scrollKeep[1]};
 if(origin&&origin.isConnected&&box.animate&&!reduced.matches){const a=origin.getBoundingClientRect(),b=box.getBoundingClientRect();
  box.animate([{transform:'none',opacity:1},{transform:`translate(${a.left-b.left}px,${a.top-b.top}px) scale(${a.width/b.width},${a.height/b.height})`,opacity:.3}],{duration:380,easing:'cubic-bezier(.4,0,.6,1)'}).onfinish=done}else done()}
ov.querySelector('.nx-x-close').onclick=collapse;ov.querySelector('.nx-x-back').onclick=collapse;
window.NXexpand={open:expand,close:collapse,get open_(){return !ov.hidden}};
const pinch=new Map();let pinchEl=null,pinch0=0;
const dist=()=>{const[a,b]=[...pinch.values()];return Math.hypot(a.x-b.x,a.y-b.y)};
document.addEventListener('pointerdown',e=>{if(e.pointerType==='mouse')return;const t=ov.hidden?e.target.closest('[data-x]'):e.target.closest('#nxExpand');if(!t)return;
 pinch.set(e.pointerId,{x:e.clientX,y:e.clientY});if(pinch.size===2){pinchEl=t;pinch0=dist()}},true);
document.addEventListener('pointermove',e=>{if(!pinch.has(e.pointerId))return;pinch.set(e.pointerId,{x:e.clientX,y:e.clientY});if(pinch.size!==2||!pinchEl)return;
 const d=dist(),r=d/Math.max(1,pinch0);
 if(ov.hidden&&r>1.3&&d-pinch0>60){const el=pinchEl;pinchEl=null;openDetail(el)}
 else if(!ov.hidden&&r<.75&&pinch0-d>50){pinchEl=null;pinchClose(e.target)}},true);
/* Pinching in closes what is open, anywhere: details, dialog, notification, list, and at last the panel, which gives the symbol back.
   Touch events are used because Android cancels the pointer ones as soon as a list starts to scroll. A request for authorization is never closed this way. */
let squeeze=null,closedAt=0;
function pinchClose(t){
 const shut=()=>{closedAt=Date.now();return true};if(Date.now()-closedAt<500)return false;
 if(!ov.hidden){collapse();return shut()}
 const m=$('modalBack');if(m&&getComputedStyle(m).display!=='none'){m.style.display='none';return shut()}
 const c=queue[0];if(c&&c.kind!=='approve'&&(t?.closest('#nxCards')||TIMED.has(c.kind)&&!(NX.view==='universe'&&window.NXScene?.open))){close();return shut()}
 const l=$('oniList');if(l&&!l.hidden){l.querySelector('header button').click();return shut()}
 if(NX.view!=='universe'){NX.showView('universe');return shut()}
 return false} // on the symbol, the scene itself closes the neural net
/* ---------- Neural Collapse: the page follows the fingers into the core of OFOM ----------
   Only transform and opacity of one layer change; the canvas, the symbol and the layout are not touched until the page is gone.
   The page shrinks towards the fixed centre of the symbol, which appears behind it. Letting go before the limit gives the page back as it was. */
const gap=e=>Math.hypot(e.touches[0].clientX-e.touches[1].clientX,e.touches[0].clientY-e.touches[1].clientY);
const LIMIT=.42,SHRINK=.62,DONE_MS=440,BACK_MS=260;let fold=null,foldRaf=0;window.NXkept={};
const onlyPage=t=>NX.view!=='universe'&&ov.hidden&&getComputedStyle($('modalBack')).display==='none'&&!t?.closest('#nxCards')&&($('oniList')?.hidden??true);
const shape=p=>({transform:`scale(${(1-SHRINK*p).toFixed(4)})`,opacity:String(Math.round((1-.45*p)*1000)/1000)});
function foldStart(d){
 const el=$(NX.view+'View');if(!el||!scene||reduced.matches||fold)return false;const c=scene.core(),b=el.getBoundingClientRect();
 fold={el,view:NX.view,d,p:0,top:el.scrollTop};el.style.willChange='transform,opacity';el.style.transformOrigin=(c.x-b.left)+'px '+(c.y-b.top)+'px';document.body.classList.add('nx-fold');return true}
function foldDraw(){foldRaf=0;if(!fold||fold.end)return;Object.assign(fold.el.style,shape(fold.p));scene.peek(Math.min(1,fold.p*1.5))}
function foldMove(d){fold.p=clamp((1-d/fold.d)/.72,0,1);if(!foldRaf)foldRaf=requestAnimationFrame(foldDraw);if(fold.p>=LIMIT)foldEnd(true)}
function foldClear(f){f.el.style.willChange=f.el.style.transform=f.el.style.transformOrigin=f.el.style.opacity='';document.body.classList.remove('nx-fold')}
function foldEnd(go){
 const f=fold;if(!f||f.end)return;f.end=true;cancelAnimationFrame(foldRaf);foldRaf=0;const ms=go?DONE_MS:BACK_MS,from=f.p,t0=performance.now();
 const a=f.el.animate([shape(from),go?{transform:'scale(.03)',opacity:'0'}:{transform:'none',opacity:'1'}],{duration:ms,easing:go?'cubic-bezier(.45,0,.25,1)':'cubic-bezier(.2,.8,.2,1)',fill:'forwards'});
 const light=now=>{if(fold!==f)return;const k=Math.min(1,(now-t0)/ms),v=Math.min(1,from*1.5);scene.peek(go?v+(1-v)*Math.min(1,k*1.35):v*(1-k));if(k<1)requestAnimationFrame(light)};requestAnimationFrame(light);
 let over=false;const done=()=>{if(over)return;over=true;fold=null;if(go){closedAt=Date.now();NXkept[f.view]=f.top;if(NX.view===f.view)NX.showView('universe',true)}a.cancel();foldClear(f);scene.peek(-1);if(go){document.body.classList.add('nx-home-in');setTimeout(()=>document.body.classList.remove('nx-home-in'),320)}};
 a.onfinish=done;a.oncancel=done;setTimeout(done,ms+400)} // the second way out: a tab put to sleep in the middle never leaves the page half closed
/* Two fingers on a page never scroll it. Once Android starts a scroll it reports the fingers only five times a second, and the page would follow them in jumps. */
$('mainPanel').addEventListener('touchstart',e=>{if(e.touches.length===2&&NX.view!=='universe'&&e.cancelable)e.preventDefault()},{passive:false});
document.addEventListener('touchstart',e=>{if(e.touches.length===2){squeeze={d:gap(e),t:e.target}}else{squeeze=null;if(fold&&!fold.end)foldEnd(false)}},{capture:true,passive:true});
document.addEventListener('touchmove',e=>{if(e.touches.length!==2)return;const d=gap(e);if(fold){if(!fold.end)foldMove(d);return}if(!squeeze)return;if(d>squeeze.d){squeeze.d=d;return}
 // closing starts only when the fingers clearly come together; opening them on a card still expands the card
 if(squeeze.d-d>16&&d<squeeze.d*.94&&Date.now()-closedAt>500&&onlyPage(squeeze.t)&&foldStart(squeeze.d)){squeeze=null;pinchEl=null;foldMove(d);return}
 if(d<squeeze.d*.72&&squeeze.d-d>50){const t=squeeze.t;squeeze=null;pinchClose(t)}},{capture:true,passive:true});
const foldUp=e=>{if(e.touches.length<2){squeeze=null;if(fold&&!fold.end)foldEnd(false)}};document.addEventListener('touchend',foldUp,{capture:true,passive:true});document.addEventListener('touchcancel',foldUp,{capture:true,passive:true});
window.NXfold={get state(){return fold?{p:fold.p,end:!!fold.end,view:fold.view}:null},LIMIT};
window.NXpinchClose=pinchClose;
const endP=e=>{pinch.delete(e.pointerId);if(pinch.size<2)pinchEl=null};
['pointerup','pointercancel'].forEach(k=>document.addEventListener(k,endP,true));
function openDetail(el){if(el._detail)return el._detail();const fn=DETAIL[el.dataset.x];if(fn)fn(el)}
document.addEventListener('click',e=>{const b=e.target.closest('.nx-xbtn');if(!b)return;e.stopPropagation();openDetail(b.closest('[data-x]'))},true);
document.addEventListener('keydown',e=>{if(e.key==='Escape'&&!ov.hidden)collapse()});
const DETAIL={};
function ago(t){const m=Math.max(0,Math.round((Date.now()-t)/60000));return m<1?'agora há pouco':m<60?'há '+m+' min':'há '+Math.round(m/60)+' h'}
function starCard(s){
 if(s.page){const[v,name,what]=s.page;push({kind:'star',source:'Página da OFOM',title:name,text:what,actions:[{label:'Abrir',primary:true,fn:()=>NX.showView(v)}]},true);return}
 if(s.usage){push({kind:'star',source:'Apps em uso',title:'Mostrar os apps abertos nas estrelas',text:'Para as estrelas mostrarem os apps que estão rodando, o Android pede que você libere o “Acesso ao uso” para a OFOM. Toque em Ativar e ligue a OFOM na lista.',actions:[{label:'Ativar',primary:true,fn:()=>NX.nativeSend('permission',{which:'usage'})}]},true);return}
 const a=s.app;const parts=[a.category?'Tipo: '+a.category+'.':'',a.system?'App que veio com o tablet.':'App que você instalou.','Usado '+ago(a.last)+(a.minutes?', '+a.minutes+' min na tela hoje.':'.')];
 push({kind:'star',source:'App em uso',title:a.label,text:parts.filter(Boolean).join(' '),actions:[{label:'Abrir',primary:true,fn:()=>NX.nativeSend('open_app',{package:a.package})},{label:'Fechar',fn:()=>NX.nativeSend('app_close',{package:a.package})}]},true);
}
window.NXring={surface:()=>scene?scene.surface().map(p=>({key:p.s.key,cat:p.s.cat,label:p.s.label,x:p.x,y:p.y,front:p.front,live:p.s.live})):[],placed:()=>spots().map(p=>({x:p.x,y:p.y,label:p.s.label||p.s.item?.text||(p.s.add?'+':''),kind:p.s.app?'app':p.s.page?'page':p.s.item?'sched':p.s.add?'add':p.s.usage?'usage':'star'}))};
let runTimer=0;function askRunning(){NX.nativeSend('running_list');clearTimeout(runTimer);runTimer=setTimeout(()=>{if(NX.view==='universe'&&!document.hidden)askRunning()},60000)}
hooks.push((type,v)=>{if(type==='running'){running={granted:!!v?.granted,apps:Array.isArray(v?.apps)?v.apps:[]};syncAppStars();return true}
 if(type==='status'||type==='resumed')askRunning();return false});

/* ---------- scheduled actions ---------- */
const WD=['segunda','terça','quarta','quinta','sexta','sábado','domingo'],repDays=r=>String(r||'').split(':')[1]?.split(',').map(Number)||[];
// Saved values: once, daily, weekdays, week:1,4 (1 = segunda) and month:5. One that is not known here is shown as it is, never as "todo dia".
function repName(it){const r=it.repeat||'daily',l=/^(week|month):/.test(r)?repDays(r).map(n=>r[0]==='w'?WD[n-1]:n):[],s=l.length>1?l.slice(0,-1).join(', ')+' e '+l[l.length-1]:l.join('');
 return r==='daily'?'todo dia':r==='weekdays'?'dias úteis':r==='once'?'uma vez':r==='week:6,7'?'fins de semana':r[0]==='w'&&s?(repDays(r)[0]>5?'todo ':'toda ')+s:r[0]==='m'&&s?'todo dia '+s+' do mês':'repetição '+r}
function editSched(item){
 const f=document.createElement('div'),it=item||{text:'',time:'08:00',repeat:'daily',date:'',enabled:true};
 const today=new Date(),iso=today.getFullYear()+'-'+String(today.getMonth()+1).padStart(2,'0')+'-'+String(today.getDate()).padStart(2,'0');
 f.innerHTML='<label for="sqText">O que a OFOM deve fazer</label><textarea id="sqText" rows="3" maxlength="600" placeholder="Ex.: me diga o tempo em São Paulo e meus compromissos de hoje"></textarea>'+
  '<div class="row"><div><label for="sqTime">Horário</label><input id="sqTime" type="time"></div><div><label for="sqRep">Repetir</label><select id="sqRep"><option value="daily">Todo dia</option><option value="weekdays">Dias úteis</option><option value="week">Dias da semana</option><option value="month">Dia do mês</option><option value="once">Uma vez</option></select></div></div>'+
  '<div id="sqWeekBox" class="row" role="group" aria-label="Dias da semana" style="flex-wrap:wrap">'+WD.map((d,i)=>`<label style="flex:0 0 auto"><input type="checkbox" value="${i+1}" style="width:auto;margin-right:6px">${d}</label>`).join('')+'</div>'+
  '<div id="sqMonthBox"><label for="sqMonth">Dia do mês (1 a 31; dois ou mais, separe com vírgula)</label><input id="sqMonth" type="text" inputmode="numeric" maxlength="40"><small>Em mês sem esse dia, uso o último dia do mês.</small></div>'+
  '<div id="sqDateBox"><label for="sqDate">Data</label><input id="sqDate" type="date"></div><label><input id="sqOn" type="checkbox" style="width:auto;margin-right:6px">Ligada</label>';
 const q=s=>f.querySelector(s);q('#sqText').value=it.text;q('#sqTime').value=it.time;q('#sqRep').value=String(it.repeat||'daily').split(':')[0];if(/^week:/.test(it.repeat))for(const b of f.querySelectorAll('#sqWeekBox input'))b.checked=repDays(it.repeat).includes(+b.value);q('#sqMonth').value=/^month:/.test(it.repeat)?repDays(it.repeat).join(', '):String(today.getDate());q('#sqDate').value=it.date||iso;q('#sqOn').checked=it.enabled!==false;
 const syncDate=()=>{const r=q('#sqRep').value;q('#sqDateBox').hidden=r!=='once';q('#sqWeekBox').style.display=r==='week'?'':'none';q('#sqMonthBox').hidden=r!=='month'};q('#sqRep').onchange=syncDate;syncDate();
 const save=()=>{let rep=q('#sqRep').value;
  if(rep==='week'){const d=[...f.querySelectorAll('#sqWeekBox input:checked')].map(b=>b.value);if(!d.length){NX.toast('Marque pelo menos um dia da semana.');return false}rep='week:'+d.join(',')}
  if(rep==='month'){const d=q('#sqMonth').value.split(/[^\d]+/).filter(Boolean).map(Number);if(!d.length||d.some(n=>n<1||n>31)){NX.toast('Escreva o dia do mês, de 1 a 31.');return false}rep='month:'+[...new Set(d)].sort((a,b)=>a-b).join(',')}
  const out={id:it.id||'',text:q('#sqText').value.trim(),time:q('#sqTime').value,repeat:rep,date:q('#sqDate').value,enabled:q('#sqOn').checked};
  if(!out.text){NX.toast('Escreva o que a OFOM deve fazer.');return false}
  if(!NX.nativeSend('sched_save',{item:out}))NX.toast('Abra a OFOM no tablet para agendar.');else NX.toast('Ação agendada.');return true};
 const actions=[{label:'Salvar',primary:true,form:true,fn:save}];
 if(item){actions.push({label:'Testar agora',fn:()=>{NX.nativeSend('sched_run',{id:item.id});NX.toast('Executando…')}});actions.push({label:'Excluir',sure:'Excluir mesmo?',fn:()=>NX.nativeSend('sched_delete',{id:item.id})})}
 push({kind:'edit',source:'Ação agendada',title:item?'Editar ação da estrela':'Nova ação agendada',node:f,actions},true);
 setTimeout(()=>q('#sqText').focus(),80);
}
window.NXsched={edit:editSched,get items(){return sched.items}};
hooks.push((type,v)=>{
 if(type==='sched'){sched={items:Array.isArray(v?.items)?v.items:[],results:Array.isArray(v?.results)?v.results:[]};syncActionStars();
  if(sched.results.length){const doNow=r=>r.missed&&sched.items.some(i=>i.id===r.action)?[{label:'Fazer agora',primary:true,fn:()=>{NX.nativeSend('sched_run',{id:r.action});NX.toast('Executando…')}}]:undefined,rest=sched.results.slice(5);
   if(rest.length)push({kind:'sched',source:'Ação agendada',title:'Mais '+rest.length+(rest.length===1?' resultado':' resultados'),text:rest.map(r=>'• '+r.title+' — '+r.text).join('\n')});
   for(const r of sched.results.slice(0,5).reverse())push({kind:'sched',source:r.missed?'Ação agendada · não rodou':'Ação agendada',title:r.title,text:r.text,ask:!r.missed,status:r.missed?'fail':undefined,actions:doNow(r)});NX.nativeSend('sched_seen')}
  if(NX.view==='dashboard')window.NXboard(NX.snapshot);return true}
 if(type==='sched_changed'){NX.nativeSend('sched_list');return true}
 if(type==='agent_reply'&&String(v?.request_id||'').startsWith('sched-')){setTimeout(()=>NX.nativeSend('sched_list'),400);return false}
 if(type==='status'&&!askedSched){askedSched=true;NX.nativeSend('sched_list');return false}
 if(type==='resumed'){NX.nativeSend('sched_list');wakeRing();return false}
 return false});
let askedSched=false;

/* ---------- particle transitions ---------- */
const mc=document.createElement('canvas');mc.id='nxMorph';mc.setAttribute('aria-hidden','true');document.body.append(mc);
let palette=['#c1440e','#e27b58','#a0522d','#f0a070','#7a2e14','#d9895b'];
(()=>{if(!MARS)return;const im=new Image();im.onload=()=>{try{const c=document.createElement('canvas');c.width=48;c.height=24;const g=c.getContext('2d');g.drawImage(im,0,0,48,24);const d=g.getImageData(0,0,48,24).data,out=[];for(let i=0;i<d.length;i+=4*7)out.push(`rgb(${Math.min(255,d[i]*1.25)|0},${Math.min(255,d[i+1]*1.2)|0},${Math.min(255,d[i+2]*1.15)|0})`);if(out.length>8)palette=out;const m=document.createElement('canvas');m.width=256;m.height=128;m.getContext('2d').drawImage(im,0,0,256,128);document.documentElement.style.setProperty('--mars-mini','url('+m.toDataURL('image/jpeg',.85)+')')}catch(_){}};im.src=MARS})();
const COOL=['#9fe6ff','#2bbce9','#e8f7ff','#62d3ff','#ffb48a','#7fb8ff'];
function shapeOf(view){
 if(view==='universe'){const r=planet.getBoundingClientRect();return r.width>40?{circle:r}:null}
 const s=$(view+'View');if(!s||!s.offsetParent)return null;
 const els=[...s.querySelectorAll('.nx-col,.nx-card,.dash-card,.set,.month-grid,.panel-top,.direct-top,h1,h2,.file-row,.native-app-row')].map(e=>e.getBoundingClientRect()).filter(r=>r.width>24&&r.height>14&&r.bottom>0&&r.top<innerHeight&&r.right>0&&r.left<innerWidth).slice(0,36);
 if(!els.length){const r=s.getBoundingClientRect();if(r.width>40)els.push(r)}
 return els.length?{rects:els}:null;
}
window.NXrects=shapeOf;
function pick(sh){
 if(!sh)return{x:innerWidth/2+(Math.random()-.5)*200,y:innerHeight/2+(Math.random()-.5)*120};
 if(sh.circle){const r=sh.circle,a=Math.random()*6.2832,d=Math.sqrt(Math.random())*r.width/2;return{x:r.left+r.width/2+Math.cos(a)*d,y:r.top+r.height/2+Math.sin(a)*d}}
 const r=sh.rects[(Math.random()*sh.rects.length)|0];
 if(Math.random()<.68){const p=Math.random()*2*(r.width+r.height);if(p<r.width)return{x:r.left+p,y:r.top};if(p<2*r.width)return{x:r.left+p-r.width,y:r.bottom};const q=p-2*r.width;return q<r.height?{x:r.left,y:r.top+q}:{x:r.right,y:r.top+q-r.height}}
 return{x:r.left+Math.random()*r.width,y:r.top+Math.random()*r.height};
}
let morphRun=0;
window.NXmorph=(from,to,first,fromShape)=>{
 if(from==='universe'){const s=planet.getBoundingClientRect();fromShape={circle:first.width>40?{left:first.left+first.width*.02,top:first.top+first.height*.02,width:first.width*.96,height:first.height*.96}:s};
  const gh=document.createElement('div');gh.className='nx-ghost';const c=fromShape.circle;Object.assign(gh.style,{left:c.left+'px',top:c.top+'px',width:c.width+'px',height:c.height+'px'});document.body.append(gh);
  gh.animate([{opacity:1,transform:'scale(1)',filter:'blur(0)'},{opacity:0,transform:'scale(1.07)',filter:'blur(6px)'}],{duration:520,easing:'ease-in'}).onfinish=()=>gh.remove()}
 const target=to==='universe'?wrap:$(to+'View');
 if(target)target.style.opacity='0';
 requestAnimationFrame(()=>{
  const toShape=shapeOf(to);cancelAnimationFrame(morphRun);
  const dpr=Math.min(devicePixelRatio||1,1.5);mc.width=Math.round(innerWidth*dpr);mc.height=Math.round(innerHeight*dpr);const g=mc.getContext('2d');g.setTransform(dpr,0,0,dpr,0,0);
  const N=window.NXlow?380:innerWidth*innerHeight<700000?700:1000,ps=[];
  const fromCol=from==='universe'?palette:COOL,toCol=to==='universe'?palette:COOL;
  for(let i=0;i<N;i++){const a=pick(fromShape),b=pick(toShape),mx=(a.x+b.x)/2,my=(a.y+b.y)/2,dx=b.x-a.x,dy=b.y-a.y,len=Math.hypot(dx,dy)||1,sw=(Math.random()-.5)*Math.min(260,len*.55);
   ps.push({a,b,cx:mx-dy/len*sw,cy:my+dx/len*sw,d:Math.random()*.28,s:.9+Math.random()*1.9,c1:fromCol[(Math.random()*fromCol.length)|0],c2:toCol[(Math.random()*toCol.length)|0]})}
  const t0=performance.now(),T=1150,ease=p=>p<.5?4*p*p*p:1-Math.pow(-2*p+2,3)/2;let shown=false;
  const step=now=>{const t=(now-t0)/T;g.clearRect(0,0,innerWidth,innerHeight);g.globalCompositeOperation='lighter';
   for(const p of ps){const q=clamp((t-p.d)/.7,0,1),e=ease(q),u=1-e,x=u*u*p.a.x+2*u*e*p.cx+e*e*p.b.x,y=u*u*p.a.y+2*u*e*p.cy+e*e*p.b.y;
    g.globalAlpha=clamp(q<.08?q*12:1,0,1)*clamp((1.08-t)*3,0,1);g.fillStyle=q<.55?p.c1:p.c2;const s=p.s*(1+Math.sin(q*3.14)*.9);g.beginPath();g.arc(x,y,s/2,0,6.2832);g.fill();if(p.s>2.2){g.globalAlpha*=.25;g.beginPath();g.arc(x,y,s*1.8,0,6.2832);g.fill()}}
   if(!shown&&t>.55&&target){shown=true;target.style.opacity='';target.animate([{opacity:0,transform:'scale(.985)'},{opacity:1,transform:'none'}],{duration:520,easing:'cubic-bezier(.2,.8,.2,1)'})}
   if(t<1.1)morphRun=requestAnimationFrame(step);else{g.clearRect(0,0,innerWidth,innerHeight);if(target)target.style.opacity='';if(to==='universe')wakeRing()}};
  morphRun=requestAnimationFrame(step);
 });
};

/* ---------- board ---------- */
const money=v=>typeof v==='number'?v.toLocaleString('pt-BR',{style:'currency',currency:'BRL',maximumFractionDigits:v>=1000?0:2}):'—';
function bars(series){const s=series.filter(x=>typeof x.value==='number').slice(-14);if(s.length<2)return'';const W=280,H=96,max=Math.max(1,...s.map(x=>x.value)),bw=W/s.length;
 return `<svg viewBox="0 0 ${W} ${H+16}" role="img" aria-label="Gráfico de barras, ${s.length} dias, máximo ${money(max)}"><defs><linearGradient id="nxb" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#5fe2ff"/><stop offset="1" stop-color="#1a6fae"/></linearGradient></defs>`+
 s.map((x,i)=>{const h=Math.max(2,x.value/max*(H-14));return `<rect x="${(i*bw+bw*.18).toFixed(1)}" y="${(H-h).toFixed(1)}" width="${(bw*.64).toFixed(1)}" height="${h.toFixed(1)}" rx="3" fill="url(#nxb)"><title>${esc(x.date)}: ${esc(money(x.value))}</title></rect>`}).join('')+
 `<text x="0" y="${H+13}" fill="#7f9fb8" font-size="10">${esc(String(s[0].date).slice(5).split('-').reverse().join('/'))}</text><text x="${W}" y="${H+13}" fill="#7f9fb8" font-size="10" text-anchor="end">${esc(String(s[s.length-1].date).slice(5).split('-').reverse().join('/'))}</text></svg>`}
function line(series,fmt){const s=series.filter(x=>typeof x.value==='number').slice(-14);if(s.length<2)return'';const W=280,H=90,max=Math.max(1,...s.map(x=>x.value)),min=Math.min(...s.map(x=>x.value)),k=(H-16)/Math.max(1,max-min);
 const pts=s.map((x,i)=>[i*(W-8)/(s.length-1)+4,H-6-(x.value-min)*k]);const d='M'+pts.map(p=>p[0].toFixed(1)+' '+p[1].toFixed(1)).join(' L'),last=pts[pts.length-1];
 return `<svg viewBox="0 0 ${W} ${H+16}" role="img" aria-label="Gráfico de linha, ${s.length} dias"><defs><linearGradient id="nxl" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ff8a5c" stop-opacity=".45"/><stop offset="1" stop-color="#ff8a5c" stop-opacity="0"/></linearGradient></defs><path d="${d} L${last[0]} ${H} L4 ${H} Z" fill="url(#nxl)"/><path d="${d}" fill="none" stroke="#ffa477" stroke-width="2.2" stroke-linejoin="round"/><circle cx="${last[0]}" cy="${last[1]}" r="4" fill="#fff"/><text x="${W}" y="${Math.max(10,last[1]-8)}" fill="#ffd2bd" font-size="11" text-anchor="end">${esc(fmt(s[s.length-1].value))}</text>`+
 `<text x="0" y="${H+13}" fill="#7f9fb8" font-size="10">${esc(String(s[0].date).slice(5).split('-').reverse().join('/'))}</text><text x="${W}" y="${H+13}" fill="#7f9fb8" font-size="10" text-anchor="end">${esc(String(s[s.length-1].date).slice(5).split('-').reverse().join('/'))}</text></svg>`}
const pct=(a,b)=>b?((a-b)/b*100):null;
const sum=a=>a.reduce((x,y)=>x+(typeof y.value==='number'?y.value:0),0);
const xbtn='<button class="nx-xbtn" aria-label="Expandir">⤢</button>';
const card=(inner,cls='',x='',src='',when='')=>`<div class="nx-card ${cls}"${x?` data-x="${x}"`:''}>${x?xbtn:''}${inner}${src?`<div class="nx-src">Fonte: ${esc(src)}${when?' · '+esc(when):''}</div>`:''}</div>`;
const empty=(t,src)=>`<div class="nx-card empty">${esc(t)}${src?`<div class="nx-src">${esc(src)}</div>`:''}</div>`;
function col(title,icon,cards){return `<section class="nx-col"><h2><i>${icon}</i>${esc(title)}<span>${cards.filter(c=>c&&!c.includes('empty')).length}</span></h2>${cards.filter(Boolean).join('')}</section>`}
let snapNow={};
function table(rows,head){return `<table class="nx-tab"><thead><tr>${head.map(h=>`<th>${esc(h)}</th>`).join('')}</tr></thead><tbody>${rows.map(r=>`<tr>${r.map(c=>`<td>${esc(c)}</td>`).join('')}</tr>`).join('')}</tbody></table>`}
const dd=d=>String(d).slice(8,10)+'/'+String(d).slice(5,7);
DETAIL.sales=el=>{const s=snapNow.sales||[],m=snapNow.metrics||{},last7=s.slice(-7),prev7=s.slice(-14,-7),p=pct(sum(last7),sum(prev7));
 expand(el,'Vendas','Vendas · últimos '+s.length+' dias',`<div class="nx-kpis">${m.sales_today!=null?`<div><small>Hoje</small><b>${esc(money(m.sales_today))}</b></div>`:''}<div><small>7 dias</small><b>${esc(money(sum(last7)))}</b></div>${prev7.length?`<div><small>vs 7 dias antes</small><b class="${p>=0?'up':'down'}">${p==null?'—':(p>=0?'+':'')+p.toFixed(0)+'%'}</b></div>`:''}${m.orders_7d!=null?`<div><small>Pedidos 7 dias</small><b>${esc(m.orders_7d)}</b></div>`:''}${m.orders_7d?`<div><small>Ticket médio</small><b>${esc(money(sum(last7)/m.orders_7d))}</b></div>`:''}${m.revenue_30d!=null?`<div><small>30 dias</small><b>${esc(money(m.revenue_30d))}</b></div>`:''}</div>${bars(s).replace('<svg','<svg class="nx-big"')}${table(s.slice().reverse().map(x=>[dd(x.date),money(x.value)]),['Dia','Vendas'])}<p class="nx-src">Fonte: anúncios da Meta (vendas atribuídas), via agente do painel · ${esc(snapNow.updated_at||'')}</p>`)};
DETAIL.visits=el=>{const s=snapNow.visits||[],l7=s.slice(-7),p7=s.slice(-14,-7),p=pct(sum(l7),sum(p7));
 expand(el,'Tráfego','Visitas · últimos '+s.length+' dias',`<div class="nx-kpis"><div><small>7 dias</small><b>${esc(sum(l7).toLocaleString('pt-BR'))}</b></div>${p7.length?`<div><small>vs 7 dias antes</small><b class="${p>=0?'up':'down'}">${p==null?'—':(p>=0?'+':'')+p.toFixed(0)+'%'}</b></div>`:''}</div>${line(s,v=>v.toLocaleString('pt-BR')).replace('<svg','<svg class="nx-big"')}${table(s.slice().reverse().map(x=>[dd(x.date),x.value.toLocaleString('pt-BR')]),['Dia','Visitas'])}<p class="nx-src">Fonte: anúncios da Meta (visitas à página), via agente do painel · ${esc(snapNow.updated_at||'')}</p>`)};
DETAIL.camp=el=>{const c=(snapNow.campaigns||[])[+el.dataset.i];if(!c)return;
 expand(el,'Campanha',c.name,table([['Investimento (7 dias)',money(c.spend)],['ROAS',c.roas??'—'],['Resultados',c.results??'—'],['CPA',c.cpa!=null?money(c.cpa):c.results?money(c.spend/c.results):'—'],['Cliques',c.clicks??'—'],['Conversões',c.conversions??'—']],['Indicador','Valor'])+`<p class="nx-src">Fonte: Meta Ads via agente do painel · ${esc(snapNow.updated_at||'')}</p>`)};
DETAIL.note=el=>{const n=(snapNow[el.dataset.k]||[])[+el.dataset.i];if(!n)return;expand(el,n.source||'Agentes',n.title,`<p class="nx-long">${esc(n.text||'')}</p><p class="nx-src">Fonte: ${esc(n.source||'agentes')} · ${esc(snapNow.updated_at||'')}</p>`,[{label:'Abrir origem',primary:true,fn:()=>whence(n)},{label:'🔊 Ler',fn:()=>NX.speak(spoken(n))}])};
/* the conversation, the e-mail or the page this notice came from */
function whence(n){NX.nativeSend('painel_origem',{titulo:String(n.title||'').slice(0,160),texto:String(n.text||'').slice(0,400),fonte:String(n.source||''),link:String(n.link||'')})}
DETAIL.agenda=el=>{const cal=(NX.calendar?.items||[]).slice().sort((a,b)=>(a.date+a.time).localeCompare(b.date+b.time));
 expand(el,'Agenda','Próximos compromissos e automações',table(cal.slice(0,40).map(e=>[dd(e.date),e.time||'dia todo',e.title]),['Dia','Hora','Compromisso'])+'<h4>Ações agendadas</h4>'+table((sched.items||[]).map(it=>[it.time,(n=>n[0].toUpperCase()+n.slice(1))(repName(it))+(it.repeat==='once'?' '+dd(it.date):''),it.text,it.enabled===false?'Desligada':'Ligada']),['Hora','Repetição','O que faz','Situação']),[{label:'Abrir agenda',primary:true,fn:()=>{collapse();NX.showView('calendar')}},{label:'Nova ação agendada',fn:()=>{collapse();editSched(null)}}])};
DETAIL.sched=el=>{const it=(sched.items||[]).find(x=>x.id===el.dataset.sid);if(it)editSched(it)};
window.NXboard=snap=>{
 let b=$('nxBoard');const view=$('dashboardView');if(!view)return;
 if(!b){b=document.createElement('div');b.id='nxBoard';b.className='nx-board';const t=view.querySelector('.dash-title');t?t.after(b):view.prepend(b)}
 const s=snapNow=snap||{},m=s.metrics||{},sales=Array.isArray(s.sales)?s.sales:[],visits=Array.isArray(s.visits)?s.visits:[],when=s.updated_at||'';
 const dayKey=new Date().toISOString().slice(0,10),cal=(NX.calendar?.items||[]).filter(e=>String(e.date)>=dayKey).sort((a,b)=>(a.date+a.time).localeCompare(b.date+b.time)).slice(0,5);
 const l7=sales.slice(-7),p7=sales.slice(-14,-7),p=pct(sum(l7),sum(p7));
 const note=(k,src)=>(Array.isArray(s[k])?s[k]:[]).slice(0,5).map((x,i)=>`<div class="nx-card" data-x="note" data-k="${k}" data-i="${i}">${xbtn}<div class="src">${esc(x.source||src)}</div><b>${esc(x.title)}</b><small>${esc(x.text||'')}</small></div>`);
 const cols=[
  col('Vendas','◆',[m.sales_today!=null||sales.length?card(`<div class="src">Hoje</div><div class="big">${esc(money(m.sales_today??(sales.length&&sales[sales.length-1].date===dayKey?sales[sales.length-1].value:null)))}</div>${l7.length?`<small>7 dias: ${esc(money(sum(l7)))}${p7.length&&p!=null?` <em class="${p>=0?'up':'down'}">${p>=0?'▲':'▼'} ${Math.abs(p).toFixed(0)}%</em>`:''}</small>`:''}${m.orders_7d!=null?`<small>${esc(m.orders_7d)} pedidos em 7 dias${m.orders_7d?' · ticket '+esc(money(sum(l7)/m.orders_7d)):''}</small>`:''}`,'','sales','Meta Ads',when):'',
   bars(sales)?card(`<div class="src">Últimos ${Math.min(14,sales.length)} dias</div><b>Vendas</b>${bars(sales)}`,'','sales','Meta Ads',when):empty('Ainda sem histórico de vendas. O agente do painel manda as vendas atribuídas aos anúncios.','Integração com a loja: não conectada')]),
  col('Tráfego pago','◎',[line(visits,v=>v.toLocaleString('pt-BR'))?card(`<div class="src">Últimos ${Math.min(14,visits.length)} dias</div><b>Visitas</b>${line(visits,v=>v.toLocaleString('pt-BR'))}`,'','visits','Meta Ads',when):empty('Sem dados de visitas ainda.'),
   ...(Array.isArray(s.campaigns)?s.campaigns:[]).slice(0,5).map((c,i)=>`<div class="nx-card${c.roas!=null&&c.roas<1?' alert':''}" data-x="camp" data-i="${i}">${xbtn}<div class="src">Campanha</div><b>${esc(c.name)}</b><div class="nx-tags"><i>Gasto ${esc(money(c.spend))}</i>${c.roas!=null?`<i>ROAS ${esc(c.roas)}</i>`:''}${c.results!=null?`<i>${esc(c.results)} result.</i>`:''}${c.results?`<i>CPA ${esc(money(c.spend/c.results))}</i>`:''}</div></div>`)]),
  col('Agentes e IAs','✧',[...note('actions','Tarefas'),...note('emails','E-mails'),...note('posts','Posts'),...note('instagram','Instagram'),...note('costs','Custos')].concat(['actions','emails','posts','instagram','costs'].some(k=>(s[k]||[]).length)?[]:[empty('Os resultados, pendências e erros dos agentes aparecem aqui.')])),
  col('Agenda','◷',[cal.length||(sched.items||[]).length?`<div class="nx-card" data-x="agenda">${xbtn}<div class="src">Próximos</div>${cal.map(e=>`<div class="nx-row"><em>${esc(dd(e.date))}${e.time?' '+esc(e.time):''}</em><span>${esc(e.title)}</span></div>`).join('')||'<small>Sem compromissos à frente.</small>'}</div>`:empty('Nada marcado. Toque na estrela dourada do anel para agendar uma ação.','Google Agenda do tablet'),
   ...(sched.items||[]).slice(0,4).map(it=>`<div class="nx-card" data-x="sched" data-sid="${esc(it.id)}">${xbtn}<div class="src">Ação agendada · ${esc(it.time)} · ${esc(repName(it))}${it.enabled===false?' · desligada':''}</div><b>${esc(it.text)}</b></div>`)]),
  col('Novidades','✦',(s.notifications||[]).slice(0,6).map((n,i)=>`<div class="nx-card" data-x="note" data-k="notifications" data-i="${i}">${xbtn}<div class="src">${esc(n.source||'Agentes')}</div><b>${esc(n.title)}</b><small>${esc(n.text||'')}</small></div>`).concat((s.notifications||[]).length?[]:[empty('Nenhuma novidade dos agentes.','MasterBrain e agentes')]))
 ];
 b.innerHTML=cols.join('');
};
/* takes a card away by its key, wherever it is in the line */
function drop(key){const i=queue.findIndex(q=>q.key===key);if(i===0){if(!later(deck,'drop:'+key,()=>drop(key)))close()}else if(i>0){queue.splice(i,1);renderDeck()}}
window.NXui={drop,later,typingIn,get opened(){return!ov.hidden},esc,push,expand,collapse,hooks,DETAIL,editSched,starCard,ago,scene,flash,get sched(){return sched},get running(){return running},get pages(){return PAGES},get history(){return history}};
if(NX.view==='dashboard')window.NXboard(NX.snapshot);
(()=>{const sv=document.getElementById('settingsView');if(!sv)return;const box=document.createElement('div');box.className='set';box.innerHTML='<h3>Desempenho</h3><div class="set-row"><div><b>Modo de efeitos</b><small>Automático: busca 60 quadros por segundo e ajusta a nitidez do desenho conforme o tablet aguenta. Leve: metade das estrelas e 30 quadros, para poupar bateria. Completo: nitidez máxima sempre.</small></div><select id="nxFx" class="field" style="max-width:180px"><option value="auto">Automático</option><option value="low">Leve</option><option value="high">Completo</option></select></div>';
 const nb=document.createElement('div');nb.className='set';nb.innerHTML='<h3>Notificações</h3><div class="set-row"><div><b>Som das notificações</b><small>Um “plop” suave quando chega um aviso. Fica mudo enquanto você faz um pedido por voz.</small></div><button class="btn" id="plopTry">Ouvir</button><button class="btn" id="plopSet"></button></div>';
 const lab=()=>{nb.querySelector('#plopSet').textContent=plopOn?'Desligar':'Ligar'};lab();nb.querySelector('#plopTry').onclick=()=>plop(true);nb.querySelector('#plopSet').onclick=()=>{NXplop.on=!plopOn;lab()};
 const more=document.getElementById('moreSlot');const anchor=more&&more.closest('.set');if(anchor){sv.insertBefore(nb,anchor);sv.insertBefore(box,anchor)}else sv.append(nb,box);const sel=box.querySelector('#nxFx');sel.value=fxPref;
 sel.onchange=()=>{fxPref=sel.value;try{localStorage.setItem('nx-fx',fxPref)}catch(_){}probe=[];applyFx();NX.toast&&NX.toast(window.NXlow?'Modo leve ligado.':'Efeitos completos ligados.')}})();
/* measured on this very tablet: the symbol turning in today's sharpness and one step below. The rhythm comes from the page; what
   was late comes from Android, which also sees the video card. Until 12.0.347 this compared the drawing with itself */
let perfWait=null;hooks.push((type,v)=>{if(type!=='perf')return false;if(perfWait){perfWait(v);perfWait=null}return true});
const native=quadros=>new Promise(r=>{perfWait=r;if(!NX.nativeSend('perf',quadros?{quadros}:{})){perfWait=null;r(null);return}setTimeout(()=>{if(perfWait===r){perfWait=null;r(null)}},1500)});
const setKey=(k,v)=>{try{v===null?localStorage.removeItem(k):localStorage.setItem(k,v)}catch(_){}},getKey=k=>{try{return localStorage.getItem(k)}catch(_){return null}};
let measuring=false;
async function sampleSpin(ms){
 const iv=[],mah=[],host=NX.orbitHost,rest=x=>new Promise(r=>setTimeout(r,x));let run=true,last=0;await rest(1500);await native('medir');scene.bench(true);host.spin=1.1;
 const f=t=>{if(!run)return;if(last)iv.push(t-last);last=t;requestAnimationFrame(f)};requestAnimationFrame(f);
 const t0=performance.now();while(performance.now()-t0<ms){await rest(1000);if(NX.view!=='universe'||document.hidden){run=false;host.spin=0;scene.bench(false);await native('ler');return null}}
 run=false;const el=(performance.now()-t0)/1000,b=scene.bench(false);host.spin=0;const after=await native('ler'),q=after?.quadros,st=scene.stats(),r1=x=>Math.round(x*10)/10;if(after?.current_ma)mah.push(after.current_ma);const sorted=iv.slice().sort((a,b)=>a-b);
 return{fps:r1(b.length/el),tela:r1(1000/(sorted[sorted.length>>1]||16.7)),pior:r1(q?.pior??sorted[sorted.length-1]??0),pausas:iv.filter(x=>x>34).length,atraso:q?.atraso??null,tipico:q?.tipico??null,placa:q?.placa??st.gpu??null,js:b.length?Math.round(b.reduce((a,x)=>a+x[1],0)/b.length*100)/100:null,tamanho:st.width+'×'+st.height,ram:after?.pss_mb??null,ma:mah[0]??null,chip:st.gpuName||''}}
const num=v=>String(v).replace('.',',');
function benchShow(a,b){const row=(t,k,u='')=>a[k]==null?'':t+': '+num(a[k])+u+(b&&b[k]!=null?' → '+num(b[k])+u:'')+'\n';let old=null;try{old=JSON.parse(getKey('onira-medida')||'null')}catch(_){}
 const better=b&&(a.atraso!=null&&b.atraso!=null?a.atraso-b.atraso>=10:b.fps-a.fps>=3);
 const text='No seu tablet, com o símbolo girando por 6 segundos em cada nitidez.\n\n'+(b?'Nitidez de agora → um degrau abaixo\n':'')+row('Tamanho do desenho','tamanho')+row('Quadros por segundo','fps')+row('Quadros que chegaram atrasados','atraso','%')+row('Tempo típico de cada quadro','tipico',' ms')+row('Tempo da placa de vídeo','placa',' ms')+row('Quadro mais demorado','pior',' ms')+row('Pausas','pausas')+row('Memória da OFOM','ram',' MB')+row('Consumo do tablet','ma',' mA')
  +(b?'\n'+(better?'Com menos nitidez ela anda melhor.':'Baixar a nitidez não ajuda: a causa é outra.'):'')+(old?'\nMedição anterior, em '+old.dia+': '+num(old.fps)+' quadros por segundo'+(old.atraso!=null?', '+old.atraso+'% atrasados':'')+'.':'');
 setKey('onira-medida',JSON.stringify({dia:new Date().toLocaleDateString('pt-BR').slice(0,5),fps:a.fps,atraso:a.atraso}));
 NX.nativeSend('perf_log',{text:JSON.stringify({agora:a,abaixo:b})});if(a.fps>0)NX.nativeSend('lat_marca',{etapa:'quadros',v:Math.round(a.fps*10)});push({kind:'info',source:'Desempenho',title:'Resultado da medição',text,status:'done'},true)}
async function startBench(){
 if(measuring)return;if(!scene){NX.toast('O símbolo 3D não abriu neste tablet; não há o que medir.');return}measuring=true;let a=null,b=null;
 try{NX.showView('universe');NX.toast('Medindo por uns 20 segundos. Não toque na tela.');await new Promise(r=>setTimeout(r,2500));a=await sampleSpin(6000);if(a&&scene.sharp(1))b=await sampleSpin(6000)}finally{scene.sharp(0);NX.orbitHost.spin=0;measuring=false}
 if(!a||NX.view!=='universe'&&!b){NX.toast('Medição cancelada: a tela inicial precisa ficar aberta.');return}benchShow(a,b)}
window.NXbench=startBench;setKey('nx-bench',null);setKey('nx-engine',null);
setTimeout(()=>{if(scene)NX.nativeSend('perf_log',{text:JSON.stringify(scene.stats())})},6000);
(()=>{const box=$('nxFx')?.closest('.set');if(!box)return;const r=document.createElement('div');r.className='set-row';r.innerHTML='<div><b>Agora</b><small id="nxPerf">Abra a tela inicial para medir.</small></div><button class="btn" id="nxBench">Medir desempenho</button>';box.append(r);$('nxBench').onclick=startBench;
 setInterval(()=>{if(NX.view!=='settings'||document.hidden)return;if(!scene){$('nxPerf').textContent='O símbolo 3D não abriu neste tablet.';return}const s=scene.stats();$('nxPerf').textContent=`Na última vez na tela inicial: ${s.fps||'—'} quadros por segundo, ${s.js} ms de processador${s.gpu!=null?', '+s.gpu+' ms de placa de vídeo':''}, desenho em ${s.width}×${s.height}.`},1500)})();
/* this version against the one before: the numbers and the verdict come ready from the tablet (core/Velocidade) */
(()=>{const box=$('nxFx')?.closest('.set');if(!box)return;const d=document.createElement('div');d.id='nxVel';d.innerHTML='<div class="set-row"><div><b>Antes e depois</b><small id="nxVelInfo">Aparece depois das primeiras medidas neste tablet.</small></div></div><div id="nxVelTab"></div>';box.append(d);
 const val=(n,m,p,u)=>{if(!n)return '—';const f=v=>u==='q'?(v/10).toFixed(1).replace('.',','):v>=950?(v/1000).toFixed(1).replace('.',',')+' s':v+' ms';return f(m)+'<br><small>'+(u==='q'?'':'pior '+f(p)+' · ')+n+(n===1?' medida':' medidas')+'</small>'};
 let opened=false;
 hooks.push((type,v)=>{
  if(type==='status'&&!opened){opened=true;NX.nativeSend('lat_marca',{etapa:'abertura'})}
  if(type==='ai_list'){const c=v?.lat?.comparacao;if(c&&Array.isArray(c.linhas)){
   $('nxVelInfo').textContent='Versão atual: '+c.versao+'. Só concluo com pelo menos '+c.minimo+' medidas de cada lado.';
   $('nxVelTab').innerHTML='<table class="nx-tab"><thead><tr><th>Etapa</th><th>Antes</th><th>Agora</th><th>Resultado</th></tr></thead><tbody>'+c.linhas.map(l=>`<tr><td>${esc(l.nome)}${l.antes?'<br><small>antes: '+esc(l.antes)+'</small>':''}</td><td>${val(+l.n_antes,+l.p50_antes,+l.p95_antes,l.unidade)}</td><td>${val(+l.n_agora,+l.p50_agora,+l.p95_agora,l.unidade)}</td><td>${esc(l.texto)}</td></tr>`).join('')+'</tbody></table>'}}
  return false})})();
/* discreet parallax of the background stars */
const sf=$('starField');if(sf&&!reduced.matches){let tx=0,ty=0,pq=0;window.addEventListener('pointermove',e=>{if(NX.view!=='universe')return;tx=(e.clientX/innerWidth-.5)*-10;ty=(e.clientY/innerHeight-.5)*-8;if(!pq){pq=1;requestAnimationFrame(()=>{pq=0;sf.style.transform=`translate3d(${tx.toFixed(1)}px,${ty.toFixed(1)}px,0)`})}},{passive:true})}
const rf=$('execRefresh');if(rf)rf.addEventListener('click',()=>NX.toast('Buscando os dados mais recentes dos agentes…'));
})();
