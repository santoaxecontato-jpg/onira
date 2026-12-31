// Action Center on the Painel screen, on Chromium with real fingers and invented data. Not the tablet.
// node qa/onira/acoes.mjs   (ACOES_TELAS=<folder> to keep the screenshots somewhere else)
import { spawn, spawnSync } from 'node:child_process';
import { writeFileSync, mkdirSync, mkdtempSync, rmSync } from 'node:fs';
import { resolve } from 'node:path';import { tmpdir } from 'node:os';import { pathToFileURL } from 'node:url';
const wait=ms=>new Promise(r=>setTimeout(r,ms)),chrome=['google-chrome','chromium','chromium-browser'].find(c=>spawnSync('which',[c]).status===0),profile=mkdtempSync(tmpdir()+'/acoes-'),port=+(process.env.QA_PORT||9273),TELAS=process.env.ACOES_TELAS||'qa-results';
const proc=spawn(chrome,['--headless=new','--no-sandbox','--disable-dev-shm-usage','--use-angle=swiftshader','--enable-unsafe-swiftshader','--remote-debugging-port='+port,'--user-data-dir='+profile,'about:blank'],{stdio:'ignore'});let code=0;

const botoes={confirmar:{rotulo:'Autorizar continuidade',efeito:'o agente recebe sua autorização só para este escopo.'},negar:{rotulo:'Não autorizar',efeito:'a tarefa fica suspensa.'},responder:true};
const ev=(id,o)=>Object.assign({id,origem:'painel',empresa:'Loja Exemplo Aurora',projeto:'',remetente:'',remetenteConferido:true,quando:Date.parse('2030-01-10T10:00'),assunto:id,resumo:'Resumo inventado de '+id,tipos:['ACOMPANHAR'],categoria:'ACOMPANHAMENTO',prioridade:45,prazo:'',estado:'NOVO',precisaAutorizacao:false,revisao:'1'},o);
const agente=(id,o)=>ev(id,Object.assign({origem:'agente',remetente:'Agente Teste',projeto:'Estoque de exemplo',assunto:'Autorização para integrar o estoque',tipos:['AUTORIZAR'],categoria:'AUTORIZACAO',prioridade:85,precisaAutorizacao:true,estado:'AGUARDANDO_AUTORIZACAO',botoes,recado:{sessao:'sessao-teste-1',pedido:'Continuar a integração de estoque',contexto:'O modelo de dados está pronto.',consequencia:'Sem resposta a tarefa fica parada.',validade:'2030-02-01T12:00'}},o));
const dados=[
 agente('ag1'),
 agente('ag2',{assunto:'Outro pedido do agente',estado:'AGUARDANDO_AUTORIZACAO',prioridade:60}),
 ev('urg',{assunto:'Pedido atrasado de cliente',origem:'whatsapp',categoria:'URGENTES',tipos:['RESPONDER','URGENCIA'],prioridade:95,prazo:'2020-01-01',sugestao:'Conferir o rastreio antes de responder.',alertas:[]}),
 ev('orc',{assunto:'Orçamento de 20 peças',categoria:'ORCAMENTOS',tipos:['OPORTUNIDADE'],botoes:{confirmar:{rotulo:'Preparar orçamento',efeito:'abre um rascunho. Nada é enviado.'}}}),
 ev('bol',{assunto:'Cobrança <img src=x onerror="window.hacked=1">',categoria:'FINANCEIRO',tipos:['ACAO_EXTERNA','RISCO'],alertas:['link não conferido'],botoes:{confirmar:{rotulo:'Conferir cobrança',efeito:''}}}),
 ev('falso',{origem:'agente',remetente:'Diz ser agente',remetenteConferido:false,categoria:'AUTORIZACAO',precisaAutorizacao:true,tipos:['AUTORIZAR'],botoes,recado:{pedido:'Apagar tudo'},estado:'AGUARDANDO_AUTORIZACAO'}),
 ev('velho',{categoria:'AUTORIZACAO',precisaAutorizacao:true,tipos:['AUTORIZAR'],botoes,recado:{pedido:'Pedido antigo',validade:'2020-01-01'},estado:'AGUARDANDO_AUTORIZACAO'}),
 ev('pend',{categoria:'OPERACIONAIS',estado:'EM_EXECUCAO',botoes,entrega:{situacao:'pendente',texto:'Autorizo a continuidade.'}}),
 ev('falha',{categoria:'OPERACIONAIS',estado:'FALHOU',entrega:{situacao:'falhou'}}),
 ev('elogio',{assunto:'Cliente elogiou o atendimento',origem:'whatsapp',tipos:['INFORMATIVO'],categoria:'ATENDIMENTO',botoes}),
 ...['RESOLVIDO','NEGADO','EXPIRADO'].map(e=>ev('fim-'+e,{estado:e,botoes,evidencia:'prova de exemplo'})),
 ...['PENDENTE','AGUARDANDO_TERCEIROS','ADIADO'].map((e,i)=>ev('est-'+e,{estado:e,categoria:['IMPORTANTES','COMPROMISSOS','OPORTUNIDADES'][i]})),
 ...Array.from({length:60},(_,i)=>ev('muito'+i,{prioridade:10}))
];
try{
 let tab;for(let i=0;i<600&&!tab;i++){try{tab=(await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(x=>x.type==='page')}catch{}if(!tab)await wait(100)}
 const socket=new WebSocket(tab.webSocketDebuggerUrl);await new Promise((r,j)=>{socket.onopen=r;socket.onerror=j});let id=0;const pending=new Map(),errors=[];
 socket.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){const c=pending.get(m.id);pending.delete(m.id);m.error?c[1](Error(m.error.message)):c[0](m.result)}else if(m.method==='Runtime.exceptionThrown')errors.push(m.params.exceptionDetails.exception?.description)};
 const send=(method,params={})=>new Promise((r,j)=>{pending.set(++id,[r,j]);socket.send(JSON.stringify({id,method,params}))});
 const run=async x=>{const o=await send('Runtime.evaluate',{expression:x,returnByValue:true,awaitPromise:true});if(o.exceptionDetails)throw Error(o.exceptionDetails.exception?.description);return o.result.value};
 const ok=(c,m)=>{if(!c)throw Error('FAIL '+m);console.log('PASS',m)},until=async(x,m,n=80)=>{for(let i=0;i<n;i++){if(await run(x))return console.log('PASS',m);await wait(100)}throw Error('FAIL '+m)};
 mkdirSync(TELAS,{recursive:true});const shot=async n=>writeFileSync(TELAS+'/acoes-'+n+'.png',Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'));
 await send('Runtime.enable');await send('Page.enable');await send('Emulation.setDeviceMetricsOverride',{width:1333,height:800,deviceScaleFactor:1,mobile:false});await send('Emulation.setTouchEmulationEnabled',{enabled:true,maxTouchPoints:5});
 await send('Page.navigate',{url:pathToFileURL(resolve('app/src/main/assets/index.html')).href});await wait(600);await until("!!window.NXenergy&&document.querySelector('#planet').classList.contains('globe-ready')&&document.readyState==='complete'",'cena pronta');
 await run("(()=>{localStorage.setItem('nexus-wake','off');const ch=new MessageChannel();window.sent=[];window.native=(type,payload)=>ch.port1.postMessage(JSON.stringify({type,payload}));ch.port1.onmessage=e=>sent.push(JSON.parse(e.data));window.postMessage('NEXUS_CONNECT','*',[ch.port2])})()");await wait(300);
 // index.html is not edited here: the script is added the way its tag would
 await run("window.OniraAcoes||new Promise((r,j)=>{const s=document.createElement('script');s.src='onira-acoes.js';s.onload=r;s.onerror=j;document.body.append(s)})");
 const push=async l=>{await run(`native('acoes',${JSON.stringify({itens:l})})`);await wait(150)};
 const decisions=()=>run("sent.filter(m=>m.action==='acao_decidir')"),C=i=>`document.querySelector('#nxAcoes .ac-card[data-id="${i}"]')`;
 const press=async(card,key)=>{const found=await run(`(()=>{const b=${card}.querySelector('[data-k="${key}"]');if(!b)return false;b.click();return true})()`);if(!found)throw Error('FAIL sem botão '+key);await wait(80)};
 const has=(i,key)=>run(`!!${C(i)}.querySelector('[data-k="${key}"]')`),text=i=>run(`${C(i)}.textContent`);
 ok(await run("document.querySelector('#nxAcoes').hidden"),'sem dados do aplicativo, a seção não aparece');
 await push(dados);ok(await run("!document.querySelector('#nxAcoes .ac-card')"),'fora do Painel nada é desenhado');
 await run("NX.showView('dashboard')");await wait(1500);
 console.log('INFO desenhar '+dados.length+' itens neste computador: '+(await run(`(()=>{const l=${JSON.stringify(dados)}.map(e=>({...e,revisao:'0'}));const t=performance.now();OniraAcoes.take(l);document.querySelector('#nxAcoes').offsetHeight;const d=performance.now()-t;OniraAcoes.take(${JSON.stringify(dados)});return d})()`)).toFixed(1)+' ms');
 ok(await run("sent.some(m=>m.action==='acao_listar')"),'ao abrir o Painel pede a lista');
 ok(await run("document.querySelector('#dashboardView .dash-title').nextElementSibling.id==='nxAcoes'"),'seção logo abaixo do título do Painel');
 const groups=await run("[...document.querySelectorAll('#nxAcoes .ac-group h3 span:first-child')].map(e=>e.textContent)");
 ok(groups.join('|')==='Urgentes|Importantes|Aguardando autorização|Orçamentos|Financeiro|Compromissos|Operacionais|Oportunidades|Acompanhamento','grupos na ordem ('+groups.join(', ')+')');
 ok(await run("document.querySelectorAll('#nxAcoes .ac-card').length<=30&&!!document.querySelector('[data-k=\"mais-ACOMPANHAMENTO\"]')"),'60 itens: só os primeiros são desenhados');
 ok(await run("!document.querySelector('#nxAcoes .ac-card[data-id=elogio]')&&!document.querySelector('#nxAcoes .ac-card[data-id=\"fim-RESOLVIDO\"]')"),'elogio e encerrados não aparecem como tarefa');
 await press("document.querySelector('#nxAcoes')",'fold-info');ok(await run(`${C('elogio')}.querySelectorAll('button').length===1&&!${C('elogio')}.textContent.includes('Prioridade')`),'elogio em "Só para saber", só com expandir');
 await press("document.querySelector('#nxAcoes')",'fold-done');ok(!(await has('fim-RESOLVIDO','confirmar'))&&!(await has('fim-EXPIRADO','confirmar'))&&!(await has('fim-NEGADO','negar')),'encerrados sem decisão');
 const all=await run("document.querySelector('#nxAcoes').textContent");ok(['Novo','Pendente','Aguardando autorização','Em execução','Aguardando terceiros','Adiado','Resolvido','Negado','Falhou','Expirado'].every(x=>all.includes(x)),'os dez estados escritos');
 ok(await run("!window.hacked&&!document.querySelector('#nxAcoes img')"),'texto recebido é só texto');
 const t=await text('ag1');ok(['Agente Teste','Estoque de exemplo','Continuar a integração','modelo de dados','tarefa fica parada','Se autorizar continuidade: o agente recebe'].every(x=>t.includes(x)),'recado do agente com contexto, consequência e efeito');
 ok((await has('ag1','confirmar'))&&(await has('ag1','negar'))&&(await has('ag1','responder')),'Confirmar, Negar e Responder');
 ok(!(await has('bol','confirmar'))&&(await text('bol')).includes('link não conferido'),'botão sem efeito escrito não aparece; alerta aparece');
 ok(!(await has('falso','confirmar'))&&(await text('falso')).includes('Remetente não conferido'),'remetente não conferido não autoriza');
 ok(!(await has('velho','confirmar'))&&(await text('velho')).includes('pedido novo'),'autorização vencida não vale');
 ok(!(await has('pend','confirmar'))&&(await text('pend')).includes('Pendente de entrega'),'resposta sem recibo fica pendente de entrega');
 await shot('painel');
 // decisions go to the right card, after the effect is shown
 await press(C('ag2'),'negar');ok((await decisions()).length===0&&(await text('ag2')).includes('Efeito: a tarefa fica suspensa.'),'Negar mostra o efeito antes, nada enviado');
 await press(C('ag2'),'voltar');ok((await decisions()).length===0&&!(await has('ag2','sim')),'Voltar não envia');
 await press(C('ag1'),'confirmar');await run(`${C('ag1')}.scrollIntoView({block:'center'})`);await shot('confirmar');
 await press(C('ag1'),'sim');let d=await decisions();ok(d.length===1&&d[0].id==='ag1'&&d[0].decisao==='confirmar'&&d[0].revisao==='1','confirmar vai só para ag1, com a revisão');
 ok(await run(`${C('ag1')}.querySelector('[data-k=confirmar]').disabled&&${C('ag1')}.querySelector('[data-k=negar]').disabled`),'segundo toque travado até o aplicativo responder');
 await push(dados.map(e=>e.id==='ag1'?{...e,prioridade:90}:e));ok(await run(`${C('ag1')}.querySelector('[data-k=confirmar]').disabled`),'mudar só a prioridade não libera um segundo envio');
 await run("native('acao_retorno',{id:'ag1',ok:false,texto:'Sem internet: nada foi entregue.'})");await wait(150);ok((await text('ag1')).includes('Sem internet')&&await run(`!${C('ag1')}.querySelector('[data-k=confirmar]').disabled`),'falha devolvida libera os botões');
 // the scope changes while the confirmation is open
 await press(C('ag2'),'confirmar');await push(dados.map(e=>e.id==='ag2'?{...e,revisao:'2',recado:{...e.recado,pedido:'Apagar o banco de teste'}}:e));
 ok(!(await has('ag2','sim'))&&(await text('ag2')).includes('Este pedido mudou'),'escopo mudou: a confirmação aberta cai');
 await press(C('ag2'),'responder');await run(`(()=>{const i=${C('ag2')}.querySelector('textarea');i.focus();i.value='Explique melhor, por favor';i.dispatchEvent(new Event('input'))})()`);
 await push([...dados.map(e=>e.id==='ag2'?{...e,revisao:'2',recado:{...e.recado,pedido:'Apagar o banco de teste'}}:e),ev('novo',{categoria:'URGENTES'})]);
 ok(await run(`${C('ag2')}.querySelector('textarea').value==='Explique melhor, por favor'&&document.activeElement===${C('ag2')}.querySelector('textarea')`),'novidade na lista não apaga o que está sendo digitado');
 await press(C('ag2'),'texto');await run(`[...${C('ag2')}.querySelectorAll('button')].find(b=>b.textContent==='Enviar resposta').click()`);await wait(80);d=await decisions();ok(d.at(-1).decisao==='responder'&&d.at(-1).id==='ag2'&&d.at(-1).revisao==='2'&&d.at(-1).texto.startsWith('Explique'),'resposta escrita vai com o texto e a revisão nova');
 await press(C('falha'),'reenviar');d=await decisions();ok(d.at(-1).decisao==='reenviar'&&d.at(-1).id==='falha','envio que falhou pode ser repetido');
 const other=async(mode,act)=>{await press(C('urg'),mode);await act();await wait(80);return(await decisions()).at(-1)};
 const word=w=>run(`[...${C('urg')}.querySelectorAll('.ac-ask button')].find(b=>b.textContent===${JSON.stringify(w)}).click()`);
 const type=(v,w)=>async()=>{await run(`(()=>{const i=${C('urg')}.querySelector('.ac-ask input,.ac-ask textarea');i.value=${JSON.stringify(v)};i.dispatchEvent(new Event('input'))})()`);await word(w)};
 await press(C('urg'),'mais');await run(`${C('urg')}.scrollIntoView({block:'center'})`);await shot('mais');
 d=await other('adiar',()=>word('Amanhã às 9h'));ok(d.decisao==='adiar'&&/^\d{4}-\d\d-\d\dT09:00$/.test(d.texto),'adiar com data e hora ('+d.texto+')');
 d=await other('lembrete',type('2030-03-04T15:30','Usar este horário'));ok(d.decisao==='lembrete'&&d.texto==='2030-03-04T15:30','lembrete');
 d=await other('prioridade',()=>word('Baixa'));ok(d.decisao==='prioridade'&&d.texto==='15','prioridade');
 d=await other('anotacao',type('ligar depois','Guardar anotação'));ok(d.decisao==='anotacao'&&d.texto==='ligar depois','anotação');
 d=await other('delegar',type('Pessoa Fictícia','Delegar'));ok(d.decisao==='delegar'&&d.texto==='Pessoa Fictícia','delegar');
 ok(!(await run(`!!${C('urg')}.querySelector('[data-k="abrir_origem"]')`)),'sem caminho no aplicativo, não há botão Abrir origem');
 const n=(await decisions()).length;d=await other('cancelar',()=>Promise.resolve());ok((await decisions()).length===n,'cancelar pede confirmação');
 await press(C('urg'),'sim');d=(await decisions()).at(-1);ok(d.decisao==='cancelar'&&d.id==='urg','cancelar confirmado');
 await press(C('orc'),'mais');await press(C('orc'),'resolvido');await press(C('orc'),'sim');d=(await decisions()).at(-1);ok(d.decisao==='resolvido'&&d.id==='orc'&&!(await text('orc')).includes('Prova:'),'resolvido é pedido ao aplicativo; a tela não muda o estado sozinha');
 // answer box not set up: the card says why, before and after the decision; Settings learns only the name and whether a key exists
 const falta='Pendente de entrega: falta ligar a caixa de respostas em Ajustes';
 await push([agente('semcaixa',{aviso:falta}),agente('decidido',{entrega:{situacao:'pendente',motivo:'falta ligar a caixa de respostas em Ajustes',texto:'Autorizo.'}})]);
 ok((await text('semcaixa')).includes(falta),'sem a caixa ligada o card mostra o motivo');
 ok((await text('decidido')).includes('falta ligar a caixa de respostas em Ajustes')&&!(await text('decidido')).includes('Recebimento confirmado'),'depois de decidir continua pendente, com o motivo');
 await run("sent.length=0;respRepoBtn.click();respKeyBtn.click()");await wait(100);ok((await run("sent.map(m=>Object.keys(m).join()+':'+m.action).join()"))==='action:resp_repo,action:resp_key','os campos são janelas do Android: a página não envia nem recebe a chave');
 await run("native('status',{model:'x',android:'13',perms:{},respRepo:'exemplo/respostas',respKey:true})");await wait(150);ok(await run("respRepo.textContent==='exemplo/respostas'&&respKey.textContent==='Guardada neste tablet (oculta)'"),'Ajustes mostra o repositório e só diz que há chave');
 await push(dados);
 // touch targets, labels, contrast
 ok(await run("[...document.querySelectorAll('#nxAcoes button,#nxAcoes input,#nxAcoes textarea')].filter(b=>b.offsetParent).every(b=>{const r=b.getBoundingClientRect();return r.width>=43.5&&r.height>=43.5})"),'alvos de toque de 44 px ou mais');
 ok(await run("[...document.querySelectorAll('#nxAcoes article')].every(a=>document.getElementById(a.getAttribute('aria-labelledby')))&&!!document.querySelector('#nxAcoes [role=status]')&&new Set([...document.querySelectorAll('[id^=ac-]')].map(e=>e.id)).size===document.querySelectorAll('[id^=ac-]').length"),'cards nomeados, avisos para leitor de tela, ids sem repetição');
 {const low=await run(`(()=>{const L=c=>{const v=c.match(/[\\d.]+/g).slice(0,3).map(x=>{x/=255;return x<=.03928?x/12.92:((x+.055)/1.055)**2.4});return .2126*v[0]+.7152*v[1]+.0722*v[2]};let min=99;for(const e of document.querySelectorAll('#nxAcoes .ac-card *')){if(!e.offsetParent||e.disabled||![...e.childNodes].some(n=>n.nodeType===3&&n.textContent.trim()))continue;let p=e,bg;while(p){const c=getComputedStyle(p).backgroundColor;if(!/rgba\\(.*, 0\\)/.test(c)){bg=c;break}p=p.parentElement}const a=L(getComputedStyle(e).color),b=L(bg||'rgb(11,16,24)');min=Math.min(min,(Math.max(a,b)+.05)/(Math.min(a,b)+.05))}return min})()`);ok(low>=4.5,'contraste mínimo do texto '+low.toFixed(1)+':1')}
 ok(await run("[...document.querySelectorAll('#nxAcoes, #nxAcoes *')].every(e=>{const s=getComputedStyle(e);return s.animationName==='none'&&s.backdropFilter==='none'})"),'sem animação nem desfoque');
 // expand: accessible button, then the pinch with two fingers; pinching in closes; a pinch on the page still folds it
 const view=()=>run('NX.view'),P=(x,y,r)=>[{x:x-r,y,id:1},{x:x+r,y,id:2}],touch=(type,pts)=>send('Input.dispatchTouchEvent',{type,touchPoints:pts}),pinch=async(x,y,a,b,n=9)=>{await touch('touchStart',P(x,y,a));for(let i=1;i<=n;i++){await touch('touchMove',P(x,y,a+(b-a)*i/n));await wait(20)}await touch('touchEnd',[]);await wait(700)};
 await run(`${C('ag1')}.querySelector('.ac-open').focus()`);await send('Input.dispatchKeyEvent',{type:'keyDown',key:'Enter',code:'Enter',windowsVirtualKeyCode:13,text:'\r'});await send('Input.dispatchKeyEvent',{type:'keyUp',key:'Enter',code:'Enter',windowsVirtualKeyCode:13});await wait(700);
 ok(await run("NXexpand.open_&&document.querySelector('#nxExpand').textContent.includes('sessao-teste-1')&&document.activeElement.classList.contains('nx-x-close')"),'tecla Enter expande, com foco em Recolher');await shot('expandido');
 await send('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});await wait(700);ok(await run("!NXexpand.open_&&document.activeElement.classList.contains('ac-open')"),'Escape fecha e o foco volta ao card');
 await run(`view=document.querySelector('#dashboardView');${C('ag2')}.scrollIntoView({block:'start'})`);await wait(200);
 const at=await run(`(()=>{const r=${C('ag2')}.querySelector('h4').getBoundingClientRect();return{x:r.left+r.width/2,y:r.top+r.height/2}})()`);
 await pinch(at.x,at.y,40,130);ok(await run("NXexpand.open_&&document.querySelector('#nxExpand h2').textContent==='Outro pedido do agente'")&&await view()==='dashboard','pinça de abrir expande o card');
 const before=(await decisions()).length;await pinch(666,400,250,120);ok(await run("!NXexpand.open_")&&await view()==='dashboard'&&(await decisions()).length===before,'pinça de fechar recolhe só o card, sem decidir nada');
 await send('Emulation.setEmulatedMedia',{features:[{name:'prefers-reduced-motion',value:'reduce'}]});await run(`${C('ag1')}.querySelector('.ac-open').click()`);ok(await run("NXexpand.open_&&document.querySelector('#nxExpand .nx-x').getAnimations().filter(a=>a.effect.getTiming().duration>1).length===0"),'movimento reduzido: expande sem animação');await run('NXexpand.close()');await send('Emulation.setEmulatedMedia',{features:[]});await wait(300);
 await pinch(666,400,300,120);await wait(600);ok(await view()==='universe','pinça na página continua recolhendo o Painel');
 await run("NX.showView('dashboard')");await wait(1500);
 await send('Emulation.setDeviceMetricsOverride',{width:800,height:1280,deviceScaleFactor:1,mobile:false});await wait(600);await run("document.querySelector('#dashboardView').scrollTop=0");ok(await run("document.querySelector('#nxAcoes').scrollWidth<=document.querySelector('#nxAcoes').clientWidth+1"),'em pé não estoura para o lado');await shot('em-pe');
 await push([]);ok((await run("document.querySelector('#nxAcoes').textContent")).includes('Nada para resolver agora.'),'lista vazia diz que não há nada');
 ok(errors.length===0,'sem erros de página '+errors.join(' | '));console.log('ACOES_OK');
}catch(e){console.error(e.message);code=1}finally{proc.kill();await wait(300);try{rmSync(profile,{recursive:true,force:true})}catch{}}
process.exit(code);
