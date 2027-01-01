/* NEXUS missions: Claude Code on the PC, commanded and followed from the tablet. */
(()=>{
'use strict';
const NX=window.NX,UI=window.NXui;if(!NX||!UI)return;
const $=id=>document.getElementById(id),{esc,expand,collapse,hooks}=UI;
const css=`
.ms-top{display:flex;gap:12px;align-items:stretch;flex-wrap:wrap;margin-bottom:12px}
.ms-link{flex:1 1 260px;background:linear-gradient(155deg,#0d2645,#081628);border:1px solid #2a6a9555;border-radius:14px;padding:12px 14px;font-size:13px;color:#dcefff}
.ms-link b{display:block;color:#fff;font-size:14px}.ms-link small{display:block;color:#86a9c4;margin-top:4px;line-height:1.45}
.ms-dot{display:inline-block;width:9px;height:9px;border-radius:50%;margin-right:7px;background:#7d8ea0}.ms-dot.ok{background:#59e6a8;box-shadow:0 0 9px #59e6a8}.ms-dot.bad{background:#ff8a6b}
.ms-new{background:#061426aa;border:1px solid #1e4a6d88;border-radius:16px;padding:12px 14px;margin-bottom:14px;display:grid;gap:9px}
.ms-new textarea,.ms-new select,.ms-ask input,.ms-say textarea{width:100%;box-sizing:border-box;background:#04101f;border:1px solid #2c6b97;border-radius:10px;color:#eaf7ff;padding:10px 11px;font:inherit;font-size:15px}
.ms-row{display:flex;gap:9px;flex-wrap:wrap;align-items:center}.ms-row select{flex:1 1 150px;width:auto}.ms-row label{font-size:12.5px;color:#a9cbe2;display:flex;gap:7px;align-items:center;min-height:40px}
.ms-list{display:grid;grid-template-columns:repeat(auto-fill,minmax(280px,1fr));gap:12px}
.ms-card{cursor:pointer}.ms-card .st{font-style:normal;padding:2px 8px;border-radius:9px;font-size:10px;letter-spacing:.05em}
.ms-card .hd{display:flex;gap:8px;align-items:center;font-size:10px;letter-spacing:.12em;color:#79c9ef;text-transform:uppercase;margin-bottom:6px;padding-right:22px}
.ms-bar{height:4px;border-radius:3px;background:#0a2b48;margin-top:9px;overflow:hidden}.ms-bar i{display:block;height:100%;background:linear-gradient(90deg,#2bbce9,#ff9a66);transform-origin:left}
.ms-ev{padding:8px 0;border-bottom:1px solid #1b3f5f44;font-size:14px;line-height:1.5;white-space:pre-wrap;color:#d9eefc;overflow-wrap:anywhere}.ms-ev small{display:block;color:#6f93ae;font-size:11px}
.ms-ev.tool{color:#8fb3cf;font-size:12.5px;padding:4px 0}.ms-ev.you{color:#ffd9c2}.ms-ev.error{color:#ffb3a3}.ms-ev.approval{color:#ffd98a}
.ms-steps{list-style:none;padding:0;margin:0 0 8px;font-size:13.5px}.ms-steps li{padding:3px 0;color:#a9c6db}.ms-steps li.completed{color:#7ff0c3}.ms-steps li.in_progress{color:#fff}
.ms-ask{background:#2b210c;border:1px solid #d9a441aa;border-radius:14px;padding:13px 14px;margin:0 0 12px;color:#ffe9bd;white-space:pre-wrap;overflow-wrap:anywhere}.ms-ask .ms-row{margin-top:10px}
.ms-file{display:flex;gap:10px;align-items:center;justify-content:space-between;padding:6px 0;border-bottom:1px solid #1b3f5f44;font-size:13px;overflow-wrap:anywhere}
.ms-pre{white-space:pre-wrap;overflow-wrap:anywhere;background:#030c18;border:1px solid #1e4a6d88;border-radius:12px;padding:12px;font:12.5px/1.5 ui-monospace,monospace;color:#cfe6f7}
.ms-say{margin-top:12px;display:grid;gap:8px}`;
const st=document.createElement('style');st.textContent=css;document.head.append(st);
const STATUS={queued:['Na fila','info'],running:['Trabalhando','run'],waiting:['Precisa de você','warn'],done:['Concluída','ok'],failed:['Falhou','bad'],cancelled:['Cancelada','info'],paused:['Pausada','warn'],interrupted:['Interrompida','warn']};
const MODEL={sonnet:'Claude Sonnet',haiku:'Claude Haiku',opus:'Claude Opus'},LIVE=['queued','running','waiting'];
const view=document.createElement('section');view.className='workspace';view.id='missionsView';
view.innerHTML=`<div class="panel-top"><h2>Missões</h2><button class="btn" id="msRefresh">Atualizar</button></div><div class="ms-top"><div class="ms-link" id="msLink"></div><div class="ms-link" id="msLimit" hidden></div></div>
<div class="ms-new" id="msNew" hidden><textarea id="msText" rows="3" maxlength="7800" placeholder="O que o Claude deve fazer neste projeto?" aria-label="Pedido para o Claude"></textarea>
<div class="ms-row"><select id="msProject" aria-label="Projeto"></select><select id="msModel" aria-label="Modelo"><option value="sonnet">Claude Sonnet (padrão)</option><option value="haiku">Claude Haiku (mais econômico)</option><option value="opus">Claude Opus (problemas difíceis)</option></select><label><input type="checkbox" id="msEdits" checked> Pode alterar arquivos do projeto</label><button class="btn primary" id="msStart">Começar missão</button></div></div><div class="ms-list" id="msList"></div>`;
document.getElementById('settingsView').before(view);
let state=null,link={known:false,ok:false,error:''},cur=null,events=[],last=0,known={},timer=0,polls=0,rid=0;
try{known=JSON.parse(localStorage.getItem('nx-missions')||'{}')}catch(_){}
const waiting=new Map();
const call=(body,cb)=>{const id='m'+Date.now().toString(36)+(++rid);waiting.set(id,cb||(()=>{}));if(!NX.nativeSend('claude',{id,body})){waiting.delete(id);cb&&cb({ok:false,error:'Abra o NEXUS no tablet para falar com o computador.'})}};
hooks.push((type,v)=>{
 if(type==='claude'){const cb=waiting.get(v.id);waiting.delete(v.id);cb&&cb(v.result||{ok:false,error:'Sem resposta'});return true}
 if(type==='claude_open'){NX.showView('missions');refresh(()=>v&&open(v));return true}
 if(type==='bridge_state'){setTimeout(()=>refresh(),200);return false}
 if(type==='resumed'){refresh();return false}return false});
const when=s=>{const d=new Date(s);return isNaN(d)?'':d.toLocaleString('pt-BR',{day:'2-digit',month:'2-digit',hour:'2-digit',minute:'2-digit'})};
const num=n=>Number(n||0).toLocaleString('pt-BR');
const badge=m=>{const s=STATUS[m.status]||['—','info'];return `<em class="st ${s[1]}">${s[0]}</em>`};
/* progress is only shown when Claude itself listed the steps */
const prog=m=>{const n=(m.steps||[]).length;if(!n)return null;return{n,done:m.steps.filter(s=>s.s==='completed').length}};
function refresh(after){call({op:'summary'},r=>{link={known:true,ok:!!r.ok,error:r.error||'',paired:r.paired!==false};if(r.ok){state=r;watch()}render();after&&after(r);plan()})}
function plan(){clearTimeout(timer);const live=state&&link.ok&&state.missions.some(m=>LIVE.includes(m.status));if(document.hidden)return;
 if(cur&&link.ok)timer=setTimeout(tail,1500);else if(live)timer=setTimeout(refresh,4000);else if(NX.view==='missions')timer=setTimeout(refresh,20000)}
function watch(){ // tells what changed since the last look, also after the tablet was off
 const next={};let fresh=false;for(const m of state.missions){const key=m.status+':'+(m.pending||[]).map(p=>p.id).join();next[m.id]=key;const old=known[m.id];if(old===key)continue;fresh=true;
  if(old===undefined&&!LIVE.includes(m.status))continue;
  if(m.status==='waiting')for(const p of m.pending)askCard(m,p);
  else if(m.status==='done')detail(m.id,d=>UI.push({kind:'notify',source:'Claude · '+m.project,title:m.title,text:d.result||'Missão concluída.',status:'done',ask:true,actions:[{label:'Abrir missão',primary:true,fn:()=>open(m.id)}]},true));
  else if(['failed','paused','interrupted'].includes(m.status)&&old!==undefined)UI.push({kind:'notify',source:'Claude · '+m.project,title:m.title,text:m.note||STATUS[m.status][0],status:'fail',ask:true,actions:[{label:'Abrir missão',primary:true,fn:()=>open(m.id)}]},true)}
 if(fresh||Object.keys(next).length!==Object.keys(known).length){known=next;try{localStorage.setItem('nx-missions',JSON.stringify(known))}catch(_){}}}
const reply=(m,p,allow,extra)=>call({op:'answer',mission:m.id,item:p.id,allow,...extra},r=>{if(!r.ok)NX.toast(r.error||'Não consegui responder ao computador.');refresh();if(cur===m.id)tail()});
function askCard(m,p){if(cur===m.id)return;const q=p.questions&&p.questions.length;
 UI.push({kind:'approve',source:'Claude · '+m.project,title:q?'Claude tem uma pergunta':'Claude pede autorização',text:q?p.questions.map(x=>x.q).join('\n'):p.text,status:'wait',actions:q?[{label:'Responder',primary:true,fn:()=>open(m.id)}]:[{label:'Autorizar',primary:true,fn:()=>reply(m,p,true)},{label:'Recusar',fn:()=>reply(m,p,false)},{label:'Ver missão',fn:()=>open(m.id)}]},true);
 if(NX.talk)NX.speak(q?'O Claude tem uma pergunta para você.':'O Claude pede autorização. '+p.text.slice(0,160))}
function render(){
 const l=$('msLink'),a=state&&state.account;const ok=link.ok&&a&&a.ok;
 l.innerHTML=!link.known?'<b><i class="ms-dot"></i>Procurando o computador…</b>':!link.ok?`<b><i class="ms-dot bad"></i>Computador indisponível</b><small>${esc(link.error||'Sem resposta do PC.')} ${link.paired?'Confira se o PC está ligado, na mesma rede Wi-Fi e com a janela do NEXUS aberta. Enquanto isso, as IAs gratuitas do tablet continuam respondendo.':'Abra o NEXUS no PC e faça o pareamento em Ajustes › Conexão com o PC.'}</small>`:
  `<b><i class="ms-dot ${ok?'ok':'bad'}"></i>${ok?'Claude conectado pela sua assinatura'+(a.plan?' ('+esc(a.plan)+')':''):'Computador ligado, Claude não está pronto'}</b><small>${ok?`Missões de hoje: ${Number(state.today)||0} de ${Number(state.daily)||0}. Usa os limites do seu plano. Créditos de API: não usados.`:esc(a.error)}</small>`;
 const lim=$('msLimit'),L=state&&state.limits;if(link.ok&&L&&L.status){lim.hidden=false;const t={five_hour:'janela de 5 horas',seven_day:'semana'}[L.type]||L.type;lim.innerHTML=`<b>Limite do plano</b><small>${L.used!=null?'Usado: '+Math.round(L.used<=1?L.used*100:L.used)+'%'+(t?' da '+esc(t):''):esc(L.status==='allowed'?'Dentro do limite':'Atenção: '+L.status)}${L.resets?'<br>Renova em '+esc(when(L.resets*1000)):''}<br>Informado pelo Claude Code em ${esc(when(L.at))}.</small>`}else lim.hidden=true;
 $('msNew').hidden=!ok||!state.projects.length;
 if(ok){const s=$('msProject'),k=s.value,html=state.projects.map(p=>`<option value="${esc(p.id)}">${esc(p.name)}</option>`).join('');if(s.dataset.k!==html){s.dataset.k=html;s.innerHTML=html;if(k)s.value=k}}
 const ms=state?state.missions:[];
 $('msList').innerHTML=ms.map(m=>{const p=prog(m);return `<div class="nx-card ms-card${m.status==='waiting'?' alert':''}" data-x="mission" data-mission="${esc(m.id)}"><button class="nx-xbtn" aria-label="Expandir">⤢</button><div class="hd">${esc(m.project)} ${badge(m)}</div><b>${esc(m.title)}</b><small>${esc(MODEL[m.model]||m.model||'')} · ${esc(when(m.updated))}${Number(m.files)>0?' · '+Number(m.files)+(Number(m.files)===1?' arquivo':' arquivos'):''}</small>${m.note?`<small>${esc(m.note)}</small>`:''}${p?`<small>${p.done} de ${p.n} etapas</small><div class="ms-bar"><i style="width:${Math.round(p.done/p.n*100)}%"></i></div>`:''}</div>`}).join('')||(link.ok?`<div class="nx-card empty">${state&&!state.projects.length?'Nenhum projeto cadastrado ainda. No PC, abra PROJETOS_NEXUS_PC.cmd e escolha as pastas.':'Nenhuma missão ainda. Escreva acima ou diga: “FOM, abra meu projeto Parverso no Claude e continue o cadastro”.'}</div>`:'');
}
function detail(id,cb,since=0){call({op:'detail',mission:id,since},r=>{if(r.ok)cb(r.mission);else if(since===0)NX.toast(r.error||'Sem resposta do computador.')})}
function open(id){cur=id;events=[];last=0;detail(id,m=>{const c=view.querySelector(`[data-mission="${id}"]`);const box=expand(c&&c.offsetParent?c:null,'Claude · '+m.project,m.title,'<div id="msBody"></div>',[]);if(box)box.dataset.mission=id;apply(m);plan()})}
function tail(){if(!cur)return;if(document.getElementById('nxExpand').hidden||!$('msBody')){cur=null;refresh();return}detail(cur,m=>{apply(m);const i=state?state.missions.findIndex(x=>x.id===m.id):-1;if(i>=0){state.missions[i]=m;watch();}plan()},last)}
function apply(m){const fresh=m.events||[];if(fresh.length){events=events.concat(fresh).slice(-300);last=events[events.length-1].n}
 const body=$('msBody');if(!body)return;const sig=JSON.stringify([m.status,m.pending,m.steps,m.file_list,last,m.usage]);if(body.dataset.sig===sig)return;if(body.dataset.sig&&UI.later(body,'mission',()=>{if(cur===m.id)apply({...m,events:[]})}))return;const typed=$('msMore')?$('msMore').value:'',focus=document.activeElement===$('msMore');body.dataset.sig=sig;
 const p=prog(m),u=m.usage||{};
 body.innerHTML=`<div class="nx-kpis"><div><small>Situação</small><b>${badge(m)}</b></div><div><small>Inteligência</small><b style="font-size:15px">${esc(m.real_model||MODEL[m.model]||'')}</b></div>${p?`<div><small>Etapas</small><b>${p.done}/${p.n}</b></div>`:''}${u.out?`<div><small>Tokens (entrada · saída)</small><b style="font-size:15px">${num(u.in)} · ${num(u.out)}</b></div>`:''}${u.seconds?`<div><small>Tempo do Claude</small><b style="font-size:15px">${Number(u.seconds)>90?Math.round(u.seconds/60)+' min':u.seconds+' s'}</b></div>`:''}</div>
 ${m.note?`<p class="ms-ev error">${esc(m.note)}</p>`:''}
 ${(m.pending||[]).map(q=>q.questions?`<div class="ms-ask" data-q="${esc(q.id)}">${q.questions.map((x,i)=>`<div><b>${esc(x.q)}</b><div class="ms-row">${x.options.map(o=>`<button class="btn" data-opt="${i}" data-v="${esc(o)}">${esc(o)}</button>`).join('')}</div><input data-free="${i}" placeholder="Ou escreva sua resposta" aria-label="Sua resposta"></div>`).join('')}<div class="ms-row"><button class="btn primary" data-send>Enviar resposta</button></div></div>`:`<div class="ms-ask" data-p="${esc(q.id)}"><b>Claude pede autorização</b>\n${esc(q.text)}<div class="ms-row"><button class="btn primary" data-yes>Autorizar só desta vez</button><button class="btn" data-no>Recusar</button></div></div>`).join('')}
 ${(m.steps||[]).length?`<h4>Etapas</h4><ul class="ms-steps">${m.steps.map(s=>`<li class="${esc(s.s)}">${s.s==='completed'?'✓':s.s==='in_progress'?'▸':'○'} ${esc(s.t)}</li>`).join('')}</ul>`:''}
 ${(m.file_list||[]).length?`<h4>Arquivos criados ou alterados</h4>${m.file_list.map(f=>`<div class="ms-file"><span>${esc(f)}</span><button class="btn small" data-file="${esc(f)}">Ver</button></div>`).join('')}`:''}
 <h4>Andamento</h4><div>${events.map(e=>`<div class="ms-ev ${esc(e.kind)}">${e.kind==='you'||e.kind==='claude'?`<small>${e.kind==='you'?'Você':'Claude'} · ${esc(when(e.at))}</small>`:''}${esc(e.text)}</div>`).join('')}</div>
 <div class="ms-say">${LIVE.includes(m.status)?'':`<textarea id="msMore" rows="2" maxlength="7800" placeholder="Continuar nesta mesma conversa…" aria-label="Continuar a missão"></textarea>`}<div class="ms-row">${LIVE.includes(m.status)?`${m.status==='queued'?'<button class="btn" data-op="priority">Passar na frente</button>':''}<button class="btn" data-op="pause">Pausar</button><button class="btn danger" data-op="cancel">Cancelar</button>`:`<button class="btn primary" id="msGo">Enviar</button>${['paused','interrupted','failed','cancelled'].includes(m.status)?'<button class="btn" data-op="resume">Retomar</button>':''}${m.result?'<button class="btn" id="msRead">🔊 Ler resultado</button>':''}`}</div></div>`;
 if($('msMore')){$('msMore').value=typed;if(focus)$('msMore').focus()}
 body.querySelectorAll('[data-p]').forEach(d=>{const q=m.pending.find(x=>x.id===d.dataset.p);d.querySelector('[data-yes]').onclick=()=>reply(m,q,true);d.querySelector('[data-no]').onclick=()=>reply(m,q,false)});
 body.querySelectorAll('[data-q]').forEach(d=>{const q=m.pending.find(x=>x.id===d.dataset.q),pick={};d.querySelectorAll('[data-opt]').forEach(b=>b.onclick=()=>{pick[b.dataset.opt]=b.dataset.v;d.querySelectorAll(`[data-opt="${b.dataset.opt}"]`).forEach(x=>x.classList.toggle('primary',x===b))});
  d.querySelector('[data-send]').onclick=()=>{const answers={};q.questions.forEach((x,i)=>{const v=d.querySelector(`[data-free="${i}"]`).value.trim()||pick[i];if(v)answers[x.q]=v});if(Object.keys(answers).length<q.questions.length)return NX.toast('Responda todas as perguntas.');reply(m,q,true,{answers})}});
 body.querySelectorAll('[data-op]').forEach(b=>b.onclick=()=>{b.disabled=true;call({op:b.dataset.op,mission:m.id},r=>{if(!r.ok)NX.toast(r.error);tail()})});
 body.querySelectorAll('[data-file]').forEach(b=>b.onclick=()=>call({op:'file',mission:m.id,name:b.dataset.file},r=>{if(!r.ok)return NX.toast(r.error);const f=r.file;cur=null;expand(b,'Arquivo · '+m.project,f.name,f.image?`<img src="${esc(f.image)}" alt="${esc(f.name)}" style="max-width:100%;border-radius:12px">`:`<pre class="ms-pre">${esc(f.text)}</pre>${f.cut?'<p class="nx-src">Mostrando o começo. O arquivo completo está no PC.</p>':''}`,[{label:'Voltar à missão',primary:true,fn:()=>open(m.id)}])}));
 if($('msGo'))$('msGo').onclick=()=>{const t=$('msMore').value.trim();if(!t)return NX.toast('Escreva o que o Claude deve fazer agora.');$('msMore').value='';start({mission:m.id,text:t,model:m.model},()=>tail())};
 if($('msRead'))$('msRead').onclick=()=>NX.speak(m.result.slice(0,3000));
}
/* the same request keeps its id, so repeating it after a dropped connection never starts it twice */
function start(o,cb,id){const body={op:'start',rid:id||('t'+Date.now().toString(36)+Math.random().toString(36).slice(2,8)),...o};call(body,r=>{if(r.ok){refresh();cb&&cb(r.mission);return}
 UI.push({kind:'notify',source:'Claude',title:'A missão não começou',text:r.error||'O computador não respondeu.',status:'fail',actions:[{label:'Tentar de novo',primary:true,fn:()=>start(o,cb,body.rid)},{label:'Pedir às IAs gratuitas',fn:()=>NX.submitDirect(o.text)}]},true)})}
$('msStart').onclick=()=>{const text=$('msText').value.trim();if(!text)return NX.toast('Escreva o que o Claude deve fazer.');start({project:$('msProject').value,text,model:$('msModel').value,edits:$('msEdits').checked},m=>{$('msText').value='';open(m.id)})};
$('msRefresh').onclick=()=>refresh();
UI.DETAIL.mission=el=>open(el.dataset.mission);
view.addEventListener('click',e=>{const c=e.target.closest('.ms-card');if(c&&!e.target.closest('.nx-xbtn'))open(c.dataset.mission)});
document.addEventListener('visibilitychange',()=>{if(!document.hidden)refresh()});
window.NXonView=v=>{if(v==='missions')refresh()};
window.NXmissions={refresh,open,get state(){return state}};
setTimeout(()=>refresh(),2500);
})();
