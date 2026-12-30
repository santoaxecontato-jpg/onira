/* The tablet itself: the screen that stays on while ONIRA is open, and what happened when it went dark. */
(()=>{
'use strict';
const NX=window.NX,UI=window.NXui,$=id=>document.getElementById(id);if(!NX||!UI)return;const send=NX.nativeSend;
const box=document.createElement('div');box.className='set';box.id='tabletSet';box.innerHTML='<h3>Tela e saúde do tablet</h3><div id="tBox"></div><div id="tList"></div>';const more=$('moreSlot')?.closest('.set'),home=$('settingsView');if(more)more.before(box);else home&&home.append(box);
let tablet=null,events=null;const press=(t,f)=>{const b=document.createElement('button');b.className='btn';b.textContent=t;b.onclick=f;return b},line=(t,d,el,ok)=>{const r=NX.row(t,d,!!ok);if(el)r.append(el);return r};
const when=t=>new Date(t).toLocaleString('pt-BR',{day:'2-digit',month:'2-digit',hour:'2-digit',minute:'2-digit'});
function draw(){const on=tablet?.awake!==false,held=on&&tablet?.awakeNow===false;$('tBox').replaceChildren(
 line('Manter tela ativa enquanto a ONIRA estiver aberta',!on?'Desligado: a tela apaga no tempo escolhido no Android.':held?'Ligado, mas em pausa agora: o tablet está quente ou quase sem bateria.':'Ligado. O botão lateral continua apagando a tela, e fora da ONIRA vale o tempo do Android.',press(on?'Desligar':'Ligar',()=>{if(!send('awake',{on:!on}))NX.toast('Isso funciona no tablet.')}),on),
 line('Por que a tela apagou?','Leio o diário do tablet: tela, bateria, calor, memória e falhas. São só números e ficam guardados aqui.',press('Verificar',()=>{$('tList').textContent='Lendo…';if(!send('vigia'))$('tList').textContent='Isso funciona no tablet.'})));
 if(events)$('tList').replaceChildren(...(events.length?events.slice(0,12).map(e=>line(when(e.at)+' · '+e.title,(e.sure?'Causa registrada: ':'Hipótese: ')+e.why+' '+e.evidence,null,!e.bad)):[line('Nenhum registro ainda','Quando a tela apagar ou algo falhar, aparece aqui.')]))}
draw();
UI.hooks.push((type,v)=>{if(type==='status'){tablet=v;draw();return false}if(type==='vigia'){events=v?.events||[];draw();return true}return false});
window.NXtablet={get events(){return events}};
})();
