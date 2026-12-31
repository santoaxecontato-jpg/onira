/* Energy points: what is really going on, spread over the planet. Nothing here is drawn as active unless a source confirmed it. */
(()=>{
'use strict';
const NX=window.NX,UI=window.NXui;if(!NX||!UI)return;const {esc,push,hooks}=UI,$=id=>document.getElementById(id);
const CATS=[['project','Projetos','#3fe6ff'],['ai','Inteligências e agentes','#b57bff'],['auto','Automações','#46e896'],['time','Agenda e tarefas','#ffcb5c'],['app','Aplicativos e ferramentas','#4d9bff'],['alert','Alertas e aprovações','#ff5a4f'],['info','Concluídas e avisos','#eef6ff'],['cmd','Comandos','#2fe0b8']];
/* ONIRA: the same categories in the functional palette of the brand */
if(window.ONIRA)['#8cc4ff','#ff6b57','#c2b6ff','#f7c76a','#b9c6d6','#ff9f9f','#65d9ad','#5ee0c1'].forEach((c,i)=>CATS[i][2]=c);
let colors={};try{colors=JSON.parse(localStorage.getItem('nx-colors')||'{}')||{}}catch(_){}
const color=k=>/^#[0-9a-f]{6}$/i.test(colors[k]||'')?colors[k]:CATS.find(c=>c[0]===k)[2],rgb=h=>[1,3,5].map(i=>parseInt(h.slice(i,i+2),16));
/* 64 evenly spread places; each activity keeps its place while it exists */
const N=64,SLOT=Array.from({length:N},(_,i)=>{const y=(1-2*(i+.5)/N)*.86,r=Math.sqrt(1-y*y),a=i*2.399963;return[Math.sin(a)*r,y,Math.cos(a)*r]});
const seat=new Map();
const hash=s=>{let h=2166136261;for(const c of s)h=Math.imul(h^c.charCodeAt(0),16777619);return h>>>0};
function place(key,used){let i=seat.get(key);if(i===undefined||used.has(i)){i=hash(key)%N;while(used.has(i))i=(i+7)%N;seat.set(key,i)}used.add(i);return SLOT[i]}
let ais=[],media=[],status=null,busy=null,lastAi='';
hooks.push((type,v)=>{
 if(type==='ai_list'){ais=v?.providers||[];sync()}
 else if(type==='media_jobs'){const before=media;media=Array.isArray(v)?v:[];sync();for(const m of media)if(m.state!=='run'&&before.find(b=>b.id===m.id&&b.state==='run'))mediaCard(m)}
 else if(type==='status'){status=v;sync()}
 else if(type==='agent_step'||type==='agent_reply'){if(type==='agent_reply'&&v&&v.provider)lastAi=v.provider;setTimeout(sync,30)}
 else if(['sched','sched_changed','running','bridge_dashboard','calendar'].includes(type))setTimeout(sync,30);
 return type==='media_jobs'});
const hm=t=>new Date(t).toLocaleTimeString('pt-BR',{hour:'2-digit',minute:'2-digit'});
const card=(source,title,text,actions=[],st='info')=>push({kind:'star',source,title,text,status:st,actions},true);
function mediaCard(m){const n=document.createElement('div');if(m.preview){const i=document.createElement('img');i.src=m.preview;i.alt=m.prompt;i.style.cssText='width:100%;border-radius:12px;margin-bottom:8px';n.append(i)}const p=document.createElement('div');p.textContent=m.state==='run'?'Em produção desde '+hm(m.at)+'. Mantenha o NEXUS aberto; eu aviso quando ficar pronto.':m.state==='done'?'Pronto. Salvo em '+m.where+'.\n'+(m.note||''):m.error||'Não deu certo.';p.style.whiteSpace='pre-wrap';n.append(p);
 push({kind:'star',source:m.kind==='video'?'Vídeo por IA':'Imagem por IA',title:m.prompt,node:n,status:m.state==='run'?'run':m.state==='done'?'done':'fail',actions:m.state==='done'?[{label:'Abrir',primary:true,fn:()=>NX.nativeSend('file_open',{path:m.path})}]:[]},true)}
/* New functions of ONIRA, shown as command stars. A touch opens the function's screen or card; nothing runs or leaves the tablet by itself. */
const ask=t=>({label:t,fn:()=>NX.submitDirect(t)});
const FUNCTIONS=[
 ['rivais','Buscar concorrentes',()=>window.OniraBusiness?.open?window.OniraBusiness.open('','.rv'):NX.showView('business')],
 ['acoes','Ações recomendadas',()=>NX.showView('dashboard')],
 ['academia','Academia',()=>{let on=false;try{on=Number(localStorage.getItem('onira-sobase'))>Date.now()}catch(_){}card('Comando','Academia',on?'Ligada: respondo só com o que está em mim, sem IA de fora e sem internet.':'Ligada, respondo só com o que está em mim, sem IA de fora e sem internet, por 30 minutos. Também dá para dizer: ligue a academia.',[on?{label:'Desligar',primary:true,fn:()=>NX.submitDirect('desligue a academia')}:{label:'Ligar',primary:true,fn:()=>NX.submitDirect('ligue a academia')},ask('analise o caixa'),ask('organize minhas obrigações'),ask('qual a diferença entre ME e MEI?')])}],
 ['catalogo','Catálogo de ferramentas',()=>card('Comando','Catálogo de ferramentas','Diz o que tenho para cada tipo de tarefa, se está pronto e se custa algo.',[ask('quais ferramentas você tem para imagem'),ask('quais ferramentas você tem para vídeo'),ask('por que você trocou de ferramenta')])]];
function collect(){
 const out=[],add=(cat,key,label,live,open,o={})=>out.push({cat,key:cat+':'+key,label:String(label||'').slice(0,60),live,open,...o});
 const M=window.NXmissions?.state,miss=M?.missions||[],now=Date.now(),S=NX.snapshot||{};
 // the person's commands (onira-comandos.js), first so they are never cut off
 for(const c of window.NXcomandos?.list||[])add('cmd',c.id,c.nome,c.tipo==='whatsapp'&&c.ativa?.55:c.ativa?.3:.05,()=>NXcomandos.open(c.id),{show:true,s:3.6});
 for(const [id,name,open] of FUNCTIONS)add('cmd','fn-'+id,name,.05,open,{show:id==='rivais',s:3.6}); /* only the one he asked for keeps its name in the overview */
 // projects registered on the PC
 for(const p of(M?.projects||[]).slice(0,10)){const run=miss.filter(m=>m.project===p.name&&['running','waiting','queued'].includes(m.status)),last=miss.find(m=>m.project===p.name);
  add('project',p.id,p.name,run.length?1:.15,()=>card('Projeto no computador',p.name,(run.length?run.length+(run.length===1?' missão em andamento.':' missões em andamento.'):'Nenhuma missão em andamento.')+(last?'\nÚltima: '+last.title+'.':''),[{label:'Abrir missões',primary:true,fn:()=>NX.showView('missions')}],run.length?'run':'info'),{show:run.length>0})}
 // Claude sessions
 for(const m of miss.filter(m=>['running','queued'].includes(m.status)).slice(0,5))add('ai','m'+m.id,'Claude · '+m.project,1,()=>NXmissions.open(m.id),{show:true,s:4});
 for(const m of miss.filter(m=>m.status==='waiting').slice(0,5))add('alert','m'+m.id,'Autorizar: '+m.project,1,()=>NXmissions.open(m.id),{show:true,s:4});
 for(const m of miss.filter(m=>['failed','interrupted','paused'].includes(m.status)&&now-Date.parse(m.updated)<864e5).slice(0,4))add('alert','m'+m.id,m.title,.45,()=>NXmissions.open(m.id),{show:true});
 for(const m of miss.filter(m=>m.status==='done'&&now-Date.parse(m.updated)<864e5).slice(0,5))add('info','m'+m.id,m.title,.25,()=>NXmissions.open(m.id));
 // AIs with a key on this tablet
 for(const p of ais.filter(p=>p.ready&&p.on!==false)){const working=!!NX.pending&&lastAi===p.name;add('ai',p.id,p.name,working?1:p.resting?0:.25,()=>card('Inteligência artificial',p.name,(p.resting?'Em pausa: atingiu o limite ou falhou há pouco. O NEXUS usa outra enquanto isso.':'Conectada e disponível.')+(p.model?'\nModelo: '+p.model:'')+(p.p50?'\nPrimeira palavra: '+(p.p50/1000).toFixed(1).replace('.',',')+' s na metade das vezes.':''),[{label:'Ajustes',fn:()=>NX.showView('settings')}],p.resting?'wait':'info'))}
 if(NX.pending)add('ai','agora','ONI trabalhando',1,()=>card('ONI','Respondendo ao seu pedido',($('caption')?.textContent||'').trim()||'Trabalhando.',[{label:'Parar',fn:()=>NX.nativeSend('agent_stop')}],'run'),{show:true,s:4.2});
 for(const m of media.filter(m=>m.state==='run'||now-m.at<36e5).slice(-6))add(m.state==='run'?'ai':m.state==='done'?'info':'alert','x'+m.id,(m.kind==='video'?'Vídeo: ':'Imagem: ')+m.prompt,m.state==='run'?1:.3,()=>mediaCard(m),{show:m.state==='run'});
 // agents that reported to the panel in the last day
 const src=new Map();for(const n of(S.notifications||[]))if(!src.has(n.source))src.set(n.source,n);
 for(const [k,n] of[...src].slice(0,10))add('auto',k||'agente',k||'Agente',.2,()=>card('Automação · último aviso',n.title,(n.text||'')+'\n\nO tablet recebe o resultado quando a automação termina; ele não acompanha a execução ao vivo.',[{label:'Abrir painel',primary:true,fn:()=>NX.showView('dashboard')}],n.status||'done'));
 // agenda and scheduled actions
 for(const it of(UI.sched.items||[]).slice(0,8))add('time','s'+it.id,it.time+' · '+it.text,it.enabled===false?0:.35,()=>UI.editSched(it),{show:it.enabled!==false});
 const d=new Date(),key=new Date(d-d.getTimezoneOffset()*6e4).toISOString().slice(0,10);
 for(const e of(NX.calendar?.items||[]).filter(e=>e.date===key).slice(0,5))add('time','c'+e.date+e.time+e.title,(e.time?e.time+' · ':'')+e.title,.3,()=>card('Compromisso de hoje',e.title,(e.time?'Às '+e.time:'Dia todo')+(e.source?'\nAgenda: '+e.source:''),[{label:'Abrir agenda',primary:true,fn:()=>NX.showView('calendar')}]),{show:true});
 add('time','novo','＋ Agendar ação',.1,()=>UI.editSched(null),{show:true});
 // apps really in use, and the pages of NEXUS
 const R=UI.running;if(R.granted)for(const a of(R.apps||[]).slice(0,9))add('app',a.package,a.label,.35,()=>UI.starCard({app:a}));else add('app','uso','Mostrar apps em uso',.1,()=>UI.starCard({usage:true}));
 for(const p of UI.pages)add('app','p'+p[0],p[1],0,()=>UI.starCard({page:p}),{s:2.4});
 // permissions that stop something from working
 if(status?.perms&&status.perms.screen===false)add('alert','tela','Controle de tela desligado',.3,()=>card('Permissão','O controle de tela está desligado','Sem ele, a ONIRA não consegue tocar e escrever em outros aplicativos.',[{label:'Abrir Ajustes',primary:true,fn:()=>NX.showView('settings')}],'wait'));
 return out}
let points=[];
function sync(){
 const list=collect().slice(0,60),used=new Set();for(const p of list){const i=seat.get(p.key);if(i!==undefined)used.has(i)?seat.delete(p.key):used.add(i)}used.clear();
 const keep=list.filter(p=>seat.has(p.key)),fresh=list.filter(p=>!seat.has(p.key));let names=0;
 points=keep.concat(fresh).map(p=>({...p,d:place(p.key,used),c:rgb(color(p.cat)),s:p.s||(p.live>.5?3.8:3.1),ph:hash(p.key)%628/100}));
 for(const p of points.slice().sort((a,b)=>(b.cat==='cmd')-(a.cat==='cmd')||b.live-a.live))p.show=!!p.show&&names++<12;
 for(const k of[...seat.keys()])if(!points.some(p=>p.key===k))seat.delete(k);
 draw();
}
/* A scene that has no place for the group "cmd" yet draws the commands with the automations, keeping their colour and names. */
function draw(){
 if(!UI.scene)return;const own=(UI.scene.groups||[]).includes('cmd'),list=points.map(p=>own||p.cat!=='cmd'?p:{...p,cat:'auto'});UI.scene.setSurface(list);list.forEach((c,i)=>{if(c!==points[i])points[i].d=c.d})}
window.NXenergy={sync,get points(){return points},face(key,now){const p=points.find(p=>p.key===key);if(p)NX.orbitHost.look(p.d,now);return !!p}};
/* colors */
(()=>{const more=$('moreSlot')?.closest('.set');if(!more)return;const b=document.createElement('div');b.className='set';b.innerHTML='<h3>Pontos de energia</h3><p>Cada cor é um tipo de atividade na superfície do planeta. O brilho pulsa quando algo está acontecendo agora.</p>'+CATS.filter(c=>c[0]!=='cmd').map(c=>`<div class="set-row"><div><b>${esc(c[1])}</b><small data-n="${c[0]}"></small></div><input type="color" data-c="${c[0]}" value="${color(c[0])}" aria-label="Cor de ${esc(c[1])}" style="width:52px;height:40px;border:0;background:none"></div>`).join('')+'<button class="btn" id="nxColors">Voltar às cores originais</button>';
 more.before(b);const store=()=>{try{localStorage.setItem('nx-colors',JSON.stringify(colors))}catch(_){}sync()};
 b.querySelectorAll('[data-c]').forEach(i=>i.oninput=()=>{colors[i.dataset.c]=i.value;store()});$('nxColors').onclick=()=>{colors={};b.querySelectorAll('[data-c]').forEach(i=>i.value=color(i.dataset.c));store()};
 const old=window.NXonView;window.NXonView=v=>{old&&old(v);if(v==='universe')sync();if(v==='settings')b.querySelectorAll('[data-n]').forEach(s=>{const n=points.filter(p=>p.cat===s.dataset.n).length;s.textContent=n===1?'1 ponto agora':n+' pontos agora'})}})();
setInterval(()=>{if(NX.view==='universe'&&!document.hidden)sync()},4000);sync();
})();
