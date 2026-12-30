/* ONIRA knows her own settings: one list says what exists, how to read it and how to change it, always through the function of the button itself.
   A new setting enters here, with its category and where it is, and qa/ui-smoke.mjs fails while it does not. Also draws "Expansão de Capacidades". */
(()=>{
'use strict';
const NX=window.NX,UI=window.NXui,$=id=>document.getElementById(id);if(!NX||!UI)return;const {esc,hooks,push}=UI,send=NX.nativeSend;
const read=(k,d)=>{try{return localStorage.getItem(k)??d}catch(_){return d}},store=(k,v)=>{try{localStorage.setItem(k,v)}catch(_){}},press=(id,want,is)=>{if(is()!==want)$(id)?.click()},onoff={on:'Ligado',off:'Desligado'};
const pick=(id,v)=>{const s=$(id);if(s){s.value=v;s.dispatchEvent(new Event('change'))}},voice=(key,v)=>send('voice_set',{key,value:v}),cfg=k=>window.NXvoice?.cfg?.[k];
/* chave: where the page keeps it (for the test) */
const L=[
 {id:'modo_voz',cat:'voz',alvo:'#wakeBtn',explica:'Decide se eu ouço um pedido por toque, converso sem parar ou espero você dizer ONI.',nome:'Modo de voz',outros:'modo de conversa|modo do microfone',chave:['nx-voice','nexus-wake'],opcoes:{single:'Um comando',cont:'Conversa contínua',name:'Ativar pelo nome'},get:()=>NX.voiceMode(),set:v=>NX.setVoiceMode(v)},
 {id:'silencio',cat:'voz',alvo:'Encerrar a conversa contínua',explica:'Quanto tempo de silêncio seguido desliga o microfone na conversa contínua.',nome:'Encerrar conversa por silêncio',outros:'tempo de silêncio|limite de silêncio',chave:['nx-talk-quiet'],opcoes:{30:'30 segundos',60:'1 minuto',120:'2 minutos',300:'5 minutos'},get:()=>read('nx-talk-quiet','60'),set:v=>store('nx-talk-quiet',v)},
 {id:'espera_nome',cat:'voz',alvo:'Parar de escutar o nome sem uso',explica:'Depois desse tempo sem ninguém mexer no tablet, paro de escutar o meu nome.',nome:'Parar de escutar o nome sem uso',outros:'espera do nome',chave:['nx-wake-idle'],opcoes:{10:'10 minutos',30:'30 minutos',120:'2 horas',0:'Nunca'},get:()=>read('nx-wake-idle','30'),set:v=>store('nx-wake-idle',v)},
 {id:'conferir_fala',cat:'voz',alvo:'Conferir antes de enviar',explica:'Se mostro o que entendi antes de fazer o pedido falado.',nome:'Conferir antes de enviar',outros:'conferência da fala|revisão da fala',opcoes:{auto:'Automático',always:'Sempre conferir',never:'Nunca conferir'},get:()=>cfg('review'),set:v=>voice('review',v)},
 {id:'pausa',cat:'voz',alvo:'Pausa para pensar',explica:'Quanto silêncio eu espero antes de considerar que você terminou de falar.',nome:'Pausa para pensar',outros:'tempo de pausa',opcoes:{0:'Normal',500:'Mais longa',1200:'Bem longa'},get:()=>cfg('pause'),set:v=>voice('pause',v)},
 {id:'ruido',cat:'voz',alvo:'Redução de ruído',explica:'O filtro do tablet para lugares barulhentos. Em voz limpa ele atrapalha.',nome:'Redução de ruído',outros:'filtro de ruído|cancelamento de ruído',opcoes:{auto:'Automática',on:'Sempre',off:'Nunca'},get:()=>cfg('noise'),set:v=>voice('noise',v)},
 {id:'registro_fala',cat:'voz',alvo:'Últimos pedidos falados',explica:'Guarda só o texto dos últimos pedidos, no tablet, para você corrigir o que saiu errado.',nome:'Registro dos pedidos falados',outros:'registro de voz|histórico de voz',opcoes:onoff,get:()=>cfg('keep_log')===undefined?undefined:cfg('keep_log')?'on':'off',set:v=>voice('keep_log',v==='on')},
 {id:'botao_voz',cat:'voz',alvo:'Botão de voz sobre outros apps',explica:'Um botão pequeno para falar comigo com outro aplicativo aberto. Precisa do controle de tela.',nome:'Botão de voz sobre outros apps',outros:'botão flutuante|botão de voz|ícone flutuante|bolinha',opcoes:onoff,get:()=>cfg('bubble')===undefined?undefined:cfg('bubble')?'on':'off',set:v=>send('voice_bubble',{on:v==='on'})},
 {id:'ler_respostas',cat:'voz',alvo:'#directRead',explica:'Leio em voz alta também as respostas dos pedidos escritos.',nome:'Ler respostas em voz alta',outros:'leitura em voz alta|leitura das respostas|respostas em voz alta',opcoes:onoff,get:()=>$('directRead').checked?'on':'off',set:v=>press('directRead',v,()=>$('directRead').checked?'on':'off')},
 {id:'som_avisos',cat:'geral',alvo:'#plopSet',explica:'O som curto quando chega um aviso.',nome:'Som das notificações',outros:'som dos avisos|sons|som de notificação|plop',chave:['nx-plop'],opcoes:onoff,get:()=>NXplop.on?'on':'off',set:v=>press('plopSet',v,()=>NXplop.on?'on':'off')},
 {id:'vitrine',cat:'aparencia',alvo:'#vitShow',explica:'Os cards de notícias e vídeos à esquerda na tela inicial.',nome:'Cards de notícias e vídeos',outros:'vitrine|cards|cards da vitrine|notícias da tela',chave:['onira-vitrine'],opcoes:onoff,get:()=>window.NXvitrine?(NXvitrine.state.shown?'on':'off'):undefined,set:v=>NXvitrine.show(v==='on',true)},
 {id:'efeitos',cat:'desempenho',alvo:'#nxFx',explica:'A qualidade do desenho: mais nitidez ou mais economia de bateria.',nome:'Efeitos visuais',outros:'efeitos|animações|modo leve',chave:['nx-fx'],opcoes:Object.fromEntries([...($('nxFx')?.options||[])].map(o=>[o.value,o.textContent.trim()])),get:()=>$('nxFx')?.value,set:v=>pick('nxFx',v)},
 {id:'movimento',cat:'aparencia',alvo:'#motionToggle',explica:'As animações decorativas da tela inicial.',nome:'Movimento da cena',outros:'movimento|rotação',chave:['nexus-motion-paused'],opcoes:onoff,get:()=>NX.orbitHost.orbit.paused?'off':'on',set:v=>press('motionToggle',v,()=>NX.orbitHost.orbit.paused?'off':'on')}
];
/* Kept by the page, but not a choice of the person: automatic state, measures and data. "onira" swaps the whole look and restarts the page, so it stays a button. */
const NOT=['nx-level','onira-nitidez','onira-nitidez-2','nx-missions','nx-colors','onira','nx-bench','nx-engine'];
/* where a setting lives, said by the page itself (onira-ajustes.js); the category is the promise, and qa/ajustes.mjs checks that both agree */
const where=c=>{const A=window.NXajustes,e=A?.resolve(c.alvo),n=A?.cats.find(x=>x.id===c.cat)?.nome||'';return{categoria:n,onde:e?'Ajustes › '+A.pathOf(e):n?'Ajustes › '+n:''}};
const seen=()=>L.map(c=>({id:c.id,nome:c.nome,outros:c.outros,opcoes:c.opcoes,valor:String(c.get()??''),explica:c.explica,...where(c)})).filter(c=>c.valor!==''&&Object.keys(c.opcoes).length);let told='';
function tell(){const items=seen().concat(window.NXajustes?.lugares()||[]),j=JSON.stringify(items);if(j!==told&&send('sys_catalog',{items}))told=j}
/* "abrir:…" changes nothing: it only shows the setting or the place on the screen */
const lead=(req,to)=>{const c=L.find(x=>x.id===to),A=window.NXajustes,done=!!A&&(c?A.go(c.alvo):A.abrir(to));send('sys_set_done',{req,value:done?'aberto':''})};
async function change({req,id,value}){if(String(id).startsWith('abrir:'))return lead(req,id.slice(6));const c=L.find(x=>x.id===id);if(!c)return;c.set(value);for(let i=0;i<12;i++){await new Promise(r=>setTimeout(r,120));if(String(c.get()??'')===value)break}tell();send('sys_set_done',{req,value:String(c.get()??'')})}

const box=document.createElement('div');box.className='set';box.id='expSet';box.innerHTML='<h3>Expansão de Capacidades</h3><p>O que eu procurei quando não sabia fazer. Primeiro uso o que já existe aqui; aplicativo novo, só grátis, conferido na Play Store e com o seu sim.</p><div class="mission-actions"><input class="field" id="expAsk" maxlength="80" placeholder="O que você quer que eu consiga fazer?" aria-label="O que você quer que eu consiga fazer?"><button class="btn primary" id="expGo">Procurar</button></div><div id="expOut"></div>';
const cap=$('coreCap')||$('permList')?.closest('.set');cap&&cap.after(box);
$('expGo').onclick=()=>{const t=$('expAsk').value.trim();if(t.length<4)return;$('expAsk').value='';NX.showView('chat');NX.submitDirect('Encontre um aplicativo gratuito para '+t)};
const G=[['Aguardando você',['recomendado','instalado, falta testar']],['Aguardando instalação',['aguardando instalação']],['Já aprendi',['funciona']],['Em investigação',['em investigação']],['Para depois',['adiado']],['Recusados',['rejeitado']]];
const B={'recomendado':[['aprovar','Abrir na Play Store',1],['adiar','Depois'],['rejeitar','Não quero']],'aguardando instalação':[['aprovar','Abrir de novo'],['rejeitar','Desistir']],'instalado, falta testar':[['testar','Testar agora',1],['funcionou','Funcionou'],['nao_funcionou','Não serviu']],'funciona':[['testar','Abrir'],['esquecer','Esquecer']],'em investigação':[['esquecer','Parar de procurar']],'adiado':[['aprovar','Abrir na Play Store'],['rejeitar','Não quero']],'rejeitado':[['esquecer','Pode sugerir de novo']]};
let items={};
function draw(v){items=v?.itens||{};const all=Object.entries(items);$('expOut').innerHTML=all.length?G.map(([t,st])=>{const r=all.filter(([,x])=>st.includes(x.estado));return r.length?'<h4>'+t+'</h4>'+r.map(([id,x])=>'<div class="set-row"><div><b>'+esc(x.objetivo||id)+'</b><small>'+esc([x.app,x.porque].filter(Boolean).join(': '))+'</small></div>'+(B[x.estado]||[]).map(b=>'<button class="btn'+(b[2]?' primary':'')+'" data-exp="'+esc(b[0])+'" data-x="'+esc(id)+'">'+b[1]+'</button>').join('')+'</div>').join(''):''}).join(''):'<p class="nx-src">Nada por aqui ainda. Quando você pedir algo que eu não sei, a busca aparece nesta lista.</p>'}
box.addEventListener('click',e=>{const b=e.target.closest('[data-exp]');if(!b)return;const x=items[b.dataset.x];if(b.dataset.exp==='testar')send('open_app',{package:x.pacote});else send('sys_item',{id:b.dataset.x,op:b.dataset.exp})});
hooks.push((t,v)=>{
 if(t==='sys_set'){change(v);return true}
 if(t==='sys_panel'){try{draw(typeof v==='string'?JSON.parse(v):v)}catch(_){}return true}
 if(t==='sys_alert'){const [a,b]=String(v).split('|');push({key:'saude:'+a,kind:'notify',source:'Saúde do tablet',title:a,text:b,actions:[]});return true}
 if(t==='atalho'){NX.submitDirect(String(v));return true}
 if(t==='voice_cfg'||t==='status')setTimeout(tell,50);if(t==='resumed')setTimeout(()=>health(),4000);return false});
let last=0;const health=()=>{if(Date.now()-last<36e5)return;last=Date.now();send('sys_panel',{health:true})};
setInterval(tell,3000);const first=setInterval(()=>{if(send('voice_cfg')){clearInterval(first);tell();health()}},1500);
new MutationObserver(()=>{if(document.body.dataset.screen==='settings')send('sys_panel',{})}).observe(document.body,{attributes:true,attributeFilter:['data-screen']});
window.NXsistema={list:L,not:NOT,seen,draw};
})();
