/* The person's commands in the neural network and in the list beside it, and the recommended tasks on screen.
   Loaded by nexus-core.js. Everything shown comes from the tablet (core/Comandos); nothing is stored here. */
(()=>{
'use strict';
const NX=window.NX,UI=window.NXui,$=id=>document.getElementById(id);if(!NX||!UI||window.NXcomandos)return;const {esc,hooks}=UI;
let data={comandos:[],tarefas:{stamp:'',itens:[],falhas:[],categorias:[]}},seen=null,answered=false,showing='',ran=false,timer=0,greeted=false,routines;
const css=document.createElement('style');
css.textContent='.cm-p{margin:0 0 10px;line-height:1.45}.cm-st{display:inline-block;border:1px solid #53789660;border-radius:99px;padding:3px 11px;font-size:13px;margin-bottom:10px}.cm-st.on{color:#35d99b}.cm-st.off{color:#ffb48a}.cm-ol{margin:0 0 10px;padding-left:22px;line-height:1.6}.cm-small{color:#a4b7c8;font-size:13px}.cm-f{display:block;margin:10px 0 4px;font-size:13px;color:#a4b7c8}.cm-i{width:100%;box-sizing:border-box;border-radius:12px;border:1px solid #53789660;background:#0006;color:inherit;font:inherit;padding:10px 12px}.cm-g{margin:14px 0 4px;font-size:13px;letter-spacing:.08em;text-transform:uppercase;color:#8cc4ff}.cm-g.u{color:#ff9f9f}.cm-t{display:flex;gap:10px;align-items:center;padding:8px 0;border-top:1px solid #53789630}.cm-t>div{flex:1;min-width:0}.cm-t b{display:block;font-weight:600}.cm-t small{display:block;color:#a4b7c8;font-size:12.5px;overflow-wrap:anywhere}.cm-t .btn{flex:none;min-height:44px}#oniItems .cm-list h3{--c:#5ee0c1}#oniItems .cm-list button{--c:#5ee0c1}';
document.head.append(css);
const ask=()=>NX.nativeSend('core_comandos'),find=id=>data.comandos.find(c=>c.id===id);
const when=s=>{const m=/^(\d{4})-(\d\d)-(\d\d)T(\d\d:\d\d)/.exec(s||'');return m?m[3]+'/'+m[2]+' às '+m[4]:'sem registro'};
const box=(source,title,html,actions)=>window.NXexpand&&NXexpand.open(null,source,title,html,actions);
const isOpen=what=>showing===what&&window.NXexpand&&NXexpand.open_;
const run=text=>{NXexpand.close();showing='';ran=true;NX.submitDirect(text)};
const later=()=>setTimeout(ask,250);

function open(id){
 const c=find(id);if(!c)return ask();showing=id;
 const zap=c.tipo==='whatsapp',state=zap?(c.ativa?'Ligado':'Desligado'):c.ativa?'Ativo':'Desligado';
 let h='<span class="cm-st '+(c.ativa?'on':'off')+'">'+state+'</span><p class="cm-p">'+esc(c.descricao)+'</p><ol class="cm-ol">'+c.passos.map(p=>'<li>'+esc(p)+'</li>').join('')+'</ol>';
 if(zap)h+='<p class="cm-p">'+esc(c.estado)+'</p>';else h+='<p class="cm-small">Última vez: '+when(c.ultima)+'.</p>';
 const a=[];
 if(zap){a.push(c.ativa?{label:'Desligar',primary:true,fn:()=>run('parar comando whatsapp')}:{label:'Ligar',primary:true,fn:()=>run('comando whatsapp ligado')});h+='<p class="cm-small">Comando fixo: as respostas vêm da base da empresa, então não dá para editar nem excluir aqui.</p>'}
 else if(c.tipo==='relatorio'){a.push({label:'Executar',primary:true,fn:()=>run('relatório do dia')});h+='<p class="cm-small">Comando fixo: não dá para editar, desligar nem excluir.</p>'}
 else{
  if(c.ativa)a.push({label:'Executar',primary:true,fn:()=>run(c.chave)});
  a.push({label:'Editar',fn:()=>edit(id)},{label:c.ativa?'Desligar':'Ligar',primary:!c.ativa,fn:()=>{NX.nativeSend('core_routine',{name:c.chave,on:!c.ativa});later()}},{label:'Excluir',fn:()=>remove(id)});
  if(c.passos.some(p=>/tarefas recomendadas/i.test(p))&&data.tarefas.itens.length)a.push({label:'Ver tarefas',fn:tasks})}
 box('Comando',c.nome,h,a)}

function remove(id){const c=find(id);if(!c)return;showing='';
 box('Comando','Excluir "'+c.nome+'"?','<p class="cm-p">O comando sai da lista. Para ter de novo, é só ensinar outra vez.</p>',[{label:'Manter',primary:true,fn:()=>open(id)},{label:'Excluir mesmo',fn:()=>{NX.nativeSend('core_routine_delete',{name:c.chave});NXexpand.close();later()}}])}

function edit(id){const c=find(id);if(!c)return;showing='';
 let h='<label class="cm-f" for="cmFrase">O que o comando faz, na ordem (separe com vírgula)</label><textarea id="cmFrase" class="cm-i" rows="4" maxlength="800">'+esc(c.frase)+'</textarea>';
 if(c.playlist!==undefined)h+='<label class="cm-f" for="cmList">Playlist do Spotify (nome)</label><input id="cmList" class="cm-i" maxlength="80" value="'+esc(c.playlist)+'"><label class="cm-f" for="cmLink">Link exato da playlist (Compartilhar, Copiar link)</label><input id="cmLink" class="cm-i" maxlength="200" inputmode="url" value="'+esc(c.link)+'" placeholder="https://open.spotify.com/playlist/…">';
 h+='<p class="cm-small">Exclusão, envio, compra e instalação não entram em comando.</p>';
 box('Editar comando',c.nome,h,[{label:'Salvar',primary:true,fn:()=>{const p={name:c.chave},f=$('cmFrase').value.trim(),l=$('cmList'),k=$('cmLink');
   if(f&&f!==c.frase)p.frase=f;if(l&&l.value.trim()!==c.playlist)p.playlist=l.value.trim();if(k&&k.value.trim()!==c.link)p.link=k.value.trim();
   if(Object.keys(p).length>1)NX.nativeSend('core_comando_salvar',p);NXexpand.close()}},{label:'Cancelar',fn:()=>open(id)}])}

function tasks(){
 const t=data.tarefas;showing='tarefas';let h='';
 if(t.falhas.length)h+='<p class="cm-p" style="color:#ffb48a">Não consegui ler: '+esc(t.falhas.join('; '))+'.</p>';
 if(!t.itens.length)h+='<p class="cm-p">Nada para agora no que foi lido.</p>';
 for(const cat of t.categorias){const g=t.itens.filter(i=>i.categoria===cat);if(!g.length)continue;
  h+='<h4 class="cm-g'+(cat==='Urgente'?' u':'')+'">'+esc(cat)+'</h4>'+g.map(i=>'<div class="cm-t"><div><b>'+esc(i.n+'. '+i.titulo)+'</b>'+(i.detalhe?'<small>'+esc(i.detalhe)+'</small>':'')+'<small>'+esc(i.porque)+' · '+esc(i.origem)+'</small></div><button class="btn small" data-cm="feita" data-id="'+esc(i.id)+'">Feita</button><button class="btn small" data-cm="adiar" data-id="'+esc(i.id)+'">Adiar</button></div>').join('')}
 box('Comando','Tarefas recomendadas',h,[])}
document.addEventListener('click',e=>{const b=e.target.closest?.('#nxExpand [data-cm]');if(!b)return;b.disabled=true;NX.nativeSend('core_tarefa',{id:b.dataset.id,op:b.dataset.cm})});

/* The list beside the network has its own fixed groups: this one goes on top of them, whenever the list is redrawn. */
let watched=null;
function group(){
 const items=$('oniItems');if(!items)return;if(!watched){watched=new MutationObserver(group);}watched.disconnect();
 items.querySelector('.cm-list')?.remove();
 const k=(document.querySelector('#oniList input')?.value||'').trim().toLocaleLowerCase('pt-BR'),l=data.comandos.filter(c=>!k||c.nome.toLocaleLowerCase('pt-BR').includes(k));
 if(l.length){const s=document.createElement('div');s.className='cm-list';s.style.display='contents';const h=document.createElement('h3');h.textContent='Comandos · '+l.length;s.append(h,...l.map(c=>{const b=document.createElement('button');b.type='button';b.innerHTML='<span>'+esc(c.nome)+'</span>'+(c.tipo==='whatsapp'?'<small>'+(c.ativa?'ligado':'desligado')+'</small>':c.ativa?'':'<small>desligado</small>');b.onclick=()=>{open(c.id);if(innerWidth<900)document.querySelector('#oniList header button')?.click()};return b}));
  if(k)items.querySelectorAll(':scope>p').forEach(p=>p.remove());items.prepend(s)}
 watched.observe(items,{childList:true})}
document.addEventListener('input',e=>{if(e.target.closest?.('#oniList'))setTimeout(group,0)});
document.addEventListener('click',e=>{if(e.target.closest?.('#oniListBtn')){ask();setTimeout(group,0)}});

/* Notifications the screen already received (Avisos leaves banks and password apps out). Only in memory, only for the tasks. */
const notes=new Map();let noteTimer=0;
function note(n){if(!n||!n.key||n.media)return;notes.delete(n.key);notes.set(n.key,{package:n.package,app:n.app,title:n.title,text:n.text,at:n.at,secret:!!n.secret});while(notes.size>60)notes.delete(notes.keys().next().value)}
function shareNotes(){clearTimeout(noteTimer);noteTimer=setTimeout(()=>NX.nativeSend('core_notes',{items:[...notes.values()]}),300)}

hooks.push((type,v)=>{
 if(type==='core_comandos'){data=typeof v==='string'?JSON.parse(v):v;const stamp=data.tarefas.stamp;
  window.NXenergy&&NXenergy.sync();group();
  if(answered&&stamp&&stamp!==seen)tasks();else if(isOpen('tarefas'))tasks();else if(showing&&showing!=='tarefas'&&isOpen(showing))find(showing)?open(showing):NXexpand.close();
  seen=stamp;answered=false;return true}
 if(type==='tablet_note'){note(v);shareNotes()}
 else if(type==='tablet_notes'){(Array.isArray(v)?v:[]).forEach(note);shareNotes()}
 else if(type==='agent_reply'){answered=true;if(ran){ran=false;if(v&&!v.aloud&&!$('directRead')?.checked&&v.text)NX.speak(v.text)}clearTimeout(timer);timer=setTimeout(ask,150)}
 else if(type==='resumed'||type==='status'&&!greeted){greeted=true;clearTimeout(timer);timer=setTimeout(ask,200)}
 else if(type==='core_panel'){let r;try{r=JSON.stringify((typeof v==='string'?JSON.parse(v):v)?.rotinas)}catch(_){}if(r!==routines){routines=r;clearTimeout(timer);timer=setTimeout(ask,200)}} /* a routine was switched or deleted in Ajustes */
 return false});

window.NXcomandos={open,tasks,ask,get list(){return data.comandos},get data(){return data}};
ask();
})();
