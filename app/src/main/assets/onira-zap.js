/* Comando WhatsApp: the answer ready to go. Draws what ZapLink sends and sends back the person's touch; every text is data (textContent). Nothing leaves without "Enviar". */
(()=>{'use strict';
const NX=window.NX,UI=window.NXui;if(!NX||!UI)return;
const css=document.createElement('style');css.textContent='.nx-float:has(.zap-c) footer .btn{min-height:46px;padding:0 16px;font-size:14px}.zap-e{display:flex;gap:6px;flex-wrap:wrap;align-items:center}.zap-e button,.zap-l,.zap-e select{font:inherit;font-size:14px;min-height:44px;padding:0 12px;border-radius:10px;border:1px solid var(--outline,#354256);background:transparent;color:var(--mineral,#F4F5F2);cursor:pointer}.zap-e select{background:var(--raised,#202B3B)}.zap-e button[aria-checked=true]{background:var(--mineral,#F4F5F2);color:#0B1018;font-weight:600}.zap-l{align-self:flex-start;border:0;padding:0;text-decoration:underline;color:var(--mist,#AAB7C8)}.zap-t{max-height:56vh;overflow:auto}.zap-t details{border-top:1px solid var(--outline,#354256);padding:4px 0}.zap-t summary{min-height:44px;display:flex;align-items:center;cursor:pointer}.zap-t textarea{margin-bottom:8px}.zap-c{display:flex;flex-direction:column;gap:10px;text-align:left}.zap-m{margin:0;padding:10px 12px;border-left:3px solid var(--outline,#354256);white-space:pre-wrap;overflow-wrap:anywhere;max-height:26vh;overflow:auto}.zap-q{margin:0;color:var(--warn,#F7C76A)}.zap-f{margin:0;font-size:13px;color:var(--mist,#AAB7C8)}.zap-c textarea{font:inherit;color:var(--mineral,#F4F5F2);background:var(--raised,#202B3B);border:1px solid var(--outline,#354256);border-radius:12px;padding:10px 12px;min-height:96px;max-height:30vh;resize:vertical;width:100%;box-sizing:border-box}';document.head.append(css);
const LIFE=[['sempre','Vale sempre'],['30','Por 30 dias'],['nao','Só desta vez']];
/* What was learned: correct, change how long it is worth, or forget. */
function learned(list){
 const node=document.createElement('div');node.className='zap-c zap-t';if(!list.length)node.append(p('zap-f','Nada aprendido ainda. Quando você responder um cliente pelo cartão, escolha "Vale sempre" ou "Por 30 dias".'));
 list.forEach(x=>{const d=document.createElement('details'),s=document.createElement('summary'),b=document.createElement('textarea'),r=document.createElement('div'),sel=document.createElement('select'),ok=document.createElement('button'),no=document.createElement('button');
  s.textContent=x.q+(x.v==='sempre'?' · sempre':' · '+x.dias+(x.dias===1?' dia':' dias'));b.value=x.r;b.maxLength=1200;b.setAttribute('aria-label','Resposta para: '+x.q);r.className='zap-e';sel.setAttribute('aria-label','Por quanto tempo vale');
  for(const [k,t] of LIFE.slice(0,2)){const o=document.createElement('option');o.value=k;o.textContent=t;sel.append(o)}sel.value=x.v==='sempre'?'sempre':'30';
  ok.type=no.type='button';ok.textContent='Salvar';no.textContent='Esquecer';ok.onclick=()=>{const t=b.value.trim();if(!t){b.focus();return}NX.nativeSend('zap_mudar',{q:x.q,texto:t,ensinar:sel.value})};no.onclick=()=>{if(!no.dataset.sure){no.dataset.sure='1';no.textContent='Esquecer mesmo?';return}NX.nativeSend('zap_mudar',{q:x.q,texto:'',ensinar:''})};
  r.append(sel,ok,no);d.append(s,b,r);node.append(d)});
 UI.push({key:'zap:lista',kind:'edit',source:'WhatsApp',title:list.length===1?'1 resposta que aprendi':list.length+' respostas que aprendi',node,actions:[]});
}
const open=new Map();/* conversation → what is on the card */
const p=(c,t)=>{const e=document.createElement('p');e.className=c;e.textContent=t;return e};
function card(v,wrote){
 // while the person writes in this window, the news waits for the field to lose the focus
 const key='zap:'+v.chat,now=open.get(v.chat);if(now&&UI.later(now.box,'push:'+key,()=>card(v,true),v.id))return;
 const before=open.get(v.chat);
 if(before&&before.id===v.id&&before.box.value===v.resposta&&before.ask===v.pergunta)return; // coming back to the front repeats what is already here
 const node=document.createElement('div');node.className='zap-c';node.append(p('zap-m',v.mensagem||''));if(v.pergunta)node.append(p('zap-q',v.pergunta));
 const box=document.createElement('textarea');box.maxLength=1200;box.setAttribute('aria-label','Resposta para '+v.nome);box.placeholder='Escreva a resposta';box.value=v.resposta||'';
 // the same message with a better answer never erases what the person was already writing
 if(before&&(before.id===v.id||wrote)&&before.box.value!==before.first)box.value=before.box.value;
 node.append(box,p('zap-f',v.pergunta?'Deixei uma frase pronta enquanto você confere. Mude à vontade.':'Fonte: '+(v.fonte||'FOM')+'. Confira antes de enviar.'));
 /* how long the answer is worth for the next one who asks the same */
 let teach=before&&(before.id===v.id||wrote)&&before.chosen?before.teach():v.ensinar||'nao',chosen=!!(before&&(before.id===v.id||wrote)&&before.chosen);
 if(v.nao_ensina)node.append(p('zap-f','Essa não dá para ensinar: '+v.nao_ensina+'.'));
 else{const g=document.createElement('div');g.className='zap-e';g.setAttribute('role','radiogroup');g.setAttribute('aria-label','Ensinar a FOM');g.append(p('zap-f','Ensinar a FOM:'));
  for(const [k,t] of LIFE){const b=document.createElement('button');b.type='button';b.textContent=t;b.dataset.k=k;b.setAttribute('role','radio');b.onclick=()=>{teach=k;chosen=true;const o=open.get(v.chat);if(o)o.chosen=true;mark()};g.append(b)}
  const mark=()=>g.querySelectorAll('button').forEach(b=>b.setAttribute('aria-checked',String(b.dataset.k===teach)));mark();node.append(g)}
 const all=document.createElement('button');all.type='button';all.className='zap-l';all.textContent='Ver o que já aprendi';all.onclick=()=>NX.nativeSend('zap_lista',{});node.append(all);
 open.set(v.chat,{id:v.id,box,first:v.resposta||'',ask:v.pergunta,chosen,teach:()=>teach});
 const go=(op)=>()=>{const t=box.value.trim();if(op==='enviar'&&!t){box.focus();return false}NX.nativeSend('zap_acao',{op,id:v.id,texto:t,ensinar:v.nao_ensina?'':teach});open.delete(v.chat)};
 UI.push({key,mid:v.id,kind:'edit',source:'WhatsApp',title:(v.pergunta?'Me ajuda com ':'Resposta pronta: ')+v.nome,node,actions:[{label:'Enviar',primary:true,form:true,fn:go('enviar')},{label:'Abrir no WhatsApp',form:true,fn:go('abrir')},{label:'Descartar',form:true,fn:go('descartar')}]});
 if(window.NXplop&&NXplop.on&&!before)NXplop.play();
}
UI.hooks.push((t,v)=>{
 if(t==='zap_resposta'){if(v&&v.id)card(v);return true}
 if(t==='zap_fora'){const gone=()=>{open.delete(v);UI.drop('zap:'+v)},now=open.get(v);if(!now||!UI.later(now.box,'drop:zap:'+v,gone))gone();return true}
 if(t==='zap_aprendidas'){learned(Array.isArray(v)?v:[]);return true}
 if(t==='zap_dito'){UI.push({kind:'notify',source:'WhatsApp',title:String(v),text:'',status:/^Enviado/.test(v)?'done':'info'});return true}
 return false});
window.NXzap={get open(){return open}};
})();
