/* The link with the PC, told in words: what is happening, why, and the one thing to do. The state itself is decided in core/Enlace. */
(()=>{
'use strict';
const NX=window.NX,UI=window.NXui;if(!NX||!UI||window.NXconexao)return;const $=id=>document.getElementById(id),send=NX.nativeSend;
const TOM={conectado:'ok',reconectando:'vai',sem_rede:'aviso',indisponivel:'aviso',interrompido:'aviso',autenticacao:'mal',sem_par:'nada'};
const st=document.createElement('style');st.textContent=`
.cx{border:1px solid #2a567b;border-radius:14px;padding:14px 16px;margin:0 0 12px;background:#06142699}
.cx-top{display:flex;align-items:center;gap:10px}.cx-top b{font-size:16px;color:#fff}
.cx-luz{position:relative;width:11px;height:11px;flex:none;border-radius:50%;background:#7d8ea0}
.cx[data-tom=ok] .cx-luz{background:#59e6a8}.cx[data-tom=vai] .cx-luz{background:#ffd98a}.cx[data-tom=aviso] .cx-luz{background:#ff9a66}.cx[data-tom=mal] .cx-luz{background:#ff6b6b}
.cx[data-tom=vai] .cx-luz::after{content:'';position:absolute;inset:0;border-radius:50%;background:inherit;animation:cx 1.6s ease-out infinite}
@keyframes cx{from{transform:scale(1);opacity:.7}to{transform:scale(2.6);opacity:0}}
@media(prefers-reduced-motion:reduce){.cx[data-tom=vai] .cx-luz::after{animation:none;opacity:0}}
.cx p{margin:8px 0 0;font-size:14px;line-height:1.5;color:#cfe3f3}.cx p.cx-fazer{color:#fff}.cx small{display:block;margin-top:8px;font-size:12px;color:#98b6cd}
.cx-botoes{display:flex;flex-wrap:wrap;gap:8px;margin-top:12px}.cx-botoes:empty{display:none}.cx-botoes .btn{min-height:44px}`;document.head.append(st);
const casa=document.createElement('div');casa.className='cx';casa.id='oniraConexaoCard';casa.hidden=true;casa.innerHTML='<div class="cx-top"><i class="cx-luz" aria-hidden="true"></i><b></b></div><div role="status" aria-live="polite"><p class="cx-porque"></p><p class="cx-fazer"></p></div><small></small><div class="cx-botoes"></div>';
const q=s=>casa.querySelector(s);let v=null,relogio=0;
/* The place is <div id="oniraConexao"></div>; without it, the first thing inside the PC panel. */
function encaixar(){const lugar=$('oniraConexao');if(lugar){if(casa.parentNode!==lugar)lugar.append(casa);return}const p=$('bridgePanel');if(p&&casa.parentNode!==p)p.querySelector('h3')?p.querySelector('h3').after(casa):p.prepend(casa)}
const ha=t=>{const s=Math.max(0,(Date.now()-t)/1000);return s<60?'agora há pouco':s<3600?'há '+Math.round(s/60)+' min':s<86400?'há '+Math.round(s/3600)+' h':'em '+new Date(t).toLocaleDateString('pt-BR')};
const botao=(t,f,forte)=>{const b=document.createElement('button');b.type='button';b.className='btn'+(forte?' primary':'');b.textContent=t;b.onclick=f;return b};
function quando(){if(!v)return;q('small').textContent=v.estado==='sem_par'?'':v.visto?'Última resposta do PC '+ha(v.visto)+'.':v.estado==='conectado'?'':'O PC ainda não respondeu desde que a ONIRA abriu.'}
function desenhar(){
 encaixar();casa.hidden=!v;if(!v)return;const e=v.estado,indo=!!v.procurando;casa.dataset.tom=indo?'vai':TOM[e]||'nada';
 q('b').textContent=indo?'Procurando o computador':v.titulo||'';q('.cx-porque').textContent=indo?'Olho os endereços desta rede e só aceito quem provar que é o seu PC. Leva alguns segundos.':v.explica||'';q('.cx-fazer').textContent=indo?'':v.fazer||'';q('.cx-fazer').hidden=indo||!v.fazer;quando();
 const l=[];if(!indo&&['autenticacao','sem_par'].includes(e))l.push(botao('Importar pareamento',()=>pedir('bridge_pair_file'),true));
 if(!indo&&['indisponivel','interrompido','reconectando','autenticacao'].includes(e))l.push(botao('Procurar o PC agora',()=>pedir('bridge_status',{procurar:true}),e!=='autenticacao'));
 const sig=l.map(b=>b.textContent+b.className).join();if(q('.cx-botoes').dataset.sig!==sig){q('.cx-botoes').dataset.sig=sig;q('.cx-botoes').replaceChildren(...l)} // the button under the finger is not swapped
}
const pedir=(a,o)=>{if(!send(a,o))NX.toast('Isso funciona no tablet.')};
function ritmo(){clearInterval(relogio);relogio=0;if(v&&v.visto&&!document.hidden&&casa.offsetParent)relogio=setInterval(()=>casa.offsetParent?quando():ritmo(),60000)}
UI.hooks.push((type,x)=>{if(type!=='bridge_link')return false;if(!x||typeof x!=='object')return true;v=x;desenhar();ritmo();window.dispatchEvent(new CustomEvent('onira-conexao',{detail:{estado:x.estado,titulo:x.titulo,procurando:!!x.procurando}}));return true});
document.addEventListener('visibilitychange',ritmo);
/* For whoever wants a small light somewhere else: the state now, and the event 'onira-conexao' when it changes. */
window.NXconexao={get estado(){return v&&v.estado},get titulo(){return v&&v.titulo},procurar:()=>pedir('bridge_status',{procurar:true})};
})();
