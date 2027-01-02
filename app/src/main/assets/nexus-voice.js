/* Voice: dictation, review before sending, personal vocabulary, microphone test and comparison of engines. */
(()=>{
'use strict';
const NX=window.NX,UI=window.NXui,$=id=>document.getElementById(id);if(!NX||!UI)return;const {esc,hooks}=UI,send=NX.nativeSend;
const norm=t=>String(t).toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g,'').replace(/[^a-z0-9 ]+/g,' ').replace(/\s+/g,' ').trim();
let cfg=null,dict=false,draft=null,base='',lastUse=Date.now(),asleep=false,installing=false;
const input=$('cmdInput'),btn=$('dictBtn');
const put=t=>{input.value=t.slice(0,3600);input.dispatchEvent(new Event('input'));input.scrollTop=input.scrollHeight};

/* ---- What was heard ---- */
function review(v,why){draft={heard:v.text,raw:v.raw,conf:v.conf,alts:v.alts,doubts:v.doubts};put(v.text);NX.endVoice();NX.caption(why||'Confira o texto, corrija se precisar e toque em enviar.',true)}
function result(v){
 lastUse=Date.now();
 if(dict||v.mode==='dict'){stopDict();const t=(base?base.replace(/\s*$/,' '):'')+v.text;review({...v,text:t},t.length>3600?'O texto passou de 3.600 letras; o final foi cortado.':'');return}
 const mode=cfg?.review||'auto';
 if(NX.asking){NX.processVoice(v.text,v);return}
 if(mode==='always'){review(v);return}
 if(mode==='auto'&&v.doubt){
  const q='Entendi: “'+v.text.replace(/[.]$/,'')+'”. É isso?';
  if(NX.askLocal(q,'Sim, enviar','Corrigir',()=>NX.submitDirect(v.text,true,v),voice=>{review(v,'Corrija o texto ou fale de novo.');if(voice)NX.speak('Pode repetir ou corrigir na tela.')},true)){send('speak',{text:q});return}
 }
 NX.processVoice(v.text,v);
}
/* Editing teaches: the changed word is offered as a correction, and is kept only with a yes. */
const oldSend=$('cmdSend').onclick;
$('cmdSend').onclick=e=>{if(draft&&!NX.pending&&input.value.trim()){const d=draft,t=input.value.trim();draft=null;base='';put('');input.style.height='';NX.submitDirect(t,false,{raw:d.raw,conf:t===d.heard?d.conf:null,alts:[],doubts:[]});if(norm(t)!==norm(d.heard)||t!==d.heard)send('voice_learn',{heard:d.heard,edited:t});return}oldSend.call($('cmdSend'),e)};
input.addEventListener('input',()=>{if(!input.value)draft=null});
function learned(list){const x=list[0];if(!x||NX.asking)return;NX.askLocal('Da próxima vez que eu ouvir “'+x.wrong+'”, escrevo “'+x.right+'”?','Sim, aprender','Não',()=>send('voice_word',{op:'learn',wrong:x.wrong,right:x.right}),()=>{})}

/* ---- Long dictation ---- */
function stopDict(){dict=false;btn.textContent='✎ Ditar';btn.removeAttribute('aria-pressed')}
btn.onclick=()=>{lastUse=Date.now();if(dict){btn.textContent='Transcrevendo…';send('voice_finish');return}NX.wakeStop();NX.endVoice();base=input.value.trim();if(!send('voice_start',{mode:'dict'}))return NX.toast('O ditado funciona no tablet.');dict=true;btn.textContent='■ Concluir';btn.setAttribute('aria-pressed','true')};
const partial=v=>{if(!dict)return false;put((base?base+' ':'')+(v.text||''));return true};
const level=v=>{$('cmdMic').style.setProperty('--lv',Math.round((v.v||0)/10)/10);const m=$('vMeter');if(m){m.style.transform='scaleX('+Math.max(.01,(v.v||0)/100)+')';const s=$('vMeterText');if(s&&v.db!==undefined)s.textContent='Sua voz: '+v.db+' dB · ruído do ambiente: '+v.noise+' dB'}};
function error(t){if(dict){stopDict();if(input.value.trim())draft={heard:input.value,raw:input.value}}if(/Tentar de novo/.test(t))NX.askLocal(t.replace(/ Toque em .*/,''),'Tentar de novo','Deixar',()=>send('voice_retry'),()=>{});}

/* ---- Waiting for the name: only on screen and only while someone is around ---- */
const idleMin=()=>{try{return +(localStorage.getItem('nx-wake-idle')||120)}catch(_){return 120}};
document.addEventListener('pointerdown',()=>{lastUse=Date.now();if(asleep){asleep=false;NX.caption('Voltei a escutar o nome “FOM”.',true)}},{passive:true});
function mayWait(){const m=idleMin();if(m&&Date.now()-lastUse>m*60000){if(!asleep){asleep=true;NX.caption('Parei de escutar por falta de uso. Toque na tela para eu voltar.',true)}return false}return true}
setInterval(()=>{if(NX.voiceMode()==='name'&&!mayWait())NX.wakeStop()},60000);

/* ---- Settings ---- */
const anchor=$('voiceList')?.closest('.set');const mk=h=>{const d=document.createElement('div');d.className='set';d.innerHTML=h;return d};
const hear=mk('<h3>Reconhecimento de voz</h3><p>O áudio fica só na memória enquanto é transcrito, vai para um serviço por vez e nunca é gravado no tablet.</p><div id="vEngine"></div>');
const test=mk('<h3>Teste do microfone</h3><p>Fale uma frase normal, na distância em que você costuma usar o tablet.</p><div class="meter"><i id="vMeter"></i></div><p id="vMeterText" class="nx-src"></p><div class="mission-actions"><button class="btn primary" id="vTest">Testar agora</button><button class="btn" id="vBench">Comparar motores com a minha voz</button></div><div id="vTestOut"></div>');
const words=mk('<h3>Meu vocabulário</h3><p>Nomes que a OFOM precisa escrever certo. A grafia deles vai junto com o áudio, como dica, para o serviço de transcrição. Não coloque senhas nem documentos.</p><div class="set-row"><div><input class="field" id="vWord" placeholder="Nova palavra ou nome" maxlength="40" autocomplete="off"></div><button class="btn primary" id="vAdd">Adicionar</button></div><div class="wordlist" id="vWords"></div><div id="vLearned"></div><div id="vLog"></div>');
/* ---- The small sounds: they come from the app on the tablet, only when the thing really happened ---- */
const sons=mk('<h3>Sons da conversa</h3><p>Sinais curtos que dizem se eu estou ouvindo, se entendi e se algo falhou. Ficam dentro do aplicativo, sem internet.</p><div id="sBox"></div><details><summary>Escolher som por som</summary><div id="sList"></div></details>');
anchor.after(sons,hear,test,words);
let ssig='';
function sounds(){const c=cfg&&cfg.sons;if(!c)return;const now=JSON.stringify(c);if(now===ssig)return;ssig=now;const set=(k,v)=>send('sound_set',{key:k,value:v});
 const vol=document.createElement('input');vol.type='range';vol.min=0;vol.max=100;vol.step=5;vol.value=c.volume;vol.className='sons-vol';vol.setAttribute('aria-label','Volume dos sons');vol.onchange=()=>{set('volume',+vol.value);setTimeout(()=>send('sound_try',{id:'OPEN'}),120)};
 const lv=document.createElement('select');lv.className='field';lv.innerHTML=[['essencial','Só o essencial'],['equilibrado','Equilibrado'],['completo','Completo']].map(o=>'<option value="'+o[0]+'"'+(o[0]===c.nivel?' selected':'')+'>'+o[1]+'</option>').join('');lv.onchange=()=>set('nivel',lv.value);
 const ab=line('Som de abertura',c.abertura===false?'Desligado.':'Toca uma vez, quando a interface abre.',press('Ouvir',()=>send('sound_try',{id:'INICIO'})),c.abertura!==false);ab.append(press(c.abertura===false?'Ligar':'Desligar',()=>set('abertura',c.abertura===false)));
 $('sBox').replaceChildren(line('Sons ao conversar',c.on?'Ligados.':'Desligados.',press(c.on?'Desligar':'Ligar',()=>set('on',!c.on)),c.on),line('Volume dos sons','Independe do volume da voz, mas acompanha o volume de mídia do tablet.',vol),line('Quantidade de sinais','Equilibrado evita dois sons seguidos. Essencial avisa só microfone, nome, fim da fala, interrupção e falha.',lv),ab);
 $('sList').replaceChildren(...c.list.map(x=>{const row=line(x.name,x.on?'':'Desligado.',press('Ouvir',()=>send('sound_try',{id:x.id})),x.on);row.append(press(x.on?'Desligar':'Ligar',()=>set('um',x.id)));return row}))}
const sel=(k,opts,v)=>{const s=document.createElement('select');s.className='field';s.innerHTML=opts.map(o=>'<option value="'+esc(o[0])+'"'+(String(o[0])===String(v)?' selected':'')+'>'+esc(o[1])+'</option>').join('');s.onchange=()=>send('voice_set',{key:k,value:s.value});return s};
const line=(t,d,el,ok)=>{const r=NX.row(t,d,!!ok);if(el)r.append(el);return r};
const press=(t,f)=>{const b=document.createElement('button');b.className='btn';b.textContent=t;b.onclick=f;return b};
let sig='';
function render(){
 if(!cfg)return;sounds();const now=JSON.stringify({...cfg,sons:0});if(now===sig)return;sig=now;const w=cfg.wake||{},E=$('vEngine');
 E.replaceChildren(
  line('Botão de voz sobre outros apps',cfg.bubble?(cfg.screen?'Ligado. Fora da OFOM aparece o símbolo pequeno: toque para conversar, toque enquanto eu falo para me interromper, segure para abrir a OFOM. Dá para arrastar.':'Ligado, mas o ícone só aparece com o Controle de tela ativo (em Permissões). Enquanto isso, use o botão da notificação.'):'Desligado.',press(cfg.bubble?'Desligar':'Ligar',()=>send('voice_bubble',{on:!cfg.bubble})),cfg.bubble&&cfg.screen),
  line('Interromper dizendo “FOM”',!w.modelo?'Precisa do detector do nome, logo abaixo. Sem ele, um toque no microfone ou no botão flutuante interrompe.':cfg.cut?'Ligado. Enquanto eu falo, o microfone fica aberto só para ouvir o meu nome, dentro do tablet. Funciona melhor com “FOM, para” do que com o nome sozinho.':'Desligado. Um toque interrompe.',w.ready?press(cfg.cut?'Desligar':'Ligar',()=>send('voice_set',{key:'cut',value:!cfg.cut})):null,w.ready&&cfg.cut),
  line('Motor de voz',cfg.groq?'Whisper pela Groq: '+cfg.voiceToday+' transcrições e '+Math.round((cfg.secondsToday||0)/60)+' min hoje. O limite grátis publicado é de 100 pedidos e 2 horas por dia em cada um dos dois modelos. Ao acabar, volta para o Android.':'Hoje está no reconhecimento do Android. O mais preciso é o Whisper da Groq, gratuito: falta criar a chave.',sel('engine',[['auto','Automático'],['android','Só Android'],...(cfg.gemini_ok?[['gemini','Gemini']]:[])],cfg.engine),cfg.own),
  ...(cfg.groq?[]:[line('Ativar o Whisper (Groq)','Crie uma chave gratuita, sem cartão, e cole no campo da OFOM.',press('Criar chave',()=>send('ai_key',{id:'groq'})))]),
  line('Usar o Gemini como reserva','No plano grátis o Google pode usar o áudio enviado para melhorar os produtos dele. Só entra se a Groq falhar.',press(cfg.gemini_ok?'Desligar':'Permitir',()=>send('voice_set',{key:'gemini_ok',value:!cfg.gemini_ok})),cfg.gemini_ok),
  line('Conferir antes de enviar','Automático: pergunta só quando a escuta ficou em dúvida em algo importante, como valor, data ou envio.',sel('review',[['auto','Automático'],['always','Sempre conferir'],['never','Nunca conferir']],cfg.review)),
  line('Pausa para pensar','Quanto silêncio eu espero antes de considerar que você terminou.',sel('pause',[[0,'Normal'],[500,'Mais longa'],[1200,'Bem longa']],cfg.pause)),
  line('Encerrar a conversa contínua','Quanto tempo de silêncio seguido desliga o microfone.',(()=>{const s=sel('y',[[30,'30 segundos'],[60,'1 minuto'],[120,'2 minutos'],[300,'5 minutos']],(()=>{try{return +(localStorage.getItem('nx-talk-quiet')||60)}catch(_){return 60}})());s.onchange=()=>{try{localStorage.setItem('nx-talk-quiet',s.value)}catch(_){}};return s})()),
  line('Redução de ruído','Automática: liga o filtro do tablet só em ambiente barulhento. Em voz limpa ele atrapalha.'+(cfg.effects?.ruido?'':' Este tablet não oferece o filtro.'),sel('noise',[['auto','Automática'],['on','Sempre'],['off','Nunca']],cfg.noise)),
  ...(cfg.inputs?.length>1?[line('Microfone','Escolha qual usar.',sel('input',[[0,'Automático'],...cfg.inputs.map(x=>[x.id,x.name])],cfg.input))]:[]),
  line('Detector do nome “FOM”',w.state?'Instalando: '+w.state+'…':w.modelo?'Instalado. Escuta o nome dentro do tablet, sem internet, e só com a OFOM aberta na tela.'+(w.load>=0?' Uso do processador ao ouvir vozes: cerca de '+w.load+'% de um núcleo.':''):'Baixa 32 MB uma única vez. Depois funciona sem internet e nada sai do tablet antes de você dizer o nome.',w.state?null:press(w.modelo?'Remover':'Instalar',()=>{if(!w.modelo)NX.toast('Baixando o detector…');send(w.modelo?'wake_remove':'wake_install')}),w.modelo),
  line('Ensinar o nome com a sua voz',w.voz?'Aprendido com '+w.voz+' exemplos da sua voz. Só o formato do som fica no tablet, nunca a gravação.':'Diga “FOM” cinco vezes. Assim eu reconheço o nome mesmo dito sozinho. Só o formato do som fica no tablet, nunca a gravação.',(()=>{const d=document.createElement('span');d.append(press(w.voz?'Ensinar de novo':'Ensinar',teachName));if(w.voz)d.append(press('Esquecer',()=>send('voice_nome_esquecer')));return d})(),!!w.voz),
  line('Parar de escutar o nome sem uso','Depois desse tempo sem ninguém mexer, o microfone desliga até um toque na tela.',(()=>{const s=sel('x',[[10,'10 minutos'],[30,'30 minutos'],[120,'2 horas'],[0,'Nunca']],idleMin());s.onchange=()=>{try{localStorage.setItem('nx-wake-idle',s.value)}catch(_){}};return s})()));
 $('vWords').replaceChildren(...cfg.words.map(x=>{const b=document.createElement('button');b.textContent=x+' ×';b.className=cfg.mine.includes(x)?'mine':'';b.setAttribute('aria-label','Remover '+x);b.onclick=()=>send('voice_word',{op:'remove',word:x});return b}));
 const L=Object.entries(cfg.learned||{});$('vLearned').replaceChildren(...L.map(([a,b])=>line('“'+a+'” → '+b,'Correção validada por você.',press('Esquecer',()=>send('voice_word',{op:'forget',wrong:a})))));
 const G=cfg.log||[];$('vLog').replaceChildren(line('Últimos pedidos falados',G.length?'Só o texto, no tablet, para você corrigir o que saiu errado.':'Nenhum registro.',press(cfg.keep_log?'Não guardar':'Guardar',()=>send('voice_set',{key:'keep_log',value:!cfg.keep_log}))),...(G.length?[(()=>{const b=press('Apagar registros',()=>send('voice_forget'));b.style.margin='0 0 8px';return b})()]:[]),...G.slice(0,10).map(x=>line(x.text,(x.raw!==x.text?'Ouvi: '+x.raw+' · ':'')+x.engine+(x.conf!=null?' · confiança '+x.conf+'%':'')+(x.ms?' · '+(x.ms/1000).toFixed(1).replace('.',',')+' s':''),press('Corrigir',()=>fixOne(x)))));
}
let teaching=false;
function teachName(){NX.wakeStop();NX.endVoice();teaching=true;NX.modal('Ensinar o nome','<p id="vNome" aria-live="polite">Diga “FOM” na distância em que você costuma falar. Espere um instante entre uma vez e outra.</p><p class="nx-src" id="vNomeN">0 de 5</p>');if(!send('voice_start',{mode:'nome'})){teaching=false;$('vNome').textContent='Isso funciona no tablet.'}}
function taught(v){const t=$('vNome'),n=$('vNomeN');if(v.fim){teaching=false;endNative();if(t)t.textContent=v.ok?'Pronto. Agora eu reconheço quando você me chama. Para testar, escolha “Chamar pelo nome” e diga só “FOM”.':'Não ouvi as cinco vezes. Chegue mais perto e tente de novo.';if(n)n.textContent='';send('voice_cfg');return}if(n)n.textContent=v.n+' de '+v.of;if(t)t.textContent=v.de_novo?'Essa não ficou clara. Diga de novo: “FOM”.':v.n?'Ouvi. Diga de novo: “FOM”.':'Pode falar: “FOM”.'}
function fixOne(x){NX.modal('Corrigir o que eu ouvi','<p>Escreva a frase como deveria ter saído. Eu aprendo só as palavras que mudaram.</p><textarea class="field" id="vFix" rows="3" maxlength="600"></textarea><button class="btn primary" id="vFixOk" style="margin-top:10px">Salvar</button>');$('vFix').value=x.text;$('vFixOk').onclick=()=>{send('voice_learn',{heard:x.raw,edited:$('vFix').value.trim()});$('modalBack').style.display='none'}}
$('vAdd').onclick=()=>{const t=$('vWord').value.trim();if(t){send('voice_word',{op:'add',word:t});$('vWord').value=''}};
$('vTest').onclick=()=>{NX.wakeStop();NX.endVoice();$('vTestOut').textContent='Fale agora…';if(!send('voice_start',{mode:'test'}))$('vTestOut').textContent='O teste funciona no tablet.'};
function tested(v){const s=v.voice-v.noise;$('vTestOut').innerHTML='<table class="nx-tab"><tbody>'+[['Como ouvi',v.raw],['Depois da correção',v.text+(v.changes?.length?' ('+v.changes.join('; ')+')':'')],['Motor',v.engine],['Tempo',(v.ms/1000).toFixed(1).replace('.',',')+' s'],['Confiança',v.conf==null?'não informada por este motor':v.conf+'%'],['Voz e ruído',v.voice+' dB e '+v.noise+' dB'],['Microfone',v.saturated?'Som estourado: afaste um pouco ou fale mais baixo.':s<14?'Voz fraca perto do ruído: chegue mais perto ou reduza o barulho.':'Bom.'],['Recursos do tablet','eco '+(v.effects.eco?'sim':'não')+', ruído '+(v.effects.ruido?'sim':'não')+', ganho '+(v.effects.ganho?'sim':'não')]].map(r=>'<tr><td>'+r[0]+'</td><td>'+esc(r[1])+'</td></tr>').join('')+'</tbody></table>'}

/* ---- The same phrases, the person's voice, every engine ---- */
const NAMES={atual:'Android como era antes',android:'Android otimizado',turbo:'Whisper Turbo (Groq)',large:'Whisper Large (Groq)',gemini:'Gemini',local:'Local, sem internet'};let run=null;
$('vBench').onclick=()=>{const e=[];if(cfg?.file_ok)e.push('atual','android');if(cfg?.groq)e.push('turbo','large');if(cfg?.gemini&&cfg?.gemini_ok)e.push('gemini');if(cfg?.wake?.ready)e.push('local');
 if(!e.length)return NX.toast('Este tablet não aceita comparar gravações sem a chave da Groq ou o detector instalado.');
 NX.modal('Comparar motores','<p>Você lê cada frase em voz alta e a OFOM passa a mesma gravação por: <b>'+e.map(x=>NAMES[x]).join(', ')+'</b>. As gravações são descartadas a cada frase.'+(cfg?.groq?' Cada frase usa um pedido do limite diário de cada modelo da Groq.':'')+'</p><div class="mission-actions"><button class="btn primary" id="vB12">12 frases</button><button class="btn" id="vB50">50 frases</button></div>');
 const go=n=>{const F=window.NXfrases,kinds=[...new Set(F.map(x=>x[0]))];let pick=n>=50?F.map((_,i)=>i):[];if(n<50){let k=0;while(pick.length<n){for(const t of kinds){const c=F.map((x,i)=>[x,i]).filter(x=>x[0][0]===t)[k];if(c&&pick.length<n)pick.push(c[1])}k++}}run={e,pick,at:0,rows:[],miss:0};step()};$('vB12').onclick=()=>go(12);$('vB50').onclick=()=>go(50)};
function step(){if(!run)return;if(run.at>=run.pick.length)return finish();const f=window.NXfrases[run.pick[run.at]],t=f[1].split('#')[0];NX.modal('Frase '+(run.at+1)+' de '+run.pick.length,'<p style="font-size:22px;line-height:1.5">'+esc(t).replace(/ \| /g,' <span style="opacity:.5">(pausa)</span> ')+'</p><div class="meter"><i id="vMeterB"></i></div><p class="nx-src" id="vBState">Toque em Gravar e leia em voz alta.</p><div class="mission-actions"><button class="btn primary" id="vRec">Gravar</button><button class="btn" id="vSkip">Pular</button><button class="btn" id="vEnd">Encerrar e ver resultado</button></div>');
 $('vRec').onclick=()=>{NX.wakeStop();NX.endVoice();$('vBState').textContent='Ouvindo…';send('voice_start',{mode:'bench',i:run.at,ref:f[1].replace(/ \| /g,' '),names:f[2],engines:run.e})};$('vSkip').onclick=()=>{run.at++;step()};$('vEnd').onclick=finish}
function benched(v){if(!run)return;run.rows.push({t:window.NXfrases[run.pick[run.at]][0],s:v.seconds,r:v.results});run.at++;step()}
const avg=a=>a.length?a.reduce((x,y)=>x+y,0)/a.length:null,pc=x=>x==null?'—':(x*100).toFixed(1).replace('.',',')+'%';
function summary(rows,e){return e.map(k=>{const R=rows.map(r=>r.r.find(x=>x.e===k)).filter(Boolean),ok=R.filter(x=>!x.err);return{k,n:ok.length,fail:R.length-ok.length,wer:avg(ok.map(x=>Math.min(1,x.wer))),cer:avg(ok.map(x=>Math.min(1,x.cer))),names:avg(ok.map(x=>x.names).filter(x=>x>=0)),order:avg(ok.map(x=>x.order)),ms:avg(ok.map(x=>x.ms)),perfect:ok.filter(x=>x.wer===0).length}})}
function table(S){return'<table class="nx-tab"><thead><tr><th>Motor</th><th>Palavras erradas</th><th>Nomes certos</th><th>Ordem</th><th>Frases perfeitas</th><th>Tempo</th></tr></thead><tbody>'+S.map(x=>'<tr><td>'+NAMES[x.k]+(x.fail?'<br><small>falhou em '+x.fail+'</small>':'')+'</td><td>'+pc(x.wer)+'</td><td>'+pc(x.names)+'</td><td>'+pc(x.order)+'</td><td>'+x.perfect+' de '+x.n+'</td><td>'+(x.ms?(x.ms/1000).toFixed(1).replace('.',',')+' s':'—')+'</td></tr>').join('')+'</tbody></table>'}
function finish(){const r=run;run=null;send('voice_stop');if(!r||!r.rows.length){$('modalBack').style.display='none';return}const S=summary(r.rows,r.e),bad=r.rows.flatMap((x,i)=>x.r.filter(y=>y.wer>0&&y.e!=='atual').map(y=>NAMES[y.e]+': '+y.text)).slice(0,8);NX.modal('Resultado com a sua voz','<p>'+r.rows.length+' frases.</p>'+table(S)+(bad.length?'<details><summary>Exemplos de erro</summary><p>'+bad.map(esc).join('<br>')+'</p></details>':''));send('voice_set',{key:'bench',value:JSON.stringify({at:Date.now(),n:r.rows.length,s:S})})}

hooks.push((type,v)=>{
 if(type==='voice_cfg'){cfg=v;if(v.wake?.state)installing=true;render();return true}
 if(type==='voice_level'){level(v);const b=$('vMeterB');if(b)b.style.transform='scaleX('+Math.max(.01,(v.v||0)/100)+')';return false}
 if(type==='voice_test'){tested(v);$('cmdMic').classList.remove('on');endNative();return true}
 if(type==='voice_nome'){taught(v);return true}
 if(type==='voice_bench'){endNative();benched(v);return true}
 if(type==='voice_learn'){learned(v);return true}
 if(type==='voice_processing'&&run&&$('vBState'))$('vBState').textContent='Comparando os motores…';
 if((type==='voice_error'||type==='voice_silence')){if(run&&$('vBState')){$('vBState').textContent=type==='voice_error'?String(v):'Não ouvi. Toque em Gravar de novo.'}if($('vTestOut')?.textContent==='Fale agora…')$('vTestOut').textContent=String(v);if(type==='voice_silence'&&dict){stopDict();NX.caption('Ditado encerrado.',true)}}
 if(type==='voice_stop'&&dict)stopDict();
 if(type==='voice_cancel'&&!NX.waiting){if(dict)stopDict();NX.endVoice();endNative();$('cmdMic').classList.remove('on');NX.caption('',true);return true}
 if(type==='voice_more'){NX.caption(v||'Ouvindo…',true);return true}
 return false});
const endNative=()=>window.postMessage('nx-voice-end','*'); // nosemgrep: wildcard-postmessage-configuration -- aviso sem dados para a própria página (o endereço dela é file://, sem origem)
/* The square during a dictation: the recording is dropped and the field goes back to what it had. */
function dropDict(){if(!dict)return false;stopDict();put(base);draft=null;return true}
window.NXvoice={result,dropDict,partial,level,error,mayWait,get wakeReady(){return !!cfg?.wake?.ready},summary,get cfg(){return cfg},set cfg(v){cfg=v;render()}};
const view=NX.showView;let asked=false;new MutationObserver(()=>{if(document.body.dataset.screen==='settings')send('voice_cfg')}).observe(document.body,{attributes:true,attributeFilter:['data-screen']});
const first=setInterval(()=>{if(send('voice_cfg'))clearInterval(first)},1500);
})();
