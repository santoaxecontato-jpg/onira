/* ONIRA vitrine: news of the day and videos on a small vertical wheel of smoked glass, at the left of the home screen.
   Light by design: five elements that are reused, only transform and opacity move, the glass is painted once (no backdrop-filter),
   and between two turns nothing runs. Hold and drag to the left hides it; the tab on the edge brings it back. */
(()=>{
'use strict';
if(!document.documentElement.classList.contains('onira'))return;
const css=`
#vit{--w:236px;--h:150px;position:fixed;left:20px;top:74px;bottom:calc(var(--bar,150px) + 80px);width:var(--w);z-index:43;pointer-events:none;perspective:760px;transition:transform .38s cubic-bezier(.3,.8,.3,1),opacity .3s,visibility .3s}
#vit.off{transform:translateX(-290px);opacity:0;visibility:hidden}#vit.pull{transition:none}
.vc{position:absolute;left:0;top:50%;width:var(--w);height:var(--h);margin-top:calc(var(--h)/-2);padding:5px;border:0;border-radius:22px;text-align:left;color:var(--mineral);font:inherit;cursor:pointer;pointer-events:auto;touch-action:none;user-select:none;-webkit-user-select:none;will-change:transform,opacity;backface-visibility:hidden;transition:transform .62s cubic-bezier(.3,.75,.25,1),opacity .62s;
 /* the thick edge: light enters at the top left, takes the colour of the picture and dies at the bottom */
 background:linear-gradient(155deg,#ffffff4d,rgba(var(--t),.34) 22%,#1a2434b3 52%,#070b12d9 78%,rgba(var(--t),.30));box-shadow:0 16px 30px -10px #000b,inset 0 1px 0 #ffffff59,inset 1px 0 0 #ffffff24,inset 0 -2px 3px #000a}
.vc.jump,#vit.drag .vc{transition:none}.vc[hidden]{display:none}
.vc:focus-visible{outline:2px solid var(--info);outline-offset:3px}
.vg{position:relative;display:block;height:100%;border-radius:17px;overflow:hidden;background:linear-gradient(165deg,rgba(var(--t),.20),#131b28e0 46%,#0b111be8);box-shadow:inset 0 0 0 1px #0006,inset 0 9px 16px -10px #ffffff40,inset 0 -18px 26px -12px #000c,inset 12px 0 18px -14px #ffffff26,inset -12px 0 18px -12px #0009}
.vg img{position:absolute;inset:0;width:100%;height:76%;object-fit:cover;opacity:.86}.vg img[hidden]{display:none}
.vg::after{content:"";position:absolute;inset:0;border-radius:17px;background:linear-gradient(180deg,#0b111b26,#0b111b00 26%,#0b111bb8 56%,#0b111bf2 74%);box-shadow:inset 0 9px 16px -10px #ffffff52,inset 0 -18px 26px -14px #000,inset 12px 0 18px -14px #ffffff33,inset -12px 0 18px -12px #000b}
.vt{position:absolute;z-index:1;left:12px;right:12px;bottom:10px;display:block}
.vt b{display:-webkit-box;-webkit-box-orient:vertical;-webkit-line-clamp:2;overflow:hidden;font:600 14px/1.28 Manrope,Inter,sans-serif;text-shadow:0 1px 3px #000c}.vc.plain .vt b{-webkit-line-clamp:4;font-size:15px}
.vt small{display:flex;align-items:center;gap:6px;margin-bottom:4px;font-size:11.5px;color:#d5dce4;white-space:nowrap}.vt small span{overflow:hidden;text-overflow:ellipsis}.vt svg{width:13px;height:13px;flex:none;fill:var(--ember)}
#vitHint{position:absolute;left:0;width:100%;top:calc(50% + 184px);text-align:center;font-size:12.5px;color:var(--mineral);text-shadow:0 1px 4px #000;opacity:0;transition:opacity .2s;z-index:9}#vit.hold #vitHint{opacity:1}
#vitTab{position:fixed;left:0;top:calc(50% - 90px);width:44px;height:72px;padding:0;border:0;background:none;z-index:43}#vitTab::before{content:"";position:absolute;left:0;top:10px;width:9px;height:52px;border-radius:0 9px 9px 0;background:linear-gradient(100deg,#ffffff3d,#202b3bd9 45%,#0b111be6);box-shadow:inset 0 1px 0 #ffffff4d,4px 0 12px #0006}#vitTab[hidden]{display:none}#vitTab:focus-visible{outline:2px solid var(--info)}
body.vit-on #oniTools{flex-direction:row}
body:not([data-screen="universe"]) #vit,body:not([data-screen="universe"]) #vitTab,body.oni-open #vitTab{display:none}
@media(max-width:999px),(max-height:619px){#vit,#vitTab{display:none!important}body.vit-on #oniTools{flex-direction:column}}
@media(max-height:619px){body.vit-on #oniTools{flex-direction:row}}
@media(prefers-reduced-motion:reduce){.vc,#vit{transition:opacity .2s}}
.vit-ch{display:flex;flex-wrap:wrap;gap:8px;margin:8px 0}.vit-ch span{display:inline-flex;align-items:center;gap:4px;padding-left:14px;border:1px solid var(--outline);border-radius:12px;background:var(--graphite)}.vit-ch button{width:44px;height:44px;border:0;background:none;color:var(--mist);font-size:16px}
.vit-img{width:100%;max-width:520px;border-radius:14px;display:block;margin-bottom:12px}`;
const STEP=116,NEWS='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 5h13v14H5a2 2 0 0 1-2-2V6zm15 4h2v8a2 2 0 0 1-2 2zM6 8v4h5V8zm7 0v1.500h2.500V8zm0 3v1.500h2.500V11zM6 14.500V16h9.500v-1.500z"/></svg>',PLAY='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M7 4.500v15l13-7.500z"/></svg>';
function begin(){
 const NX=window.NX,UI=window.NXui,scene=window.NXScene;if(!NX||!UI)return;const esc=UI.esc,mod=(a,n)=>((a%n)+n)%n;
 const st=document.createElement('style');st.textContent=css;document.head.append(st);
 let shown=true;try{shown=localStorage.getItem('onira-vitrine')!=='off'}catch(_){}
 const box=document.createElement('section');box.id='vit';box.className='off';box.setAttribute('aria-label','Notícias e vídeos do dia');
 const tab=document.createElement('button');tab.id='vitTab';tab.type='button';tab.hidden=true;tab.setAttribute('aria-label','Mostrar notícias e vídeos');
 const hint=document.createElement('div');hint.id='vitHint';hint.setAttribute('aria-hidden','true');hint.textContent='Arraste para a esquerda para esconder';
 const cards=[0,1,2,3,4].map(()=>{const c=document.createElement('button');c.type='button';c.className='vc';c.innerHTML='<span class="vg"><img alt="" decoding="async" draggable="false" hidden><span class="vt"><small></small><b></b></span></span>';c._at=null;c._id='';box.append(c);return c});box.append(hint);document.body.append(box,tab);
 let items=[],channels=[],pos=0,touched=0,down=null,sig='';
 const calm=matchMedia('(prefers-reduced-motion:reduce)'),active=()=>shown&&items.length>0&&NX.view==='universe'&&!document.hidden&&!document.body.classList.contains('oni-open')&&!!box.offsetWidth;

 function fill(c,x){if(c._id===x.id+x.at+!!x.image)return;c._id=x.id+x.at+!!x.image;const im=c.querySelector('img'),ok=/^data:image\/jpeg;base64,[\w+/=]+$/.test(x.image||'');c.style.setProperty('--t',/^\d+,\d+,\d+$/.test(x.tint||'')?x.tint:'140,196,255');im.hidden=!ok;if(ok)im.src=x.image;else im.removeAttribute('src');c.classList.toggle('plain',!ok);
  c.querySelector('small').innerHTML=(x.kind==='news'?NEWS:PLAY)+'<span>'+esc(x.source)+(x.at?', '+esc(UI.ago(x.at)):'')+'</span>';c.querySelector('b').textContent=x.title;c.setAttribute('aria-label',(x.kind==='news'?'Notícia. ':x.kind==='video'?'Vídeo. ':'')+x.source+'. '+x.title)}
 /* the wheel: each reused card takes the place nearest to the front */
 function place(){const n=items.length,front=Math.round(pos);if(!n)return;
  cards.forEach((c,k)=>{const at=front+mod(k-front+2,5)-2,d=at-pos,a=Math.abs(d);if(n<3&&a>.5+(n-1)*.5&&mod(at,n)===mod(front,n)&&at!==front){c.hidden=true;return}c.hidden=false;
   const wrap=c._at!==null&&Math.abs(c._at-at)>1;if(wrap)c.classList.add('jump');if(c._at!==at||c._sig!==sig){fill(c,items[mod(at,n)]);c._at=at;c._sig=sig}
   const lie=calm.matches?0:-d*26;c.style.transform=`translateY(${(d*STEP).toFixed(1)}px) scale(${(1-Math.min(a,2)*.2).toFixed(3)}) rotateX(${lie.toFixed(1)}deg)`;c.style.opacity=(a<=1?1-a*.48:Math.max(0,.52-(a-1)*1.1)).toFixed(3);const z=String(5-Math.round(a*2));if(c.style.zIndex!==z)c.style.zIndex=z;const f=at===front;if((c.tabIndex===0)!==f)c.tabIndex=f?0:-1;c.style.pointerEvents=a<1.4?'':'none';if(a<1.4)c.removeAttribute('aria-hidden');else c.setAttribute('aria-hidden','true');
   if(wrap){void c.offsetWidth;c.classList.remove('jump')}})}
 const turn=by=>{pos=Math.round(pos)+by;place()};
 function show(v,save){shown=v;if(save)try{localStorage.setItem('onira-vitrine',v?'on':'off')}catch(_){}sync();lab()}
 function sync(){const on=shown&&items.length>0&&!document.body.classList.contains('oni-open')&&!(document.getElementById('oniList')&&!document.getElementById('oniList').hidden);box.style.transform='';box.style.opacity='';box.classList.toggle('off',!on);tab.hidden=shown||!items.length;document.body.classList.toggle('vit-on',shown&&items.length>0)}
 function open(c,x){
  if(x.kind==='setup'){NX.showView('settings');setTimeout(()=>document.getElementById('vitSet')?.scrollIntoView({block:'start'}),60);return}
  const go=()=>{UI.collapse();if(x.key)NX.nativeSend('note_open',{key:x.key,package:x.package});else NX.nativeSend('open_url',{url:x.url})};
  UI.expand(c,x.source,x.title,(/^data:image\/jpeg/.test(x.image||'')?'<img class="vit-img" alt="" src="'+esc(x.image)+'">':'')+(x.text?'<p class="nx-long">'+esc(x.text)+'</p>':''),[{label:x.kind==='video'?'Assistir no YouTube':'Abrir a notícia',primary:true,fn:go},{label:'🔊 Ler',fn:()=>NX.speak(x.source+'. '+((x.text||'').toLowerCase().startsWith(String(x.title).toLowerCase())?x.text:x.title+'. '+(x.text||'')))}])}

 /* touch: up and down turns, hold and drag to the left hides, a short touch opens */
 const end=()=>{if(down)clearTimeout(down.t);down=null;box.classList.remove('hold','drag','pull')};
 box.addEventListener('pointerdown',e=>{const c=e.target.closest('.vc');if(!c)return;if(down){end();box.style.transform=box.style.opacity='';place();return}touched=Date.now();down={id:e.pointerId,c,x:e.clientX,y:e.clientY,p:pos,axis:'',at:e.timeStamp,ly:e.clientY,lt:e.timeStamp,v:0,held:false,t:setTimeout(()=>{if(down&&!down.axis){down.held=true;box.classList.add('hold')}},380)};try{c.setPointerCapture(e.pointerId)}catch(_){}});
 box.addEventListener('pointermove',e=>{if(!down||e.pointerId!==down.id)return;const dx=e.clientX-down.x,dy=e.clientY-down.y;
  if(!down.axis){if(Math.max(Math.abs(dx),Math.abs(dy))<9)return;down.axis=dx<0&&-dx>Math.abs(dy)?'x':'y';clearTimeout(down.t);box.classList.remove('hold');box.classList.add(down.axis==='x'?'pull':'drag')}
  if(down.axis==='x'){const k=Math.min(0,dx);box.style.transform=`translateX(${k}px)`;box.style.opacity=String(Math.max(.15,1+k/260))}
  else if(items.length>1){const dt=e.timeStamp-down.lt;if(dt>0){down.v=(e.clientY-down.ly)/dt;down.ly=e.clientY;down.lt=e.timeStamp}pos=down.p-Math.max(-1.9,Math.min(1.9,dy/STEP));place()}});
 const up=e=>{if(!down||e.pointerId!==down.id)return;const d=down,dx=e.clientX-d.x;touched=Date.now();end();
  if(d.axis==='x'){if(e.type==='pointerup'&&dx<-64){show(false,true);NX.toast&&NX.toast('Cards escondidos. Toque na aba da borda esquerda para voltar.')}else sync();return}
  if(d.axis==='y'){const flick=Math.abs(d.v)>.45&&Math.abs(pos-d.p)<.5?-Math.sign(d.v):0;pos=Math.round(flick?d.p+flick:pos);place();return}
  if(e.type!=='pointerup'||d.held)return;d.tap=true;tap(d.c)};
 box.addEventListener('pointerup',up);box.addEventListener('pointercancel',up);box.addEventListener('contextmenu',e=>e.preventDefault());
 const tap=c=>{const by=c._at-Math.round(pos);if(by)turn(by);else open(c,items[mod(c._at,items.length)])};
 box.addEventListener('click',e=>{if(e.detail===0){const c=e.target.closest('.vc');c&&tap(c)}}); // keyboard and screen reader
 box.addEventListener('keydown',e=>{const by={ArrowDown:1,ArrowUp:-1}[e.key];if(by){e.preventDefault();e.stopPropagation();touched=Date.now();turn(by);cards.find(c=>c.tabIndex===0)?.focus({preventScroll:true})}else if(e.key==='Delete'){show(false,true);tab.focus()}});
 tab.onclick=()=>show(true,true);
 /* one turn at a time, and only when someone can see it */
 setInterval(()=>{if(!active()||down||calm.matches||items.length<2||Date.now()-touched<14000||box.contains(document.activeElement)&&document.activeElement.matches(':focus-visible'))return;if(window.NXlow&&Date.now()-touched<24000)return;touched=Date.now()-(window.NXlow?0:4000);turn(1)},10000);

 /* data */
 const invite={id:'setup',kind:'setup',source:'YouTube',title:'Escolha os canais que você quer ver aqui',at:0,text:''};
 function take(v){let l=(Array.isArray(v?.items)?v.items:[]).filter(x=>x&&x.id&&x.title).slice(0,15);channels=Array.isArray(v?.channels)?v.channels:[];if(l.length&&!channels.length&&!l.some(x=>x.kind==='video'))l=[...l.slice(0,2),invite,...l.slice(2)];
  const now=l.map(x=>x.id+(x.image?1:0)).join('|');list();if(now===sig)return;const keep=items.length?items[mod(Math.round(pos),items.length)]?.id:'';items=l;sig=now;const i=l.findIndex(x=>x.id===keep);pos=Math.max(0,i);cards.forEach(c=>{c._at=null});if(l.length)place();sync()}
 UI.hooks.push((type,v)=>{if(type==='shelf'){take(v);return true}if(type==='resumed'||type==='status')ask();return false});
 let asked=0;/* only a request that really left counts: the page opens before Android connects, and a lost first request left the wheel empty */function ask(){if(Date.now()-asked<20000)return;if(NX.nativeSend('shelf_get'))asked=Date.now()}setInterval(()=>{if(active()&&Date.now()-asked>30*60000||!items.length&&!document.hidden)ask()},22000);
 if(scene){const was=scene.onOpen;scene.onOpen=v=>{was&&was(v);sync()}}const lst=document.getElementById('oniList');if(lst)new MutationObserver(sync).observe(lst,{attributes:true,attributeFilter:['hidden']});

 /* settings */
 let lab=()=>{},list=()=>{};const sv=document.getElementById('settingsView');
 if(sv){const s=document.createElement('div');s.className='set';s.id='vitSet';s.innerHTML='<h3>Vitrine</h3><div class="set-row"><div><b>Cards de notícias e vídeos</b><small>Ficam à esquerda na tela inicial. Para esconder, segure um card e arraste para a esquerda.</small></div><button class="btn" id="vitShow"></button></div><p>Canais do YouTube. Os vídeos novos deles aparecem nos cards.</p><div class="vit-ch"></div><form class="set-row"><input class="field" id="vitAdd" autocomplete="off" autocapitalize="off" placeholder="@canal ou link" aria-label="Canal do YouTube"><button class="btn">Adicionar canal</button></form>';
  const more=document.getElementById('moreSlot'),anchor=more&&more.closest('.set');anchor?sv.insertBefore(s,anchor):sv.append(s);
  lab=()=>{s.querySelector('#vitShow').textContent=shown?'Esconder':'Mostrar'};lab();s.querySelector('#vitShow').onclick=()=>show(!shown,true);
  list=()=>{s.querySelector('.vit-ch').replaceChildren(...channels.map(c=>{const e=document.createElement('span');e.textContent=c.name;const b=document.createElement('button');b.type='button';b.textContent='✕';b.setAttribute('aria-label','Tirar '+c.name);b.onclick=()=>NX.nativeSend('shelf_channel',{remove:c.id});e.append(b);return e}))};
  s.querySelector('form').onsubmit=e=>{e.preventDefault();const f=s.querySelector('#vitAdd'),t=f.value.trim();if(!t)return;NX.nativeSend('shelf_channel',{add:t});f.value='';NX.toast&&NX.toast('Procurando o canal…')}}
 window.NXvitrine={take,show,turn,get state(){return{shown,n:items.length,pos,front:items.length?items[mod(Math.round(pos),items.length)].id:''}}};
 ask();
}
if(document.readyState==='complete')begin();else window.addEventListener('load',begin);
})();
