/* Settings page: menu of categories, search, short states and the way to each item. It owns no setting. The blocks of the other
   modules are moved here as they are, with their identifiers and handlers. What shows up in a second place is a shortcut, never a second control.
   A new block chooses its place with data-cat="…"; without it, it goes to "Geral". */
(()=>{
'use strict';
const NX=window.NX,UI=window.NXui,$=id=>document.getElementById(id),view=$('settingsView');if(!NX||!UI||!view)return;
const {esc,hooks}=UI,calm=matchMedia('(prefers-reduced-motion:reduce)');
const fold=s=>String(s??'').normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase().replace(/[^a-z0-9]+/g,' ').trim();
const el=(tag,cls,text)=>{const e=document.createElement(tag);if(cls)e.className=cls;if(text!=null)e.textContent=text;return e};
const own=e=>{e.dataset.aj='';return e}; // part of the menu itself, not a setting

/* ---------- what goes where ---------- */
const page=(title,text,fn,label='Abrir')=>({title,text,fn,label});
const ref=(title,to,text='')=>({title,to,text});
const node=(id,title,text)=>({title,text,move:id});
const ask=t=>()=>{NX.showView('chat');NX.submitDirect(t)};
const CATS=[
 {id:'geral',nome:'Geral',sobre:'Tela do tablet, som dos avisos e cópia de segurança.',outros:'gerais|tablet',d:'M4 7h10M18 7h2M4 17h2M10 17h10M16 7m-2 0a2 2 0 1 0 4 0a2 2 0 1 0-4 0M8 17m-2 0a2 2 0 1 0 4 0a2 2 0 1 0-4 0',
  blocos:['#tabletSet','Notificações',{h:'Memória e backup',p:'O que a ONIRA guardou, com cópia para salvar ou trazer de volta.',rows:[node('[data-open=memory]','Memória e backup','Ver, exportar e importar conversas e lembranças.')]}]},
 {id:'aparencia',nome:'Aparência e interface',sobre:'O que aparece na tela inicial, movimento, cores e tema.',outros:'aparência|interface|visual|tema',d:'M12 4a8 8 0 1 0 0 16c1.500 0 2-1 2-2s-.5-2 1-2h2a3 3 0 0 0 3-3c0-5-4-9-8-9M8 11h.01M12 8h.01M16 11h.01',
  blocos:['#vitSet',{h:'Movimento e tema',p:'As animações decorativas e o visual da tela inicial.',id:'ajTema',rows:[node('#motionToggle','Movimento da cena','Gira ou para as animações decorativas.'),node('#resetOrbit','Recentrar','Devolve o símbolo à posição de repouso.'),node('#oniraOff','',''),node('#oniraOn','',''),ref('Modo de efeitos','#nxFx','Nitidez e quantidade de efeitos')]},'Sinapses|Pontos de energia']},
 {id:'voz',nome:'Voz e áudio',sobre:'Como você fala com a ONI, como ela ouve e como responde.',outros:'voz|áudio|fala|microfone e voz',d:'M12 4a3 3 0 0 0-3 3v4a3 3 0 0 0 6 0V7a3 3 0 0 0-3-3M6 11a6 6 0 0 0 12 0M12 17v3',
  blocos:['Voz','Reconhecimento de voz','Sons da conversa','Avisos de progresso','Teste do microfone','Meu vocabulário',{h:'Também usado com a voz',rows:[ref('Som das notificações','#plopSet'),ref('Permissão do microfone','perm:Microfone')]}]},
 {id:'inteligencia',nome:'Inteligência',sobre:'O que a ONIRA sabe fazer sozinha e o que ela aprendeu com você.',outros:'aprendizado|capacidades',d:'M9 4a3 3 0 0 0-3 3a3 3 0 0 0-1 5a3 3 0 0 0 2 5a3 3 0 0 0 5 1V6a2.500 2.500 0 0 0-3-2M15 4a3 3 0 0 1 3 3a3 3 0 0 1 1 5a3 3 0 0 1-2 5a3 3 0 0 1-5 1',
  blocos:['#coreCap','#coreEvo',{h:'Relacionado',rows:[ref('Aprender algo novo com um aplicativo','#expSet'),ref('Memória e backup','[data-open=memory]')]}]},
 {id:'provedores',nome:'Provedores de IA',sobre:'As inteligências conectadas, o consumo e a velocidade de cada uma.',outros:'provedores|chaves das inteligências|inteligências artificiais|ias|serviços de ia',d:'M12 3l8 4.500v9L12 21l-8-4.500v-9zM12 12l8-4.500M12 12v9M12 12L4 7.500',
  blocos:['Inteligências','#respSet','O que as inteligências sabem fazer','#usageSet','Velocidade das respostas']},
 {id:'dispositivos',nome:'Dispositivos e conexões',sobre:'A ligação com o seu computador e com os serviços de fora.',outros:'dispositivos|conexões|computador|conexão com o computador',d:'M4 5h16v10H4zM9 19h6M12 15v4',
  blocos:['#pcSet',{h:'Outras conexões',rows:[ref('Agenda do Google','perm:Agenda','Vem da conta Google do tablet'),ref('Lojas, extratos e planilhas das empresas','Empresas')]}]},
 {id:'apps',nome:'Aplicativos e ferramentas',sobre:'Abrir aplicativos e arquivos, e encontrar o que ainda falta.',outros:'aplicativos e arquivos|ferramentas',d:'M5 5h5v5H5zM14 5h5v5h-5zM5 14h5v5H5zM14 14h5v5h-5z',
  blocos:[{h:'No tablet',rows:[page('Lista de aplicativos','Todos os aplicativos do tablet, para abrir.',()=>NX.showView('apps')),page('Pastas e arquivos','Pastas e documentos guardados no tablet.',()=>NX.showView('files'))]},'#expSet',{h:'Relacionado',rows:[ref('Mostrar os aplicativos em uso','perm:Apps em uso'),ref('Controlar outros aplicativos','perm:Controlar a tela')]}]},
 {id:'permissoes',nome:'Permissões e privacidade',sobre:'O que você liberou no Android e o que fica guardado.',outros:'permissões|privacidade da onira',d:'M12 3l7 3v5c0 5-3 8-7 10c-4-2-7-5-7-10V6zM9 12l2 2l4-4',
  blocos:['Permissões',{h:'Privacidade',p:'Áudio não é gravado no tablet, e as notificações dos outros aplicativos ficam só na memória.',rows:[ref('Registro dos pedidos falados','Últimos pedidos falados'),ref('Reserva do Google para a voz','Usar o Gemini como reserva','No plano grátis o Google pode usar o áudio'),ref('Escutar o nome “ONI”','Detector do nome “ONI”','Funciona dentro do tablet')]}]},
 {id:'seguranca',nome:'Segurança',sobre:'Conferir o tablet, bloquear cobranças e cuidar das chaves.',outros:'segurança da onira|proteção',d:'M6 11h12v9H6zM8.500 11V8a3.500 3.500 0 0 1 7 0v3M12 15v2',
  blocos:[{h:'Conferir agora',rows:[page('Sinais de risco no tablet','Procura aplicativos de fora da loja, acesso à tela e correções atrasadas. Não muda nada.',ask('tem algum risco no tablet?'),'Conferir')]},{h:'Chaves e cobranças',rows:[ref('Permitir serviços pagos','#paidBtn'),ref('Chaves das inteligências','Inteligências','Ficam cifradas no tablet'),ref('Chave de atualização','#updKey')]},{h:'Sempre assim',p:'Nada disto tem botão para desligar.',lista:['Enviar, publicar, instalar, excluir e pagar dependem do seu sim.','Telas de banco e de gerenciador de senhas nunca são lidas nem tocadas.','Aviso com código ou senha aparece sem o texto.']}]},
 {id:'business',nome:'Business',sobre:'Os números, as lojas conectadas e os alertas das suas empresas.',outros:'empresas|negócios|onira business',d:'M4 9h16v11H4zM9 9V6h6v3M4 14h16',
  blocos:[{h:'Suas empresas',rows:[page('Empresas','Vendas, margem, caixa e campanhas. As lojas conectadas, os extratos e os alertas de cada empresa são ajustados dentro da página.',()=>window.OniraBusiness?.open?OniraBusiness.open():NX.showView('business')),page('Painel','Resumo de vendas, tráfego, agenda e novidades dos agentes.',()=>NX.showView('dashboard'))]},{h:'Dinheiro',rows:[page('Finanças','Entradas, saídas, contas a receber e a pagar, extrato e relatório do mês.',()=>window.OniraFinancas?OniraFinancas.open():NX.showView('financas')),page('Ler Pix das notificações','Desligado até você ligar. Você marca de quais bancos.',()=>window.OniraFinancas?.open('pix'))]}]},
 {id:'produtividade',nome:'Produtividade',sobre:'Agenda, ações na hora marcada, missões, notas e relatórios.',outros:'organização|tarefas',d:'M5 6h14v14H5zM5 10h14M9 4v4M15 4v4M9 14l2 2l4-4',
  blocos:[{h:'Agenda e tarefas',p:'Compromissos, alarmes e lembretes também funcionam por voz, em qualquer tela: “quais são meus compromissos de hoje”.',rows:[page('Agenda','Compromissos do tablet e fila de tarefas.',()=>NX.showView('calendar')),{...page('Ações agendadas','Pedidos que a ONIRA faz sozinha na hora marcada.',()=>UI.editSched(null),'Nova ação'),id:'ajSched'},page('Missões','O que o Claude está fazendo no computador.',()=>NX.showView('missions'))]},{h:'Notas e relatórios',rows:[node('[data-open=chats]','Notas','Conversas e anotações guardadas no tablet.'),node('[data-open=reports]','Relatórios','Resumos feitos a partir dos seus textos.')]},{h:'Relacionado',rows:[ref('Permissão da agenda','perm:Agenda')]}]},
 {id:'desempenho',nome:'Desempenho',sobre:'Qualidade do desenho, medidas do tablet e comparação entre versões.',outros:'velocidade da tela|qualidade gráfica',d:'M4 17a8 8 0 1 1 16 0M12 17l4-5',
  blocos:['Desempenho',{h:'Relacionado',rows:[ref('Velocidade das respostas','Velocidade das respostas'),ref('Por que a tela apagou?','Por que a tela apagou?'),ref('Movimento da cena','#motionToggle')]}]},
 {id:'sobre',nome:'Sobre',sobre:'Versão instalada, atualização e registro de erros.',outros:'versão|sobre a onira',d:'M12 4a8 8 0 1 0 0 16a8 8 0 0 0 0-16M12 11v5M12 8h.01',
  blocos:['Atualização','Relatório de erros']}
];
/* Other words people use. Only for finding; nothing here is shown. */
const WORDS={'Tela e saúde do tablet':'display luz apagar bloquear bateria calor memória diagnóstico','Manter tela ativa enquanto a ONIRA estiver aberta':'tela acesa ligada sempre não apagar descanso','Por que a tela apagou?':'diário desligou travou reiniciou','Notificações':'avisos alertas barulho toque','Som das notificações':'avisos alertas barulho plop mudo silenciar toque','Memória e backup':'cópia segurança exportar importar restaurar salvar lembranças dados',
 'Vitrine':'notícias vídeos cards youtube jornal canais','Cards de notícias e vídeos':'vitrine jornal youtube esconder','Movimento da cena':'animação girar rotação parar acessibilidade enjoo','Movimento reduzido':'animação girar rotação parar acessibilidade enjoo','Recentrar':'centralizar símbolo posição','Aparência anterior':'planeta marte nexus antigo tema voltar','Sinapses':'cores cor pontos estrelas energia','Pontos de energia':'cores cor sinapses',
 'Voz':'falar fala ouvir','Ler respostas digitadas':'leitura voz alta narrar falar áudio','Modo de voz':'conversa contínua nome oni microfone ouvir comando','Mais vozes':'sotaque narrador baixar feminina masculina','Reconhecimento de voz':'escutar ouvir transcrição ditado whisper','Botão de voz sobre outros apps':'flutuante bolinha ícone','Interromper dizendo “ONI”':'parar calar cortar','Motor de voz':'whisper groq google transcrição','Conferir antes de enviar':'confirmar revisar','Pausa para pensar':'silêncio tempo devagar','Encerrar a conversa contínua':'silêncio tempo desligar microfone','Redução de ruído':'barulho chiado filtro','Microfone':'entrada usb gravar mic','Detector do nome “ONI”':'chamar acordar palavra ativação hotword','Parar de escutar o nome sem uso':'tempo inatividade','Sons da conversa':'bipe efeitos sonoros barulho','Volume dos sons':'altura áudio','Teste do microfone':'mic gravar ouvir testar comparar motores','Meu vocabulário':'palavras nomes dicionário corrigir pronúncia aprender','Últimos pedidos falados':'histórico registro gravação guardar apagar privacidade',
 'Capacidades do NEXUS':'habilidades funções o que sabe fazer','NEXUS Evolution':'aprendizado rotinas aprender autonomia evolução','Inteligências':'ia provedores chave api groq gemini nvidia openrouter mistral cloudflare cerebras deepseek claude chatgpt modelo','Tavily':'pesquisa internet busca chave','O que as inteligências sabem fazer':'imagem vídeo foto criar','Permitir serviços pagos':'dinheiro cobrança custo pago cartão deepseek grátis','Central de consumo':'uso limite gasto cota tokens custo','Velocidade das respostas':'lento demora rápido latência tempo',
 'Computador':'pc windows ponte notebook parear pareamento claude','Conexão com o PC':'computador windows ponte notebook parear pareamento','Expansão de Capacidades':'aplicativo novo instalar play store procurar aprender ferramenta','Lista de aplicativos':'apps programas abrir','Pastas e arquivos':'documentos pdf downloads fotos',
 'Permissões':'autorização liberar acesso android','Controlar a tela':'acessibilidade tocar digitar','Arquivos':'pastas armazenamento','Agenda':'calendário compromissos reunião google tarefas','Brilho da tela':'luz escurecer','Instalar atualizações':'apk versão','Tela inicial':'launcher início','Avisos':'notificação','Notificações do tablet':'whatsapp spotify mensagens','Apps em uso':'aplicativos abertos uso','Privacidade':'dados sigilo gravar',
 'Sinais de risco no tablet':'vírus perigo suspeito proteção','Chaves e cobranças':'senha api pagar','Sempre assim':'regras autorização banco senha','Empresas':'loja vendas nuvemshop bling santo axé santodrop extrato alertas','Painel':'dashboard vendas tráfego resumo','Ações agendadas':'automação rotina horário lembrete programar','Missões':'claude computador projetos','Notas':'anotações conversas','Relatórios':'resumo',
 'Desempenho':'velocidade travando lento fps','Modo de efeitos':'animação bateria leve econômico qualidade nitidez travando lento','Agora':'fps quadros medir','Antes e depois':'comparação versão medidas','Atualização':'versão nova instalar baixar apk','Relatório de erros':'falha travou problema suporte bug'};
const SAME={som:'sons audio',luz:'brilho tela',celular:'tablet',barulho:'som ruido',audio:'som voz',lento:'velocidade desempenho',lerdo:'velocidade desempenho',notebook:'computador',calendario:'agenda',email:'e mail',vermelho:'cor',cores:'cor',bateria:'bateria economico',configuracao:'',configuracoes:'',ajuste:'',ajustes:''};
const STOP=new Set('a o as os um uma de do da dos das em no na nos nas e que para pra com por meu minha meus minhas seu sua se eu onde como fica mudar trocar'.split(' '));

/* ---------- structure ---------- */
const css=document.createElement('style');css.textContent=`
body[data-screen] #settingsView.active{padding:2px 14px 24px;max-width:1240px;scrollbar-color:#354256 transparent}
.aj{display:grid;grid-template-columns:264px minmax(0,1fr);gap:22px;align-items:start}
.aj-nav{position:sticky;top:0;height:calc(var(--h,100vh) - 70px - var(--bar,150px));min-height:200px;display:flex;flex-direction:column;gap:8px}
.aj-nav h2{margin:0;font-size:22px;line-height:34px}
.aj-find{position:relative}.aj-find input{width:100%;min-height:46px;padding:0 40px 0 40px;font-size:15px;border-radius:12px}.aj-find input::-webkit-search-cancel-button{display:none}
.aj-find>svg{position:absolute;left:12px;top:13px;width:20px;height:20px;pointer-events:none;color:var(--muted)}
.aj-find button{position:absolute;right:1px;top:1px;width:44px;height:44px;border:0;background:none;color:var(--text);font-size:16px}.aj-find button[hidden]{display:none}
.aj svg{fill:none;stroke:currentColor;stroke-width:1.7;stroke-linecap:round;stroke-linejoin:round}
.aj-list{list-style:none;margin:-4px -4px 0;padding:4px 6px 26px 4px;overflow:auto;flex:1;min-height:0;-webkit-mask-image:linear-gradient(#000 calc(100% - 30px),transparent);mask-image:linear-gradient(#000 calc(100% - 30px),transparent);overscroll-behavior:contain;scrollbar-width:thin;scrollbar-color:#354256 transparent}
.aj-list button{display:flex;align-items:center;gap:12px;width:100%;min-height:44px;padding:4px 12px;border:1px solid transparent;border-radius:12px;background:none;color:var(--soft);font-size:15px;line-height:1.25;text-align:left}
.aj-list svg{width:21px;height:21px;flex:none;color:var(--muted)}.aj-list span{flex:1;min-width:0}
.aj-list button[aria-current]{background:var(--raised,#12304d);border-color:var(--ember,#ff9d67);color:var(--text)}.aj-list button[aria-current] svg{color:var(--ember,#ff9d67)}
.aj-list i{width:9px;height:9px;border-radius:50%;background:var(--ember,#ff9d67);flex:none}.aj-list i[hidden]{display:none}
.aj-main{min-width:0}.aj-head{display:flex;align-items:center;gap:12px;flex-wrap:wrap;padding:0 4px 12px}.aj-head>div{flex:1 1 260px;min-width:0}.aj-head h2{margin:0;font-size:24px;line-height:34px}.aj-head p{margin:2px 0 0;font-size:14px;line-height:1.45;color:var(--muted)}.aj-back{display:none;min-height:44px}
.aj-jump{display:flex;gap:8px;flex-wrap:wrap;padding:0 4px 12px}.aj-jump[hidden]{display:none}.aj-jump button{min-height:44px;padding:0 14px;border-radius:12px;border:1px solid #35425699;background:#151d2acc;color:var(--soft);font-size:13.5px}
.aj-cat[hidden],.aj-res[hidden]{display:none}.aj-cat.in,.aj-res.in{animation:ajIn .2s ease-out}@keyframes ajIn{from{opacity:0;transform:translateY(8px)}}
.aj-main .set{position:relative;border:1px solid #35425680;border-radius:18px;background:#10161fd9;padding:16px 18px;margin:0 0 14px;scroll-margin-top:8px}
.aj-main .set h3{font-size:17px}.aj-main .set>p{font-size:13.5px}.aj-main .set h4{margin:16px 0 2px;font-size:14px;color:var(--soft)}
.aj-main .set-row{position:relative;flex-wrap:wrap;justify-content:flex-end;gap:8px 10px;padding:10px 0;min-height:56px}.aj-main .set-row+.set-row{border-top:1px solid #35425655}.aj-main .set-row>div:first-child{flex:1 1 250px}.aj-main .set-row small{font-size:13px}.aj-main form.set-row,#expSet .mission-actions{flex-wrap:nowrap}.aj-main #aiList .set-row>div:first-child{flex-basis:170px}
.aj-main .set-row.aj-has.ok b:after{content:none}
.aj-main .field{min-height:46px}.aj-main .btn{min-height:44px;font-size:15px}.aj-main select.field{max-width:100%}.aj-main input[type=color]{width:56px!important;height:44px!important}
.aj-main #directRead{appearance:none;position:relative;display:block;width:56px;height:44px;margin:0;border:0;background:none;cursor:pointer}.aj-main #directRead::before{content:"";position:absolute;inset:8px 2px;border-radius:14px;background:#354256}.aj-main #directRead::after{content:"";position:absolute;left:6px;top:12px;width:20px;height:20px;border-radius:50%;background:#f4f5f2;transition:transform .16s}.aj-main #directRead:checked::before{background:var(--ember,#ff9d67)}.aj-main #directRead:checked::after{transform:translateX(24px)}
.aj-main details>summary:not(.core-area>summary){min-height:44px;display:flex;align-items:center;gap:8px;cursor:pointer;font-size:14.5px;color:var(--soft)}
.aj-main .vit-ch button{min-width:44px;min-height:44px}
.aj-main :is(#latList,#benchList,#nxVelTab,#vTestOut){overflow-x:auto}.aj-main .nx-src{font-size:12.5px;line-height:1.45}.aj-main #nxFx{width:244px!important;max-width:100%!important}
.aj-st{flex:none;padding:3px 10px;border-radius:999px;font-size:12.5px;font-weight:600;line-height:1.5;background:#202b3b;color:#c3cedb}.aj-st.on{background:#17392f;color:#7fe5bf}.aj-st.need{background:#41341d;color:#f7c76a}
.aj-ref{display:flex;align-items:center;gap:10px;width:100%;min-height:56px;padding:8px 0;border:0;background:none;color:var(--text);text-align:left;font-size:15px}.aj-ref+.aj-ref,.set-row+.aj-ref,.aj-ref+.set-row{border-top:1px solid #35425655}.aj-ref>span:first-child{flex:1;min-width:0}.aj-ref b{display:block;font-weight:600}.aj-ref small{display:block;font-size:13px;line-height:1.4;color:var(--muted)}.aj-ref>svg{width:20px;height:20px;flex:none;color:var(--muted)}
.aj-ul{margin:4px 0 0;padding:0 0 0 20px;font-size:14px;line-height:1.55;color:var(--soft)}.aj-ul li{margin:4px 0}
.aj-res .aj-ref{padding:10px 14px;margin:0 0 8px;border:1px solid #35425680;border-radius:14px;background:#10161fd9}.aj-res mark{background:none;color:var(--ember,#ff9d67);font-weight:700}
.aj-count{margin:0 4px 10px;font-size:14px;line-height:1.5;color:var(--muted)}
.aj :focus-visible{outline:2px solid var(--info,#8cc4ff)!important;outline-offset:2px}.aj-main [tabindex="-1"]:focus{outline:none!important}
.aj-hit::after{content:"";position:absolute;inset:-4px -10px;border:2px solid var(--ember,#ff9d67);border-radius:16px;pointer-events:none;opacity:0;animation:ajHit 1.9s ease-out}@keyframes ajHit{0%,60%{opacity:1}100%{opacity:0}}
.aj-main .set.aj-hit::after{inset:-1px;border-radius:18px}
.aj-off{display:none!important}
@media(max-width:900px){.aj{grid-template-columns:212px minmax(0,1fr);gap:14px}.aj-list button{padding:6px 8px;gap:9px;font-size:14.5px}.aj-main .set{padding:14px}.aj-main .set-row>div:first-child{flex-basis:180px}}
@media(max-height:640px){.aj-nav{gap:4px}.aj-nav>h2{position:absolute;width:1px;height:1px;overflow:hidden;clip-path:inset(50%)}.aj-head{padding-bottom:6px}.aj-head p{display:none}.aj-jump{flex-wrap:nowrap;overflow-x:auto;scrollbar-width:none;margin:-3px -3px 0;padding:3px 3px 8px}.aj-jump button{flex:none}}
@media(max-width:640px){.aj{display:block}.aj-nav{position:static;height:auto}.aj[data-level=cat]:not([data-q]) .aj-nav,.aj[data-level=menu]:not([data-q]) .aj-main,.aj[data-q] .aj-list,.aj[data-q] .aj-head{display:none}.aj-list{overflow:visible;-webkit-mask:none;mask:none}.aj-back{display:inline-flex;align-items:center}}
@media(prefers-reduced-motion:reduce){.aj-cat.in,.aj-res.in{animation:none}.aj-hit::after{animation:none;opacity:1}}
`;document.head.append(css);
const svg=d=>'<svg viewBox="0 0 24 24" aria-hidden="true"><path d="'+d+'"/></svg>',GO='M9 6l6 6l-6 6';
let root,nav,list,find,clear,main,head,jump,res,count,cur='',dirty=true,cache=[],built=false;

const blockOf=name=>name[0]==='#'?$(name.slice(1)):[...view.querySelectorAll('.set')].find(s=>name.split('|').includes(s.querySelector('h3')?.textContent.trim()));
const line=(t,d,...c)=>{const r=el('div','set-row'),x=el('div');x.append(el('b','',t),el('small','',d));r.append(x,...c);return r};
const button=(t,f,name)=>{const b=el('button','btn',t);b.type='button';b.onclick=f;if(name)b.setAttribute('aria-label',name);return b};
function rowFor(r){
 if(r.to){const b=own(el('button','aj-ref'));b.type='button';b.dataset.go=r.to;b.innerHTML='<span><b></b><small></small></span>'+svg(GO);b.querySelector('b').textContent=r.title;b._text=r.text||'';b.onclick=()=>go(r.to);return b}
 if(r.move){const n=r.move[0]==='#'?$(r.move.slice(1)):view.querySelector(r.move);if(!n)return null;const at=n.closest('.set-row');if(at)return at; // it already has its own line: the line goes whole
  n.classList.remove('small');if(n.matches('[data-open]')){n.textContent='Abrir';n.setAttribute('aria-label','Abrir '+r.title.toLowerCase())}return line(r.title,r.text,n)}
 const x=line(r.title,r.text,button(r.label,r.fn,r.label+': '+r.title));if(r.id)x.id=r.id;return x}
function put(set,cat,first){set.classList.remove('aj-off');const box=$('aj-'+cat);first?box.prepend(set):box.append(set);dirty=true}

function build(){
 const rest=[...view.children];root=el('div','aj');root.dataset.level='menu';
 nav=own(el('nav','aj-nav'));nav.setAttribute('aria-label','Categorias dos ajustes');
 const top=rest.find(e=>e.classList.contains('panel-top')),title=top?.querySelector('h2')||el('h2','','Ajustes');nav.append(title);top&&top.remove();
 const f=el('div','aj-find');f.setAttribute('role','search');f.innerHTML=svg('M10.500 5a5.500 5.500 0 1 0 0 11a5.500 5.500 0 0 0 0-11M15 15l4 4')+'<input type="search" id="ajFind" class="field" placeholder="Buscar ajuste" aria-label="Buscar ajuste" autocomplete="off" enterkeyhint="search" maxlength="60"><button type="button" aria-label="Limpar busca" hidden>✕</button>';find=f.querySelector('input');clear=f.querySelector('button');nav.append(f);
 list=el('ul','aj-list');for(const c of CATS){const li=el('li'),b=el('button');b.type='button';b.dataset.ajCat=c.id;b.innerHTML=svg(c.d)+'<span></span><i hidden></i>';b.children[1].textContent=c.nome;b.onclick=()=>{quiet();select(c.id,true)};li.append(b);list.append(li)}nav.append(list);
 main=el('div','aj-main');head=own(el('div','aj-head'));head.innerHTML='<button type="button" class="btn aj-back">‹ Categorias</button><div><h2 id="ajTitle" tabindex="-1"></h2><p></p></div>';head.querySelector('.aj-back').onclick=()=>{root.dataset.level='menu';view.scrollTop=0;list.querySelector('[aria-current]')?.focus()};
 jump=own(el('div','aj-jump'));jump.setAttribute('role','group');jump.setAttribute('aria-label','Nesta categoria');
 res=own(el('section','aj-res'));res.hidden=true;res.setAttribute('aria-label','Resultado da busca');count=el('p','aj-count');count.setAttribute('role','status');res.append(count,el('div'));
 main.append(head,jump,res);root.append(nav,main);view.prepend(root);
 for(const c of CATS){const s=el('section','aj-cat');s.id='aj-'+c.id;s.dataset.cat=c.id;s.hidden=true;s.setAttribute('aria-labelledby','ajTitle');main.append(s)}
 for(const c of CATS)for(const b of c.blocos){
  if(typeof b==='string'){const s=blockOf(b);if(s)put(s,c.id);continue}
  const s=el('div','set');if(b.id)s.id=b.id;s.append(el('h3','',b.h));if(b.p)s.append(el('p','',b.p));const rows=(b.rows||[]).map(rowFor).filter(Boolean);s.append(...rows);if(b.lista){const u=el('ul','aj-ul');u.append(...b.lista.map(t=>el('li','',t)));s.append(u)}if(rows.length||b.lista)put(s,c.id)}
 // the link with the computer keeps the button it always had, under the space of the live state
 {const b=view.querySelector('#moreSlot [data-open=council]'),s=$('pcSet');if(b&&s){b.textContent='Abrir';b.setAttribute('aria-label','Abrir conexão com o PC');s.append(line('Conexão com o PC','Parear, verificar, testar ou desvincular o computador.',b))}}
 $('directRead')?.setAttribute('role','switch');adopt();built=true;select('geral');decorate()}
/* Whatever is still loose: a block with data-cat goes to its category, an unknown one to "Geral", an emptied one leaves the screen but keeps its place for who looks for it. */
function adopt(){for(const s of [...view.children]){if(s===root||s.classList.contains('aj-off'))continue;const live=s.querySelector('button,input,select,textarea,a,[id^=conexao]');if(s.id!=='moreSlot'&&s.contains($('moreSlot'))&&!live)s.classList.add('aj-off');else if(s.classList.contains('set'))put(s,CATS.some(c=>c.id===s.dataset.cat)?s.dataset.cat:'geral')}
 const c=$('conexaoPc'),p=$('pcSet');if(c&&p&&!p.contains(c))p.querySelector('h3').after(c)}

const blocks=c=>[...$('aj-'+c).children].filter(s=>s.matches('.set'));
function select(id,focus){
 const c=CATS.find(x=>x.id===id)||CATS[0],same=cur===c.id;cur=c.id;root.dataset.level='cat';
 for(const s of main.querySelectorAll('.aj-cat')){const on=s.dataset.cat===cur&&!root.hasAttribute('data-q');s.hidden=!on;s.classList.toggle('in',on&&!same)}
 for(const b of list.querySelectorAll('button')){const on=b.dataset.ajCat===cur;on?b.setAttribute('aria-current','page'):b.removeAttribute('aria-current')}
 head.querySelector('h2').textContent=c.nome;head.querySelector('p').textContent=c.sobre;
 const B=blocks(cur);jump.hidden=B.length<4;jump.replaceChildren(...(B.length<4?[]:B.map(s=>{const b=el('button','',s.querySelector('h3')?.textContent||'');b.type='button';b.onclick=()=>show(s);return b})));
 if(!same||focus)view.scrollTop=0;const b=list.querySelector('[aria-current]');if(b&&list.scrollHeight>list.clientHeight){const t=b.offsetTop-list.offsetTop;if(t<list.scrollTop||t+b.offsetHeight>list.scrollTop+list.clientHeight)list.scrollTop=t-list.clientHeight/2}
 if(focus&&root.dataset.level==='cat'&&matchMedia('(max-width:640px)').matches)head.querySelector('h2').focus({preventScroll:true})}

/* ---------- finding a place and going to it ---------- */
const title=r=>(r.querySelector('b')?.firstChild?.textContent||'').trim();
function resolve(to){
 if(!to)return null;if(CATS.some(c=>c.id===to))return $('aj-'+to);
 if(to[0]==='#'||to[0]==='['){const e=view.querySelector(to);return e&&(e.closest('.set-row')||e.closest('.set'))}
 const perm=to.startsWith('perm:'),want=fold(perm?to.slice(5):to),rows=[...view.querySelectorAll(perm?'#permList .set-row':'.set-row')];
 return rows.find(r=>fold(title(r))===want)||[...view.querySelectorAll('.set')].find(s=>fold(s.querySelector('h3')?.textContent)===want)||null}
const catOf=e=>CATS.find(c=>c.id===e.closest('.aj-cat')?.dataset.cat);
const pathOf=e=>{const c=catOf(e),h=e.closest('.set')?.querySelector('h3')?.textContent;return c?[c.nome,h].filter((x,i,a)=>x&&a.indexOf(x)===i).join(' › '):''};
let hit=0;
function show(e){
 for(let d=e.closest('details');d;d=d.parentElement.closest('details'))d.open=true;for(const x of view.querySelectorAll('.aj-hit'))x.classList.remove('aj-hit');if(e.classList.contains('aj-cat')){view.scrollTop=0;$('ajTitle').focus({preventScroll:true});return}
 view.scrollTop+=e.getBoundingClientRect().top-view.getBoundingClientRect().top-18;
 e.tabIndex=-1;e.focus({preventScroll:true});void e.offsetWidth;e.classList.add('aj-hit');clearTimeout(hit);hit=setTimeout(()=>e.classList.remove('aj-hit'),2000)}
function go(to){const e=typeof to==='string'?resolve(to):to,c=e&&(e.classList.contains('aj-cat')?CATS.find(x=>x.id===e.dataset.cat):catOf(e));if(!c)return false;if(NX.view!=='settings')NX.showView('settings');quiet();select(c.id);show(e);return true}

/* ---------- search ---------- */
const LOOSE='#coreEvoOut,#expOut,#tList,#vLearned,#coreCapOut,#useOut';
function index(){if(!dirty)return cache;dirty=false;const out=[],seen=new Set();
 const add=(t,d,e,kind)=>{t=String(t||'').trim();const c=e.classList.contains('aj-cat')?CATS.find(x=>x.id===e.dataset.cat):catOf(e);if(!t||!c)return;const k=c.id+'/'+fold(t);if(seen.has(k))return;seen.add(k);out.push({id:k,nome:t,desc:d||'',el:e,cat:c.id,tipo:kind,onde:kind==='cat'?c.nome:pathOf(e),t:fold(t),k:fold((WORDS[t]||'')+' '+(kind==='cat'?c.outros:'')),p:fold(d),c:fold(c.nome)})};
 for(const c of CATS){const box=$('aj-'+c.id);add(c.nome,c.sobre,box,'cat');for(const s of blocks(c.id)){const h=s.querySelector('h3')?.textContent;if(h==='Relacionado'||h==='Também usado com a voz')continue;add(h,s.querySelector(':scope>p')?.textContent,s,'bloco');
  for(const r of s.querySelectorAll('.set-row')){if(r.closest(LOOSE)||r.closest('#vLog')&&title(r)!=='Últimos pedidos falados')continue;add(title(r),r.querySelector('small')?.textContent,r,'item')}
  for(const b of s.querySelectorAll('.mission-actions .btn'))if(!b.closest(LOOSE)&&b.textContent.length>8)add(b.textContent,'',b.closest('.set-row')||s,'item')}}
 return cache=out}
const near=(a,b)=>{if(a.length===b.length&&[...a].sort().join('')===[...b].sort().join('')&&[...a].filter((c,i)=>c!==b[i]).length===2)return true;if(Math.abs(a.length-b.length)>1)return false;let i=0,j=0,n=0;while(i<a.length&&j<b.length){if(a[i]===b[j]){i++;j++}else{if(++n>1)return false;if(a.length>b.length)i++;else if(a.length<b.length)j++;else{i++;j++}}}return n+(a.length-i)+(b.length-j)<=1};
const has=(text,w,loose)=>{const r=w.length>4?w.replace(/(oes|ao)$/,'').replace(/(?<=[aeiou])s$/,''):w;return(w.length<4?(' '+text+' ').includes(' '+r+' ')||(' '+text+' ').includes(' '+r+'es ')||(' '+text+' ').includes(' '+r+'s '):(' '+text).includes(' '+r))||loose&&w.length>4&&text.split(' ').some(x=>near(x,w))};
function search(q){const words=fold(q).split(' ').filter(w=>w&&!STOP.has(w)).flatMap(w=>SAME[w]===''?[]:[w]),all=index();if(!words.length)return[];
 const run=loose=>all.map(x=>{let n=0;for(const w of words){const alt=[w,...(SAME[w]||'').split(' ')].filter(Boolean);const s=Math.max(...alt.map((a,i)=>(has(x.t,a,loose)?10:has(x.k,a,loose)?6:has(x.p,a,false)?3:has(x.c,a,false)?1:0)-(i?1:0)));if(s<=0)return null;n+=s}if(x.t===words.join(' '))n+=8;else if(x.t.startsWith(words.join(' ')))n+=4;return{x,n:n+(x.tipo==='cat'?.5:0)-(x.el.closest('#permList')?1:0)}}).filter(Boolean);
 let r=run(false);if(!r.length)r=run(true);return r.sort((a,b)=>b.n-a.n).slice(0,12).map(y=>y.x)}
function mark(node,t,q){const w=fold(q).split(' ').filter(x=>x.length>1),out=t.split(/(\s+)/);node.replaceChildren(...out.map(p=>w.some(x=>fold(p).startsWith(x))?el('mark','',p):document.createTextNode(p)))}
function look(){const q=find.value.trim();clear.hidden=!q;if(!q){if(root.hasAttribute('data-q')){root.removeAttribute('data-q');res.hidden=true;head.hidden=false;select(cur)}return}
 const first=!root.hasAttribute('data-q');root.dataset.q='';for(const s of main.querySelectorAll('.aj-cat'))s.hidden=true;jump.hidden=true;res.hidden=false;res.classList.toggle('in',first);
 head.querySelector('h2').textContent='Busca';head.querySelector('p').textContent='Toque em um resultado para ir até ele.';const r=search(q);
 count.textContent=r.length?r.length+(r.length===1?' resultado':' resultados')+' para “'+q+'”.':'Nada com “'+q+'” aqui. Tente outra palavra. Para Wi-Fi, Bluetooth e outras funções do Android, peça à ONI: “abra as configurações de Wi-Fi”.';
 res.lastElementChild.replaceChildren(...r.map(x=>{const b=el('button','aj-ref');b.type='button';b.innerHTML='<span><b></b><small></small></span>'+svg(GO);mark(b.querySelector('b'),x.nome,q);b.querySelector('small').textContent='Em '+x.onde+(x.desc?'. '+(x.desc.length>110?x.desc.slice(0,107).replace(/[\s.,;]+\S*$/,'')+'…':x.desc):'');const s=x.tipo==='item'&&stateOf(x.el);if(s)b.querySelector('svg').before(pill(s));b.onclick=()=>go(x.el);return b}));view.scrollTop=0}
const quiet=()=>{if(!find.value)return;find.value='';look()};

/* ---------- states in words, and names for the screen reader ---------- */
const ON=/^(Desligar|Não guardar|Esconder)$/,OFF=/^(Ligar|Permitir|Guardar|Mostrar)$/;
function stateOf(r){
 if(!r.classList.contains('set-row'))return null;const ok=r.classList.contains('ok'),B=[...r.querySelectorAll('.btn')].map(b=>b.textContent.trim()),small=r.querySelector('small')?.textContent||'',t=title(r);
 if(r.closest('#permList'))return ok?['on','Liberada']:['need','Precisa de permissão'];
 if(r.closest('#aiList')){if(B[0]==='Conectar')return ok?['on','Conectada']:['off','Não conectada'];return!ok?['need','Falta a chave']:B.includes('Ativar')?['off','Desligada']:/^Último teste/.test(small)?['need','Com erro']:/^Em pausa|encerrada; volta/.test(small)?['need','Em pausa']:['on','Ligada']}
 const box=r.querySelector('input[type=checkbox]');if(box)return box.checked?['on','Ligado']:['off','Desligado'];
 if(/^Detector do nome/.test(t))return B[0]==='Remover'?['on','Instalado']:B[0]==='Instalar'?['off','Não instalado']:['need','Instalando'];
 if(B.some(x=>ON.test(x)))return/em pausa agora/.test(small)?['need','Em pausa']:t==='Botão de voz sobre outros apps'&&!ok?['need','Precisa de permissão']:['on','Ligado'];
 return B.some(x=>OFF.test(x))?['off','Desligado']:null}
const pill=s=>el('span','aj-st '+s[0],s[1]);
let ids=0,timer=0;
function name(r){const b=r.querySelector('b');if(!b)return;for(const c of r.querySelectorAll('button,input,select,textarea')){if(c.hasAttribute('aria-label'))continue;const how=c.matches('button')?'aria-describedby':'aria-labelledby';if(c.hasAttribute(how))continue;if(!b.id)b.id='ajT'+(++ids);c.setAttribute(how,b.id)}}
function decorate(){timer=0;if(!built)return;adopt();
 for(const r of view.querySelectorAll('.aj-cat .set-row')){name(r);const s=stateOf(r),old=r.querySelector(':scope>.aj-st');if(!s){if(old)old.remove();r.classList.remove('aj-has');continue}r.classList.add('aj-has');if(old){if(old.textContent!==s[1]){old.className='aj-st '+s[0];old.textContent=s[1]}}else r.firstElementChild.after(pill(s))}
 for(const b of view.querySelectorAll('.aj-cat .aj-ref')){const e=resolve(b.dataset.go),s=e&&stateOf(e),old=b.querySelector('.aj-st'),t=[b._text,e&&'Fica em '+pathOf(e)].filter(Boolean).join('. '),m=b.querySelector('small');b.hidden=!e;if(m.textContent!==t)m.textContent=t;if((old?.textContent||'')!==(s?s[1]:'')){old&&old.remove();if(s)b.querySelector('svg').before(pill(s))}}
 for(const s of view.querySelectorAll('.set'))if(!Object.hasOwn(s,'scrollIntoView'))s.scrollIntoView=function(o){if(this.closest('.aj-cat')?.hidden)go(this);else Element.prototype.scrollIntoView.call(this,o)}; // who already knew the way to a block still gets there
 const n=(UI.sched?.items||[]).filter(i=>i.enabled!==false).length,x=$('ajSched')?.querySelector('small'),said='Pedidos que a ONIRA faz sozinha na hora marcada. '+(n?n+(n===1?' ligada':' ligadas')+'; para editar, toque nela no Painel.':'Nenhuma ligada.');if(x&&x.textContent!==said)x.textContent=said;
 const up=$('updInstall')&&!$('updInstall').hidden,dot=list.querySelector('[data-aj-cat=sobre]');if(dot.querySelector('i').hidden===up){dot.querySelector('i').hidden=!up;up?dot.setAttribute('aria-label','Sobre, atualização pronta para instalar'):dot.removeAttribute('aria-label')}}
const later=()=>{dirty=true;if(!timer)timer=setTimeout(decorate,90)};

function begin(){
 build();new MutationObserver(later).observe(view,{childList:true,subtree:true,characterData:true,attributes:true,attributeFilter:['hidden']});view.addEventListener('change',later);
 find.addEventListener('input',look);clear.onclick=()=>{quiet();find.focus()};
 find.addEventListener('keydown',e=>{if(e.key==='Escape'&&find.value){e.stopPropagation();quiet()}else if(e.key==='ArrowDown'&&!res.hidden){e.preventDefault();res.querySelector('.aj-ref')?.focus()}else if(e.key==='Enter'){e.preventDefault();res.hidden||res.querySelector('.aj-ref')?.click()}});
 const move=(box,sel)=>box.addEventListener('keydown',e=>{const by={ArrowDown:1,ArrowUp:-1}[e.key],L=[...box.querySelectorAll(sel)],i=L.indexOf(document.activeElement);if(i<0)return;const to=by?L[i+by]:e.key==='Home'?L[0]:e.key==='End'?L[L.length-1]:null;if(to){e.preventDefault();to.focus()}else if(by===-1&&box===res){e.preventDefault();find.focus()}});move(list,'button');move(res,'.aj-ref');
 hooks.push(t=>{if(t==='sched'||t==='update')later();return false})}
window.NXajustes={cats:CATS,go,search:q=>search(q).map(x=>({nome:x.nome,onde:x.onde,cat:x.cat,tipo:x.tipo})),select:id=>{quiet();select(id)},resolve,pathOf,get atual(){return cur},
 /* what the Core needs to explain and lead the way: name, other names, where it is */
 lugares:()=>built?index().map(x=>({id:'lugar:'+x.id,nome:x.nome,outros:x.tipo==='cat'?CATS.find(c=>c.id===x.cat).outros:'',tipo:'lugar',categoria:CATS.find(c=>c.id===x.cat).nome,onde:'Ajustes › '+x.onde,explica:x.tipo==='item'?'':x.desc})):[],
 abrir(id){const x=index().find(x=>'lugar:'+x.id===id);return go(x?x.el:id)}};
/* after every other part has drawn its own block */
if(document.readyState==='complete')setTimeout(begin);else window.addEventListener('load',()=>setTimeout(begin));
})();
