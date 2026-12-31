/* What goes along with a request: photos, PDFs, sheets and documents, chosen beside the send button. The reading happens in Android (Anexos.java); here are the button, its menu and the strip. */
(function(){'use strict';
const NX=window.NX,UI=window.NXui,$=id=>document.getElementById(id),clip=$('cmdClip'),strip=$('anexos'),send=$('cmdSend'),field=$('cmdInput');if(!NX||!UI||!clip||!strip)return;
const css=document.createElement('style');css.textContent=`
.cmd{grid-template-columns:minmax(0,1fr)}
#cmdClip{flex:none;width:44px;height:48px;border:0;border-radius:14px;background:none;color:var(--muted,#9aa8bd);display:grid;place-items:center}
#cmdClip svg{width:22px;height:22px;fill:none;stroke:currentColor;stroke-width:1.9;stroke-linecap:round;stroke-linejoin:round}
#cmdClip:active,#cmdClip[aria-expanded=true]{color:var(--mineral,#fff);background:var(--raised,#1a2b40)}
#anexos{display:flex;gap:8px;overflow-x:auto;scrollbar-width:none;padding:0 2px}#anexos[hidden]{display:none}
.anexo{flex:none;display:flex;align-items:center;gap:9px;max-width:330px;height:56px;padding:0 0 0 7px;border:1px solid var(--outline,#a7b8d74a);border-radius:14px;background:#151d2af7;color:var(--mineral,#fff)}
.anexo img,.anexo i{flex:none;width:42px;height:42px;border-radius:9px;object-fit:cover;background:var(--raised,#1a2b40);display:grid;place-items:center;font-size:11px;font-weight:600;font-style:normal}
.anexo span{min-width:0;display:block}.anexo b,.anexo small{display:block;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.anexo b{font-size:14px;font-weight:600}.anexo small{font-size:12.5px;color:#aab6c8;margin-top:2px}
.anexo.erro small{color:#ffb4a6;white-space:normal;line-height:1.2;max-height:2.4em}.anexo button{flex:none;width:44px;height:54px;border:0;background:none;color:#aab6c8;font-size:17px}
#clipMenu{position:fixed;z-index:60;width:250px;padding:6px;border:1px solid var(--outline,#a7b8d74a);border-radius:18px;background:#151d2a;box-shadow:0 12px 40px #000a}
#clipMenu button{display:block;width:100%;min-height:48px;padding:0 14px;border:0;border-radius:12px;background:none;color:var(--mineral,#fff);font-size:16px;text-align:left}
#clipMenu button:active{background:var(--raised,#1a2b40)}#clipMenu .quiet{font-size:13.5px;color:#aab6c8;line-height:1.3;border-top:1px solid #a7b8d726;border-radius:0 0 12px 12px;margin-top:4px}
`;document.head.append(css);
let list=[],sent=[],free=false,menu=null;
const bar=()=>{const t=strip.hidden;strip.hidden=!list.length;if(t!==strip.hidden||!t)document.body.style.setProperty('--bar',$('cmd').offsetHeight+'px')};
function draw(){
 strip.textContent='';for(const f of list){
  const d=document.createElement('div');d.className='anexo '+f.estado;d.setAttribute('role','listitem');
  let p;if(/^data:image\/jpeg;base64,[A-Za-z0-9+/=]+$/.test(f.mini||'')){p=new Image();p.src=f.mini;p.alt=''}else{p=document.createElement('i');p.textContent=((f.nome.match(/\.([a-z0-9]{2,4})$/i)||[])[1]||'arq').toUpperCase()}
  const s=document.createElement('span'),b=document.createElement('b'),m=document.createElement('small'),x=document.createElement('button');b.textContent=f.nome;m.textContent=f.estado==='lendo'?'Lendo…':f.resumo||'';s.append(b,m);
  if(/^(VIDEO|AUDIO)$/.test(f.tipo||'')){p.setAttribute('role','button');p.tabIndex=0;p.setAttribute('aria-label','Tocar '+f.nome);p.style.cursor='pointer';p.style.outlineOffset='2px';p.onclick=()=>NX.nativeSend('anexo_ver',{id:f.id});p.onkeydown=e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();p.onclick()}}}
  x.type='button';x.textContent='✕';x.setAttribute('aria-label','Tirar '+f.nome);x.onclick=()=>{list=list.filter(y=>y!==f);NX.nativeSend('anexo_tira',{id:f.id});draw()};d.append(p,s,x);strip.append(d)}
 bar()}
function shut(){if(menu){menu.remove();menu=null;clip.setAttribute('aria-expanded','false')}}
function item(text,fn,cls){const b=document.createElement('button');b.type='button';b.setAttribute('role','menuitem');b.textContent=text;if(cls)b.className=cls;b.onclick=()=>{shut();fn()};menu.append(b)}
const pick=tipo=>()=>{if(!NX.nativeSend('anexo_pick',{tipo}))NX.toast('Abra a ONIRA no tablet para anexar.')};
clip.onclick=()=>{
 if(menu)return shut();menu=document.createElement('div');menu.id='clipMenu';menu.setAttribute('role','menu');menu.setAttribute('aria-label','Anexar');
 item('Foto da galeria',pick('foto'));item('Tirar foto',pick('camera'));item('PDF, planilha ou arquivo',pick('arquivo'));
 if(free)item('Voltar a perguntar antes de mandar anexos para a IA',()=>{NX.nativeSend('anexo_perguntar');NX.toast('Certo. Pergunto antes de mandar.')},'quiet');
 document.body.append(menu);const r=clip.getBoundingClientRect();menu.style.left=Math.max(8,Math.min(innerWidth-258,r.right-250))+'px';menu.style.top=Math.max(8,r.top-menu.offsetHeight-14)+'px';clip.setAttribute('aria-expanded','true');menu.firstChild.focus({preventScroll:true})};
document.addEventListener('pointerdown',e=>{if(menu&&!menu.contains(e.target)&&!clip.contains(e.target))shut()},true);document.addEventListener('keydown',e=>{if(e.key==='Escape'&&menu){shut();clip.focus()}});addEventListener('resize',shut);
/* a file alone is already a request */
const go=send.onclick;send.onclick=e=>{if(list.some(f=>f.estado!=='erro')&&!field.value.trim()&&!NX.pending&&send.getAttribute('aria-label')==='Enviar')return NX.submitDirect('Veja este anexo');return go.call(send,e)};
window.NXanexos={take(){const l=list.filter(f=>f.estado!=='erro');if(!l.length)return null;sent=l;list=list.filter(f=>f.estado==='erro');draw();return l.map(f=>({id:f.id,nome:f.nome}))},get list(){return list}};
UI.hooks.push((t,v)=>{
 if(t==='anexo'){const f=list.find(x=>x.id===v.id);if(f)Object.assign(f,v);else{if(sent.some(x=>x.id===v.id))return true;list.push(v)}draw();return true}
 if(t==='anexo_estado'){free=!!v.ia;return true}
 if(t==='agent_reply'&&v&&v.refused&&sent.length){list=sent.concat(list);sent=[];draw()} // the text went back to the field; its files too
 if(t==='agent_confirm_done')NX.nativeSend('anexo_estado');
 return false});
setTimeout(()=>NX.nativeSend('anexo_estado'),1500);
})();
