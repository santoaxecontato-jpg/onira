/* Progress of a task, from the real steps of the executor (core/Etapa, message "task_step"): a light card that never covers the symbol,
   moves only by transform and opacity and leaves by itself after the end. Progress is a count of what really finished, never a percentage.
   The card rules are a copy of core/Progresso; both are held to qa/voz/progresso-casos.json. What is said aloud is decided on Android
   (core/Progresso + Mouth.notice); here the preference is kept and sent ("progress_mode"). */
(()=>{
'use strict';
const NX=window.NX,UI=window.NXui,$=id=>document.getElementById(id);if(!NX||!UI)return;const {hooks}=UI,send=NX.nativeSend;
const KEY='onira-progresso',MODES={auto:'Automático',silencioso:'Silencioso',visual:'Só visual',som:'Visual e sonoro',resumida:'Narração resumida',detalhada:'Narração detalhada'};
const HINT={auto:'Só o card. Numa conversa por voz, narração resumida.',silencioso:'Sem card e sem voz. A legenda continua mostrando o passo.',visual:'Só o card, sem som.',som:'O card e um som curto a cada passo importante.',resumida:'O card e frases curtas: início demorado, troca de ferramenta, falha que importa, autorização e fim.',detalhada:'O card e uma frase curta a cada passo.'};
const read=()=>{try{const v=localStorage.getItem(KEY);return v&&v in MODES?v:'auto'}catch(_){return 'auto'}};
let modo=read();

/* ---- The card rules (mirror of core/Progresso.aceita and vista) ---- */
const ROT={falha:r=>r===0?'Falhou':'Falhou, tentando de novo',troca:()=>'Trocando de ferramenta',autorizacao:()=>'Aguardando você',concluido:()=>'Concluído',cancelado:()=>'Cancelado',desistencia:()=>'Não concluído'};
const rotulo=(t,r)=>!t?'':ROT[t]?ROT[t](r):'Em andamento';
const curta=(t,max)=>{const s=String(t??'').replace(/\s+/g,' ').trim();if(s.length<=max)return s;const c=s.lastIndexOf(' ',max-1);return(c>Math.floor(max/2)?s.slice(0,c):s.slice(0,max-1)).replace(/[,;:.\s]+$/,'')+'…'};
const FIM=['concluido','cancelado','desistencia'];
const novo=()=>({tarefa:'',titulo:'',etapa:'',ferramenta:'',estado:'',tentativa:0,restantes:-1,feitas:0,falhas:0,aberta:false,fim:false,cancelando:false});
function aceita(s,e){
 if(!e||!e.tipo)return false;const t=e.tipo,tarefa=String(e.tarefa||''),txt=String(e.texto||''),fer=String(e.ferramenta||''),tent=+e.tentativa||0,rest=e.restantes===undefined||e.restantes===null?-1:+e.restantes;
 if(t==='inicio'){if(tarefa===s.tarefa&&!s.fim)return false;Object.assign(s,novo(),{tarefa,titulo:curta(txt,90),ferramenta:fer,estado:'inicio'});return true}
 if(tarefa!==s.tarefa||s.fim)return false;if(s.cancelando&&t!=='cancelado')return false;
 if(t==='ferramenta'){if(s.aberta)s.feitas++;s.aberta=true;s.ferramenta=fer;s.etapa=txt}
 else if(t==='etapa'){if(s.aberta&&!(fer&&fer===s.ferramenta)){s.feitas++;s.aberta=false}if(fer)s.ferramenta=fer;s.etapa=txt}
 else if(t==='falha'){s.aberta=false;s.falhas++;if(txt)s.etapa=txt}
 else if(t==='troca'){s.aberta=true;s.ferramenta=fer;if(txt)s.etapa=txt}
 else if(t==='autorizacao'){if(txt)s.etapa=txt}
 else if(t==='concluido'){if(s.aberta)s.feitas++;s.aberta=false;s.fim=true;if(txt)s.etapa=txt}
 else if(t==='cancelado'||t==='desistencia'){s.aberta=false;s.fim=true;if(txt)s.etapa=txt}
 s.estado=t;if(t==='ferramenta'||t==='troca')s.tentativa=Math.max(0,tent);else if(tent>0)s.tentativa=tent;
 if(rest>=0||t==='troca')s.restantes=rest;return true}
const vista=s=>({tarefa:s.tarefa,titulo:s.titulo,estado:s.estado,rotulo:rotulo(s.estado,s.restantes),etapa:s.etapa,ferramenta:s.ferramenta,tentativa:s.tentativa,restantes:s.restantes,feitas:s.feitas,falhas:s.falhas,fim:s.fim});

/* ---- The card ---- */
const css=document.createElement('style');css.textContent=`
.nx-prog{position:fixed;top:calc(env(safe-area-inset-top,0px) + 70px);right:16px;z-index:44;width:min(312px,calc(100vw - 32px));box-sizing:border-box;padding:12px 14px 12px;border-radius:16px;background:#151d2af5;border:1px solid #354256;color:#F4F5F2;box-shadow:0 14px 40px #0008;font:14px/1.35 Inter,system-ui,sans-serif;opacity:0;transform:translateY(-8px);transition:opacity .22s ease,transform .22s ease;will-change:transform,opacity}
.nx-prog.on{opacity:1;transform:none}.nx-prog[hidden]{display:none}
.nx-prog .np-top{display:flex;align-items:center;gap:8px;min-height:20px}
.nx-prog .np-dot{width:8px;height:8px;border-radius:2px;transform:rotate(45deg);background:#8CC4FF;flex:none;animation:npPulse 1.6s ease-in-out infinite}
.nx-prog[data-estado=falha] .np-dot,.nx-prog[data-estado=desistencia] .np-dot{background:#FF9F9F}.nx-prog[data-estado=autorizacao] .np-dot{background:#F7C76A}
.nx-prog[data-estado=concluido] .np-dot{background:#65D9AD;animation:none}.nx-prog[data-estado=cancelado] .np-dot{background:#AAB7C8}.nx-prog[data-estado=cancelado] .np-dot,.nx-prog[data-estado=desistencia] .np-dot{animation:none}
.nx-prog .np-st{font:700 13px/1.2 Manrope,Inter,sans-serif;letter-spacing:.02em;color:#F4F5F2}.nx-prog .np-n{margin-left:auto;color:#AAB7C8;font-size:12px;font-variant-numeric:tabular-nums;white-space:nowrap}
.nx-prog p{margin:6px 0 0;overflow:hidden;text-overflow:ellipsis}.nx-prog .np-t{color:#D5DCE4;white-space:nowrap}.nx-prog .np-e{color:#F4F5F2;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical}
.nx-prog .np-m,.nx-prog .np-r{color:#AAB7C8;font-size:12.5px}.nx-prog .np-r{color:#D5DCE4}.nx-prog .np-m:empty,.nx-prog .np-r:empty,.nx-prog .np-e:empty{display:none}
.nx-prog .np-x{margin-top:10px;min-height:44px;min-width:44px;padding:0 16px;border-radius:12px;background:#202B3B;border:1px solid #4a5a72;color:#F4F5F2;font:600 14px Inter,system-ui,sans-serif}
.nx-prog .np-x:focus-visible{outline:2px solid #8CC4FF;outline-offset:2px}.nx-prog .np-x[hidden]{display:none}
.nx-prog.compact .np-t,.nx-prog.compact .np-m{display:none}
.nx-prog.low{top:auto;bottom:calc(var(--bar,150px) + 12px);right:50%;margin-right:calc(min(312px,100vw - 32px) / -2)}
@keyframes npPulse{0%,100%{opacity:.35}50%{opacity:1}}
@media(prefers-reduced-motion:reduce){.nx-prog{transition:none}.nx-prog .np-dot{animation:none}}`;
document.head.append(css);
const box=document.createElement('section');box.id='nxProg';box.className='nx-prog';box.hidden=true;box.setAttribute('aria-label','Andamento da tarefa');
box.innerHTML='<div class="np-top"><i class="np-dot" aria-hidden="true"></i><b class="np-st" role="status" aria-live="polite"></b><span class="np-n"></span></div><p class="np-t"></p><p class="np-e"></p><p class="np-m"></p><p class="np-r" aria-live="polite"></p><button type="button" class="np-x" aria-label="Cancelar a tarefa">Cancelar</button>';
document.body.append(box);const q=c=>box.querySelector(c);
let S=novo(),shown=false,startAt=0,showT=0,hideT=0,fromPage=false,last=null;
const plural=(n,a,b)=>n+' '+(n===1?a:b);
function render(v){
 last=v;box.dataset.estado=v.estado;q('.np-st').textContent=v.rotulo;
 q('.np-n').textContent=[v.feitas?plural(v.feitas,'etapa feita','etapas feitas'):'',v.falhas?plural(v.falhas,'falha','falhas'):''].filter(Boolean).join(' · ');
 q('.np-t').textContent=v.titulo;q('.np-e').textContent=FIM.includes(v.estado)?'':v.etapa;
 q('.np-m').textContent=FIM.includes(v.estado)?'':[v.ferramenta?'Ferramenta: '+v.ferramenta.replace(/_/g,' '):'',v.tentativa>1?'Tentativa '+v.tentativa:'',v.restantes>0?plural(v.restantes,'alternativa restante','alternativas restantes'):v.restantes===0?'Sem outras alternativas':''].filter(Boolean).join(' · ');
 q('.np-r').textContent=v.estado==='cancelado'?'Parei. Nada mais foi feito depois disso.':FIM.includes(v.estado)&&String(v.tarefa).startsWith('fundo-')?v.etapa:'';
 q('.np-x').hidden=!!v.fim||String(v.tarefa).startsWith('fundo-'); /* a job already sent to the service or to the PC is not stopped from here */place()}
/* never over the symbol: on the home screen, if the card would touch it, only the essential lines stay */
const touches=(a,b)=>a&&a.width&&b.left<a.right&&b.right>a.left&&b.top<a.bottom&&b.bottom>a.top;
function place(){box.classList.remove('compact','low');box.style.width='';if(box.hidden||document.body.dataset.screen!=='universe')return;const w=$('planetWrap')?.getBoundingClientRect();if(!touches(w,box.getBoundingClientRect()))return;
 const room=innerWidth-w.right-28;if(room>=220){box.style.width=room+'px';box.classList.add('compact');if(!touches(w,box.getBoundingClientRect()))return;box.style.width=''}
 box.classList.add('compact','low')} // no room beside it: under the symbol, above the command bar
function show(){if(shown||modo==='silencioso'||!S.tarefa)return;shown=true;clearTimeout(hideT);box.hidden=false;place();requestAnimationFrame(()=>requestAnimationFrame(()=>box.classList.add('on')))}
function hide(now){clearTimeout(showT);clearTimeout(hideT);if(!shown&&box.hidden)return;shown=false;box.classList.remove('on');const go=()=>{if(!shown)box.hidden=true};if(now||matchMedia('(prefers-reduced-motion:reduce)').matches)go();else hideT=setTimeout(go,240)}
/* after the end it leaves by itself; not while the person is on it with the keyboard or TalkBack */
function later(ms){clearTimeout(hideT);hideT=setTimeout(function again(){if(box.contains(document.activeElement)){hideT=setTimeout(again,1500);return}hide()},ms)}
function step(e){
 const was=S.tarefa;if(!aceita(S,e))return false;
 if(e.tipo==='inicio'){clearTimeout(hideT);clearTimeout(showT);if(was!==S.tarefa&&shown){shown=false;box.classList.remove('on');box.hidden=true}startAt=Date.now();fromPage=!!NX.pending&&NX.pending.id===S.tarefa;showT=setTimeout(()=>{if(!S.fim)show()},600)}
 render(e.vista&&e.vista.tarefa===S.tarefa?e.vista:vista(S));
 if(S.fim){clearTimeout(showT);/* the answer is read in the caption and in the chat, never here (Lucca, 01/01/2027); a background job has no answer of its own */if(shown){if(String(S.tarefa).startsWith('fundo-'))later(4500);else hide()}}
 else if(['ferramenta','troca','falha','autorizacao'].includes(e.tipo)||Date.now()-startAt>=600)show();
 return true}
/* the stop that already exists: the square of the command bar while the request is the page's own, otherwise the same message */
function cancel(){if(S.fim||!S.tarefa)return;const p=NX.pending;if(p&&p.id===S.tarefa)$('cmdSend').click();else send(S.tarefa.startsWith('video-')?'media_cancel':'agent_stop');stopHere()} /* a video goes on by itself: its own stop */
/* stopped here (button, square, the name FOM): the card says so at once and takes nothing more of this task */
function stopHere(){if(S.fim||!S.tarefa)return;S.cancelando=true;step({tarefa:S.tarefa,tipo:'cancelado',texto:'Parei.',quando:Date.now()})}
q('.np-x').onclick=cancel;
document.addEventListener('nx:talk',e=>{if(e.detail==='INTERRUPTED'&&fromPage&&!NX.pending)stopHere()});
hooks.push((t,v)=>{
 if(t==='task_step'){try{step(typeof v==='string'?JSON.parse(v):v)}catch(_){}return true}
 // an older Android without "task_step", or a lost last step: the answer closes the card
 if(t==='agent_reply'&&v&&v.request_id===S.tarefa&&!S.fim)step({tarefa:S.tarefa,tipo:v.stopped?'cancelado':v.ok===false?'desistencia':'concluido',texto:curta(v.text,140),quando:Date.now()});
 return false});
addEventListener('resize',()=>{if(shown)place()});

/* ---- "Só base" (core/SoBase): a small seal while OFOM answers only with what she has inside. Android says how long it still lasts. ---- */
const selo=document.createElement('div');selo.id='nxSoBase';selo.hidden=true;selo.setAttribute('role','status');selo.textContent='Só base';selo.title='Modo só base: sem IA de fora e sem internet';
selo.style.cssText='position:fixed;left:50%;transform:translateX(-50%);top:calc(env(safe-area-inset-top,0px) + 10px);z-index:60;padding:5px 11px;border-radius:999px;background:#202B3B;border:1px solid #F7C76A;color:#F7C76A;font:700 12px/1.2 Manrope,Inter,system-ui,sans-serif;pointer-events:none';
document.body.append(selo);let seloT=0;
function soBase(ate){clearTimeout(seloT);const falta=ate-Date.now();selo.hidden=!(falta>0);if(falta>0)seloT=setTimeout(()=>soBase(0),falta);try{localStorage.setItem('onira-sobase',falta>0?String(ate):'')}catch(_){}}
try{soBase(Number(localStorage.getItem('onira-sobase'))||0)}catch(_){}
hooks.push((t,v)=>{if(t!=='so_base')return false;soBase(Date.now()+1000*(Number(v&&v.segundos)||0));return true});

/* ---- The preference: Ajustes › Voz e áudio › Avisos de progresso, and by voice through onira-sistema.js ---- */
const tell=()=>{const ok=send('progress_mode',{value:modo});if(ok)send('late_sync');return ok}; // what ended while the screen was closed
function setModo(v){if(!(v in MODES))return;modo=v;try{localStorage.setItem(KEY,v)}catch(_){}const s=$('progMode');if(s&&s.value!==v)s.value=v;$('progHint')&&($('progHint').textContent=HINT[v]);tell();if(v==='silencioso')hide(true);else if(S.tarefa&&!S.fim)show()}
const set=document.createElement('div');set.className='set';set.innerHTML='<h3>Avisos de progresso</h3><p>Como eu conto o andamento de uma tarefa. O card mostra só o que já aconteceu de verdade. A voz usa frases curtas, nunca enquanto você fala, e para quando você diz FOM ou toca em parar.</p><div class="set-row"><div><b>Avisos</b><small id="progHint"></small></div><select class="field" id="progMode" aria-label="Avisos de progresso"></select></div>';
set.querySelector('select').innerHTML=Object.entries(MODES).map(([k,n])=>'<option value="'+k+'">'+n+'</option>').join('');
const after=[...document.querySelectorAll('.set')].find(s=>s.querySelector('h3')?.textContent.trim()==='Sons da conversa')||$('voiceList')?.closest('.set');
if(after)after.after(set);else $('settingsView')?.append(set);
$('progMode').value=modo;$('progHint').textContent=HINT[modo];$('progMode').onchange=e=>setModo(e.target.value);
const first=setInterval(()=>{if(tell())clearInterval(first)},1500);tell()&&clearInterval(first);
window.NXprogresso={get modo(){return modo},setModo,modos:MODES,get atual(){return vista(S)},get shown(){return shown},novo,aceita,vista,rotulo,curta,cancel};
})();
