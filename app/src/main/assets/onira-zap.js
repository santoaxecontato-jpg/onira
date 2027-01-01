/* Comando WhatsApp: the answer ready to go. Draws what ZapLink sends and sends back the person's touch; every text is data (textContent). Nothing leaves without "Enviar". */
(()=>{'use strict';
const NX=window.NX,UI=window.NXui;if(!NX||!UI)return;
const css=document.createElement('style');css.textContent='.nx-float:has(.zap-c) footer .btn{min-height:46px;padding:0 16px;font-size:14px}.zap-c{display:flex;flex-direction:column;gap:10px;text-align:left}.zap-m{margin:0;padding:10px 12px;border-left:3px solid var(--outline,#354256);white-space:pre-wrap;overflow-wrap:anywhere;max-height:26vh;overflow:auto}.zap-q{margin:0;color:var(--warn,#F7C76A)}.zap-f{margin:0;font-size:13px;color:var(--mist,#AAB7C8)}.zap-c textarea{font:inherit;color:var(--mineral,#F4F5F2);background:var(--raised,#202B3B);border:1px solid var(--outline,#354256);border-radius:12px;padding:10px 12px;min-height:96px;max-height:30vh;resize:vertical;width:100%;box-sizing:border-box}';document.head.append(css);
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
 open.set(v.chat,{id:v.id,box,first:v.resposta||'',ask:v.pergunta});
 const go=(op)=>()=>{const t=box.value.trim();if(op==='enviar'&&!t){box.focus();return false}NX.nativeSend('zap_acao',{op,id:v.id,texto:t});open.delete(v.chat)};
 UI.push({key,mid:v.id,kind:'edit',source:'WhatsApp',title:(v.pergunta?'Me ajuda com ':'Resposta pronta: ')+v.nome,node,actions:[{label:'Enviar',primary:true,form:true,fn:go('enviar')},{label:'Abrir no WhatsApp',form:true,fn:go('abrir')},{label:'Descartar',form:true,fn:go('descartar')}]});
 if(window.NXplop&&NXplop.on&&!before)NXplop.play();
}
UI.hooks.push((t,v)=>{
 if(t==='zap_resposta'){if(v&&v.id)card(v);return true}
 if(t==='zap_fora'){const gone=()=>{open.delete(v);UI.drop('zap:'+v)},now=open.get(v);if(!now||!UI.later(now.box,'drop:zap:'+v,gone))gone();return true}
 if(t==='zap_dito'){UI.push({kind:'notify',source:'WhatsApp',title:String(v),text:'',status:/^Enviado/.test(v)?'done':'info'});return true}
 return false});
window.NXzap={get open(){return open}};
})();
